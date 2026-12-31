package com.example.vpn

import android.content.Context
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy

enum class CoreEngineKind(val labelFa: String, val detailFa: String) {
    LIBV2RAY_XRAY(
        "هسته Xray (libv2ray.aar)",
        "هسته بومی Xray شناسایی شد و آماده تونل‌سازی کامل ترافیک است."
    ),
    LIBBOX_SINGBOX(
        "هسته sing-box آماده است",
        "هسته بومی sing-box برای اجرای کانفیگ‌های سازگار در دسترس است."
    ),
    NOT_BUNDLED(
        "هسته بومی نصب نیست",
        "کتابخانه‌های Xray و sing-box در این APK موجود نیستند."
    )
}

object TunnelCoreBridge {

    @Volatile
    private var activeController: Any? = null

    fun isXrayAvailable(): Boolean = isClassPresent("libv2ray.Libv2ray")

    fun isSingBoxAvailable(): Boolean = isClassPresent("io.nekohasekai.libbox.Libbox")

    fun detectCore(): CoreEngineKind = when {
        isXrayAvailable() -> CoreEngineKind.LIBV2RAY_XRAY
        isSingBoxAvailable() -> CoreEngineKind.LIBBOX_SINGBOX
        else -> CoreEngineKind.NOT_BUNDLED
    }

    val isNativeCoreAvailable: Boolean
        get() = isXrayAvailable()

    /**
     * Starts the bundled AndroidLibXrayLite (libv2ray.aar) core controller via reflection so the
     * project compiles both with and without app/libs/libv2ray.aar present.
     */
    fun startXrayCore(
        context: Context,
        configJson: String,
        tunFd: Int,
        onStatus: (code: Int, message: String) -> Unit
    ): Result<Unit> = runCatching {
        stopXrayCore()

        val cl = TunnelCoreBridge::class.java.classLoader
            ?: error("ClassLoader در دسترس نیست")
        val libClass = Class.forName("libv2ray.Libv2ray", true, cl)
        val callbackInterface = Class.forName("libv2ray.CoreCallbackHandler", true, cl)

        // Xray resolves geosite:* and geoip:* rules relative to its working directory.
        // Copy both bundled data files into filesDir before initializing the core.
        prepareGeoDataFiles(context)

        val initMethod = libClass.getMethod("initCoreEnv", String::class.java, String::class.java)
        invokeReflectively { initMethod.invoke(null, context.filesDir.absolutePath, "") }

        val callbackProxy = Proxy.newProxyInstance(cl, arrayOf(callbackInterface)) { _, method, args ->
            when (method.name) {
                "startup" -> 0L
                "shutdown" -> 0L
                "onEmitStatus" -> {
                    val code = (args?.getOrNull(0) as? Number)?.toInt() ?: 0
                    val msg = args?.getOrNull(1)?.toString().orEmpty()
                    onStatus(code, msg)
                    0L
                }
                else -> 0L
            }
        }

        val newControllerMethod = libClass.getMethod("newCoreController", callbackInterface)
        val controller = invokeReflectively { newControllerMethod.invoke(null, callbackProxy) }
            ?: error("ایجاد CoreController ناموفق بود")

        val ctrlClass = controller.javaClass
        val intType = Int::class.javaPrimitiveType ?: error("نوع عددی int در دسترس نیست")
        val startWithFd = ctrlClass.getMethod("startLoop", String::class.java, intType)
        invokeReflectively { startWithFd.invoke(controller, configJson, tunFd) }
        activeController = controller
        val isRunning = invokeReflectively {
            ctrlClass.getMethod("getIsRunning").invoke(controller)
        } as? Boolean
        if (isRunning != true) error("هسته Xray پس از شروع در وضعیت اجرا قرار نگرفت")
    }

    private fun prepareGeoDataFiles(context: Context) {
        listOf("geosite.dat", "geoip.dat").forEach { fileName ->
            val target = File(context.filesDir, fileName)
            val temporary = File(context.filesDir, "$fileName.tmp")

            context.assets.open(fileName).use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }

            check(temporary.isFile && temporary.length() > 1024L) {
                "فایل داده جغرافیایی $fileName ناقص یا خالی است"
            }
            if (target.exists()) check(target.delete()) {
                "جایگزینی فایل قدیمی $fileName ممکن نشد"
            }
            check(temporary.renameTo(target)) {
                "کپی فایل $fileName به پوشه داده‌های Xray ناموفق بود"
            }
        }
    }
    internal fun <T> invokeReflectively(block: () -> T): T = try {
        block()
    } catch (error: InvocationTargetException) {
        throw error.targetException ?: error
    }

    fun stopXrayCore() {
        val controller = activeController ?: return
        activeController = null
        runCatching {
            val stopMethod = controller.javaClass.methods.firstOrNull {
                it.name == "stopLoop" && it.parameterTypes.isEmpty()
            }
            stopMethod?.invoke(controller)
        }
    }

    private fun isClassPresent(className: String): Boolean = runCatching {
        Class.forName(className, false, TunnelCoreBridge::class.java.classLoader)
        true
    }.getOrDefault(false)

    val githubActionsWorkflowSnippet: String = """
name: Build Kiana VPN with Xray + sing-box + HEV
on:
  push:
    branches: [ main ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v5
      - uses: actions/setup-java@v5
        with:
          distribution: temurin
          java-version: '21'
      - uses: android-actions/setup-android@v4
      - uses: gradle/actions/setup-gradle@v4
      - name: Download pinned native cores
        run: |
          mkdir -p app/libs
          curl -fL -o app/libs/libv2ray.aar https://github.com/2dust/AndroidLibXrayLite/releases/download/v26.6.27/libv2ray.aar
          curl -fL -o app/libs/hev-socks5-tunnel.aar https://github.com/heiher/hev-socks5-tunnel/releases/download/2.21.0/hev-socks5-tunnel.aar
          curl -fL -o app/libs/libbox.aar https://github.com/singbox-libbox/libbox-android/releases/download/1.14.12/libbox.aar
      - run: ./gradlew testDebugUnitTest assembleDebug
      - uses: actions/upload-artifact@v4
        with:
          name: KianaVPN-final-arm64
          path: app/build/outputs/apk/debug/*arm64-v8a*.apk
""".trimIndent()
}
