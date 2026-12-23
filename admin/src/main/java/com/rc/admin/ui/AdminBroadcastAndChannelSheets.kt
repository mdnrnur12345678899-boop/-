package com.rc.admin.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.rc.admin.data.AdminAgentDoc
import com.rc.admin.data.AdminAgentUserDoc
import com.rc.admin.data.AppSettingsDoc
import com.rc.admin.data.AppUpdateDoc
import com.rc.admin.data.BroadcastNoticeDoc
import com.rc.admin.ui.theme.AdminAmber
import com.rc.admin.ui.theme.AdminCyan
import com.rc.admin.ui.theme.AdminEmerald
import com.rc.admin.ui.theme.AdminRed
import com.rc.admin.ui.theme.AdminSurfaceDark
import com.rc.admin.ui.theme.AdminSurfaceElevated
import com.rc.admin.ui.theme.AdminTextMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private fun normalizeAnyUrl(raw: String): String {
    val clean = raw.trim()
    if (clean.isEmpty()) return ""
    val lower = clean.lowercase()
    return when {
        lower.startsWith("https://") || lower.startsWith("http://") -> clean
        clean.startsWith("@") -> "https://t.me/${clean.removePrefix("@").trim()}"
        lower.startsWith("t.me/") || lower.startsWith("telegram.me/") || lower.startsWith("www.") -> "https://$clean"
        clean.contains(".") && !clean.contains(" ") -> "https://$clean"
        else -> clean
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BroadcastNoticesSheet(
    notices: List<BroadcastNoticeDoc>,
    isWorking: Boolean,
    uploadProgress: Float? = null,
    onDismiss: () -> Unit,
    onSendNotice: (title: String, message: String, mediaUrl: String, mediaType: String, mediaUri: Uri?, onDone: (Boolean, String?) -> Unit) -> Unit,
    onDeleteNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var mediaType by remember { mutableStateOf("none") }
    var mediaUrl by remember { mutableStateOf("") }
    var selectedMediaUri by remember { mutableStateOf<Uri?>(null) }
    var selectedMediaLabel by remember { mutableStateOf("") }
    var selectedPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isPreparingMedia by remember { mutableStateOf(false) }
    var useLinkMode by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun queryUriMeta(uri: Uri): String {
        var name = ""
        var size = -1L
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = c.getString(nameIdx).orEmpty()
                    if (sizeIdx >= 0) size = c.getLong(sizeIdx)
                }
            }
        } catch (_: Exception) {}
        val sizeText = if (size > 0L) {
            val mb = size.toDouble() / (1024.0 * 1024.0)
            if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
            else String.format(Locale.US, "%.0f KB", (size.toDouble() / 1024.0).coerceAtLeast(1.0))
        } else ""
        return listOf(name.ifBlank { "Selected File" }, sizeText).filter { it.isNotBlank() }.joinToString(" • ")
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val pickedMeta = queryUriMeta(uri)
            val isVid = mediaType == "video"
            isPreparingMedia = true
            errorText = null
            useLinkMode = false
            mediaUrl = ""
            scope.launch {
                val cachedRes = withContext(Dispatchers.IO) {
                    try {
                        val ext = if (isVid) "mp4" else "jpg"
                        val cacheFile = File(context.cacheDir, "pending_notice_media_${System.currentTimeMillis()}.$ext")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            cacheFile.outputStream().use { output ->
                                input.copyTo(output, bufferSize = 32 * 1024)
                            }
                        }
                        if (cacheFile.exists() && cacheFile.length() > 0L) {
                            val bmp = if (!isVid) {
                                try {
                                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                    BitmapFactory.decodeFile(cacheFile.absolutePath, opts)
                                } catch (_: Exception) { null }
                            } else null
                            Result.success(cacheFile to bmp)
                        } else {
                            Result.failure(IllegalStateException("ফাইলটি কপি করা যায়নি। আবার নির্বাচন করুন।"))
                        }
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
                isPreparingMedia = false
                cachedRes.fold(
                    onSuccess = { (file, bmp) ->
                        selectedMediaUri = Uri.fromFile(file)
                        val mb = file.length().toDouble() / (1024.0 * 1024.0)
                        val realSize = if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
                        else String.format(Locale.US, "%.0f KB", (file.length().toDouble() / 1024.0).coerceAtLeast(1.0))
                        val baseName = pickedMeta.substringBefore(" • ").ifBlank { file.name }
                        selectedMediaLabel = "$baseName • $realSize"
                        selectedPreviewBitmap = bmp
                        errorText = null
                    },
                    onFailure = { err ->
                        selectedMediaUri = null
                        selectedPreviewBitmap = null
                        errorText = err.localizedMessage ?: "ফাইলটি পড়া যায়নি।"
                    }
                )
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AdminAmber,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AdminAmber,
        unfocusedLabelColor = AdminTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AdminAmber,
        focusedContainerColor = AdminSurfaceElevated.copy(alpha = 0.6f),
        unfocusedContainerColor = AdminSurfaceElevated.copy(alpha = 0.35f)
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isWorking) onDismiss() },
        sheetState = sheetState,
        containerColor = AdminSurfaceDark,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AdminAmber.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = AdminAmber,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Live Notice Broadcast",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "এখান থেকে সব ইউজার ফোনে সাথে সাথে নোটিফিকেশন ও পপআপ নোটিশ যাবে",
                        color = AdminTextMuted,
                        fontSize = 12.sp
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorText = null
                },
                label = { Text("Notice Title (Optional)") },
                placeholder = { Text("e.g. Server Update / Important") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("broadcast_notice_title_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = message,
                onValueChange = {
                    message = it
                    errorText = null
                },
                label = { Text("Notice Message *") },
                placeholder = { Text("আপনার বার্তা লিখুন...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("broadcast_notice_message_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "none" to "Text",
                    "image" to "Image",
                    "video" to "Video"
                ).forEach { (typeKey, label) ->
                    val selected = mediaType == typeKey
                    Surface(
                        color = if (selected) AdminAmber.copy(alpha = 0.22f) else AdminSurfaceElevated.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) AdminAmber else Color(0xFF334155)),
                        onClick = {
                            if (mediaType != typeKey) {
                                mediaType = typeKey
                                selectedMediaUri = null
                                selectedMediaLabel = ""
                                selectedPreviewBitmap = null
                                mediaUrl = ""
                                useLinkMode = false
                                errorText = null
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("notice_type_$typeKey")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                color = if (selected) AdminAmber else Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (mediaType == "image" || mediaType == "video") {
                val isVideoMode = mediaType == "video"
                OutlinedButton(
                    onClick = {
                        val visualType = if (isVideoMode) {
                            ActivityResultContracts.PickVisualMedia.VideoOnly
                        } else {
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        }
                        mediaPickerLauncher.launch(PickVisualMediaRequest(visualType))
                    },
                    enabled = !isWorking,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, AdminCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag(if (isVideoMode) "pick_notice_video_button" else "pick_notice_image_button")
                ) {
                    Icon(
                        imageVector = if (isVideoMode) Icons.Filled.Videocam else Icons.Filled.Image,
                        contentDescription = if (isVideoMode) "Pick Video" else "Pick Image",
                        tint = AdminCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isPreparingMedia -> "ফাইল প্রস্তুত হচ্ছে..."
                            isVideoMode -> "ডিভাইস থেকে ভিডিও নিন"
                            else -> "ডিভাইস থেকে ছবি নিন"
                        },
                        color = AdminCyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (selectedMediaUri != null) {
                    Surface(
                        color = AdminSurfaceElevated.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AdminEmerald.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = (if (isVideoMode) "🎬 " else "🖼️ ") + selectedMediaLabel.ifBlank { "Selected" },
                                    color = AdminEmerald,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        selectedMediaUri = null
                                        selectedMediaLabel = ""
                                        selectedPreviewBitmap = null
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear Media",
                                        tint = AdminRed
                                    )
                                }
                            }
                            if (!isVideoMode && selectedPreviewBitmap != null) {
                                Image(
                                    bitmap = selectedPreviewBitmap!!.asImageBitmap(),
                                    contentDescription = "Selected Notice Preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                    }
                }

                if (selectedMediaUri == null) {
                    TextButton(
                        onClick = { useLinkMode = !useLinkMode },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            text = if (useLinkMode) "লিংক অপশন লুকান" else "অথবা URL লিংক ব্যবহার করুন",
                            color = AdminTextMuted,
                            fontSize = 11.5.sp
                        )
                    }
                    if (useLinkMode) {
                        OutlinedTextField(
                            value = mediaUrl,
                            onValueChange = {
                                mediaUrl = it
                                errorText = null
                            },
                            label = {
                                Text(if (isVideoMode) "Video URL (ঐচ্ছিক)" else "Image URL (ঐচ্ছিক)")
                            },
                            placeholder = {
                                Text(if (isVideoMode) "https://youtu.be/... বা .mp4 লিংক" else "https://.../photo.jpg")
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("broadcast_notice_media_url_input"),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors
                        )
                    }
                }
            }

            if (isWorking && uploadProgress != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val pct = (uploadProgress * 100).toInt().coerceIn(0, 100)
                    Text(
                        text = "আপলোড হচ্ছে... $pct%",
                        color = AdminCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    LinearProgressIndicator(
                        progress = { uploadProgress.coerceIn(0f, 1f) },
                        color = AdminCyan,
                        trackColor = Color(0xFF1E293B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText!!,
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = {
                    val pickedUri = if (mediaType == "none") null else selectedMediaUri
                    val cleanMediaUrl = if (mediaType == "none" || pickedUri != null) "" else normalizeAnyUrl(mediaUrl)
                    val cleanMsg = message.trim()
                    if (mediaType != "none" && pickedUri == null && cleanMediaUrl.isEmpty()) {
                        errorText = if (mediaType == "image") {
                            "অনুগ্রহ করে ডিভাইস থেকে একটি ছবি নির্বাচন করুন (অথবা লিংক দিন)।"
                        } else {
                            "অনুগ্রহ করে ডিভাইস থেকে একটি ভিডিও নির্বাচন করুন (অথবা লিংক দিন)।"
                        }
                        return@Button
                    }
                    if (cleanMsg.isEmpty() && mediaType == "none") {
                        errorText = "অনুগ্রহ করে নোটিশ বার্তা লিখুন।"
                        return@Button
                    }
                    val finalMsg = cleanMsg.ifEmpty {
                        if (mediaType == "image") "📷 ছবি নোটিশ" else "🎬 ভিডিও নোটিশ"
                    }
                    onSendNotice(title.trim(), finalMsg, cleanMediaUrl, mediaType, pickedUri) { ok, err ->
                        if (ok) {
                            title = ""
                            message = ""
                            mediaUrl = ""
                            mediaType = "none"
                            selectedMediaUri = null
                            selectedMediaLabel = ""
                            selectedPreviewBitmap = null
                            useLinkMode = false
                        } else {
                            errorText = err ?: "নোটিশ পাঠানো যায়নি।"
                        }
                    }
                },
                enabled = !isWorking,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("send_broadcast_notice_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AdminAmber)
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color(0xFF451A03),
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send Notice",
                        tint = Color(0xFF451A03),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Send Live Notice",
                        color = Color(0xFF451A03),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "পাঠানো নোটিশ সমূহ (${notices.size})",
                color = AdminTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            if (notices.isEmpty()) {
                Surface(
                    color = AdminSurfaceElevated.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF1E293B))
                ) {
                    Text(
                        text = "এখনো কোনো নোটিশ পাঠানো হয়নি।",
                        color = AdminTextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    notices.forEach { item ->
                        Surface(
                            color = AdminSurfaceElevated.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF334155))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (item.title.isNotBlank()) {
                                        Text(
                                            text = item.title,
                                            color = AdminAmber,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = item.message,
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp
                                    )
                                    if (item.mediaUrl.isNotBlank()) {
                                        val isVid = item.mediaType.equals("video", ignoreCase = true) ||
                                            item.noticeType.equals("video", ignoreCase = true)
                                        val isDirect = item.mediaUrl.startsWith("firestore://")
                                        val mediaLabel = when {
                                            isVid && isDirect -> "🎬 Direct Video (Device Upload)"
                                            isDirect -> "🖼️ Direct Image (Device Upload)"
                                            isVid -> "🎬 Video: ${item.mediaUrl}"
                                            else -> "🖼️ Image: ${item.mediaUrl}"
                                        }
                                        Text(
                                            text = mediaLabel,
                                            color = AdminCyan,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val tsMs = (item.createdAt?.seconds?.times(1000L))
                                        ?: item.noticeSeqId
                                    if (tsMs > 0L) {
                                        val timeStr = remember(tsMs) {
                                            SimpleDateFormat("HH:mm 'UTC', dd MMM", Locale.US).apply {
                                                timeZone = TimeZone.getTimeZone("UTC")
                                            }.format(Date(tsMs))
                                        }
                                        Text(
                                            text = timeStr,
                                            color = AdminTextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteNotice(item.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_notice_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete Notice",
                                        tint = AdminRed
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

@Composable
fun GlobalChannelSettingsDialog(
    currentSettings: AppSettingsDoc?,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, url: String, tutorialVideoUrl: String, newsChannelUrl: String, onDone: (Boolean, String?) -> Unit) -> Unit
) {
    var enabled by remember(currentSettings) {
        mutableStateOf(currentSettings?.channelEnabled ?: true)
    }
    var url by remember(currentSettings) {
        mutableStateOf(currentSettings?.channelUrl ?: "")
    }
    var tutorialUrl by remember(currentSettings) {
        mutableStateOf(currentSettings?.tutorialVideoUrl ?: "")
    }
    var newsUrl by remember(currentSettings) {
        mutableStateOf(currentSettings?.newsChannelUrl ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AdminCyan,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AdminCyan,
        unfocusedLabelColor = AdminTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AdminCyan
    )

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        containerColor = AdminSurfaceDark,
        icon = {
            Icon(
                imageVector = Icons.Filled.Link,
                contentDescription = null,
                tint = AdminCyan,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Channels & Tutorial Video",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "সাপোর্ট চ্যানেল, টিউটোরিয়াল ভিডিও ও RC News চ্যানেল লিংক এখান থেকে সেট করুন।",
                    color = AdminTextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Surface(
                    color = AdminSurfaceElevated.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF334155))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (enabled) "Support Channel চালু আছে" else "Support Channel হাইড করা",
                            color = if (enabled) AdminEmerald else AdminRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = enabled,
                            onCheckedChange = {
                                enabled = it
                                errorText = null
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AdminEmerald
                            ),
                            modifier = Modifier.testTag("global_channel_enabled_switch")
                        )
                    }
                }
                if (enabled) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = {
                            url = it
                            errorText = null
                        },
                        label = { Text("Support Method Channel URL") },
                        placeholder = { Text("https://t.me/your_channel") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("global_channel_url_input"),
                        colors = fieldColors
                    )
                }
                OutlinedTextField(
                    value = tutorialUrl,
                    onValueChange = {
                        tutorialUrl = it
                        errorText = null
                    },
                    label = { Text("Tutorial Video URL (অ্যাপ সম্পর্কে জানতে ভিডিও)") },
                    placeholder = { Text("https://youtu.be/... বা https://t.me/...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_tutorial_video_url_input"),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = newsUrl,
                    onValueChange = {
                        newsUrl = it
                        errorText = null
                    },
                    label = { Text("RC News Channel URL") },
                    placeholder = { Text("https://t.me/rc_news") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_news_channel_url_input"),
                    colors = fieldColors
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
                    val cleanUrl = if (enabled) normalizeAnyUrl(url) else ""
                    val cleanTut = normalizeAnyUrl(tutorialUrl)
                    val cleanNews = normalizeAnyUrl(newsUrl)
                    onSave(enabled, cleanUrl, cleanTut, cleanNews) { ok, err ->
                        if (ok) {
                            onDismiss()
                        } else {
                            errorText = err ?: "সেভ করা যায়নি।"
                        }
                    }
                },
                enabled = !isWorking,
                modifier = Modifier.testTag("save_global_channel_button"),
                colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
            ) {
                Text("Save", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isWorking) {
                Text("বাতিল", color = AdminTextMuted)
            }
        }
    )
}

