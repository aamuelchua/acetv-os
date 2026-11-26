package com.acetv.os.server

import android.content.Context
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.util.Log
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight RFC 6762 mDNS (Bonjour) responder that advertises `<hostname>.local`
 * (e.g. `acetvos.local`) directly from Android TV so iPhones, Macs, iPads, Windows,
 * and Android devices on the LAN can reach the Companion Web App at `http://acetvos.local:8080`.
 */
class MdnsHostnameResponder(
    private val context: Context,
    private val hostname: String = "acetvos",
    private val httpPort: Int = 8080,
    private val getIpAddress: () -> String
) {
    private val fqdn = "${hostname.lowercase().trimEnd('.')}.local"
    private val serviceType = "_http._tcp.local"
    private val serviceInstance = "ACE TV OS._http._tcp.local"
    private val running = AtomicBoolean(false)

    private var socket: MulticastSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var workerThread: Thread? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return

        runCatching {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifi?.createMulticastLock("acetvos_mdns_lock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        workerThread = Thread({
            runLoop()
        }, "AceTv-mDNS-Responder").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        runCatching { socket?.close() }
        socket = null
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
        workerThread?.interrupt()
        workerThread = null
    }

    private fun runLoop() {
        val group = InetAddress.getByName("224.0.0.251")
        val mdnsSock = runCatching {
            MulticastSocket(null).apply {
                reuseAddress = true
                bind(InetSocketAddress(InetAddress.getByName("0.0.0.0"), 5353))
                timeToLive = 255
                soTimeout = 0
            }
        }.onFailure {
            Log.w("AceTvMdns", "Failed to bind IPv4 mDNS socket on 5353: ${it.message}")
        }.getOrNull() ?: return

        // Bind socket to active Android Network so netd assigns the proper fwmark for multicast TX
        runCatching {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.activeNetwork?.bindSocket(mdnsSock)
        }.onFailure {
            Log.w("AceTvMdns", "activeNetwork.bindSocket failed: ${it.message}")
        }

        socket = mdnsSock

        // Join mDNS multicast group on every active non-loopback IPv4 interface (Ethernet + Wi-Fi)
        val localIp = getIpAddress().trim()
        var preferredNif: NetworkInterface? = null
        var joinedAny = false
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback || !nif.supportsMulticast()) continue
                val v4Addrs = nif.inetAddresses.toList().filterIsInstance<Inet4Address>().filterNot { it.isLoopbackAddress }
                if (v4Addrs.isNotEmpty()) {
                    if (v4Addrs.any { it.hostAddress == localIp } || preferredNif == null) {
                        preferredNif = nif
                    }
                    runCatching {
                        mdnsSock.joinGroup(InetSocketAddress(group, 5353), nif)
                        joinedAny = true
                        Log.i("AceTvMdns", "Joined 224.0.0.251 on ${nif.name}")
                    }.onFailure {
                        Log.w("AceTvMdns", "joinGroup failed on ${nif.name}: ${it.message}")
                    }
                }
            }
        }
        preferredNif?.let { nif ->
            runCatching { mdnsSock.networkInterface = nif }
                .onFailure { Log.w("AceTvMdns", "setNetworkInterface failed: ${it.message}") }
        }
        if (!joinedAny) {
            @Suppress("DEPRECATION")
            runCatching { mdnsSock.joinGroup(group) }
                .onFailure { Log.w("AceTvMdns", "fallback joinGroup failed: ${it.message}") }
        }
        Log.i("AceTvMdns", "Advertising $fqdn -> $localIp on interface ${preferredNif?.name}")

        // Send initial RFC 6762 unsolicited announcements so LAN caches learn acetvos.local immediately
        sendAnnouncement(mdnsSock, group)
        Thread {
            runCatching {
                Thread.sleep(1500)
                if (running.get()) sendAnnouncement(mdnsSock, group)
            }
        }.apply { isDaemon = true; start() }

        val buf = ByteArray(4096)
        while (running.get()) {
            val packet = DatagramPacket(buf, buf.size)
            try {
                mdnsSock.receive(packet)
            } catch (e: Exception) {
                if (!running.get()) break
                Log.w("AceTvMdns", "receive error: ${e.message}")
                continue
            }

            runCatching {
                handlePacket(mdnsSock, group, packet.data, packet.length, packet.socketAddress as? InetSocketAddress)
            }.onFailure {
                Log.w("AceTvMdns", "handlePacket error: ${it.message}")
            }
        }
    }

    private fun sendAnnouncement(sock: MulticastSocket, group: InetAddress) {
        val ipv4 = resolveIpv4Bytes() ?: return
        val payload = buildAResponsePacket(ipv4)
        runCatching {
            sock.send(DatagramPacket(payload, payload.size, group, 5353))
            Log.i("AceTvMdns", "Sent announcement for $fqdn")
        }.onFailure {
            Log.w("AceTvMdns", "Announcement send failed: ${it.message}")
        }
    }

    private fun handlePacket(
        sock: MulticastSocket,
        group: InetAddress,
        data: ByteArray,
        length: Int,
        sender: InetSocketAddress?
    ) {
        if (length < 12) return
        val flags = ((data[2].toInt() and 0xFF) shl 8) or (data[3].toInt() and 0xFF)
        val isResponse = (flags and 0x8000) != 0
        if (isResponse) return

        val qdCount = ((data[4].toInt() and 0xFF) shl 8) or (data[5].toInt() and 0xFF)
        if (qdCount <= 0) return

        var offset = 12
        var wantsHostA = false
        var wantsHostAAAA = false
        var wantsHttpPtr = false
        var unicastRequested = false

        for (i in 0 until qdCount) {
            val (name, nextOffset) = readDnsName(data, length, offset) ?: return
            if (nextOffset + 4 > length) return
            val qType = ((data[nextOffset].toInt() and 0xFF) shl 8) or (data[nextOffset + 1].toInt() and 0xFF)
            val qClassRaw = ((data[nextOffset + 2].toInt() and 0xFF) shl 8) or (data[nextOffset + 3].toInt() and 0xFF)
            offset = nextOffset + 4

            val qu = (qClassRaw and 0x8000) != 0
            val cleanName = name.lowercase().trimEnd('.')

            if (cleanName == fqdn) {
                if (qu) unicastRequested = true
                when (qType) {
                    1, 255 -> wantsHostA = true // A or ANY
                    28 -> wantsHostAAAA = true  // AAAA
                }
            } else if (cleanName == serviceType && (qType == 12 || qType == 255)) {
                if (qu) unicastRequested = true
                wantsHttpPtr = true
            }
        }

        if (!wantsHostA && !wantsHostAAAA && !wantsHttpPtr) return
        val ipv4 = resolveIpv4Bytes() ?: return

        val response = when {
            wantsHttpPtr -> buildServicePtrResponse(ipv4)
            wantsHostA -> buildAResponsePacket(ipv4)
            wantsHostAAAA -> buildAaaaNegativeWithA(ipv4)
            else -> return
        }

        // Send multicast response (RFC 6762)
        runCatching {
            sock.send(DatagramPacket(response, response.size, group, 5353))
            Log.i("AceTvMdns", "Answered mDNS query for $fqdn (from ${sender?.address?.hostAddress})")
        }.onFailure {
            Log.w("AceTvMdns", "Multicast reply failed: ${it.message}")
        }
        // Also reply unicast if QU bit was set or sender used an ephemeral port
        if (sender != null && (unicastRequested || sender.port != 5353)) {
            runCatching {
                sock.send(DatagramPacket(response, response.size, sender.address, sender.port))
            }
        }
    }

    private fun resolveIpv4Bytes(): ByteArray? {
        val ipStr = getIpAddress().trim()
        val parts = ipStr.split(".")
        if (parts.size == 4) {
            val bytes = ByteArray(4)
            var ok = true
            for (i in 0..3) {
                val v = parts[i].toIntOrNull()
                if (v == null || v !in 0..255) {
                    ok = false
                    break
                }
                bytes[i] = v.toByte()
            }
            if (ok && !(bytes[0] == 127.toByte() && bytes[3] == 1.toByte())) return bytes
        }
        return null
    }

    private fun buildAResponsePacket(ipv4: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        // Header: ID=0, Flags=0x8400 (Response + Authoritative), QD=0, AN=1, NS=0, AR=0
        writeShort(out, 0x0000)
        writeShort(out, 0x8400)
        writeShort(out, 0)
        writeShort(out, 1)
        writeShort(out, 0)
        writeShort(out, 0)

        // Answer: acetvos.local. 120 IN A <ipv4> (cache-flush bit 0x8001)
        writeDnsName(out, fqdn)
        writeShort(out, 1)      // TYPE = A
        writeShort(out, 0x8001) // CLASS = IN + cache flush
        writeInt(out, 120)      // TTL = 120s
        writeShort(out, 4)      // RDLENGTH = 4
        out.write(ipv4)
        return out.toByteArray()
    }

    private fun buildAaaaNegativeWithA(ipv4: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        // Header: ID=0, Flags=0x8400, QD=0, AN=1 (NSEC stating only A exists), NS=0, AR=1 (A record)
        writeShort(out, 0x0000)
        writeShort(out, 0x8400)
        writeShort(out, 0)
        writeShort(out, 1)
        writeShort(out, 0)
        writeShort(out, 1)

        // Answer: NSEC record for acetvos.local. indicating only Type A (bit 1) exists
        val nsecRdata = ByteArrayOutputStream().apply {
            writeDnsName(this, fqdn)
            write(0)    // Window block 0
            write(1)    // Bitmap length 1
            write(0x40) // Bit 1 (A record) set -> 0100_0000
        }.toByteArray()

        writeDnsName(out, fqdn)
        writeShort(out, 47)     // TYPE = NSEC
        writeShort(out, 0x8001) // CLASS = IN + cache flush
        writeInt(out, 120)
        writeShort(out, nsecRdata.size)
        out.write(nsecRdata)

        // Additional: A record
        writeDnsName(out, fqdn)
        writeShort(out, 1)
        writeShort(out, 0x8001)
        writeInt(out, 120)
        writeShort(out, 4)
        out.write(ipv4)
        return out.toByteArray()
    }

    private fun buildServicePtrResponse(ipv4: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        // Header: ID=0, Flags=0x8400, QD=0, AN=1 (PTR), NS=0, AR=3 (SRV, TXT, A)
        writeShort(out, 0x0000)
        writeShort(out, 0x8400)
        writeShort(out, 0)
        writeShort(out, 1)
        writeShort(out, 0)
        writeShort(out, 3)

        // Answer: PTR _http._tcp.local -> ACE TV OS._http._tcp.local
        val ptrRdata = ByteArrayOutputStream().apply { writeDnsName(this, serviceInstance) }.toByteArray()
        writeDnsName(out, serviceType)
        writeShort(out, 12)     // PTR
        writeShort(out, 0x0001) // IN (shared record, no cache flush)
        writeInt(out, 120)
        writeShort(out, ptrRdata.size)
        out.write(ptrRdata)

        // Additional 1: SRV ACE TV OS._http._tcp.local -> acetvos.local:8080
        val srvRdata = ByteArrayOutputStream().apply {
            writeShort(this, 0)        // Priority
            writeShort(this, 0)        // Weight
            writeShort(this, httpPort) // Port
            writeDnsName(this, fqdn)
        }.toByteArray()
        writeDnsName(out, serviceInstance)
        writeShort(out, 33)     // SRV
        writeShort(out, 0x8001) // IN + cache flush
        writeInt(out, 120)
        writeShort(out, srvRdata.size)
        out.write(srvRdata)

        // Additional 2: TXT path=/
        val txtEntry = "path=/".toByteArray(Charsets.UTF_8)
        writeDnsName(out, serviceInstance)
        writeShort(out, 16)     // TXT
        writeShort(out, 0x8001)
        writeInt(out, 120)
        writeShort(out, txtEntry.size + 1)
        out.write(txtEntry.size)
        out.write(txtEntry)

        // Additional 3: A acetvos.local -> ipv4
        writeDnsName(out, fqdn)
        writeShort(out, 1)
        writeShort(out, 0x8001)
        writeInt(out, 120)
        writeShort(out, 4)
        out.write(ipv4)

        return out.toByteArray()
    }

    private fun readDnsName(data: ByteArray, length: Int, startOffset: Int): Pair<String, Int>? {
        val sb = StringBuilder()
        var pos = startOffset
        var jumped = false
        var endOffset = startOffset
        var hops = 0

        while (pos < length && hops < 32) {
            val len = data[pos].toInt() and 0xFF
            if (len == 0) {
                if (!jumped) endOffset = pos + 1
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (pos + 1 >= length) return null
                val ptr = ((len and 0x3F) shl 8) or (data[pos + 1].toInt() and 0xFF)
                if (!jumped) endOffset = pos + 2
                pos = ptr
                jumped = true
                hops++
                continue
            }
            pos++
            if (pos + len > length) return null
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(data, pos, len, Charsets.UTF_8))
            pos += len
            if (!jumped) endOffset = pos
        }
        return sb.toString() to endOffset
    }

    private fun writeDnsName(out: ByteArrayOutputStream, name: String) {
        for (label in name.trimEnd('.').split('.')) {
            val bytes = label.toByteArray(Charsets.UTF_8)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
    }

    private fun writeShort(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeInt(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }
}
