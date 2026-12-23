package com.rc.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rc.admin.data.AdminAgentDoc
import com.rc.admin.data.AdminAgentUserDoc
import com.rc.admin.data.filterAndSortAdminUsers
import com.rc.admin.ui.theme.AdminAmber
import com.rc.admin.ui.theme.AdminBgDark
import com.rc.admin.ui.theme.AdminCyan
import com.rc.admin.ui.theme.AdminEmerald
import com.rc.admin.ui.theme.AdminRed
import com.rc.admin.ui.theme.AdminSurfaceDark
import com.rc.admin.ui.theme.AdminSurfaceElevated
import com.rc.admin.ui.theme.AdminTextMuted
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllUsersSheet(
    users: List<AdminAgentUserDoc>,
    agents: List<AdminAgentDoc>,
    isLoading: Boolean,
    searchQuery: String,
    selectedAgentId: String?,
    onSearchQueryChange: (String) -> Unit,
    onSelectAgentFilter: (String?) -> Unit,
    onToggleBlock: (AdminAgentUserDoc, Boolean) -> Unit,
    onResetPassword: (user: AdminAgentUserDoc, newPassword: String, onComplete: (Boolean, String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var passwordTargetUser by remember { mutableStateOf<AdminAgentUserDoc?>(null) }

    val filteredUsers = remember(users, searchQuery, selectedAgentId) {
        filterAndSortAdminUsers(users, searchQuery, selectedAgentId)
    }
    val activeCount = remember(users) { users.count { !it.isBlocked } }
    val blockedCount = users.size - activeCount
    val totalOtps = remember(users) { users.sumOf { it.totalOtps } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AdminBgDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AdminEmerald.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = "All Users",
                        tint = AdminEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "All Users (${users.size})",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = "সব এজেন্টের মোট ইউজার, স্ট্যাটাস ও পাসওয়ার্ড পরিবর্তন",
                        color = AdminTextMuted,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = AdminTextMuted
                    )
                }
            }

            // Summary strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UserStatMiniTile(
                    modifier = Modifier.weight(1f),
                    label = "Total",
                    value = users.size.toString(),
                    accent = AdminCyan
                )
                UserStatMiniTile(
                    modifier = Modifier.weight(1f),
                    label = "Active",
                    value = activeCount.toString(),
                    accent = AdminEmerald
                )
                UserStatMiniTile(
                    modifier = Modifier.weight(1f),
                    label = "Blocked",
                    value = blockedCount.toString(),
                    accent = AdminRed
                )
                UserStatMiniTile(
                    modifier = Modifier.weight(1f),
                    label = "OTPs",
                    value = totalOtps.toString(),
                    accent = AdminAmber
                )
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Search user name, UID, agent...",
                        color = AdminTextMuted,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search Users",
                        tint = AdminEmerald
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear",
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
                    focusedBorderColor = AdminEmerald,
                    unfocusedBorderColor = Color(0xFF1E293B)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("all_users_search_input")
            )

            // Agent filter chips
            if (agents.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        val isAll = selectedAgentId.isNullOrBlank()
                        Surface(
                            onClick = { onSelectAgentFilter(null) },
                            color = if (isAll) AdminEmerald.copy(alpha = 0.22f) else AdminSurfaceDark,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(
                                width = if (isAll) 1.4.dp else 1.dp,
                                color = if (isAll) AdminEmerald else Color(0xFF334155)
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "All (${users.size})",
                                    color = if (isAll) Color.White else AdminTextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = if (isAll) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                    items(agents, key = { it.id }) { agent ->
                        val count = remember(users, agent.id) { users.count { it.agentId == agent.id } }
                        val selected = selectedAgentId == agent.id
                        Surface(
                            onClick = { onSelectAgentFilter(if (selected) null else agent.id) },
                            color = if (selected) AdminCyan.copy(alpha = 0.22f) else AdminSurfaceDark,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(
                                width = if (selected) 1.4.dp else 1.dp,
                                color = if (selected) AdminCyan else Color(0xFF334155)
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${agent.agentName} ($count)",
                                    color = if (selected) Color.White else AdminTextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Users list
            when {
                isLoading && users.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AdminEmerald)
                    }
                }

                filteredUsers.isEmpty() -> {
                    Surface(
                        color = AdminSurfaceDark,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF1E293B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (users.isEmpty()) "এখনো কোনো ইউজার রেজিস্টার হয়নি।" else "সার্চ বা ফিল্টারের সাথে কোনো ইউজার মেলেনি।",
                            color = AdminTextMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 460.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredUsers, key = { "${it.agentId}_${it.userUid}" }) { user ->
                            AdminUserRowCard(
                                user = user,
                                onResetPassword = { passwordTargetUser = user },
                                onToggleBlock = { onToggleBlock(user, !user.isBlocked) }
                            )
                        }
                    }
                }
            }
        }
    }

    passwordTargetUser?.let { target ->
        ResetUserPasswordDialog(
            user = target,
            onDismiss = { passwordTargetUser = null },
            onConfirm = { newPass, onDone ->
                onResetPassword(target, newPass) { ok, err ->
                    onDone(ok, err)
                    if (ok) {
                        passwordTargetUser = null
                    }
                }
            }
        )
    }
}

