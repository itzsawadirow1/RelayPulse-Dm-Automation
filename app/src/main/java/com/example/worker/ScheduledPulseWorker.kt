package com.example.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.BackoffPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.RelayRepository
import com.example.model.SentStatus
import com.example.model.TriggerType
import com.example.network.CrossPlatformMessagingClient
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class ScheduledPulseWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val currentUser = Firebase.auth.currentUser
        val currentUid = currentUser?.uid
        val expectedUid = inputData.getString(KEY_USER_ID)
        if (currentUid.isNullOrBlank() || (!expectedUid.isNullOrBlank() && expectedUid != currentUid)) {
            Log.w(TAG, "Skipping scheduled pulse: no matching authenticated user")
            return Result.success()
        }

        // Refresh ID token silently before background Firestore calls
        try {
            currentUser.getIdToken(false).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not refresh the Firebase ID token before scheduled work", e)
        }

        val forceRun = inputData.getBoolean(KEY_FORCE_RUN, false)
        val repository = RelayRepository(applicationContext)
        val platforms = repository.fetchPlatformsOnce(currentUid).getOrElse {
            return Result.retry()
        }.associateBy { it.id }

        val chats = repository.fetchChatsOnce(currentUid).getOrElse {
            return Result.retry()
        }

        val now = System.currentTimeMillis()
        val dueChats = chats.filter { chat ->
            chat.autoSendEnabled && (forceRun || chat.nextSendEpochMs <= now)
        }

        for (chat in dueChats) {
            val platform = platforms[chat.platformId] ?: continue
            if (!platform.active) continue

            val outcome = CrossPlatformMessagingClient.dispatchMessage(
                context = applicationContext,
                platform = platform,
                target = chat,
                rawMessageText = chat.messageTemplate,
            )

            repository.recordChatDispatch(
                chat = chat,
                sentMessage = outcome.renderedMessage,
                status = outcome.status,
                detailMessage = outcome.detailMessage,
                triggerType = if (forceRun) TriggerType.MANUAL else TriggerType.AUTO_8H,
            )

            if (outcome.status == SentStatus.SENT || outcome.status == SentStatus.REMINDER) {
                PulseNotificationHelper.postPulseNotification(
                    context = applicationContext,
                    notificationId = chat.id.hashCode(),
                    chatId = chat.id,
                    platformType = chat.platformEnum(),
                    chatTitle = chat.title,
                    messageText = outcome.renderedMessage,
                    isReminder = outcome.status == SentStatus.REMINDER,
                )
            }
        }

        return Result.success()
    }

    companion object {
        private const val TAG = "ScheduledPulseWorker"
        private const val UNIQUE_PERIODIC_NAME = "relay_pulse_8h_scheduler"
        private const val UNIQUE_IMMEDIATE_NAME = "relay_pulse_immediate_run"
        const val KEY_USER_ID = "user_id"
        const val KEY_FORCE_RUN = "force_run"

        fun enqueuePeriodicScheduler(context: Context, userId: String) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<ScheduledPulseWorker>(8L, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.MINUTES)
                .setInputData(workDataOf(KEY_USER_ID to userId, KEY_FORCE_RUN to false))
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        fun triggerDuePulsesNow(context: Context, userId: String, forceAllActive: Boolean = false) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<ScheduledPulseWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.MINUTES)
                .setInputData(workDataOf(KEY_USER_ID to userId, KEY_FORCE_RUN to forceAllActive))
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_IMMEDIATE_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun cancelScheduler(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_PERIODIC_NAME)
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_IMMEDIATE_NAME)
        }
    }
}
