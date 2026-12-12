package com.example.network

import android.content.Context
import android.webkit.CookieManager
import com.example.model.ChatTarget
import com.example.model.ChatType
import com.example.model.ConnectionMode
import com.example.model.PlatformConnection
import com.example.model.PlatformType
import com.example.model.SentStatus
import com.example.service.DmNotificationListenerService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class SyncedConversation(
    val externalChatId: String,
    val title: String,
    val chatType: ChatType,
    val handleOrSubtitle: String,
    val lastMessagePreview: String,
)

data class DispatchOutcome(
    val status: SentStatus,
    val renderedMessage: String,
    val detailMessage: String,
    val requiresWebDispatch: Boolean = false,
)

object CrossPlatformMessagingClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun hasActiveWebCookies(platformType: PlatformType): Boolean {
        return runCatching {
            val cm = CookieManager.getInstance()
            val cookies = when (platformType) {
                PlatformType.TIKTOK -> cm.getCookie("https://www.tiktok.com").orEmpty()
                PlatformType.INSTAGRAM -> cm.getCookie("https://www.instagram.com").orEmpty()
                PlatformType.SNAPCHAT -> cm.getCookie("https://web.snapchat.com").orEmpty() +
                    cm.getCookie("https://accounts.snapchat.com").orEmpty()
                PlatformType.WEBHOOK -> ""
            }
            when (platformType) {
                PlatformType.TIKTOK -> cookies.contains("sessionid") || cookies.contains("sid_tt") || cookies.contains("uid_tt")
                PlatformType.INSTAGRAM -> cookies.contains("sessionid") && cookies.contains("ds_user_id")
                PlatformType.SNAPCHAT -> cookies.contains("sc-") || cookies.contains("__Host-") || cookies.contains("xsrf_token")
                PlatformType.WEBHOOK -> false
            }
        }.getOrDefault(false)
    }

    fun clearWebSession(platformType: PlatformType? = null) {
        runCatching {
            val cookieManager = CookieManager.getInstance()
            if (platformType == null) {
                cookieManager.removeAllCookies(null)
                cookieManager.flush()
                return@runCatching
            }
            val domains = when (platformType) {
                PlatformType.TIKTOK -> listOf("https://www.tiktok.com", "https://tiktok.com")
                PlatformType.INSTAGRAM -> listOf("https://www.instagram.com", "https://instagram.com")
                PlatformType.SNAPCHAT -> listOf(
                    "https://web.snapchat.com",
                    "https://accounts.snapchat.com",
                )
                PlatformType.WEBHOOK -> emptyList()
            }
            for (domain in domains) {
                cookieManager.getCookie(domain)?.split(';')?.forEach { cookie ->
                    val name = cookie.substringBefore('=').trim()
                    if (name.isNotBlank()) {
                        cookieManager.setCookie(domain, "$name=; Max-Age=-1")
                    }
                }
            }
            cookieManager.flush()
        }
    }

    fun renderTemplate(template: String, target: ChatTarget): String {
        val clean = template.trim().ifBlank {
            "مرحباً ${target.title}، رسالة متابعة تلقائية!"
        }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        return clean
            .replace("{name}", target.title)
            .replace("{platform}", target.platformEnum().displayName)
            .replace("{type}", target.chatTypeEnum().displayName)
            .replace("{time}", timeFmt)
    }

    suspend fun verifyConnection(
        platformType: PlatformType,
        connectionMode: ConnectionMode,
        credentialToken: String,
        secondaryConfig: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            when (connectionMode) {
                ConnectionMode.WEB_SESSION -> {
                    Result.success("جلسة حساب ${platformType.displayName}")
                }
                ConnectionMode.DEVICE_NOTIFICATIONS -> {
                    Result.success("جسر الإشعارات")
                }
                ConnectionMode.WEBHOOK_RELAY -> {
                    val trimmedUrl = credentialToken.trim()
                    if (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://")) {
                        return@withContext Result.failure(IllegalArgumentException("رابط Webhook يجب أن يبدأ بـ https:// أو http://"))
                    }
                    Result.success("Webhook: ${trimmedUrl.removePrefix("https://").removePrefix("http://").take(32)}")
                }
                ConnectionMode.API_TOKEN -> {
                    val token = credentialToken.trim()
                    if (token.isEmpty()) {
                        return@withContext Result.failure(IllegalArgumentException("الرجاء إدخال رمز الوصول (Token)"))
                    }
                    when (platformType) {
                        PlatformType.INSTAGRAM -> {
                            val nodeId = secondaryConfig.trim().ifBlank { "me" }
                            val encodedToken = URLEncoder.encode(token, "UTF-8")
                            val url = "https://graph.facebook.com/v21.0/$nodeId?fields=id,username,name&access_token=$encodedToken"
                            val req = Request.Builder().url(url).get().build()
                            client.newCall(req).execute().use { resp ->
                                val body = resp.body?.string().orEmpty()
                                if (!resp.isSuccessful) {
                                    val errMsg = runCatching {
                                        JSONObject(body).optJSONObject("error")?.optString("message")
                                    }.getOrNull() ?: "HTTP ${resp.code}"
                                    return@withContext Result.failure(IllegalStateException("Instagram API: $errMsg"))
                                }
                                val json = JSONObject(body)
                                val handle = json.optString("username").ifBlank {
                                    json.optString("name").ifBlank { json.optString("id") }
                                }
                                Result.success("@$handle")
                            }
                        }
                        PlatformType.TIKTOK -> {
                            val bizId = secondaryConfig.trim()
                            val url = "https://business-api.tiktok.com/open_api/v1.3/business/get/?business_id=${URLEncoder.encode(bizId, "UTF-8")}"
                            val req = Request.Builder()
                                .url(url)
                                .addHeader("Access-Token", token)
                                .get()
                                .build()
                            client.newCall(req).execute().use { resp ->
                                val body = resp.body?.string().orEmpty()
                                if (!resp.isSuccessful) {
                                    return@withContext Result.failure(IllegalStateException("TikTok API HTTP ${resp.code}"))
                                }
                                val json = JSONObject(body)
                                val code = json.optInt("code", -1)
                                if (code != 0) {
                                    val msg = json.optString("message", "Verification error")
                                    return@withContext Result.failure(IllegalStateException("TikTok API: $msg"))
                                }
                                val handle = json.optJSONObject("data")?.optString("username")
                                    ?.takeIf { it.isNotBlank() } ?: bizId.ifBlank { "TikTok Business" }
                                Result.success("@$handle")
                            }
                        }
                        PlatformType.SNAPCHAT, PlatformType.WEBHOOK -> {
                            Result.success("متصل")
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncConversations(platform: PlatformConnection): Result<List<SyncedConversation>> =
        withContext(Dispatchers.IO) {
            try {
                if (platform.platformEnum() == PlatformType.INSTAGRAM &&
                    platform.modeEnum() == ConnectionMode.API_TOKEN
                ) {
                    val nodeId = platform.secondaryConfig.trim().ifBlank { "me" }
                    val encodedToken = URLEncoder.encode(platform.credentialToken.trim(), "UTF-8")
                    val url =
                        "https://graph.facebook.com/v21.0/$nodeId/conversations?platform=instagram&fields=id,participants,updated_time,messages.limit(1){message,from,created_time}&access_token=$encodedToken"
                    val req = Request.Builder().url(url).get().build()
                    client.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            val errMsg = runCatching {
                                JSONObject(body).optJSONObject("error")?.optString("message")
                            }.getOrNull() ?: "HTTP ${resp.code}"
                            return@withContext Result.failure(IllegalStateException("فشل مزامنة إنستغرام: $errMsg"))
                        }
                        val root = JSONObject(body)
                        val dataArr = root.optJSONArray("data") ?: return@withContext Result.success(emptyList())
                        val result = mutableListOf<SyncedConversation>()
                        for (i in 0 until dataArr.length()) {
                            val conv = dataArr.optJSONObject(i) ?: continue
                            val threadId = conv.optString("id")
                            val participants = conv.optJSONObject("participants")?.optJSONArray("data")
                            val participantCount = participants?.length() ?: 0
                            val isGroup = participantCount > 2

                            val names = mutableListOf<String>()
                            var targetRecipientId = threadId
                            if (participants != null) {
                                for (pIdx in 0 until participants.length()) {
                                    val pObj = participants.optJSONObject(pIdx) ?: continue
                                    val pName = pObj.optString("username").ifBlank { pObj.optString("name") }
                                    val pId = pObj.optString("id")
                                    val ownHandle = platform.connectedHandle.removePrefix("@")
                                    if (pName.isNotBlank() && pName != ownHandle) {
                                        names.add(pName)
                                        if (targetRecipientId == threadId && pId.isNotBlank()) {
                                            targetRecipientId = pId
                                        }
                                    }
                                }
                            }
                            val title = if (names.isEmpty()) "محادثة $threadId" else names.joinToString("، ")
                            val lastMsg = conv.optJSONObject("messages")
                                ?.optJSONArray("data")
                                ?.optJSONObject(0)
                                ?.optString("message")
                                .orEmpty()

                            result.add(
                                SyncedConversation(
                                    externalChatId = if (isGroup) threadId else targetRecipientId,
                                    title = title.take(120),
                                    chatType = if (isGroup) ChatType.GROUP else ChatType.PERSON,
                                    handleOrSubtitle = if (isGroup) "$participantCount أعضاء • إنستغرام" else "@${names.firstOrNull() ?: title}",
                                    lastMessagePreview = lastMsg.take(500),
                                )
                            )
                        }
                        Result.success(result)
                    }
                } else {
                    Result.success(emptyList())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun dispatchMessage(
        context: Context,
        platform: PlatformConnection,
        target: ChatTarget,
        rawMessageText: String,
    ): DispatchOutcome = withContext(Dispatchers.IO) {
        val rendered = renderTemplate(rawMessageText, target)
        try {
            when (platform.modeEnum()) {
                ConnectionMode.WEB_SESSION -> {
                    val inlineResult = DmNotificationListenerService.tryInlineReply(
                        context = context,
                        externalChatId = target.externalChatId,
                        messageText = rendered,
                    )
                    if (inlineResult.isSuccess) {
                        DispatchOutcome(
                            status = SentStatus.SENT,
                            renderedMessage = rendered,
                            detailMessage = "تم الإرسال مباشرة عبر الرد الفوري",
                        )
                    } else {
                        DispatchOutcome(
                            status = SentStatus.REMINDER,
                            renderedMessage = rendered,
                            detailMessage = "جاري الإرسال عبر جلسة ${platform.platformEnum().displayName}",
                            requiresWebDispatch = true,
                        )
                    }
                }

                ConnectionMode.DEVICE_NOTIFICATIONS -> {
                    val inlineResult = DmNotificationListenerService.tryInlineReply(
                        context = context,
                        externalChatId = target.externalChatId,
                        messageText = rendered,
                    )
                    if (inlineResult.isSuccess) {
                        DispatchOutcome(
                            status = SentStatus.SENT,
                            renderedMessage = rendered,
                            detailMessage = "تم الإرسال عبر رد الإشعارات الفوري",
                        )
                    } else {
                        DispatchOutcome(
                            status = SentStatus.REMINDER,
                            renderedMessage = rendered,
                            detailMessage = "تنبيه كل 8 ساعات (${target.platformEnum().displayName}): اضغط لإرسال الرسالة",
                            requiresWebDispatch = true,
                        )
                    }
                }

                ConnectionMode.WEBHOOK_RELAY -> {
                    val url = platform.credentialToken.trim()
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        return@withContext DispatchOutcome(
                            status = SentStatus.FAILED,
                            renderedMessage = rendered,
                            detailMessage = "رابط Webhook غير صالح"
                        )
                    }
                    val payload = JSONObject().apply {
                        put("platform", platform.platformType)
                        put("targetId", target.externalChatId)
                        put("targetName", target.title)
                        put("chatType", target.chatType)
                        put("message", rendered)
                        put("intervalHours", target.intervalHours)
                        put("timestampEpochMs", System.currentTimeMillis())
                    }.toString()

                    val reqBuilder = Request.Builder()
                        .url(url)
                        .post(payload.toRequestBody(jsonMediaType))
                    if (platform.secondaryConfig.isNotBlank()) {
                        reqBuilder.addHeader("Authorization", "Bearer ${platform.secondaryConfig.trim()}")
                    }
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        if (resp.isSuccessful) {
                            DispatchOutcome(
                                status = SentStatus.SENT,
                                renderedMessage = rendered,
                                detailMessage = "تم الإرسال عبر Webhook (HTTP ${resp.code})"
                            )
                        } else {
                            DispatchOutcome(
                                status = SentStatus.FAILED,
                                renderedMessage = rendered,
                                detailMessage = "خطأ Webhook HTTP ${resp.code}"
                            )
                        }
                    }
                }

                ConnectionMode.API_TOKEN -> {
                    when (platform.platformEnum()) {
                        PlatformType.INSTAGRAM -> sendInstagramApi(platform, target, rendered)
                        PlatformType.TIKTOK -> sendTikTokApi(platform, target, rendered)
                        PlatformType.SNAPCHAT, PlatformType.WEBHOOK -> {
                            DispatchOutcome(
                                status = SentStatus.REMINDER,
                                renderedMessage = rendered,
                                detailMessage = "افتح بوابة ${platform.platformEnum().displayName} أو اربط Webhook للإرسال الصامت",
                                requiresWebDispatch = true,
                            )
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DispatchOutcome(
                status = SentStatus.FAILED,
                renderedMessage = rendered,
                detailMessage = e.localizedMessage ?: "خطأ في الاتصال بالشبكة"
            )
        }
    }

    private fun sendInstagramApi(
        platform: PlatformConnection,
        target: ChatTarget,
        rendered: String,
    ): DispatchOutcome {
        val nodeId = platform.secondaryConfig.trim().ifBlank { "me" }
        val encodedToken = URLEncoder.encode(platform.credentialToken.trim(), "UTF-8")
        val url = "https://graph.facebook.com/v21.0/$nodeId/messages?access_token=$encodedToken"
        val recipientObj = JSONObject().apply {
            if (target.chatTypeEnum() == ChatType.GROUP) {
                put("thread_id", target.externalChatId)
            } else {
                put("id", target.externalChatId)
            }
        }
        val payload = JSONObject().apply {
            put("recipient", recipientObj)
            put("message", JSONObject().apply { put("text", rendered) })
        }.toString()

        val req = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            return if (resp.isSuccessful) {
                DispatchOutcome(
                    status = SentStatus.SENT,
                    renderedMessage = rendered,
                    detailMessage = "تم الإرسال عبر Instagram API (HTTP ${resp.code})"
                )
            } else {
                val errMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull() ?: "HTTP ${resp.code}"
                DispatchOutcome(
                    status = SentStatus.FAILED,
                    renderedMessage = rendered,
                    detailMessage = "خطأ Instagram API: $errMsg"
                )
            }
        }
    }

    private fun sendTikTokApi(
        platform: PlatformConnection,
        target: ChatTarget,
        rendered: String,
    ): DispatchOutcome {
        val url = "https://business-api.tiktok.com/open_api/v1.3/business/message/send/"
        val payload = JSONObject().apply {
            put("business_id", platform.secondaryConfig.trim())
            put("recipient_type", "CONVERSATION")
            put("recipient", target.externalChatId)
            put("message_type", "TEXT")
            put("text", JSONObject().apply { put("body", rendered) })
        }.toString()

        val req = Request.Builder()
            .url(url)
            .addHeader("Access-Token", platform.credentialToken.trim())
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()
            return if (resp.isSuccessful && json?.optInt("code", -1) == 0) {
                DispatchOutcome(
                    status = SentStatus.SENT,
                    renderedMessage = rendered,
                    detailMessage = "تم الإرسال عبر TikTok Business API"
                )
            } else {
                val errMsg = json?.optString("message")?.ifBlank { null } ?: "HTTP ${resp.code}"
                DispatchOutcome(
                    status = SentStatus.FAILED,
                    renderedMessage = rendered,
                    detailMessage = "خطأ TikTok API: $errMsg"
                )
            }
        }
    }
}
