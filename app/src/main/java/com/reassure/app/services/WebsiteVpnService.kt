package com.reassure.app.services

import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.ServiceCompat
import com.reassure.app.data.db.DatabaseProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.Locale

/**
 * On-device DNS filter. Only DNS traffic to the app's private resolver address
 * is routed through the tunnel, so ordinary internet traffic is untouched.
 *
 * Whitelisted lookups are forwarded to a public resolver; blocked lookups get
 * an immediate NXDOMAIN. TCP DNS, IPv6 DNS, DoH/DoT and VPN-off periods are not
 * covered, and the UI says so.
 */
class WebsiteVpnService : VpnService() {
    companion object {
        const val ACTION_STOP = "stop"
        const val NOTIFICATION_ID = 3001

        private const val TAG = "WebsiteVpn"
        private const val TUN_ADDRESS = "10.111.222.2"
        private const val DNS_ADDRESS = "10.111.222.1"
        private const val DNS_PORT = 53
        private val UPSTREAM_DNS = listOf("1.1.1.1", "8.8.8.8")

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tun: ParcelFileDescriptor? = null

    @Volatile
    private var blockedDomains: Set<String> = emptySet()

    private val dao by lazy { DatabaseProvider.get(this).dao() }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (tun != null) return START_STICKY

        val descriptor = try {
            Builder()
                .setSession("Assured Focus filter")
                .addAddress(TUN_ADDRESS, 32)
                .addRoute(DNS_ADDRESS, 32)
                .addDnsServer(DNS_ADDRESS)
                .setMtu(1500)
                .addDisallowedApplication(packageName)
                .establish()
        } catch (e: Exception) {
            Log.w(TAG, "Could not establish the local VPN", e)
            null
        }

        if (descriptor == null) {
            Notifications.simple(
                this,
                Notifications.CHANNEL_BLOCK,
                "Website filter could not start",
                "Allow the VPN permission in system settings and try again.",
                3002
            )
            stopSelf()
            return START_NOT_STICKY
        }

        tun = descriptor
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                Notifications.vpnNotification(this, "Website filtering active"),
                serviceType
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not enter the foreground", e)
            stopSelf()
            return START_NOT_STICKY
        }
        isRunning = true

        // Keep the in-memory blocklist in sync with the database.
        scope.launch {
            dao.blockedWebsites().collect { sites ->
                blockedDomains = sites.map { normalize(it.domain) }
                    .filter { it.isNotBlank() }
                    .toSet()
                if (tun != null) {
                    runCatching {
                        getSystemService(NotificationManager::class.java)?.notify(
                            NOTIFICATION_ID,
                            Notifications.vpnNotification(
                                this@WebsiteVpnService,
                                "${blockedDomains.size} domain(s) filtered on this device"
                            )
                        )
                    }
                }
            }
        }

        val input = FileInputStream(descriptor.fileDescriptor)
        val output = FileOutputStream(descriptor.fileDescriptor)
        val writeMutex = Mutex()
        val inFlight = Semaphore(32)

