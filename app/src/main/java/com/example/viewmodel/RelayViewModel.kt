package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RelayRepository
import com.example.model.CapturedNotificationDm
import com.example.model.ChatTarget
import com.example.model.ChatType
import com.example.model.ConnectionMode
import com.example.model.DeliveryLog
import com.example.model.PlatformConnection
import com.example.model.PlatformType
import com.example.model.SentStatus
import com.example.model.TriggerType
import com.example.model.UiState
import com.example.model.WebInboxThread
import com.example.network.CrossPlatformMessagingClient
import com.example.service.DmNotificationListenerService
import com.example.worker.PulseNotificationHelper
import com.example.worker.ScheduledPulseWorker
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WebPortalRequest(
    val platformType: PlatformType,
    val dispatchTarget: ChatTarget? = null,
    val pendingMessage: String? = null,
)

class RelayViewModel(
    private val repository: RelayRepository,
    private val currentUserId: String,
) : ViewModel() {

    val platformsState: StateFlow<UiState<List<PlatformConnection>>> =
        repository.observePlatforms(currentUserId)
            .map<List<PlatformConnection>, UiState<List<PlatformConnection>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing platforms", rootError)
                emit(UiState.Error(rootError.message ?: "تعذر تحميل المنصات"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val chatsState: StateFlow<UiState<List<ChatTarget>>> =
        repository.observeChats(currentUserId)
            .map<List<ChatTarget>, UiState<List<ChatTarget>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing chats", rootError)
                emit(UiState.Error(rootError.message ?: "تعذر تحميل المحادثات"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val logsState: StateFlow<UiState<List<DeliveryLog>>> =
        repository.observeLogs(currentUserId)
            .map<List<DeliveryLog>, UiState<List<DeliveryLog>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing logs", rootError)
                emit(UiState.Error(rootError.message ?: "تعذر تحميل السجل"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val capturedNotificationDms: StateFlow<List<CapturedNotificationDm>> =
        DmNotificationListenerService.capturedDms

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _webPortalRequest = MutableStateFlow<WebPortalRequest?>(null)
    val webPortalRequest: StateFlow<WebPortalRequest?> = _webPortalRequest.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                DmNotificationListenerService.capturedDms,
                platformsState,
            ) { captured, platState ->
                val platforms = (platState as? UiState.Success)?.data ?: emptyList()
                captured to platforms
            }.collect { (capturedList, platforms) ->
                if (capturedList.isEmpty() || platforms.isEmpty()) return@collect
                for (dm in capturedList) {
                    val matchingPlatform = platforms.firstOrNull {
                        it.active && it.platformEnum() == dm.platformType
                    } ?: continue
                    repository.createOrUpdateChatTarget(
                        platformId = matchingPlatform.id,
                        platformType = dm.platformType,
                        externalChatId = dm.externalChatId,
                        title = dm.title,
                        chatType = dm.chatType,
                        handleOrSubtitle = if (dm.inlineReplySupported) {
                            "${dm.platformType.displayName} • رد فوري متاح"
                        } else {
                            "إشعار ${dm.platformType.displayName}"
                        },
                        lastMessagePreview = dm.messagePreview,
                    )
                }
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun openWebLogin(platformType: PlatformType) {
        _webPortalRequest.value = WebPortalRequest(platformType = platformType)
    }

    fun openWebDispatchByChatId(chatId: String, messageOverride: String? = null) {
        val chats = (chatsState.value as? UiState.Success)?.data ?: return
        val chat = chats.firstOrNull { it.id == chatId } ?: return
        val msg = messageOverride?.takeIf { it.isNotBlank() }
            ?: CrossPlatformMessagingClient.renderTemplate(chat.messageTemplate, chat)
        _webPortalRequest.value = WebPortalRequest(
            platformType = chat.platformEnum(),
            dispatchTarget = chat,
            pendingMessage = msg,
        )
    }

    fun closeWebPortal() {
        _webPortalRequest.value = null
    }

    fun onWebSessionDetected(platformType: PlatformType) {
        viewModelScope.launch {
            val existing = (platformsState.value as? UiState.Success)?.data ?: emptyList()
            val alreadyExists = existing.any {
                it.platformEnum() == platformType && it.modeEnum() == ConnectionMode.WEB_SESSION
            }
            if (!alreadyExists) {
                repository.addPlatformConnection(
                    platformType = platformType,
                    connectionMode = ConnectionMode.WEB_SESSION,
                    label = "حساب ${platformType.displayName} الشخصي",
                    credentialToken = platformType.messagesUrl,
                    secondaryConfig = "session_active",
                    connectedHandle = "جلسة ويب نشطة",
                    preferredDocId = "web_${platformType.name.lowercase()}",
                )
            }
        }
    }

    fun importWebThreads(platformType: PlatformType, threads: List<WebInboxThread>) {
        viewModelScope.launch {
            if (threads.isEmpty()) return@launch
            _busy.value = true
            try {
                val existing = (platformsState.value as? UiState.Success)?.data ?: emptyList()
                val platformId = existing.firstOrNull {
                    it.platformEnum() == platformType
                }?.id ?: repository.addPlatformConnection(
                    platformType = platformType,
                    connectionMode = ConnectionMode.WEB_SESSION,
                    label = "حساب ${platformType.displayName} الشخصي",
                    credentialToken = platformType.messagesUrl,
                    secondaryConfig = "session_active",
                    connectedHandle = "جلسة ويب نشطة",
                    preferredDocId = "web_${platformType.name.lowercase()}",
                ).getOrNull() ?: return@launch

                var count = 0
                for (t in threads) {
                    val res = repository.createOrUpdateChatTarget(
                        platformId = platformId,
                        platformType = platformType,
                        externalChatId = t.externalChatId,
                        title = t.title,
                        chatType = t.chatType,
                        handleOrSubtitle = t.subtitle,
                        lastMessagePreview = t.lastMessage,
                    )
                    if (res.isSuccess) count++
                }
                _statusBanner.value = "تم استيراد $count محادثة من ${platformType.displayName}"
            } finally {
                _busy.value = false
            }
        }
    }

    fun onWebDispatchCompleted(
        chat: ChatTarget,
        sentMessage: String,
        success: Boolean,
        detail: String,
    ) {
        viewModelScope.launch {
            repository.recordChatDispatch(
                chat = chat,
                sentMessage = sentMessage,
                status = if (success) SentStatus.SENT else SentStatus.FAILED,
                detailMessage = detail,
                triggerType = TriggerType.MANUAL,
            )
            _statusBanner.value = detail
            if (success) {
                _webPortalRequest.value = null
            }
        }
    }

    fun connectPlatform(
        platformType: PlatformType,
        connectionMode: ConnectionMode,
        label: String,
        credentialToken: String,
        secondaryConfig: String,
        onComplete: () -> Unit = {},
    ) {
        if (connectionMode == ConnectionMode.WEB_SESSION) {
            openWebLogin(platformType)
            onComplete()
            return
        }
        viewModelScope.launch {
            _busy.value = true
            try {
                val verified = CrossPlatformMessagingClient.verifyConnection(
                    platformType = platformType,
                    connectionMode = connectionMode,
                    credentialToken = credentialToken,
                    secondaryConfig = secondaryConfig,
                )
                if (verified.isFailure) {
                    _statusBanner.value = verified.exceptionOrNull()?.localizedMessage
                        ?: "فشل التحقق من الاتصال"
                    return@launch
                }
                val handle = verified.getOrDefault("متصل")
                val created = repository.addPlatformConnection(
                    platformType = platformType,
                    connectionMode = connectionMode,
                    label = label,
                    credentialToken = credentialToken,
                    secondaryConfig = secondaryConfig,
                    connectedHandle = handle,
                )
                if (created.isSuccess) {
                    val platformId = created.getOrThrow()
                    _statusBanner.value = "تم ربط ${platformType.displayName} ($handle)"
                    if (platformType == PlatformType.INSTAGRAM && connectionMode == ConnectionMode.API_TOKEN) {
                        val plat = PlatformConnection(
                            id = platformId,
                            userId = currentUserId,
                            platformType = platformType.name,
                            connectionMode = connectionMode.name,
                            label = label,
                            credentialToken = credentialToken,
                            secondaryConfig = secondaryConfig,
                            connectedHandle = handle,
                            active = true,
                        )
                        syncSinglePlatform(plat)
                    }
                    onComplete()
                } else {
                    _statusBanner.value = created.exceptionOrNull()?.localizedMessage
                        ?: "فشل حفظ المنصة"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun enableDeviceBridgeForAllPlatforms() {
        viewModelScope.launch {
            _busy.value = true
            try {
                val existing = (platformsState.value as? UiState.Success)?.data ?: emptyList()
                val targets = listOf(
                    Triple(PlatformType.TIKTOK, "حساب تيك توك", ConnectionMode.WEB_SESSION),
                    Triple(PlatformType.INSTAGRAM, "حساب إنستغرام", ConnectionMode.WEB_SESSION),
                    Triple(PlatformType.SNAPCHAT, "حساب سناب شات", ConnectionMode.WEB_SESSION),
                )
                var addedCount = 0
                for ((type, label, mode) in targets) {
                    if (existing.none { it.platformEnum() == type }) {
                        val res = repository.addPlatformConnection(
                            platformType = type,
                            connectionMode = mode,
                            label = label,
                            credentialToken = type.messagesUrl,
                            secondaryConfig = DmNotificationListenerService.platformPackages(type).firstOrNull().orEmpty(),
                            connectedHandle = "جاهز لتسجيل الدخول",
                            preferredDocId = "web_${type.name.lowercase()}",
                        )
                        if (res.isSuccess) addedCount++
                    }
                }
                _statusBanner.value = if (addedCount > 0) {
                    "تم تجهيز تيك توك وإنستغرام وسناب شات — سجل الدخول من تبويب المنصات"
                } else {
                    "جميع المنصات الثلاث مضافة بالفعل"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun syncAllPlatforms() {
        viewModelScope.launch {
            val platforms = (platformsState.value as? UiState.Success)?.data ?: emptyList()
            if (platforms.isEmpty()) {
                _statusBanner.value = "اربط تيك توك أو إنستغرام أو سناب شات أولاً"
                return@launch
            }
            _busy.value = true
            try {
                var syncedCount = 0
                for (plat in platforms.filter { it.active }) {
                    syncedCount += syncSinglePlatform(plat)
                }
                _statusBanner.value = if (syncedCount > 0) {
                    "تمت مزامنة $syncedCount محادثة"
                } else {
                    "افتح بوابة المنصة لجلب محادثات الويب أو أضف شخص/قروب يدوياً"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun syncSinglePlatform(platform: PlatformConnection): Int {
        val res = CrossPlatformMessagingClient.syncConversations(platform)
        var imported = 0
        if (res.isSuccess) {
            val list = res.getOrDefault(emptyList())
            for (conv in list) {
                val saved = repository.createOrUpdateChatTarget(
                    platformId = platform.id,
                    platformType = platform.platformEnum(),
                    externalChatId = conv.externalChatId,
                    title = conv.title,
                    chatType = conv.chatType,
                    handleOrSubtitle = conv.handleOrSubtitle,
                    lastMessagePreview = conv.lastMessagePreview,
                )
                if (saved.isSuccess) imported++
            }
            repository.updatePlatformSync(platform.id, active = platform.active)
        }
        return imported
    }

    fun addManualChatTarget(
        platform: PlatformConnection,
        externalChatId: String,
        title: String,
        chatType: ChatType,
        handleOrSubtitle: String,
        messageTemplate: String,
        autoSendEnabled: Boolean,
        intervalHours: Long = 8L,
        appContext: Context,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val res = repository.createOrUpdateChatTarget(
                    platformId = platform.id,
                    platformType = platform.platformEnum(),
                    externalChatId = externalChatId,
                    title = title,
                    chatType = chatType,
                    handleOrSubtitle = handleOrSubtitle.ifBlank { "@${title.lowercase().replace(" ", "_")}" },
                    lastMessagePreview = if (autoSendEnabled) "مجدول كل $intervalHours ساعات" else "مضاف يدوياً",
                    autoSendEnabled = autoSendEnabled,
                    messageTemplate = messageTemplate,
                    intervalHours = intervalHours,
                )
                if (res.isSuccess) {
                    if (autoSendEnabled) {
                        ScheduledPulseWorker.enqueuePeriodicScheduler(appContext, currentUserId)
                    }
                    _statusBanner.value = "تمت إضافة $title (${chatType.displayName})"
                    onComplete()
                } else {
                    _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "تعذر إضافة المحادثة"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun toggleChatAutomation(
        chat: ChatTarget,
        enabled: Boolean,
        appContext: Context,
    ) {
        viewModelScope.launch {
            val defaultTemplate = chat.messageTemplate.ifBlank {
                "مرحباً {name}، متابعة تلقائية كل ${chat.intervalHours} ساعات!"
            }
            val res = repository.updateChatAutomation(
                chatId = chat.id,
                autoSendEnabled = enabled,
                messageTemplate = defaultTemplate,
                intervalHours = chat.intervalHours.coerceIn(1L, 168L),
            )
            if (res.isSuccess) {
                if (enabled) {
                    ScheduledPulseWorker.enqueuePeriodicScheduler(appContext, currentUserId)
                    _statusBanner.value = "تم تفعيل الإرسال كل ${chat.intervalHours} ساعات لـ ${chat.title}"
                } else {
                    _statusBanner.value = "تم إيقاف الإرسال التلقائي لـ ${chat.title}"
                }
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "تعذر تحديث الجدولة"
            }
        }
    }

    fun saveChatAutomationDetails(
        chat: ChatTarget,
        enabled: Boolean,
        messageTemplate: String,
        intervalHours: Long,
        chatType: ChatType,
        appContext: Context,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val res = repository.updateChatAutomation(
                    chatId = chat.id,
                    autoSendEnabled = enabled,
                    messageTemplate = messageTemplate,
                    intervalHours = intervalHours,
                    chatType = chatType,
                )
                if (res.isSuccess) {
                    if (enabled) {
                        ScheduledPulseWorker.enqueuePeriodicScheduler(appContext, currentUserId)
                    }
                    _statusBanner.value = "تم حفظ الجدولة (كل $intervalHours ساعات) لـ ${chat.title}"
                    onComplete()
                } else {
                    _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "فشل حفظ الجدولة"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun sendNow(
        chat: ChatTarget,
        customMessage: String? = null,
        appContext: Context,
    ) {
        viewModelScope.launch {
            val platforms = (platformsState.value as? UiState.Success)?.data ?: emptyList()
            val platform = platforms.firstOrNull { it.id == chat.platformId }
            if (platform == null) {
                _statusBanner.value = "المنصة غير مربوطة لـ ${chat.title}"
                return@launch
            }
            _busy.value = true
            try {
                val textToSend = customMessage?.takeIf { it.isNotBlank() } ?: chat.messageTemplate
                val outcome = CrossPlatformMessagingClient.dispatchMessage(
                    context = appContext,
                    platform = platform,
                    target = chat,
                    rawMessageText = textToSend,
                )
                if (outcome.requiresWebDispatch) {
                    // Launch real in-app logged-in TikTok/Instagram/Snapchat Web Sender!
                    _webPortalRequest.value = WebPortalRequest(
                        platformType = chat.platformEnum(),
                        dispatchTarget = chat,
                        pendingMessage = outcome.renderedMessage,
                    )
                } else {
                    repository.recordChatDispatch(
                        chat = chat,
                        sentMessage = outcome.renderedMessage,
                        status = outcome.status,
                        detailMessage = outcome.detailMessage,
                        triggerType = TriggerType.MANUAL,
                    )
                    if (outcome.status == SentStatus.REMINDER) {
                        PulseNotificationHelper.postPulseNotification(
                            context = appContext,
                            notificationId = chat.id.hashCode(),
                            chatId = chat.id,
                            platformType = chat.platformEnum(),
                            chatTitle = chat.title,
                            messageText = outcome.renderedMessage,
                            isReminder = true,
                        )
                    }
                    _statusBanner.value = outcome.detailMessage
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun runAllDueOrActiveNow(appContext: Context, forceAllActive: Boolean = true) {
        ScheduledPulseWorker.triggerDuePulsesNow(appContext, currentUserId, forceAllActive = forceAllActive)
        _statusBanner.value = "تم تشغيل الإرسال التلقائي للمحادثات المحددة"
    }

    fun togglePlatformActive(platform: PlatformConnection) {
        viewModelScope.launch {
            repository.updatePlatformSync(platform.id, active = !platform.active)
        }
    }

    fun setPrimaryPlatform(platformId: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val result = repository.setPrimaryPlatform(platformId)
                _statusBanner.value = if (result.isSuccess) {
                    "تم تعيين الحساب كالحساب الرئيسي لهذه المنصة"
                } else {
                    result.exceptionOrNull()?.localizedMessage ?: "تعذر تعيين الحساب الرئيسي"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deletePlatform(platformId: String) {
        viewModelScope.launch {
            repository.deletePlatformConnection(platformId)
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            repository.deleteChatTarget(chatId)
        }
    }

    fun deleteAllUserData(onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val result = repository.deleteAllUserData()
                if (result.isSuccess) {
                    _statusBanner.value = "تم حذف بيانات RelayPulse السحابية"
                } else {
                    _statusBanner.value = result.exceptionOrNull()?.localizedMessage
                        ?: "تعذر حذف بيانات RelayPulse"
                }
                onComplete(result.isSuccess)
            } finally {
                _busy.value = false
            }
        }
    }

    fun clearDeliveryLogs() {
        viewModelScope.launch {
            _busy.value = true
            try {
                val result = repository.deleteDeliveryLogs()
                _statusBanner.value = if (result.isSuccess) {
                    "تم مسح سجل الإرسال"
                } else {
                    result.exceptionOrNull()?.localizedMessage ?: "تعذر مسح السجل"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun setAllChatAutomation(enabled: Boolean, appContext: Context) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val result = repository.setAllChatAutomation(enabled)
                if (result.isSuccess) {
                    val count = result.getOrDefault(0)
                    if (enabled) {
                        ScheduledPulseWorker.enqueuePeriodicScheduler(appContext, currentUserId)
                    } else {
                        ScheduledPulseWorker.cancelScheduler(appContext)
                    }
                    _statusBanner.value = if (enabled) {
                        "تم تفعيل الجدولة لـ $count محادثة"
                    } else {
                        "تم إيقاف الجدولة لجميع المحادثات"
                    }
                } else {
                    _statusBanner.value = result.exceptionOrNull()?.localizedMessage
                        ?: "تعذر تحديث الجدولة العامة"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    private companion object {
        const val TAG = "RelayViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
