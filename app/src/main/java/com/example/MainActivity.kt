package com.example

import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.XuiConfigParser
import com.example.data.model.ProxyProfileEntity
import com.example.ui.KianaViewModel
import com.example.ui.components.ConfigEditorSheet
import com.example.ui.components.JsonInspectorSheet
import com.example.ui.components.QrScannerDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PremiumHomeScreen
import com.example.data.model.UiStyle
import com.example.ui.screens.ServersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.KianaTheme
import com.example.ui.theme.KianaVpnTheme
import kotlinx.coroutines.launch

private enum class KianaTab(
    val labelFa: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("خانه", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    SERVERS("سرورها", Icons.Rounded.Dns, Icons.Outlined.Dns, "nav_servers"),
    SUBS("اشتراک", Icons.Rounded.CloudSync, Icons.Outlined.CloudSync, "nav_subs"),
    STORE("فروشگاه", Icons.Rounded.ShoppingCart, Icons.Outlined.ShoppingCart, "nav_store"),
    TOOLS("ابزارها", Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_tools"),
    SETTINGS("تنظیمات", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {
    private val viewModel: KianaViewModel by viewModels()

    private val pendingLink = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { pendingLink.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) pendingLink.value = intent?.dataString
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            KianaVpnTheme(
                accentPalette = settings.accentPalette,
                themeMode = settings.themeMode,
                luxury = settings.uiStyle == com.example.data.model.UiStyle.PREMIUM
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.example.ui.components.LocalLuxury provides (settings.uiStyle == com.example.data.model.UiStyle.PREMIUM)
                ) { KianaAppRoot(viewModel = viewModel) }
                pendingLink.value?.let { link ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { pendingLink.value = null },
                        title = { androidx.compose.material3.Text("افزودن کانفیگ؟") },
                        text = { androidx.compose.material3.Text("فقط اگر به فرستنده‌ی لینک اعتماد دارید اضافه کنید.") },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                viewModel.importSmartPayload(link)
                                pendingLink.value = null
                            }) { androidx.compose.material3.Text("افزودن") }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { pendingLink.value = null }) {
                                androidx.compose.material3.Text("لغو")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun KianaAppRoot(viewModel: KianaViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val routingRules by viewModel.routingRules.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val activeProfileId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    val tunnelStatus by viewModel.tunnelStatus.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(KianaTab.HOME) }
    var toolsInitialTab by remember { mutableIntStateOf(0) }
    var showConfigEditor by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ProxyProfileEntity?>(null) }
    var inspectingProfile by remember { mutableStateOf<ProxyProfileEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back handler returns to Home tab from secondary tabs
    if (currentTab != KianaTab.HOME) {
        BackHandler { currentTab = KianaTab.HOME }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* non-blocking: proceed cleanly either way */ }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startVpnService()
        } else {
            scope.launch { snackbarHostState.showSnackbar("مجوز VPN توسط کاربر رد شد") }
        }
    }

    fun requestToggleConnect() {
        if (viewModel.isTunnelActiveOrReady()) {
            viewModel.stopVpnService()
            return
        }
        if (activeProfile == null) {
            showConfigEditor = true
            editingProfile = null
            scope.launch { snackbarHostState.showSnackbar("ابتدا یک کانفیگ X-UI اضافه کنید") }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            viewModel.startVpnService()
        }
    }

    fun copyToClipboard(text: String, label: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        scope.launch { snackbarHostState.showSnackbar("$label در کلیپ‌بورد کپی شد") }
    }

    fun pasteFromClipboardAndImport() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (text.isBlank()) {
            scope.launch { snackbarHostState.showSnackbar("کلیپ‌بورد خالی است") }
            return
        }
        viewModel.importSmartPayload(text)
    }

    fun shareText(text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "اشتراک‌گذاری"))
        }
    }

    val kc = KianaTheme.colors

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = { com.example.ui.components.KianaBrandBar() },
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isExpanded && settings.uiStyle == UiStyle.PREMIUM) {
                    com.example.ui.components.LuxNavBar(
                        items = listOf(KianaTab.HOME, KianaTab.SERVERS, KianaTab.STORE, KianaTab.SETTINGS)
                            .map { tab -> Triple(tab.labelFa, currentTab == tab, { currentTab = tab }) },
                        tags = listOf("nav_home", "nav_servers", "nav_store", "nav_settings"),
                        connected = tunnelStatus.state == com.example.vpn.TunnelState.CONNECTED_NATIVE,
                        onPower = ::requestToggleConnect
                    )
                } else if (!isExpanded) {
                    Surface(
                        modifier = Modifier.navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = kc.cardBase,
                        shadowElevation = 8.dp
                    ) {
                        Row(Modifier.fillMaxWidth().padding(6.dp)) {
                            listOf(KianaTab.HOME, KianaTab.SERVERS, KianaTab.STORE, KianaTab.SETTINGS).forEach { tab ->
                                val selected = currentTab == tab
                                val tint = if (selected) Color.White else kc.textSecondary
                                Column(
                                    modifier = Modifier.weight(1f)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(
                                            androidx.compose.ui.graphics.Brush.linearGradient(
                                                if (selected) listOf(Color(0xFFFF8A2A), Color(0xFFFF2E63))
                                                else listOf(Color.Transparent, Color.Transparent)
                                            )
                                        )
                                        .clickable { currentTab = tab }
                                        .padding(vertical = 6.dp)
                                        .testTag(tab.testTag),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = null, tint = tint)
                                    Text(tab.labelFa, color = tint, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        KianaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelFa
                                    )
                                },
                                label = { Text(tab.labelFa) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)

                    when (currentTab) {
                        KianaTab.HOME -> {
                            if (settings.uiStyle == UiStyle.PREMIUM) {
                                PremiumHomeScreen(
                                    activeProfile = activeProfile, profileCount = profiles.size,
                                    tunnelStatus = tunnelStatus, diagnostics = diagnostics,
                                    onToggleConnect = ::requestToggleConnect,
                                    onOpenServers = { currentTab = KianaTab.SERVERS },
                                    onOpenImport = { editingProfile = null; showConfigEditor = true },
                                    onOpenQrScanner = { showQrScanner = true },
                                    onPasteImport = ::pasteFromClipboardAndImport,
                                    onPingActive = { activeProfile?.let(viewModel::pingSingle) },
                                    onPingAll = { viewModel.pingAllProfiles(null) },
                                    onCheckIp = viewModel::checkPublicIp,
                                    onOpenSubs = { currentTab = KianaTab.SUBS },
                                    onOpenTools = { toolsInitialTab = 0; currentTab = KianaTab.TOOLS },
                                    onToggleDesign = { viewModel.updateSettings { it.copy(uiStyle = UiStyle.CLASSIC) } },
                                    subscriptions = subscriptions,
                                    syncingSubscriptionIds = diagnostics.syncingSubscriptionIds,
                                    onSyncSubscriptions = viewModel::syncAllSubscriptions,
                                    modifier = contentModifier
                                )
                            } else {
                                HomeScreen(
                                    activeProfile = activeProfile, profileCount = profiles.size,
                                    tunnelStatus = tunnelStatus, diagnostics = diagnostics,
                                    onToggleConnect = ::requestToggleConnect,
                                    onOpenServers = { currentTab = KianaTab.SERVERS },
                                    onOpenImport = { editingProfile = null; showConfigEditor = true },
                                    onOpenQrScanner = { showQrScanner = true },
                                    onPasteImport = ::pasteFromClipboardAndImport,
                                    onPingActive = { activeProfile?.let(viewModel::pingSingle) },
                                    onPingAll = { viewModel.pingAllProfiles(null) },
                                    onCheckIp = viewModel::checkPublicIp,
                                    onOpenSubs = { currentTab = KianaTab.SUBS },
                                    onOpenTools = { toolsInitialTab = 0; currentTab = KianaTab.TOOLS },
                                    onToggleDesign = { viewModel.updateSettings { it.copy(uiStyle = UiStyle.PREMIUM) } },
                                    modifier = contentModifier
                                )
                            }
                        }

                        KianaTab.SERVERS -> ServersScreen(
                            profiles = profiles,
                            activeProfileId = activeProfileId ?: activeProfile?.id,
                            diagnostics = diagnostics,
                            autoPingEnabled = settings.autoPingEnabled,
                            autoPingIntervalSec = settings.autoPingIntervalSec,
                            onSelect = viewModel::selectProfile,
                            onAddClick = { editingProfile = null; showConfigEditor = true },
                            onOpenQrScanner = { showQrScanner = true },
                            onPasteClick = ::pasteFromClipboardAndImport,
                            onToggleAutoPing = {
                                viewModel.updateSettings { it.copy(autoPingEnabled = !it.autoPingEnabled) }
                            },
                            onSelectFastest = viewModel::selectFastestProfile,
                            onPingAll = viewModel::pingAllProfiles,
                            onPingSingle = viewModel::pingSingle,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onEdit = { editingProfile = it; showConfigEditor = true },
                            onInspectJson = { inspectingProfile = it },
                            onCopyUri = { copyToClipboard(viewModel.buildShareUri(it), "لینک کانفیگ") },
                            onDuplicate = viewModel::duplicateProfile,
                            onDelete = viewModel::deleteProfile,
                            modifier = contentModifier
                        )

                        KianaTab.STORE -> Column(
                            contentModifier.verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            com.example.ui.screens.StoreScreen()
                            com.example.ui.screens.MyHub()
                        }

                        KianaTab.SUBS -> SubscriptionsScreen(
                            subscriptions = subscriptions,
                            syncingIds = diagnostics.syncingSubscriptionIds,
                            onAddSubscription = { title, url -> viewModel.addSubscription(title, url) },
                            onOpenQrScanner = { showQrScanner = true },
                            onSyncOne = viewModel::syncSubscription,
                            onSyncAll = viewModel::syncAllSubscriptions,
                            onToggleEnabled = viewModel::toggleSubscriptionEnabled,
                            onCopyUrl = { copyToClipboard(it.url, "لینک اشتراک") },
                            onDelete = viewModel::deleteSubscription,
                            modifier = contentModifier
                        )

                        KianaTab.TOOLS -> ToolsScreen(
                            initialTab = toolsInitialTab,
                            routingRules = routingRules,
                            settings = settings,
                            installedApps = diagnostics.installedApps,
                            isLoadingApps = diagnostics.isLoadingApps,
                            logs = logs,
                            onLoadApps = viewModel::loadInstalledApps,
                            onAddRule = viewModel::addRoutingRule,
                            onToggleRule = viewModel::toggleRoutingRule,
                            onDeleteRule = viewModel::deleteRoutingRule,
                            onUpdateSettings = viewModel::updateSettings,
                            onCopyText = ::copyToClipboard,
                            onClearLogs = viewModel::clearLogs,
                            modifier = contentModifier
                        )

                        KianaTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onUpdateSettings = viewModel::updateSettings,
                            onExportAllCopy = {
                                scope.launch {
                                    val exported = viewModel.exportAllUris()
                                    if (exported.isBlank()) snackbarHostState.showSnackbar("کانفیگی برای خروجی نیست")
                                    else copyToClipboard(exported, "همه کانفیگ‌ها")
                                }
                            },
                            onExportAllShare = {
                                scope.launch {
                                    val exported = viewModel.exportAllUris()
                                    if (exported.isBlank()) snackbarHostState.showSnackbar("کانفیگی برای خروجی نیست")
                                    else shareText(exported)
                                }
                            },
                            onClearAll = viewModel::clearAllProfiles,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }

    if (showConfigEditor) {
        ConfigEditorSheet(
            editingProfile = editingProfile,
            onDismiss = { showConfigEditor = false; editingProfile = null },
            onOpenQrScanner = { showQrScanner = true },
            onImportSmart = { raw, subTitle -> viewModel.importSmartPayload(raw, subTitle) },
            onSaveManual = viewModel::upsertProfile
        )
    }

    if (showQrScanner) {
        QrScannerDialog(
            onQrDecoded = { decoded ->
                showQrScanner = false
                val isSub = XuiConfigParser.looksLikeSubscriptionUrl(decoded)
                viewModel.importSmartPayload(decoded)
                currentTab = if (isSub) KianaTab.SUBS else KianaTab.SERVERS
            },
            onGalleryDecodeFailed = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onDismiss = { showQrScanner = false }
        )
    }

    inspectingProfile?.let { profile ->
        JsonInspectorSheet(
            profile = profile,
            generatedJson = remember(profile, settings) { viewModel.buildJsonFor(profile) },
            shareUri = remember(profile) { viewModel.buildShareUri(profile) },
            onCopy = ::copyToClipboard,
            onShare = ::shareText,
            onDismiss = { inspectingProfile = null }
        )
    }
}
