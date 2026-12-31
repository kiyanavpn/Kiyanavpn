package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class ProxyProtocol(val label: String, val scheme: String) {
    VLESS("VLESS", "vless"),
    VMESS("VMess", "vmess"),
    TROJAN("Trojan", "trojan"),
    SHADOWSOCKS("SS", "ss"),
    WIREGUARD("WireGuard", "wireguard"),
    HYSTERIA2("Hysteria2", "hy2"),
    SOCKS("SOCKS5", "socks"),
    HTTP("HTTP", "http");

    companion object {
        fun fromScheme(raw: String): ProxyProtocol? = when (raw.lowercase()) {
            "vless" -> VLESS
            "vmess" -> VMESS
            "trojan" -> TROJAN
            "ss", "shadowsocks" -> SHADOWSOCKS
            "wireguard", "wg" -> WIREGUARD
            "hy2", "hysteria2", "hysteria" -> HYSTERIA2
            "socks", "socks5" -> SOCKS
            "http", "https" -> HTTP
            else -> null
        }
    }
}

enum class TransportType(val value: String, val displayLabel: String) {
    TCP("tcp", "TCP"),
    WS("ws", "WebSocket"),
    GRPC("grpc", "gRPC"),
    HTTP_UPGRADE("httpupgrade", "HTTPUpgrade"),
    XHTTP("xhttp", "XHTTP"),
    SPLIT_HTTP("splithttp", "SplitHTTP"),
    HTTP("http", "H2/HTTP"),
    KCP("kcp", "mKCP"),
    QUIC("quic", "QUIC");

    companion object {
        fun fromRaw(raw: String?): TransportType {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return when (clean) {
                "ws", "websocket" -> WS
                "grpc", "gun" -> GRPC
                "httpupgrade" -> HTTP_UPGRADE
                "xhttp" -> XHTTP
                "splithttp" -> SPLIT_HTTP
                "http", "h2", "h3" -> HTTP
                "kcp", "mkcp" -> KCP
                "quic" -> QUIC
                else -> TCP
            }
        }
    }
}

enum class SecurityType(val value: String, val displayLabel: String) {
    NONE("none", "NONE"),
    TLS("tls", "TLS"),
    REALITY("reality", "REALITY");

    companion object {
        fun fromRaw(raw: String?): SecurityType = when (raw?.trim()?.lowercase()) {
            "reality" -> REALITY
            "tls", "ssl" -> TLS
            else -> NONE
        }
    }
}

@Entity(tableName = "proxy_profiles")
data class ProxyProfileEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val remark: String,
    val protocol: String,
    val address: String,
    val port: Int,
    // Auth / Keys
    val userIdOrPassword: String = "",
    val alterId: Int = 0,
    val encryption: String = "none",
    val method: String = "",
    val flow: String = "",
    // Transport
    val network: String = "tcp",
    val headerType: String = "none",
    val host: String = "",
    val path: String = "",
    val serviceName: String = "",
    val grpcMode: String = "gun",
    val authority: String = "",
    val seed: String = "",
    val quicSecurity: String = "none",
    val quicKey: String = "",
    val xhttpMode: String = "auto",
    val xhttpExtra: String = "",
    // Security / TLS / Reality
    val security: String = "none",
    val sni: String = "",
    val alpn: String = "",
    val fingerprint: String = "",
    val publicKey: String = "",
    val shortId: String = "",
    val spiderX: String = "",
    val mldsa65Verify: String = "",
    val allowInsecure: Boolean = false,
    // WireGuard extras
    val wgLocalAddress: String = "172.16.0.2/32",
    val wgReserved: String = "",
    val wgMtu: Int = 1420,
    val wgPresharedKey: String = "",
    // Hysteria2 extras
    val obfs: String = "",
    val obfsPassword: String = "",
    val pinSha256: String = "",
    // Metadata
    val subscriptionId: String? = null,
    val rawUri: String = "",
    val rawJsonOutbound: String = "",
    val latencyMs: Int? = null,
    val lastPingMethod: String = "",
    val lastTestedAt: Long? = null,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val protocolEnum: ProxyProtocol
        get() = ProxyProtocol.fromScheme(protocol) ?: ProxyProtocol.VLESS

    val transportEnum: TransportType
        get() = TransportType.fromRaw(network)

    val securityEnum: SecurityType
        get() = SecurityType.fromRaw(security)

    val endpointLabel: String
        get() = "$address:$port"
}

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val enabled: Boolean = true,
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val expireEpochSeconds: Long = 0L,
    val nodeCount: Int = 0,
    val supportUrl: String = "",
    val updateIntervalHours: Int = 12,
    val lastUpdatedAt: Long? = null,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "routing_rules")
data class RoutingRuleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val targetType: String, // "domain" or "ip"
    val pattern: String,
    val action: String, // "proxy", "direct", "block"
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

enum class LogLevel { INFO, WARN, ERROR }

data class LogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMs: Long = System.currentTimeMillis(),
    val level: LogLevel,
    val tag: String,
    val message: String
)

data class IpInfoResult(
    val ip: String,
    val country: String = "",
    val countryCode: String = "",
    val city: String = "",
    val isp: String = "",
    val asn: String = "",
    val latencyMs: Int = 0,
    val checkedAtMs: Long = System.currentTimeMillis()
)

enum class AccentPalette(val key: String, val labelFa: String) {
    JADE("jade", "کاشی"),
    CYAN("cyan", "لاجورد"),
    SAFFRON("saffron", "زعفران"),
    ROSE("rose", "انار"),
    VIOLET("violet", "بنفشه")
}

enum class ThemeMode(val key: String, val labelFa: String) {
    SYSTEM("system", "سیستم"),
    LIGHT("light", "روشن"),
    DARK("dark", "تاریک")
}

enum class UiStyle(val key: String, val labelFa: String) {
    CLASSIC("classic", "طرح کلاسیک"), PREMIUM("premium", "طرح لوکس KIANA")
}

enum class SplitTunnelMode(val key: String, val labelFa: String) {
    OFF("off", "همه برنامه‌ها"),
    BYPASS("bypass", "دور زدن انتخاب‌شده‌ها"),
    ONLY("only", "فقط برنامه‌های انتخاب‌شده")
}

data class AppSettings(
    val remoteDns: String = "https://1.1.1.1/dns-query",
    val localDns: String = "223.5.5.5",
    val mtu: Int = 1420,
    val socksPort: Int = 10808,
    val httpPort: Int = 10809,
    val enableFragment: Boolean = false,
    val fragmentPackets: String = "tlshello",
    val fragmentLength: String = "100-200",
    val fragmentInterval: String = "10-20",
    val enableMux: Boolean = false,
    val muxConcurrency: Int = 8,
    val bypassLan: Boolean = true,
    val bypassIran: Boolean = true,
    val blockAds: Boolean = true,
    val enableIpv6: Boolean = false,
    val allowInsecureGlobal: Boolean = false,
    val autoPingOnImport: Boolean = true,
    val autoPingEnabled: Boolean = false,
    val autoPingIntervalSec: Int = 30,
    val splitTunnelMode: SplitTunnelMode = SplitTunnelMode.OFF,
    val splitTunnelPackages: Set<String> = emptySet(),
    val accentPalette: AccentPalette = AccentPalette.JADE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val uiStyle: UiStyle = UiStyle.CLASSIC,
    val domainStrategy: String = "IPIfNonMatch",
    val logLevel: String = "warning"
)
