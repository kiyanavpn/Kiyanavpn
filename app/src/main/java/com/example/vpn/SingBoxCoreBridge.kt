package com.example.vpn

import com.example.BuildConfig
import android.net.VpnService
import android.os.Build
import android.util.Log
import dalvik.system.DexClassLoader
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.Locale

object SingBoxCoreBridge {
    private const val TAG = "KianaSingBox"
    @Volatile private var server: Any? = null
    @Volatile private var setupDone = false
    @Volatile private var libboxLoader: ClassLoader? = null

    val isAvailable: Boolean get() = true

    private fun classLoader(service: VpnService): ClassLoader {
        libboxLoader?.let { return it }
        synchronized(this) {
            libboxLoader?.let { return it }
            val jar = File(service.filesDir, "libbox-classes.jar")
            if (!jar.exists() || jar.length() == 0L) {
                service.assets.open("libbox-classes.jar").use { input ->
                    jar.outputStream().use { output -> input.copyTo(output) }
                }
            }
            val optimized = File(service.codeCacheDir, "libbox-dex").apply { mkdirs() }
            return DexClassLoader(
                jar.absolutePath,
                optimized.absolutePath,
                service.applicationInfo.nativeLibraryDir,
                ClassLoader.getSystemClassLoader()
            ).also { libboxLoader = it }
        }
    }

    @Synchronized
    fun start(service: VpnService, config: String, onLog: (String) -> Unit = {}): Result<Unit> = runCatching {
        stop()
        require(isAvailable) { "sing-box native library is missing" }
        val loader = classLoader(service)
        val libbox = Class.forName("io.nekohasekai.libbox.Libbox", true, loader)
        val seq = Class.forName("go.Seq", true, loader)
        call(seq.methods.first { it.name == "setContext" && it.parameterCount == 1 }, null, service.applicationContext)
        runCatching {
            call(libbox.methods.first { it.name == "setLocale" && it.parameterCount == 1 }, null, Locale.getDefault().toLanguageTag().replace("-", "_"))
        }
        val setupType = Class.forName("io.nekohasekai.libbox.SetupOptions", true, loader)
        val options = setupType.getDeclaredConstructor().newInstance()
        val work = service.getExternalFilesDir(null) ?: service.filesDir
        work.mkdirs()
        set(options, "basePath", service.filesDir.absolutePath)
        set(options, "workingPath", work.absolutePath)
        set(options, "tempPath", service.cacheDir.absolutePath)
        set(options, "commandServerListenPort", 0)
        set(options, "commandServerSecret", "")
        set(options, "fixAndroidStack", true)
        set(options, "logMaxLines", 1000L)
        set(options, "debug", false)
        set(options, "platformMetadata", """{"os":"Android ${Build.VERSION.RELEASE}","sdk":${Build.VERSION.SDK_INT},"manufacturer":"${Build.MANUFACTURER}","model":"${Build.MODEL}"}""")
        set(options, "appVersion", BuildConfig.VERSION_CODE.toString())
        set(options, "appMarketingVersion", BuildConfig.VERSION_NAME)
        if (!setupDone) {
            call(libbox.methods.first { it.name == "setup" && it.parameterCount == 1 }, null, options)
            setupDone = true
        }
        val platformType = Class.forName("io.nekohasekai.libbox.PlatformInterface", true, loader)
        val handlerType = Class.forName("io.nekohasekai.libbox.CommandServerHandler", true, loader)
        val platform = Proxy.newProxyInstance(loader, arrayOf(platformType)) { proxy, method, args ->
            when (method.name) {
                "toString" -> "KianaPlatform"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                "usePlatformAutoDetectInterfaceControl" -> true
                "autoDetectInterfaceControl" -> {
                    val fd = (args?.firstOrNull() as? Number)?.toInt() ?: -1
                    if (fd >= 0 && !service.protect(fd)) error("Could not protect sing-box socket")
                    null
                }
                "underNetworkExtension", "underAppStore", "includeAllNetworks", "usePlatformShell", "usePlatformBridge", "usePlatformAutoRedirect" -> false
                "deviceHostname" -> "${Build.MANUFACTURER} ${Build.MODEL}"
                "getInterfaces" -> emptyList<Any>()
                "readWIFIState" -> Class.forName("io.nekohasekai.libbox.WIFIState", true, loader).constructors.first { it.parameterCount == 2 }.newInstance("", "")
                "localDNSTransport", "findConnectionOwner", "lookupUser" -> null
                "readSystemSSHHostKey", "lookupSFTPServer" -> ""
                "openTun" -> error("Android/HEV owns the TUN interface")
                "closeDefaultInterfaceMonitor", "closeNeighborMonitor" -> {
                    args?.firstOrNull()?.let { ref -> runCatching { ref.javaClass.methods.firstOrNull { it.name == "close" }?.invoke(ref) } }
                    null
                }
                else -> defaultValue(method.returnType)
            }
        }
        val handler = Proxy.newProxyInstance(loader, arrayOf(handlerType)) { proxy, method, args ->
            when (method.name) {
                "toString" -> "KianaHandler"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                "writeDebugMessage" -> { args?.firstOrNull()?.toString()?.let(onLog); null }
                "connectSSHAgent" -> -1
                "getSystemProxyStatus" -> Class.forName("io.nekohasekai.libbox.SystemProxyStatus", true, loader).constructors.first { it.parameterCount == 2 }.newInstance(false, false)
                else -> defaultValue(method.returnType)
            }
        }
        val factory = libbox.methods.first { it.name == "newCommandServer" && it.parameterCount == 2 }
        val cmd = call(factory, null, handler, platform) ?: error("Could not create sing-box command server")
        server = cmd
        call(cmd.javaClass.methods.first { it.name == "start" && it.parameterCount == 0 }, cmd)
        val overrideType = Class.forName("io.nekohasekai.libbox.OverrideOptions", true, loader)
        val override = overrideType.constructors.first { it.parameterCount == 3 }.newInstance(false, emptyList<String>(), emptyList<String>())
        val start = cmd.javaClass.methods.first { it.name == "startOrReloadService" && it.parameterCount == 2 }
        call(start, cmd, config, override)
        Log.i(TAG, "sing-box started")
        Unit
    }.onFailure { Log.e(TAG, "sing-box start failed", it); stop() }

    @Synchronized
    fun stop() {
        val current = server
        server = null
        if (current != null) {
            runCatching { current.javaClass.methods.firstOrNull { it.name == "closeService" && it.parameterCount == 0 }?.let { call(it, current) } }
            runCatching {
                val close = current.javaClass.methods.firstOrNull { it.name == "goClose" && it.parameterCount == 0 }
                    ?: current.javaClass.methods.firstOrNull { it.name == "close" && it.parameterCount == 0 }
                close?.let { call(it, current) }
            }
        }
    }

    private fun set(target: Any, name: String, value: Any) {
        val suffix = name.replaceFirstChar { it.uppercase() }
        target.javaClass.methods.firstOrNull { it.name == "set$suffix" && it.parameterCount == 1 }?.let { call(it, target, value) }
    }

    private fun defaultValue(type: Class<*>): Any? = when (type) {
        java.lang.Boolean.TYPE -> false
        java.lang.Integer.TYPE -> 0
        java.lang.Long.TYPE -> 0L
        java.lang.Void.TYPE -> null
        String::class.java -> ""
        else -> null
    }

    private fun call(method: java.lang.reflect.Method, receiver: Any?, vararg args: Any?): Any? = try {
        method.invoke(receiver, *args)
    } catch (e: InvocationTargetException) {
        throw e.targetException ?: e
    }
}
