package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val entryId: String = "",
    val displayName: String = "",
    val agentName: String = "",
    val otpCount: Long = 0L,
    val dateKey: String = ""
)

@Keep
@IgnoreExtraProperties
data class SupportTicketDoc(
    @DocumentId val id: String = "",
    val category: String = CATEGORY_PAYMENT,
    val subject: String = "",
    val message: String = "",
    val senderName: String = "",
    val senderId: String = "",
    val senderTelegram: String = "",
    val senderRole: String = "USER",
    val agentId: String = "",
    val agentName: String = "",
    val adminUid: String = "",
    val screenshotBase64: String = "",
    val status: String = STATUS_OPEN,
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val CATEGORY_PAYMENT = "PAYMENT"
        const val CATEGORY_SCAM = "SCAM"
        const val CATEGORY_OTHER = "OTHER"
        const val STATUS_OPEN = "OPEN"
        const val STATUS_RESOLVED = "RESOLVED"
        const val STATUS_REJECTED = "REJECTED"
    }
}

data class CommunityLinks(
    val tutorialVideoUrl: String = "",
    val newsChannelUrl: String = ""
)

object CommunityManager {
    private const val PREF_COMMUNITY = "rc_community_links"
    private const val KEY_TUTORIAL_URL = "tutorial_video_url"
    private const val KEY_NEWS_URL = "news_channel_url"
    private const val COL_LEADERBOARD = "daily_leaderboard"
    private const val COL_ENTRIES = "entries"
    private const val COL_TICKETS = "support_tickets"

