package com.example.service

import android.app.Notification
import android.app.RemoteInput
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.model.CapturedNotificationDm
import com.example.model.ChatType
import com.example.model.PlatformType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

class DmNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _listenerConnected.value = true
        runCatching {
            activeNotifications?.forEach { processNotification(it) }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _listenerConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        processNotification(sbn)
    }

    private fun processNotification(sbn: StatusBarNotification) {
        val platform = packageToPlatform(sbn.packageName) ?: return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val isGroup = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false) ||
            (!convTitle.isNullOrBlank() && convTitle != title)

        val resolvedTitle = (if (isGroup && !convTitle.isNullOrBlank()) convTitle else title)
            .ifBlank { "${platform.displayName} DM" }
            .take(120)
        if (text.isBlank()) return

        val externalChatId = "${platform.shortTag}_${resolvedTitle.lowercase().replace(Regex("[^a-z0-9\\u0600-\\u06FF]"), "_")}"
            .take(100)

        val replyAction = findReplyAction(notification)
        if (replyAction != null) {
            cachedReplyActions[externalChatId] = replyAction
        }

        val captured = CapturedNotificationDm(
            notificationKey = sbn.key,
            platformType = platform,
            externalChatId = externalChatId,
            title = resolvedTitle,
            chatType = if (isGroup) ChatType.GROUP else ChatType.PERSON,
            messagePreview = text.take(500),
            capturedAtEpochMs = sbn.postTime,
            inlineReplySupported = replyAction != null,
        )

        val updated = _capturedDms.value
            .filterNot { it.externalChatId == externalChatId }
            .toMutableList()
            .apply { add(0, captured) }
            .take(50)
        _capturedDms.value = updated
    }

    private fun findReplyAction(notification: Notification): CachedReplyAction? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            if (remoteInputs.isNotEmpty() && action.actionIntent != null) {
                return CachedReplyAction(action, remoteInputs)
            }
        }
        return null
    }

    data class CachedReplyAction(
        val action: Notification.Action,
        val remoteInputs: Array<RemoteInput>,
    )

    companion object {
        private val packagePlatformMap = mapOf(
            "com.instagram.android" to PlatformType.INSTAGRAM,
            "com.zhiliaoapp.musically" to PlatformType.TIKTOK,
            "com.ss.android.ugc.trill" to PlatformType.TIKTOK,
            "com.snapchat.android" to PlatformType.SNAPCHAT,
        )

        private val _listenerConnected = MutableStateFlow(false)
        val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

        private val _capturedDms = MutableStateFlow<List<CapturedNotificationDm>>(emptyList())
        val capturedDms: StateFlow<List<CapturedNotificationDm>> = _capturedDms.asStateFlow()

        private val cachedReplyActions = ConcurrentHashMap<String, CachedReplyAction>()

        fun packageToPlatform(pkg: String): PlatformType? = packagePlatformMap[pkg]

        fun platformPackages(platformType: PlatformType): List<String> = when (platformType) {
            PlatformType.INSTAGRAM -> listOf("com.instagram.android")
            PlatformType.TIKTOK -> listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
            PlatformType.SNAPCHAT -> listOf("com.snapchat.android")
            PlatformType.WEBHOOK -> emptyList()
        }

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val cn = ComponentName(context, DmNotificationListenerService::class.java)
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            return !flat.isNullOrBlank() && flat.contains(cn.flattenToString())
        }

        fun openNotificationAccessSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }

        fun tryInlineReply(
            context: Context,
            externalChatId: String,
            messageText: String,
        ): Result<Unit> {
            val cached = cachedReplyActions[externalChatId]
                ?: return Result.failure(IllegalStateException("لا يوجد إشعار رد سريع نشط لهذه المحادثة"))
            return runCatching {
                val bundle = Bundle()
                for (ri in cached.remoteInputs) {
                    bundle.putCharSequence(ri.resultKey, messageText)
                }
                val replyIntent = Intent()
                RemoteInput.addResultsToIntent(cached.remoteInputs, replyIntent, bundle)
                cached.action.actionIntent.send(context, 0, replyIntent)
            }
        }

        fun openPlatformAppOrShare(
            context: Context,
            platformType: PlatformType,
            messageText: String,
        ) {
            if (messageText.isNotBlank()) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("RelayPulse Message", messageText))
            }

            val pm = context.packageManager
            for (pkg in platformPackages(platformType)) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, messageText)
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (shareIntent.resolveActivity(pm) != null) {
                    context.startActivity(shareIntent)
                    return
                }
                val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (launchIntent != null) {
                    context.startActivity(launchIntent)
                    return
                }
            }

            val fallback = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, messageText)
                },
                "إرسال عبر ${platformType.displayName}"
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }
}
