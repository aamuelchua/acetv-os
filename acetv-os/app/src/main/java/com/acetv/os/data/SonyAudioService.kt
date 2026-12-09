package com.acetv.os.data

import android.util.Log
import com.acetv.os.model.NowPlayingInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.InetAddress
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Integrates with Sony HT-A9 (and compatible Sony Audio Control API speakers) over LAN
 * on port 10000 (`/sony/avContent` & `/sony/audio`).
 *
 * Allows ACE TV OS to:
 * - Detect live AirPlay / Spotify / Cast / Bluetooth playback on the linked Home Speaker
 * - Display real-time track title, artist, album, and high-res artwork on Home & Slideshow
 * - Control playback (Play/Pause, Next, Previous) and speaker volume without breaking HDMI eARC
 */
class SonyAudioService(
    private val defaultHost: String = "192.168.53.125",
    private val port: Int = 10000,
    private val localAirPlayProvider: () -> NowPlayingInfo? = { null }
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val artworkCache = ConcurrentHashMap<String, String>()
    private val artworkMissUntil = ConcurrentHashMap<String, Long>()
    @Volatile
    private var lastHostResolveMs: Long = 0L

    @Volatile
    private var resolvedIp: String = defaultHost

    private fun baseUrl(): String = "http://$resolvedIp:$port"

    suspend fun resolveSpeakerHost() = withContext(Dispatchers.IO) {
        runCatching {
            val addr = InetAddress.getByName("sonyaudio.local")
            val ip = addr.hostAddress
            if (!ip.isNullOrBlank() && ip != "127.0.0.1") {
                resolvedIp = ip
                Log.i("SonyAudio", "Resolved sonyaudio.local -> $ip")
            }
        }
    }

    suspend fun pollNowPlaying(): NowPlayingInfo = withContext(Dispatchers.IO) {
        val localAirPlay = localAirPlayProvider()
        if (localAirPlay != null && (localAirPlay.isPlaying || localAirPlay.isPaused)) {
            val enrichedArtwork = if (localAirPlay.artworkUrl.isBlank() && localAirPlay.title.isNotBlank()) {
                fetchArtworkUrl(localAirPlay.artist, localAirPlay.title, localAirPlay.album)
            } else {
                localAirPlay.artworkUrl
            }
            return@withContext localAirPlay.copy(artworkUrl = enrichedArtwork)
        }

        val contentResp = postJson(
            "/sony/avContent",
            """{"method":"getPlayingContentInfo","id":1,"params":[{"output":""}],"version":"1.2"}"""
        ) ?: run {
            val now = System.currentTimeMillis()
            if (now - lastHostResolveMs > 30_000L) {
                lastHostResolveMs = now
                resolveSpeakerHost()
            }
            return@withContext NowPlayingInfo(speakerConnected = false)
        }

        val volResp = postJson(
            "/sony/audio",
            """{"method":"getVolumeInformation","id":2,"params":[{"output":""}],"version":"1.1"}"""
        )

        var volume = -1
        var muted = false
        if (volResp != null) {
            runCatching {
                val arr = volResp["result"]?.jsonArray?.firstOrNull()?.jsonArray?.firstOrNull()?.jsonObject
                if (arr != null) {
                    volume = arr["volume"]?.jsonPrimitive?.intOrNull ?: -1
                    muted = arr["mute"]?.jsonPrimitive?.contentOrNull.equals("on", ignoreCase = true)
                }
            }
        }

        val item = runCatching {
            contentResp["result"]?.jsonArray?.firstOrNull()?.jsonArray?.firstOrNull()?.jsonObject
        }.getOrNull() ?: return@withContext NowPlayingInfo(
            speakerConnected = true,
            volume = volume,
            muted = muted
        )

        val source = item["source"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val uri = item["uri"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val state = item["stateInfo"]?.jsonObject?.get("state")?.jsonPrimitive?.contentOrNull.orEmpty()
        val title = item["title"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val artist = item["artist"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val album = item["albumName"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        val rawArtwork = listOf("contentUrl", "imageUrl", "thumbnailUrl", "artworkUrl", "iconUrl")
            .firstNotNullOfOrNull { key ->
                item[key]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            }.orEmpty()
        val durationSec = parseSeconds(item["durationMsec"], isMsec = true)
            .takeIf { it > 0 }
            ?: parseSeconds(item["durationSec"], isMsec = false)
                .takeIf { it > 0 }
            ?: parseSeconds(item["duration"], isMsec = false)
        val positionSec = parseSeconds(item["positionMsec"], isMsec = true)
            .takeIf { it > 0 }
            ?: parseSeconds(item["positionSec"], isMsec = false)
                .takeIf { it > 0 }
            ?: parseSeconds(item["position"], isMsec = false)

        val isTvInput = source.equals("extInput:tv", ignoreCase = true) ||
            uri.equals("extInput:tv", ignoreCase = true) ||
            source.startsWith("extInput:hdmi", ignoreCase = true)

        val isPlaying = !isTvInput && (
            state.equals("PLAYING", ignoreCase = true) ||
                state.equals("PLAY", ignoreCase = true)
            )
        val isPaused = !isTvInput && state.equals("PAUSED", ignoreCase = true)
        val isActiveMusic = !isTvInput && (isPlaying || isPaused || title.isNotBlank())

        val sourceLabel = friendlySource(source.ifBlank { uri })
        val artworkUrl = when {
            rawArtwork.isNotBlank() -> rawArtwork
            isActiveMusic && title.isNotBlank() -> fetchArtworkUrl(artist, title, album)
            else -> ""
        }

        NowPlayingInfo(
            speakerConnected = true,
            isPlaying = isPlaying,
            isPaused = isPaused,
            title = if (isActiveMusic) title.ifBlank { sourceLabel } else "",
            artist = if (isActiveMusic) artist else "",
            album = if (isActiveMusic) album else "",
            artworkUrl = if (isActiveMusic) artworkUrl else "",
            source = source,
            sourceLabel = sourceLabel,
            speakerName = "Home Speaker (HT-A9)",
            volume = volume,
            muted = muted,
            durationSec = if (isActiveMusic) durationSec else 0,
            positionSec = if (isActiveMusic) positionSec else 0,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    private fun parseSeconds(el: JsonElement?, isMsec: Boolean): Int {
        val prim = el as? JsonPrimitive ?: return 0
        val asLong = prim.longOrNull
        if (asLong != null && asLong > 0) {
            return if (isMsec) (asLong / 1000L).toInt() else asLong.toInt()
        }
        val str = prim.contentOrNull?.trim().orEmpty()
        if (str.contains(":")) {
            val parts = str.split(":").mapNotNull { it.toIntOrNull() }
            return when (parts.size) {
                2 -> parts[0] * 60 + parts[1]
                3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                else -> 0
            }
        }
        return 0
    }

    suspend fun togglePause(currentlyPaused: Boolean): Boolean = withContext(Dispatchers.IO) {
        val flag = !currentlyPaused
        postJson(
            "/sony/avContent",
            """{"method":"pausePlayingContent","id":10,"params":[{"output":""}],"version":"1.1"}"""
        ) != null || flag
    }

    suspend fun nextTrack(): Boolean = withContext(Dispatchers.IO) {
        postJson(
            "/sony/avContent",
            """{"method":"setPlayNextContent","id":11,"params":[{"output":""}],"version":"1.0"}"""
        ) != null
    }

    suspend fun previousTrack(): Boolean = withContext(Dispatchers.IO) {
        postJson(
            "/sony/avContent",
            """{"method":"setPlayPreviousContent","id":12,"params":[{"output":""}],"version":"1.0"}"""
        ) != null
    }

    suspend fun adjustVolume(delta: Int): Boolean = withContext(Dispatchers.IO) {
        val sign = if (delta >= 0) "+$delta" else "$delta"
        postJson(
            "/sony/audio",
            """{"method":"setAudioVolume","id":13,"params":[{"output":"","volume":"$sign"}],"version":"1.1"}"""
        ) != null
    }

    suspend fun toggleMute(currentlyMuted: Boolean): Boolean = withContext(Dispatchers.IO) {
        val next = if (currentlyMuted) "off" else "on"
        postJson(
            "/sony/audio",
            """{"method":"setAudioMute","id":14,"params":[{"output":"","mute":"$next"}],"version":"1.1"}"""
        ) != null
    }

    private fun postJson(path: String, body: String): JsonObject? {
        return runCatching {
            val req = Request.Builder()
                .url("${baseUrl()}$path")
                .post(body.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val text = resp.body?.string().orEmpty()
                if (text.isBlank()) return null
                json.parseToJsonElement(text).jsonObject
            }
        }.getOrNull()
    }

    private fun fetchArtworkUrl(artist: String, title: String, album: String = ""): String {
        val key = "${artist.lowercase()}|${title.lowercase()}|${album.lowercase()}"
        artworkCache[key]?.let { return it }
        val now = System.currentTimeMillis()
        val missUntil = artworkMissUntil[key]
        if (missUntil != null && now < missUntil) return ""

        val raw = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ")
        val cleaned = cleanDownloadedTrackText(raw)
        if (cleaned.isBlank()) return ""

        val cleanedTitle = cleanDownloadedTrackText(title)
        val cleanedAlbum = cleanDownloadedTrackText(album)

        // Downloaded files often put artist, title and upload labels into one field.
        // Try the complete text first, then progressively shorter leading phrases and album fallback.
        val words = cleaned.split(' ').filter { it.length > 1 }
        val queries = buildList {
            add(cleaned)
            if (cleanedAlbum.isNotBlank() && cleanedTitle.isNotBlank()) {
                add("$cleanedTitle $cleanedAlbum")
            }
            for (count in listOf(6, 5, 4, 3)) {
                if (words.size > count) add(words.take(count).joinToString(" "))
            }
        }.distinct().take(5)

        val sourceTokens = searchableTokens("$cleaned $cleanedAlbum")
        var bestScore = 0
        var bestArtwork = ""
        for (query in queries) {
            val results = searchItunes(query)
            for (item in results) {
                val track = item["trackName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val resultArtist = item["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val resultAlbum = item["collectionName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val trackTokens = searchableTokens(track)
                if (trackTokens.isNotEmpty() && trackTokens.intersect(sourceTokens).isEmpty()) continue

                val resultTokens = searchableTokens("$track $resultArtist $resultAlbum")
                val score = resultTokens.intersect(sourceTokens).size * 10 +
                    trackTokens.intersect(sourceTokens).size * 8
                if (score > bestScore) {
                    val art100 = item["artworkUrl100"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (art100.isNotBlank()) {
                        bestScore = score
                        bestArtwork = art100.replace("100x100bb", "600x600bb")
                    }
                }
            }
            if (bestScore >= 28) break
        }

        if (bestArtwork.isNotBlank()) {
            artworkCache[key] = bestArtwork
            artworkMissUntil.remove(key)
        } else {
            artworkMissUntil[key] = now + 30_000L
        }
        return bestArtwork
    }

    private fun searchItunes(query: String): List<JsonObject> = runCatching {
        val enc = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://itunes.apple.com/search?term=$enc&media=music&entity=song&limit=8")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            root["results"]?.jsonArray?.mapNotNull { it as? JsonObject }.orEmpty()
        }
    }.getOrDefault(emptyList())

    private fun cleanDownloadedTrackText(value: String): String = value
        .replace(Regex("(?i)\\.(mp3|m4a|aac|flac|wav|ogg)$"), "")
        .replace('_', ' ')
        .replace(Regex("(?i)\\b(official\\s*(music\\s*)?(video|audio)|lyrics?|lyric\\s*video|visualizer|music\\s*video|hd|4k)\\b"), " ")
        .replace(Regex("[\\[\\]{}()]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim(' ', '-', '–', '—')

    private fun searchableTokens(value: String): Set<String> = value
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), " ")
        .split(' ')
        .filter { it.length > 2 && it !in ARTWORK_STOP_WORDS }
        .toSet()

    private fun friendlySource(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower.contains("airplay") -> "AirPlay"
            lower.contains("spotify") -> "Spotify"
            lower.contains("cast") || lower.contains("chromecast") -> "Chromecast"
            lower.contains("bt") || lower.contains("bluetooth") -> "Bluetooth"
            lower.contains("dlna") || lower.contains("netservice") -> "Network Audio"
            lower.contains("extinput:tv") -> "TV eARC"
            else -> "Home Speaker"
        }
    }

    companion object {
        private val ARTWORK_STOP_WORDS = setOf(
            "the", "and", "with", "feat", "featuring", "from", "official",
            "video", "audio", "music", "lyrics", "live", "version", "remix"
        )
    }
}
