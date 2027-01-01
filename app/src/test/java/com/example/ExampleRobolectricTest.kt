package com.example

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.XrayConfigBuilder
import com.example.core.XuiConfigParser
import com.example.data.local.KianaDatabase
import com.example.data.local.SettingsStore
import com.example.data.model.AppSettings
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.ProxyProtocol
import com.example.data.model.SubscriptionEntity
import com.example.data.model.ThemeMode
import com.example.vpn.TunnelCoreBridge
import com.example.vpn.EnginePrefs
import com.example.vpn.TunnelEngine
import com.example.ui.theme.paletteTones
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.InvocationTargetException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `imports every proxy outbound and preserves advanced stream settings`() {
    val input = """
      {
        "remarks": "Shared label",
        "outbounds": [
          {"protocol": "freedom", "tag": "direct"},
          {
            "protocol": "vless",
            "tag": "reality-grpc",
            "settings": {
              "vnext": [{
                "address": "edge.example",
                "port": 443,
                "users": [{"id": "test-id", "encryption": "none", "flow": "xtls-rprx-vision"}]
              }]
            },
            "streamSettings": {
              "network": "grpc",
              "security": "reality",
              "realitySettings": {
                "serverName": "front.example",
                "publicKey": "test-public-key",
                "shortId": "a1b2",
                "spiderX": "/edge",
                "fingerprint": "chrome"
              },
              "grpcSettings": {
                "serviceName": "gateway",
                "multiMode": true,
                "authority": "grpc.example"
              }
            }
          },
          {
            "protocol": "trojan",
            "tag": "tls-websocket",
            "settings": {
              "servers": [{"address": "backup.example", "port": 8443, "password": "test-password"}]
            },
            "streamSettings": {
              "network": "ws",
              "security": "tls",
              "tlsSettings": {"serverName": "tls.example", "alpn": ["h2"], "allowInsecure": false},
              "wsSettings": {"path": "/socket", "headers": {"Host": "cdn.example"}}
            }
          },
          {
            "protocol": "hysteria2",
            "tag": "hy2-quic",
            "settings": {
              "server": "fast.example:443",
              "auth": "hysteria-secret",
              "obfs": {"type": "salamander", "password": "obfs-secret"}
            },
            "streamSettings": {
              "network": "quic",
              "security": "tls",
              "tlsSettings": {"serverName": "fast.example"}
            }
          }
        ]
      }
    """.trimIndent()

    val parsed = XuiConfigParser.parseBatch(input)

    assertEquals(3, parsed.profiles.size)
    assertEquals(
      listOf("reality-grpc", "tls-websocket", "hy2-quic"),
      parsed.profiles.map { it.remark }
    )

    val vless = JSONObject(
      XrayConfigBuilder.buildFullConfigJson(parsed.profiles.first(), AppSettings())
    )
    val inbounds = vless.getJSONArray("inbounds")
    val tun = inbounds.getJSONObject(0)
    assertEquals("socks", tun.getString("protocol"))
    assertEquals("127.0.0.1", tun.getString("listen"))
    assertEquals("password", tun.getJSONObject("settings").getString("auth"))

    val primaryOutbound = vless.getJSONArray("outbounds").getJSONObject(0)
    val reality = primaryOutbound.getJSONObject("streamSettings").getJSONObject("realitySettings")
    val grpc = primaryOutbound.getJSONObject("streamSettings").getJSONObject("grpcSettings")
    assertEquals("a1b2", reality.getString("shortId"))
    assertEquals("/edge", reality.getString("spiderX"))
    assertEquals("gateway", grpc.getString("serviceName"))
    assertEquals(true, grpc.getBoolean("multiMode"))
    assertEquals("grpc.example", grpc.getString("authority"))

    val trojan = JSONObject(
      XrayConfigBuilder.buildFullConfigJson(parsed.profiles[1], AppSettings())
    ).getJSONArray("outbounds").getJSONObject(0)
    val tls = trojan.getJSONObject("streamSettings").getJSONObject("tlsSettings")
    val websocket = trojan.getJSONObject("streamSettings").getJSONObject("wsSettings")
    assertEquals("h2", tls.getJSONArray("alpn").getString(0))
    assertEquals("/socket", websocket.getString("path"))
    assertEquals("cdn.example", websocket.getJSONObject("headers").getString("Host"))

    val hysteria = parsed.profiles[2]
    assertEquals(ProxyProtocol.HYSTERIA2, hysteria.protocolEnum)
    assertEquals("hysteria-secret", hysteria.userIdOrPassword)
    assertEquals("salamander", hysteria.obfs)
    assertEquals("obfs-secret", hysteria.obfsPassword)
  }

  @Test
  fun `distinguishes HTTP proxy URIs from subscription URLs`() {
    val proxyUri = "http://user:pass@proxy.example:8080"
    assertFalse(XuiConfigParser.looksLikeSubscriptionUrl(proxyUri))
    assertTrue(XuiConfigParser.looksLikeSubscriptionUrl("https://sub.example.com/client/config"))

    val result = XuiConfigParser.parseBatch(proxyUri)
    assertEquals(1, result.profiles.size)
    assertEquals(ProxyProtocol.HTTP, result.profiles.single().protocolEnum)
  }

  @Test
  fun `persists selected light and dark theme mode`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val store = SettingsStore(context)

    store.updateSettings { it.copy(themeMode = ThemeMode.DARK) }
    assertEquals(ThemeMode.DARK, store.settingsFlow.first().themeMode)

    store.updateSettings { it.copy(themeMode = ThemeMode.LIGHT) }
    assertEquals(ThemeMode.LIGHT, store.settingsFlow.first().themeMode)
  }

  @Test
  fun `all five palettes provide distinct colors in both appearances`() {
    val darkTones = com.example.data.model.AccentPalette.entries.map { paletteTones(it, dark = true) }
    val lightTones = com.example.data.model.AccentPalette.entries.map { paletteTones(it, dark = false) }

    assertEquals(5, darkTones.map { it.accent }.distinct().size)
    assertEquals(5, lightTones.map { it.accent }.distinct().size)
    assertEquals(5, darkTones.map { it.bg }.distinct().size)
    assertEquals(5, lightTones.map { it.bg }.distinct().size)
  }

  @Test
  fun `connection engine automatically prefers low overhead Xray tunnel`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("engine", Context.MODE_PRIVATE).edit()
      .putString("engine", TunnelEngine.SING_BOX.key)
      .commit()

    assertEquals(TunnelEngine.XRAY_TUN, EnginePrefs.getEngine(context))
  }

  @Test
  fun `subscription refresh keeps previous data when replacement fails`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val database = Room.inMemoryDatabaseBuilder(context, KianaDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val existingProfile = ProxyProfileEntity(
        id = "existing-profile",
        remark = "Existing node",
        protocol = "vless",
        address = "existing.example",
        port = 443,
        subscriptionId = "subscription"
      )
      val existingSubscription = SubscriptionEntity(
        id = "subscription",
        title = "Old title",
        url = "https://subscription.example/config"
      )
      database.profileDao().upsert(existingProfile)
      database.subscriptionDao().upsert(existingSubscription)
      database.openHelper.writableDatabase.execSQL(
        "CREATE TRIGGER reject_profile_insert BEFORE INSERT ON proxy_profiles " +
          "BEGIN SELECT RAISE(ABORT, 'forced test failure'); END"
      )

      val failure = runCatching {
        database.replaceSubscriptionData(
          "subscription",
          listOf(
            ProxyProfileEntity(
              id = "new-profile",
              remark = "New node",
              protocol = "vless",
              address = "new.example",
              port = 443,
              subscriptionId = "subscription"
            )
          ),
          existingSubscription.copy(title = "New title")
        )
      }.exceptionOrNull()

      assertTrue(failure is SQLiteException)
      assertEquals(listOf(existingProfile), database.profileDao().getAllOnce())
      assertEquals("Old title", database.subscriptionDao().getAllOnce().single().title)
    } finally {
      database.close()
    }
  }

  @Test
  fun `unwraps Xray core errors from reflection`() {
    val failure = runCatching {
      TunnelCoreBridge.invokeReflectively {
        throw InvocationTargetException(IllegalStateException("invalid Xray config"))
      }
    }.exceptionOrNull()

    assertEquals("invalid Xray config", failure?.message)
  }
}
