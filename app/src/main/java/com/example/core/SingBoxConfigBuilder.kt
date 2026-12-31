package com.example.core

import org.json.JSONArray
import org.json.JSONObject

object SingBoxConfigBuilder {
    fun build(xrayConfig: String, socksPort: Int, httpPort: Int, password: String, remoteDns: String): String {
        require(socksPort in 1024..65535 && httpPort in 1024..65535 && socksPort != httpPort)
        val root = JSONObject(xrayConfig)
        val outs = root.getJSONArray("outbounds")
        val src = (0 until outs.length()).mapNotNull { outs.optJSONObject(it) }.firstOrNull { it.optString("tag") == "proxy" } ?: error("Missing proxy outbound")
        val stream = src.optJSONObject("streamSettings") ?: JSONObject()
        val cfg = src.optJSONObject("settings") ?: JSONObject()
        val protocol = src.optString("protocol").lowercase()
        val out = JSONObject().put("tag", "proxy")
        when (protocol) {
            "vless", "vmess" -> {
                val server = cfg.optJSONArray("vnext")?.optJSONObject(0) ?: error("Missing server")
                val user = server.optJSONArray("users")?.optJSONObject(0) ?: error("Missing user")
                out.put("type", protocol).put("server", server.getString("address")).put("server_port", server.getInt("port")).put("uuid", user.getString("id"))
                if (protocol == "vless") {
                    if (user.optString("flow").isNotBlank()) out.put("flow", user.optString("flow"))
                    out.put("packet_encoding", "xudp")
                } else out.put("alter_id", user.optInt("alterId")).put("security", user.optString("security", "auto"))
            }
            "trojan", "shadowsocks" -> {
                val server = cfg.optJSONArray("servers")?.optJSONObject(0) ?: error("Missing server")
                out.put("type", protocol).put("server", server.getString("address")).put("server_port", server.getInt("port"))
                if (protocol == "trojan") out.put("password", server.optString("password"))
                else out.put("method", server.optString("method", "aes-256-gcm")).put("password", server.optString("password"))
            }
            else -> error("sing-box supports VLESS, VMess, Trojan and Shadowsocks in this build")
        }
        val security = stream.optString("security").lowercase()
        if (security == "tls" || security == "reality") {
            val tlsSource = stream.optJSONObject("tlsSettings") ?: JSONObject()
            val realitySource = stream.optJSONObject("realitySettings") ?: JSONObject()
            val tls = JSONObject().put("enabled", true)
            val sni = if (security == "reality") realitySource.optString("serverName") else tlsSource.optString("serverName")
            if (sni.isNotBlank()) tls.put("server_name", sni)
            if (tlsSource.optBoolean("allowInsecure")) tls.put("insecure", true)
            tlsSource.optJSONArray("alpn")?.let { if (it.length() > 0) tls.put("alpn", it) }
            val fp = if (security == "reality") realitySource.optString("fingerprint") else tlsSource.optString("fingerprint")
            if (fp.isNotBlank()) tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", fp))
            if (security == "reality") tls.put("reality", JSONObject().put("enabled", true).put("public_key", realitySource.optString("publicKey")).put("short_id", realitySource.optString("shortId")))
            out.put("tls", tls)
        }
        when (stream.optString("network", "tcp").lowercase()) {
            "", "tcp" -> Unit
            "ws" -> {
                val ws = stream.optJSONObject("wsSettings") ?: JSONObject()
                val headers = JSONObject()
                ws.optJSONObject("headers")?.let { h -> val it = h.keys(); while (it.hasNext()) { val k = it.next(); headers.put(k, h.opt(k)) } }
                if (ws.optString("host").isNotBlank() && !headers.has("Host")) headers.put("Host", ws.optString("host"))
                out.put("transport", JSONObject().put("type", "ws").put("path", ws.optString("path", "/")).put("headers", headers))
            }
            "grpc" -> out.put("transport", JSONObject().put("type", "grpc").put("service_name", stream.optJSONObject("grpcSettings")?.optString("serviceName").orEmpty()))
            else -> error("Unsupported sing-box transport")
        }
        return JSONObject().apply {
            put("log", JSONObject().put("level", "warn"))
            put("dns", JSONObject().put("servers", JSONArray().put(JSONObject().put("tag", "remote-dns").put("address", remoteDns.ifBlank { "https://1.1.1.1/dns-query" }).put("detour", "proxy"))).put("final", "remote-dns"))
            put("inbounds", JSONArray()
                .put(JSONObject().put("type", "socks").put("tag", "kiana-socks").put("listen", "127.0.0.1").put("listen_port", socksPort).put("users", JSONArray().put(JSONObject().put("username", "kiana").put("password", password))).put("udp", true).put("sniff", true).put("sniff_override_destination", true))
                .put(JSONObject().put("type", "http").put("tag", "kiana-http").put("listen", "127.0.0.1").put("listen_port", httpPort).put("users", JSONArray().put(JSONObject().put("username", "kiana").put("password", password))).put("sniff", true).put("sniff_override_destination", true)))
            put("outbounds", JSONArray().put(out).put(JSONObject().put("type", "direct").put("tag", "direct")))
            put("route", JSONObject().put("auto_detect_interface", false).put("final", "proxy").put("rules", JSONArray().put(JSONObject().put("protocol", "dns").put("action", "hijack-dns"))))
        }.toString(2)
    }
}
