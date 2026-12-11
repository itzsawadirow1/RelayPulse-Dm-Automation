package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.PlatformType

object PulseNotificationHelper {
    private const val CHANNEL_ID = "relay_pulse_channel"
    const val EXTRA_AUTO_DISPATCH_CHAT_ID = "extra_auto_dispatch_chat_id"
    const val EXTRA_AUTO_DISPATCH_MESSAGE = "extra_auto_dispatch_message"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "إرسال تلقائي كل 8 ساعات",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "تنبيهات وإرسال الرسائل المجدولة على تيك توك وإنستغرام وسناب شات."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postPulseNotification(
        context: Context,
        notificationId: Int,
        chatId: String,
        platformType: PlatformType,
        chatTitle: String,
        messageText: String,
        isReminder: Boolean,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (isReminder && chatId.isNotBlank()) {
                putExtra(EXTRA_AUTO_DISPATCH_CHAT_ID, chatId)
                putExtra(EXTRA_AUTO_DISPATCH_MESSAGE, messageText)
            }
        }
        val pendingOpen = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isReminder) {
            "موعد الإرسال (8 ساعات) • ${platformType.displayName}: $chatTitle"
        } else {
            "تم الإرسال • ${platformType.displayName}: $chatTitle"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(if (isReminder) "اضغط للإرسال التلقائي عبر حسابك: $messageText" else messageText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(messageText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingOpen)

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
