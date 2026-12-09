package com.acetv.os.airplay

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.provider.Settings
import android.util.Base64
import android.util.Log
import com.acetv.os.model.NowPlayingInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Built-in AirPlay 1 (RAOP / AirTunes) Home Speaker receiver for ACE TV OS.
 *
 * When enabled in TV Settings, advertises `_raop._tcp.` via Android NsdManager so any
 * iPhone, iPad, or Mac on the LAN can AirPlay audio directly to ACE TV OS. Audio is
 * decoded in-process (PCM L16 + ALAC) and played through Android's AudioTrack (which
 * routes to the TV's eARC speakers), while live DMAP track metadata and album artwork
 * flow straight into ACE TV OS's Home & Slideshow Now Playing overlays.
 */
class AirPlaySpeakerReceiver(private val context: Context) {

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private val activeAudioSession = AtomicReference<RtspSession?>(null)
    private val openSessions = java.util.Collections.synchronizedSet(mutableSetOf<RtspSession>())
    private val macBytes: ByteArray by lazy { deriveDeterministicMacBytes() }
    private val rsaPrivateKey: PrivateKey by lazy { loadAirPortPrivateKey() }

    @Volatile
    private var currentSpeakerName: String = DEFAULT_SPEAKER_NAME

    private val _statusText = MutableStateFlow("Off")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _nowPlaying = MutableStateFlow(NowPlayingInfo())
    val nowPlaying: StateFlow<NowPlayingInfo> = _nowPlaying.asStateFlow()

    val isStreaming: Boolean
        get() {
            val np = _nowPlaying.value
            return np.isPlaying || np.isPaused
        }

    fun reconfigure(enabled: Boolean, speakerName: String) {
        val cleanName = speakerName.trim().ifBlank { DEFAULT_SPEAKER_NAME }
        if (!enabled) {
            stop()
            return
        }
        if (running.get() && currentSpeakerName == cleanName) {
            return
        }
        stop()
        start(cleanName)
    }

