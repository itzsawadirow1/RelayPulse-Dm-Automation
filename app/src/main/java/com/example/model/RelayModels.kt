package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PlatformType(val displayName: String, val shortTag: String, val loginUrl: String, val messagesUrl: String) {
    INSTAGRAM(
        displayName = "إنستغرام",
        shortTag = "IG",
        loginUrl = "https://www.instagram.com/accounts/login/",
        messagesUrl = "https://www.instagram.com/direct/inbox/"
    ),
    TIKTOK(
        displayName = "تيك توك",
        shortTag = "TT",
        loginUrl = "https://www.tiktok.com/login/phone-or-email/email",
        messagesUrl = "https://www.tiktok.com/messages"
    ),
    SNAPCHAT(
        displayName = "سناب شات",
        shortTag = "SC",
        loginUrl = "https://accounts.snapchat.com/accounts/login?continue=https%3A%2F%2Fweb.snapchat.com%2F",
        messagesUrl = "https://web.snapchat.com/"
    ),
    WEBHOOK(
        displayName = "Webhook مخصص",
        shortTag = "WH",
        loginUrl = "",
        messagesUrl = ""
    );

    companion object {
        fun safeValueOf(raw: String?): PlatformType =
            entries.firstOrNull { it.name == raw } ?: TIKTOK
    }
}

enum class ConnectionMode(val displayName: String) {
    WEB_SESSION("تسجيل دخول مباشر (حسابك)"),
    API_TOKEN("API رسمي"),
    WEBHOOK_RELAY("رابط Webhook"),
    DEVICE_NOTIFICATIONS("جسر الإشعارات");

    companion object {
        fun safeValueOf(raw: String?): ConnectionMode =
            entries.firstOrNull { it.name == raw } ?: WEB_SESSION
    }
}

enum class ChatType(val displayName: String) {
    PERSON("شخص"),
    GROUP("قروب");

    companion object {
        fun safeValueOf(raw: String?): ChatType =
            entries.firstOrNull { it.name == raw } ?: PERSON
    }
}

enum class SentStatus(val displayName: String) {
    NEVER("بانتظار الإرسال"),
    SENT("تم الإرسال"),
    REMINDER("جاهز للإرسال"),
    FAILED("فشل الإرسال");

    fun countsTowardSentTotal(): Boolean = this == SENT

    companion object {
        fun safeValueOf(raw: String?): SentStatus =
            entries.firstOrNull { it.name == raw } ?: NEVER
    }
}

enum class TriggerType(val displayName: String) {
    AUTO_8H("تلقائي كل 8 ساعات"),
    MANUAL("إرسال يدوي");

    companion object {
        fun safeValueOf(raw: String?): TriggerType =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

@Keep
@IgnoreExtraProperties
data class PlatformConnection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platformType: String = PlatformType.TIKTOK.name,
    val connectionMode: String = ConnectionMode.WEB_SESSION.name,
    val label: String = "",
    val credentialToken: String = "",
    val secondaryConfig: String = "",
    val connectedHandle: String = "",
    val active: Boolean = true,
    val isPrimary: Boolean = false,
    val lastSyncedAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun platformEnum(): PlatformType = PlatformType.safeValueOf(platformType)
    fun modeEnum(): ConnectionMode = ConnectionMode.safeValueOf(connectionMode)
}

@Keep
@IgnoreExtraProperties
data class ChatTarget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platformId: String = "",
    val platformType: String = PlatformType.TIKTOK.name,
    val externalChatId: String = "",
    val title: String = "",
    val chatType: String = ChatType.PERSON.name,
    val handleOrSubtitle: String = "",
    val lastMessagePreview: String = "",
    val autoSendEnabled: Boolean = false,
    val messageTemplate: String = "",
    val intervalHours: Long = 8L,
    val lastSentStatus: String = SentStatus.NEVER.name,
    val lastSentEpochMs: Long = 0L,
    val nextSendEpochMs: Long = 0L,
    val totalSentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun platformEnum(): PlatformType = PlatformType.safeValueOf(platformType)
    fun chatTypeEnum(): ChatType = ChatType.safeValueOf(chatType)
    fun sentStatusEnum(): SentStatus = SentStatus.safeValueOf(lastSentStatus)
}

@Keep
@IgnoreExtraProperties
data class DeliveryLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chatId: String = "",
    val chatTitle: String = "",
    val platformType: String = PlatformType.TIKTOK.name,
    val chatType: String = ChatType.PERSON.name,
    val messageBody: String = "",
    val status: String = SentStatus.SENT.name,
    val detailMessage: String = "",
    val triggerType: String = TriggerType.AUTO_8H.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun platformEnum(): PlatformType = PlatformType.safeValueOf(platformType)
    fun chatTypeEnum(): ChatType = ChatType.safeValueOf(chatType)
    fun statusEnum(): SentStatus = SentStatus.safeValueOf(status)
    fun triggerEnum(): TriggerType = TriggerType.safeValueOf(triggerType)
}

data class CapturedNotificationDm(
    val notificationKey: String,
    val platformType: PlatformType,
    val externalChatId: String,
    val title: String,
    val chatType: ChatType,
    val messagePreview: String,
    val capturedAtEpochMs: Long,
    val inlineReplySupported: Boolean,
)

data class WebInboxThread(
    val externalChatId: String,
    val title: String,
    val chatType: ChatType,
    val subtitle: String,
    val lastMessage: String,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
