package com.example.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ConfigExporter
import com.example.core.NetworkTester
import com.example.core.XrayConfigBuilder
import com.example.core.XuiConfigParser
import com.example.data.local.KianaDatabase
import com.example.data.local.SettingsStore
import com.example.data.model.AppSettings
import com.example.data.model.IpInfoResult
import com.example.data.model.LogEntry
import com.example.data.model.LogLevel
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.RoutingRuleEntity
import com.example.data.model.SubscriptionEntity
import com.example.data.repository.SubscriptionRepository
import com.example.vpn.KianaVpnService
import com.example.vpn.TunnelCoreBridge
import com.example.vpn.TunnelRuntimeStatus
import com.example.vpn.TunnelState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import com.example.data.model.SplitTunnelMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class InstalledAppItem(
    val packageName: String,
    val label: String
)

data class TrafficRateSample(
    val rxBytesPerSec: Long,
    val txBytesPerSec: Long
)

data class DiagnosticsState(
    val ipInfo: IpInfoResult? = null,
    val isCheckingIp: Boolean = false,
    val ipError: String? = null,
    val isBatchPinging: Boolean = false,
    val pingProgressDone: Int = 0,
    val pingProgressTotal: Int = 0,
    val syncingSubscriptionIds: Set<String> = emptySet(),
    val installedApps: List<InstalledAppItem> = emptyList(),
    val isLoadingApps: Boolean = false,
    val currentRxSpeed: Long = 0L,
    val currentTxSpeed: Long = 0L,
    val sessionRxBytes: Long = 0L,
    val sessionTxBytes: Long = 0L,
    val speedHistory: List<TrafficRateSample> = emptyList()
)

class KianaViewModel(application: Application) : AndroidViewModel(application) {

    private val database = KianaDatabase.getInstance(application)
    private val profileDao = database.profileDao()
    private val subscriptionDao = database.subscriptionDao()
    private val routingRuleDao = database.routingRuleDao()
    private val settingsStore = SettingsStore(application)
    private val subscriptionRepo = SubscriptionRepository(profileDao, subscriptionDao)

