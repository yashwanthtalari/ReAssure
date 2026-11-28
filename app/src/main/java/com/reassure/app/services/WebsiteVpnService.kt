package com.reassure.app.services

import android.app.Service
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import com.reassure.app.data.db.DatabaseProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.Locale

/**
 * Local VPN content filter. Blocks DNS resolution for configured domains.
 * HTTPS / QUIC / encrypted DNS limit visibility; this is best-effort and is
 * documented as a hypothesis rather than a claim of exact parity with any product.
 */
class WebsiteVpnService : VpnService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tun: ParcelFileDescriptor? = null
    private val dao by lazy { DatabaseProvider.get(this).dao() }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") { stopSelf(); return START_NOT_STICKY }
        if (tun != null) return START_STICKY

        tun = Builder()
            .addAddress("10.10.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("10.10.0.1")
            .setMtu(1500)
            .addDisallowedApplication(packageName)
            .establish()

        val fd = tun ?: return START_NOT_STICKY
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        Notifications.simple(this, Notifications.CHANNEL_BLOCK, "Website filter active", "Blocking configured domains", 3001)
        startForeground(3001, Notifications.focusNotification(this, "Assured Focus filter", "Website filtering active", 100))

        scope.launch {
            val blocked = dao.blockedWebsites().first().map { it.domain.lowercase(Locale.US) }.toSet()
            val buffer = ByteArray(32767)
            while (isActive) {
                try {
                    val n = input.read(buffer)
                    if (n <= 0) continue
                    if (isDnsQuery(buffer, n) && shouldBlock(buffer, n, blocked)) continue
                    output.write(buffer, 0, n)
                } catch (e: Exception) {
                    Log.d("WebsiteVpn", "packet error", e)
                    break
                }
            }
        }
        return START_STICKY
    }

    private fun isDnsQuery(p: ByteArray, n: Int): Boolean {
        if (n < 20) return false
        val ipHeaderLen = (p[0].toInt() and 0x0F) * 4
        if (ipHeaderLen + 8 > n) return false
        val proto = p[9].toInt() and 0xFF
        if (proto != 17) return false
        val udp = ipHeaderLen
        val dstPort = ((p[udp + 2].toInt() and 0xFF) shl 8) or (p[udp + 3].toInt() and 0xFF)
        return dstPort == 53
    }

    private fun shouldBlock(p: ByteArray, n: Int, domains: Set<String>): Boolean {
        val ipHeaderLen = (p[0].toInt() and 0x0F) * 4
        val udp = ipHeaderLen
        val dns = udp + 8
        if (dns + 12 > n) return false
        var i = dns + 12
        val sb = StringBuilder()
        while (i < n) {
            val len = p[i].toInt() and 0xFF
            if (len == 0) break
            if (len > 63 || i + len >= n) return false
            sb.append(String(p, i + 1, len, Charsets.US_ASCII)).append('.')
            i += len + 1
        }
        val host = sb.toString().trimEnd('.').lowercase(Locale.US)
        return domains.any { host == it || host.endsWith(".$it") }
    }

    override fun onDestroy() {
        scope.cancel()
        try { tun?.close() } catch (_: Exception) {}
        tun = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): android.os.IBinder? = super.onBind(intent)
}