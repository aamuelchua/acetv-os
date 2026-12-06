package com.acetv.os.service

import android.content.ComponentName
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import com.acetv.os.data.NativeAirPlayState
import com.acetv.os.model.NowPlayingInfo
import java.io.File
import java.io.FileOutputStream

/** Reads title, artist and artwork from Sony's AirPlay media session after user consent. */
class AceMediaNotificationListener : NotificationListenerService(),
    MediaSessionManager.OnActiveSessionsChangedListener {

    private lateinit var sessionManager: MediaSessionManager
    private val callbacks = mutableMapOf<MediaController, MediaController.Callback>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        sessionManager = getSystemService(MediaSessionManager::class.java)
        val component = ComponentName(this, AceMediaNotificationListener::class.java)
        sessionManager.addOnActiveSessionsChangedListener(this, component)
        onActiveSessionsChanged(sessionManager.getActiveSessions(component))
    }

    override fun onListenerDisconnected() {
        callbacks.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        callbacks.clear()
        if (::sessionManager.isInitialized) {
            sessionManager.removeOnActiveSessionsChangedListener(this)
        }
        super.onListenerDisconnected()
    }

    override fun onActiveSessionsChanged(controllers: MutableList<MediaController>?) {
        callbacks.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        callbacks.clear()
        controllers.orEmpty()
            .filter { it.packageName in SUPPORTED_RECEIVER_PACKAGES }
            .forEach { controller ->
                val callback = object : MediaController.Callback() {
                    override fun onMetadataChanged(metadata: MediaMetadata?) = publish(controller)
                    override fun onPlaybackStateChanged(state: PlaybackState?) = publish(controller)
                }
                controller.registerCallback(callback)
                callbacks[controller] = callback
                publish(controller)
            }
    }

    private fun publish(controller: MediaController) {
        val metadata = controller.metadata ?: return
        val state = controller.playbackState
        val playbackState = state?.state ?: PlaybackState.STATE_NONE
        val playing = playbackState == PlaybackState.STATE_PLAYING ||
            playbackState == PlaybackState.STATE_BUFFERING
        val paused = playbackState == PlaybackState.STATE_PAUSED
        val artwork = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)

        NativeAirPlayState.updateMetadata(
            NowPlayingInfo(
                isPlaying = playing,
                isPaused = paused,
                title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
                artworkUrl = artwork?.let(::cacheArtwork).orEmpty(),
                durationSec = (metadata.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000L)
                    .toInt()
                    .coerceAtLeast(0),
                positionSec = ((state?.position ?: 0L) / 1000L).toInt().coerceAtLeast(0)
            )
        )
    }

    private fun cacheArtwork(bitmap: Bitmap): String {
        val file = File(cacheDir, "native-airplay-artwork.jpg")
        runCatching {
            FileOutputStream(file).use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
            }
        }
        return file.toURI().toString()
    }

    companion object {
        private val SUPPORTED_RECEIVER_PACKAGES = setOf(
            "io.github.seancheung.airplayer",
            // Retained for metadata compatibility if Sony exposes a session later.
            "com.sony.dtv.airplayapp"
        )
    }
}
