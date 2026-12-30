package com.example.core

import org.json.JSONObject

data class CoreInboundPorts(val socksPort: Int, val httpPort: Int)

object CoreConfigValidator {
    /** Validate local inbounds before establishing the Android TUN interface. */
    fun validate(configJson: String): CoreInboundPorts {
        require(configJson.isNotBlank()) { "پیکربندی Xray خالی است" }
        val root = JSONObject(configJson)
        val inbounds = root.optJSONArray("inbounds")
            ?: error("ورودی‌های شبکه در پیکربندی پیدا نشدند")

        var socksPort: Int? = null
        var httpPort: Int? = null
        val tags = mutableSetOf<String>()

        for (index in 0 until inbounds.length()) {
            val inbound = inbounds.optJSONObject(index) ?: continue
            val tag = inbound.optString("tag")
            require(tag.isNotBlank() && tags.add(tag)) { "برچسب ورودی‌ها خالی یا تکراری است" }
            val port = inbound.optInt("port", -1)
            if (tag == "tun") {
                require(inbound.optString("protocol") == "socks") { "ورودی tun باید از نوع SOCKS باشد" }
                require(inbound.optString("listen") == "127.0.0.1") { "ورودی SOCKS باید فقط روی localhost گوش کند" }
                socksPort = port
            }
            if (tag == "http") {
                require(inbound.optString("protocol") == "http") { "ورودی http باید از نوع HTTP باشد" }
                require(inbound.optString("listen") == "127.0.0.1") { "ورودی HTTP باید فقط روی localhost گوش کند" }
                httpPort = port
            }
        }

        val socks = socksPort ?: error("ورودی SOCKS با برچسب tun پیدا نشد")
        val http = httpPort ?: error("ورودی HTTP با برچسب http پیدا نشد")
        require(socks in 1024..65535 && http in 1024..65535) { "پورت‌های داخلی باید بین ۱۰۲۴ تا ۶۵۵۳۵ باشند" }
        require(socks != http) { "پورت‌های SOCKS و HTTP نباید یکسان باشند" }

        val outbounds = root.optJSONArray("outbounds") ?: error("خروجی‌های شبکه در پیکربندی پیدا نشدند")
        val hasProxy = (0 until outbounds.length()).any { outbounds.optJSONObject(it)?.optString("tag") == "proxy" }
        require(hasProxy) { "خروجی اصلی با برچسب proxy پیدا نشد" }
        return CoreInboundPorts(socks, http)
    }
}
