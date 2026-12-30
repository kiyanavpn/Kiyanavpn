package com.example.core

import android.net.TrafficStats
import android.os.Process
import com.example.data.model.IpInfoResult
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.ProxyProtocol
import com.example.data.model.SecurityType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class TrafficSnapshot(
    val appRxBytes: Long,
    val appTxBytes: Long,
    val deviceRxBytes: Long,
    val deviceTxBytes: Long,
    val timestampMs: Long
)

data class ProbeResult(
    val latencyMs: Int?,
    val method: String // "TLS", "TCP", "QUIC", "UDP"
)

object NetworkTester {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val secureRandom = SecureRandom()

    suspend fun probeProfile(profile: ProxyProfileEntity, timeoutMs: Int = 3500): ProbeResult =
        withContext(Dispatchers.IO) {
            if (profile.address.isBlank() || profile.port !in 1..65535) {
                return@withContext ProbeResult(null, "TCP")
            }
            when (profile.protocolEnum) {
                ProxyProtocol.HYSTERIA2 -> {
                    val quicRtt = quicVersionNegotiationPing(profile.address, profile.port, 2200)
                    if (quicRtt != null) {
                        ProbeResult(quicRtt, "QUIC")
                    } else {
                        // Honest fallback check in case UDP replies are filtered by middlebox
                        val tcp = tcpPing(profile.address, profile.port, 2000)
                        if (tcp != null) ProbeResult(tcp, "TCP") else ProbeResult(null, "QUIC")
                    }
                }

                ProxyProtocol.TROJAN -> {
                    val tls = tlsHandshakePing(
                        host = profile.address,
                        port = profile.port,
                        sni = profile.sni.ifBlank { profile.address },
                        timeoutMs = timeoutMs
                    )
                    if (tls != null) {
                        ProbeResult(tls, "TLS")
                    } else {
                        val tcp = tcpPing(profile.address, profile.port, timeoutMs)
                        ProbeResult(tcp, "TCP")
                    }
                }

                ProxyProtocol.VLESS, ProxyProtocol.VMESS -> {
                    if (profile.securityEnum == SecurityType.TLS && !profile.allowInsecure) {
                        val tls = tlsHandshakePing(
                            host = profile.address,
                            port = profile.port,
                            sni = profile.sni.ifBlank { profile.host.ifBlank { profile.address } },
                            timeoutMs = timeoutMs
                        )
                        if (tls != null) {
                            ProbeResult(tls, "TLS")
                        } else {
                            val tcp = tcpPing(profile.address, profile.port, timeoutMs)
                            ProbeResult(tcp, "TCP")
                        }
                    } else {
                        ProbeResult(tcpPing(profile.address, profile.port, timeoutMs), "TCP")
                    }
                }

                ProxyProtocol.WIREGUARD -> {
                    val udp = quicVersionNegotiationPing(profile.address, profile.port, 1800)
                    ProbeResult(udp, "UDP")
                }

                else -> ProbeResult(tcpPing(profile.address, profile.port, timeoutMs), "TCP")
            }
        }

    suspend fun tcpPing(host: String, port: Int, timeoutMs: Int = 3500): Int? =
        withContext(Dispatchers.IO) {
            if (host.isBlank() || port !in 1..65535) return@withContext null
            val socket = Socket()
            try {
                val startNs = System.nanoTime()
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { socket.close() }
            }
        }

    private fun tlsHandshakePing(host: String, port: Int, sni: String, timeoutMs: Int): Int? {
        val rawSocket = Socket()
        var sslSocket: SSLSocket? = null
        return try {
            val startNs = System.nanoTime()
            rawSocket.connect(InetSocketAddress(host, port), timeoutMs)
            rawSocket.soTimeout = timeoutMs
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            sslSocket = factory.createSocket(rawSocket, sni, port, true) as SSLSocket
            if (sni.isNotBlank() && !isIpLiteral(sni)) {
                val params = SSLParameters().apply {
                    serverNames = listOf(SNIHostName(sni))
                }
                sslSocket.sslParameters = params
            }
            sslSocket.startHandshake()
            ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { sslSocket?.close() }
            runCatching { rawSocket.close() }
        }
    }