        scope.launch {
            val buffer = ByteArray(32_767)
            while (isActive && tun != null) {
                val read = try {
                    input.read(buffer)
                } catch (e: Exception) {
                    Log.d(TAG, "Packet loop ended", e)
                    break
                }
                if (read <= 0) continue
                val packet = buffer.copyOf(read)
                inFlight.withPermit {
                    launch {
                        try {
                            handlePacket(packet, output, writeMutex)
                        } catch (e: Exception) {
                            Log.d(TAG, "Could not handle a DNS packet", e)
                        }
                    }
                }
            }
            stopSelf()
        }
        return START_STICKY
    }

    private suspend fun handlePacket(
        packet: ByteArray,
        output: FileOutputStream,
        writeMutex: Mutex
    ) {
        val query = parseQuery(packet) ?: return
        val blocked = blockedDomains.any { query.name == it || query.name.endsWith(".$it") }
        val response = if (blocked) {
            buildNxDomain(query)
        } else {
            forward(query.payload)?.let { buildResponse(query, it) }
        } ?: return

        writeMutex.withLock {
            try {
                output.write(response)
            } catch (e: Exception) {
                Log.d(TAG, "Could not write a DNS response", e)
            }
        }
    }

    private fun parseQuery(packet: ByteArray): DnsQuery? {
        if (packet.size < 28) return null
        if ((packet[0].toInt() and 0xF0) != 0x40) return null
        val headerLength = (packet[0].toInt() and 0x0F) * 4
        if (headerLength < 20 || packet.size < headerLength + 8) return null
        if ((packet[9].toInt() and 0xFF) != 17) return null

        val fragmentOffset =
            ((packet[6].toInt() and 0x1F) shl 8) or (packet[7].toInt() and 0xFF)
        if (fragmentOffset != 0) return null

        val udp = headerLength
        val sourcePort = readU16(packet, udp)
        val destPort = readU16(packet, udp + 2)
        if (destPort != DNS_PORT) return null

        val udpLength = readU16(packet, udp + 4)
        if (udpLength < 8) return null

        val dnsStart = udp + 8
        val dnsLength = minOf(udpLength - 8, packet.size - dnsStart)
        if (dnsLength < 12) return null
        val payload = packet.copyOfRange(dnsStart, dnsStart + dnsLength)
        val questionEnd = parseQuestionEnd(payload) ?: return null
        val name = parseName(payload) ?: return null

        return DnsQuery(
            sourceIp = packet.copyOfRange(12, 16),
            destIp = packet.copyOfRange(16, 20),
            sourcePort = sourcePort,
            payload = payload,
            name = name.lowercase(Locale.US).trimEnd('.'),
            questionEnd = questionEnd
        )
    }

    private fun parseQuestionEnd(dns: ByteArray): Int? {
        var index = 12
        while (index < dns.size) {
            val length = dns[index].toInt() and 0xFF
            if (length == 0) {
                val end = index + 1 + 4
                return if (end <= dns.size) end else null
            }
            if (length and 0xC0 != 0) return null
            index += length + 1
        }
        return null
    }

    private fun parseName(dns: ByteArray): String? {
        var index = 12
        val name = StringBuilder()
        while (index < dns.size) {
            val length = dns[index].toInt() and 0xFF
            if (length == 0) break
            if (length and 0xC0 != 0 || index + 1 + length > dns.size) return null
            name.append(String(dns, index + 1, length, Charsets.US_ASCII)).append('.')
            index += length + 1
        }
        return name.toString().takeIf { it.isNotEmpty() }
    }

    private fun buildNxDomain(query: DnsQuery): ByteArray {
        val question = query.payload.copyOfRange(12, query.questionEnd)
        val response = ByteArray(12 + question.size)
        response[0] = query.payload[0]
        response[1] = query.payload[1]
        // Preserve the recursion-desired bit, then set QR + RA + NXDOMAIN.
        val recursionDesired = (query.payload[2].toInt() and 0x01) shl 8
        val flags = recursionDesired or 0x8083
        response[2] = ((flags shr 8) and 0xFF).toByte()
        response[3] = (flags and 0xFF).toByte()
        response[5] = 1 // one question
        System.arraycopy(question, 0, response, 12, question.size)
        return buildResponse(query, response)
    }

    private fun forward(payload: ByteArray): ByteArray? {
        for (upstream in UPSTREAM_DNS) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket().apply { soTimeout = 2_500 }
                socket.send(
                    DatagramPacket(payload, payload.size, InetAddress.getByName(upstream), DNS_PORT)
                )
                val buffer = ByteArray(4_096)
                val response = DatagramPacket(buffer, buffer.size)
                socket.receive(response)
                return buffer.copyOfRange(response.offset, response.offset + response.length)
            } catch (e: Exception) {
                Log.d(TAG, "Upstream $upstream did not answer", e)
            } finally {
                socket?.close()
            }
        }
        return null
    }

    private fun buildResponse(query: DnsQuery, payload: ByteArray): ByteArray {
        val totalLength = 20 + 8 + payload.size
        val packet = ByteArray(totalLength)
        packet[0] = 0x45
        packet[2] = ((totalLength shr 8) and 0xFF).toByte()
        packet[3] = (totalLength and 0xFF).toByte()
        packet[6] = 0x40 // Don't fragment
        packet[8] = 64 // TTL
        packet[9] = 17 // UDP
        System.arraycopy(query.destIp, 0, packet, 12, 4)
        System.arraycopy(query.sourceIp, 0, packet, 16, 4)
        val checksum = ipChecksum(packet)
        packet[10] = ((checksum shr 8) and 0xFF).toByte()
        packet[11] = (checksum and 0xFF).toByte()

        val udpLength = 8 + payload.size
        packet[20] = ((DNS_PORT shr 8) and 0xFF).toByte()
        packet[21] = (DNS_PORT and 0xFF).toByte()
        packet[22] = ((query.sourcePort shr 8) and 0xFF).toByte()
        packet[23] = (query.sourcePort and 0xFF).toByte()
        packet[24] = ((udpLength shr 8) and 0xFF).toByte()
        packet[25] = (udpLength and 0xFF).toByte()
        // A zero UDP checksum is valid for IPv4 and avoids recomputation here.
        System.arraycopy(payload, 0, packet, 28, payload.size)
        return packet
    }

    private fun ipChecksum(header: ByteArray): Int {
        var sum = 0
        var index = 0
        while (index < 20) {
            sum += ((header[index].toInt() and 0xFF) shl 8) or
                (header[index + 1].toInt() and 0xFF)
            index += 2
        }
        while (sum shr 16 != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv() and 0xFFFF
    }

    private fun readU16(buffer: ByteArray, offset: Int): Int =
        ((buffer[offset].toInt() and 0xFF) shl 8) or (buffer[offset + 1].toInt() and 0xFF)

    private fun normalize(domain: String): String = domain
        .trim()
        .lowercase(Locale.US)
        .removePrefix("http://")
        .removePrefix("https://")
        .substringBefore('/')
        .trim('.')

    private data class DnsQuery(
        val sourceIp: ByteArray,
        val destIp: ByteArray,
        val sourcePort: Int,
        val payload: ByteArray,
        val name: String,
        val questionEnd: Int
    )

    override fun onRevoke() {
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        isRunning = false
        scope.cancel()
        try {
            tun?.close()
        } catch (_: Exception) {
        }
        tun = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = super.onBind(intent)
}
