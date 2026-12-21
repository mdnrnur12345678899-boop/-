package com.rc.admin.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rc.admin.data.AdminSupportTicketDoc
import com.rc.admin.ui.theme.AdminAmber
import com.rc.admin.ui.theme.AdminCyan
import com.rc.admin.ui.theme.AdminEmerald
import com.rc.admin.ui.theme.AdminRed
import com.rc.admin.ui.theme.AdminSurfaceDark
import com.rc.admin.ui.theme.AdminSurfaceElevated
import com.rc.admin.ui.theme.AdminTextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportTicketsSheet(
    tickets: List<AdminSupportTicketDoc>,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onSubmitTicket: (
        category: String,
        subject: String,
        message: String,
        senderTelegram: String,
        screenshotBase64: String,
        onDone: (Boolean, String?) -> Unit
    ) -> Unit,
    onResolveTicket: (
        ticketId: String,
        status: String,
        reply: String,
        onDone: (Boolean, String?) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by remember { mutableStateOf(0) } // 0 = Incoming, 1 = Create Ticket
    var category by remember { mutableStateOf(AdminSupportTicketDoc.CATEGORY_PAYMENT) }
    var telegramInput by remember { mutableStateOf("") }
    var subjectInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }
    var screenshotBase64 by remember { mutableStateOf("") }
    var isCompressing by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var fullImageBase64 by remember { mutableStateOf<String?>(null) }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isCompressing = true
            scope.launch {
                val b64 = compressAdminImageUri(context, uri)
                isCompressing = false
                if (b64 != null) screenshotBase64 = b64
            }
        }
    }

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
        onDismissRequest = { if (!isWorking) onDismiss() },
        sheetState = sheetState,
        containerColor = AdminSurfaceDark,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AdminCyan.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = "Support Tickets",
                        tint = AdminCyan,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Support Tickets",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "পেমেন্ট / স্ক্যাম টিকেট দেখুন, রিপ্লাই দিন বা নতুন টিকেট পাঠান",
                        color = AdminTextMuted,
                        fontSize = 11.5.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val openCount = tickets.count { it.status == AdminSupportTicketDoc.STATUS_OPEN }
                Button(
                    onClick = {
                        selectedTab = 0
                        feedbackText = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 0) AdminCyan else AdminSurfaceElevated,
                        contentColor = if (selectedTab == 0) Color(0xFF042F2E) else Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_ticket_tab_incoming")
                ) {
                    Text("Incoming ($openCount Open)", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                }
                Button(
                    onClick = {
                        selectedTab = 1
                        feedbackText = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 1) AdminAmber else AdminSurfaceElevated,
                        contentColor = if (selectedTab == 1) Color(0xFF451A03) else Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_ticket_tab_create")
                ) {
                    Text("Create Ticket", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                }
            }

            if (!feedbackText.isNullOrBlank()) {
                Text(
                    text = feedbackText!!,
                    color = if (feedbackText!!.startsWith("❌")) AdminRed else AdminEmerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (selectedTab == 0) {
                if (tickets.isEmpty()) {
                    Surface(
                        color = AdminSurfaceElevated.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "কোনো টিকেট পাওয়া যায়নি।",
                            color = AdminTextMuted,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else {
                    tickets.forEach { ticket ->
                        var replyDraft by remember(ticket.id, ticket.adminReply) { mutableStateOf(ticket.adminReply) }
                        val statusColor = when (ticket.status) {
                            AdminSupportTicketDoc.STATUS_RESOLVED -> AdminEmerald
                            AdminSupportTicketDoc.STATUS_REJECTED -> AdminRed
                            else -> AdminAmber
                        }
                        val thumb = remember(ticket.screenshotBase64) { decodeBase64Bitmap(ticket.screenshotBase64) }

                        Surface(
                            color = AdminSurfaceElevated.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "[${ticket.category}] ${ticket.subject}",
                                        color = Color.White,
                                        fontSize = 13.5.sp,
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
                                            text = ticket.status,
                                            color = statusColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "From: ${ticket.senderName} (${ticket.senderRole}) ${ticket.senderTelegram}".trim(),
                                    color = AdminCyan,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = ticket.message,
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 12.sp
                                )
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Ticket Screenshot (Tap to zoom)",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { fullImageBase64 = ticket.screenshotBase64 }
                                    )
                                }
                                OutlinedTextField(
                                    value = replyDraft,
                                    onValueChange = { replyDraft = it },
                                    label = { Text("Main Admin Reply") },
                                    singleLine = false,
                                    maxLines = 3,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            onResolveTicket(ticket.id, AdminSupportTicketDoc.STATUS_RESOLVED, replyDraft) { ok, err ->
                                                feedbackText = if (ok) "✅ টিকেট Resolved করা হয়েছে।" else "❌ ${err ?: "আপডেট ব্যর্থ"}"
                                            }
                                        },
                                        enabled = !isWorking,
                                        colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("Resolved", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onResolveTicket(ticket.id, AdminSupportTicketDoc.STATUS_REJECTED, replyDraft) { ok, err ->
                                                feedbackText = if (ok) "✅ টিকেট Rejected করা হয়েছে।" else "❌ ${err ?: "আপডেট ব্যর্থ"}"
                                            }
                                        },
                                        enabled = !isWorking,
                                        border = BorderStroke(1.dp, AdminRed),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Text("Rejected", color = AdminRed, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        AdminSupportTicketDoc.CATEGORY_PAYMENT to "Payment",
                        AdminSupportTicketDoc.CATEGORY_SCAM to "Scam",
                        AdminSupportTicketDoc.CATEGORY_OTHER to "Other"
                    ).forEach { (key, label) ->
                        val active = category == key
                        Surface(
                            color = if (active) AdminCyan.copy(alpha = 0.22f) else AdminSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (active) AdminCyan else Color(0xFF334155)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { category = key }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    color = if (active) Color.White else AdminTextMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = telegramInput,
                    onValueChange = { telegramInput = it },
                    label = { Text("Telegram @username") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subjectInput,
                    onValueChange = { subjectInput = it },
                    label = { Text("Subject / বিষয়") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    label = { Text("Details / বিস্তারিত") },
                    minLines = 3,
                    maxLines = 5,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            pickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isCompressing && !isWorking,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AdminCyan)
                    ) {
                        if (isCompressing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AdminCyan)
                        } else {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = AdminCyan, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (screenshotBase64.isNotBlank()) "Change Screenshot" else "Attach Screenshot",
                            color = AdminCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (screenshotBase64.isNotBlank()) {
                        IconButton(onClick = { screenshotBase64 = "" }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = AdminRed)
                        }
                    }
                }
                val preview = remember(screenshotBase64) { decodeBase64Bitmap(screenshotBase64) }
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                Button(
                    onClick = {
                        onSubmitTicket(category, subjectInput, messageInput, telegramInput, screenshotBase64) { ok, err ->
                            if (ok) {
                                subjectInput = ""
                                messageInput = ""
                                screenshotBase64 = ""
                                feedbackText = "✅ টিকেট Main Admin-এর কাছে পাঠানো হয়েছে।"
                                selectedTab = 0
                            } else {
                                feedbackText = "❌ ${err ?: "পাঠানো যায়নি"}"
                            }
                        }
                    },
                    enabled = !isWorking && !isCompressing,
                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Submit Ticket", color = Color(0xFF042F2E), fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }

    fullImageBase64?.let { b64 ->
        val bmp = remember(b64) { decodeBase64Bitmap(b64) }
        if (bmp != null) {
            Dialog(
                onDismissRequest = { fullImageBase64 = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.94f))
                        .clickable { fullImageBase64 = null },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Full Screenshot",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                    IconButton(
                        onClick = { fullImageBase64 = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .size(48.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }
        }
    }
}

private fun decodeBase64Bitmap(b64: String): Bitmap? {
    if (b64.isBlank()) return null
    return try {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Throwable) {
        null
    }
}

private suspend fun compressAdminImageUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.applicationContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxDim = 720
        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > maxDim * 2 || (bounds.outHeight / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return@withContext null
        val scale = minOf(1f, maxDim.toFloat() / maxOf(raw.width, raw.height).coerceAtLeast(1))
        val scaled = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true)
        } else raw
        var quality = 70
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 12
        } while (bytes.size > 260_000 && quality >= 25)
        if (scaled !== raw) scaled.recycle()
        raw.recycle()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Throwable) {
        null
    }
}
