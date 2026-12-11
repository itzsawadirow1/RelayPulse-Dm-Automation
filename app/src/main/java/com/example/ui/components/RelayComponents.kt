package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppThemeMode
import com.example.model.ChatTarget
import com.example.model.ChatType
import com.example.model.PlatformType
import com.example.model.SentStatus
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyberBg
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.ElectricMint
import com.example.ui.theme.InstagramRose
import com.example.ui.theme.LightBg
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LightSecondary
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SnapchatYellow
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.WebhookViolet
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun platformAccent(platform: PlatformType): Color = when (platform) {
    PlatformType.INSTAGRAM -> InstagramRose
    PlatformType.TIKTOK -> TikTokCyan
    PlatformType.SNAPCHAT -> SnapchatYellow
    PlatformType.WEBHOOK -> WebhookViolet
}

fun platformIcon(platform: PlatformType): ImageVector = when (platform) {
    PlatformType.INSTAGRAM -> Icons.Rounded.CameraAlt
    PlatformType.TIKTOK -> Icons.Rounded.MusicNote
    PlatformType.SNAPCHAT -> Icons.Rounded.AutoAwesome
    PlatformType.WEBHOOK -> Icons.Rounded.Link
}

fun themeModeIcon(mode: AppThemeMode): ImageVector = when (mode) {
    AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
    AppThemeMode.LIGHT -> Icons.Rounded.LightMode
    AppThemeMode.DARK -> Icons.Rounded.DarkMode
    AppThemeMode.CYBER_NEON -> Icons.Rounded.Flare
}

