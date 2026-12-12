package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ChatTarget
import com.example.model.ChatType
import com.example.model.ConnectionMode
import com.example.model.PlatformConnection
import com.example.model.PlatformType
import com.example.model.UiState
import com.example.network.CrossPlatformMessagingClient
import com.example.service.DmNotificationListenerService
import com.example.ui.components.ChatTargetCard
import com.example.ui.components.PlatformBadge
import com.example.ui.components.formatTimestamp
import com.example.worker.PulseNotificationHelper

@Composable
fun AutomationsScreen(
    chatsState: UiState<List<ChatTarget>>,
    onOpenChatDetail: (ChatTarget) -> Unit,
    onToggleAuto8h: (ChatTarget, Boolean) -> Unit,
    onSendNow: (ChatTarget) -> Unit,
    onRunAllPulsesNow: () -> Unit,
    onSetAllAutomation: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    var showPauseAllDialog by remember { mutableStateOf(false) }
    var notifPermissionGranted by remember {
        mutableStateOf(PulseNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
    }

    val chats = (chatsState as? UiState.Success)?.data ?: emptyList()
    val activeChats = chats.filter { it.autoSendEnabled }
    val peopleCount = activeChats.count { it.chatTypeEnum() == ChatType.PERSON }
    val groupCount = activeChats.count { it.chatTypeEnum() == ChatType.GROUP }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "طابور الإرسال كل 8 ساعات",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = "يعمل محرك WorkManager في الخلفية كل 8 ساعات لإرسال الرسائل المجدولة",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(12.dp))

        val spinTransition = rememberInfiniteTransition(label = "auto_spin")
        val spinAngle by spinTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "spin_angle",
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(28.dp)
                                .then(if (activeChats.isNotEmpty()) Modifier.rotate(spinAngle) else Modifier),
                        )
                        Column {
                            AnimatedContent(
                                targetState = activeChats.size,
                                transitionSpec = {
                                    (slideInVertically { -it } + fadeIn()).togetherWith(fadeOut())
                                },
                                label = "active_count_anim",
                            ) { count ->
                                Text(
                                    text = "$count محادثة مفعّلة",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Text(
                                text = "$peopleCount أشخاص • $groupCount قروبات",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                    Button(
                        onClick = onRunAllPulsesNow,
                        enabled = activeChats.isNotEmpty(),
                        modifier = Modifier.testTag("run_pulses_now_button"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تشغيل الآن")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showPauseAllDialog = true },
                        enabled = activeChats.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("إيقاف الكل")
                    }
                    OutlinedButton(
                        onClick = { onSetAllAutomation(true) },
                        enabled = activeChats.size != chats.size,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("تفعيل الكل")
                    }
                }
            }

            if (showPauseAllDialog) {
                AlertDialog(
                    onDismissRequest = { showPauseAllDialog = false },
                    title = { Text("إيقاف جميع الجدولة؟") },
                    text = { Text("سيتم إيقاف الإرسال التلقائي لكل المحادثات. يمكنك تفعيلها مجددًا من هنا.") },
                    confirmButton = {
                        Button(
                            onClick = {
                                showPauseAllDialog = false
                                onSetAllAutomation(false)
                            },
                        ) {
                            Text("إيقاف الكل")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showPauseAllDialog = false }) {
                            Text("إلغاء")
                        }
                    },
                )
            }
        }

        if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Spacer(modifier = Modifier.height(10.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = "اسمح بالإشعارات لتصلك تنبيهات الإرسال كل 8 ساعات.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.testTag("request_notif_permission_button"),
                    ) {
                        Text("سماح")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (chatsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(chatsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                if (activeChats.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "لا توجد محادثات مفعلة بعد",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "انتقل إلى تبويب المحادثات وفعّل مفتاح الـ 8 ساعات لأي شخص أو قروب.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(activeChats, key = { it.id }) { chat ->
                            ChatTargetCard(
                                chat = chat,
                                onClick = { onOpenChatDetail(chat) },
                                onToggleAuto8h = { enabled -> onToggleAuto8h(chat, enabled) },
                                onSendNow = { onSendNow(chat) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlatformsScreen(
    platformsState: UiState<List<PlatformConnection>>,
    isBusy: Boolean,
    onOpenWebLogin: (PlatformType) -> Unit,
    onConnectPlatform: (PlatformType, ConnectionMode, String, String, String) -> Unit,
    onEnableAllBridges: () -> Unit,
    onTogglePlatformActive: (PlatformConnection) -> Unit,
    onSetPrimaryPlatform: (String) -> Unit,
    onDeletePlatform: (String) -> Unit,
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    val listenerEnabled = remember(platformsState) {
        DmNotificationListenerService.isNotificationAccessEnabled(context)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_platform_button"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "إضافة حساب أو Webhook")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "حسابات المنصات",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "سجّل الدخول لحساب تيك توك وإنستغرام وسناب شات أو أضف Webhook",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(
                items = listOf(PlatformType.TIKTOK, PlatformType.INSTAGRAM, PlatformType.SNAPCHAT),
                key = { "login_${it.name}" },
            ) { plat ->
                val loggedIn = remember(platformsState, plat) {
                    CrossPlatformMessagingClient.hasActiveWebCookies(plat)
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PlatformBadge(platform = plat)
                                if (loggedIn) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "متصل",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "مسجّل الدخول",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (loggedIn) "افتح الرسائل لجلب المحادثات أو الإرسال" else "اضغط للدخول إلى حسابك في ${plat.displayName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = { onOpenWebLogin(plat) },
                            modifier = Modifier.testTag("login_portal_${plat.name.lowercase()}"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (loggedIn) "فتح" else "دخول")
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "جسر إشعارات أندرويد (DM Bridge)",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = if (listenerEnabled) {
                                        "نشط • يلتقط رسائل تيك توك وإنستغرام وسناب شات الواردة"
                                    } else {
                                        "غير مفعّل • فعّله لالتقاط إشعارات DM والرد السريع تلقائياً"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (listenerEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            IconButton(
                                onClick = { DmNotificationListenerService.openNotificationAccessSettings(context) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("platform_notif_settings_button"),
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = "إعدادات الإشعارات")
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedButton(
                            onClick = onEnableAllBridges,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enable_all_bridges_button"),
                        ) {
                            Text("تجهيز تيك توك وإنستغرام وسناب شات بضغطة واحدة")
                        }
                    }
                }
            }

            when (platformsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(
                            text = platformsState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
                is UiState.Success -> {
                    val platforms = platformsState.data
                    if (platforms.isNotEmpty()) {
                        item {
                            Text(
                                text = "الحسابات والربط المضاف (${platforms.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        items(platforms, key = { it.id }) { plat ->
                            Box(modifier = Modifier.animateItem()) {
                                PlatformCard(
                                    platform = plat,
                                    onOpenAccount = { onOpenWebLogin(plat.platformEnum()) },
                                    onSetPrimary = { onSetPrimaryPlatform(plat.id) },
                                    onToggleActive = { onTogglePlatformActive(plat) },
                                    onDelete = { onDeletePlatform(plat.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ConnectPlatformDialog(
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onConfirm = { type, mode, label, token, secondary ->
                showAddDialog = false
                onConnectPlatform(type, mode, label, token, secondary)
            },
        )
    }
}

@Composable
private fun PlatformCard(
    platform: PlatformConnection,
    onOpenAccount: () -> Unit,
    onSetPrimary: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("platform_card_${platform.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlatformBadge(platform = platform.platformEnum())
                    Text(
                        text = platform.modeEnum().displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = platform.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${platform.connectedHandle.ifBlank { "متصل" }} • ${formatTimestamp(platform.lastSyncedAtEpochMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenAccount,
                        modifier = Modifier.testTag("open_platform_account_${platform.id}"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("فتح/تبديل")
                    }
                    OutlinedButton(
                        onClick = onSetPrimary,
                        enabled = !platform.isPrimary,
                        modifier = Modifier.testTag("set_primary_platform_${platform.id}"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(if (platform.isPrimary) "الحساب الرئيسي" else "تعيين رئيسي")
                    }
                }
            }
            Switch(
                checked = platform.active,
                onCheckedChange = { onToggleActive() },
                modifier = Modifier.testTag("platform_active_switch_${platform.id}"),
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("platform_delete_${platform.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "حذف المنصة",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun ConnectPlatformDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (PlatformType, ConnectionMode, String, String, String) -> Unit,
) {
    var platformType by remember { mutableStateOf(PlatformType.TIKTOK) }
    var connectionMode by remember { mutableStateOf(ConnectionMode.WEB_SESSION) }
    var label by remember { mutableStateOf("حساب تيك توك") }
    var credentialToken by remember { mutableStateOf("") }
    var secondaryConfig by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ربط منصة جديدة") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PlatformType.entries) { p ->
                        FilterChip(
                            selected = platformType == p,
                            onClick = {
                                platformType = p
                                label = "حساب ${p.displayName}"
                                connectionMode = if (p == PlatformType.WEBHOOK) {
                                    ConnectionMode.WEBHOOK_RELAY
                                } else {
                                    ConnectionMode.WEB_SESSION
                                }
                            },
                            label = { Text(p.displayName) },
                            modifier = Modifier.testTag("connect_plat_${p.name.lowercase()}"),
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val modes = when (platformType) {
                        PlatformType.WEBHOOK -> listOf(ConnectionMode.WEBHOOK_RELAY)
                        else -> ConnectionMode.entries
                    }
                    items(modes) { m ->
                        FilterChip(
                            selected = connectionMode == m,
                            onClick = { connectionMode = m },
                            label = { Text(m.displayName) },
                        )
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("اسم الحساب") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                when (connectionMode) {
                    ConnectionMode.WEB_SESSION -> {
                        Text(
                            text = "سيتم فتح صفحة تسجيل الدخول الرسمية لـ ${platformType.displayName} لتسجل دخولك بحسابك وتجلب محادثاتك وترسل منها مباشرة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ConnectionMode.DEVICE_NOTIFICATIONS -> {
                        Text(
                            text = "يلتقط جسر الإشعارات رسائل ${platformType.displayName} الواردة ويرسل تنبيهات مجدولة كل 8 ساعات.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ConnectionMode.WEBHOOK_RELAY, ConnectionMode.API_TOKEN -> {
                        OutlinedTextField(
                            value = credentialToken,
                            onValueChange = { credentialToken = it },
                            label = {
                                Text(
                                    if (connectionMode == ConnectionMode.WEBHOOK_RELAY) {
                                        "رابط Webhook (https://...)"
                                    } else {
                                        "رمز الوصول Access Token"
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("connect_token_input"),
                        )

                        OutlinedTextField(
                            value = secondaryConfig,
                            onValueChange = { secondaryConfig = it },
                            label = {
                                Text(
                                    when {
                                        connectionMode == ConnectionMode.WEBHOOK_RELAY -> "مفتاح Bearer (اختياري)"
                                        platformType == PlatformType.INSTAGRAM -> "IG Business ID (اختياري)"
                                        platformType == PlatformType.TIKTOK -> "TikTok Business ID"
                                        else -> "إعداد إضافي (اختياري)"
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(platformType, connectionMode, label, credentialToken, secondaryConfig)
                },
                enabled = !isBusy && label.isNotBlank() &&
                    (connectionMode == ConnectionMode.WEB_SESSION ||
                        connectionMode == ConnectionMode.DEVICE_NOTIFICATIONS ||
                        credentialToken.isNotBlank()),
                modifier = Modifier.testTag("connect_confirm_button"),
            ) {
                Text(if (connectionMode == ConnectionMode.WEB_SESSION) "فتح تسجيل الدخول" else "ربط")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
