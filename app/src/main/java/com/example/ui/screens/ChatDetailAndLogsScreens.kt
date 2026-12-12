package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppThemeMode
import com.example.model.ChatTarget
import com.example.model.ChatType
import com.example.model.DeliveryLog
import com.example.model.UiState
import com.example.service.DmNotificationListenerService
import com.example.ui.components.ChatTypeChip
import com.example.ui.components.CountdownPill
import com.example.ui.components.PlatformBadge
import com.example.ui.components.StatusIconPill
import com.example.ui.components.ThemeSelectorGrid
import com.example.ui.components.formatTimestamp
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chat: ChatTarget,
    logs: List<DeliveryLog>,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveAutomation: (Boolean, String, Long, ChatType) -> Unit,
    onSendNow: (String) -> Unit,
    onDeleteChat: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var autoSendEnabled by remember(chat.id) { mutableStateOf(chat.autoSendEnabled) }
    var messageTemplate by remember(chat.id) {
        mutableStateOf(
            chat.messageTemplate.ifBlank {
                "مرحباً {name}، رسالة متابعة تلقائية كل 8 ساعات!"
            }
        )
    }
    var intervalHours by remember(chat.id) { mutableLongStateOf(chat.intervalHours.coerceIn(1L, 168L)) }
    var chatType by remember(chat.id) { mutableStateOf(chat.chatTypeEnum()) }
    var instantMessage by remember(chat.id) { mutableStateOf("") }

    val chatLogs = remember(logs, chat.id) {
        logs.filter { it.chatId == chat.id }.take(10)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(chat.title, maxLines = 1) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            DmNotificationListenerService.openPlatformAppOrShare(
                                context = context,
                                platformType = chat.platformEnum(),
                                messageText = messageTemplate,
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_open_app_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "فتح في ${chat.platformEnum().displayName}",
                        )
                    }
                    IconButton(
                        onClick = onDeleteChat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_delete_button"),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "حذف المحادثة",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                },
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PlatformBadge(platform = chat.platformEnum())
                ChatTypeChip(chatType = chatType)
                CountdownPill(
                    nextSendEpochMs = chat.nextSendEpochMs,
                    autoSendEnabled = autoSendEnabled,
                    intervalHours = intervalHours,
                )
            }

            if (chat.lastMessagePreview.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "آخر رسالة / نشاط",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = chat.lastMessagePreview,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الإرسال التلقائي المتكرر",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "يرسل الرسالة تلقائياً كل $intervalHours ساعات",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = autoSendEnabled,
                            onCheckedChange = { autoSendEnabled = it },
                            modifier = Modifier.testTag("detail_auto_toggle"),
                        )
                    }

                    Text("نوع الهدف", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChatType.entries.forEach { t ->
                            FilterChip(
                                selected = chatType == t,
                                onClick = { chatType = t },
                                label = { Text(t.displayName) },
                            )
                        }
                    }

                    Text("الفترة الزمنية للتكرار", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(4L, 8L, 12L, 24L)) { hrs ->
                            FilterChip(
                                selected = intervalHours == hrs,
                                onClick = { intervalHours = hrs },
                                label = { Text(if (hrs == 8L) "8 ساعات (الافتراضي)" else "$hrs ساعات") },
                                modifier = Modifier.testTag("interval_${hrs}h"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = messageTemplate,
                        onValueChange = { messageTemplate = it },
                        label = { Text("نص الرسالة التلقائية") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_template_input"),
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("{name}", "{platform}", "{time}")) { token ->
                            AssistChip(
                                onClick = { messageTemplate = "$messageTemplate $token".trim() },
                                label = { Text("+$token") },
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onSaveAutomation(autoSendEnabled, messageTemplate, intervalHours, chatType)
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_automation_button"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حفظ الجدولة (كل $intervalHours ساعات)")
                    }
                }

            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "إرسال رسالة فورية الآن",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = instantMessage,
                        onValueChange = { instantMessage = it },
                        placeholder = { Text("اتركه فارغاً لإرسال نص الـ 8 ساعات الآن...") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            val toSend = instantMessage.ifBlank { messageTemplate }
                            onSendNow(toSend)
                            instantMessage = ""
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("send_now_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إرسال عبر حسابي في ${chat.platformEnum().displayName}")
                    }
                }
            }

            if (chatLogs.isNotEmpty()) {
                Text(
                    text = "سجل الإرسال لهذه المحادثة",
                    style = MaterialTheme.typography.titleMedium,
                )
                chatLogs.forEach { log ->
                    DeliveryLogCard(log = log)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun LogsAndAccountScreen(
    currentUser: FirebaseUser?,
    logsState: UiState<List<DeliveryLog>>,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSignOut: () -> Unit,
    onDeleteCloudData: (() -> Unit)? = null,
    onClearLogs: () -> Unit = {},
) {
    var showDeleteDataDialog by remember { mutableStateOf(false) }
    var showClearLogsDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentUser?.displayName ?: "الحساب المسجّل",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = currentUser?.email ?: "حساب Google",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("خروج")
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "مظهر النظام والألوان",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "اختر بين الوضع التلقائي، الفاتح، الداكن، أو النمط الثالث (نيون سايبر)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ThemeSelectorGrid(
                    currentMode = themeMode,
                    onSelectMode = onSelectThemeMode,
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "إدارة سجل الإرسال",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "صدّر آخر السجلات أو امسحها من الحساب السحابي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val logs = (logsState as? UiState.Success)?.data.orEmpty()
                                val csv = buildString {
                                    append("chat,platform,chat_type,status,trigger,message,detail,time\n")
                                    logs.forEach { log ->
                                        fun csvText(value: String): String =
                                            "\"${value.replace("\"", "\"\"").replace("\n", " ")}\""
                                        append(csvText(log.chatTitle))
                                        append(",")
                                        append(csvText(log.platformEnum().displayName))
                                        append(",")
                                        append(csvText(log.chatTypeEnum().displayName))
                                        append(",")
                                        append(csvText(log.statusEnum().displayName))
                                        append(",")
                                        append(csvText(log.triggerEnum().displayName))
                                        append(",")
                                        append(csvText(log.messageBody))
                                        append(",")
                                        append(csvText(log.detailMessage))
                                        append(",")
                                        append(csvText(formatTimestamp(log.createdAt?.toDate()?.time ?: 0L)))
                                        append("\n")
                                    }
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_SUBJECT, "RelayPulse delivery logs")
                                    putExtra(Intent.EXTRA_TEXT, csv)
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "تصدير سجل الإرسال"),
                                )
                            },
                            enabled = (logsState as? UiState.Success)?.data?.isNotEmpty() == true,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("تصدير CSV")
                        }
                        OutlinedButton(
                            onClick = { showClearLogsDialog = true },
                            enabled = (logsState as? UiState.Success)?.data?.isNotEmpty() == true,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("مسح السجل")
                        }
                    }
                }
            }
        }

        item {
            Column {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "سجل الإرسال",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "جميع عمليات الإرسال التلقائية كل 8 ساعات واليدوية",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (onDeleteCloudData != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "حذف بيانات RelayPulse السحابية",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "يحذف المنصات والمحادثات والسجل المرتبط بحسابك حاليًا. لا يحذف حساب Google أو حسابات المنصات الخارجية.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        OutlinedButton(
                            onClick = { showDeleteDataDialog = true },
                            modifier = Modifier.testTag("delete_cloud_data_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "حذف البيانات",
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        when (logsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = logsState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            is UiState.Success -> {
                if (logsState.data.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "لا توجد رسائل مرسلة بعد.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(logsState.data, key = { it.id }) { log ->
                        Box(modifier = Modifier.animateItem()) {
                            DeliveryLogCard(log = log)
                        }
                    }
                }
            }
        }
    }

    if (showClearLogsDialog) {
        AlertDialog(
            onDismissRequest = { showClearLogsDialog = false },
            title = { Text("مسح سجل الإرسال؟") },
            text = { Text("سيتم حذف جميع سجلات الإرسال السحابية بدون حذف المحادثات أو المنصات.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearLogsDialog = false
                        onClearLogs()
                    },
                ) {
                    Text("مسح السجل")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearLogsDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }

    if (showDeleteDataDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDataDialog = false },
            title = { Text("حذف بيانات التطبيق؟") },
            text = {
                Text("سيتم حذف المنصات والمحادثات وسجل الإرسال السحابي نهائيًا. لا يمكن التراجع عن هذه العملية.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDataDialog = false
                        onDeleteCloudData?.invoke()
                    },
                ) {
                    Text("حذف نهائي")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteDataDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
}

@Composable
fun DeliveryLogCard(log: DeliveryLog) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlatformBadge(platform = log.platformEnum())
                    ChatTypeChip(chatType = log.chatTypeEnum())
                }
                Text(
                    text = log.triggerEnum().displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = log.chatTitle,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = log.messageBody,
                style = MaterialTheme.typography.bodyMedium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusIconPill(status = log.statusEnum())
                Text(
                    text = formatTimestamp(log.createdAt?.toDate()?.time ?: 0L),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (log.detailMessage.isNotBlank()) {
                Text(
                    text = log.detailMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
