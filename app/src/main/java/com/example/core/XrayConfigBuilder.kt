package com.example.core

import com.example.data.model.AppSettings
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.ProxyProtocol
import com.example.data.model.SecurityType
import com.example.data.model.TransportType
import org.json.JSONArray
import org.json.JSONObject

object XrayConfigBuilder {
    val proxyPassword: String = java.util.UUID.randomUUID().toString()

    fun buildFullConfigJson(
        profile: ProxyProfileEntity,
        settings: AppSettings
    ): String {
        val root = JSONObject()
        root.put("remarks", profile.remark)

        // Log
        root.put("log", JSONObject().apply {
            put("loglevel", settings.logLevel)
        })

        // DNS
        val dnsServers = JSONArray().apply {
            put(settings.remoteDns.ifBlank { "https://1.1.1.1/dns-query" })
            // Do not bind DNS routing to geosite:ir: some bundled Xray geodata
            // distributions omit this code. Iran domain routing is handled by regexp below.
            put("localhost")
        }
        root.put("dns", JSONObject().apply {
            put("queryStrategy", if (settings.enableIpv6) "UseIP" else "UseIPv4")
            put("servers", if (settings.remoteDns == "https://1.1.1.1/dns-query") {
                JSONArray().apply { put("tcp://1.1.1.1"); put("tcp://8.8.8.8") }
            } else dnsServers)
        })

        // Speed: Xray's arm64 default buffers only 4 KB per connection (value is in KB).
        root.put("policy", JSONObject().put("levels", JSONObject().put("0", JSONObject().put("bufferSize", 512))))

        // Inbounds
        val inbounds = JSONArray().apply {
            put(JSONObject().apply {
                put("tag", "tun")
                // Fed by hev-socks5-tunnel, which reads the Android TUN device.
                put("port", settings.socksPort)
                put("listen", "127.0.0.1")
                put("protocol", "socks")
                put("settings", JSONObject().apply {
                    put("udp", true)
                    put("auth", "password")
                    put("accounts", JSONArray().apply {
                        put(JSONObject().apply { put("user", "kiana"); put("pass", proxyPassword) })
                    })
                })
                put("sniffing", JSONObject().apply {
                    put("enabled", true)
                    put("destOverride", JSONArray().apply { put("http"); put("tls"); put("quic") })
                    put("routeOnly", true)
                })
            })
            put(JSONObject().apply {
                put("tag", "http")
                put("port", settings.httpPort)
                put("listen", "127.0.0.1")
                put("protocol", "http")
                // Other apps on the phone must not be able to use this proxy.
                put("settings", JSONObject().apply {
                    put("accounts", JSONArray().apply {
                        put(JSONObject().apply { put("user", "kiana"); put("pass", proxyPassword) })
                    })
                })
            })
        }
        root.put("inbounds", inbounds)

        // Outbounds
        val outbounds = JSONArray().apply {
            put(buildPrimaryOutbound(profile, settings))
            if (settings.enableFragment && profile.securityEnum == SecurityType.TLS) {
                put(JSONObject().apply {
                    put("tag", "fragment")
                    put("protocol", "freedom")
                    put("settings", JSONObject().apply {
                        put("fragment", JSONObject().apply {
                            put("packets", settings.fragmentPackets)
                            put("length", settings.fragmentLength)
                            put("interval", settings.fragmentInterval)
                        })
                    })
                })
            }
            // Answers app DNS queries from Xray's cached resolver.
            put(JSONObject().apply {
                put("tag", "dns-out")
                put("protocol", "dns")
            })
            put(JSONObject().apply {
                put("tag", "direct")
                put("protocol", "freedom")
                put("settings", JSONObject().apply {
                    put("domainStrategy", if (settings.enableIpv6) "UseIP" else "UseIPv4")
                })
            })
            put(JSONObject().apply {
                put("tag", "block")
                put("protocol", "blackhole")
                put("settings", JSONObject().apply {
                    put("response", JSONObject().apply { put("type", "http") })
                })
            })
        }
        root.put("outbounds", outbounds)

        // Routing
        val rules = JSONArray()
        rules.put(JSONObject().apply {
            put("type", "field")
            put("inboundTag", JSONArray().apply { put("tun") })
            put("port", "53")
            put("outboundTag", "dns-out")
        })
        if (settings.blockAds) {
            rules.put(JSONObject().apply {
                put("type", "field")
                put("domain", JSONArray().apply { put("geosite:category-ads-all") })
                put("outboundTag", "block")
            })
        }
        if (settings.bypassLan) {
            rules.put(JSONObject().apply {
                put("type", "field")
                put("ip", JSONArray().apply { put("geoip:private") })
                put("outboundTag", "direct")
            })
        }
        if (settings.bypassIran) {
            // Match .ir domains without requiring the optional geosite:ir dataset entry.
            rules.put(JSONObject().apply {
                put("type", "field")
                put("domain", JSONArray().apply { put("regexp:.*\\.ir$") })
                put("outboundTag", "direct")
            })
        }
        // QUIC inside a TCP-based proxy is slow; refusing it makes apps use TCP at once.
        rules.put(JSONObject().apply {
            put("type", "field")
            put("network", "udp")
            put("port", "443")
            put("outboundTag", "block")
        })
        rules.put(JSONObject().apply {
            put("type", "field")
            put("port", "0-65535")
            put("outboundTag", "proxy")
        })

        root.put("routing", JSONObject().apply {
            put("domainStrategy", if (settings.domainStrategy == "IPIfNonMatch") "AsIs" else settings.domainStrategy)
            put("rules", rules)
        })

        return root.toString(2)
    }