    fun getBusinessDayKey(nowMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(nowMs))
    }

    fun getYesterdayBusinessDayKey(nowMs: Long = System.currentTimeMillis()): String {
        return getBusinessDayKey(nowMs - 86_400_000L)
    }

    fun getCachedLinks(context: Context): CommunityLinks {
        val sp = context.applicationContext.getSharedPreferences(PREF_COMMUNITY, Context.MODE_PRIVATE)
        return CommunityLinks(
            tutorialVideoUrl = sp.getString(KEY_TUTORIAL_URL, "").orEmpty().trim(),
            newsChannelUrl = sp.getString(KEY_NEWS_URL, "").orEmpty().trim()
        )
    }

    private fun cacheLinks(context: Context, tutorialUrl: String, newsUrl: String) {
        context.applicationContext.getSharedPreferences(PREF_COMMUNITY, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TUTORIAL_URL, tutorialUrl.trim())
            .putString(KEY_NEWS_URL, newsUrl.trim())
            .apply()
    }

    fun observeCommunityLinks(context: Context, adminUid: String): Flow<CommunityLinks> = flow {
        val appCtx = context.applicationContext
        val cleanAdmin = adminUid.trim()
        emit(getCachedLinks(appCtx))
        if (cleanAdmin.isEmpty()) return@flow
        val db = FirebaseManager.getFirestore(appCtx)
        emitAll(
            db.collection(K.colAppSettings)
                .document(cleanAdmin)
                .snapshots()
                .map { snap ->
                    val tutorial = AgentLockManager.sanitizeHttpUrl(snap.getString("tutorialVideoUrl").orEmpty())
                    val news = AgentLockManager.sanitizeHttpUrl(snap.getString("newsChannelUrl").orEmpty())
                    cacheLinks(appCtx, tutorial, news)
                    CommunityLinks(tutorialVideoUrl = tutorial, newsChannelUrl = news)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                }
        )
    }

    suspend fun recordDailyOtpForLeaderboard(context: Context, delta: Long = 1L) = withContext(Dispatchers.IO) {
        if (delta <= 0L) return@withContext
        val appCtx = context.applicationContext
        val lock = AgentLockManager.getEffectiveConfig(appCtx)
        val walletUid = UserWalletManager.getLoggedInUserUid(appCtx, lock.agentId)
        val walletName = UserWalletManager.getLoggedInUserName(appCtx, lock.agentId)

        val rawEntryId = when {
            walletUid.isNotBlank() -> "u_${lock.agentId.take(10)}_$walletUid"
            lock.agentId.isNotBlank() -> "ag_${lock.agentId}"
            else -> {
                val sp = appCtx.getSharedPreferences(PREF_COMMUNITY, Context.MODE_PRIVATE)
                val existing = sp.getString("lb_device_id", "").orEmpty()
                if (existing.isNotBlank()) existing
                else {
                    val created = "d_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    sp.edit().putString("lb_device_id", created).apply()
                    created
                }
            }
        }
        val entryId = rawEntryId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80)
        val displayName = when {
            walletName.isNotBlank() -> walletName.take(40)
            lock.agentName.isNotBlank() -> lock.agentName.take(40)
            else -> "User_${entryId.takeLast(4)}"
        }
        val agentName = lock.agentName.ifBlank { "Direct" }.take(40)
        val dateKey = getBusinessDayKey()

        try {
            val db = FirebaseManager.getFirestore(appCtx)
            db.collection(COL_LEADERBOARD)
                .document(dateKey)
                .collection(COL_ENTRIES)
                .document(entryId)
                .set(
                    mapOf(
                        "entryId" to entryId,
                        "displayName" to displayName,
                        "agentName" to agentName,
                        "otpCount" to FieldValue.increment(delta),
                        "dateKey" to dateKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {}
    }

    suspend fun fetchLeaderboardForDay(
        context: Context,
        dateKey: String,
        limit: Long = 10L
    ): Result<List<LeaderboardEntry>> = withContext(Dispatchers.IO) {
        val cleanDate = dateKey.trim().ifBlank { getBusinessDayKey() }
        val maxItems = limit.coerceIn(1L, 50L)
        try {
            val db = FirebaseManager.getFirestore(context.applicationContext)
            val entriesRef = db.collection(COL_LEADERBOARD)
                .document(cleanDate)
                .collection(COL_ENTRIES)
            val snap = try {
                entriesRef
                    .orderBy("otpCount", Query.Direction.DESCENDING)
                    .limit(maxItems)
                    .get()
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                entriesRef.limit(100).get().await()
            }
            val list = snap.documents.mapNotNull { doc ->
                val rawCount = doc.get("otpCount")
                val parsedCount = when (rawCount) {
                    is Number -> rawCount.toLong()
                    is String -> rawCount.trim().toLongOrNull() ?: 0L
                    else -> 0L
                }
                if (parsedCount <= 0L) return@mapNotNull null
                LeaderboardEntry(
                    entryId = doc.id,
                    displayName = doc.getString("displayName")?.takeIf { it.isNotBlank() } ?: doc.id,
                    agentName = doc.getString("agentName").orEmpty(),
                    otpCount = parsedCount,
                    dateKey = doc.getString("dateKey").orEmpty().ifBlank { cleanDate }
                )
            }
                .sortedWith(compareByDescending<LeaderboardEntry> { it.otpCount }.thenBy { it.displayName.lowercase(Locale.US) })
                .take(maxItems.toInt())
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchTodayTop5(context: Context): Result<List<LeaderboardEntry>> {
        return fetchLeaderboardForDay(context, getBusinessDayKey(), limit = 10L)
    }

    fun getLocalSenderId(context: Context): String {
        val appCtx = context.applicationContext
        val lock = AgentLockManager.getEffectiveConfig(appCtx)
        val walletUid = UserWalletManager.getLoggedInUserUid(appCtx, lock.agentId)
        if (walletUid.isNotBlank()) return "u_${lock.agentId}_$walletUid".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80)
        val sp = appCtx.getSharedPreferences(PREF_COMMUNITY, Context.MODE_PRIVATE)
        val saved = sp.getString("ticket_sender_id", "").orEmpty()
        if (saved.isNotBlank()) return saved
        val gen = "t_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        sp.edit().putString("ticket_sender_id", gen).apply()
        return gen
    }

    suspend fun submitSupportTicket(
        context: Context,
        category: String,
        subject: String,
        message: String,
        senderTelegram: String,
        screenshotBase64: String
    ): Result<SupportTicketDoc> = withContext(Dispatchers.IO) {
        val cleanSubject = subject.trim()
        val cleanMsg = message.trim()
        val cleanTg = TelegramUsernameVerifier.normalize(senderTelegram)
        if (cleanSubject.length !in 3..120) {
            return@withContext Result.failure(IllegalArgumentException("বিষয় ৩ থেকে ১২০ অক্ষরের মধ্যে লিখুন।"))
        }
        if (cleanMsg.length !in 5..2000) {
            return@withContext Result.failure(IllegalArgumentException("সমস্যার বিস্তারিত লিখুন (কমপক্ষে ৫ অক্ষর)।"))
        }
        if (screenshotBase64.length > 420_000) {
            return@withContext Result.failure(IllegalArgumentException("স্ক্রিনশট সাইজ অনেক বড়। ছোট ছবি নির্বাচন করুন।"))
        }

        val appCtx = context.applicationContext
        val lock = AgentLockManager.getEffectiveConfig(appCtx)
        val senderId = getLocalSenderId(appCtx)
        val walletName = UserWalletManager.getLoggedInUserName(appCtx, lock.agentId)
        val senderName = walletName.ifBlank { lock.agentName.ifBlank { "User" } }.take(40)
        val safeCategory = when (category.trim().uppercase()) {
            SupportTicketDoc.CATEGORY_SCAM -> SupportTicketDoc.CATEGORY_SCAM
            SupportTicketDoc.CATEGORY_OTHER -> SupportTicketDoc.CATEGORY_OTHER
            else -> SupportTicketDoc.CATEGORY_PAYMENT
        }
        val ticketId = "tk_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val payload = mapOf(
            "category" to safeCategory,
            "subject" to cleanSubject,
            "message" to cleanMsg,
            "senderName" to senderName,
            "senderId" to senderId,
            "senderTelegram" to if (cleanTg.isNotEmpty()) "@$cleanTg" else "",
            "senderRole" to "USER",
            "agentId" to lock.agentId.trim(),
            "agentName" to lock.agentName.trim(),
            "adminUid" to lock.adminUid.trim(),
            "screenshotBase64" to screenshotBase64,
            "status" to SupportTicketDoc.STATUS_OPEN,
            "adminReply" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            val db = FirebaseManager.getFirestore(appCtx)
            db.collection(COL_TICKETS).document(ticketId).set(payload).await()
            Result.success(
                SupportTicketDoc(
                    id = ticketId,
                    category = safeCategory,
                    subject = cleanSubject,
                    message = cleanMsg,
                    senderName = senderName,
                    senderId = senderId,
                    senderTelegram = if (cleanTg.isNotEmpty()) "@$cleanTg" else "",
                    senderRole = "USER",
                    agentId = lock.agentId.trim(),
                    agentName = lock.agentName.trim(),
                    adminUid = lock.adminUid.trim(),
                    screenshotBase64 = screenshotBase64,
                    status = SupportTicketDoc.STATUS_OPEN
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeMyTickets(context: Context): Flow<List<SupportTicketDoc>> = flow {
        val appCtx = context.applicationContext
        val senderId = getLocalSenderId(appCtx)
        val db = FirebaseManager.getFirestore(appCtx)
        emitAll(
            db.collection(COL_TICKETS)
                .whereEqualTo("senderId", senderId)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.documents.map { doc ->
                        SupportTicketDoc(
                            id = doc.id,
                            category = doc.getString("category") ?: SupportTicketDoc.CATEGORY_PAYMENT,
                            subject = doc.getString("subject").orEmpty(),
                            message = doc.getString("message").orEmpty(),
                            senderName = doc.getString("senderName").orEmpty(),
                            senderId = doc.getString("senderId").orEmpty(),
                            senderTelegram = doc.getString("senderTelegram").orEmpty(),
                            senderRole = doc.getString("senderRole") ?: "USER",
                            agentId = doc.getString("agentId").orEmpty(),
                            agentName = doc.getString("agentName").orEmpty(),
                            adminUid = doc.getString("adminUid").orEmpty(),
                            screenshotBase64 = doc.getString("screenshotBase64").orEmpty(),
                            status = doc.getString("status") ?: SupportTicketDoc.STATUS_OPEN,
                            adminReply = doc.getString("adminReply").orEmpty(),
                            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
        )
    }

    suspend fun compressImageUriToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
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
            val rawBitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@withContext Result.failure(IllegalArgumentException("ছবি পড়া যায়নি।"))

            val scale = minOf(
                1f,
                maxDim.toFloat() / maxOf(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
            )
            val scaled = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    rawBitmap,
                    (rawBitmap.width * scale).toInt().coerceAtLeast(1),
                    (rawBitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                rawBitmap
            }

            var quality = 70
            var bytes: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                bytes = baos.toByteArray()
                quality -= 12
            } while (bytes.size > 260_000 && quality >= 25)

            if (scaled !== rawBitmap) scaled.recycle()
            rawBitmap.recycle()

            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            Result.success(encoded)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