@Composable
fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun ThemeQuickSwitchChip(
    currentMode: AppThemeMode,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "theme_chip_scale",
    )
    val rotation by animateFloatAsState(
        targetValue = when (currentMode) {
            AppThemeMode.SYSTEM -> 0f
            AppThemeMode.LIGHT -> 90f
            AppThemeMode.DARK -> 180f
            AppThemeMode.CYBER_NEON -> 270f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "theme_icon_rot",
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onCycleTheme,
            )
            .testTag("quick_theme_switch_button"),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = themeModeIcon(currentMode),
                contentDescription = "تبديل المظهر",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(17.dp)
                    .rotate(rotation),
            )
            Text(
                text = currentMode.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ThemeSelectorGrid(
    currentMode: AppThemeMode,
    onSelectMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ThemeOptionTile(
                mode = AppThemeMode.SYSTEM,
                selected = currentMode == AppThemeMode.SYSTEM,
                swatchColors = listOf(LightBg, MidnightBg, SkyCyan),
                onClick = { onSelectMode(AppThemeMode.SYSTEM) },
                modifier = Modifier.weight(1f),
            )
            ThemeOptionTile(
                mode = AppThemeMode.LIGHT,
                selected = currentMode == AppThemeMode.LIGHT,
                swatchColors = listOf(LightBg, LightPrimary, LightSecondary),
                onClick = { onSelectMode(AppThemeMode.LIGHT) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ThemeOptionTile(
                mode = AppThemeMode.DARK,
                selected = currentMode == AppThemeMode.DARK,
                swatchColors = listOf(MidnightBg, ElectricMint, SkyCyan),
                onClick = { onSelectMode(AppThemeMode.DARK) },
                modifier = Modifier.weight(1f),
            )
            ThemeOptionTile(
                mode = AppThemeMode.CYBER_NEON,
                selected = currentMode == AppThemeMode.CYBER_NEON,
                swatchColors = listOf(CyberBg, CyberMagenta, CyberCyan),
                onClick = { onSelectMode(AppThemeMode.CYBER_NEON) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ThemeOptionTile(
    mode: AppThemeMode,
    selected: Boolean,
    swatchColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else if (selected) 1.02f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "tile_scale_${mode.name}",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tile_border_width",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        animationSpec = tween(300),
        label = "tile_border_color",
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(300),
        label = "tile_bg_color",
    )

    Card(
        modifier = modifier
            .scale(scale)
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .testTag("theme_option_${mode.name.lowercase()}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = themeModeIcon(mode),
                    contentDescription = mode.displayName,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    swatchColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(c)
                        )
                    }
                }
            }
            Text(
                text = mode.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = mode.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PlatformBadge(
    platform: PlatformType,
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkSurface()
    val accent = platformAccent(platform)
    val contentColor = when (platform) {
        PlatformType.SNAPCHAT -> Color(0xFF1F1B00)
        PlatformType.TIKTOK -> if (isDark) accent else Color(0xFF007975)
        PlatformType.INSTAGRAM -> if (isDark) Color(0xFFFF6B9D) else Color(0xFFB81D55)
        PlatformType.WEBHOOK -> if (isDark) accent else Color(0xFF5B21B6)
    }
    val containerColor = when (platform) {
        PlatformType.SNAPCHAT -> accent.copy(alpha = 0.92f)
        else -> contentColor.copy(alpha = if (isDark) 0.16f else 0.12f)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = platformIcon(platform),
                contentDescription = platform.displayName,
                tint = contentColor,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = platform.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ChatTypeChip(
    chatType: ChatType,
    modifier: Modifier = Modifier,
) {
    val tint = if (chatType == ChatType.GROUP) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.14f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (chatType == ChatType.GROUP) Icons.Rounded.Groups else Icons.Rounded.Person,
                contentDescription = chatType.displayName,
                tint = tint,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = chatType.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun CountdownPill(
    nextSendEpochMs: Long,
    autoSendEnabled: Boolean,
    intervalHours: Long,
    modifier: Modifier = Modifier,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(autoSendEnabled, nextSendEpochMs) {
        if (!autoSendEnabled) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "countdown_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "beacon_scale",
    )

    val text = if (!autoSendEnabled) {
        "متوقف • ${intervalHours}س"
    } else if (nextSendEpochMs <= 0L || nextSendEpochMs <= nowMs) {
        "حان الموعد (${intervalHours}س)"
    } else {
        val remSec = ((nextSendEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
        val h = remSec / 3600L
        val m = (remSec % 3600L) / 60L
        val s = remSec % 60L
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    val isDark = isDarkSurface()
    val activeFg = if (isDark) MaterialTheme.colorScheme.primary else Color(0xFF047857)
    val bg = if (autoSendEnabled) activeFg.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (autoSendEnabled) activeFg else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (autoSendEnabled) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(fg),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "مؤقت الإرسال",
                    tint = fg,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun StatusIconPill(status: SentStatus) {
    val isDark = isDarkSurface()
    val (icon, tint) = when (status) {
        SentStatus.SENT -> Icons.Rounded.CheckCircle to (if (isDark) ElectricMint else Color(0xFF047857))
        SentStatus.REMINDER -> Icons.Rounded.NotificationsActive to (if (isDark) AmberPulse else Color(0xFFB45309))
        SentStatus.FAILED -> Icons.Rounded.ErrorOutline to (if (isDark) CoralError else MaterialTheme.colorScheme.error)
        SentStatus.NEVER -> Icons.Rounded.Schedule to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = status.displayName,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = status.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

@Composable
fun ChatTargetCard(
    chat: ChatTarget,
    onClick: () -> Unit,
    onToggleAuto8h: (Boolean) -> Unit,
    onSendNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val platform = chat.platformEnum()
    val accent = platformAccent(platform)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "chat_card_scale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (chat.autoSendEnabled) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        },
        animationSpec = tween(350),
        label = "card_border"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (chat.autoSendEnabled) 1.75.dp else 1.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_border_width",
    )

    val activePulse = rememberInfiniteTransition(label = "avatar_glow")
    val haloScale by activePulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "halo_scale",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(cardScale)
            .testTag("chat_card_${chat.id}")
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val initials = chat.title
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercaseChar().toString() }
                    .ifBlank { platform.shortTag }

                val isDark = isDarkSurface()
                val avatarBg = when (platform) {
                    PlatformType.TIKTOK -> (if (isDark) accent else Color(0xFF007975)).copy(alpha = 0.18f)
                    PlatformType.SNAPCHAT -> accent.copy(alpha = 0.85f)
                    else -> accent.copy(alpha = 0.18f)
                }
                val avatarFg = when (platform) {
                    PlatformType.SNAPCHAT -> Color(0xFF1F1B00)
                    PlatformType.TIKTOK -> if (isDark) accent else Color(0xFF007975)
                    else -> accent
                }

                Box(contentAlignment = Alignment.Center) {
                    if (chat.autoSendEnabled) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .scale(haloScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                            Color.Transparent,
                                        )
                                    )
                                ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(avatarBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleMedium,
                            color = avatarFg,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (chat.handleOrSubtitle.isNotBlank()) {
                        Text(
                            text = chat.handleOrSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onSendNow,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_send_now_${chat.id}"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال الآن",
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }

                Switch(
                    checked = chat.autoSendEnabled,
                    onCheckedChange = onToggleAuto8h,
                    modifier = Modifier.testTag("chat_auto_toggle_${chat.id}"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PlatformBadge(platform = platform)
                ChatTypeChip(chatType = chat.chatTypeEnum())
                CountdownPill(
                    nextSendEpochMs = chat.nextSendEpochMs,
                    autoSendEnabled = chat.autoSendEnabled,
                    intervalHours = chat.intervalHours,
                )
            }

            AnimatedVisibility(
                visible = chat.lastMessagePreview.isNotBlank() || chat.autoSendEnabled,
                enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (chat.autoSendEnabled && chat.messageTemplate.isNotBlank()) {
                            "تلقائي (كل ${chat.intervalHours}س): ${chat.messageTemplate}"
                        } else {
                            chat.lastMessagePreview
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            AnimatedVisibility(
                visible = chat.totalSentCount > 0 || chat.lastSentStatus != SentStatus.NEVER.name,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusIconPill(status = chat.sentStatusEnum())
                        Text(
                            text = "تم إرسال ${chat.totalSentCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

fun formatTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "لم يرسل بعد"
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(epochMs))
}