    /**
     * Sends an RFC 9000 QUIC Initial-like datagram with a GREASE reserved version (0x0a0a0a0a).
     * Any compliant QUIC / Hysteria2 server replies with a Version Negotiation packet, yielding real UDP RTT.
     */
    private fun quicVersionNegotiationPing(host: String, port: Int, timeoutMs: Int): Int? {
        var socket: DatagramSocket? = null
        return try {
            val inetAddr = InetAddress.getByName(host)
            socket = DatagramSocket().apply { soTimeout = timeoutMs }

            val payload = ByteArray(1200)
            // Long header form bit (0x80) | fixed bit (0x40) | packet type Initial (0x00)
            payload[0] = 0xC0.toByte()
            // Reserved GREASE version: 0x0a0a0a0a -> forces Version Negotiation response
            payload[1] = 0x0A
            payload[2] = 0x0A
            payload[3] = 0x0A
            payload[4] = 0x0A
            // DCID length = 8
            payload[5] = 0x08
            val dcid = ByteArray(8).also { secureRandom.nextBytes(it) }
            System.arraycopy(dcid, 0, payload, 6, 8)
            // SCID length = 0
            payload[14] = 0x00

            val sendPacket = DatagramPacket(payload, payload.size, inetAddr, port)
            val recvBuf = ByteArray(1500)
            val recvPacket = DatagramPacket(recvBuf, recvBuf.size)

            val startNs = System.nanoTime()
            socket.send(sendPacket)
            socket.receive(recvPacket)
            ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun isIpLiteral(value: String): Boolean =
        Regex("""^\d{1,3}(\.\d{1,3}){3}$""").matches(value) || value.contains(":")

    suspend fun fetchPublicIpInfo(): Result<IpInfoResult> = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        runCatching {
            val req = Request.Builder()
                .url("https://ipwho.is/")
                .header("User-Agent", "KianaVPN-Android/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                if (!json.optBoolean("success", true)) {
                    error(json.optString("message", "خطا در دریافت IP"))
                }
                val conn = json.optJSONObject("connection")
                val elapsed = ((System.nanoTime() - startNs) / 1_000_000L).toInt()
                IpInfoResult(
                    ip = json.optString("ip", "نامشخص"),
                    country = json.optString("country", ""),
                    countryCode = json.optString("country_code", ""),
                    city = json.optString("city", ""),
                    isp = conn?.optString("isp")?.ifBlank { conn.optString("org") }.orEmpty(),
                    asn = conn?.optInt("asn", 0)?.takeIf { it > 0 }?.let { "AS$it" }.orEmpty(),
                    latencyMs = elapsed.coerceAtLeast(1)
                )
            }
        }.recoverCatching {
            val req = Request.Builder()
                .url("https://api.ipify.org?format=json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val json = JSONObject(resp.body?.string().orEmpty())
                val elapsed = ((System.nanoTime() - startNs) / 1_000_000L).toInt()
                IpInfoResult(
                    ip = json.optString("ip", "نامشخص"),
                    latencyMs = elapsed.coerceAtLeast(1)
                )
            }
        }
    }

    fun readTrafficSnapshot(): TrafficSnapshot {
        val uid = Process.myUid()
        val appRx = TrafficStats.getUidRxBytes(uid).takeIf { it >= 0 } ?: 0L
        val appTx = TrafficStats.getUidTxBytes(uid).takeIf { it >= 0 } ?: 0L
        val totalRx = TrafficStats.getTotalRxBytes().takeIf { it >= 0 } ?: 0L
        val totalTx = TrafficStats.getTotalTxBytes().takeIf { it >= 0 } ?: 0L
        return TrafficSnapshot(
            appRxBytes = appRx,
            appTxBytes = appTx,
            deviceRxBytes = totalRx,
            deviceTxBytes = totalTx,
            timestampMs = System.currentTimeMillis()
        )
    }
}
