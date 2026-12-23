package com.rc.admin.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AdminAgentDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val agentName: String = "",
    val stexApiKey: String = "",
    val mkApiKey: String = "",
    val slApiKey: String = "",
    val arzenApiKey: String = "",
    val status: String = STATUS_ACTIVE,
    val portalStatus: String = STATUS_ACTIVE,
    val channelMode: String = CHANNEL_MODE_GLOBAL,
    val channelUrl: String = "",
    val username: String = "",
    val telegramUsername: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val withdrawEnabled: Boolean = true,
    val stexActive: Boolean = true,
    val mkActive: Boolean = true,
    val slActive: Boolean = true,
    val arzenActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isActive: Boolean
        get() = status.equals(STATUS_ACTIVE, ignoreCase = true)

    val isPortalActive: Boolean
        get() = portalStatus.equals(STATUS_ACTIVE, ignoreCase = true)

    fun activePanels(): List<String> = buildList {
        if (stexApiKey.isNotBlank() && stexActive) add("STEX")
        if (mkApiKey.isNotBlank() && mkActive) add("MK Network")
        if (slApiKey.isNotBlank() && slActive) add("SL Virtual")
        if (arzenApiKey.isNotBlank() && arzenActive) add("ArzenSms")
    }

    fun channelSummaryLabel(): String = when (channelMode.trim().uppercase()) {
        CHANNEL_MODE_NONE -> "🚫 Link Hidden"
        CHANNEL_MODE_CUSTOM -> if (channelUrl.isNotBlank()) "🔗 Custom Link" else "🔗 Custom"
        else -> "🌐 Global Link"
    }

    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_BLOCKED = "BLOCKED"
        const val CHANNEL_MODE_GLOBAL = "GLOBAL"
        const val CHANNEL_MODE_CUSTOM = "CUSTOM"
        const val CHANNEL_MODE_NONE = "NONE"
    }
}

@Keep
@IgnoreExtraProperties
data class BroadcastNoticeDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val noticeSeqId: Long = 0L,
    val title: String = "",
    val message: String = "",
    val noticeType: String = "text",
    val mediaUrl: String = "",
    val mediaType: String = "none",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettingsDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val channelEnabled: Boolean = true,
    val channelUrl: String = "",
    val tutorialVideoUrl: String = "",
    val newsChannelUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminSupportTicketDoc(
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

@Keep
@IgnoreExtraProperties
data class AppUpdateDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val versionCode: Int = 4,
    val versionName: String = "4.0",
    val apkUrl: String = "",
    val notes: String = "",
    val mandatory: Boolean = false,
    val targetAgentId: String = "",
    val targetAgentName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VersionControlDoc(
    val blockOldVersions: Boolean = false,
    val minSupportedVersionCode: Int = 4,
    val blockMessage: String = "আপনার অ্যাপটির পুরোনো ভার্সন বন্ধ করা হয়েছে। অনুগ্রহ করে নতুন ভার্সন (v4.0) আপডেট করুন।",
    val updatedAtMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class AdminCredentialsDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val username: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAgentUserDoc(
    val userUid: String = "",
    val userName: String = "",
    val agentId: String = "",
    val agentName: String = "",
    val balance: Double = 0.0,
    val totalEarned: Double = 0.0,
    val totalWithdrawn: Double = 0.0,
    val totalOtps: Long = 0L,
    val customRate: Double? = null,
    val isBlocked: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AdminOtpStatsSummary(
    val dateKey: String = "",
    val totalCount: Long = 0L,
    val stexCount: Long = 0L,
    val mkCount: Long = 0L,
    val slCount: Long = 0L,
    val arzenCount: Long = 0L,
    val perAgentTotals: Map<String, Long> = emptyMap()
)

fun filterAndSortAdminUsers(
    users: List<AdminAgentUserDoc>,
    query: String,
    selectedAgentId: String?
): List<AdminAgentUserDoc> {
    val cleanQuery = query.trim().lowercase()
    val cleanAgentFilter = selectedAgentId?.trim()?.takeIf { it.isNotEmpty() }
    return users.filter { user ->
        val matchesAgent = cleanAgentFilter == null || user.agentId == cleanAgentFilter
        val matchesQuery = cleanQuery.isEmpty() ||
            user.userName.lowercase().contains(cleanQuery) ||
            user.userUid.lowercase().contains(cleanQuery) ||
            user.agentName.lowercase().contains(cleanQuery) ||
            user.agentId.lowercase().contains(cleanQuery)
        matchesAgent && matchesQuery
    }.sortedWith(
        compareByDescending<AdminAgentUserDoc> { it.totalOtps }
            .thenByDescending { it.updatedAt?.seconds ?: 0L }
            .thenBy { it.userName.lowercase() }
    )
}