@Composable
private fun UserStatMiniTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        modifier = modifier,
        color = AdminSurfaceDark,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = accent,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                maxLines = 1
            )
            Text(
                text = label,
                color = AdminTextMuted,
                fontSize = 10.5.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AdminUserRowCard(
    user: AdminAgentUserDoc,
    onResetPassword: () -> Unit,
    onToggleBlock: () -> Unit
) {
    val statusColor = if (user.isBlocked) AdminRed else AdminEmerald
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.3f)),
        colors = CardDefaults.cardColors(containerColor = AdminSurfaceDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = user.userName.take(1).uppercase(Locale.US).ifBlank { "U" },
                        color = statusColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.userName,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "UID: ${user.userUid} • ${user.agentName}",
                        color = AdminTextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (user.isBlocked) "Blocked" else "Active",
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Financial & OTP row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AdminSurfaceElevated.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "OTP: ${user.totalOtps}", color = AdminAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(text = "Bal: ${"%.2f".format(Locale.US, user.balance)}", color = AdminEmerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(text = "Earn: ${"%.2f".format(Locale.US, user.totalEarned)}", color = AdminCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(text = "Paid: ${"%.2f".format(Locale.US, user.totalWithdrawn)}", color = AdminTextMuted, fontSize = 11.sp)
            }

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onResetPassword,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reset_password_btn_${user.userUid}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AdminCyan.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = "Change Password",
                        tint = AdminCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Password Change",
                        color = AdminCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onToggleBlock,
                    modifier = Modifier
                        .weight(0.7f)
                        .heightIn(min = 48.dp)
                        .testTag("toggle_block_btn_${user.userUid}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, (if (user.isBlocked) AdminEmerald else AdminRed).copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = if (user.isBlocked) Icons.Filled.CheckCircle else Icons.Filled.Block,
                        contentDescription = if (user.isBlocked) "Unblock" else "Block",
                        tint = if (user.isBlocked) AdminEmerald else AdminRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (user.isBlocked) "Unblock" else "Block",
                        color = if (user.isBlocked) AdminEmerald else AdminRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ResetUserPasswordDialog(
    user: AdminAgentUserDoc,
    onDismiss: () -> Unit,
    onConfirm: (newPassword: String, onDone: (Boolean, String?) -> Unit) -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = AdminSurfaceDark,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LockReset,
                    contentDescription = null,
                    tint = AdminCyan
                )
                Text(
                    text = "পাসওয়ার্ড পরিবর্তন",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ইউজার: ${user.userName} (${user.agentName})\nUID: ${user.userUid}",
                    color = AdminTextMuted,
                    fontSize = 12.5.sp
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        errorText = null
                    },
                    label = { Text("নতুন Password (কমপক্ষে ৪ অক্ষর)") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = AdminTextMuted
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AdminCyan,
                        unfocusedBorderColor = Color(0xFF334155),
                        focusedLabelColor = AdminCyan,
                        unfocusedLabelColor = AdminTextMuted,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_user_password_input")
                )
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = newPassword.trim()
                    if (clean.length < 4) {
                        errorText = "পাসওয়ার্ড কমপক্ষে ৪ অক্ষরের হতে হবে।"
                        return@Button
                    }
                    isSaving = true
                    onConfirm(clean) { ok, err ->
                        isSaving = false
                        if (!ok) {
                            errorText = err ?: "পাসওয়ার্ড পরিবর্তন করা যায়নি।"
                        }
                    }
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = AdminCyan),
                modifier = Modifier.testTag("confirm_reset_user_password_btn")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = Color(0xFF042F2E),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text("Save", color = Color(0xFF042F2E), fontWeight = FontWeight.ExtraBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("বাতিল", color = AdminTextMuted)
            }
        }
    )
}
