package com.example.core

import android.util.Base64
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.ProxyProtocol
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ParseBatchResult(
    val profiles: List<ProxyProfileEntity>,
    val errors: List<String>
)

object XuiConfigParser {

    fun looksLikeSubscriptionUrl(raw: String): Boolean {
        val parsed = runCatching { URI(sanitizeUriForJava(raw.trim())) }.getOrNull() ?: return false
        if (parsed.scheme?.lowercase() !in setOf("http", "https")) return false
        if (!parsed.userInfo.isNullOrBlank()) return false

        val hasEndpointPort = parsed.port in 1..65535
        val hasResourcePath = !parsed.rawPath.isNullOrBlank() && parsed.rawPath != "/"
        val hasQuery = !parsed.rawQuery.isNullOrBlank()
        return !hasEndpointPort || hasResourcePath || hasQuery
    }

    fun parseBatch(rawInput: String, subscriptionId: String? = null): ParseBatchResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParseBatchResult(emptyList(), listOf("ورودی خالی است"))

        // 1. Check raw Xray JSON object/array
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val fromJson = parseXrayJsonBatch(trimmed, subscriptionId)
            if (fromJson.isNotEmpty()) return ParseBatchResult(fromJson, emptyList())
        }

        // 2. Check WireGuard INI config
        if (trimmed.contains("[Interface]", ignoreCase = true) && trimmed.contains("[Peer]", ignoreCase = true)) {
            val wg = parseWireGuardIni(trimmed, subscriptionId)
            return if (wg != null) {
                ParseBatchResult(listOf(wg), emptyList())
            } else {
                ParseBatchResult(emptyList(), listOf("ساختار کانفیگ WireGuard معتبر نیست"))
            }
        }

        // 3. Auto-decode Base64 subscription payload if no URI scheme detected
        val expandedText = if (!containsKnownScheme(trimmed)) {
            tryDecodeBase64(trimmed) ?: trimmed
        } else {
            trimmed
        }

        val profiles = mutableListOf<ProxyProfileEntity>()
        val errors = mutableListOf<String>()
        val lines = expandedText.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }

        lines.forEachIndexed { idx, line ->
            val parsed = parseSingleUri(line, subscriptionId)
            if (parsed != null) {
                profiles.add(parsed)
            } else if (lines.size <= 5) {
                errors.add("خط ${idx + 1} شناسایی نشد")
            }
        }

        if (profiles.isEmpty() && errors.isEmpty()) {
            errors.add("هیچ کانفیگ معتبری در متن یافت نشد")
        }
        return ParseBatchResult(profiles, errors)
    }

    fun parseSingleUri(rawLine: String, subscriptionId: String? = null): ProxyProfileEntity? {
        val uri = rawLine.trim()
        return runCatching {
            when {
                uri.startsWith("vless://", true) -> parseVless(uri, subscriptionId)
                uri.startsWith("vmess://", true) -> parseVmess(uri, subscriptionId)
                uri.startsWith("trojan://", true) -> parseTrojan(uri, subscriptionId)
                uri.startsWith("ss://", true) -> parseShadowsocks(uri, subscriptionId)
                uri.startsWith("wireguard://", true) || uri.startsWith("wg://", true) ->
                    parseWireGuardUri(uri, subscriptionId)
                uri.startsWith("hy2://", true) || uri.startsWith("hysteria2://", true) ->
                    parseHysteria2(uri, subscriptionId)
                uri.startsWith("socks://", true) || uri.startsWith("socks5://", true) ->
                    parseSocksOrHttp(uri, ProxyProtocol.SOCKS, subscriptionId)
                uri.startsWith("http://", true) || uri.startsWith("https://", true) ->
                    parseSocksOrHttp(uri, ProxyProtocol.HTTP, subscriptionId)
                else -> null
            }
        }.getOrNull()
    }

    private fun parseVless(uriStr: String, subId: String?): ProxyProfileEntity? {
        val (basePart, fragment) = splitFragment(uriStr)
        val parsed = URI(sanitizeUriForJava(basePart))
        val uuid = parsed.userInfo?.takeIf { it.isNotBlank() } ?: return null
        val host = cleanHost(parsed.host) ?: return null
        val port = parsed.port.takeIf { it in 1..65535 } ?: 443
        val q = parseQuery(parsed.rawQuery)
        val remark = urlDecode(fragment).ifBlank { "VLESS · $host:$port" }
        val detectedSecurity = normalizeVlessSecurity(
            explicit = urlDecode(q["security"].orEmpty()),
            publicKey = q["pbk"],
            shortId = q["sid"],
            sni = q["sni"],
            fallback = if (isPrivateOrLocalHost(host)) "none" else "tls"
        )

        return ProxyProfileEntity(
            remark = remark,
            protocol = ProxyProtocol.VLESS.scheme,
            address = host,
            port = port,
            userIdOrPassword = urlDecode(uuid),
            encryption = q["encryption"].orEmpty().ifBlank { "none" },
            flow = q["flow"].orEmpty(),
            network = q["type"].orEmpty().ifBlank { "tcp" }.lowercase(),
            headerType = q["headerType"].orEmpty().ifBlank { "none" },
            host = urlDecode(q["host"].orEmpty()),
            path = urlDecode(q["path"].orEmpty()),
            serviceName = urlDecode(q["serviceName"].orEmpty()),
            grpcMode = q["mode"].orEmpty().ifBlank { "gun" },
            authority = urlDecode(q["authority"].orEmpty()),
            seed = urlDecode(q["seed"].orEmpty()),
            quicSecurity = q["quicSecurity"].orEmpty().ifBlank { "none" },
            quicKey = urlDecode(q["key"].orEmpty()),
            xhttpMode = q["mode"].orEmpty().ifBlank { "auto" },
            xhttpExtra = urlDecode(q["extra"].orEmpty()),
            security = detectedSecurity,
            sni = urlDecode(q["sni"].orEmpty()),
            alpn = urlDecode(q["alpn"].orEmpty()),
            fingerprint = q["fp"].orEmpty(),
            publicKey = q["pbk"].orEmpty(),
            shortId = q["sid"].orEmpty(),
            spiderX = urlDecode(q["spx"].orEmpty()),
            mldsa65Verify = q["pqv"].orEmpty(),
            allowInsecure = isTruthy(q["allowInsecure"] ?: q["insecure"]),
            subscriptionId = subId,
            rawUri = uriStr
        )
    }

    private fun parseVmess(uriStr: String, subId: String?): ProxyProfileEntity? {
        val payload = uriStr.substringAfter("://").substringBefore("#").trim()
        val decoded = tryDecodeBase64(payload) ?: return null
        val json = JSONObject(decoded)
        val address = json.optString("add").trim().takeIf { it.isNotEmpty() } ?: return null
        val port = json.optString("port").toIntOrNull() ?: json.optInt("port", 443)
        val uuid = json.optString("id").trim().takeIf { it.isNotEmpty() } ?: return null
        val net = json.optString("net", "tcp").lowercase()
        val tls = json.optString("tls", "none").lowercase()
        val remark = json.optString("ps").ifBlank { "VMess · $address:$port" }

        return ProxyProfileEntity(
            remark = remark,
            protocol = ProxyProtocol.VMESS.scheme,
            address = address,
            port = port.coerceIn(1, 65535),
            userIdOrPassword = uuid,
            alterId = json.optString("aid").toIntOrNull() ?: json.optInt("aid", 0),
            encryption = json.optString("scy", "auto").ifBlank { "auto" },
            network = net,
            headerType = json.optString("type", "none").ifBlank { "none" },
            host = json.optString("host"),
            path = json.optString("path"),
            serviceName = if (net == "grpc") json.optString("path") else "",
            grpcMode = if (net == "grpc") json.optString("type", "gun") else "gun",
            authority = json.optString("authority"),
            security = if (tls == "tls") "tls" else "none",
            sni = json.optString("sni").ifBlank { json.optString("host") },
            alpn = json.optString("alpn"),
            fingerprint = json.optString("fp"),
            allowInsecure = json.optBoolean("allowInsecure", false) || isTruthy(json.optString("allowInsecure")),
            subscriptionId = subId,
            rawUri = uriStr
        )
    }

    private fun parseTrojan(uriStr: String, subId: String?): ProxyProfileEntity? {
        val (basePart, fragment) = splitFragment(uriStr)
        val parsed = URI(sanitizeUriForJava(basePart))
        val password = parsed.userInfo?.takeIf { it.isNotBlank() } ?: return null
        val host = cleanHost(parsed.host) ?: return null
        val port = parsed.port.takeIf { it in 1..65535 } ?: 443
        val q = parseQuery(parsed.rawQuery)
        val remark = urlDecode(fragment).ifBlank { "Trojan · $host:$port" }

        return ProxyProfileEntity(
            remark = remark,
            protocol = ProxyProtocol.TROJAN.scheme,
            address = host,
            port = port,
            userIdOrPassword = urlDecode(password),
            flow = q["flow"].orEmpty(),
            network = q["type"].orEmpty().ifBlank { "tcp" }.lowercase(),
            headerType = q["headerType"].orEmpty().ifBlank { "none" },
            host = urlDecode(q["host"].orEmpty()),
            path = urlDecode(q["path"].orEmpty()),
            serviceName = urlDecode(q["serviceName"].orEmpty()),
            grpcMode = q["mode"].orEmpty().ifBlank { "gun" },
            authority = urlDecode(q["authority"].orEmpty()),
            security = q["security"].orEmpty().ifBlank { "tls" }.lowercase(),
            sni = urlDecode(q["sni"].orEmpty().ifBlank { host }),
            alpn = urlDecode(q["alpn"].orEmpty()),
            fingerprint = q["fp"].orEmpty(),
            publicKey = q["pbk"].orEmpty(),
            shortId = q["sid"].orEmpty(),
            spiderX = urlDecode(q["spx"].orEmpty()),
            allowInsecure = isTruthy(q["allowInsecure"] ?: q["insecure"]),
            subscriptionId = subId,
            rawUri = uriStr
        )
    }

    private fun parseShadowsocks(uriStr: String, subId: String?): ProxyProfileEntity? {
        val (basePart, fragment) = splitFragment(uriStr)
        val afterScheme = basePart.substringAfter("://")
        val remarkDefault = urlDecode(fragment)

        // Format A: SIP002 ss://userinfo@host:port/?plugin=...#remark
        if (afterScheme.contains("@")) {
            val userInfoRaw = afterScheme.substringBefore("@")
            val hostAndQuery = afterScheme.substringAfter("@")
            val queryPart = hostAndQuery.substringAfter("?", "")
            val hostPort = hostAndQuery.substringBefore("?").trimEnd('/')
            val (host, port) = splitHostPort(hostPort, 8388) ?: return null

            val decodedUser = if (userInfoRaw.contains(":")) {
                urlDecode(userInfoRaw)
            } else {
                tryDecodeBase64(urlDecode(userInfoRaw)) ?: urlDecode(userInfoRaw)
            }
            val method = decodedUser.substringBefore(":")
            val password = decodedUser.substringAfter(":", "")
            val q = parseQuery(queryPart)

            return ProxyProfileEntity(
                remark = remarkDefault.ifBlank { "SS · $host:$port" },
                protocol = ProxyProtocol.SHADOWSOCKS.scheme,
                address = host,
                port = port,
                method = method,
                userIdOrPassword = password,
                network = "tcp",
                security = "none",
                path = urlDecode(q["plugin"].orEmpty()),
                subscriptionId = subId,
                rawUri = uriStr
            )
        }

        // Format B: Legacy ss://base64(method:password@host:port)#remark
        val decoded = tryDecodeBase64(afterScheme.trimEnd('/')) ?: return null
        val userPart = decoded.substringBeforeLast("@", "")
        val hostPart = decoded.substringAfterLast("@", "")
        if (userPart.isEmpty() || hostPart.isEmpty()) return null
        val (host, port) = splitHostPort(hostPart, 8388) ?: return null

        return ProxyProfileEntity(
            remark = remarkDefault.ifBlank { "SS · $host:$port" },
            protocol = ProxyProtocol.SHADOWSOCKS.scheme,
            address = host,
            port = port,
            method = userPart.substringBefore(":"),
            userIdOrPassword = userPart.substringAfter(":", ""),
            network = "tcp",
            security = "none",
            subscriptionId = subId,
            rawUri = uriStr
        )
    }

    private fun parseWireGuardUri(uriStr: String, subId: String?): ProxyProfileEntity? {
        val (basePart, fragment) = splitFragment(uriStr)
        val parsed = URI(sanitizeUriForJava(basePart))
        val privateKey = parsed.userInfo?.takeIf { it.isNotBlank() } ?: return null
        val host = cleanHost(parsed.host) ?: return null
        val port = parsed.port.takeIf { it in 1..65535 } ?: 51820
        val q = parseQuery(parsed.rawQuery)

        return ProxyProfileEntity(
            remark = urlDecode(fragment).ifBlank { "WG · $host:$port" },
            protocol = ProxyProtocol.WIREGUARD.scheme,
            address = host,
            port = port,
            userIdOrPassword = urlDecode(privateKey),
            publicKey = urlDecode(q["publickey"] ?: q["publicKey"] ?: ""),
            wgLocalAddress = urlDecode(q["address"].orEmpty().ifBlank { "172.16.0.2/32" }),
            wgReserved = urlDecode(q["reserved"].orEmpty()),
            wgMtu = q["mtu"]?.toIntOrNull() ?: 1420,
            wgPresharedKey = urlDecode(q["presharedkey"] ?: q["psk"] ?: ""),
            network = "udp",
            security = "none",
            subscriptionId = subId,
            rawUri = uriStr
        )
    }

    private fun parseWireGuardIni(iniText: String, subId: String?): ProxyProfileEntity? {
        val map = mutableMapOf<String, String>()
        for (line in iniText.lines()) {
            val clean = line.substringBefore("#").trim()
            if (clean.contains("=")) {
                val k = clean.substringBefore("=").trim().lowercase()
                val v = clean.substringAfter("=").trim()
                map[k] = v
            }
        }
        val endpoint = map["endpoint"] ?: return null
        val (host, port) = splitHostPort(endpoint, 51820) ?: return null
        val privateKey = map["privatekey"] ?: return null
        val publicKey = map["publickey"] ?: return null

        return ProxyProfileEntity(
            remark = "WireGuard · $host:$port",
            protocol = ProxyProtocol.WIREGUARD.scheme,
            address = host,
            port = port,
            userIdOrPassword = privateKey,
            publicKey = publicKey,
            wgLocalAddress = map["address"] ?: "172.16.0.2/32",
            wgMtu = map["mtu"]?.toIntOrNull() ?: 1420,
            wgPresharedKey = map["presharedkey"].orEmpty(),
            network = "udp",
            security = "none",
            subscriptionId = subId,
            rawUri = iniText
        )
    }

    private fun parseHysteria2(uriStr: String, subId: String?): ProxyProfileEntity? {
        val (basePart, fragment) = splitFragment(uriStr)
        val parsed = URI(sanitizeUriForJava(basePart))
        val password = parsed.userInfo?.takeIf { it.isNotBlank() } ?: return null
        val host = cleanHost(parsed.host) ?: return null
        val port = parsed.port.takeIf { it in 1..65535 } ?: 443
        val q = parseQuery(parsed.rawQuery)

        return ProxyProfileEntity(
            remark = urlDecode(fragment).ifBlank { "Hy2 · $host:$port" },
            protocol = ProxyProtocol.HYSTERIA2.scheme,
            address = host,
            port = port,
            userIdOrPassword = urlDecode(password),
            network = "quic",
            security = "tls",
            sni = urlDecode(q["sni"].orEmpty().ifBlank { host }),
            allowInsecure = isTruthy(q["insecure"] ?: q["allowInsecure"]),
            obfs = q["obfs"].orEmpty(),
            obfsPassword = urlDecode(q["obfs-password"].orEmpty()),
            pinSha256 = q["pinSHA256"].orEmpty(),
            subscriptionId = subId,
            rawUri = uriStr
        )
    }

    private fun parseSocksOrHttp(
        uriStr: String,
        protocol: ProxyProtocol,
        subId: String?
    ): ProxyProfileEntity? {
        val (basePart, fragment) = splitFragment(uriStr)
        val parsed = URI(sanitizeUriForJava(basePart))
        val host = cleanHost(parsed.host) ?: return null
        val defaultPort = if (protocol == ProxyProtocol.SOCKS) 1080 else 8080
        val port = parsed.port.takeIf { it in 1..65535 } ?: defaultPort
        val userInfo = parsed.userInfo?.let {
            if (it.contains(":")) urlDecode(it) else (tryDecodeBase64(it) ?: urlDecode(it))
        }.orEmpty()
        val isTls = uriStr.startsWith("https://", true)

        return ProxyProfileEntity(
            remark = urlDecode(fragment).ifBlank { "${protocol.label} · $host:$port" },
            protocol = protocol.scheme,
            address = host,
            port = port,
            userIdOrPassword = userInfo,
            network = "tcp",
            security = if (isTls) "tls" else "none",
            subscriptionId = subId,
            rawUri = uriStr
        )
    }

    private fun parseXrayJsonBatch(jsonText: String, subId: String?): List<ProxyProfileEntity> {
        val results = mutableListOf<ProxyProfileEntity>()
        runCatching {
            val objects = if (jsonText.startsWith("[")) {
                val arr = JSONArray(jsonText)
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            } else {
                listOf(JSONObject(jsonText))
            }
            for (obj in objects) {
                val outbounds = obj.optJSONArray("outbounds")
                val candidates = if (outbounds != null) {
                    (0 until outbounds.length())
                        .mapNotNull { outbounds.optJSONObject(it) }
                        .filter { it.optString("protocol").lowercase() in importableJsonProtocols }
                } else {
                    listOf(obj)
                }
                for (candidate in candidates) {
                    parseXrayOutbound(obj, candidate, subId, candidates.size == 1)?.let(results::add)
                }
            }
        }
        return results
    }

    private fun parseXrayOutbound(
        root: JSONObject,
        outbound: JSONObject,
        subId: String?,
        preferRootRemark: Boolean
    ): ProxyProfileEntity? {
        val proto = ProxyProtocol.fromScheme(outbound.optString("protocol")) ?: return null
        val settings = outbound.optJSONObject("settings")
        val stream = outbound.optJSONObject("streamSettings")
        val vnext = settings?.optJSONArray("vnext")?.optJSONObject(0)
        val serverObj = settings?.optJSONArray("servers")?.optJSONObject(0)
        val peer = settings?.optJSONArray("peers")?.optJSONObject(0)
        val peerEndpoint = peer?.optString("endpoint").orEmpty()
        val parsedPeerEndpoint = if (peerEndpoint.isNotBlank()) splitHostPort(peerEndpoint, 443) else null
        val hysteriaEndpoint = settings?.optString("server").orEmpty()
        val parsedHysteriaEndpoint =
            if (hysteriaEndpoint.isNotBlank()) splitHostPort(hysteriaEndpoint, 443) else null
        val host = vnext?.optString("address")?.takeIf { it.isNotBlank() }
            ?: serverObj?.optString("address")?.takeIf { it.isNotBlank() }
            ?: parsedPeerEndpoint?.first
            ?: parsedHysteriaEndpoint?.first
            ?: return null
        val port = vnext?.optInt("port", 443)
            ?: serverObj?.optInt("port", 443)
            ?: settings?.optInt("server_port")?.takeIf { it in 1..65535 }
            ?: parsedPeerEndpoint?.second
            ?: parsedHysteriaEndpoint?.second
            ?: 443
        val userObj = vnext?.optJSONArray("users")?.optJSONObject(0)
        val security = stream?.optString("security")?.takeIf { it.isNotBlank() }
            ?: if (proto == ProxyProtocol.HYSTERIA2) "tls" else "none"
        val reality = stream?.optJSONObject("realitySettings")
        val tls = stream?.optJSONObject("tlsSettings")
        val ws = stream?.optJSONObject("wsSettings")
        val grpc = stream?.optJSONObject("grpcSettings")
        val xhttp = stream?.optJSONObject("xhttpSettings") ?: stream?.optJSONObject("splithttpSettings")
        val httpUpgrade = stream?.optJSONObject("httpupgradeSettings")
        val hysteriaObfs = settings?.optJSONObject("obfs")
        val transport = stream?.optString("network")?.takeIf { it.isNotBlank() }
            ?: if (proto == ProxyProtocol.HYSTERIA2) "quic" else "tcp"
        val remark = (if (preferRootRemark) root.optString("remarks") else "")
            .ifBlank { outbound.optString("tag") }
            .ifBlank { root.optString("remarks") }
            .ifBlank { "${proto.label} · $host:$port" }
        val wgAddress = settings?.opt("address")?.let { address ->
            when (address) {
                is JSONArray -> (0 until address.length()).map { address.optString(it) }.joinToString(",")
                else -> address.toString()
            }
        }.orEmpty()

        return ProxyProfileEntity(
            remark = remark,
            protocol = proto.scheme,
            address = host,
            port = port,
            userIdOrPassword = userObj?.optString("id")?.takeIf { it.isNotBlank() }
                ?: serverObj?.optString("password")?.takeIf { it.isNotBlank() }
                ?: settings?.optString("secretKey")?.takeIf { it.isNotBlank() }
                ?: settings?.optString("auth")?.takeIf { it.isNotBlank() }
                ?: settings?.optString("password").orEmpty(),
            flow = userObj?.optString("flow").orEmpty(),
            encryption = userObj?.optString("encryption").orEmpty().ifBlank { "none" },
            method = serverObj?.optString("method").orEmpty(),
            network = transport,
            security = security,
            sni = reality?.optString("serverName")?.ifBlank { tls?.optString("serverName").orEmpty() }
                ?: tls?.optString("serverName").orEmpty(),
            fingerprint = reality?.optString("fingerprint")?.ifBlank { tls?.optString("fingerprint").orEmpty() }
                ?: tls?.optString("fingerprint").orEmpty(),
            publicKey = reality?.optString("publicKey")?.ifBlank { peer?.optString("publicKey").orEmpty() }
                ?: peer?.optString("publicKey").orEmpty(),
            shortId = reality?.optString("shortId").orEmpty(),
            spiderX = reality?.optString("spiderX").orEmpty(),
            host = ws?.optJSONObject("headers")?.optString("Host")
                ?: ws?.optString("host")
                ?: xhttp?.optString("host")
                ?: httpUpgrade?.optString("host").orEmpty(),
            path = ws?.optString("path")
                ?: xhttp?.optString("path")
                ?: httpUpgrade?.optString("path").orEmpty(),
            serviceName = grpc?.optString("serviceName").orEmpty(),
            grpcMode = if (grpc?.optBoolean("multiMode", false) == true) "multi" else "gun",
            authority = grpc?.optString("authority").orEmpty(),
            wgLocalAddress = wgAddress.ifBlank { "172.16.0.2/32" },
            wgMtu = settings?.optInt("mtu", 1420) ?: 1420,
            wgReserved = settings?.optJSONArray("reserved")?.let { reserved ->
                (0 until reserved.length()).map { reserved.optString(it) }.joinToString(",")
            }.orEmpty(),
            obfs = hysteriaObfs?.optString("type").orEmpty(),
            obfsPassword = hysteriaObfs?.optString("password").orEmpty(),
            pinSha256 = settings?.optString("pinSHA256").orEmpty(),
            allowInsecure = tls?.optBoolean("allowInsecure", false)
                ?: settings?.optJSONObject("tls")?.optBoolean("insecure", false)
                ?: false,
            subscriptionId = subId,
            rawJsonOutbound = outbound.toString(2)
        )
    }

    private val importableJsonProtocols = setOf(
        "vless", "vmess", "trojan", "shadowsocks", "wireguard", "hysteria2", "hy2", "hysteria", "socks", "http"
    )

    private fun containsKnownScheme(text: String): Boolean {
        val prefixes = listOf(
            "vless://", "vmess://", "trojan://", "ss://",
            "wireguard://", "wg://", "hy2://", "hysteria2://",
            "socks://", "socks5://", "http://", "https://"
        )
        return prefixes.any { text.contains(it, ignoreCase = true) }
    }

    fun tryDecodeBase64(input: String): String? {
        val cleaned = input.replace("\\s+".toRegex(), "")
            .replace('-', '+')
            .replace('_', '/')
        if (cleaned.length < 8) return null
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return runCatching {
            val bytes = Base64.decode(padded, Base64.DEFAULT)
            String(bytes, StandardCharsets.UTF_8)
        }.getOrNull()
    }

    private fun splitFragment(uri: String): Pair<String, String> {
        val idx = uri.indexOf('#')
        return if (idx >= 0) uri.substring(0, idx) to uri.substring(idx + 1) else uri to ""
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isBlank()) continue
            val eq = pair.indexOf('=')
            val rawKey = if (eq >= 0) pair.substring(0, eq) else pair
            val rawValue = if (eq >= 0) pair.substring(eq + 1) else ""
            val key = urlDecode(rawKey).trim().lowercase()
            if (key.isNotEmpty()) map[key] = urlDecode(rawValue)
        }
        return map.toMutableMap().apply {
            putIfAbsent("pbk", this["publickey"] ?: this["public_key"].orEmpty())
            putIfAbsent("sid", this["shortid"] ?: this["short_id"].orEmpty())
            putIfAbsent("spx", this["spiderx"] ?: this["spider_x"].orEmpty())
            putIfAbsent("fp", this["fingerprint"].orEmpty())
            putIfAbsent("security", this["tls"].orEmpty().let {
                when (it.lowercase()) {
                    "1", "true", "tls" -> "tls"
                    else -> ""
                }
            })
            putIfAbsent("security", this["reality"].orEmpty().let {
                if (it.equals("1", true) || it.equals("true", true)) "reality" else ""
            })
            putIfAbsent("type", this["transport"].orEmpty())
            putIfAbsent("sni", this["servername"].orEmpty())
        }
    }

    private fun normalizeVlessSecurity(
        explicit: String?,
        publicKey: String? = null,
        shortId: String? = null,
        sni: String? = null,
        fallback: String = "none"
    ): String {
        val value = explicit?.trim()?.lowercase().orEmpty()
        return when {
            // An explicit security=none is intentional (e.g. VLESS WS without TLS).
            // Never silently rewrite it to TLS merely because the endpoint is public.
            value == "none" -> "none"
            value in setOf("reality", "realty") -> "reality"
            value in setOf("tls", "ssl", "xtls") -> "tls"
            value == "null" || value.isBlank() -> when {
                !publicKey.isNullOrBlank() || !shortId.isNullOrBlank() -> "reality"
                !sni.isNullOrBlank() -> "tls"
                else -> fallback
            }
            else -> value
        }
    }

    private fun isPrivateOrLocalHost(host: String): Boolean {
        val value = host.trim().trim('[', ']').lowercase()
        if (value == "localhost" || value.endsWith(".localhost") ||
            value.endsWith(".local") || value.endsWith(".lan")) return true
        val octets = value.split(".").mapNotNull { it.toIntOrNull() }
        if (octets.size == 4 && octets.all { it in 0..255 }) {
            val a = octets[0]
            val b = octets[1]
            return a == 10 || a == 127 || (a == 192 && b == 168) ||
                (a == 172 && b in 16..31) || (a == 169 && b == 254) ||
                (a == 0)
        }
        return value == "::1" || value.startsWith("fc") || value.startsWith("fd") ||
            value.startsWith("fe80:")
    }

    private fun splitHostPort(raw: String, defaultPort: Int): Pair<String, Int>? {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[")) {
            val end = trimmed.indexOf(']')
            if (end <= 1) return null
            val host = trimmed.substring(1, end)
            val port = trimmed.substringAfter("]:", "$defaultPort").toIntOrNull() ?: defaultPort
            host to port
        } else {
            val lastColon = trimmed.lastIndexOf(':')
            if (lastColon <= 0) {
                trimmed to defaultPort
            } else {
                val host = trimmed.substring(0, lastColon)
                val port = trimmed.substring(lastColon + 1).toIntOrNull() ?: defaultPort
                host to port
            }
        }
    }

    private fun cleanHost(host: String?): String? =
        host?.trim()?.removePrefix("[")?.removeSuffix("]")?.takeIf { it.isNotEmpty() }

    private fun urlDecode(value: String): String =
        runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }.getOrDefault(value)

    private fun isTruthy(value: String?): Boolean =
        value.equals("1", true) || value.equals("true", true)

    private fun sanitizeUriForJava(raw: String): String =
        raw.replace(" ", "%20").replace("|", "%7C")
}