    fun start(speakerName: String = DEFAULT_SPEAKER_NAME) {
        if (!running.compareAndSet(false, true)) return
        currentSpeakerName = speakerName.trim().ifBlank { DEFAULT_SPEAKER_NAME }
        _statusText.value = "Starting..."

        val sock = runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(DEFAULT_RAOP_PORT))
            }
        }.getOrElse {
            runCatching {
                ServerSocket(0).apply { reuseAddress = true }
            }.getOrNull()
        }

        if (sock == null) {
            running.set(false)
            _statusText.value = "Port unavailable"
            Log.e(TAG, "Failed to bind RAOP RTSP server socket")
            return
        }

        serverSocket = sock
        val port = sock.localPort
        Log.i(TAG, "Starting RAOP AirPlay speaker '$currentSpeakerName' on port $port")

        registerMdns(currentSpeakerName, port)

        acceptThread = Thread({
            while (running.get()) {
                val client = runCatching { sock.accept() }.getOrNull() ?: break
                if (!running.get()) {
                    runCatching { client.close() }
                    break
                }
                val session = RtspSession(client, currentSpeakerName)
                openSessions.add(session)
                Thread({
                    try {
                        session.run()
                    } catch (e: Exception) {
                        Log.w(TAG, "RTSP session ended: ${e.message}")
                    } finally {
                        openSessions.remove(session)
                        if (activeAudioSession.compareAndSet(session, null)) {
                            clearPlaybackState()
                        }
                        session.close()
                    }
                }, "AceAirPlay-RTSP").apply {
                    isDaemon = true
                    start()
                }
            }
        }, "AceAirPlay-Accept").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) {
            _statusText.value = "Off"
            return
        }
        unregisterMdns()
        activeAudioSession.getAndSet(null)?.close()
        synchronized(openSessions) {
            openSessions.toList().forEach { it.close() }
            openSessions.clear()
        }
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread?.interrupt()
        acceptThread = null
        clearPlaybackState()
        _statusText.value = "Off"
        Log.i(TAG, "Stopped RAOP AirPlay speaker")
    }

    private fun clearPlaybackState() {
        _nowPlaying.value = NowPlayingInfo()
        if (running.get()) {
            _statusText.value = "Ready · $currentSpeakerName"
        }
    }

    private fun registerMdns(speakerName: String, port: Int) {
        val manager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        if (manager == null) {
            _statusText.value = "mDNS unavailable"
            return
        }
        nsdManager = manager

        val macHex = macBytes.joinToString("") { String.format("%02X", it.toInt() and 0xFF) }
        val info = NsdServiceInfo().apply {
            serviceName = "$macHex@$speakerName"
            serviceType = "_raop._tcp."
            setPort(port)
            setAttribute("txtvers", "1")
            setAttribute("ch", "2")
            setAttribute("cn", "0,1")
            setAttribute("da", "true")
            setAttribute("et", "0,1")
            setAttribute("md", "0,1,2")
            setAttribute("pw", "false")
            setAttribute("sr", "44100")
            setAttribute("ss", "16")
            setAttribute("tp", "UDP")
            setAttribute("vn", "65537")
            setAttribute("vs", "105.1")
            setAttribute("am", "AirPort4,107")
            setAttribute("sf", "0x4")
            setAttribute("sv", "false")
        }

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                Log.i(TAG, "Registered mDNS AirPlay speaker: ${serviceInfo.serviceName} on port $port")
                if (running.get() && !isStreaming) {
                    _statusText.value = "Ready · $speakerName"
                }
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "mDNS registration failed (code=$errorCode)")
                _statusText.value = "Discovery error ($errorCode)"
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                Log.i(TAG, "Unregistered mDNS AirPlay speaker: ${serviceInfo.serviceName}")
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.w(TAG, "mDNS unregistration failed (code=$errorCode)")
            }
        }
        registrationListener = listener
        runCatching {
            manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            Log.e(TAG, "registerService threw", it)
            _statusText.value = "Discovery error"
        }
    }

    private fun unregisterMdns() {
        val manager = nsdManager
        val listener = registrationListener
        registrationListener = null
        if (manager != null && listener != null) {
            runCatching { manager.unregisterService(listener) }
        }
    }

    private fun deriveDeterministicMacBytes(): ByteArray {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "acetvos-default" }
        val hash = MessageDigest.getInstance("SHA-256").digest("acetv-raop-$androidId".toByteArray())
        // Locally administered unicast MAC (bit 1 set, bit 0 clear)
        val b0 = ((hash[0].toInt() and 0xFE) or 0x02).toByte()
        return byteArrayOf(b0, hash[1], hash[2], hash[3], hash[4], hash[5])
    }

    private fun loadAirPortPrivateKey(): PrivateKey {
        val der = Base64.decode(AIRPORT_RSA_PKCS8_B64, Base64.DEFAULT)
        return KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(der))
    }

    private fun decodeUnpaddedBase64(raw: String): ByteArray {
        val cleaned = raw.trim().replace("\r", "").replace("\n", "")
        val pad = (4 - (cleaned.length % 4)) % 4
        val padded = cleaned + "=".repeat(pad)
        return Base64.decode(padded, Base64.DEFAULT)
    }

    private fun signAppleChallenge(challengeB64: String, localAddrBytes: ByteArray): String {
        val challenge = decodeUnpaddedBase64(challengeB64)
        val out = ByteArrayOutputStream(48)
        out.write(challenge)
        out.write(localAddrBytes)
        out.write(macBytes)
        while (out.size() < 32) {
            out.write(0)
        }
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, rsaPrivateKey)
        val encrypted = cipher.doFinal(out.toByteArray())
        return Base64.encodeToString(encrypted, Base64.NO_WRAP).trimEnd('=')
    }

    private fun decryptRsaAesKey(rsaKeyB64: String): ByteArray? = runCatching {
        val encrypted = decodeUnpaddedBase64(rsaKeyB64)
        val cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-1AndMGF1Padding")
        cipher.init(Cipher.DECRYPT_MODE, rsaPrivateKey)
        cipher.doFinal(encrypted)
    }.onFailure {
        Log.e(TAG, "Failed to decrypt rsaaeskey", it)
    }.getOrNull()

    private inner class RtspSession(
        private val socket: Socket,
        private val speakerName: String
    ) {
        private val closed = AtomicBoolean(false)
        private var codec: AudioCodec = AudioCodec.PCM
        private var alacDecoder: AlacDecoder = AlacDecoder()
        private var aesKey: ByteArray? = null
        private var aesIv: ByteArray? = null

        private var audioSocket: DatagramSocket? = null
        private var controlSocket: DatagramSocket? = null
        private var timingSocket: DatagramSocket? = null
        private var audioTrack: AudioTrack? = null
        private var audioThread: Thread? = null
        private var timingThread: Thread? = null

        @Volatile
        private var currentVolumeDb: Float = -6f

        @Volatile
        private var trackTitle: String = ""

        @Volatile
        private var trackArtist: String = ""

        @Volatile
        private var trackAlbum: String = ""

        @Volatile
        private var artworkUrl: String = ""

        @Volatile
        private var durationSec: Int = 0

        @Volatile
        private var positionSec: Int = 0

        @Volatile
        private var isPlaying: Boolean = false

        @Volatile
        private var isPaused: Boolean = false

        fun run() {
            if (closed.get() || socket.isClosed) return
            runCatching { socket.tcpNoDelay = true }
            val input = BufferedInputStream(socket.getInputStream(), 16384)
            val output = socket.getOutputStream()

            while (!closed.get() && running.get()) {
                val requestLine = readLine(input) ?: break
                if (requestLine.isBlank()) continue

                val parts = requestLine.split(" ")
                if (parts.size < 2) continue
                val method = parts[0].uppercase()

                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = readLine(input) ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val k = line.substring(0, colon).trim().lowercase()
                        val v = line.substring(colon + 1).trim()
                        headers[k] = v
                    }
                }

                val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 16 * 1024 * 1024) ?: 0
                val body = if (contentLength > 0) readExact(input, contentLength) else ByteArray(0)
                val cseq = headers["cseq"] ?: "1"
                Log.i(TAG, "RTSP << $method (cseq=$cseq, len=$contentLength)")

                when (method) {
                    "OPTIONS" -> {
                        val extra = mutableMapOf(
                            "Public" to "ANNOUNCE, SETUP, RECORD, PAUSE, FLUSH, TEARDOWN, OPTIONS, GET_PARAMETER, SET_PARAMETER, POST, GET"
                        )
                        val challenge = headers["apple-challenge"]
                        if (!challenge.isNullOrBlank()) {
                            runCatching {
                                signAppleChallenge(challenge, socket.localAddress.address)
                            }.onSuccess { resp ->
                                extra["Apple-Response"] = resp
                            }.onFailure {
                                Log.e(TAG, "Apple-Challenge signing failed", it)
                            }
                        }
                        writeResponse(output, cseq, extraHeaders = extra)
                    }

                    "ANNOUNCE" -> {
                        parseSdp(String(body, Charsets.UTF_8))
                        writeResponse(output, cseq)
                    }

                    "SETUP" -> {
                        val prev = activeAudioSession.getAndSet(this)
                        if (prev != null && prev !== this) {
                            prev.close()
                        }
                        val transport = headers["transport"].orEmpty()
                        val clientCtrlPort = extractTransportPort(transport, "control_port")
                        val clientTimingPort = extractTransportPort(transport, "timing_port")

                        openUdpSockets()
                        val serverPort = audioSocket?.localPort ?: 6000
                        val ctrlPort = controlSocket?.localPort ?: 6001
                        val timPort = timingSocket?.localPort ?: 6002

                        val respTransport = buildString {
                            append("RTP/AVP/UDP;unicast;mode=record")
                            append(";server_port=").append(serverPort)
                            append(";control_port=").append(ctrlPort)
                            append(";timing_port=").append(timPort)
                            if (clientCtrlPort > 0) append(";client_control_port=").append(clientCtrlPort)
                            if (clientTimingPort > 0) append(";client_timing_port=").append(clientTimingPort)
                        }

                        writeResponse(
                            output, cseq,
                            extraHeaders = mapOf(
                                "Transport" to respTransport,
                                "Session" to "1",
                                "Audio-Jack-Status" to "connected; type=analog"
                            )
                        )
                    }

                    "RECORD" -> {
                        startAudioPipeline()
                        isPlaying = true
                        isPaused = false
                        publishNowPlaying()
                        writeResponse(
                            output, cseq,
                            extraHeaders = mapOf("Audio-Latency" to "11025")
                        )
                    }

                    "SET_PARAMETER" -> {
                        val contentType = headers["content-type"].orEmpty().lowercase()
                        when {
                            contentType.startsWith("text/parameters") -> handleTextParameters(String(body, Charsets.UTF_8))
                            contentType.startsWith("application/x-dmap-tagged") -> handleDmapMetadata(body)
                            contentType.startsWith("image/") -> handleArtwork(body)
                        }
                        writeResponse(output, cseq)
                    }

                    "GET_PARAMETER" -> {
                        val volBody = "volume: $currentVolumeDb\r\n".toByteArray(Charsets.UTF_8)
                        writeResponse(
                            output, cseq,
                            extraHeaders = mapOf("Content-Type" to "text/parameters"),
                            body = volBody
                        )
                    }

                    "FLUSH" -> {
                        runCatching {
                            audioTrack?.let { tr ->
                                if (tr.playState == AudioTrack.PLAYSTATE_PLAYING) {
                                    tr.pause()
                                    tr.flush()
                                    tr.play()
                                }
                            }
                        }
                        writeResponse(output, cseq)
                    }

                    "PAUSE" -> {
                        isPlaying = false
                        isPaused = true
                        runCatching { audioTrack?.pause() }
                        publishNowPlaying()
                        writeResponse(output, cseq)
                    }

                    "TEARDOWN" -> {
                        writeResponse(output, cseq, extraHeaders = mapOf("Connection" to "close"))
                        break
                    }

                    "POST", "GET" -> {
                        // Feedback / keep-alive requests
                        writeResponse(output, cseq)
                    }

                    else -> {
                        writeResponse(output, cseq)
                    }
                }
            }
        }

        private fun parseSdp(sdp: String) {
            codec = AudioCodec.PCM
            aesKey = null
            aesIv = null
            for (rawLine in sdp.lineSequence()) {
                val line = rawLine.trim()
                when {
                    line.startsWith("a=rtpmap:96", ignoreCase = true) -> {
                        codec = if (line.contains("AppleLossless", ignoreCase = true)) {
                            AudioCodec.ALAC
                        } else {
                            AudioCodec.PCM
                        }
                    }

                    line.startsWith("a=fmtp:96", ignoreCase = true) -> {
                        val fmtpArgs = line.substringAfter("a=fmtp:96").trim()
                        if (fmtpArgs.isNotBlank()) {
                            alacDecoder = AlacDecoder.fromFmtp(fmtpArgs)
                        }
                    }

                    line.startsWith("a=rsaaeskey:", ignoreCase = true) -> {
                        val keyB64 = line.substringAfter("a=rsaaeskey:").trim()
                        aesKey = decryptRsaAesKey(keyB64)
                    }

                    line.startsWith("a=aesiv:", ignoreCase = true) -> {
                        val ivB64 = line.substringAfter("a=aesiv:").trim()
                        aesIv = runCatching { decodeUnpaddedBase64(ivB64) }.getOrNull()
                    }
                }
            }
            Log.i(TAG, "AirPlay ANNOUNCE codec=$codec frameLen=${alacDecoder.frameLength} encrypted=${aesKey != null && aesIv != null}")
        }

        private fun openUdpSockets() {
            closeUdpSockets()
            audioSocket = DatagramSocket(0).apply { receiveBufferSize = 262144 }
            controlSocket = DatagramSocket(0)
            timingSocket = DatagramSocket(0)

            // Respond to AirPlay NTP timing sync pings so iOS/macOS maintains a steady clock
            val timSock = timingSocket
            timingThread = Thread({
                val buf = ByteArray(64)
                val pkt = DatagramPacket(buf, buf.size)
                while (!closed.get() && timSock != null && !timSock.isClosed) {
                    runCatching {
                        timSock.receive(pkt)
                        if (pkt.length >= 32 && (buf[1].toInt() and 0x7F) == 0x52) {
                            val reply = ByteArray(32)
                            reply[0] = 0x80.toByte()
                            reply[1] = 0xD3.toByte()
                            reply[2] = buf[2]
                            reply[3] = buf[3]
                            // Copy sender's transmit timestamp into reference timestamp (bytes 8..15)
                            System.arraycopy(buf, 24, reply, 8, 8)
                            val ntp = currentNtpTimestamp()
                            writeLongBE(reply, 16, ntp)
                            writeLongBE(reply, 24, ntp)
                            timSock.send(DatagramPacket(reply, reply.size, pkt.address, pkt.port))
                        }
                    }
                }
            }, "AceAirPlay-Timing").apply {
                isDaemon = true
                start()
            }
        }

        private fun startAudioPipeline() {
            if (audioThread != null) return
            val sampleRate = 44100
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(16384)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 3)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            applyVolumeToTrack(track, currentVolumeDb)
            track.play()
            audioTrack = track

            val sock = audioSocket ?: return
            val keySpec = aesKey?.let { SecretKeySpec(it, "AES") }
            val ivSpec = aesIv?.let { IvParameterSpec(it) }
            val aesCipher = if (keySpec != null && ivSpec != null) {
                Cipher.getInstance("AES/CBC/NoPadding")
            } else null

            audioThread = Thread({
                val packetBuf = ByteArray(8192)
                val packet = DatagramPacket(packetBuf, packetBuf.size)
                val pcmOut = ShortArray(8192)

                while (!closed.get() && !sock.isClosed) {
                    val ok = runCatching {
                        sock.receive(packet)
                        true
                    }.getOrDefault(false)
                    if (!ok) break

                    val len = packet.length
                    if (len <= 12) continue
                    val payloadType = packetBuf[1].toInt() and 0x7F
                    if (payloadType != 96) continue

                    val payloadOffset = 12
                    val payloadLen = len - payloadOffset

                    if (aesCipher != null && keySpec != null && ivSpec != null) {
                        val blockLen = (payloadLen / 16) * 16
                        if (blockLen > 0) {
                            runCatching {
                                aesCipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec)
                                aesCipher.doFinal(packetBuf, payloadOffset, blockLen, packetBuf, payloadOffset)
                            }
                        }
                    }

                    val shortsCount = when (codec) {
                        AudioCodec.PCM -> {
                            val count = (payloadLen / 2).coerceAtMost(pcmOut.size)
                            for (i in 0 until count) {
                                val hi = packetBuf[payloadOffset + i * 2].toInt()
                                val lo = packetBuf[payloadOffset + i * 2 + 1].toInt() and 0xFF
                                pcmOut[i] = ((hi shl 8) or lo).toShort()
                            }
                            count
                        }

                        AudioCodec.ALAC -> {
                            alacDecoder.decodeFrame(packetBuf, payloadOffset, payloadLen, pcmOut)
                        }
                    }

                    if (shortsCount > 0) {
                        runCatching {
                            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                                track.play()
                            }
                            track.write(pcmOut, 0, shortsCount)
                        }
                    }
                }
            }, "AceAirPlay-Audio").apply {
                priority = Thread.MAX_PRIORITY
                isDaemon = true
                start()
            }
        }

        private fun handleTextParameters(text: String) {
            for (rawLine in text.lineSequence()) {
                val line = rawLine.trim()
                when {
                    line.startsWith("volume:", ignoreCase = true) -> {
                        val vol = line.substringAfter(":").trim().toFloatOrNull()
                        if (vol != null) {
                            currentVolumeDb = vol
                            audioTrack?.let { applyVolumeToTrack(it, vol) }
                            publishNowPlaying()
                        }
                    }

                    line.startsWith("progress:", ignoreCase = true) -> {
                        val nums = line.substringAfter(":").trim().split("/").mapNotNull { it.trim().toLongOrNull() }
                        if (nums.size == 3) {
                            val start = nums[0]
                            val curr = nums[1]
                            val end = nums[2]
                            if (end > start) {
                                durationSec = ((end - start) / 44100L).toInt().coerceAtLeast(0)
                                positionSec = ((curr - start) / 44100L).toInt().coerceIn(0, durationSec.coerceAtLeast(0))
                                publishNowPlaying()
                            }
                        }
                    }
                }
            }
        }

        private fun handleDmapMetadata(bytes: ByteArray) {
            val tags = parseDmap(bytes)
            val newTitle = tags["minm"]?.trim().orEmpty()
            val newArtist = tags["asar"]?.trim().orEmpty()
            val newAlbum = tags["asal"]?.trim().orEmpty()
            if (newTitle.isNotBlank() || newArtist.isNotBlank() || newAlbum.isNotBlank()) {
                if (newTitle.isNotBlank() && newTitle != trackTitle) {
                    // Clear stale artwork when track changes until new artwork arrives (or iTunes fallback fills it)
                    artworkUrl = ""
                }
                if (newTitle.isNotBlank()) trackTitle = newTitle
                trackArtist = newArtist
                trackAlbum = newAlbum
                publishNowPlaying()
            }
        }

        private fun handleArtwork(bytes: ByteArray) {
            if (bytes.size < 16) return
            val ext = if (bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte()) "png" else "jpg"
            val dir = File(context.cacheDir, "airplay-art").apply { mkdirs() }
            // Keep only the latest artwork file so cache never grows
            dir.listFiles()?.forEach { runCatching { it.delete() } }
            val file = File(dir, "art-${System.currentTimeMillis()}.$ext")
            val saved = runCatching {
                FileOutputStream(file).use { it.write(bytes) }
                true
            }.getOrDefault(false)
            if (saved) {
                artworkUrl = file.toURI().toString()
                publishNowPlaying()
            }
        }

        private fun publishNowPlaying() {
            val volPct = when {
                currentVolumeDb <= -144f -> 0
                currentVolumeDb >= 0f -> 100
                else -> (((currentVolumeDb + 30f) / 30f) * 100f).roundToInt().coerceIn(0, 100)
            }
            val muted = currentVolumeDb <= -144f
            val effectiveTitle = trackTitle.ifBlank { "AirPlay Audio" }
            _nowPlaying.value = NowPlayingInfo(
                speakerConnected = true,
                isPlaying = isPlaying,
                isPaused = isPaused,
                title = if (isPlaying || isPaused) effectiveTitle else "",
                artist = if (isPlaying || isPaused) trackArtist else "",
                album = if (isPlaying || isPaused) trackAlbum else "",
                artworkUrl = if (isPlaying || isPaused) artworkUrl else "",
                source = "aceAirPlay",
                sourceLabel = "AirPlay",
                speakerName = speakerName,
                volume = volPct,
                muted = muted,
                durationSec = durationSec,
                positionSec = positionSec,
                updatedAtMs = System.currentTimeMillis()
            )
            _statusText.value = when {
                isPlaying -> "Playing · $effectiveTitle"
                isPaused -> "Paused · $effectiveTitle"
                else -> "Ready · $speakerName"
            }
        }

        private fun applyVolumeToTrack(track: AudioTrack, db: Float) {
            val gain = when {
                db <= -144f -> 0f
                db >= 0f -> 1f
                else -> 10.0.pow(db / 20.0).toFloat().coerceIn(0f, 1f)
            }
            runCatching { track.setVolume(gain) }
        }

        private fun closeUdpSockets() {
            runCatching { audioSocket?.close() }
            runCatching { controlSocket?.close() }
            runCatching { timingSocket?.close() }
            audioSocket = null
            controlSocket = null
            timingSocket = null
        }

        fun close() {
            if (!closed.compareAndSet(false, true)) return
            closeUdpSockets()
            runCatching {
                audioTrack?.stop()
                audioTrack?.release()
            }
            audioTrack = null
            audioThread?.interrupt()
            timingThread?.interrupt()
            runCatching { socket.close() }
        }
    }

    private fun parseDmap(bytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        parseDmapRange(bytes, 0, bytes.size, result)
        return result
    }

    private fun parseDmapRange(bytes: ByteArray, start: Int, end: Int, out: MutableMap<String, String>) {
        var pos = start
        while (pos + 8 <= end) {
            val tag = String(bytes, pos, 4, Charsets.US_ASCII)
            val len = ByteBuffer.wrap(bytes, pos + 4, 4).order(ByteOrder.BIG_ENDIAN).int
            pos += 8
            if (len < 0 || pos + len > end) break
            if (tag == "mlit" || tag == "mcon" || tag == "mdcl") {
                parseDmapRange(bytes, pos, pos + len, out)
            } else if (tag == "minm" || tag == "asar" || tag == "asal") {
                out[tag] = String(bytes, pos, len, Charsets.UTF_8)
            }
            pos += len
        }
    }

    private fun extractTransportPort(transport: String, key: String): Int {
        val regex = Regex("$key=(\\d+)", RegexOption.IGNORE_CASE)
        return regex.find(transport)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    private fun readLine(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream(128)
        while (true) {
            val b = input.read()
            if (b == -1) return if (baos.size() == 0) null else baos.toString("UTF-8")
            if (b == '\n'.code) break
            if (b != '\r'.code) baos.write(b)
        }
        return baos.toString("UTF-8")
    }

    private fun readExact(input: BufferedInputStream, length: Int): ByteArray {
        val buf = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(buf, read, length - read)
            if (n <= 0) break
            read += n
        }
        return buf
    }

    private fun writeResponse(
        output: OutputStream,
        cseq: String,
        status: String = "200 OK",
        extraHeaders: Map<String, String> = emptyMap(),
        body: ByteArray = ByteArray(0)
    ) {
        val sb = StringBuilder()
        sb.append("RTSP/1.0 ").append(status).append("\r\n")
        sb.append("Server: AirTunes/130.14\r\n")
        sb.append("CSeq: ").append(cseq).append("\r\n")
        for ((k, v) in extraHeaders) {
            sb.append(k).append(": ").append(v).append("\r\n")
        }
        if (body.isNotEmpty()) {
            sb.append("Content-Length: ").append(body.size).append("\r\n")
        }
        sb.append("\r\n")
        output.write(sb.toString().toByteArray(Charsets.US_ASCII))
        if (body.isNotEmpty()) {
            output.write(body)
        }
        output.flush()
    }

    private fun currentNtpTimestamp(): Long {
        val ms = System.currentTimeMillis()
        val secs = (ms / 1000L) + 2208988800L
        val frac = ((ms % 1000L) * 0x100000000L) / 1000L
        return (secs shl 32) or (frac and 0xFFFFFFFFL)
    }

    private fun writeLongBE(buf: ByteArray, offset: Int, value: Long) {
        for (i in 0..7) {
            buf[offset + i] = ((value ushr ((7 - i) * 8)) and 0xFF).toByte()
        }
    }

    private enum class AudioCodec { PCM, ALAC }

    companion object {
        private const val TAG = "AceAirPlaySpeaker"
        private const val DEFAULT_RAOP_PORT = 5000
        const val DEFAULT_SPEAKER_NAME = "ACE Home Speaker"
        val SPEAKER_NAME_PRESETS = listOf(
            "ACE Home Speaker",
            "Living Room Speaker",
            "Family Room Speaker",
            "ACE TV Speaker"
        )

        // Standard AirPort Express RAOP RSA-2048 private key (PKCS#8 DER, Base64)
        private const val AIRPORT_RSA_PKCS8_B64 =
            "MIIEvwIBADANBgkqhkiG9w0BAQEFAASCBKkwggSlAgEAAoIBAQDn10TyouJ4i2wfVaCOtwVEqPp5" +
                "RaqL5sYs5fUcvdTcaEL+PRCD3S7ewb/UJS3ALm85i98OYUjqhIVeLkQtptYmZPZ0ofMEkpreT2iT" +
                "7y325xGox3oNkcnZgIIuUNEpIq/qQOqfDhTA92k4xfOIL8AyPdn+VRVfUbtZIcIBYp/XM1LV4u+q" +
                "v5ugSNe4E6K2dn9sPM8etM5nPQN7DS6jDF//6wb40Ird5AlXGpxon+8QcohV3Yz7movvXIlD7ztf" +
                "qhXd5pi+3fNZlgPrPm9hNyu2KPZVn1maeL9QBoeqf0l2wFYtQSlW+JieGKY1W9gVl4JeD8h1ND7H" +
                "ghF2Jc2/mER7AgMBAAECggEBAOXwDHL1d9YEuaTOQSKqhLAXQ+yZWs/Mf0qyfAsYf5BmW+NZ3xJZ" +
                "gY3u7XnTse+EXk3d2smhVTc7XicNjhMVABouUn1UzfkACldovJjURGs3u70Asp3YtTBiEzsqbnf0" +
                "7jJQViKQTacg+xwSwDmW2nE6BQYJjtvt7Pk20PqcvVkpq7Dto1eZUC+YlNy4/FaaiS0XeAMkorbD" +
                "Fm40ZwkTS4VAQbhncGtY/vKg25Ird2KLaOaWk8evQ78qc9C3Mjd6C6F7RPBR6b95hJ3LMzJXH9in" +
                "CTPC1gvexHmTSj2spAu28vN8Cp0HEG6tyLNpoD8vQciACY6K3UYkDaxozFNU82ECgYEA9+C/Wh5n" +
                "GDGai2IJwxcURARZ+XOFZhOxeuFQi7PmMW5rf0YtL31kQSuEt2vCPysMNWJFUnmyQ6n3MW+VgAez" +
                "TGH3aOLUTtX/KycoF+wys+STkpIo+ueOd0yg9169adWSAnmPEW42DGQ4sy4b2LncHjIy8NMJGIg8" +
                "xD743aIsNpECgYEA72//+ZTx5WRBqgA1/RmgyNbwI3jHBYDZxIQgeR30B8WR+26/yjIsMIbdkB/S" +
                "+uGuu2St9rt5/4BRvr0M2CCriYdABgGnsv6TkMrMmsq47Sv5HRhtj2lkPX7+D11W33V3otA16lQT" +
                "/JjY8/kI2gWaN52kscw48V1WCoPMMXFTyEsCgYEA0OuvvEAluoGMdXAjNDhOj2lvgE16oOd2TlB7" +
                "t9Pf78fWeMZoLT+tcTRBvurnJKCewJvcO8BwnJEz1Ins4qUa3QUxJ0kPkobRc8ikBU3CCldcfkwM" +
                "mDT0od6HSRej5ADq+IUGLbXLfjQ2iecR91/ng9fhkZL9dpzVQr6kuQEH7NECgYB/QBjcfeopLaUw" +
                "QjhvMQWgd4rcbz3mkNordMUFWYPt9XRmGi/Xt96AU8zA4gjwyKxib1l9PZnSzlGjezmuS36e8sB1" +
                "8L89g8rNMtqWkZLCiZI1glwH0c0yWaGQbNzUmcthPiLJTLHqlxkGYJ3xsPSLBj8XNyA0NpSZtf35" +
                "cO9EDQKBgQCQTukg+UTvWq98lCCgD16bSAgsC4Tg+7XdoqImd9+3uEiNsr7mTJvdPKxm+jIOdvcc" +
                "4q8icru9dsq5TghKDEHZsHcdxjNAwazPWonaAbQ3mG8mnPDCFuFeoUoDjNppKvDrbbAOeIArkyUg" +
                "TS0gAoo/jLE0aOgPZBiOEEa6G+RYpg=="
    }
}
