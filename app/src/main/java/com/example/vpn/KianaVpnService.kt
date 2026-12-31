package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.example.MainActivity
import com.example.R
import com.example.core.CoreConfigValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TunnelState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED_NATIVE,
    TUN_READY_NO_CORE,
    ERROR
}

data class TunnelRuntimeStatus(
    val countryCode: String = "",
    val state: TunnelState = TunnelState.DISCONNECTED,
    val connectedProfileId: String? = null,
    val connectedRemark: String = "",
    val connectedSinceMs: Long? = null,
    val coreKind: CoreEngineKind = TunnelCoreBridge.detectCore(),
    val lastMessage: String = ""
)

class KianaVpnService : VpnService() {

    private var tunInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel("اتصال قطع شد")
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val profileId = intent.getStringExtra(EXTRA_PROFILE_ID)
                val remark = intent.getStringExtra(EXTRA_REMARK).orEmpty()
                val dns = intent.getStringExtra(EXTRA_DNS) ?: "1.1.1.1"
                val mtu = intent.getIntExtra(EXTRA_MTU, 1420).coerceIn(1280, 1500)
                val enableIpv6 = intent.getBooleanExtra(EXTRA_IPV6, false)
                val splitMode = intent.getStringExtra(EXTRA_SPLIT_MODE) ?: "off"
                val splitPackages = intent.getStringArrayListExtra(EXTRA_SPLIT_PACKAGES).orEmpty()
                val configJson = intent.getStringExtra(EXTRA_CONFIG_JSON).orEmpty()
                val singBoxConfigJson = intent.getStringExtra(EXTRA_SINGBOX_CONFIG_JSON).orEmpty()
                startTunnel(profileId, remark, dns, mtu, enableIpv6, splitMode, splitPackages, configJson, singBoxConfigJson)
            }
        }
        return START_STICKY
    }

    private fun startTunnel(
        profileId: String?,
        remark: String,
        dnsServer: String,
        mtu: Int,
        enableIpv6: Boolean,
        splitMode: String,
        splitPackages: List<String>,
        configJson: String,
        singBoxConfigJson: String
    ) {
        val selectedEngine = EnginePrefs.getEngine(applicationContext)
        val coreKind = if (selectedEngine == TunnelEngine.SING_BOX) CoreEngineKind.LIBBOX_SINGBOX else CoreEngineKind.LIBV2RAY_XRAY
        val selectedCoreAvailable = when (selectedEngine) {
            TunnelEngine.SING_BOX -> SingBoxCoreBridge.isAvailable
            TunnelEngine.XRAY_HEV, TunnelEngine.XRAY_TUN -> TunnelCoreBridge.isXrayAvailable()
        }
        _runtimeStatus.value = TunnelRuntimeStatus(
            state = TunnelState.CONNECTING,
            connectedProfileId = profileId,
            connectedRemark = remark,
            coreKind = coreKind,
            lastMessage = "در حال پیکربندی رابط شبکه..."
        )

        ensureNotificationChannel()
        val notification = buildNotification(
            contentText = if (coreKind == CoreEngineKind.NOT_BUNDLED) {
                "آماده اتصال (هسته بومی نیاز است) · $remark"
            } else {
                "در حال اتصال · $remark"
            }
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }

        if (!selectedCoreAvailable) {
            stopTunnel("هسته انتخاب‌شده (${coreKind.labelFa}) در این APK نصب نیست", isError = true)
            stopSelf()
            return
        }

        runCatching {
            // Validate the shared local SOCKS/HTTP ports before creating a system-wide TUN.
            val inboundPorts = CoreConfigValidator.validate(configJson)
            if (selectedEngine == TunnelEngine.SING_BOX) {
                require(singBoxConfigJson.isNotBlank()) { "پیکربندی sing-box تولید نشده یا این پروتکل هنوز پشتیبانی نمی‌شود" }
            }
            val builder = Builder()
                .setSession("Kiana VPN")
                .setMtu(mtu)
                .addAddress("10.10.14.1", 30)
                .addRoute("0.0.0.0", 0)
            val cleanDns = extractIpDns(dnsServer)
            builder.addDnsServer(cleanDns)
            if (enableIpv6) {
                builder.addAddress("fd00::1", 126)
                builder.addRoute("::", 0)
            }
            when (splitMode) {
                // The app itself must stay outside the tunnel, otherwise Xray's own
                // connection to the server loops back into the VPN.
                "bypass" -> (splitPackages + packageName).distinct().forEach { pkg ->
                    runCatching { builder.addDisallowedApplication(pkg) }
                }
                "only" -> {
                    val added = splitPackages.filter { it != packageName }.count { pkg ->
                        runCatching { builder.addAllowedApplication(pkg) }.isSuccess
                    }
                    // An empty allow-list would silently tunnel the whole phone.
                    if (added == 0) error("هیچ برنامه‌ای انتخاب نشده؛ از ابزارها برنامه انتخاب کنید")
                }
                else -> runCatching { builder.addDisallowedApplication(packageName) }
            }
            generation++
            TProxyService.stop()
            TunnelCoreBridge.stopXrayCore()
            SingBoxCoreBridge.stop()
            tunInterface?.close()
            val established = builder.establish()
                ?: error("ایجاد رابط TUN انجام نشد")
            tunInterface = established

            fun startXray(config: String, fd: Int) = TunnelCoreBridge.startXrayCore(
                context = applicationContext,
                configJson = config,
                tunFd = fd
            ) { _, msg ->
                if (msg.isNotBlank()) _runtimeStatus.value = _runtimeStatus.value.copy(lastMessage = msg)
            }

            when (selectedEngine) {
                TunnelEngine.SING_BOX -> {
                    SingBoxCoreBridge.start(this, singBoxConfigJson) { msg ->
                        if (msg.isNotBlank()) _runtimeStatus.value = _runtimeStatus.value.copy(lastMessage = msg)
                    }.getOrThrow()
                    TProxyService.start(filesDir, established.fd, mtu, inboundPorts.socksPort,
                        com.example.core.XrayConfigBuilder.proxyPassword)
                    check(TProxyService.running) { "موتور انتقال ترافیک sing-box فعال نشد" }
                }
                TunnelEngine.XRAY_TUN -> {
                    val nativeResult = startXray(nativeTunConfig(configJson, mtu), established.fd)
                    if (nativeResult.isFailure) {
                        TunnelCoreBridge.stopXrayCore()
                        startXray(configJson, 0).getOrThrow()
                        TProxyService.start(filesDir, established.fd, mtu, inboundPorts.socksPort,
                            com.example.core.XrayConfigBuilder.proxyPassword)
                        check(TProxyService.running) { "موتور انتقال ترافیک Xray فعال نشد" }
                        _runtimeStatus.value = _runtimeStatus.value.copy(lastMessage = "Xray TUN در دسترس نبود؛ حالت پایدار فعال شد")
                    }
                }
                TunnelEngine.XRAY_HEV -> {
                    startXray(configJson, 0).getOrThrow()
                    TProxyService.start(filesDir, established.fd, mtu, inboundPorts.socksPort,
                        com.example.core.XrayConfigBuilder.proxyPassword)
                    check(TProxyService.running) { "موتور انتقال ترافیک Xray فعال نشد" }
                }
            }

            _runtimeStatus.value = _runtimeStatus.value.copy(lastMessage = "در حال بررسی واقعی مسیر اینترنت…")
            val attempt = generation
            val main = android.os.Handler(mainLooper)
            kotlin.concurrent.thread(name = "Kiana-Connection-Probe") {
                var country: String? = null
                for (i in 1..3) {
                    if (attempt != generation) break
                    _runtimeStatus.value = _runtimeStatus.value.copy(
                        lastMessage = "آزمایش مسیر اینترنت (${i}/3)…"
                    )
                    country = exitCountry(inboundPorts.httpPort)
                    if (country != null) break
                    if (i < 3) Thread.sleep(900L)
                }
                main.post {
                    if (attempt != generation) return@post
                    if (country == null) {
                        stopTunnel("سرور پاسخ نداد؛ اینترنت از این کانفیگ رد نمی‌شود", isError = true)
                        stopSelf()
                        return@post
                    }
                    _runtimeStatus.value = TunnelRuntimeStatus(
                countryCode = country.orEmpty(),
                state = TunnelState.CONNECTED_NATIVE,
                connectedProfileId = profileId,
                connectedRemark = remark,
                connectedSinceMs = System.currentTimeMillis(),
                coreKind = coreKind,
                lastMessage = "تونل فعال · ${coreKind.labelFa}"
            )
                }
            }
        }.onFailure { err ->
            val detail = generateSequence(err) { it.cause }
                .mapNotNull { it.message?.takeIf(String::isNotBlank) }
                .lastOrNull()
                ?: err.javaClass.simpleName.ifBlank { "خطای نامشخص" }
            stopTunnel("راه‌اندازی تونل ناموفق بود: $detail", isError = true)
            stopSelf()
        }
    }

    @Volatile private var generation = 0

    /** Swaps the local SOCKS inbound (fed by hev) for Xray's own TUN inbound. */
    private fun nativeTunConfig(configJson: String, mtu: Int): String {
        val root = org.json.JSONObject(configJson)
        val inbounds = root.getJSONArray("inbounds")
        for (i in 0 until inbounds.length()) {
            val inbound = inbounds.getJSONObject(i)
            if (inbound.optString("tag") != "tun") continue
            inbound.remove("port")
            inbound.remove("listen")
            inbound.put("protocol", "tun")
            inbound.put("settings", org.json.JSONObject().put("name", "xray0").put("mtu", mtu))
        }
        return root.toString()
    }

    /** A real request through the server: null if it fails, else the exit country code. */
    private fun exitCountry(port: Int): String? = runCatching {
        val auth = okhttp3.Credentials.basic("kiana", com.example.core.XrayConfigBuilder.proxyPassword)
        okhttp3.OkHttpClient.Builder()
            .proxy(java.net.Proxy(java.net.Proxy.Type.HTTP, java.net.InetSocketAddress("127.0.0.1", port)))
            .proxyAuthenticator { _, r ->
                if (r.request.header("Proxy-Authorization") != null) null
                else r.request.newBuilder().header("Proxy-Authorization", auth).build()
            }
            .callTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
            .build()
            .newCall(okhttp3.Request.Builder().url("https://www.cloudflare.com/cdn-cgi/trace").build())
            .execute().use { res ->
                check(res.isSuccessful)
                res.body?.string().orEmpty().lineSequence()
                    .firstOrNull { it.startsWith("loc=") }?.substring(4)?.trim()
                    ?.takeIf { it.length == 2 && it.all { c -> c in 'A'..'Z' } }.orEmpty()
            }
    }.getOrNull()

    private fun stopTunnel(message: String, isError: Boolean = false) {
        generation++
        TProxyService.stop()
        TunnelCoreBridge.stopXrayCore()
        SingBoxCoreBridge.stop()
        runCatching { tunInterface?.close() }
        tunInterface = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        _runtimeStatus.value = TunnelRuntimeStatus(
            state = if (isError) TunnelState.ERROR else TunnelState.DISCONNECTED,
            connectedProfileId = null,
            connectedRemark = "",
            connectedSinceMs = null,
            coreKind = TunnelCoreBridge.detectCore(),
            lastMessage = message
        )
    }

    override fun onRevoke() {
        stopTunnel("مجوز VPN توسط سیستم لغو شد")
        super.onRevoke()
    }

    override fun onDestroy() {
        generation++
        TProxyService.stop()
        TunnelCoreBridge.stopXrayCore()
        SingBoxCoreBridge.stop()
        runCatching { tunInterface?.close() }
        tunInterface = null
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_channel_desc)
                setShowBadge(false)
            }
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = Intent(this, KianaVpnService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(R.drawable.img_kiana_icon)
            .setContentTitle(getString(R.string.vpn_notif_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(
                Notification.Action.Builder(
                    null,
                    getString(R.string.vpn_notif_disconnect),
                    stopPending
                ).build()
            )
            .build()
    }

    private fun extractIpDns(raw: String): String {
        val ipv4 = Regex("""\b(\d{1,3}\.){3}\d{1,3}\b""").find(raw)?.value
        return ipv4 ?: "1.1.1.1"
    }

    companion object {
        const val ACTION_START = "com.example.vpn.START"
        const val ACTION_STOP = "com.example.vpn.STOP"
        const val EXTRA_PROFILE_ID = "profile_id"
        const val EXTRA_REMARK = "remark"
        const val EXTRA_DNS = "dns"
        const val EXTRA_MTU = "mtu"
        const val EXTRA_IPV6 = "ipv6"
        const val EXTRA_SPLIT_MODE = "split_mode"
        const val EXTRA_SPLIT_PACKAGES = "split_packages"
        const val EXTRA_CONFIG_JSON = "config_json"
        const val EXTRA_SINGBOX_CONFIG_JSON = "singbox_config_json"

        private const val CHANNEL_ID = "kiana_vpn_channel"
        private const val NOTIF_ID = 4401

        private val _runtimeStatus = MutableStateFlow(TunnelRuntimeStatus())
        val runtimeStatus: StateFlow<TunnelRuntimeStatus> = _runtimeStatus.asStateFlow()
    }
}
