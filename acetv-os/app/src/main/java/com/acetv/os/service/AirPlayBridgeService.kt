package com.acetv.os.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.acetv.os.R
import com.acetv.os.data.NativeAirPlayState
import com.acetv.os.data.ProfileRepository
import com.acetv.os.model.WeatherData
import com.acetv.os.ui.components.ScreensaverOverlay
import com.acetv.os.ui.theme.paletteFor

/**
 * Keeps Sony's certified AirPlay 2 receiver running while ACE TV owns the picture.
 * Audio remains a system stream, so the TV sends it to the HT-A9 over eARC.
 */
class AirPlayBridgeService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var receiverRegistered = false
    private var lastDetectedActive = false
    private var overlayView: ComposeView? = null
    private var overlayOwner: OverlayLifecycleOwner? = null
    private var sonyAirPlayBinder: IBinder? = null
    private var sonyServiceBound = false
    private var lastSonyAirPlayState: Int? = null
    private lateinit var audioManager: AudioManager
    private var overlaySuppressedUntilMs = 0L
    private var restoreScheduled = false
    private var playbackStopScheduled = false

    private val playbackStoppedRunnable = Runnable {
        playbackStopScheduled = false
        updateAirPlayActive(false)
    }

    private val playbackPollRunnable = object : Runnable {
        override fun run() {
            val state = readSonyAirPlayState()
            if (state != lastSonyAirPlayState) {
                Log.i(TAG, "Sony AirPlay visual state: $state")
                lastSonyAirPlayState = state
            }

            // Some Bravia firmware leaves the binder in FOREGROUND (1) while its
            // speaker UI is playing music. Pair Sony's session state with Android's
            // real audio-output signal so an idle AirPlay screen cannot trigger ACE.
            val sonyMusicSession = state == SONY_STATE_BACKGROUND_AUDIO ||
                state == SONY_STATE_FOREGROUND ||
                state == SONY_STATE_SESSION_STARTED ||
                state == SONY_STATE_MUSIC_GRAPHICS ||
                state == SONY_STATE_MUSIC_AUDIO
            val musicActive = sonyMusicSession && audioManager.isMusicActive
            if (musicActive) {
                handler.removeCallbacks(playbackStoppedRunnable)
                playbackStopScheduled = false
                updateAirPlayActive(true)
            } else if (lastDetectedActive && !playbackStopScheduled) {
                // Metadata and web-engine transitions briefly pass through another
                // state. Keep the overlay pinned so Sony's player never flashes up.
                playbackStopScheduled = true
                handler.postDelayed(playbackStoppedRunnable, PLAYBACK_STOP_GRACE_MS)
            } else {
                if (!lastDetectedActive) updateAirPlayActive(false)
            }
            handler.postDelayed(this, PLAYBACK_POLL_MS)
        }
    }

    private val sonyServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            sonyAirPlayBinder = service
            sonyServiceBound = true
            handler.removeCallbacks(playbackPollRunnable)
            handler.post(playbackPollRunnable)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            sonyAirPlayBinder = null
            sonyServiceBound = false
            updateAirPlayActive(false)
            handler.postDelayed({ bindSonyAirPlayService() }, 1_500L)
        }
    }

    private val restoreAceRunnable = Runnable {
        restoreScheduled = false
        if (!NativeAirPlayState.active) return@Runnable
        val remaining = overlaySuppressedUntilMs - SystemClock.elapsedRealtime()
        if (remaining > 0L) {
            scheduleOverlayRestore(remaining)
            return@Runnable
        }
        if (Settings.canDrawOverlays(this)) {
            showAirPlayOverlay()
            return@Runnable
        }
        startActivity(
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                setPackage(packageName)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(EXTRA_NATIVE_AIRPLAY_ACTIVE, true)
            }
        )
    }

    private val sonyAirPlayReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val status = intent?.getStringExtra("airplay_status").orEmpty()
            if (status.equals("STOPPED", ignoreCase = true)) {
                updateAirPlayActive(false)
            } else if (status.isNotBlank() && sonyAirPlayBinder == null) {
                bindSonyAirPlayService()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        createNotificationChannel()
        startForeground(
            NOTIFICATION_ID,
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("ACE TV OS AirPlay")
                .setContentText("Ready to keep AirPlay audio behind ACE visuals")
                .setOngoing(true)
                .setSilent(true)
                .build()
        )

        ContextCompat.registerReceiver(
            this,
            sonyAirPlayReceiver,
            IntentFilter(SONY_AIRPLAY_STATUS_ACTION),
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true
        bindSonyAirPlayService()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(restoreAceRunnable)
        handler.removeCallbacks(playbackPollRunnable)
        handler.removeCallbacks(playbackStoppedRunnable)
        playbackStopScheduled = false
        hideAirPlayOverlay()
        if (receiverRegistered) unregisterReceiver(sonyAirPlayReceiver)
        if (sonyServiceBound) runCatching { unbindService(sonyServiceConnection) }
        sonyServiceBound = false
        sonyAirPlayBinder = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateAirPlayActive(active: Boolean) {
        NativeAirPlayState.setActive(active)
        if (active && overlayView == null && !restoreScheduled) {
            scheduleOverlayRestore(OVERLAY_SHOW_DELAY_MS)
        } else if (!active) {
            handler.removeCallbacks(restoreAceRunnable)
            restoreScheduled = false
            overlaySuppressedUntilMs = 0L
            hideAirPlayOverlay()
        }
        lastDetectedActive = active
    }

    private fun scheduleOverlayRestore(delayMs: Long) {
        handler.removeCallbacks(restoreAceRunnable)
        restoreScheduled = true
        handler.postDelayed(restoreAceRunnable, delayMs.coerceAtLeast(0L))
    }

    private fun temporarilyRevealSonyPlayer() {
        overlaySuppressedUntilMs = SystemClock.elapsedRealtime() + PLAYER_REVEAL_MS
        hideAirPlayOverlay()
        scheduleOverlayRestore(PLAYER_REVEAL_MS)
    }

    private fun bindSonyAirPlayService() {
        if (sonyServiceBound) return
        val intent = Intent().setComponent(
            ComponentName(SONY_AIRPLAY_PACKAGE, SONY_AIRPLAY_SERVICE)
        )
        sonyServiceBound = runCatching {
            bindService(intent, sonyServiceConnection, Context.BIND_AUTO_CREATE)
        }.onFailure {
            Log.w(TAG, "Unable to bind Sony AirPlay service", it)
        }.getOrDefault(false)

        if (!sonyServiceBound) {
            handler.postDelayed({ bindSonyAirPlayService() }, 3_000L)
        }
    }

    private fun readSonyAirPlayState(): Int? {
        val binder = sonyAirPlayBinder ?: return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(SONY_AIRPLAY_INTERFACE)
            if (!binder.transact(SONY_GET_AIRPLAY_STATE_TRANSACTION, data, reply, 0)) {
                null
            } else {
                reply.readException()
                reply.readInt()
            }
        } catch (error: Exception) {
            Log.w(TAG, "Unable to read Sony AirPlay playback state", error)
            null
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private fun showAirPlayOverlay() {
        if (overlayView != null) return

        val repo = ProfileRepository(applicationContext)
        val owner = OverlayLifecycleOwner().also { it.start() }
        val view = ComposeView(this).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val store by repo.store.collectAsState()
                val nowPlaying by NativeAirPlayState.nowPlayingFlow.collectAsState()
                val profile = remember(store) { repo.activeProfile() }
                val photos = remember(store, profile.id) { repo.photosForProfile(profile.id) }
                val folders = remember(store, profile.id) { repo.foldersForProfile(profile.id) }

                ScreensaverOverlay(
                    profile = profile,
                    photos = photos,
                    folders = folders,
                    repo = repo,
                    weather = WeatherData(
                        city = profile.weatherCity,
                        unit = profile.temperatureUnit
                    ),
                    nowPlaying = nowPlaying,
                    palette = paletteFor(profile.themePreset, profile.accentColor),
                    onWake = { temporarilyRevealSonyPlayer() }
                )
            }
            setOnKeyListener { _, keyCode, event ->
                when (keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP,
                    KeyEvent.KEYCODE_VOLUME_DOWN,
                    KeyEvent.KEYCODE_VOLUME_MUTE,
                    KeyEvent.KEYCODE_POWER -> false

                    else -> {
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            temporarilyRevealSonyPlayer()
                        }
                        true
                    }
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )

        runCatching {
            (getSystemService(WINDOW_SERVICE) as WindowManager).addView(view, params)
            overlayOwner = owner
            overlayView = view
            view.requestFocus()
        }.onFailure {
            owner.destroy()
            view.disposeComposition()
        }
    }

    private fun hideAirPlayOverlay() {
        val view = overlayView ?: return
        overlayView = null
        runCatching {
            (getSystemService(WINDOW_SERVICE) as WindowManager).removeViewImmediate(view)
        }
        overlayOwner?.destroy()
        overlayOwner = null
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "AirPlay bridge",
                NotificationManager.IMPORTANCE_LOW
            )
        )
    }

    companion object {
        const val EXTRA_NATIVE_AIRPLAY_ACTIVE = "native_airplay_active"
        private const val SONY_AIRPLAY_STATUS_ACTION =
            "com.sony.dtv.airplay.AIRPLAY_STATUS_CHANGED"
        private const val SONY_AIRPLAY_PACKAGE = "com.sony.dtv.airplayapp"
        private const val SONY_AIRPLAY_SERVICE =
            "com.sony.dtv.airplayapp.AirPlayService"
        private const val SONY_AIRPLAY_INTERFACE =
            "com.sony.dtv.airplayapp.IAirPlayService"
        private const val SONY_GET_AIRPLAY_STATE_TRANSACTION = 27
        private const val SONY_STATE_BACKGROUND_AUDIO = 0
        private const val SONY_STATE_FOREGROUND = 1
        private const val SONY_STATE_MUSIC_GRAPHICS = 3
        private const val SONY_STATE_MUSIC_AUDIO = 4
        private const val SONY_STATE_SESSION_STARTED = 7
        private const val PLAYBACK_POLL_MS = 200L
        private const val OVERLAY_SHOW_DELAY_MS = 100L
        private const val PLAYBACK_STOP_GRACE_MS = 2_000L
        private const val PLAYER_REVEAL_MS = 30_000L
        private const val TAG = "AceAirPlayBridge"
        private const val CHANNEL_ID = "acetv-airplay-bridge"
        private const val NOTIFICATION_ID = 7042
    }

    private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner,
        SavedStateRegistryOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle = lifecycleRegistry
        override val viewModelStore = ViewModelStore()
        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        fun start() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun destroy() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            viewModelStore.clear()
        }
    }
}
