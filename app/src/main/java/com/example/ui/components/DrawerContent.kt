package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.PermDeviceInformation
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLang
import com.example.data.AppLanguageManager
import com.example.data.LinkGuard
import com.example.data.MusicPlayerEngine
import com.example.data.NumberApiProvider
import com.example.data.ProxyRuntimeState
import com.example.service.PermissionStatusHelper
import com.example.viewmodel.MainUiState
import java.util.Locale

// Neon-Glass Dark Bento Palette (matches reference mockup, zero heavy blur for lag-free scrolling)
private val NeonDeepBg = Color(0xFF040814)
private val NeonMidBg = Color(0xFF071024)
private val NeonTileBg = Color(0xFF0C152B)
private val NeonTileBorder = Color(0xFF1F3358)
private val NeonCyan = Color(0xFF22D3EE)
private val NeonBlue = Color(0xFF3B82F6)
private val NeonPurple = Color(0xFFA855F7)
private val NeonPink = Color(0xFFEC4899)
private val NeonEmerald = Color(0xFF10B981)
private val NeonAmber = Color(0xFFF59E0B)
private val NeonOrange = Color(0xFFF97316)
private val NeonRose = Color(0xFFF43F5E)

@Composable
fun RcDrawerContent(
    state: MainUiState,
    proxyState: ProxyRuntimeState,
    onSetApiKey: () -> Unit,
    onSelectApiProvider: (NumberApiProvider) -> Unit = {},
    onOpenSpeed: () -> Unit,
    onToggleCheck: () -> Unit,
    onSelectCheckConcurrency: (Int) -> Unit = {},
    onOpenTelegram: () -> Unit,
    onOpenLoginCookie: () -> Unit,
    onOpenProxySettings: () -> Unit,
    onToggleProxy: () -> Unit,
    onSelectSheetMode: (Int) -> Unit,
    onOpenNamesManager: () -> Unit,
    onOpenOtpHistory: () -> Unit,
    onClearSheet: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onToggleAutoLanguage: () -> Unit = {},
    onOpenUserAgent: () -> Unit,
    onRotateDeviceId: () -> Unit = {},
    onChangeDeviceModel: () -> Unit = {},
    onChangeDeviceId: () -> Unit = {},
    onToggleRealDevice: (Boolean) -> Unit = {},
    onSelectCookieMode: (String) -> Unit = {},
    onUploadPpFolder: () -> Unit = {},
    onToggleCustomPpMode: (Boolean) -> Unit = {},
    onSelectAutoCreateGender: (String) -> Unit = {},
    onSelectAutoCreatePlatform: (String) -> Unit = {},
    onToggleTheme: () -> Unit = {},
    onRequestTempMail: () -> Unit = {},
    onCopyTempMail: () -> Unit = {},
    onToggleAutoPage: () -> Unit = {},
    onToggleBubbleGen: (Boolean) -> Unit = {},
    onToggleBubbleSheet: (Boolean) -> Unit = {},
    onToggleBubbleAutoLite: (Boolean) -> Unit = {},
    onToggleBubbleProxy: (Boolean) -> Unit = {},
    onToggleBubbleMaster: (Boolean) -> Unit = {},
    onOpenPermissionManager: () -> Unit = {},
    onOpenWallet: () -> Unit = {},
    onPickMusicFiles: () -> Unit = {},
    onOpenMusicPlayer: () -> Unit = {},
    onOpenLeaderboard: () -> Unit = {},
    onOpenSupportTicket: () -> Unit = {},
    onOpenTutorialVideo: () -> Unit = {},
    onOpenNewsChannel: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permSnapshot by remember { mutableStateOf(PermissionStatusHelper.snapshot(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permSnapshot = PermissionStatusHelper.snapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val speedLabel = if (state.speedMultiplier % 1f == 0f) {
        "${state.speedMultiplier.toInt()}x"
    } else {
        "${state.speedMultiplier}x"
    }
    val appLang by AppLanguageManager.language.collectAsStateWithLifecycle()
    val s = remember(appLang) { AppLanguageManager.strings(appLang) }
    val displayAgentName = state.agentName.trim().ifBlank { s.noAgentAssigned }
    val cleanTgHandle = state.agentTelegramUsername.trim().removePrefix("@")

    ModalDrawerSheet(
        drawerContainerColor = NeonDeepBg,
        modifier = Modifier.width(332.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF040A1A),
                            NeonMidBg,
                            Color(0xFF09081E),
                            NeonDeepBg
                        )
                    )
                )
                .verticalScroll(rememberScrollState())
                .let { if (LocalInFloatingOverlay.current) it else it.statusBarsPadding().navigationBarsPadding() }
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 0. TOP MUSIC PLAYER
            DrawerMusicSlot(
                onPickMusicFiles = onPickMusicFiles,
                onOpenMusicPlayer = onOpenMusicPlayer
            )

            // 1. HERO AGENT CARD (Large clear Agent name + clickable Telegram link + UTC+0; no proxy toggle)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0E254D),
                                Color(0xFF191D4D),
                                Color(0xFF0A3454)
                            )
                        )
                    )
                    .border(
                        width = 1.6.dp,
                        brush = Brush.linearGradient(
                            listOf(NeonCyan, NeonAmber.copy(alpha = 0.85f), NeonPurple)
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 13.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(NeonAmber.copy(alpha = 0.38f), NeonOrange.copy(alpha = 0.24f))
                                    )
                                )
                                .border(1.4.dp, NeonAmber, RoundedCornerShape(15.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = displayAgentName,
                                tint = Color(0xFFFCD34D),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = s.agentLabel,
                                color = Color(0xFFFCD34D),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.4.sp
                            )
                            Text(
                                text = displayAgentName,
                                color = Color.White,
                                fontSize = 22.sp,
                                lineHeight = 25.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.3.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("menu_agent_name_badge")
                            )
                        }
                    }

                    // Clickable Agent Telegram Link Pill (when handle or channel exists)
                    val tgUrl = when {
                        cleanTgHandle.isNotBlank() -> "https://t.me/$cleanTgHandle"
                        state.telegramChannelUrl.isNotBlank() -> state.telegramChannelUrl
                        else -> ""
                    }
                    if (tgUrl.isNotBlank()) {
                        Surface(
                            color = Color(0xFF0A4A73).copy(alpha = 0.72f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (cleanTgHandle.isNotBlank()) {
                                        LinkGuard.openChannelUrl(context, tgUrl)
                                    } else {
                                        onOpenTelegram()
                                    }
                                }
                                .testTag("menu_agent_telegram_link")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = s.telegramLabel,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (cleanTgHandle.isNotBlank()) "@$cleanTgHandle" else s.joinSupportChannel,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                NeonStatusChip(text = "TG", accent = NeonCyan)
                            }
                        }
                    }

                    // Status Chips Row (no proxy toggle in top hero card)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val anyKeyConfigured = state.configuredProviders().any { it.apiKey.isNotBlank() }
                        NeonStatusChip(
                            text = if (state.isAgentLocked) s.statusLocked else if (anyKeyConfigured) s.statusReady else s.statusNoKey,
                            accent = if (anyKeyConfigured) NeonEmerald else Color(0xFFF87171)
                        )
                        NeonStatusChip(
                            text = "S#${state.sheetModeType}",
                            accent = NeonCyan
                        )
                        NeonStatusChip(
                            text = s.utcLabel,
                            accent = NeonAmber
                        )
                    }
                }
            }

            // 1A. APP LANGUAGE SWITCHER (English default | Hindi | Urdu | Bangla)
            NeonSectionLabel(title = s.appLanguage.uppercase(), color = NeonCyan)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppLang.entries.chunked(2).forEach { rowLangs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowLangs.forEach { langOption ->
                            val isSelected = appLang == langOption
                            Surface(
                                color = if (isSelected) Color(0xFF0C4A6E) else NeonTileBg,
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.4.dp else 1.dp,
                                    color = if (isSelected) NeonCyan else NeonTileBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable { AppLanguageManager.setLanguage(context, langOption) }
                                    .testTag("menu_app_lang_${langOption.code}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = langOption.nativeLabel,
                                        color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1B. WALLET CARD (Neon Green Glow when agent-locked & enabled)
            if (state.isAgentLocked && state.withdrawEnabled) {
                val hasWalletSession = state.walletUserUid.isNotBlank()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            Brush.horizontalGradient(
                                if (hasWalletSession) listOf(Color(0xFF064E3B), Color(0xFF06342A))
                                else listOf(Color(0xFF452408), Color(0xFF1C1808))
                            )
                        )
                        .border(
                            1.3.dp,
                            Brush.horizontalGradient(
                                if (hasWalletSession) listOf(Color(0xFF34D399), NeonCyan)
                                else listOf(NeonAmber, NeonOrange)
                            ),
                            RoundedCornerShape(15.dp)
                        )
                        .clickable(onClick = onOpenWallet)
                        .testTag("menu_wallet_withdraw")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = "User Wallet & Withdraw",
                            tint = if (hasWalletSession) Color(0xFF34D399) else NeonAmber,
                            modifier = Modifier.size(21.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasWalletSession) "Wallet • ${state.walletUserName}" else "Wallet & Withdraw",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasWalletSession) {
                                    "Earned: ৳ ${String.format(Locale.US, "%.2f", state.walletTotalEarned)} • OTPs: ${state.walletTotalOtps}"
                                } else {
                                    "আয় দেখতে ও উইথড্র করতে লগইন করুন"
                                },
                                color = Color(0xFFD1FAE5),
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = if (hasWalletSession) NeonEmerald else NeonAmber,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (hasWalletSession) "৳ ${String.format(Locale.US, "%.2f", state.walletBalance)}" else "LOGIN",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 2. COMPACT TEMP MAIL ROW (sleek single bar)
            NeonSectionLabel(title = s.tempMailSection, color = NeonCyan)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF07213E), Color(0xFF0C1833))
                        )
                    )
                    .border(
                        1.1.dp,
                        Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.8f), NeonBlue.copy(alpha = 0.6f))),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("menu_mail_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(NeonCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isTempMailBusy) {
                            CircularProgressIndicator(
                                color = NeonCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Email,
                                contentDescription = "Temp Mail",
                                tint = NeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.tempMailAddress.ifBlank { "Tap New for mail" },
                            color = if (state.tempMailAddress.isNotBlank()) Color.White else Color(0xFF94A3B8),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = if (state.tempMailAddress.isNotBlank()) FontFamily.Monospace else FontFamily.Default,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                state.tempMailLastOtp.isNotBlank() -> "OTP: ${state.tempMailLastOtp}"
                                state.tempMailStatus.isNotBlank() -> state.tempMailStatus
                                else -> "tempmail.plus"
                            },
                            color = if (state.tempMailLastOtp.isNotBlank()) NeonEmerald else Color(0xFF7DD3FC),
                            fontSize = 9.sp,
                            fontWeight = if (state.tempMailLastOtp.isNotBlank()) FontWeight.ExtraBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = Color(0xFF0284C7),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(enabled = !state.isTempMailBusy, onClick = onRequestTempMail)
                            .testTag("menu_mail_request")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "New Mail",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "New",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        color = if (state.tempMailAddress.isNotBlank()) Color(0xFF065F46) else Color(0xFF1A2540),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(
                            1.dp,
                            if (state.tempMailAddress.isNotBlank()) NeonEmerald else NeonTileBorder
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(enabled = state.tempMailAddress.isNotBlank(), onClick = onCopyTempMail)
                            .testTag("menu_mail_copy")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy Mail",
                                tint = if (state.tempMailAddress.isNotBlank()) Color(0xFFA7F3D0) else Color(0xFF64748B),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Copy",
                                color = if (state.tempMailAddress.isNotBlank()) Color(0xFFA7F3D0) else Color(0xFF64748B),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 3. AUTOMATION
            NeonSectionLabel(title = s.automationSection, color = NeonEmerald)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NeonBentoTile(
                    title = "Check ${state.checkConcurrency}x",
                    badgeText = if (state.isCheckEnabled) "ON" else "OFF",
                    icon = Icons.Filled.Shield,
                    accentColor = NeonEmerald,
                    isActive = state.isCheckEnabled,
                    testTag = "menu_check_toggle",
                    onClick = onToggleCheck,
                    modifier = Modifier.weight(1f)
                )
                NeonBentoTile(
                    title = s.autoPage,
                    badgeText = if (state.isAutoPageFlowActive) "RUN" else "CREATE",
                    icon = Icons.Filled.AutoAwesome,
                    accentColor = NeonPurple,
                    isActive = state.isAutoPageFlowActive,
                    testTag = "menu_auto_page",
                    onClick = onToggleAutoPage,
                    modifier = Modifier.weight(1f)
                )
            }

            // Concurrency Slots 1x | 2x | 3x
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Slots",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, end = 2.dp)
                )
                listOf(1, 2, 3).forEach { count ->
                    val selected = state.isCheckEnabled && state.checkConcurrency == count
                    Surface(
                        color = if (selected) Color(0xFF064E3B) else NeonTileBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = if (selected) 1.4.dp else 1.dp,
                            brush = if (selected) {
                                Brush.horizontalGradient(listOf(NeonEmerald, NeonCyan))
                            } else {
                                Brush.horizontalGradient(listOf(NeonTileBorder, NeonTileBorder))
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectCheckConcurrency(count) }
                            .testTag("menu_check_${count}x")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${count}x",
                                color = if (selected) Color(0xFF6EE7B7) else Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // Proxy Settings wide neon-purple card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (proxyState.isConnected) listOf(Color(0xFF063A2E), Color(0xFF0A1D36))
                            else listOf(Color(0xFF1A143A), Color(0xFF0E1630))
                        )
                    )
                    .border(
                        1.2.dp,
                        Brush.horizontalGradient(
                            if (proxyState.isConnected) listOf(NeonEmerald, NeonCyan)
                            else listOf(NeonPurple, NeonBlue)
                        ),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable(onClick = onOpenProxySettings)
                    .testTag("menu_proxy_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VpnLock,
                        contentDescription = "Proxy Settings",
                        tint = if (proxyState.isConnected) NeonEmerald else NeonPurple,
                        modifier = Modifier.size(19.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (proxyState.autoConnectProxyEnabled) "Proxy • Auto CN ON" else "Proxy Settings",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (proxyState.isConnected && proxyState.exitIp.isNotEmpty()) {
                                "${proxyState.exitIp} • Anti-Leak Active"
                            } else {
                                "Manage proxy & country routing"
                            },
                            color = if (proxyState.isConnected) Color(0xFF6EE7B7) else Color(0xFFC4B5FD),
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    NeonStatusChip(
                        text = if (proxyState.isConnected) "ACTIVE" else "CONFIG",
                        accent = if (proxyState.isConnected) NeonEmerald else NeonPurple
                    )
                }
            }

            // Quick controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NeonBentoTile(
                    title = "Login CC",
                    badgeText = "COOKIE",
                    icon = Icons.Filled.VpnKey,
                    accentColor = NeonPurple,
                    isActive = true,
                    testTag = "menu_login_cc",
                    onClick = onOpenLoginCookie,
                    modifier = Modifier.weight(1f)
                )
                NeonBentoTile(
                    title = "Speed",
                    badgeText = speedLabel,
                    icon = Icons.Filled.Speed,
                    accentColor = NeonOrange,
                    isActive = true,
                    testTag = "menu_speed_settings",
                    onClick = onOpenSpeed,
                    modifier = Modifier.weight(1f)
                )
                NeonBentoTile(
                    title = "UA",
                    badgeText = if (state.currentUserAgent.isNotEmpty()) "CUST" else "AUTO",
                    icon = Icons.Filled.Public,
                    accentColor = NeonCyan,
                    isActive = state.currentUserAgent.isNotEmpty(),
                    testTag = "menu_user_agent",
                    onClick = onOpenUserAgent,
                    modifier = Modifier.weight(1f)
                )
            }

            // 4. DEVICE & IDENTITY
            NeonSectionLabel(title = s.deviceIdentitySection, color = NeonAmber)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NeonBentoTile(
                    title = "RealPhone",
                    badgeText = if (state.useRealDeviceIdentity) "ON" else "OFF",
                    icon = Icons.Filled.Smartphone,
                    accentColor = NeonEmerald,
                    isActive = state.useRealDeviceIdentity,
                    testTag = "menu_real_device_switch_row",
                    badgeTestTag = "menu_real_device_switch",
                    onClick = { onToggleRealDevice(!state.useRealDeviceIdentity) },
                    modifier = Modifier.weight(1f)
                )
                NeonBentoTile(
                    title = "Device",
                    badgeText = if (state.useRealDeviceIdentity) "REAL" else "SWAP",
                    icon = Icons.Filled.PhoneAndroid,
                    accentColor = NeonBlue,
                    isActive = true,
                    testTag = "menu_change_device",
                    onClick = onChangeDeviceModel,
                    modifier = Modifier.weight(1f)
                )
                NeonBentoTile(
                    title = "Dev ID",
                    badgeText = state.currentDeviceId.take(4).ifEmpty { "NEW" },
                    icon = Icons.Filled.PermDeviceInformation,
                    accentColor = NeonAmber,
                    isActive = true,
                    testTag = "menu_change_device_id",
                    onClick = onChangeDeviceId,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NeonBentoTile(
                    title = "Auto lg",
                    badgeText = if (state.isAutoLanguageEnabled) "ON" else "OFF",
                    icon = Icons.Filled.Language,
                    accentColor = NeonCyan,
                    isActive = state.isAutoLanguageEnabled,
                    testTag = "menu_auto_lg_toggle",
                    onClick = onToggleAutoLanguage,
                    modifier = Modifier.weight(1f)
                )
                NeonBentoTile(
                    title = "Language",
                    badgeText = state.fbLocale,
                    icon = Icons.Filled.Language,
                    accentColor = NeonBlue,
                    isActive = !state.isAutoLanguageEnabled && state.fbLocale != "en_US",
                    testTag = "menu_fb_language",
                    onClick = onOpenLanguagePicker,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                NeonSegmentTile(
                    label = "Male",
                    icon = Icons.Filled.Male,
                    accentColor = NeonBlue,
                    isSelected = state.autoCreateGender != "female",
                    testTag = "menu_gender_male",
                    onClick = { onSelectAutoCreateGender("male") },
                    modifier = Modifier.weight(1f)
                )
                NeonSegmentTile(
                    label = "Female",
                    icon = Icons.Filled.Female,
                    accentColor = NeonPink,
                    isSelected = state.autoCreateGender == "female",
                    testTag = "menu_gender_female",
                    onClick = { onSelectAutoCreateGender("female") },
                    modifier = Modifier.weight(1f)
                )
                NeonSegmentTile(
                    label = "S-CK",
                    icon = Icons.Filled.Lock,
                    accentColor = NeonEmerald,
                    isSelected = state.cookieCaptureMode != "B",
                    testTag = "menu_cookie_mode_s",
                    onClick = { onSelectCookieMode("S") },
                    modifier = Modifier.weight(1f)
                )
                NeonSegmentTile(
                    label = "B-CK",
                    icon = Icons.Filled.Sync,
                    accentColor = NeonCyan,
                    isSelected = state.cookieCaptureMode == "B",
                    testTag = "menu_cookie_mode_b",
                    onClick = { onSelectCookieMode("B") },
                    modifier = Modifier.weight(1f)
                )
            }

            // 5. SHEET FORMAT (2-column grid with FULL readable labels)
            NeonSectionLabel(title = s.sheetFormatSection, color = NeonCyan)
            val formats = listOf(
                1 to "1. UID | Pass | Cookie",
                2 to "2. UID | Pass | 2FA",
                3 to "3. UID | Pass | Cookie | Mail",
                4 to "4. UID | Pass | Cookie | 2FA",
                5 to "5. UID | Pass | 2FA | Cookie",
                6 to "6. UID | Pass | 2FA | Mail"
            )
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                formats.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        rowItems.forEach { (mode, label) ->
                            FullSheetFormatChip(
                                title = label,
                                isSelected = state.sheetModeType == mode,
                                testTag = "menu_mode_$mode",
                                onClick = { onSelectSheetMode(mode) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 6. TOOLS & RESOURCES (+ Leaderboard, Support Ticket, Tutorial Video)
            NeonSectionLabel(title = s.toolsResourcesSection, color = NeonPurple)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    NeonBentoTile(
                        title = "Perms",
                        badgeText = "${permSnapshot.grantedCount}/${permSnapshot.totalCount}",
                        icon = Icons.Filled.Security,
                        accentColor = if (permSnapshot.allGranted) NeonEmerald else NeonAmber,
                        isActive = permSnapshot.allGranted,
                        testTag = "menu_permission_manager",
                        onClick = onOpenPermissionManager,
                        modifier = Modifier.weight(1f)
                    )
                    NeonBentoTile(
                        title = "Names",
                        badgeText = if (state.customNamesList.isNotBlank()) "LIST" else "AUTO",
                        icon = Icons.Filled.Edit,
                        accentColor = NeonOrange,
                        isActive = state.customNamesList.isNotBlank(),
                        testTag = "menu_custom_name",
                        onClick = onOpenNamesManager,
                        modifier = Modifier.weight(1f)
                    )
                    NeonBentoTile(
                        title = "OTP Log",
                        badgeText = "CSV",
                        icon = Icons.Filled.History,
                        accentColor = NeonPurple,
                        isActive = true,
                        testTag = "menu_history_otp",
                        onClick = onOpenOtpHistory,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    NeonBentoTile(
                        title = "Upload PP",
                        badgeText = if (state.customPpCount > 0) "${state.customPpCount}" else "DIR",
                        icon = Icons.Filled.FolderOpen,
                        accentColor = NeonOrange,
                        isActive = state.customPpCount > 0,
                        testTag = "menu_upload_pp",
                        onClick = onUploadPpFolder,
                        modifier = Modifier.weight(1f)
                    )
                    NeonBentoTile(
                        title = "PP Source",
                        badgeText = if (state.isCustomPpMode) "CUST" else "AUTO",
                        icon = Icons.Filled.PhotoLibrary,
                        accentColor = NeonCyan,
                        isActive = state.isCustomPpMode,
                        testTag = "menu_custom_pp_switch_row",
                        badgeTestTag = "menu_custom_pp_switch",
                        onClick = { onToggleCustomPpMode(!state.isCustomPpMode) },
                        modifier = Modifier.weight(1f)
                    )
                    if (!state.isAgentLocked) {
                        NeonBentoTile(
                            title = "API Keys",
                            badgeText = if (state.activeApiKey.isNotBlank()) "SET" else "ADD",
                            icon = Icons.Filled.Key,
                            accentColor = NeonBlue,
                            isActive = state.activeApiKey.isNotBlank(),
                            testTag = "menu_set_rc_api_key",
                            onClick = onSetApiKey,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        NeonBentoTile(
                            title = "Leaderboard",
                            badgeText = "TOP 5",
                            icon = Icons.Filled.EmojiEvents,
                            accentColor = NeonAmber,
                            isActive = true,
                            testTag = "menu_leaderboard",
                            onClick = onOpenLeaderboard,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Community tools row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (!state.isAgentLocked) {
                        NeonBentoTile(
                            title = "Leaderboard",
                            badgeText = "TOP 5",
                            icon = Icons.Filled.EmojiEvents,
                            accentColor = NeonAmber,
                            isActive = true,
                            testTag = "menu_leaderboard",
                            onClick = onOpenLeaderboard,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    NeonBentoTile(
                        title = "Support Ticket",
                        badgeText = if (state.myTickets.isNotEmpty()) "${state.myTickets.size}" else "HELP",
                        icon = Icons.Filled.SupportAgent,
                        accentColor = NeonRose,
                        isActive = true,
                        testTag = "menu_support_ticket",
                        onClick = onOpenSupportTicket,
                        modifier = Modifier.weight(1f)
                    )
                    NeonBentoTile(
                        title = "Tutorial Video",
                        badgeText = if (state.tutorialVideoUrl.isNotBlank()) "WATCH" else "SOON",
                        icon = Icons.Filled.PlayCircle,
                        accentColor = NeonCyan,
                        isActive = state.tutorialVideoUrl.isNotBlank(),
                        testTag = "menu_tutorial_video",
                        onClick = onOpenTutorialVideo,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7. BUBBLES & SHEET
            NeonSectionLabel(title = s.bubblesSheetSection, color = NeonCyan)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                NeonBubbleChip(
                    title = "Gen 2FA",
                    checked = state.showBubbleGen,
                    onCheckedChange = onToggleBubbleGen,
                    testTag = "menu_shortcut_gen",
                    modifier = Modifier.weight(1f)
                )
                NeonBubbleChip(
                    title = "Sheet",
                    checked = state.showBubbleSheet,
                    onCheckedChange = onToggleBubbleSheet,
                    testTag = "menu_shortcut_sheet",
                    modifier = Modifier.weight(1f)
                )
                NeonBubbleChip(
                    title = "Auto FB",
                    checked = state.showBubbleAutoLite,
                    onCheckedChange = onToggleBubbleAutoLite,
                    testTag = "menu_shortcut_autolite",
                    modifier = Modifier.weight(1f)
                )
                NeonBubbleChip(
                    title = "Proxy",
                    checked = state.showBubbleProxy,
                    onCheckedChange = onToggleBubbleProxy,
                    testTag = "menu_shortcut_proxy",
                    modifier = Modifier.weight(1f)
                )
                NeonBubbleChip(
                    title = "Hub",
                    checked = state.showBubbleMaster,
                    onCheckedChange = onToggleBubbleMaster,
                    testTag = "menu_shortcut_master",
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = Color(0xFF4C1120),
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.1.dp, NeonRose),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(onClick = onClearSheet)
                        .testTag("menu_sheet_clear")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear Excel Sheet",
                            tint = Color(0xFFFDA4AF),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Clear",
                            color = Color(0xFFFDA4AF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            // 8. BOTTOM COMMUNITY BUTTONS (Exact order requested)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0A3A6A), Color(0xFF0D2854))
                            )
                        )
                        .border(
                            1.2.dp,
                            Brush.horizontalGradient(listOf(NeonCyan, NeonBlue)),
                            RoundedCornerShape(13.dp)
                        )
                        .clickable(onClick = onOpenTelegram)
                        .testTag("menu_telegram_channel")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Join Channel Support Method",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Join Channel Support Method",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF2E1250), Color(0xFF15183F))
                            )
                        )
                        .border(
                            1.2.dp,
                            Brush.horizontalGradient(listOf(NeonPurple, NeonPink)),
                            RoundedCornerShape(13.dp)
                        )
                        .clickable(onClick = onOpenNewsChannel)
                        .testTag("menu_rc_news_channel")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = "Join RC News",
                            tint = Color(0xFFE879F9),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Join RC News",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NeonSectionLabel(title: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(12.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = title,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent))
                )
        )
    }
}

@Composable
private fun NeonStatusChip(text: String, accent: Color) {
    Surface(
        color = Color(0xFF040918).copy(alpha = 0.8f),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.7f))
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun NeonBentoTile(
    title: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    isActive: Boolean,
    testTag: String,
    badgeTestTag: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgBrush = if (isActive) {
        Brush.linearGradient(listOf(accentColor.copy(alpha = 0.24f), NeonTileBg))
    } else {
        Brush.linearGradient(listOf(NeonTileBg, Color(0xFF091122)))
    }
    val borderBrush = if (isActive) {
        Brush.linearGradient(listOf(accentColor, accentColor.copy(alpha = 0.45f)))
    } else {
        Brush.linearGradient(listOf(NeonTileBorder, NeonTileBorder.copy(alpha = 0.6f)))
    }

    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(bgBrush)
            .border(width = if (isActive) 1.2.dp else 1.dp, brush = borderBrush, shape = RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 7.dp, vertical = 7.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isActive) accentColor else Color(0xFF94A3B8),
                    modifier = Modifier.size(15.dp)
                )
                Surface(
                    color = if (isActive) accentColor else Color(0xFF1A2642),
                    shape = RoundedCornerShape(5.dp),
                    modifier = if (badgeTestTag != null) Modifier.testTag(badgeTestTag) else Modifier
                ) {
                    Text(
                        text = badgeText,
                        color = if (isActive) Color.White else Color(0xFF94A3B8),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = title,
                color = Color(0xFFF8FAFC),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NeonSegmentTile(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isSelected) accentColor.copy(alpha = 0.25f) else NeonTileBg,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(
            width = if (isSelected) 1.3.dp else 1.dp,
            color = if (isSelected) accentColor else NeonTileBorder
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) accentColor else Color(0xFF94A3B8),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FullSheetFormatChip(
    title: String,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (isSelected) Brush.horizontalGradient(listOf(Color(0xFF065F46), Color(0xFF0C2A3B)))
                else Brush.horizontalGradient(listOf(NeonTileBg, Color(0xFF091122)))
            )
            .border(
                width = if (isSelected) 1.4.dp else 1.dp,
                brush = if (isSelected) Brush.horizontalGradient(listOf(NeonEmerald, NeonCyan))
                else Brush.horizontalGradient(listOf(NeonTileBorder, NeonTileBorder)),
                shape = RoundedCornerShape(11.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Spacer(modifier = Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun NeonBubbleChip(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (checked) NeonCyan.copy(alpha = 0.2f) else NeonTileBg,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(
            width = if (checked) 1.3.dp else 1.dp,
            color = if (checked) NeonCyan else NeonTileBorder
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                color = Color(0xFFF1F5F9),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Surface(
                color = if (checked) NeonCyan else Color(0xFF1A2540),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = if (checked) "ON" else "OFF",
                    color = if (checked) Color(0xFF04131D) else Color(0xFF94A3B8),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun DrawerMusicSlot(
    onPickMusicFiles: () -> Unit,
    onOpenMusicPlayer: () -> Unit
) {
    val context = LocalContext.current
    val musicState by MusicPlayerEngine.state.collectAsStateWithLifecycle()
    val thumbnails by MusicPlayerEngine.thumbnails.collectAsStateWithLifecycle()

    DrawerMusicPlayerCard(
        musicState = musicState,
        thumbnails = thumbnails,
        onMusicUpClick = onPickMusicFiles,
        onTogglePlayPause = { MusicPlayerEngine.togglePlayPause(context) },
        onNext = { MusicPlayerEngine.playNext(context) },
        onPrevious = { MusicPlayerEngine.playPrevious(context) },
        onOpenPlaylistDialog = onOpenMusicPlayer
    )
}
