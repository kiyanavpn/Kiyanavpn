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
        "هسته sing-box شناسایی شد",
        "این نسخه فقط اتصال هسته Xray را راه‌اندازی می‌کند؛ sing-box هنوز اتصال عملیاتی ندارد."
    ),
    NOT_BUNDLED(
        "هسته بومی نصب نیست",
        "این APK فایل libv2ray.aar را ندارد؛ workflow پروژه هنگام ساخت خودکار هسته Xray را دریافت و به APK اضافه می‌کند."
    )
}

object TunnelCoreBridge {

    @Volatile
    private var activeController: Any? = null

    fun detectCore(): CoreEngineKind {
        return when {
            isClassPresent("libv2ray.Libv2ray") -> CoreEngineKind.LIBV2RAY_XRAY
            isClassPresent("io.nekohasekai.libbox.Libbox") -> CoreEngineKind.LIBBOX_SINGBOX
            else -> CoreEngineKind.NOT_BUNDLED
        }
    }

    val isNativeCoreAvailable: Boolean
        get() = detectCore() == CoreEngineKind.LIBV2RAY_XRAY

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
name: Build Kiana VPN APK with Xray Core
on:
  push:
    branches: [ main, master ]
    tags: [ "v*" ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    permissions:
      contents: write
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '21'
      - name: Prepare Android SDK licenses
        run: |
          SDK_ROOT="${'$'}{ANDROID_HOME:-${'$'}{ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
          echo "ANDROID_HOME=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"
          echo "ANDROID_SDK_ROOT=${'$'}SDK_ROOT" >> "${'$'}GITHUB_ENV"
          if [ -x "${'$'}SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" ]; then
            yes | "${'$'}SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null || true
          fi
      - name: Restore debug keystore
        run: |
          if [ ! -f debug.keystore ]; then
            if [ -f debug.keystore.base64 ]; then
              base64 -d debug.keystore.base64 > debug.keystore
            else
              keytool -genkeypair -v -storetype PKCS12 -keystore debug.keystore \
                -storepass android -keypass android -alias androiddebugkey \
                -keyalg RSA -keysize 2048 -validity 10000 \
                -dname "CN=Android Debug,O=Android,C=US"
            fi
          fi
      - name: Download libv2ray (AndroidLibXrayLite)
        run: |
          mkdir -p app/libs
          curl -fL --retry 3 -o app/libs/libv2ray.aar \
            https://github.com/2dust/AndroidLibXrayLite/releases/download/v26.12.11/libv2ray.aar
          echo "228e169a49c44a7f49474c8eff900201c035f2e1abe16088dfeeaee491544d20  app/libs/libv2ray.aar" \
            | sha256sum --check
      - name: Setup Gradle permissions
        run: sed -i 's/\r$//' gradlew && chmod +x gradlew
      - name: Run unit tests
        run: ./gradlew testDebugUnitTest --no-daemon --stacktrace
      - name: Build Debug APK
        run: ./gradlew assembleDebug --no-daemon --stacktrace
      - uses: actions/upload-artifact@v4
        with:
          name: KianaVPN-Xray-Debug-APK
          path: app/build/outputs/apk/debug/*.apk
      - name: Publish versioned APK release
        if: startsWith(github.ref, 'refs/tags/v')
        env:
          GH_TOKEN: ${'$'}{{ github.token }}
        run: |
          if gh release view "${'$'}GITHUB_REF_NAME" >/dev/null 2>&1; then
            gh release upload "${'$'}GITHUB_REF_NAME" app/build/outputs/apk/debug/*.apk --clobber
          else
            gh release create "${'$'}GITHUB_REF_NAME" app/build/outputs/apk/debug/*.apk \
              --title "Kiana VPN ${'$'}GITHUB_REF_NAME" --generate-notes
          fi
""".trimIndent()
}
