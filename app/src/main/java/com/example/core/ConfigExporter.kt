package com.example.core

import android.util.Base64
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.ProxyProtocol
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object ConfigExporter {

    fun toShareUri(p: ProxyProfileEntity): String {
        if (p.rawUri.isNotBlank() &&
            !p.rawUri.contains("[Interface]", ignoreCase = true)
        ) {
            return p.rawUri
        }
        return when (p.protocolEnum) {
            ProxyProtocol.VLESS -> buildVlessUri(p)
            ProxyProtocol.VMESS -> buildVmessUri(p)
            ProxyProtocol.TROJAN -> buildTrojanUri(p)
            ProxyProtocol.SHADOWSOCKS -> buildShadowsocksUri(p)
            ProxyProtocol.WIREGUARD -> buildWireGuardUri(p)
            ProxyProtocol.HYSTERIA2 -> buildHysteria2Uri(p)
            ProxyProtocol.SOCKS -> "socks5://${p.address}:${p.port}#${enc(p.remark)}"
            ProxyProtocol.HTTP -> "${if (p.security == "tls") "https" else "http"}://${p.address}:${p.port}#${enc(p.remark)}"
        }
    }

    private fun buildVlessUri(p: ProxyProfileEntity): String {
        val params = LinkedHashMap<String, String>()
        params["encryption"] = p.encryption.ifBlank { "none" }
        params["security"] = p.security.ifBlank { "none" }
        params["type"] = p.network.ifBlank { "tcp" }
        if (p.flow.isNotBlank()) params["flow"] = p.flow
        if (p.sni.isNotBlank()) params["sni"] = p.sni
        if (p.fingerprint.isNotBlank()) params["fp"] = p.fingerprint
        if (p.alpn.isNotBlank()) params["alpn"] = p.alpn
        if (p.publicKey.isNotBlank()) params["pbk"] = p.publicKey
        if (p.shortId.isNotBlank()) params["sid"] = p.shortId
        if (p.spiderX.isNotBlank()) params["spx"] = p.spiderX
        if (p.host.isNotBlank()) params["host"] = p.host
        if (p.path.isNotBlank()) params["path"] = p.path
        if (p.serviceName.isNotBlank()) params["serviceName"] = p.serviceName
        if (p.headerType.isNotBlank() && p.headerType != "none") params["headerType"] = p.headerType
        if (p.allowInsecure) params["allowInsecure"] = "1"
        val query = params.entries.joinToString("&") { "${it.key}=${enc(it.value)}" }
        return "vless://${enc(p.userIdOrPassword)}@${p.address}:${p.port}?$query#${enc(p.remark)}"
    }

    private fun buildVmessUri(p: ProxyProfileEntity): String {
        val json = JSONObject().apply {
            put("v", "2")
            put("ps", p.remark)
            put("add", p.address)
            put("port", p.port.toString())
            put("id", p.userIdOrPassword)
            put("aid", p.alterId.toString())
            put("scy", p.encryption.ifBlank { "auto" })
            put("net", p.network.ifBlank { "tcp" })
            put("type", p.headerType.ifBlank { "none" })
            put("host", p.host)
            put("path", if (p.network == "grpc") p.serviceName else p.path)
            put("tls", if (p.security == "tls") "tls" else "")
            put("sni", p.sni)
            put("alpn", p.alpn)
            put("fp", p.fingerprint)
        }
        val b64 = Base64.encodeToString(json.toString().toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        return "vmess://$b64"
    }

    private fun buildTrojanUri(p: ProxyProfileEntity): String {
        val params = LinkedHashMap<String, String>()
        params["security"] = p.security.ifBlank { "tls" }
        params["type"] = p.network.ifBlank { "tcp" }
        if (p.sni.isNotBlank()) params["sni"] = p.sni
        if (p.fingerprint.isNotBlank()) params["fp"] = p.fingerprint
        if (p.alpn.isNotBlank()) params["alpn"] = p.alpn
        if (p.host.isNotBlank()) params["host"] = p.host
        if (p.path.isNotBlank()) params["path"] = p.path
        if (p.serviceName.isNotBlank()) params["serviceName"] = p.serviceName
        if (p.allowInsecure) params["allowInsecure"] = "1"
        val query = params.entries.joinToString("&") { "${it.key}=${enc(it.value)}" }
        return "trojan://${enc(p.userIdOrPassword)}@${p.address}:${p.port}?$query#${enc(p.remark)}"
    }

    private fun buildShadowsocksUri(p: ProxyProfileEntity): String {
        val creds = "${p.method.ifBlank { "aes-256-gcm" }}:${p.userIdOrPassword}"
        val b64 = Base64.encodeToString(creds.toByteArray(StandardCharsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "ss://$b64@${p.address}:${p.port}#${enc(p.remark)}"
    }

    private fun buildWireGuardUri(p: ProxyProfileEntity): String {
        val params = LinkedHashMap<String, String>()
        if (p.publicKey.isNotBlank()) params["publickey"] = p.publicKey
        if (p.wgLocalAddress.isNotBlank()) params["address"] = p.wgLocalAddress
        params["mtu"] = p.wgMtu.toString()
        if (p.wgReserved.isNotBlank()) params["reserved"] = p.wgReserved
        val query = params.entries.joinToString("&") { "${it.key}=${enc(it.value)}" }
        return "wireguard://${enc(p.userIdOrPassword)}@${p.address}:${p.port}?$query#${enc(p.remark)}"
    }

    private fun buildHysteria2Uri(p: ProxyProfileEntity): String {
        val params = LinkedHashMap<String, String>()
        if (p.sni.isNotBlank()) params["sni"] = p.sni
        if (p.allowInsecure) params["insecure"] = "1"
        if (p.obfs.isNotBlank()) params["obfs"] = p.obfs
        if (p.obfsPassword.isNotBlank()) params["obfs-password"] = p.obfsPassword
        val query = params.entries.joinToString("&") { "${it.key}=${enc(it.value)}" }
        return "hy2://${enc(p.userIdOrPassword)}@${p.address}:${p.port}?$query#${enc(p.remark)}"
    }

    private fun enc(value: String): String =
        runCatching { URLEncoder.encode(value, "UTF-8").replace("+", "%20") }.getOrDefault(value)
}
