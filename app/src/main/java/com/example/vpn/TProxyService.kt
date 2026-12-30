package com.example.vpn

/**
 * Adapter for the upstream hev-socks5-tunnel Android AAR.
 * The AAR registers JNI against hev.htproxy.TProxyService, not this Kotlin object.
 */
object TProxyService {
    @Volatile
    var running = false
        private set

    fun start(dir: java.io.File, fd: Int, mtu: Int, port: Int, password: String) {
        val safePassword = password.replace("'", "")
        val config = java.io.File(dir, "hev.yml")
        config.writeText(
            "tunnel:\n  mtu: $mtu\n" +
                "socks5:\n  address: 127.0.0.1\n  port: $port\n  udp: 'udp'\n" +
                "  username: kiana\n  password: '$safePassword'\n"
        )
        check(hev.htproxy.TProxyService.TProxyStartService(config.absolutePath, fd)) {
            "موتور انتقال ترافیک اجرا نشد"
        }
        running = true
    }

    fun stop() {
        if (running) {
            runCatching { hev.htproxy.TProxyService.TProxyStopService() }
        }
        running = false
    }

    // This upstream AAR version exposes start/stop only; traffic is sampled from Android counters.
    fun getStats(): LongArray? = null
}