    private fun buildPrimaryOutbound(
        profile: ProxyProfileEntity,
        settings: AppSettings
    ): JSONObject {
        preservedOutbound(profile)?.let { return it }

        val outbound = JSONObject()
        outbound.put("tag", "proxy")

        when (profile.protocolEnum) {
            ProxyProtocol.VLESS -> {
                outbound.put("protocol", "vless")
                outbound.put("settings", JSONObject().apply {
                    put("vnext", JSONArray().apply {
                        put(JSONObject().apply {
                            put("address", profile.address)
                            put("port", profile.port)
                            put("users", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("id", profile.userIdOrPassword)
                                    put("encryption", profile.encryption.ifBlank { "none" })
                                    if (profile.flow.isNotBlank()) put("flow", profile.flow)
                                })
                            })
                        })
                    })
                })
                outbound.put("streamSettings", buildStreamSettings(profile, settings))
            }

            ProxyProtocol.VMESS -> {
                outbound.put("protocol", "vmess")
                outbound.put("settings", JSONObject().apply {
                    put("vnext", JSONArray().apply {
                        put(JSONObject().apply {
                            put("address", profile.address)
                            put("port", profile.port)
                            put("users", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("id", profile.userIdOrPassword)
                                    put("alterId", profile.alterId)
                                    put("security", profile.encryption.ifBlank { "auto" })
                                })
                            })
                        })
                    })
                })
                outbound.put("streamSettings", buildStreamSettings(profile, settings))
            }

            ProxyProtocol.TROJAN -> {
                outbound.put("protocol", "trojan")
                outbound.put("settings", JSONObject().apply {
                    put("servers", JSONArray().apply {
                        put(JSONObject().apply {
                            put("address", profile.address)
                            put("port", profile.port)
                            put("password", profile.userIdOrPassword)
                            if (profile.flow.isNotBlank()) put("flow", profile.flow)
                        })
                    })
                })
                outbound.put("streamSettings", buildStreamSettings(profile, settings))
            }

            ProxyProtocol.SHADOWSOCKS -> {
                outbound.put("protocol", "shadowsocks")
                outbound.put("settings", JSONObject().apply {
                    put("servers", JSONArray().apply {
                        put(JSONObject().apply {
                            put("address", profile.address)
                            put("port", profile.port)
                            put("method", profile.method.ifBlank { "aes-256-gcm" })
                            put("password", profile.userIdOrPassword)
                        })
                    })
                })
                outbound.put("streamSettings", JSONObject().apply { put("network", "tcp") })
            }

            ProxyProtocol.WIREGUARD -> {
                outbound.put("protocol", "wireguard")
                outbound.put("settings", JSONObject().apply {
                    put("secretKey", profile.userIdOrPassword)
                    put("address", JSONArray().apply {
                        profile.wgLocalAddress.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            .forEach { put(it) }
                    })
                    put("mtu", profile.wgMtu)
                    if (profile.wgReserved.isNotBlank()) {
                        put("reserved", JSONArray().apply {
                            profile.wgReserved.split(",").mapNotNull { it.trim().toIntOrNull() }
                                .forEach { put(it) }
                        })
                    }
                    put("peers", JSONArray().apply {
                        put(JSONObject().apply {
                            put("publicKey", profile.publicKey)
                            if (profile.wgPresharedKey.isNotBlank()) put("preSharedKey", profile.wgPresharedKey)
                            put("endpoint", "${profile.address}:${profile.port}")
                        })
                    })
                })
            }

            ProxyProtocol.HYSTERIA2 -> {
                outbound.put("protocol", "hysteria2")
                outbound.put("settings", JSONObject().apply {
                    put("server", "${profile.address}:${profile.port}")
                    put("auth", profile.userIdOrPassword)
                    if (profile.obfs.isNotBlank()) {
                        put("obfs", JSONObject().apply {
                            put("type", profile.obfs)
                            if (profile.obfsPassword.isNotBlank()) put("password", profile.obfsPassword)
                        })
                    }
                })
                outbound.put("streamSettings", JSONObject().apply {
                    put("network", "quic")
                    put("security", "tls")
                    put("tlsSettings", JSONObject().apply {
                        put("serverName", profile.sni.ifBlank { profile.address })
                    })
                })
            }

            ProxyProtocol.SOCKS, ProxyProtocol.HTTP -> {
                outbound.put("protocol", profile.protocolEnum.scheme)
                outbound.put("settings", JSONObject().apply {
                    put("servers", JSONArray().apply {
                        put(JSONObject().apply {
                            put("address", profile.address)
                            put("port", profile.port)
                            if (profile.userIdOrPassword.contains(":")) {
                                put("users", JSONArray().apply {
                                    put(JSONObject().apply {
                                        put("user", profile.userIdOrPassword.substringBefore(":"))
                                        put("pass", profile.userIdOrPassword.substringAfter(":"))
                                    })
                                })
                            }
                        })
                    })
                })
            }
        }

        if (settings.enableMux && profile.flow.isBlank() &&
            profile.protocolEnum in setOf(ProxyProtocol.VLESS, ProxyProtocol.VMESS, ProxyProtocol.TROJAN)
        ) {
            outbound.put("mux", JSONObject().apply {
                put("enabled", true)
                put("concurrency", settings.muxConcurrency)
            })
        }

        val stream = outbound.optJSONObject("streamSettings")
        if (stream != null) {
            val sockopt = stream.optJSONObject("sockopt") ?: JSONObject()
            if (profile.securityEnum != SecurityType.TLS) sockopt.remove("dialerProxy")
            sockopt.put("tcpKeepAliveIdle", 30)
            sockopt.put("tcpKeepAliveInterval", 15)
            stream.put("sockopt", sockopt)
        }
        return outbound
    }

    private fun preservedOutbound(profile: ProxyProfileEntity): JSONObject? {
        if (profile.rawJsonOutbound.isBlank()) return null
        val stored = JSONObject(profile.rawJsonOutbound)
        val candidate = if (stored.has("protocol")) {
            stored
        } else {
            val outbounds = stored.optJSONArray("outbounds") ?: return null
            (0 until outbounds.length())
                .mapNotNull { outbounds.optJSONObject(it) }
                .firstOrNull {
                    ProxyProtocol.fromScheme(it.optString("protocol")) == profile.protocolEnum
                }
                ?: return null
        }
        if (ProxyProtocol.fromScheme(candidate.optString("protocol")) != profile.protocolEnum) {
            return null
        }
        return JSONObject(candidate.toString()).apply {
            put("tag", "proxy")
            // Current Xray refuses to start when allowInsecure is true.
            optJSONObject("streamSettings")?.optJSONObject("tlsSettings")?.remove("allowInsecure")
        }
    }

    private fun buildStreamSettings(profile: ProxyProfileEntity, settings: AppSettings): JSONObject {
        val stream = JSONObject()
        val transport = profile.transportEnum
        stream.put("network", transport.value)
        stream.put("security", profile.securityEnum.value)

        when (profile.securityEnum) {
            SecurityType.TLS -> {
                stream.put("tlsSettings", JSONObject().apply {
                    if (profile.sni.isNotBlank()) put("serverName", profile.sni)
                    if (profile.fingerprint.isNotBlank()) put("fingerprint", profile.fingerprint)
                    if (profile.alpn.isNotBlank()) {
                        put("alpn", JSONArray().apply {
                            profile.alpn.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                .forEach { put(it) }
                        })
                    }
                })
            }

            SecurityType.REALITY -> {
                stream.put("realitySettings", JSONObject().apply {
                    put("show", false)
                    put("fingerprint", profile.fingerprint.ifBlank { "chrome" })
                    put("serverName", profile.sni)
                    put("publicKey", profile.publicKey)
                    put("shortId", profile.shortId)
                    put("spiderX", profile.spiderX.ifBlank { "/" })
                    if (profile.mldsa65Verify.isNotBlank()) put("mldsa65Verify", profile.mldsa65Verify)
                })
            }

            SecurityType.NONE -> Unit
        }

        when (transport) {
            TransportType.WS -> {
                stream.put("wsSettings", JSONObject().apply {
                    put("path", profile.path.ifBlank { "/" })
                    if (profile.host.isNotBlank()) {
                        put("headers", JSONObject().apply { put("Host", profile.host) })
                    }
                })
            }

            TransportType.GRPC -> {
                stream.put("grpcSettings", JSONObject().apply {
                    put("serviceName", profile.serviceName)
                    put("multiMode", profile.grpcMode.equals("multi", true))
                    if (profile.authority.isNotBlank()) put("authority", profile.authority)
                })
            }

            TransportType.HTTP_UPGRADE -> {
                stream.put("httpupgradeSettings", JSONObject().apply {
                    put("path", profile.path.ifBlank { "/" })
                    if (profile.host.isNotBlank()) put("host", profile.host)
                })
            }

            TransportType.XHTTP, TransportType.SPLIT_HTTP -> {
                stream.put("xhttpSettings", JSONObject().apply {
                    put("path", profile.path.ifBlank { "/" })
                    put("mode", profile.xhttpMode.ifBlank { "auto" })
                    if (profile.host.isNotBlank()) put("host", profile.host)
                    if (profile.xhttpExtra.isNotBlank()) {
                        runCatching { put("extra", JSONObject(profile.xhttpExtra)) }
                    }
                })
            }

            TransportType.HTTP -> {
                stream.put("httpSettings", JSONObject().apply {
                    put("path", profile.path.ifBlank { "/" })
                    if (profile.host.isNotBlank()) {
                        put("host", JSONArray().apply {
                            profile.host.split(",").map { it.trim() }.forEach { put(it) }
                        })
                    }
                })
            }

            TransportType.KCP -> {
                stream.put("kcpSettings", JSONObject().apply {
                    put("header", JSONObject().apply { put("type", profile.headerType.ifBlank { "none" }) })
                    if (profile.seed.isNotBlank()) put("seed", profile.seed)
                })
            }

            TransportType.QUIC -> {
                stream.put("quicSettings", JSONObject().apply {
                    put("security", profile.quicSecurity.ifBlank { "none" })
                    if (profile.quicKey.isNotBlank()) put("key", profile.quicKey)
                    put("header", JSONObject().apply { put("type", profile.headerType.ifBlank { "none" }) })
                })
            }

            TransportType.TCP -> {
                if (profile.headerType.equals("http", true)) {
                    stream.put("tcpSettings", JSONObject().apply {
                        put("header", JSONObject().apply {
                            put("type", "http")
                            put("request", JSONObject().apply {
                                put("path", JSONArray().apply { put(profile.path.ifBlank { "/" }) })
                                if (profile.host.isNotBlank()) {
                                    put("headers", JSONObject().apply {
                                        put("Host", JSONArray().apply { put(profile.host) })
                                    })
                                }
                            })
                        })
                    })
                }
            }
        }

        if (settings.enableFragment && profile.securityEnum == SecurityType.TLS) {
            stream.put("sockopt", JSONObject().apply {
                put("dialerProxy", "fragment")
            })
        }

        return stream
    }
}
