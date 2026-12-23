package com.rc.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SecurityUpdateGood
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rc.admin.data.AdminAgentDoc
import com.rc.admin.data.AppUpdateDoc
import com.rc.admin.data.VersionControlDoc
import com.rc.admin.ui.theme.AdminAmber
import com.rc.admin.ui.theme.AdminCyan
import com.rc.admin.ui.theme.AdminEmerald
import com.rc.admin.ui.theme.AdminRed
import com.rc.admin.ui.theme.AdminSurfaceDark
import com.rc.admin.ui.theme.AdminSurfaceElevated
import com.rc.admin.ui.theme.AdminTextMuted

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminAppUpdateSheet(
    currentUpdate: AppUpdateDoc?,
    versionControl: VersionControlDoc,
    agents: List<AdminAgentDoc>,
    isWorking: Boolean,
    isBuildingUpdateApk: Boolean,
    apkPushProgress: Float?,
    onSaveVersionControl: (blockOld: Boolean, minCode: Int, message: String, done: (Boolean, String?) -> Unit) -> Unit,
    onDirectPushBuiltApk: (versionCode: Int, versionName: String, notes: String, mandatory: Boolean, targetAgent: AdminAgentDoc?, done: (Boolean, String?) -> Unit) -> Unit,
    onBuildUniversalApk: (versionName: String, done: (Boolean, String?) -> Unit) -> Unit,
    onPublishManualUrl: (versionCode: Int, versionName: String, apkUrl: String, notes: String, mandatory: Boolean, targetAgentId: String?, targetAgentName: String, done: (Boolean, String?) -> Unit) -> Unit,
    onClearUpdate: (targetAgentId: String?, done: (Boolean, String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var blockOldVersions by remember(versionControl) { mutableStateOf(versionControl.blockOldVersions) }
    var minSupportedCode by remember(versionControl) {
        mutableIntStateOf(versionControl.minSupportedVersionCode.coerceAtLeast(1))
    }
    var blockMessage by remember(versionControl) { mutableStateOf(versionControl.blockMessage) }

    var selectedTargetAgent by remember(currentUpdate?.targetAgentId, agents) {
        mutableStateOf(
            agents.firstOrNull { it.id == currentUpdate?.targetAgentId }
        )
    }
    var versionCodeText by remember(currentUpdate) {
        mutableStateOf((currentUpdate?.versionCode ?: 4).coerceAtLeast(4).toString())
    }
    var versionNameText by remember(currentUpdate) {
        mutableStateOf(
            currentUpdate?.versionName?.takeIf { it.isNotBlank() && (currentUpdate.versionCode >= 4) } ?: "4.0"
        )
    }
    var notesText by remember(currentUpdate) {
        mutableStateOf(
            currentUpdate?.notes?.ifBlank { "নতুন v4.0 আপডেট: অটো-সিঙ্ক ডাটা ব্যাকআপ ও ইন-অ্যাপ ডাইরেক্ট আপডেট।" }
                ?: "নতুন v4.0 আপডেট: অটো-সিঙ্ক ডাটা ব্যাকআপ ও ইন-অ্যাপ ডাইরেক্ট আপডেট।"
        )
    }
    var mandatoryUpdate by remember(currentUpdate) { mutableStateOf(currentUpdate?.mandatory ?: true) }
    var manualUrlText by remember(currentUpdate) {
        val existingUrl = currentUpdate?.apkUrl.orEmpty()
        mutableStateOf(if (existingUrl.startsWith("rcfs://")) "" else existingUrl)
    }

    var localFeedback by remember { mutableStateOf<String?>(null) }
    var localIsError by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AdminCyan,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AdminCyan,
        unfocusedLabelColor = AdminTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AdminCyan
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isWorking && !isBuildingUpdateApk) onDismiss() },
        sheetState = sheetState,
        containerColor = AdminSurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = "App Update & Version Control",
                    tint = AdminCyan,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "App Update & Version Control",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "পুরোনো ভার্সন অফ করুন এবং সরাসরি অ্যাপ থেকেই নতুন APK আপডেট পাঠান",
                        color = AdminTextMuted,
                        fontSize = 11.5.sp
                    )
                }
            }

            if (!localFeedback.isNullOrBlank()) {
                val fg = if (localIsError) AdminRed else AdminEmerald
                Surface(
                    color = fg.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, fg.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = localFeedback!!,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // ─────────── SECTION 1: OLD VERSION CONTROL ───────────
            Surface(
                color = AdminSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    (if (blockOldVersions) AdminRed else AdminEmerald).copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Block Old Versions",
                                tint = if (blockOldVersions) AdminRed else AdminEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "আগের ভার্সনগুলো অফ করুন",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (blockOldVersions) {
                                        "v$minSupportedCode এর নিচের সব ভার্সন ব্লক থাকবে"
                                    } else {
                                        "সব ভার্সন বর্তমানে চালু আছে"
                                    },
                                    color = if (blockOldVersions) Color(0xFFFCA5A5) else AdminTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = blockOldVersions,
                            onCheckedChange = { blockOldVersions = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AdminRed,
                                uncheckedThumbColor = AdminTextMuted
                            ),
                            modifier = Modifier.testTag("switch_block_old_versions")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Minimum Version Code:",
                            color = AdminTextMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { if (minSupportedCode > 1) minSupportedCode-- },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Remove,
                                    contentDescription = "Decrease Minimum Version",
                                    tint = Color.White
                                )
                            }
                            Surface(
                                color = Color(0xFF0F172A),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFF334155))
                            ) {
                                Text(
                                    text = "v$minSupportedCode",
                                    color = AdminCyan,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                            IconButton(
                                onClick = { minSupportedCode++ },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Increase Minimum Version",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = blockMessage,
                        onValueChange = { blockMessage = it },
                        label = { Text("পুরোনো ভার্সন ব্লক মেসেজ") },
                        minLines = 2,
                        maxLines = 3,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveVersionControl(blockOldVersions, minSupportedCode, blockMessage) { ok, msg ->
                                localIsError = !ok
                                localFeedback = msg ?: if (ok) "Version Control সেভ হয়েছে!" else "সেভ করা যায়নি।"
                            }
                        },
                        enabled = !isWorking && apkPushProgress == null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (blockOldVersions) AdminRed else AdminEmerald
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_version_control_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SecurityUpdateGood,
                            contentDescription = null,
                            tint = if (blockOldVersions) Color.White else Color(0xFF042F2E),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (blockOldVersions) {
                                "Apply: < v$minSupportedCode অফ করুন"
                            } else {
                                "Apply: সব ভার্সন চালু রাখুন"
                            },
                            color = if (blockOldVersions) Color.White else Color(0xFF042F2E),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF1E293B))

            // ─────────── SECTION 2: DIRECT NO-LINK UPDATE PUSH ───────────
            Surface(
                color = AdminSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AdminCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "সরাসরি ইন-অ্যাপ আপডেট পুশ (No External Link)",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "নিচের 'Direct Push Built-in APK' চাপলে বিল্ট-ইন v4 APK সরাসরি সার্ভারে আপলোড হয়ে ইউজারদের অ্যাপের ভেতর থেকেই ডাউনলোড ও ইনস্টল হবে।",
                        color = AdminTextMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )

                    if (currentUpdate != null) {
                        val isDirectPush = currentUpdate.apkUrl.startsWith("rcfs://")
                        Surface(
                            color = AdminEmerald.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, AdminEmerald.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✅ Active Update: v${currentUpdate.versionName} (Code ${currentUpdate.versionCode}) • " +
                                    (if (isDirectPush) "Direct In-App Server" else "External Link"),
                                color = AdminEmerald,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(9.dp)
                            )
                        }
                    }

                    Text(
                        text = "Target Users:",
                        color = AdminTextMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedTargetAgent == null,
                            onClick = { selectedTargetAgent = null },
                            label = { Text("All Users (Universal)", fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AdminCyan.copy(alpha = 0.25f),
                                selectedLabelColor = AdminCyan
                            )
                        )
                        agents.forEach { agent ->
                            FilterChip(
                                selected = selectedTargetAgent?.id == agent.id,
                                onClick = { selectedTargetAgent = agent },
                                label = { Text(agent.agentName, fontSize = 11.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AdminEmerald.copy(alpha = 0.25f),
                                    selectedLabelColor = AdminEmerald
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = versionCodeText,
                            onValueChange = { versionCodeText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Version Code") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = versionNameText,
                            onValueChange = { versionNameText = it },
                            label = { Text("Version Name") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text("Update Notes (ইউজারের জন্য)") },
                        minLines = 2,
                        maxLines = 3,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Mandatory Update (Later বাটন লুকাবে)",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = mandatoryUpdate,
                            onCheckedChange = { mandatoryUpdate = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AdminCyan
                            )
                        )
                    }

                    if (apkPushProgress != null) {
                        val pct = (apkPushProgress.coerceIn(0f, 1f) * 100f).toInt()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { apkPushProgress.coerceIn(0f, 1f) },
                                color = AdminCyan,
                                trackColor = Color(0xFF1E293B),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "⏳ বিল্ট-ইন APK সার্ভারে আপলোড হচ্ছে: $pct%",
                                color = AdminCyan,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val code = versionCodeText.trim().toIntOrNull() ?: 4
                            onDirectPushBuiltApk(
                                code,
                                versionNameText.trim().ifBlank { "4.0" },
                                notesText,
                                mandatoryUpdate,
                                selectedTargetAgent
                            ) { ok, err ->
                                localIsError = !ok
                                localFeedback = if (ok) {
                                    "✅ নতুন v${versionNameText.trim()} সরাসরি পুশ সম্পন্ন! ইউজারদের অ্যাপে এখন Update বাটন দেখা যাবে।"
                                } else {
                                    "❌ ${err ?: "আপলোড ব্যর্থ হয়েছে।"}"
                                }
                            }
                        },
                        enabled = !isWorking && !isBuildingUpdateApk && apkPushProgress == null,
                        colors = ButtonDefaults.buttonColors(containerColor = AdminCyan),
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("direct_push_apk_button")
                    ) {
                        if (apkPushProgress != null) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF042F2E)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = "Direct Push APK",
                                tint = Color(0xFF042F2E),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (apkPushProgress != null) {
                                "Pushing APK..."
                            } else {
                                "Direct Push Built-in APK (No Link)"
                            },
                            color = Color(0xFF042F2E),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onBuildUniversalApk(versionNameText.trim().ifBlank { "4.0" }) { ok, msg ->
                                    localIsError = !ok
                                    localFeedback = if (ok) "APK সেভ হয়েছে: $msg" else msg
                                }
                            },
                            enabled = !isBuildingUpdateApk && !isWorking,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AdminAmber.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Build,
                                contentDescription = null,
                                tint = AdminAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Export APK",
                                color = AdminAmber,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                onClearUpdate(selectedTargetAgent?.id) { ok, err ->
                                    localIsError = !ok
                                    localFeedback = if (ok) "পাবলিশ করা আপডেট বন্ধ হয়েছে।" else err
                                }
                            },
                            enabled = !isWorking && apkPushProgress == null,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AdminRed.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = AdminRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Clear Update",
                                color = AdminRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    OutlinedTextField(
                        value = manualUrlText,
                        onValueChange = { manualUrlText = it },
                        label = { Text("Optional External HTTPS URL (v3 Compatibility)") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (manualUrlText.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                val code = versionCodeText.trim().toIntOrNull() ?: 4
                                onPublishManualUrl(
                                    code,
                                    versionNameText.trim().ifBlank { "4.0" },
                                    manualUrlText.trim(),
                                    notesText,
                                    mandatoryUpdate,
                                    selectedTargetAgent?.id,
                                    selectedTargetAgent?.agentName.orEmpty()
                                ) { ok, err ->
                                    localIsError = !ok
                                    localFeedback = if (ok) "✅ External Update Link পাবলিশ হয়েছে!" else err
                                }
                            },
                            enabled = !isWorking,
                            border = BorderStroke(1.dp, AdminEmerald.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = "Publish External Link Only",
                                color = AdminEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
