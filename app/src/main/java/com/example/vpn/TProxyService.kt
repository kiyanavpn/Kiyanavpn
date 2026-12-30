package com.example.vpn

/** JNI bridge to hev-socks5-tunnel; the method names are fixed by the native library. */
object TProxyService {
    external fun TProxyStartService(configPath: String, fd: Int): Boolean
    external fun TProxyStopService(): Boolean
    external fun TProxyGetStats(): LongArray?

    @Volatile var running = false
        private set

    fun start(dir: java.io.File, fd: Int, mtu: Int, port: Int, password: String) {
        System.loadLibrary("hev-socks5-tunnel")
        val config = java.io.File(dir, "hev.yml")
        config.writeText(
            "tunnel:\n  mtu: $mtu\n" +
            "socks5:\n  address: 127.0.0.1\n  port: $port\n  udp: 'udp'\n" +
            "  username: kiana\n  password: '$password'\n"
        )
        check(TProxyStartService(config.absolutePath, fd)) { "موتور انتقال ترافیک اجرا نشد" }
        running = true
    }

    fun stop() {
        if (running) runCatching { TProxyStopService() }
        running = false
    }
}
