package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentPalette
import com.example.data.model.AppSettings
import com.example.data.model.SplitTunnelMode
import com.example.data.model.ThemeMode
import com.example.data.model.UiStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kianaDataStore: DataStore<Preferences> by preferencesDataStore(name = "kiana_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val REMOTE_DNS = stringPreferencesKey("remote_dns")
        val LOCAL_DNS = stringPreferencesKey("local_dns")
        val MTU = intPreferencesKey("mtu")
        val SOCKS_PORT = intPreferencesKey("socks_port")
        val HTTP_PORT = intPreferencesKey("http_port")
        val ENABLE_FRAGMENT = booleanPreferencesKey("enable_fragment")
        val FRAGMENT_PACKETS = stringPreferencesKey("fragment_packets")
        val FRAGMENT_LENGTH = stringPreferencesKey("fragment_length")
        val FRAGMENT_INTERVAL = stringPreferencesKey("fragment_interval")
        val ENABLE_MUX = booleanPreferencesKey("enable_mux")
        val MUX_CONCURRENCY = intPreferencesKey("mux_concurrency")
        val BYPASS_LAN = booleanPreferencesKey("bypass_lan")
        val BYPASS_IRAN = booleanPreferencesKey("bypass_iran")
        val BLOCK_ADS = booleanPreferencesKey("block_ads")
        val ENABLE_IPV6 = booleanPreferencesKey("enable_ipv6")
        val ALLOW_INSECURE_GLOBAL = booleanPreferencesKey("allow_insecure_global")
        val AUTO_PING_IMPORT = booleanPreferencesKey("auto_ping_import")
        val AUTO_PING_ENABLED = booleanPreferencesKey("auto_ping_enabled")
        val AUTO_PING_INTERVAL = intPreferencesKey("auto_ping_interval")
        val SPLIT_MODE = stringPreferencesKey("split_mode")
        val SPLIT_PACKAGES = stringSetPreferencesKey("split_packages")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UI_STYLE = stringPreferencesKey("ui_style")
        val DOMAIN_STRATEGY = stringPreferencesKey("domain_strategy")
        val LOG_LEVEL = stringPreferencesKey("log_level")
    }

    val activeProfileId: Flow<String?> = context.kianaDataStore.data.map { it[Keys.ACTIVE_PROFILE_ID] }

    val settingsFlow: Flow<AppSettings> = context.kianaDataStore.data.map { pref ->
        AppSettings(
            remoteDns = pref[Keys.REMOTE_DNS] ?: "https://1.1.1.1/dns-query",
            localDns = pref[Keys.LOCAL_DNS] ?: "223.5.5.5",
            mtu = pref[Keys.MTU] ?: 1420,
            socksPort = pref[Keys.SOCKS_PORT] ?: 10808,
            httpPort = pref[Keys.HTTP_PORT] ?: 10809,
            enableFragment = pref[Keys.ENABLE_FRAGMENT] ?: false,
            fragmentPackets = pref[Keys.FRAGMENT_PACKETS] ?: "tlshello",
            fragmentLength = pref[Keys.FRAGMENT_LENGTH] ?: "100-200",
            fragmentInterval = pref[Keys.FRAGMENT_INTERVAL] ?: "10-20",
            enableMux = pref[Keys.ENABLE_MUX] ?: false,
            muxConcurrency = pref[Keys.MUX_CONCURRENCY] ?: 8,
            bypassLan = pref[Keys.BYPASS_LAN] ?: true,
            bypassIran = pref[Keys.BYPASS_IRAN] ?: true,
            blockAds = pref[Keys.BLOCK_ADS] ?: true,
            enableIpv6 = pref[Keys.ENABLE_IPV6] ?: false,
            allowInsecureGlobal = pref[Keys.ALLOW_INSECURE_GLOBAL] ?: false,
            autoPingOnImport = pref[Keys.AUTO_PING_IMPORT] ?: true,
            autoPingEnabled = pref[Keys.AUTO_PING_ENABLED] ?: false,
            autoPingIntervalSec = pref[Keys.AUTO_PING_INTERVAL] ?: 30,
            splitTunnelMode = SplitTunnelMode.entries.firstOrNull { it.key == pref[Keys.SPLIT_MODE] }
                ?: SplitTunnelMode.OFF,
            splitTunnelPackages = pref[Keys.SPLIT_PACKAGES] ?: emptySet(),
            accentPalette = AccentPalette.entries.firstOrNull { it.key == pref[Keys.ACCENT_PALETTE] }
                ?: AccentPalette.JADE,
            themeMode = ThemeMode.entries.firstOrNull { it.key == pref[Keys.THEME_MODE] }
                ?: ThemeMode.SYSTEM,
            uiStyle = UiStyle.entries.firstOrNull { it.key == pref[Keys.UI_STYLE] } ?: UiStyle.CLASSIC,
            domainStrategy = pref[Keys.DOMAIN_STRATEGY] ?: "IPIfNonMatch",
            logLevel = pref[Keys.LOG_LEVEL] ?: "warning"
        )
    }

    suspend fun setActiveProfileId(id: String?) {
        context.kianaDataStore.edit { pref ->
            if (id == null) pref.remove(Keys.ACTIVE_PROFILE_ID)
            else pref[Keys.ACTIVE_PROFILE_ID] = id
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.kianaDataStore.edit { pref ->
            val current = AppSettings(
                remoteDns = pref[Keys.REMOTE_DNS] ?: "https://1.1.1.1/dns-query",
                localDns = pref[Keys.LOCAL_DNS] ?: "223.5.5.5",
                mtu = pref[Keys.MTU] ?: 1420,
                socksPort = pref[Keys.SOCKS_PORT] ?: 10808,
                httpPort = pref[Keys.HTTP_PORT] ?: 10809,
                enableFragment = pref[Keys.ENABLE_FRAGMENT] ?: false,
                fragmentPackets = pref[Keys.FRAGMENT_PACKETS] ?: "tlshello",
                fragmentLength = pref[Keys.FRAGMENT_LENGTH] ?: "100-200",
                fragmentInterval = pref[Keys.FRAGMENT_INTERVAL] ?: "10-20",
                enableMux = pref[Keys.ENABLE_MUX] ?: false,
                muxConcurrency = pref[Keys.MUX_CONCURRENCY] ?: 8,
                bypassLan = pref[Keys.BYPASS_LAN] ?: true,
                bypassIran = pref[Keys.BYPASS_IRAN] ?: true,
                blockAds = pref[Keys.BLOCK_ADS] ?: true,
                enableIpv6 = pref[Keys.ENABLE_IPV6] ?: false,
                allowInsecureGlobal = pref[Keys.ALLOW_INSECURE_GLOBAL] ?: false,
                autoPingOnImport = pref[Keys.AUTO_PING_IMPORT] ?: true,
                autoPingEnabled = pref[Keys.AUTO_PING_ENABLED] ?: false,
                autoPingIntervalSec = pref[Keys.AUTO_PING_INTERVAL] ?: 30,
                splitTunnelMode = SplitTunnelMode.entries.firstOrNull { it.key == pref[Keys.SPLIT_MODE] }
                    ?: SplitTunnelMode.OFF,
                splitTunnelPackages = pref[Keys.SPLIT_PACKAGES] ?: emptySet(),
                accentPalette = AccentPalette.entries.firstOrNull { it.key == pref[Keys.ACCENT_PALETTE] }
                    ?: AccentPalette.JADE,
                themeMode = ThemeMode.entries.firstOrNull { it.key == pref[Keys.THEME_MODE] }
                    ?: ThemeMode.SYSTEM,
            uiStyle = UiStyle.entries.firstOrNull { it.key == pref[Keys.UI_STYLE] } ?: UiStyle.CLASSIC,
                domainStrategy = pref[Keys.DOMAIN_STRATEGY] ?: "IPIfNonMatch",
                logLevel = pref[Keys.LOG_LEVEL] ?: "warning"
            )
            val next = transform(current)
            pref[Keys.REMOTE_DNS] = next.remoteDns
            pref[Keys.LOCAL_DNS] = next.localDns
            pref[Keys.MTU] = next.mtu
            pref[Keys.SOCKS_PORT] = next.socksPort
            pref[Keys.HTTP_PORT] = next.httpPort
            pref[Keys.ENABLE_FRAGMENT] = next.enableFragment
            pref[Keys.FRAGMENT_PACKETS] = next.fragmentPackets
            pref[Keys.FRAGMENT_LENGTH] = next.fragmentLength
            pref[Keys.FRAGMENT_INTERVAL] = next.fragmentInterval
            pref[Keys.ENABLE_MUX] = next.enableMux
            pref[Keys.MUX_CONCURRENCY] = next.muxConcurrency
            pref[Keys.BYPASS_LAN] = next.bypassLan
            pref[Keys.BYPASS_IRAN] = next.bypassIran
            pref[Keys.BLOCK_ADS] = next.blockAds
            pref[Keys.ENABLE_IPV6] = next.enableIpv6
            pref[Keys.ALLOW_INSECURE_GLOBAL] = next.allowInsecureGlobal
            pref[Keys.AUTO_PING_IMPORT] = next.autoPingOnImport
            pref[Keys.AUTO_PING_ENABLED] = next.autoPingEnabled
            pref[Keys.AUTO_PING_INTERVAL] = next.autoPingIntervalSec
            pref[Keys.SPLIT_MODE] = next.splitTunnelMode.key
            pref[Keys.SPLIT_PACKAGES] = next.splitTunnelPackages
            pref[Keys.ACCENT_PALETTE] = next.accentPalette.key
            pref[Keys.THEME_MODE] = next.themeMode.key
            pref[Keys.UI_STYLE] = next.uiStyle.key
            pref[Keys.DOMAIN_STRATEGY] = next.domainStrategy
            pref[Keys.LOG_LEVEL] = next.logLevel
        }
    }
}