    val profiles: StateFlow<List<ProxyProfileEntity>> = profileDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<SubscriptionEntity>> = subscriptionDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routingRules: StateFlow<List<RoutingRuleEntity>> = routingRuleDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val activeProfileId: StateFlow<String?> = settingsStore.activeProfileId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeProfile: StateFlow<ProxyProfileEntity?> =
        combine(profiles, activeProfileId) { list, activeId ->
            list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val tunnelStatus: StateFlow<TunnelRuntimeStatus> = KianaVpnService.runtimeStatus

    private val _diagnostics = MutableStateFlow(DiagnosticsState())
    val diagnostics: StateFlow<DiagnosticsState> = _diagnostics.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(
        listOf(
            LogEntry(
                level = LogLevel.INFO,
                tag = "CORE",
                message = "کیانا VPN آماده شد · وضعیت هسته: ${TunnelCoreBridge.detectCore().labelFa}"
            )
        )
    )
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var initialAppRx = 0L
    private var initialAppTx = 0L

    init {
        startTrafficSampler()
        observeSplitTunnelChanges()
        viewModelScope.launch {
            KianaVpnService.runtimeStatus.first {
                it.state == com.example.vpn.TunnelState.CONNECTED_NATIVE
            }
            delay(3000)
            syncAllSubscriptions()
        }
        observeAutoPingSchedule()
    }

    private fun observeAutoPingSchedule() {
        viewModelScope.launch {
            settings.collect { st ->
                if (!st.autoPingEnabled) return@collect
                val intervalMs = (st.autoPingIntervalSec.coerceIn(10, 300)) * 1000L
                // Wait one cycle then test automatically while enabled
                while (settings.value.autoPingEnabled) {
                    val current = profiles.value
                    if (current.isNotEmpty() && !_diagnostics.value.isBatchPinging) {
                        pingProfilesSubset(current, silent = true)
                    }
                    delay(intervalMs)
                }
            }
        }
    }

    private var lastTunnelRx = 0L
    private var lastTunnelTx = 0L

    private fun startTrafficSampler() {
        viewModelScope.launch(Dispatchers.IO) {
            var prev = NetworkTester.readTrafficSnapshot()
            initialAppRx = prev.appRxBytes
            initialAppTx = prev.appTxBytes
            while (isActive) {
                delay(1000L)
                val curr = NetworkTester.readTrafficSnapshot()
                val dtMs = (curr.timestampMs - prev.timestampMs).coerceAtLeast(1L)
                val rxDelta = (curr.deviceRxBytes - prev.deviceRxBytes).coerceAtLeast(0L)
                val txDelta = (curr.deviceTxBytes - prev.deviceTxBytes).coerceAtLeast(0L)
                // Prefer the tunnel's own byte counters: [txPackets, txBytes, rxPackets, rxBytes].
                val tunnel = if (com.example.vpn.TProxyService.running)
                    com.example.vpn.TProxyService.getStats() else null
                val rxRate = if (tunnel != null) (tunnel[3] - lastTunnelRx).coerceAtLeast(0L) * 1000L / dtMs
                    else (rxDelta * 1000L) / dtMs
                val txRate = if (tunnel != null) (tunnel[1] - lastTunnelTx).coerceAtLeast(0L) * 1000L / dtMs
                    else (txDelta * 1000L) / dtMs
                lastTunnelRx = tunnel?.get(3) ?: 0L
                lastTunnelTx = tunnel?.get(1) ?: 0L
                val sessionRx = (curr.appRxBytes - initialAppRx).coerceAtLeast(0L)
                val sessionTx = (curr.appTxBytes - initialAppTx).coerceAtLeast(0L)
                _diagnostics.update { state ->
                    val nextHistory = (state.speedHistory + TrafficRateSample(rxRate, txRate)).takeLast(32)
                    state.copy(
                        currentRxSpeed = rxRate,
                        currentTxSpeed = txRate,
                        sessionRxBytes = sessionRx,
                        sessionTxBytes = sessionTx,
                        speedHistory = nextHistory
                    )
                }
                prev = curr
            }
        }
    }

    fun addLog(level: LogLevel, tag: String, message: String) {
        val entry = LogEntry(level = level, tag = tag, message = message)
        _logs.update { current -> (listOf(entry) + current).take(250) }
    }

    fun clearLogs() {
        _logs.value = emptyList()
        addLog(LogLevel.INFO, "LOG", "گزارش‌ها پاک شدند")
    }

    fun selectProfile(id: String) {
        viewModelScope.launch {
            settingsStore.setActiveProfileId(id)
            val chosen = profiles.value.firstOrNull { it.id == id }
            if (chosen != null) {
                addLog(LogLevel.INFO, "PROFILE", "سرور فعال انتخاب شد: ${chosen.remark} (${chosen.protocolEnum.label})")
            }
        }
    }

    fun importSmartPayload(rawText: String, optionalSubTitle: String = "") {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            _snackbarEvents.tryEmit("متن ورودی خالی است")
            return
        }
        val singleLine = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }.singleOrNull()
        if (singleLine != null && XuiConfigParser.looksLikeSubscriptionUrl(singleLine)) {
            addLog(LogLevel.INFO, "SUB", "لینک سابسکریپشن شناسایی شد: $singleLine")
            addSubscription(
                title = optionalSubTitle.ifBlank { extractHostTitle(singleLine) },
                url = singleLine,
                syncImmediately = true
            )
            return
        }
        importRawText(trimmed)
    }

    private fun extractHostTitle(url: String): String =
        runCatching { java.net.URI(url).host?.takeIf { it.isNotBlank() }?.let { "اشتراک $it" } }
            .getOrNull() ?: "اشتراک X-UI"

    fun importRawText(rawText: String, selectFirst: Boolean = true) {
        viewModelScope.launch {
            val result = XuiConfigParser.parseBatch(rawText)
            if (result.profiles.isEmpty()) {
                val msg = result.errors.firstOrNull() ?: "کانفیگ معتبری یافت نشد"
                addLog(LogLevel.WARN, "IMPORT", msg)
                _snackbarEvents.emit(msg)
                return@launch
            }
            profileDao.upsertAll(result.profiles)
            if (selectFirst || activeProfileId.value == null) {
                settingsStore.setActiveProfileId(result.profiles.first().id)
            }
            addLog(LogLevel.INFO, "IMPORT", "${result.profiles.size} کانفیگ X-UI با موفقیت وارد شد")
            _snackbarEvents.emit("${result.profiles.size} کانفیگ وارد شد")

            if (settings.value.autoPingOnImport) {
                pingProfilesSubset(result.profiles)
            }
        }
    }

    fun upsertProfile(profile: ProxyProfileEntity) {
        viewModelScope.launch {
            profileDao.upsert(profile)
            if (activeProfileId.value == null) {
                settingsStore.setActiveProfileId(profile.id)
            }
            addLog(LogLevel.INFO, "PROFILE", "کانفیگ ذخیره شد: ${profile.remark}")
            _snackbarEvents.emit("کانفیگ «${profile.remark}» ذخیره شد")
            if (settings.value.autoPingOnImport) {
                pingSingle(profile)
            }
        }
    }

    fun duplicateProfile(profile: ProxyProfileEntity) {
        viewModelScope.launch {
            val copy = profile.copy(
                id = java.util.UUID.randomUUID().toString(),
                remark = "${profile.remark} (کپی)",
                createdAt = System.currentTimeMillis()
            )
            profileDao.upsert(copy)
            addLog(LogLevel.INFO, "PROFILE", "کپی از ${profile.remark} ایجاد شد")
            _snackbarEvents.emit("کپی کانفیگ ایجاد شد")
        }
    }

    fun toggleFavorite(profile: ProxyProfileEntity) {
        viewModelScope.launch {
            profileDao.setFavorite(profile.id, !profile.isFavorite)
        }
    }

    fun deleteProfile(profile: ProxyProfileEntity) {
        viewModelScope.launch {
            profileDao.deleteById(profile.id)
            if (activeProfileId.value == profile.id) {
                val next = profiles.value.firstOrNull { it.id != profile.id }?.id
                settingsStore.setActiveProfileId(next)
            }
            addLog(LogLevel.INFO, "PROFILE", "حذف شد: ${profile.remark}")
            _snackbarEvents.emit("کانفیگ حذف شد")
        }
    }

    fun pingSingle(profile: ProxyProfileEntity) {
        viewModelScope.launch {
            addLog(LogLevel.INFO, "PING", "در حال تست ${profile.protocolEnum.label} برای ${profile.address}:${profile.port}...")
            val res = NetworkTester.probeProfile(profile)
            profileDao.updateLatency(profile.id, res.latencyMs, res.method, System.currentTimeMillis())
            if (res.latencyMs != null) {
                addLog(LogLevel.INFO, "PING", "${profile.remark}: ${res.latencyMs} ms (${res.method})")
                _snackbarEvents.emit("${profile.remark}: ${res.latencyMs} ms (${res.method})")
            } else {
                addLog(LogLevel.WARN, "PING", "${profile.remark}: عدم پاسخ (${res.method})")
                _snackbarEvents.emit("${profile.remark}: عدم پاسخ (${res.method})")
            }
        }
    }

    fun pingAllProfiles(protocolFilter: com.example.data.model.ProxyProtocol? = null) {
        val current = profiles.value.let { list ->
            if (protocolFilter == null) list else list.filter { it.protocolEnum == protocolFilter }
        }
        if (current.isEmpty()) {
            _snackbarEvents.tryEmit("هیچ کانفیگی برای تست وجود ندارد")
            return
        }
        viewModelScope.launch {
            pingProfilesSubset(current)
        }
    }

    fun selectFastestProfile(protocolFilter: com.example.data.model.ProxyProtocol? = null) {
        val candidates = profiles.value
            .filter { protocolFilter == null || it.protocolEnum == protocolFilter }
            .filter { it.latencyMs != null && it.latencyMs > 0 }
        val best = candidates.minByOrNull { it.latencyMs ?: Int.MAX_VALUE }
        if (best == null) {
            _snackbarEvents.tryEmit("ابتدا تست پینگ را اجرا کنید")
            return
        }
        selectProfile(best.id)
        _snackbarEvents.tryEmit("سریع‌ترین: ${best.remark} (${best.latencyMs} ms)")
    }

    private suspend fun pingProfilesSubset(targets: List<ProxyProfileEntity>, silent: Boolean = false) {
        if (targets.isEmpty() || _diagnostics.value.isBatchPinging) return
        _diagnostics.update {
            it.copy(isBatchPinging = true, pingProgressDone = 0, pingProgressTotal = targets.size)
        }
        addLog(LogLevel.INFO, "PING", "شروع تست اتوماتیک روی ${targets.size} سرور (VLESS/VMess/Trojan/Hy2)...")
        val semaphore = Semaphore(6)
        var reachable = 0
        coroutineScope {
            targets.map { p ->
                async {
                    semaphore.withPermit {
                        val res = NetworkTester.probeProfile(p)
                        if (res.latencyMs != null) reachable++
                        profileDao.updateLatency(p.id, res.latencyMs, res.method, System.currentTimeMillis())
                        _diagnostics.update { st ->
                            st.copy(pingProgressDone = st.pingProgressDone + 1)
                        }
                    }
                }
            }.awaitAll()
        }
        _diagnostics.update { it.copy(isBatchPinging = false) }
        val summary = "تست پایان یافت: $reachable از ${targets.size} سرور در دسترس"
        addLog(LogLevel.INFO, "PING", summary)
        if (!silent) {
            _snackbarEvents.emit(summary)
        }
    }

    fun checkPublicIp() {
        if (_diagnostics.value.isCheckingIp) return
        viewModelScope.launch {
            _diagnostics.update { it.copy(isCheckingIp = true, ipError = null) }
            addLog(LogLevel.INFO, "NET", "در حال بررسی IP عمومی و ISP...")
            NetworkTester.fetchPublicIpInfo()
                .onSuccess { info ->
                    _diagnostics.update { it.copy(ipInfo = info, isCheckingIp = false, ipError = null) }
                    addLog(LogLevel.INFO, "NET", "IP: ${info.ip} (${info.countryCode} · ${info.isp})")
                }
                .onFailure { err ->
                    val msg = err.message ?: "خطا در بررسی IP"
                    _diagnostics.update { it.copy(isCheckingIp = false, ipError = msg) }
                    addLog(LogLevel.ERROR, "NET", msg)
                }
        }
    }

    fun addSubscription(title: String, url: String, syncImmediately: Boolean = true) {
        viewModelScope.launch {
            val cleanUrl = url.trim()
            if (!cleanUrl.startsWith("http://", true) && !cleanUrl.startsWith("https://", true)) {
                _snackbarEvents.emit("آدرس اشتراک باید با http:// یا https:// شروع شود")
                return@launch
            }
            val sub = SubscriptionEntity(
                title = title.trim().ifBlank { "اشتراک X-UI" },
                url = cleanUrl
            )
            subscriptionDao.upsert(sub)
            addLog(LogLevel.INFO, "SUB", "اشتراک اضافه شد: ${sub.title}")
            if (syncImmediately) {
                syncSubscription(sub)
            }
        }
    }

    fun syncSubscription(subscription: SubscriptionEntity) {
        viewModelScope.launch {
            _diagnostics.update {
                it.copy(syncingSubscriptionIds = it.syncingSubscriptionIds + subscription.id)
            }
            addLog(LogLevel.INFO, "SUB", "همگام‌سازی اشتراک «${subscription.title}»...")
            subscriptionRepo.refreshSubscription(
                subscription,
                localProxyPort = settings.value.httpPort.takeIf {
                    KianaVpnService.runtimeStatus.value.state == com.example.vpn.TunnelState.CONNECTED_NATIVE
                }
            )
                .onSuccess { res ->
                    addLog(
                        LogLevel.INFO,
                        "SUB",
                        "«${res.subscription.title}» به‌روزرسانی شد (${res.importedProfiles.size} سرور)"
                    )
                    _snackbarEvents.emit("${res.importedProfiles.size} سرور از «${res.subscription.title}» دریافت شد")
                    if (activeProfileId.value == null && res.importedProfiles.isNotEmpty()) {
                        settingsStore.setActiveProfileId(res.importedProfiles.first().id)
                    }
                    if (settings.value.autoPingOnImport && res.importedProfiles.isNotEmpty()) {
                        pingProfilesSubset(res.importedProfiles, silent = true)
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "خطا در همگام‌سازی"
                    addLog(LogLevel.ERROR, "SUB", "خطا در «${subscription.title}»: $msg")
                    _snackbarEvents.emit(msg)
                }
            _diagnostics.update {
                it.copy(syncingSubscriptionIds = it.syncingSubscriptionIds - subscription.id)
            }
        }
    }

    fun syncAllSubscriptions() {
        viewModelScope.launch {
            val all = subscriptions.value.filter { it.enabled }
            if (all.isEmpty()) {
                _snackbarEvents.emit("اشتراک فعالی وجود ندارد")
                return@launch
            }
            all.forEach { syncSubscription(it) }
        }
    }

    fun toggleSubscriptionEnabled(subscription: SubscriptionEntity) {
        viewModelScope.launch {
            subscriptionDao.upsert(subscription.copy(enabled = !subscription.enabled))
        }
    }

    fun deleteSubscription(subscription: SubscriptionEntity, removeNodes: Boolean) {
        viewModelScope.launch {
            if (removeNodes) profileDao.deleteBySubscriptionId(subscription.id)
            subscriptionDao.deleteById(subscription.id)
            addLog(LogLevel.INFO, "SUB", "اشتراک حذف شد: ${subscription.title}")
            _snackbarEvents.emit("اشتراک حذف شد")
        }
    }

    fun addRoutingRule(name: String, targetType: String, pattern: String, action: String) {
        viewModelScope.launch {
            if (pattern.isBlank()) return@launch
            routingRuleDao.upsert(
                RoutingRuleEntity(
                    name = name.ifBlank { pattern },
                    targetType = targetType,
                    pattern = pattern.trim(),
                    action = action
                )
            )
            addLog(LogLevel.INFO, "ROUTE", "قانون مسیریابی افزوده شد: $pattern -> $action")
            _snackbarEvents.emit("قانون مسیریابی ذخیره شد")
        }
    }

    fun toggleRoutingRule(rule: RoutingRuleEntity) {
        viewModelScope.launch {
            routingRuleDao.setEnabled(rule.id, !rule.enabled)
        }
    }

    fun deleteRoutingRule(rule: RoutingRuleEntity) {
        viewModelScope.launch {
            routingRuleDao.deleteById(rule.id)
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsStore.updateSettings(transform)
        }
    }

    /** Android fixes the per-app list when the TUN is created, so rebuild it on change. */
    private fun observeSplitTunnelChanges() {
        viewModelScope.launch {
            var applied: Pair<SplitTunnelMode, Set<String>>? = null
            settingsStore.settingsFlow.collectLatest { st ->
                val next = st.splitTunnelMode to st.splitTunnelPackages
                if (applied == null) {
                    applied = next
                } else if (applied != next) {
                    delay(1500) // let the user finish ticking several apps
                    applied = next
                    if (KianaVpnService.runtimeStatus.value.state ==
                        com.example.vpn.TunnelState.CONNECTED_NATIVE
                    ) {
                        settings.first { it.splitTunnelMode to it.splitTunnelPackages == next }
                        startVpnService()
                    }
                }
            }
        }
    }

    fun loadInstalledApps() {
        if (_diagnostics.value.installedApps.isNotEmpty() || _diagnostics.value.isLoadingApps) return
        viewModelScope.launch {
            _diagnostics.update { it.copy(isLoadingApps = true) }
            val list = withContext(Dispatchers.IO) {
                val pm = getApplication<Application>().packageManager
                val selfPkg = getApplication<Application>().packageName
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, 0)
                }
                resolved.mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == selfPkg) return@mapNotNull null
                    val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                    InstalledAppItem(pkg, label)
                }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
            }
            _diagnostics.update { it.copy(installedApps = list, isLoadingApps = false) }
        }
    }

    fun buildJsonFor(profile: ProxyProfileEntity): String =
        XrayConfigBuilder.buildFullConfigJson(profile, settings.value)

    fun buildShareUri(profile: ProxyProfileEntity): String =
        ConfigExporter.toShareUri(profile)

    suspend fun exportAllUris(): String {
        val all = profileDao.getAllOnce()
        return all.joinToString("\n") { ConfigExporter.toShareUri(it) }
    }

    fun startVpnService() {
        val profile = activeProfile.value
        if (profile == null) {
            _snackbarEvents.tryEmit("ابتدا یک کانفیگ X-UI اضافه کنید")
            return
        }
        val st = settings.value
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, KianaVpnService::class.java).apply {
            action = KianaVpnService.ACTION_START
            putExtra(KianaVpnService.EXTRA_PROFILE_ID, profile.id)
            putExtra(KianaVpnService.EXTRA_REMARK, profile.remark)
            putExtra(KianaVpnService.EXTRA_DNS, st.remoteDns)
            putExtra(KianaVpnService.EXTRA_MTU, st.mtu)
            putExtra(KianaVpnService.EXTRA_IPV6, st.enableIpv6)
            putExtra(KianaVpnService.EXTRA_SPLIT_MODE, st.splitTunnelMode.key)
            putStringArrayListExtra(
                KianaVpnService.EXTRA_SPLIT_PACKAGES,
                ArrayList(st.splitTunnelPackages)
            )
            val xrayConfig = XrayConfigBuilder.buildFullConfigJson(profile, st)
            putExtra(KianaVpnService.EXTRA_CONFIG_JSON, xrayConfig)
            val singBoxConfig = runCatching {
                com.example.core.SingBoxConfigBuilder.build(
                    xrayConfig = xrayConfig,
                    socksPort = st.socksPort,
                    httpPort = st.httpPort,
                    password = XrayConfigBuilder.proxyPassword,
                    remoteDns = st.remoteDns
                )
            }.getOrDefault("")
            putExtra(KianaVpnService.EXTRA_SINGBOX_CONFIG_JSON, singBoxConfig)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
            val msg = if (TunnelCoreBridge.isNativeCoreAvailable) {
                "در حال اتصال به ${profile.remark}..."
            } else {
                "مجوز VPN ثبت شد · هسته بومی برای تونل‌سازی کامل لازم است"
            }
            addLog(LogLevel.INFO, "VPN", msg)
            _snackbarEvents.tryEmit(msg)
        }.onFailure { err ->
            addLog(LogLevel.ERROR, "VPN", "خطا در اجرای سرویس: ${err.message}")
            _snackbarEvents.tryEmit("خطا در اجرای سرویس VPN")
        }
    }

    fun stopVpnService() {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, KianaVpnService::class.java).apply {
            action = KianaVpnService.ACTION_STOP
        }
        runCatching { ctx.startService(intent) }
        addLog(LogLevel.INFO, "VPN", "اتصال متوقف شد")
    }

    fun isTunnelActiveOrReady(): Boolean =
        tunnelStatus.value.state == TunnelState.CONNECTED_NATIVE ||
            tunnelStatus.value.state == TunnelState.TUN_READY_NO_CORE ||
            tunnelStatus.value.state == TunnelState.CONNECTING

    fun clearAllProfiles() {
        viewModelScope.launch {
            profileDao.deleteAll()
            settingsStore.setActiveProfileId(null)
            addLog(LogLevel.WARN, "DATA", "تمام کانفیگ‌ها پاک شدند")
            _snackbarEvents.emit("تمام کانفیگ‌ها پاک شدند")
        }
    }

    suspend fun getProfilesSnapshot(): List<ProxyProfileEntity> = profileDao.getAllOnce()
    suspend fun getSubscriptionsSnapshot(): List<SubscriptionEntity> = subscriptionDao.getAllOnce()
    suspend fun getActiveSettings(): AppSettings = settingsStore.settingsFlow.first()
}
