package com.example.vpn

import android.content.Context

/** Which tunnel engine carries the traffic: hev-socks5-tunnel (stable) or Xray's own TUN (turbo). */
object EnginePrefs {
    private fun prefs(c: Context) = c.getSharedPreferences("engine", Context.MODE_PRIVATE)
    fun isTurbo(c: Context): Boolean = prefs(c).getBoolean("turbo", false)
    fun setTurbo(c: Context, value: Boolean) = prefs(c).edit().putBoolean("turbo", value).apply()
}
