package com.rc.admin.ui

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.rc.admin.data.AdminAgentUserDoc
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rc.admin.apk.BuiltAgentApk
import com.rc.admin.data.AdminAgentDoc
import com.rc.admin.ui.theme.AdminAmber
import com.rc.admin.ui.theme.AdminBgDark
import com.rc.admin.ui.theme.AdminCyan
import com.rc.admin.ui.theme.AdminEmerald
import com.rc.admin.ui.theme.AdminRed
import com.rc.admin.ui.theme.AdminSurfaceDark
import com.rc.admin.ui.theme.AdminSurfaceElevated
import com.rc.admin.ui.theme.AdminTextMuted
import com.rc.admin.viewmodel.AdminUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminEmail: String,
    adminUsername: String,
    uiState: AdminUiState,
    onLockPanel: () -> Unit,
    onChangeCredentials: (currentPassword: String, newUsername: String, newPassword: String, done: (Boolean, String?) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onCreateAgent: (name: String, stex: String, mk: String, sl: String, arzen: String, channelMode: String, channelUrl: String, username: String, password: String, withdrawEnabled: Boolean, stexActive: Boolean, mkActive: Boolean, slActive: Boolean, arzenActive: Boolean, telegramUsername: String, done: (Boolean) -> Unit) -> Unit,
    onUpdateAgent: (agentId: String, name: String, stex: String, mk: String, sl: String, arzen: String, channelMode: String, channelUrl: String, username: String, password: String, withdrawEnabled: Boolean, stexActive: Boolean, mkActive: Boolean, slActive: Boolean, arzenActive: Boolean, telegramUsername: String, done: (Boolean) -> Unit) -> Unit,
    onToggleAgentPanel: (agent: AdminAgentDoc, panelKey: String, newActive: Boolean) -> Unit,
    onDownloadAgentApk: (AdminAgentDoc) -> Unit,
    onUpdateBlockStates: (agent: AdminAgentDoc, blockWorkerApp: Boolean, blockAgentPortal: Boolean) -> Unit,
    onRemoveAgent: (AdminAgentDoc) -> Unit,
    onSendBroadcastNotice: (title: String, message: String, mediaUrl: String, mediaType: String, mediaUri: Uri?, done: (Boolean, String?) -> Unit) -> Unit,
    onDeleteBroadcastNotice: (String) -> Unit,
    onSaveGlobalChannel: (enabled: Boolean, url: String, tutorialVideoUrl: String, newsChannelUrl: String, done: (Boolean, String?) -> Unit) -> Unit,
    onSubmitSupportTicket: (category: String, subject: String, message: String, senderTelegram: String, screenshotBase64: String, done: (Boolean, String?) -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onResolveSupportTicket: (ticketId: String, status: String, adminReply: String, done: (Boolean, String?) -> Unit) -> Unit = { _, _, _, _ -> },
    onClearBanner: () -> Unit,
    onDismissBuiltApk: () -> Unit,
    onUserSearchQueryChange: (String) -> Unit,
    onSelectUserAgentFilter: (String?) -> Unit,
    onToggleUserBlock: (AdminAgentUserDoc, Boolean) -> Unit,
    onResetUserPassword: (AdminAgentUserDoc, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _ -> },
    onSaveVersionControl: (Boolean, Int, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, _ -> },
    onDirectPushBuiltApk: (Int, String, String, Boolean, AdminAgentDoc?, (Boolean, String?) -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onBuildUniversalApk: (String, (Boolean, String?) -> Unit) -> Unit = { _, _ -> },
    onPublishAppUpdate: (Int, String, String, String, Boolean, String?, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onClearAppUpdate: (String?, (Boolean, String?) -> Unit) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var showFormSheet by remember { mutableStateOf(false) }
    var showCredentialsDialog by remember { mutableStateOf(false) }
    var showBroadcastSheet by remember { mutableStateOf(false) }
    var showChannelDialog by remember { mutableStateOf(false) }
    var showSupportTicketsSheet by remember { mutableStateOf(false) }
    var showAllUsersSheet by remember { mutableStateOf(false) }
    var showAppUpdateSheet by remember { mutableStateOf(false) }
    var editingAgent by remember { mutableStateOf<AdminAgentDoc?>(null) }
    var pendingDeleteAgent by remember { mutableStateOf<AdminAgentDoc?>(null) }
    var pendingBlockControlAgent by remember { mutableStateOf<AdminAgentDoc?>(null) }
    var agentSearchQuery by remember { mutableStateOf("") }
    var agentStatusFilter by remember { mutableStateOf("ALL") } // ALL | ACTIVE | BLOCKED

    val activeCount = remember(uiState.agents) { uiState.agents.count { it.isActive && it.isPortalActive } }
    val blockedCount = uiState.agents.size - activeCount
    val filteredAgents = remember(uiState.agents, agentSearchQuery, agentStatusFilter) {
        val q = agentSearchQuery.trim().lowercase()
        uiState.agents.filter { ag ->
            val matchesStatus = when (agentStatusFilter) {
                "ACTIVE" -> ag.isActive && ag.isPortalActive
                "BLOCKED" -> !ag.isActive || !ag.isPortalActive
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                ag.agentName.lowercase().contains(q) ||
                ag.username.lowercase().contains(q) ||
                ag.telegramUsername.lowercase().contains(q) ||
                ag.id.lowercase().contains(q)
            matchesStatus && matchesQuery
        }
    }
    val channelActive = uiState.channelSettings?.channelEnabled ?: true

    Scaffold(
        containerColor = AdminBgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AdminSurfaceDark),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(listOf(AdminEmerald, Color(0xFF059669)))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = "Admin",
                                tint = Color(0xFF042F2E),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "RC Admin Panel",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = adminUsername.ifBlank { adminEmail }.ifBlank { "Admin" },
                                color = AdminTextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showCredentialsDialog = true },
                        modifier = Modifier.testTag("change_admin_creds_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Change Login Credentials",
                            tint = AdminCyan
                        )
                    }
                    IconButton(
                        onClick = onLockPanel,
                        modifier = Modifier.testTag("lock_admin_panel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LockOpen,
                            contentDescription = "Lock Panel",
                            tint = AdminAmber
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("admin_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign Out",
                            tint = AdminTextMuted
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingAgent = null
                    showFormSheet = true
                },
                containerColor = AdminEmerald,
                contentColor = Color(0xFF042F2E),
                modifier = Modifier.testTag("add_ajent_fab"),
                icon = {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = "Add Ajent"
                    )
                },
                text = {
                    Text(
                        text = "Add Ajent",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val todaySummary = uiState.todayStatsSummary
                    val allTimeOtps = remember(uiState.agentUsers) { uiState.agentUsers.sumOf { it.totalOtps } }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatTile(
                            modifier = Modifier.weight(1f),
                            label = "মোট এজেন্ট",
                            value = uiState.agents.size.toString(),
                            accent = AdminCyan
                        )
                        StatTile(
                            modifier = Modifier.weight(1f),
                            label = "অ্যাক্টিভ",
                            value = activeCount.toString(),
                            accent = AdminEmerald
                        )
                        StatTile(
                            modifier = Modifier.weight(1f),
                            label = "ব্লকড",
                            value = blockedCount.toString(),
                            accent = AdminRed
                        )
                        StatTile(
                            modifier = Modifier.weight(1f),
                            label = "আজ OTP",
                            value = todaySummary.totalCount.toString(),
                            accent = AdminAmber
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    PanelOtpBreakdownCard(
                        todaySummary = todaySummary,
                        allTimeOtps = allTimeOtps
                    )
                }

                item {
                    Surface(
                        color = AdminSurfaceElevated.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AdminCyan.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "⏰ Daily OTP Reset: UTC+0 (00:00 – 23:59 UTC)",
                                color = AdminCyan,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showBroadcastSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("open_notice_broadcast_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AdminAmber.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = "Broadcast Notice",
                                tint = AdminAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Notice (${uiState.notices.size})",
                                color = AdminAmber,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { showChannelDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("open_global_channel_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                (if (channelActive) AdminCyan else AdminRed).copy(alpha = 0.6f)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = "Channel Link Settings",
                                tint = if (channelActive) AdminCyan else AdminRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (channelActive) "Channel: ON" else "Channel: OFF",
                                color = if (channelActive) AdminCyan else AdminRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                item {
                    val openTicketCount = uiState.supportTickets.count {
                        it.status == com.rc.admin.data.AdminSupportTicketDoc.STATUS_OPEN
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAllUsersSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("open_all_users_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AdminEmerald.copy(alpha = 0.7f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Group,
                                contentDescription = "All Users",
                                tint = AdminEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "All Users (${uiState.agentUsers.size})",
                                color = AdminEmerald,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { showSupportTicketsSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("open_support_tickets_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                (if (openTicketCount > 0) AdminRed else AdminCyan).copy(alpha = 0.7f)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SupportAgent,
                                contentDescription = "Support Tickets",
                                tint = if (openTicketCount > 0) AdminRed else AdminCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (openTicketCount > 0) {
                                    "Tickets ($openTicketCount)"
                                } else {
                                    "Tickets (${uiState.supportTickets.size})"
                                },
                                color = if (openTicketCount > 0) AdminRed else AdminCyan,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                item {
                    val vc = uiState.versionControl
                    val updateBadge = when {
                        vc.blockOldVersions -> "Old (< v${vc.minSupportedVersionCode}) OFF"
                        uiState.appUpdate != null -> "v${uiState.appUpdate.versionName} Live"
                        else -> "v4.0"
                    }
                    val accentCol = if (vc.blockOldVersions) AdminRed else AdminCyan
                    OutlinedButton(
                        onClick = { showAppUpdateSheet = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_app_update_version_control_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accentCol.copy(alpha = 0.72f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdateAlt,
                            contentDescription = "App Update and Version Control",
                            tint = accentCol,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "App Update & Version Control",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = accentCol.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = updateBadge,
                                color = accentCol,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (!uiState.statusBanner.isNullOrBlank()) {
                    item {
                        val borderCol = if (uiState.isErrorBanner) AdminRed else AdminEmerald
                        val bgCol = borderCol.copy(alpha = 0.14f)
                        Surface(
                            color = bgCol,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, borderCol.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = uiState.statusBanner,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearBanner) {
                                    Text("OK", color = borderCol, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (uiState.isLoadingList) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = AdminEmerald)
                        }
                    }
                } else if (uiState.agents.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E293B)),
                            colors = CardDefaults.cardColors(containerColor = AdminSurfaceDark)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonAdd,
                                    contentDescription = null,
                                    tint = AdminEmerald,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "এখনো কোনো Ajent তৈরি হয়নি",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "নিচের Add Ajent বাটনে চাপ দিয়ে এজেন্টের নাম এবং প্যানেলের API দিন, তারপর সরাসরি লকড APK ডাউনলোড করুন।",
                                    color = AdminTextMuted,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                                Button(
                                    onClick = {
                                        editingAgent = null
                                        showFormSheet = true
                                    },
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .height(48.dp)
                                        .testTag("empty_add_ajent_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PersonAdd,
                                        contentDescription = null,
                                        tint = Color(0xFF042F2E)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Add Ajent",
                                        color = Color(0xFF042F2E),
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = agentSearchQuery,
                                onValueChange = { agentSearchQuery = it },
                                placeholder = {
                                    Text(
                                        text = "Search agent name, @username, Telegram...",
                                        color = AdminTextMuted,
                                        fontSize = 12.5.sp
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = "Search Agents",
                                        tint = AdminCyan
                                    )
                                },
                                trailingIcon = {
                                    if (agentSearchQuery.isNotEmpty()) {
                                        IconButton(onClick = { agentSearchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Clear Search",
                                                tint = AdminTextMuted
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = AdminSurfaceDark,
                                    unfocusedContainerColor = AdminSurfaceDark,
                                    focusedBorderColor = AdminCyan,
                                    unfocusedBorderColor = Color(0xFF1E293B)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_agent_search_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Triple("ALL", "All (${uiState.agents.size})", AdminCyan),
                                    Triple("ACTIVE", "Active ($activeCount)", AdminEmerald),
                                    Triple("BLOCKED", "Blocked ($blockedCount)", AdminRed)
                                ).forEach { (key, label, accent) ->
                                    val selected = agentStatusFilter == key
                                    Surface(
                                        onClick = { agentStatusFilter = key },
                                        color = if (selected) accent.copy(alpha = 0.22f) else AdminSurfaceDark,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            width = if (selected) 1.4.dp else 1.dp,
                                            color = if (selected) accent else Color(0xFF1E293B)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_filter_$key")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                color = if (selected) Color.White else AdminTextMuted,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredAgents.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = AdminSurfaceDark,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFF1E293B))
                            ) {
                                Text(
                                    text = "No agents match your search/filter.",
                                    color = AdminTextMuted,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredAgents, key = { it.id }) { agent ->
                            val agentTodayOtp = uiState.todayStatsSummary.perAgentTotals[agent.id] ?: 0L
                            AgentCard(
                                agent = agent,
                                todayOtpCount = agentTodayOtp,
                                isDownloading = uiState.buildingAgentId == agent.id,
                                onDownloadApk = { onDownloadAgentApk(agent) },
                                onEdit = {
                                    editingAgent = agent
                                    showFormSheet = true
                                },
                                onTogglePanel = { panelKey, newActive ->
                                    onToggleAgentPanel(agent, panelKey, newActive)
                                },
                                onOpenBlockControl = { pendingBlockControlAgent = agent },
                                onRemove = { pendingDeleteAgent = agent }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFormSheet) {
        AddOrEditAgentSheet(
            editingAgent = editingAgent,
            isWorking = uiState.isWorking,
            onDismiss = { showFormSheet = false },
            onSubmitAndDownload = { name, stex, mk, sl, arzen, chMode, chUrl, username, password, withdrawEnabled, stexActive, mkActive, slActive, arzenActive, tgUser ->
                val currentEditing = editingAgent
                if (currentEditing == null) {
                    onCreateAgent(
                        name, stex, mk, sl, arzen, chMode, chUrl, username, password, withdrawEnabled,
                        stexActive, mkActive, slActive, arzenActive, tgUser
                    ) { ok ->
                        if (ok) showFormSheet = false
                    }
                } else {
                    onUpdateAgent(
                        currentEditing.id, name, stex, mk, sl, arzen, chMode, chUrl, username, password, withdrawEnabled,
                        stexActive, mkActive, slActive, arzenActive, tgUser
                    ) { ok ->
                        if (ok) showFormSheet = false
                    }
                }
            }
        )
    }

    if (showBroadcastSheet) {
        BroadcastNoticesSheet(
            notices = uiState.notices,
            isWorking = uiState.isWorking,
            uploadProgress = uiState.mediaUploadProgress,
            onDismiss = { showBroadcastSheet = false },
            onSendNotice = onSendBroadcastNotice,
            onDeleteNotice = onDeleteBroadcastNotice
        )
    }

    if (showChannelDialog) {
        GlobalChannelSettingsDialog(
            currentSettings = uiState.channelSettings,
            isWorking = uiState.isWorking,
            onDismiss = { showChannelDialog = false },
            onSave = onSaveGlobalChannel
        )
    }

    if (showSupportTicketsSheet) {
        SupportTicketsSheet(
            tickets = uiState.supportTickets,
            isWorking = uiState.isWorking,
            onDismiss = { showSupportTicketsSheet = false },
            onSubmitTicket = onSubmitSupportTicket,
            onResolveTicket = onResolveSupportTicket
        )
    }

    if (showAllUsersSheet) {
        AllUsersSheet(
            users = uiState.agentUsers,
            agents = uiState.agents,
            isLoading = uiState.isLoadingUsers,
            searchQuery = uiState.userSearchQuery,
            selectedAgentId = uiState.selectedUserAgentFilter,
            onSearchQueryChange = onUserSearchQueryChange,
            onSelectAgentFilter = onSelectUserAgentFilter,
            onToggleBlock = onToggleUserBlock,
            onResetPassword = onResetUserPassword,
            onDismiss = { showAllUsersSheet = false }
        )
    }

    if (showAppUpdateSheet) {
        AdminAppUpdateSheet(
            currentUpdate = uiState.appUpdate,
            versionControl = uiState.versionControl,
            agents = uiState.agents,
            isWorking = uiState.isWorking,
            isBuildingUpdateApk = uiState.isBuildingUpdateApk,
            apkPushProgress = uiState.apkPushProgress,
            onSaveVersionControl = onSaveVersionControl,
            onDirectPushBuiltApk = onDirectPushBuiltApk,
            onBuildUniversalApk = onBuildUniversalApk,
            onPublishManualUrl = onPublishAppUpdate,
            onClearUpdate = onClearAppUpdate,
            onDismiss = { showAppUpdateSheet = false }
        )
    }



    uiState.lastBuiltApk?.let { built ->
        val shareBuiltApk = {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, built.shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(Intent.createChooser(shareIntent, "Share Agent APK"))
            } catch (_: Exception) {
            }
        }
        val installBuiltApk = {
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    val permIntent = Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(permIntent)
                    Toast.makeText(
                        context,
                        "ইনস্টল করতে 'Install unknown apps' চালু করে আবার Install APK চাপুন।",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(built.shareUri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(installIntent)
                }
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "ইনস্টলার খোলা যায়নি: ${e.localizedMessage ?: "Downloads থেকে ইনস্টল করুন"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        BuiltApkReadyDialog(
            builtApk = built,
            onDismiss = onDismissBuiltApk,
            onInstall = installBuiltApk,
            onShare = shareBuiltApk,
            onOpenDownloads = {
                try {
                    val downloadsIntent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(downloadsIntent)
                } catch (_: Exception) {
                    shareBuiltApk()
                }
            }
        )
    }

    pendingDeleteAgent?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteAgent = null },
            containerColor = AdminSurfaceDark,
            title = {
                Text(
                    text = "রিমুভ এজেন্ট?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "\"${target.agentName}\" রিমুভ করলে এই এজেন্টের APK ও সব API সাথে সাথে পার্মানেন্ট ব্লক হয়ে যাবে।",
                    color = AdminTextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveAgent(target)
                        pendingDeleteAgent = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AdminRed)
                ) {
                    Text("রিমুভ ও ব্লক করুন", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAgent = null }) {
                    Text("বাতিল", color = AdminTextMuted)
                }
            }
        )
    }

    pendingBlockControlAgent?.let { target ->
        BlockControlDialog(
            agent = target,
            onDismiss = { pendingBlockControlAgent = null },
            onSave = { blockWorkerApp, blockAgentPortal ->
                onUpdateBlockStates(target, blockWorkerApp, blockAgentPortal)
                pendingBlockControlAgent = null
            }
        )
    }

    if (showCredentialsDialog) {
        ChangeCredentialsDialog(
            initialUsername = adminUsername,
            isWorking = uiState.isWorking,
            onDismiss = { showCredentialsDialog = false },
            onSave = { currentPassword, newUsername, newPassword, onError ->
                onChangeCredentials(currentPassword, newUsername, newPassword) { ok, errMsg ->
                    if (ok) {
                        showCredentialsDialog = false
                    } else {
                        onError(errMsg ?: "আপডেট ব্যর্থ হয়েছে।")
                    }
                }
            }
        )
    }
}

@Composable
private fun StatTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        modifier = modifier,
        color = AdminSurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                color = AdminTextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun PanelOtpBreakdownCard(
    todaySummary: com.rc.admin.data.AdminOtpStatsSummary,
    allTimeOtps: Long
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_panel_otp_summary_card"),
        color = AdminSurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, AdminAmber.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "প্যানেল ভিত্তিক আজকের OTP (সব এজেন্ট)",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "সর্বমোট: $allTimeOtps",
                    color = AdminTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PanelStatPill("STEX", todaySummary.stexCount, AdminCyan, Modifier.weight(1f))
                PanelStatPill("MK", todaySummary.mkCount, Color(0xFF8B5CF6), Modifier.weight(1f))
                PanelStatPill("SL Virt", todaySummary.slCount, AdminAmber, Modifier.weight(1f))
                PanelStatPill("Arzen", todaySummary.arzenCount, Color(0xFFA78BFA), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PanelStatPill(
    label: String,
    count: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.1f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                color = accent,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                color = AdminTextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgentCard(
    agent: AdminAgentDoc,
    todayOtpCount: Long,
    isDownloading: Boolean,
    onDownloadApk: () -> Unit,
    onEdit: () -> Unit,
    onTogglePanel: (panelKey: String, newActive: Boolean) -> Unit,
    onOpenBlockControl: () -> Unit,
    onRemove: () -> Unit
) {
    val fullyActive = agent.isActive && agent.isPortalActive
    val statusColor = when {
        !agent.isActive && !agent.isPortalActive -> AdminRed
        !agent.isActive || !agent.isPortalActive -> AdminAmber
        else -> AdminEmerald
    }
    val statusLabel = when {
        !agent.isActive && !agent.isPortalActive -> "ALL BLOCKED"
        !agent.isPortalActive -> "AJENT BLOCKED"
        !agent.isActive -> "APP BLOCKED"
        else -> "ACTIVE"
    }
    val context = LocalContext.current
    val cleanTg = agent.telegramUsername.trim().removePrefix("@")
    val panelStates = remember(agent) {
        buildList {
            if (agent.stexApiKey.isNotBlank()) add(Triple("stex", "STEX", agent.stexActive))
            if (agent.mkApiKey.isNotBlank()) add(Triple("mk", "MK Network", agent.mkActive))
            if (agent.slApiKey.isNotBlank()) add(Triple("sl", "SL Virtual", agent.slActive))
            if (agent.arzenApiKey.isNotBlank()) add(Triple("arzen", "ArzenSms", agent.arzenActive))
        }
    }
    val channelBadge = remember(agent.channelMode, agent.channelUrl) { agent.channelSummaryLabel() }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agent_card_${agent.id}"),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.42f)),
        colors = CardDefaults.cardColors(containerColor = AdminSurfaceDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(AdminAmber.copy(alpha = 0.28f), AdminCyan.copy(alpha = 0.14f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = AdminAmber,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = agent.agentName,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${agent.username.ifBlank { "no-user" }} • OTP (UTC): $todayOtpCount",
                            color = AdminTextMuted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Agent ID", agent.id))
                            Toast.makeText(context, "Copied ID: ${agent.id}", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("copy_agent_id_${agent.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy Agent ID",
                            tint = AdminCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Surface(
                        color = statusColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = statusLabel,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (cleanTg.isNotBlank()) {
                Surface(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/$cleanTg")).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        } catch (_: Exception) {
                            Toast.makeText(context, "@$cleanTg", Toast.LENGTH_SHORT).show()
                        }
                    },
                    color = AdminCyan.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AdminCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("agent_tg_link_${agent.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Open Telegram",
                            tint = AdminCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "t.me/$cleanTg",
                            color = AdminCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                panelStates.forEach { (panelKey, panelName, isPanelOn) ->
                    val chipAccent = if (isPanelOn) AdminEmerald else AdminRed
                    Surface(
                        onClick = { onTogglePanel(panelKey, !isPanelOn) },
                        color = chipAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("toggle_panel_${panelKey}_${agent.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isPanelOn) "✅ $panelName: ON" else "🔴 $panelName: OFF",
                                color = if (isPanelOn) AdminEmerald else AdminRed,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Surface(
                    color = AdminSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = channelBadge,
                            color = AdminCyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDownloadApk,
                    enabled = !isDownloading,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("download_apk_${agent.id}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF042F2E),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download APK",
                            tint = Color(0xFF042F2E),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "APK",
                            color = Color(0xFF042F2E),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_agent_${agent.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF334155))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit Agent",
                        tint = AdminCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                OutlinedButton(
                    onClick = onOpenBlockControl,
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("toggle_block_${agent.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (fullyActive) AdminAmber.copy(alpha = 0.55f) else AdminRed.copy(alpha = 0.65f)
                    )
                ) {
                    Icon(
                        imageVector = if (fullyActive) Icons.Filled.Block else Icons.Filled.LockOpen,
                        contentDescription = "Block Controls",
                        tint = if (fullyActive) AdminAmber else AdminRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (fullyActive) "Block" else "Control",
                        color = if (fullyActive) AdminAmber else AdminRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                OutlinedButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("remove_agent_${agent.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AdminRed.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = "Remove Agent",
                        tint = AdminRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockControlDialog(
    agent: AdminAgentDoc,
    onDismiss: () -> Unit,
    onSave: (blockWorkerApp: Boolean, blockAgentPortal: Boolean) -> Unit
) {
    var blockPortal by remember(agent.id) { mutableStateOf(!agent.isPortalActive) }
    var blockWorker by remember(agent.id) { mutableStateOf(!agent.isActive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AdminSurfaceDark,
        title = {
            Text(
                text = "ব্লক কন্ট্রোল — ${agent.agentName}",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "কোনটি ব্লক বা চালু রাখবেন তা আলাদাভাবে নির্বাচন করুন:",
                    color = AdminTextMuted,
                    fontSize = 12.sp
                )

                Surface(
                    color = AdminSurfaceElevated.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (blockPortal) AdminRed.copy(alpha = 0.5f) else Color(0xFF334155)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "RC AJENT অ্যাপ ব্লক",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "এজেন্টের RC AJENT পোর্টালে লগইন ও পরিচালনা বন্ধ হবে।",
                                color = AdminTextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = blockPortal,
                            onCheckedChange = { blockPortal = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AdminRed
                            )
                        )
                    }
                }

                Surface(
                    color = AdminSurfaceElevated.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (blockWorker) AdminRed.copy(alpha = 0.5f) else Color(0xFF334155)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Worker APK ও API ব্লক",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "মূল কাজের অ্যাপ (RC TOOLS) ও এর OTP API বন্ধ হবে।",
                                color = AdminTextMuted,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = blockWorker,
                            onCheckedChange = { blockWorker = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AdminRed
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(blockWorker, blockPortal) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (blockWorker || blockPortal) AdminRed else AdminEmerald
                )
            ) {
                Text(
                    text = "সেভ করুন",
                    color = if (blockWorker || blockPortal) Color.White else Color(0xFF042F2E),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল", color = AdminTextMuted)
            }
        }
    )
}

@Composable
private fun BuiltApkReadyDialog(
    builtApk: BuiltAgentApk,
    onDismiss: () -> Unit,
    onInstall: () -> Unit,
    onShare: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AdminSurfaceDark,
        icon = {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = AdminEmerald,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "Agent APK প্রস্তুত!",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ফাইল: ${builtApk.fileName}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "সেভ লোকেশন: ${builtApk.downloadsDisplayPath}",
                    color = AdminEmerald,
                    fontSize = 12.sp
                )
                Text(
                    text = "এই APK-তে এজেন্টের নাম, API কী এবং অ্যান্টি-ট্যাম্পার সিল পার্মানেন্ট লক করা হয়েছে। সরাসরি এই ডিভাইসে ইনস্টল করুন অথবা শেয়ার করুন।",
                    color = AdminTextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dialog_install_apk_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Install APK",
                            tint = Color(0xFF042F2E),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Install APK",
                            color = Color(0xFF042F2E),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onShare()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AdminCyan.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dialog_share_apk_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share APK",
                            tint = AdminCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Share APK",
                            color = AdminCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = AdminTextMuted)
            }
        },
        dismissButton = {
            TextButton(onClick = onOpenDownloads) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = AdminCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Downloads", color = AdminCyan)
            }
        }
    )
}

@Composable
private fun ChangeCredentialsDialog(
    initialUsername: String,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onSave: (currentPassword: String, newUsername: String, newPassword: String, onError: (String) -> Unit) -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newUsername by remember(initialUsername) { mutableStateOf(initialUsername) }
    var newPassword by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AdminEmerald,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AdminEmerald,
        unfocusedLabelColor = AdminTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AdminEmerald
    )

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        containerColor = AdminSurfaceDark,
        title = {
            Text(
                text = "Admin Login পরিবর্তন",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; errorMsg = null },
                    label = { Text("বর্তমান Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = newUsername,
                    onValueChange = { newUsername = it; errorMsg = null },
                    label = { Text("নতুন Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; errorMsg = null },
                    label = { Text("নতুন Password (6+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val userTrim = newUsername.trim()
                    if (userTrim.length !in 2..40) {
                        errorMsg = "ইউজারনেম ২ থেকে ৪০ অক্ষরের হতে হবে।"
                        return@Button
                    }
                    if (newPassword.length < 6) {
                        errorMsg = "নতুন পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"
                        return@Button
                    }
                    onSave(currentPassword, userTrim, newPassword) { msg ->
                        errorMsg = msg
                    }
                },
                enabled = !isWorking,
                colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
            ) {
                Text("Update", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isWorking) {
                Text("বাতিল", color = AdminTextMuted)
            }
        }
    )
}
