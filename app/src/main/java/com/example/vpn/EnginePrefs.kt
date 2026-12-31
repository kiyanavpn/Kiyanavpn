package com.example.vpn

import android.content.Context

enum class TunnelEngine(val key: String, val labelFa: String) {
    XRAY_HEV("xray_hev", "Xray · پایدار"),
    XRAY_TUN("xray_tun", "Xray · توربو"),
    SING_BOX("singbox", "sing-box")
}

/** User-selected proxy core. HEV forwards Android TUN packets to the selected local SOCKS core. */
object EnginePrefs {
    private fun prefs(c: Context) = c.getSharedPreferences("engine", Context.MODE_PRIVATE)

    fun getEngine(c: Context): TunnelEngine {
        val stored = prefs(c).getString("engine", null)
        if (stored != null) return TunnelEngine.entries.firstOrNull { it.key == stored } ?: TunnelEngine.XRAY_HEV
        return if (prefs(c).getBoolean("turbo", false)) TunnelEngine.XRAY_TUN else TunnelEngine.XRAY_HEV
    }

    fun setEngine(c: Context, engine: TunnelEngine) {
        prefs(c).edit().putString("engine", engine.key).putBoolean("turbo", engine == TunnelEngine.XRAY_TUN).apply()
    }

    fun isTurbo(c: Context): Boolean = getEngine(c) == TunnelEngine.XRAY_TUN
    fun setTurbo(c: Context, value: Boolean) = setEngine(c, if (value) TunnelEngine.XRAY_TUN else TunnelEngine.XRAY_HEV)
}
