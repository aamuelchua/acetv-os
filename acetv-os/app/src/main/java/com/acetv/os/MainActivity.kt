package com.acetv.os

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.acetv.os.airplay.AirPlaySpeakerReceiver
import com.acetv.os.data.*
import com.acetv.os.model.NowPlayingInfo
import com.acetv.os.model.TvStatus
import com.acetv.os.model.WeatherData
import com.acetv.os.server.CompanionServer
import com.acetv.os.ui.AceTvApp
import com.acetv.os.ui.ActiveOverlay

class MainActivity : ComponentActivity() {

    private lateinit var repo: ProfileRepository
    private lateinit var weatherService: WeatherService
    private lateinit var appleCloudService: AppleCloudService
    private lateinit var systemService: TvSystemService
    private lateinit var airPlaySpeakerReceiver: AirPlaySpeakerReceiver
    private lateinit var sonyAudioService: SonyAudioService
    private var server: CompanionServer? = null

    private val screensaverActive = mutableStateOf(false)
    private val activeOverlay = mutableStateOf(ActiveOverlay.NONE)
    private val sleepTimerMinutes = mutableIntStateOf(0)
    private val latestWeather = mutableStateOf(WeatherData())
    private val latestNowPlaying = mutableStateOf(NowPlayingInfo())

