package com.example.vpn

import android.content.Context

enum class TunnelEngine(val key: String, val labelFa: String) {
    XRAY_HEV("xray_hev", "Xray · پایدار"),
    XRAY_TUN("xray_tun", "Xray · توربو"),
    SING_BOX("singbox", "sing-box")
}

/** Selects the low-overhead Xray TUN path; the VPN service falls back to HEV if startup fails. */
object EnginePrefs {
    @Suppress("UNUSED_PARAMETER")
    fun getEngine(c: Context): TunnelEngine = TunnelEngine.XRAY_TUN

    fun isTurbo(c: Context): Boolean = getEngine(c) == TunnelEngine.XRAY_TUN
}
