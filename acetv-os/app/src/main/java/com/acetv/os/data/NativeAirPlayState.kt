package com.acetv.os.data

import com.acetv.os.model.NowPlayingInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-wide state shared by Sony's native AirPlay receiver bridge and the UI. */
object NativeAirPlayState {
    private val _active = MutableStateFlow(false)
    val activeFlow = _active.asStateFlow()
    val active: Boolean get() = _active.value

    private val _nowPlaying = MutableStateFlow(idleInfo())
    val nowPlayingFlow = _nowPlaying.asStateFlow()
    val nowPlaying: NowPlayingInfo get() = _nowPlaying.value

    fun setActive(isActive: Boolean) {
        _active.value = isActive
        _nowPlaying.value = if (isActive) {
            nowPlaying.copy(
                speakerConnected = true,
                isPlaying = true,
                isPaused = false,
                title = nowPlaying.title,
                source = "nativeAirPlay",
                sourceLabel = "AirPlay",
                speakerName = "Living Room Speakers via eARC",
                updatedAtMs = System.currentTimeMillis()
            )
        } else {
            idleInfo()
        }
    }

    fun updateMetadata(info: NowPlayingInfo) {
        _active.value = info.isPlaying
        _nowPlaying.value = info.copy(
            speakerConnected = true,
            source = "nativeAirPlay",
            sourceLabel = "AirPlay",
            speakerName = "Living Room Speakers via eARC",
            updatedAtMs = System.currentTimeMillis()
        )
    }

    private fun idleInfo() = NowPlayingInfo(
        source = "nativeAirPlay",
        sourceLabel = "AirPlay",
        speakerName = "Living Room Speakers via eARC"
    )
}
