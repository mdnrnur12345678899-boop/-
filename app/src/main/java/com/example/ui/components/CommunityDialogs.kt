package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.RcSafeDialog as Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CommunityManager
import com.example.data.SupportTicketDoc
import com.example.viewmodel.MainUiState
import kotlinx.coroutines.launch

private val NeonBackdrop = Color(0xFF070E1D)
private val NeonCardBg = Color(0xFF0D172B)
private val NeonCyan = Color(0xFF22D3EE)
private val NeonBlue = Color(0xFF3B82F6)
private val NeonPurple = Color(0xFFA855F7)
private val NeonGreen = Color(0xFF10B981)
private val NeonAmber = Color(0xFFF59E0B)
private val NeonRose = Color(0xFFF43F5E)

@Composable
fun LeaderboardDialog(
    state: MainUiState,
    onRefresh: () -> Unit,
    onSelectTab: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val isYesterday = state.leaderboardTab == "YESTERDAY"
    val shownEntries = remember(state.leaderboardEntries) {
        state.leaderboardEntries.take(10)
    }
    val totalShownOtps = remember(shownEntries) {
        shownEntries.sumOf { it.otpCount }
    }
    val displayDateKey = state.leaderboardDateKey.ifBlank {
        if (isYesterday) CommunityManager.getYesterdayBusinessDayKey()
        else CommunityManager.getBusinessDayKey()
    }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = NeonBackdrop,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(
                1.2.dp,
                Brush.linearGradient(listOf(NeonAmber, NeonCyan, NeonPurple))
            ),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
                .heightIn(max = 650.dp)
                .testTag("dialog_leaderboard")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF2A1D08), Color(0xFF0B1C38), Color(0xFF1E1036))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(NeonAmber.copy(alpha = 0.2f))
                            .border(1.dp, NeonAmber.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Leaderboard",
                            tint = NeonAmber,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isYesterday) "Yesterday's Report" else "Today's Leaderboard",
                            color = Color.White,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isYesterday) "গতকালের সর্বোচ্চ OTP সংগ্রহকারী সেরা ১০ জন" else "আজকে সর্বোচ্চ OTP সংগ্রহকারী সেরা ১০ জন",
                            color = Color(0xFF93C5FD),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("leaderboard_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh Leaderboard",
                            tint = NeonCyan
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("leaderboard_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }
                }

                // Segmented Today / Yesterday tabs + date/total summary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NeonCardBg)
                            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val todaySelected = !isYesterday
                        Surface(
                            onClick = { if (!todaySelected) onSelectTab("TODAY") },
                            color = if (todaySelected) NeonAmber.copy(alpha = 0.22f) else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            border = if (todaySelected) BorderStroke(1.dp, NeonAmber.copy(alpha = 0.75f)) else null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("leaderboard_tab_today")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "আজকের (Today)",
                                    color = if (todaySelected) NeonAmber else Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    fontWeight = if (todaySelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = { if (todaySelected) onSelectTab("YESTERDAY") },
                            color = if (isYesterday) NeonCyan.copy(alpha = 0.22f) else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            border = if (isYesterday) BorderStroke(1.dp, NeonCyan.copy(alpha = 0.75f)) else null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("leaderboard_tab_yesterday")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "গতকালের (Yesterday)",
                                    color = if (isYesterday) NeonCyan else Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    fontWeight = if (isYesterday) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = NeonCardBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E293B))
                        ) {
                            Text(
                                text = "UTC Date: $displayDateKey",
                                color = Color(0xFFCBD5E1),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = NeonGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "মোট (Top ${shownEntries.size}): $totalShownOtps OTP",
                                color = NeonGreen,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when {
                        state.isLeaderboardLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = if (isYesterday) NeonCyan else NeonAmber,
                                        strokeWidth = 3.dp
                                    )
                                    Text(
                                        text = if (isYesterday) "গতকালের রিপোর্ট লোড হচ্ছে..." else "লিডারবোর্ড লোড হচ্ছে...",
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        state.leaderboardError.isNotBlank() -> {
                            Surface(
                                color = NeonRose.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, NeonRose.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.leaderboardError,
                                    color = Color(0xFFFECDD3),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }

                        shownEntries.isEmpty() -> {
                            Surface(
                                color = NeonCardBg,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(if (isYesterday) "📅" else "🏆", fontSize = 30.sp)
                                    Text(
                                        text = if (isYesterday) {
                                            "গতকাল ($displayDateKey) কোনো OTP রেকর্ড হয়নি"
                                        } else {
                                            "আজকে এখনো কোনো OTP রেকর্ড হয়নি"
                                        },
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = if (isYesterday) {
                                            "গতকালের UTC দিনের কোনো লিডারবোর্ড ডেটা পাওয়া যায়নি।"
                                        } else {
                                            "OTP পেলেই আপনার নাম টপ ১০-এ উঠে যাবে!"
                                        },
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        else -> {
                            shownEntries.forEachIndexed { idx, entry ->
                                val rank = idx + 1
                                val rankColor = when (rank) {
                                    1 -> Color(0xFFFBBF24) // Gold
                                    2 -> Color(0xFFCBD5E1) // Silver
                                    3 -> Color(0xFFFB923C) // Bronze
                                    else -> NeonCyan
                                }
                                val medal = when (rank) {
                                    1 -> "🥇"
                                    2 -> "🥈"
                                    3 -> "🥉"
                                    else -> "#$rank"
                                }
                                Surface(
                                    color = if (rank == 1) Color(0xFF1F1A0B) else NeonCardBg,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (rank == 1) 1.4.dp else 1.dp,
                                        color = rankColor.copy(alpha = if (rank <= 3) 0.72f else 0.35f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(rankColor.copy(alpha = 0.16f))
                                                .border(1.dp, rankColor.copy(alpha = 0.65f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = medal,
                                                color = rankColor,
                                                fontSize = if (rank <= 3) 18.sp else 13.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.displayName,
                                                color = Color.White,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (entry.agentName.isNotBlank()) {
                                                Text(
                                                    text = "Agent: ${entry.agentName}",
                                                    color = Color(0xFF94A3B8),
                                                    fontSize = 10.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Surface(
                                            color = rankColor.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, rankColor.copy(alpha = 0.55f))
                                        ) {
                                            Text(
                                                text = "${entry.otpCount} OTP",
                                                color = rankColor,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Daily reset at 00:00 UTC (UTC+0) • Showing $displayDateKey",
                        color = Color(0xFF64748B),
                        fontSize = 10.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SupportTicketDialog(
    state: MainUiState,
    onSubmitTicket: (
        category: String,
        subject: String,
        message: String,
        senderTelegram: String,
        screenshotBase64: String,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onClearStatusMsg: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(0) } // 0 = New Ticket, 1 = My Tickets
    var category by remember { mutableStateOf(SupportTicketDoc.CATEGORY_PAYMENT) }
    var telegramInput by remember { mutableStateOf("") }
    var subjectInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }
    var screenshotBase64 by remember { mutableStateOf("") }
    var isCompressing by remember { mutableStateOf(false) }

    val previewBitmap = remember(screenshotBase64) {
        if (screenshotBase64.isBlank()) null
        else try {
            val bytes = Base64.decode(screenshotBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Throwable) {
            null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isCompressing = true
            scope.launch {
                val res = CommunityManager.compressImageUriToBase64(context, uri)
                isCompressing = false
                res.onSuccess { b64 ->
                    screenshotBase64 = b64
                }.onFailure {
                    screenshotBase64 = ""
                }
            }
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color(0xFFE2E8F0),
        focusedBorderColor = NeonCyan,
        unfocusedBorderColor = Color(0xFF283A5A),
        focusedLabelColor = NeonCyan,
        unfocusedLabelColor = Color(0xFF94A3B8),
        cursorColor = NeonCyan
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = NeonBackdrop,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(
                1.2.dp,
                Brush.linearGradient(listOf(NeonCyan, NeonBlue, NeonPurple))
            ),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
                .testTag("dialog_support_ticket")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0A2444), Color(0xFF0B152B), Color(0xFF24123D))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(NeonCyan.copy(alpha = 0.16f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SupportAgent,
                            contentDescription = "Support Ticket",
                            tint = NeonCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Support Ticket",
                            color = Color.White,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "পেমেন্ট বা স্ক্যাম রিপোর্ট সরাসরি Main Admin-এর কাছে পাঠান",
                            color = Color(0xFF93C5FD),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            onClearStatusMsg()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ticket_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }
                }

                // Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            selectedTab = 0
                            onClearStatusMsg()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedTab == 0) NeonBlue else Color(0xFF13203A),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ticket_tab_new")
                    ) {
                        Text("New Ticket", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    Button(
                        onClick = {
                            selectedTab = 1
                            onClearStatusMsg()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedTab == 1) NeonPurple else Color(0xFF13203A),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ticket_tab_my")
                    ) {
                        Text(
                            "My Tickets (${state.myTickets.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.ticketStatusMsg.isNotBlank()) {
                        Surface(
                            color = if (state.ticketStatusMsg.startsWith("❌")) {
                                NeonRose.copy(alpha = 0.16f)
                            } else {
                                NeonGreen.copy(alpha = 0.16f)
                            },
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(
                                1.dp,
                                if (state.ticketStatusMsg.startsWith("❌")) NeonRose.copy(alpha = 0.55f)
                                else NeonGreen.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.ticketStatusMsg,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (selectedTab == 0) {
                        Text(
                            text = "Category",
                            color = NeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                SupportTicketDoc.CATEGORY_PAYMENT to "Payment",
                                SupportTicketDoc.CATEGORY_SCAM to "Scam",
                                SupportTicketDoc.CATEGORY_OTHER to "Other"
                            ).forEach { (key, label) ->
                                val active = category == key
                                val accent = when (key) {
                                    SupportTicketDoc.CATEGORY_PAYMENT -> NeonAmber
                                    SupportTicketDoc.CATEGORY_SCAM -> NeonRose
                                    else -> NeonCyan
                                }
                                Surface(
                                    color = if (active) accent.copy(alpha = 0.22f) else NeonCardBg,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (active) 1.3.dp else 1.dp,
                                        color = if (active) accent else Color(0xFF283A5A)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { category = key }
                                        .testTag("ticket_cat_${key.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            color = if (active) Color.White else Color(0xFF94A3B8),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = telegramInput,
                            onValueChange = { telegramInput = it },
                            label = { Text("Your Telegram @username") },
                            placeholder = { Text("@username") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ticket_telegram_input")
                        )

                        OutlinedTextField(
                            value = subjectInput,
                            onValueChange = { subjectInput = it },
                            label = { Text("Subject / বিষয়") },
                            placeholder = { Text("যেমন: পেমেন্ট পাইনি / স্ক্যাম রিপোর্ট") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ticket_subject_input")
                        )

                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            label = { Text("Details / বিস্তারিত") },
                            placeholder = { Text("সমস্যার বিস্তারিত তথ্য লিখুন...") },
                            minLines = 3,
                            maxLines = 5,
                            colors = textFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ticket_message_input")
                        )

                        // Screenshot picker (zero-permission Photo Picker)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isCompressing && !state.isTicketBusy,
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ticket_pick_screenshot")
                            ) {
                                if (isCompressing) {
                                    CircularProgressIndicator(
                                        color = NeonCyan,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.AddPhotoAlternate,
                                        contentDescription = "Attach Screenshot",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (screenshotBase64.isNotBlank()) "Change Screenshot" else "Attach Screenshot (Optional)",
                                    color = NeonCyan,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (screenshotBase64.isNotBlank()) {
                                IconButton(
                                    onClick = { screenshotBase64 = "" },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("ticket_remove_screenshot")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Remove Screenshot",
                                        tint = NeonRose
                                    )
                                }
                            }
                        }

                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Screenshot Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            )
                        }

                        Button(
                            onClick = {
                                onSubmitTicket(
                                    category,
                                    subjectInput,
                                    messageInput,
                                    telegramInput,
                                    screenshotBase64
                                ) { ok ->
                                    if (ok) {
                                        subjectInput = ""
                                        messageInput = ""
                                        screenshotBase64 = ""
                                        selectedTab = 1
                                    }
                                }
                            },
                            enabled = !state.isTicketBusy && !isCompressing,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ticket_submit_button")
                        ) {
                            if (state.isTicketBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = "Submit Ticket to Main Admin",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    } else {
                        if (state.myTickets.isEmpty()) {
                            Surface(
                                color = NeonCardBg,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFF283A5A)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "আপনি এখনো কোনো টিকেট সাবমিট করেননি।",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        } else {
                            state.myTickets.forEach { tk ->
                                val statusColor = when (tk.status) {
                                    SupportTicketDoc.STATUS_RESOLVED -> NeonGreen
                                    SupportTicketDoc.STATUS_REJECTED -> NeonRose
                                    else -> NeonAmber
                                }
                                Surface(
                                    color = NeonCardBg,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "[${tk.category}] ${tk.subject}",
                                                color = Color.White,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = statusColor.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = tk.status,
                                                    color = statusColor,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = tk.message,
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 11.5.sp
                                        )
                                        if (tk.adminReply.isNotBlank()) {
                                            Surface(
                                                color = NeonGreen.copy(alpha = 0.12f),
                                                shape = RoundedCornerShape(9.dp),
                                                border = BorderStroke(0.8.dp, NeonGreen.copy(alpha = 0.45f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "Main Admin Reply: ${tk.adminReply}",
                                                    color = Color(0xFFA7F3D0),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