    private val mainHandler = Handler(Looper.getMainLooper())
    private val idleRunnable = Runnable { screensaverActive.value = true }
    private val sleepRunnable = Runnable {
        sleepTimerMinutes.intValue = 0
        screensaverActive.value = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        repo = ProfileRepository(applicationContext)
        weatherService = WeatherService()
        appleCloudService = AppleCloudService()
        systemService = TvSystemService(applicationContext)
        airPlaySpeakerReceiver = AirPlaySpeakerReceiver(applicationContext)
        sonyAudioService = SonyAudioService(
            localAirPlayProvider = { airPlaySpeakerReceiver.nowPlaying.value }
        )
        airPlaySpeakerReceiver.reconfigure(
            enabled = repo.store.value.airPlaySpeakerEnabled,
            speakerName = repo.store.value.airPlaySpeakerName
        )

        val intentHostOverride = intent?.getStringExtra("companion_host").orEmpty().trim()
        if (intentHostOverride.isNotEmpty()) {
            repo.setCompanionHostOverride(intentHostOverride)
        }

        val serverPort = 8080
        val resolvedHost = repo.store.value.companionHostOverride.ifBlank {
            "acetvos.local"
        }
        val companionUrl = "http://$resolvedHost:$serverPort"

        server = CompanionServer(
            context = applicationContext,
            repo = repo,
            systemService = systemService,
            appleCloudService = appleCloudService,
            sonyAudioService = sonyAudioService,
            getNowPlaying = { latestNowPlaying.value },
            onNowPlayingRefreshed = { fresh ->
                runOnUiThread { latestNowPlaying.value = fresh }
            },
            getStatus = {
                val w = latestWeather.value
                TvStatus(
                    deviceName = repo.activeProfile().tvTitle,
                    tvModel = systemService.getDeviceModel(),
                    ipAddress = systemService.getLocalIpAddress(),
                    serverPort = serverPort,
                    activeProfileId = repo.activeProfile().id,
                    screensaverActive = screensaverActive.value,
                    sleepTimerMinutes = sleepTimerMinutes.intValue,
                    weatherSummary = w.conditionText,
                    weatherTemp = "${w.currentTemp}°${w.unit}",
                    onboardingCompleted = repo.store.value.onboardingCompleted,
                    onboardingStep = repo.store.value.onboardingStep,
                    airPlaySpeakerEnabled = repo.store.value.airPlaySpeakerEnabled,
                    airPlaySpeakerName = repo.store.value.airPlaySpeakerName
                )
            },
            onRemoteCommand = { cmd, value ->
                runOnUiThread { handleRemoteCommand(cmd, value) }
            },
            port = serverPort
        ).also { it.startWithMdns() }

        resetIdleTimer()

        setContent {
            AceTvApp(
                repo = repo,
                weatherService = weatherService,
                appleCloudService = appleCloudService,
                systemService = systemService,
                sonyAudioService = sonyAudioService,
                airPlaySpeakerReceiver = airPlaySpeakerReceiver,
                companionUrl = companionUrl,
                screensaverActive = screensaverActive.value,
                sleepTimerMinutes = sleepTimerMinutes.intValue,
                activeOverlay = activeOverlay.value,
                externalNowPlaying = latestNowPlaying.value,
                onSetScreensaver = { active ->
                    screensaverActive.value = active
                    if (!active) resetIdleTimer()
                },
                onSetOverlay = {
                    activeOverlay.value = it
                    resetIdleTimer()
                },
                onCycleSleepTimer = {
                    val next = when (sleepTimerMinutes.intValue) {
                        0 -> 15
                        15 -> 30
                        30 -> 60
                        else -> 0
                    }
                    setSleepTimer(next)
                },
                onWeatherUpdated = { latestWeather.value = it },
                onNowPlayingUpdated = { latestNowPlaying.value = it }
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(idleRunnable)
        mainHandler.removeCallbacks(sleepRunnable)
        airPlaySpeakerReceiver.stop()
        server?.stopWithMdns()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            resetIdleTimer()

            // Let volume keys adjust speaker volume without closing the slideshow
            if (screensaverActive.value) {
                if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                    event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                    event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
                ) {
                    return super.dispatchKeyEvent(event)
                }
                screensaverActive.value = false
                return true
            }

            when (event.keyCode) {
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                    if (activeOverlay.value != ActiveOverlay.NONE) {
                        activeOverlay.value = ActiveOverlay.NONE
                        return true
                    }
                }
                KeyEvent.KEYCODE_TV_INPUT,
                KeyEvent.KEYCODE_AVR_INPUT,
                KeyEvent.KEYCODE_STB_INPUT,
                KeyEvent.KEYCODE_PROG_RED,
                KeyEvent.KEYCODE_I -> {
                    activeOverlay.value = if (activeOverlay.value == ActiveOverlay.INPUTS) {
                        ActiveOverlay.NONE
                    } else {
                        ActiveOverlay.INPUTS
                    }
                    return true
                }
                KeyEvent.KEYCODE_MENU,
                KeyEvent.KEYCODE_GUIDE,
                KeyEvent.KEYCODE_PROG_BLUE,
                KeyEvent.KEYCODE_C -> {
                    activeOverlay.value = if (activeOverlay.value == ActiveOverlay.CONTROL_CENTER) {
                        ActiveOverlay.NONE
                    } else {
                        ActiveOverlay.CONTROL_CENTER
                    }
                    return true
                }
                KeyEvent.KEYCODE_SETTINGS,
                KeyEvent.KEYCODE_INFO,
                KeyEvent.KEYCODE_PROG_YELLOW -> {
                    activeOverlay.value = if (activeOverlay.value == ActiveOverlay.SETTINGS) {
                        ActiveOverlay.NONE
                    } else {
                        ActiveOverlay.SETTINGS
                    }
                    return true
                }
                KeyEvent.KEYCODE_PROG_GREEN,
                KeyEvent.KEYCODE_S -> {
                    if (activeOverlay.value == ActiveOverlay.NONE) {
                        screensaverActive.value = true
                        return true
                    }
                }
                KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    // Instant profile cycling with TV remote Channel +/- buttons
                    val profiles = repo.store.value.profiles
                    if (profiles.size > 1) {
                        val curIdx = profiles.indexOfFirst { it.id == repo.activeProfile().id }.coerceAtLeast(0)
                        val delta = if (event.keyCode == KeyEvent.KEYCODE_CHANNEL_UP) 1 else -1
                        val nextIdx = (curIdx + delta + profiles.size) % profiles.size
                        repo.setActiveProfile(profiles[nextIdx].id)
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleRemoteCommand(cmd: String, value: String?) {
        resetIdleTimer()
        val audio = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        when (cmd) {
            "SCREENSAVER_START" -> screensaverActive.value = true
            "SCREENSAVER_STOP" -> screensaverActive.value = false
            "OPEN_INPUTS" -> activeOverlay.value = ActiveOverlay.INPUTS
            "OPEN_CONTROL_CENTER" -> activeOverlay.value = ActiveOverlay.CONTROL_CENTER
            "HOME" -> {
                screensaverActive.value = false
                activeOverlay.value = ActiveOverlay.NONE
            }
            "BACK" -> {
                if (screensaverActive.value) screensaverActive.value = false
                else activeOverlay.value = ActiveOverlay.NONE
            }
            "SLEEP_TIMER" -> setSleepTimer(value?.toIntOrNull() ?: 0)
            "VOLUME_UP" -> audio?.adjustVolume(AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            "VOLUME_DOWN" -> audio?.adjustVolume(AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            "VOLUME_MUTE" -> audio?.adjustVolume(AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
            "DPAD_UP" -> dispatchKey(KeyEvent.KEYCODE_DPAD_UP)
            "DPAD_DOWN" -> dispatchKey(KeyEvent.KEYCODE_DPAD_DOWN)
            "DPAD_LEFT" -> dispatchKey(KeyEvent.KEYCODE_DPAD_LEFT)
            "DPAD_RIGHT" -> dispatchKey(KeyEvent.KEYCODE_DPAD_RIGHT)
            "DPAD_CENTER" -> dispatchKey(KeyEvent.KEYCODE_DPAD_CENTER)
        }
    }

    private fun dispatchKey(code: Int) {
        dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun resetIdleTimer() {
        mainHandler.removeCallbacks(idleRunnable)
        val mins = repo.activeProfile().screensaverTimeoutMinutes
        if (mins > 0) {
            mainHandler.postDelayed(idleRunnable, mins * 60_000L)
        }
    }

    private fun setSleepTimer(minutes: Int) {
        mainHandler.removeCallbacks(sleepRunnable)
        sleepTimerMinutes.intValue = minutes
        if (minutes > 0) {
            mainHandler.postDelayed(sleepRunnable, minutes * 60_000L)
        }
    }
}
