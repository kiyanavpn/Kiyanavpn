package com.example.data.repository

import com.example.core.XuiConfigParser
import com.example.data.local.ProxyProfileDao
import com.example.data.local.SubscriptionDao
import com.example.data.model.ProxyProfileEntity
import com.example.data.model.SubscriptionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

data class SubscriptionSyncResult(
    val subscription: SubscriptionEntity,
    val importedProfiles: List<ProxyProfileEntity>
)

class SubscriptionRepository(
    private val profileDao: ProxyProfileDao,
    private val subscriptionDao: SubscriptionDao
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun refreshSubscription(
        subscription: SubscriptionEntity,
        localProxyPort: Int? = null
    ): Result<SubscriptionSyncResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url(subscription.url.trim())
                    .header("User-Agent", "KianaVPN/1.0 v2rayNG/1.9.0")
                    .header("Accept", "*/*")
                    .build()

                // The app is excluded from its own VPN, so while connected go through
                // Xray's local HTTP inbound and fall back to a direct request.
                val viaTunnel = localProxyPort?.let { port ->
                    runCatching {
                        client.newBuilder()
                            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", port)))
                            .proxyAuthenticator { _, response ->
                                val auth = okhttp3.Credentials.basic(
                                    "kiana", com.example.core.XrayConfigBuilder.proxyPassword
                                )
                                if (response.request.header("Proxy-Authorization") != null) null
                                else response.request.newBuilder().header("Proxy-Authorization", auth).build()
                            }
                            .build()
                            .newCall(request)
                            .execute()
                    }.getOrNull()?.let { if (it.isSuccessful) it else { it.close(); null } }
                }

                (viaTunnel ?: client.newCall(request).execute()).use { response ->
                    if (!response.isSuccessful) {
                        error("خطای سرور اشتراک: HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) error("پاسخ سابسکریپشن خالی است")

                    val userInfo = parseUserInfoHeader(response.header("Subscription-Userinfo"))
                    val rawTitle = response.header("Profile-Title")
                    val resolvedTitle = rawTitle?.let { decodeHeaderTitle(it) }
                        ?.takeIf { it.isNotBlank() }
                        ?: subscription.title
                    val supportUrl = response.header("Support-Url").orEmpty().ifBlank { subscription.supportUrl }
                    val intervalHours = response.header("Profile-Update-Interval")
                        ?.toIntOrNull()
                        ?.takeIf { it in 1..168 }
                        ?: subscription.updateIntervalHours

                    val parsed = XuiConfigParser.parseBatch(body, subscriptionId = subscription.id)
                    if (parsed.profiles.isEmpty()) {
                        error(parsed.errors.firstOrNull() ?: "کانفیگ معتبری در لینک اشتراک یافت نشد")
                    }

                    // Replace nodes belonging to this subscription atomically
                    profileDao.deleteBySubscriptionId(subscription.id)
                    profileDao.upsertAll(parsed.profiles)

                    val updated = subscription.copy(
                        title = resolvedTitle,
                        uploadBytes = userInfo.upload,
                        downloadBytes = userInfo.download,
                        totalBytes = userInfo.total,
                        expireEpochSeconds = userInfo.expire,
                        nodeCount = parsed.profiles.size,
                        supportUrl = supportUrl,
                        updateIntervalHours = intervalHours,
                        lastUpdatedAt = System.currentTimeMillis(),
                        lastError = null
                    )
                    subscriptionDao.upsert(updated)
                    SubscriptionSyncResult(updated, parsed.profiles)
                }
            }.onFailure { err ->
                subscriptionDao.upsert(
                    subscription.copy(
                        lastError = err.message ?: "خطا در به‌روزرسانی اشتراک",
                        lastUpdatedAt = System.currentTimeMillis()
                    )
                )
            }
        }

    private data class UserInfo(
        val upload: Long = 0L,
        val download: Long = 0L,
        val total: Long = 0L,
        val expire: Long = 0L
    )

    private fun parseUserInfoHeader(header: String?): UserInfo {
        if (header.isNullOrBlank()) return UserInfo()
        val map = mutableMapOf<String, Long>()
        header.split(";").forEach { part ->
            val k = part.substringBefore("=").trim().lowercase()
            val v = part.substringAfter("=", "").trim().toLongOrNull()
            if (k.isNotEmpty() && v != null) map[k] = v
        }
        return UserInfo(
            upload = map["upload"] ?: 0L,
            download = map["download"] ?: 0L,
            total = map["total"] ?: 0L,
            expire = map["expire"] ?: 0L
        )
    }

    private fun decodeHeaderTitle(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("base64:", ignoreCase = true)) {
            XuiConfigParser.tryDecodeBase64(trimmed.substringAfter(":")) ?: trimmed
        } else {
            runCatching { URLDecoder.decode(trimmed, "UTF-8") }.getOrDefault(trimmed)
        }
    }
}
