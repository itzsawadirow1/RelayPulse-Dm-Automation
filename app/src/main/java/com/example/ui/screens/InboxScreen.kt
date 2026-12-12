package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppThemeMode
import com.example.model.ChatTarget
import com.example.model.ChatType
import com.example.model.PlatformConnection
import com.example.model.PlatformType
import com.example.model.UiState
import com.example.network.CrossPlatformMessagingClient
import com.example.ui.components.ChatTargetCard
import com.example.ui.components.ThemeQuickSwitchChip

enum class InboxFilter(val label: String) {
    ALL("الكل"),
    PEOPLE("أشخاص"),
    GROUPS("قروبات"),
    AUTO_8H("مفعل كل 8 ساعات"),
}

@Composable
private fun InboxMetric(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun InboxScreen(
    chatsState: UiState<List<ChatTarget>>,
    platformsState: UiState<List<PlatformConnection>>,
    isBusy: Boolean,
    themeMode: AppThemeMode,
    onCycleTheme: () -> Unit,
    onSyncPlatforms: () -> Unit,
    onOpenChatDetail: (ChatTarget) -> Unit,
    onToggleAuto8h: (ChatTarget, Boolean) -> Unit,
    onSendNow: (ChatTarget) -> Unit,
    onAddManualChat: (PlatformConnection, String, String, ChatType, String, String, Boolean) -> Unit,
    onOpenWebLogin: (PlatformType) -> Unit,
    onGoToPlatforms: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(InboxFilter.ALL) }
    var selectedPlatformFilter by remember { mutableStateOf<PlatformType?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val platforms = (platformsState as? UiState.Success)?.data ?: emptyList()
    val tiktokConnected = remember(platformsState) {
        CrossPlatformMessagingClient.hasActiveWebCookies(PlatformType.TIKTOK)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (platforms.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_chat_button"),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة شخص أو قروب")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "صندوق الرسائل (DM & قروبات)",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "علّم على أي شخص أو قروب ليتم إرسال رسالتك كل 8 ساعات",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ThemeQuickSwitchChip(
                        currentMode = themeMode,
                        onCycleTheme = onCycleTheme,
                    )
                    IconButton(
                        onClick = onSyncPlatforms,
                        enabled = !isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sync_platforms_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "مزامنة المنصات",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val successChats = (chatsState as? UiState.Success)?.data.orEmpty()
            val activeCount = successChats.count { it.autoSendEnabled }
            val platformCount = successChats.map { it.platformType }.distinct().size
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InboxMetric(
                        modifier = Modifier.weight(1f),
                        value = successChats.size.toString(),
                        label = "محادثة",
                    )
                    InboxMetric(
                        modifier = Modifier.weight(1f),
                        value = activeCount.toString(),
                        label = "مجدولة",
                    )
                    InboxMetric(
                        modifier = Modifier.weight(1f),
                        value = platformCount.toString(),
                        label = "منصة",
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick login bar for TikTok, Instagram, Snapchat
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    OutlinedButton(
                        onClick = { onOpenWebLogin(PlatformType.TIKTOK) },
                        modifier = Modifier.testTag("quick_login_tiktok"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (tiktokConnected) "تيك توك (متصل)" else "دخول تيك توك")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { onOpenWebLogin(PlatformType.INSTAGRAM) },
                        modifier = Modifier.testTag("quick_login_instagram"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("دخول إنستغرام")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { onOpenWebLogin(PlatformType.SNAPCHAT) },
                        modifier = Modifier.testTag("quick_login_snapchat"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("دخول سناب شات")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inbox_search_input"),
                placeholder = { Text("ابحث عن شخص أو قروب أو رسالة...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(InboxFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                    )
                }
                items(listOf(PlatformType.TIKTOK, PlatformType.INSTAGRAM, PlatformType.SNAPCHAT)) { plat ->
                    FilterChip(
                        selected = selectedPlatformFilter == plat,
                        onClick = {
                            selectedPlatformFilter = if (selectedPlatformFilter == plat) null else plat
                        },
                        label = { Text(plat.displayName) },
                        modifier = Modifier.testTag("platform_filter_${plat.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedContent(
                targetState = chatsState,
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.96f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                        .togetherWith(fadeOut())
                },
                label = "inbox_state_anim",
            ) { state ->
                when (state) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                    is UiState.Success -> {
                        val filtered = state.data.filter { chat ->
                            val matchesFilter = when (selectedFilter) {
                                InboxFilter.ALL -> true
                                InboxFilter.PEOPLE -> chat.chatTypeEnum() == ChatType.PERSON
                                InboxFilter.GROUPS -> chat.chatTypeEnum() == ChatType.GROUP
                                InboxFilter.AUTO_8H -> chat.autoSendEnabled
                            }
                            val matchesPlatform = selectedPlatformFilter == null ||
                                chat.platformEnum() == selectedPlatformFilter
                            val q = searchQuery.trim()
                            val matchesQuery = q.isEmpty() ||
                                chat.title.contains(q, ignoreCase = true) ||
                                chat.handleOrSubtitle.contains(q, ignoreCase = true) ||
                                chat.lastMessagePreview.contains(q, ignoreCase = true)
                            matchesFilter && matchesPlatform && matchesQuery
                        }

                        if (filtered.isEmpty()) {
                            EmptyInboxState(
                                hasPlatforms = platforms.isNotEmpty(),
                                onLoginTikTok = { onOpenWebLogin(PlatformType.TIKTOK) },
                                onAddManual = { showAddDialog = true },
                                onGoToPlatforms = onGoToPlatforms,
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(filtered, key = { it.id }) { chat ->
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
    }

    if (showAddDialog && platforms.isNotEmpty()) {
        AddChatTargetDialog(
            platforms = platforms,
            onDismiss = { showAddDialog = false },
            onConfirm = { plat, extId, title, type, handle, template, auto8h ->
                showAddDialog = false
                onAddManualChat(plat, extId, title, type, handle, template, auto8h)
            },
        )
    }
}

@Composable
private fun EmptyInboxState(
    hasPlatforms: Boolean,
    onLoginTikTok: () -> Unit,
    onAddManual: () -> Unit,
    onGoToPlatforms: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_inbox_1796951884124),
            contentDescription = "صندوق رسائل فارغ",
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(155.dp)
                .clip(MaterialTheme.shapes.large),
            contentScale = ContentScale.Crop,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (hasPlatforms) "لا توجد محادثات بعد" else "سجّل الدخول لحسابك في المنصات",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "اضغط (دخول تيك توك) لتسجيل الدخول إلى حسابك وجلب محادثات DM والقروبات مباشرة، أو أضف أي شخص/قروب يدوياً.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onLoginTikTok,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("empty_login_tiktok_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("الدخول لحساب تيك توك وجلب الرسائل")
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (hasPlatforms) {
            OutlinedButton(
                onClick = onAddManual,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_add_target_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("إضافة شخص أو قروب يدوياً")
            }
        } else {
            OutlinedButton(
                onClick = onGoToPlatforms,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("إعداد المنصات وروابط Webhook")
            }
        }
    }
}

@Composable
private fun AddChatTargetDialog(
    platforms: List<PlatformConnection>,
    onDismiss: () -> Unit,
    onConfirm: (PlatformConnection, String, String, ChatType, String, String, Boolean) -> Unit,
) {
    var selectedPlatform by remember { mutableStateOf(platforms.first()) }
    var chatType by remember { mutableStateOf(ChatType.PERSON) }
    var title by remember { mutableStateOf("") }
    var externalId by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var template by remember { mutableStateOf("مرحباً {name}، رسالة متابعة كل 8 ساعات!") }
    var enableAuto8h by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة شخص أو قروب") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(platforms) { plat ->
                        FilterChip(
                            selected = selectedPlatform.id == plat.id,
                            onClick = { selectedPlatform = plat },
                            label = { Text("${plat.platformEnum().displayName}: ${plat.label.take(14)}") },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChatType.entries.forEach { t ->
                        FilterChip(
                            selected = chatType == t,
                            onClick = { chatType = t },
                            label = { Text(t.displayName) },
                            modifier = Modifier.testTag("dialog_type_${t.name.lowercase()}"),
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (chatType == ChatType.GROUP) "اسم القروب (كما يظهر في المحادثة)" else "اسم الشخص (كما يظهر في المحادثة)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_chat_title_input"),
                )
                OutlinedTextField(
                    value = externalId,
                    onValueChange = { externalId = it },
                    label = { Text("اسم المستخدم @username أو المعرّف") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_chat_id_input"),
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("وصف مختصر (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = template,
                    onValueChange = { template = it },
                    label = { Text("الرسالة التلقائية كل 8 ساعات") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_chat_template_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("تفعيل الإرسال كل 8 ساعات", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = enableAuto8h,
                        onCheckedChange = { enableAuto8h = it },
                        modifier = Modifier.testTag("dialog_auto_switch"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && externalId.isNotBlank()) {
                        onConfirm(selectedPlatform, externalId, title, chatType, handle, template, enableAuto8h)
                    }
                },
                enabled = title.isNotBlank() && externalId.isNotBlank(),
                modifier = Modifier.testTag("dialog_confirm_add_chat"),
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
