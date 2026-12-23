package com.rc.admin.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.rc.admin.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

enum class AdminOpType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: AdminOpType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("AdminFirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

class AdminRepository(private val context: Context) {

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))

    private fun normalizeAnyUrl(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return ""
        val lower = clean.lowercase()
        return when {
            lower.startsWith("rcfs://") -> clean
            lower.startsWith("https://") || lower.startsWith("http://") -> clean
            clean.startsWith("@") -> "https://t.me/${clean.removePrefix("@").trim()}"
            lower.startsWith("t.me/") || lower.startsWith("telegram.me/") || lower.startsWith("www.") -> "https://$clean"
            clean.contains(".") && !clean.contains(" ") -> "https://$clean"
            else -> clean
        }
    }

    private fun isValidHttpUrl(url: String): Boolean {
        val normalized = normalizeAnyUrl(url)
        return normalized.isNotEmpty()
    }

    private fun normalizeChannelOverride(mode: String, rawUrl: String): Result<Pair<String, String>> {
        val cleanMode = when (mode.trim().uppercase()) {
            AdminAgentDoc.CHANNEL_MODE_CUSTOM -> AdminAgentDoc.CHANNEL_MODE_CUSTOM
            AdminAgentDoc.CHANNEL_MODE_NONE -> AdminAgentDoc.CHANNEL_MODE_NONE
            else -> AdminAgentDoc.CHANNEL_MODE_GLOBAL
        }
        val cleanUrl = normalizeAnyUrl(rawUrl)
        return when (cleanMode) {
            AdminAgentDoc.CHANNEL_MODE_CUSTOM -> Result.success(cleanMode to cleanUrl)
            AdminAgentDoc.CHANNEL_MODE_NONE -> Result.success(cleanMode to "")
            else -> Result.success(cleanMode to "")
        }
    }

    fun getBusinessDayKey(nowMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(nowMs))
    }

    private fun isPermissionDenied(e: Throwable): Boolean {
        val ffe = generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return ffe?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    }

    private suspend fun isUsernameTakenByOtherAgent(
        adminUid: String,
        currentAgentId: String,
        cleanUser: String
    ): Boolean {
        if (cleanUser.isEmpty()) return false
        try {
            val dupSnap = db.collection("agent_locks")
                .whereEqualTo("username", cleanUser)
                .limit(5)
                .get()
                .await()
            if (dupSnap.documents.any { it.id != currentAgentId }) return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isPermissionDenied(e)) throw e
        }
        try {
            val ownLocks = db.collection("agent_locks")
                .whereEqualTo("adminUid", adminUid)
                .get()
                .await()
            if (ownLocks.documents.any {
                    it.id != currentAgentId &&
                        it.getString("username").orEmpty().trim().equals(cleanUser, ignoreCase = true)
                }
            ) return true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {}
        try {
            val ownAgents = db.collection("admins").document(adminUid)
                .collection("agents")
                .get()
                .await()
            if (ownAgents.documents.any {
                    it.id != currentAgentId &&
                        it.getString("username").orEmpty().trim().equals(cleanUser, ignoreCase = true)
                }
            ) return true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {}
        return false
    }

    private suspend fun writeAgentDocResilient(
        agentRef: com.google.firebase.firestore.DocumentReference,
        existingSnap: DocumentSnapshot?,
        adminUid: String,
        cleanName: String,
        cleanStex: String,
        cleanMk: String,
        cleanSl: String,
        cleanArzen: String,
        status: String,
        portalStatus: String,
        channelMode: String,
        channelUrl: String,
        cleanUser: String,
        withdrawEnabled: Boolean,
        effStexOn: Boolean,
        effMkOn: Boolean,
        effSlOn: Boolean,
        effArzenOn: Boolean,
        salt: String,
        hash: String,
        updatePasswordFields: Boolean
    ) {
        val isCreate = existingSnap == null || !existingSnap.exists()
        val tiers: List<Map<String, Any?>> = if (isCreate) {
            val base11 = mapOf<String, Any?>(
                "adminUid" to adminUid,
                "agentName" to cleanName,
                "stexApiKey" to cleanStex,
                "mkApiKey" to cleanMk,
                "slApiKey" to cleanSl,
                "arzenApiKey" to cleanArzen,
                "status" to status,
                "channelMode" to channelMode,
                "channelUrl" to channelUrl,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val tier2 = base11 + buildMap {
                put("username", cleanUser)
                put("withdrawEnabled", withdrawEnabled)
                if (salt.isNotBlank() && hash.isNotBlank()) {
                    put("passwordSalt", salt)
                    put("passwordHash", hash)
                }
            }
            val tier1 = tier2 + mapOf(
                "portalStatus" to portalStatus,
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn
            )
            listOf(tier1, tier2, base11)
        } else {
            val baseCore = mapOf<String, Any?>(
                "agentName" to cleanName,
                "stexApiKey" to cleanStex,
                "mkApiKey" to cleanMk,
                "slApiKey" to cleanSl,
                "arzenApiKey" to cleanArzen,
                "channelMode" to channelMode,
                "channelUrl" to channelUrl,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val minimalKeysOnly = mapOf<String, Any?>(
                "agentName" to cleanName,
                "stexApiKey" to cleanStex,
                "mkApiKey" to cleanMk,
                "slApiKey" to cleanSl,
                "arzenApiKey" to cleanArzen,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val tier2 = baseCore + buildMap {
                put("username", cleanUser)
                put("withdrawEnabled", withdrawEnabled)
                if (updatePasswordFields && salt.isNotBlank() && hash.isNotBlank()) {
                    put("passwordSalt", salt)
                    put("passwordHash", hash)
                }
            }
            val tier1 = tier2 + mapOf(
                "portalStatus" to portalStatus,
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn
            )
            listOf(tier1, tier2, baseCore, minimalKeysOnly)
        }

        var lastPermErr: Exception? = null
        for (payload in tiers) {
            try {
                if (isCreate) {
                    agentRef.set(payload).await()
                } else {
                    agentRef.update(payload).await()
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isPermissionDenied(e)) {
                    lastPermErr = e
                } else {
                    throw e
                }
            }
        }
        throw lastPermErr ?: IllegalStateException("এজেন্ট ডকুমেন্ট সেভ করা যায়নি।")
    }

    private suspend fun writeLockDocBestEffort(
        lockRef: com.google.firebase.firestore.DocumentReference,
        existingSnap: DocumentSnapshot?,
        adminUid: String,
        cleanName: String,
        status: String,
        portalStatus: String,
        channelMode: String,
        channelUrl: String,
        cleanUser: String,
        withdrawEnabled: Boolean,
        effStexOn: Boolean,
        effMkOn: Boolean,
        effSlOn: Boolean,
        effArzenOn: Boolean,
        encodedPayload: String,
        salt: String,
        hash: String,
        updatePasswordFields: Boolean,
        telegramUsername: String = ""
    ) {
        val isCreate = existingSnap == null || !existingSnap.exists()
        val tiers: List<Map<String, Any?>> = if (isCreate) {
            val tier6 = mapOf<String, Any?>(
                "adminUid" to adminUid,
                "agentName" to cleanName,
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val tier5 = tier6 + mapOf(
                "channelMode" to channelMode,
                "channelUrl" to channelUrl
            )
            val tier4 = tier5 + mapOf("payload" to encodedPayload)
            val tier3 = tier4 + buildMap {
                put("username", cleanUser)
                if (salt.isNotBlank() && hash.isNotBlank()) {
                    put("passwordSalt", salt)
                    put("passwordHash", hash)
                }
            }
            val tier2 = tier3 + mapOf("withdrawEnabled" to withdrawEnabled)
            val tier1 = tier2 + buildMap {
                put("portalStatus", portalStatus)
                put("stexActive", effStexOn)
                put("mkActive", effMkOn)
                put("slActive", effSlOn)
                put("arzenActive", effArzenOn)
                if (telegramUsername.isNotBlank()) put("telegramUsername", telegramUsername)
            }
            listOf(tier1, tier2, tier3, tier4, tier5, tier6)
        } else {
            val tier5 = mapOf<String, Any?>(
                "agentName" to cleanName,
                "channelMode" to channelMode,
                "channelUrl" to channelUrl,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val tier4 = tier5 + mapOf("payload" to encodedPayload)
            val tier3 = tier4 + buildMap {
                put("username", cleanUser)
                if (updatePasswordFields && salt.isNotBlank() && hash.isNotBlank()) {
                    put("passwordSalt", salt)
                    put("passwordHash", hash)
                }
            }
            val tier2 = tier3 + mapOf("withdrawEnabled" to withdrawEnabled)
            val tier1 = tier2 + buildMap {
                put("stexActive", effStexOn)
                put("mkActive", effMkOn)
                put("slActive", effSlOn)
                put("arzenActive", effArzenOn)
                if (telegramUsername.isNotBlank()) put("telegramUsername", telegramUsername)
            }
            listOf(tier1, tier2, tier3, tier4, tier5)
        }

        for (payload in tiers) {
            try {
                if (isCreate) {
                    lockRef.set(payload).await()
                } else {
                    lockRef.update(payload).await()
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isPermissionDenied(e)) throw e
            }
        }
        Log.w("AdminRepository", "All lockRef write tiers hit PERMISSION_DENIED for ${lockRef.id}; panel_states carries live config.")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeAgents(adminUid: String): Flow<Result<List<AdminAgentDoc>>> {
        val path = "admins/$adminUid/agents"
        return flow {
            val agentsFlow = db.collection("admins")
                .document(adminUid)
                .collection("agents")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminAgentDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }

            val locksFlow: Flow<Map<String, DocumentSnapshot>?> = db.collection("agent_locks")
                .whereEqualTo("adminUid", adminUid)
                .snapshots()
                .map<com.google.firebase.firestore.QuerySnapshot, Map<String, DocumentSnapshot>?> { snap ->
                    snap.documents.associateBy { it.id }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(null)
                }

            val panelStatesMapFlow: Flow<Map<String, DocumentSnapshot>> = agentsFlow
                .map { list -> list.map { it.id } }
                .distinctUntilChanged()
                .flatMapLatest { ids ->
                    if (ids.isEmpty()) {
                        flowOf(emptyMap())
                    } else {
                        val perAgentFlows = ids.map { agId ->
                            db.collection("agents")
                                .document(agId)
                                .collection("rates")
                                .document("panel_states")
                                .snapshots()
                                .map<DocumentSnapshot, Pair<String, DocumentSnapshot?>> { snap ->
                                    agId to (if (snap.exists()) snap else null)
                                }
                                .catch { e ->
                                    if (e is CancellationException) throw e
                                    emit(agId to null)
                                }
                        }
                        combine(perAgentFlows) { pairs ->
                            pairs.mapNotNull { (id, snap) -> if (snap != null) id to snap else null }.toMap()
                        }
                    }
                }

            emitAll(
                combine(agentsFlow, locksFlow, panelStatesMapFlow) { agentList, lockMap, panelMap ->
                    val merged = agentList.map { doc ->
                        val lockSnap = lockMap?.get(doc.id)?.takeIf { it.exists() }
                        val psSnap = panelMap[doc.id]?.takeIf { it.exists() }
                        if (lockSnap == null && psSnap == null) {
                            doc
                        } else {
                            doc.copy(
                                agentName = psSnap?.getString("agentName")?.takeIf { it.isNotBlank() }
                                    ?: lockSnap?.getString("agentName")?.takeIf { it.isNotBlank() }
                                    ?: doc.agentName,
                                status = psSnap?.getString("status")?.takeIf { it.isNotBlank() }
                                    ?: lockSnap?.getString("status")?.takeIf { it.isNotBlank() }
                                    ?: doc.status,
                                portalStatus = psSnap?.getString("portalStatus")?.takeIf { it.isNotBlank() }
                                    ?: lockSnap?.getString("portalStatus")?.takeIf { it.isNotBlank() }
                                    ?: doc.portalStatus,
                                channelMode = psSnap?.getString("channelMode")?.takeIf { it.isNotBlank() }
                                    ?: lockSnap?.getString("channelMode")?.takeIf { it.isNotBlank() }
                                    ?: doc.channelMode,
                                channelUrl = psSnap?.getString("channelUrl")
                                    ?: lockSnap?.getString("channelUrl")
                                    ?: doc.channelUrl,
                                username = psSnap?.getString("username")?.takeIf { it.isNotBlank() }
                                    ?: lockSnap?.getString("username")?.takeIf { it.isNotBlank() }
                                    ?: doc.username,
                                passwordSalt = psSnap?.getString("passwordSalt")?.takeIf { it.isNotBlank() }
                                    ?: lockSnap?.getString("passwordSalt")?.takeIf { it.isNotBlank() }
                                    ?: doc.passwordSalt,
                                passwordHash = psSnap?.getString("passwordHash")?.takeIf { it.isNotBlank() }
                                    ?: lockSnap?.getString("passwordHash")?.takeIf { it.isNotBlank() }
                                    ?: doc.passwordHash,
                                withdrawEnabled = psSnap?.getBoolean("withdrawEnabled")
                                    ?: lockSnap?.getBoolean("withdrawEnabled")
                                    ?: doc.withdrawEnabled,
                                stexActive = psSnap?.getBoolean("stexActive")
                                    ?: lockSnap?.getBoolean("stexActive")
                                    ?: doc.stexActive,
                                mkActive = psSnap?.getBoolean("mkActive")
                                    ?: lockSnap?.getBoolean("mkActive")
                                    ?: doc.mkActive,
                                slActive = psSnap?.getBoolean("slActive")
                                    ?: lockSnap?.getBoolean("slActive")
                                    ?: doc.slActive,
                                arzenActive = psSnap?.getBoolean("arzenActive")
                                    ?: lockSnap?.getBoolean("arzenActive")
                                    ?: doc.arzenActive
                            )
                        }
                    }
                    Result.success(merged)
                }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.LIST, path)
            emit(Result.failure(root))
        }
    }

    suspend fun createAgent(
        adminUid: String,
        agentName: String,
        stexApiKey: String,
        mkApiKey: String,
        slApiKey: String,
        arzenApiKey: String,
        channelMode: String = AdminAgentDoc.CHANNEL_MODE_GLOBAL,
        channelUrl: String = "",
        username: String = "",
        password: String = "",
        withdrawEnabled: Boolean = true,
        stexActive: Boolean = true,
        mkActive: Boolean = true,
        slActive: Boolean = true,
        arzenActive: Boolean = true,
        telegramUsername: String = ""
    ): Result<AdminAgentDoc> = withContext(Dispatchers.IO) {
        val cleanName = agentName.trim()
        if (cleanName.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্টের নাম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val cleanUser = username.trim().lowercase()
        if (cleanUser.isNotEmpty() && cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্ট ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val tgVerify = TelegramUsernameVerifier.verify(telegramUsername)
        if (!tgVerify.isValid) {
            return@withContext Result.failure(
                IllegalArgumentException(tgVerify.errorMessage.ifBlank { "সঠিক Telegram @username ছাড়া অ্যাকাউন্ট খোলা যাবে না।" })
            )
        }
        val verifiedTg = "@${tgVerify.normalizedUsername}"
        val channelPair = normalizeChannelOverride(channelMode, channelUrl).getOrElse {
            return@withContext Result.failure(it)
        }
        val cleanStex = stexApiKey.trim()
        val cleanMk = mkApiKey.trim()
        val cleanSl = slApiKey.trim()
        val cleanArzen = arzenApiKey.trim()
        val effStexOn = stexActive && cleanStex.isNotBlank()
        val effMkOn = mkActive && cleanMk.isNotBlank()
        val effSlOn = slActive && cleanSl.isNotBlank()
        val effArzenOn = arzenActive && cleanArzen.isNotBlank()
        val hashed = if (password.isNotBlank()) PasswordHasher.hashNewPassword(password) else null

        val agentId = "ag_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val agentPath = "admins/$adminUid/agents/$agentId"
        try {
            if (isUsernameTakenByOtherAgent(adminUid, agentId, cleanUser)) {
                return@withContext Result.failure(
                    IllegalStateException("এই ইউজারনেমটি (@$cleanUser) অন্য এজেন্ট ব্যবহার করছে। আলাদা ইউজারনেম দিন।")
                )
            }
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)
            val panelStatesRef = db.collection("agents").document(agentId)
                .collection("rates").document("panel_states")

            val encodedPayload = com.rc.admin.apk.AgentApkBuilder.encodePayload(
                stex = cleanStex,
                mk = cleanMk,
                sl = cleanSl,
                arzen = cleanArzen,
                agentId = agentId,
                channelMode = channelPair.first,
                channelUrl = channelPair.second,
                withdrawEnabled = withdrawEnabled,
                stexOn = effStexOn,
                mkOn = effMkOn,
                slOn = effSlOn,
                arzenOn = effArzenOn
            )

            val panelStatesPayload = mutableMapOf<String, Any?>(
                "adminUid" to adminUid,
                "agentName" to cleanName,
                "status" to AdminAgentDoc.STATUS_ACTIVE,
                "portalStatus" to AdminAgentDoc.STATUS_ACTIVE,
                "channelMode" to channelPair.first,
                "channelUrl" to channelPair.second,
                "username" to cleanUser,
                "telegramUsername" to verifiedTg,
                "withdrawEnabled" to withdrawEnabled,
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn,
                "payload" to encodedPayload,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hashed != null) {
                panelStatesPayload["passwordSalt"] = hashed.saltBase64
                panelStatesPayload["passwordHash"] = hashed.hashBase64
            }
            panelStatesRef.set(panelStatesPayload, SetOptions.merge()).await()

            writeAgentDocResilient(
                agentRef = agentRef,
                existingSnap = null,
                adminUid = adminUid,
                cleanName = cleanName,
                cleanStex = cleanStex,
                cleanMk = cleanMk,
                cleanSl = cleanSl,
                cleanArzen = cleanArzen,
                status = AdminAgentDoc.STATUS_ACTIVE,
                portalStatus = AdminAgentDoc.STATUS_ACTIVE,
                channelMode = channelPair.first,
                channelUrl = channelPair.second,
                cleanUser = cleanUser,
                withdrawEnabled = withdrawEnabled,
                effStexOn = effStexOn,
                effMkOn = effMkOn,
                effSlOn = effSlOn,
                effArzenOn = effArzenOn,
                salt = hashed?.saltBase64 ?: "",
                hash = hashed?.hashBase64 ?: "",
                updatePasswordFields = hashed != null
            )

            writeLockDocBestEffort(
                lockRef = lockRef,
                existingSnap = null,
                adminUid = adminUid,
                cleanName = cleanName,
                status = AdminAgentDoc.STATUS_ACTIVE,
                portalStatus = AdminAgentDoc.STATUS_ACTIVE,
                channelMode = channelPair.first,
                channelUrl = channelPair.second,
                cleanUser = cleanUser,
                withdrawEnabled = withdrawEnabled,
                effStexOn = effStexOn,
                effMkOn = effMkOn,
                effSlOn = effSlOn,
                effArzenOn = effArzenOn,
                encodedPayload = encodedPayload,
                salt = hashed?.saltBase64 ?: "",
                hash = hashed?.hashBase64 ?: "",
                updatePasswordFields = hashed != null,
                telegramUsername = verifiedTg
            )

            Result.success(
                AdminAgentDoc(
                    id = agentId,
                    adminUid = adminUid,
                    agentName = cleanName,
                    stexApiKey = cleanStex,
                    mkApiKey = cleanMk,
                    slApiKey = cleanSl,
                    arzenApiKey = cleanArzen,
                    status = AdminAgentDoc.STATUS_ACTIVE,
                    portalStatus = AdminAgentDoc.STATUS_ACTIVE,
                    channelMode = channelPair.first,
                    channelUrl = channelPair.second,
                    username = cleanUser,
                    passwordSalt = hashed?.saltBase64 ?: "",
                    passwordHash = hashed?.hashBase64 ?: "",
                    withdrawEnabled = withdrawEnabled,
                    stexActive = effStexOn,
                    mkActive = effMkOn,
                    slActive = effSlOn,
                    arzenActive = effArzenOn
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.CREATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun updateAgent(
        adminUid: String,
        agentId: String,
        agentName: String,
        stexApiKey: String,
        mkApiKey: String,
        slApiKey: String,
        arzenApiKey: String,
        channelMode: String = AdminAgentDoc.CHANNEL_MODE_GLOBAL,
        channelUrl: String = "",
        username: String = "",
        password: String = "",
        withdrawEnabled: Boolean = true,
        stexActive: Boolean = true,
        mkActive: Boolean = true,
        slActive: Boolean = true,
        arzenActive: Boolean = true,
        telegramUsername: String = ""
    ): Result<AdminAgentDoc> = withContext(Dispatchers.IO) {
        val cleanName = agentName.trim()
        if (cleanName.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্টের নাম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val cleanUser = username.trim().lowercase()
        if (cleanUser.isNotEmpty() && cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্ট ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val verifiedTg = if (telegramUsername.isNotBlank()) {
            val tgCheck = TelegramUsernameVerifier.verify(telegramUsername)
            if (!tgCheck.isValid) {
                return@withContext Result.failure(
                    IllegalArgumentException(tgCheck.errorMessage.ifBlank { "সঠিক Telegram @username দিন।" })
                )
            }
            "@${tgCheck.normalizedUsername}"
        } else {
            ""
        }
        val channelPair = normalizeChannelOverride(channelMode, channelUrl).getOrElse {
            return@withContext Result.failure(it)
        }
        val cleanStex = stexApiKey.trim()
        val cleanMk = mkApiKey.trim()
        val cleanSl = slApiKey.trim()
        val cleanArzen = arzenApiKey.trim()
        val effStexOn = stexActive && cleanStex.isNotBlank()
        val effMkOn = mkActive && cleanMk.isNotBlank()
        val effSlOn = slActive && cleanSl.isNotBlank()
        val effArzenOn = arzenActive && cleanArzen.isNotBlank()
        val hashed = if (password.isNotBlank()) PasswordHasher.hashNewPassword(password) else null
        val agentPath = "admins/$adminUid/agents/$agentId"

        try {
            if (isUsernameTakenByOtherAgent(adminUid, agentId, cleanUser)) {
                return@withContext Result.failure(
                    IllegalStateException("এই ইউজারনেমটি (@$cleanUser) অন্য এজেন্ট ব্যবহার করছে। আলাদা ইউজারনেম দিন।")
                )
            }
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)
            val panelStatesRef = db.collection("agents").document(agentId)
                .collection("rates").document("panel_states")

            val existingAgentSnap = agentRef.get().await()
            val existingLockSnap = try {
                lockRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val existingPsSnap = try {
                panelStatesRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val preservedStatus = existingPsSnap?.getString("status")?.takeIf { it.isNotBlank() }
                ?: existingLockSnap?.getString("status")?.takeIf { it.isNotBlank() }
                ?: existingAgentSnap.getString("status")?.takeIf { it.isNotBlank() }
                ?: AdminAgentDoc.STATUS_ACTIVE
            val preservedPortalStatus = existingPsSnap?.getString("portalStatus")?.takeIf { it.isNotBlank() }
                ?: existingLockSnap?.getString("portalStatus")?.takeIf { it.isNotBlank() }
                ?: existingAgentSnap.getString("portalStatus")?.takeIf { it.isNotBlank() }
                ?: AdminAgentDoc.STATUS_ACTIVE
            val existingSalt = existingPsSnap?.getString("passwordSalt")?.takeIf { it.isNotBlank() }
                ?: existingLockSnap?.getString("passwordSalt")?.takeIf { it.isNotBlank() }
                ?: existingAgentSnap.getString("passwordSalt").orEmpty()
            val existingHash = existingPsSnap?.getString("passwordHash")?.takeIf { it.isNotBlank() }
                ?: existingLockSnap?.getString("passwordHash")?.takeIf { it.isNotBlank() }
                ?: existingAgentSnap.getString("passwordHash").orEmpty()
            val finalSalt = hashed?.saltBase64 ?: existingSalt
            val finalHash = hashed?.hashBase64 ?: existingHash

            val encodedPayload = com.rc.admin.apk.AgentApkBuilder.encodePayload(
                stex = cleanStex,
                mk = cleanMk,
                sl = cleanSl,
                arzen = cleanArzen,
                agentId = agentId,
                channelMode = channelPair.first,
                channelUrl = channelPair.second,
                withdrawEnabled = withdrawEnabled,
                stexOn = effStexOn,
                mkOn = effMkOn,
                slOn = effSlOn,
                arzenOn = effArzenOn
            )

            val panelStatesPayload = mutableMapOf<String, Any?>(
                "adminUid" to adminUid,
                "agentName" to cleanName,
                "status" to preservedStatus,
                "portalStatus" to preservedPortalStatus,
                "channelMode" to channelPair.first,
                "channelUrl" to channelPair.second,
                "username" to cleanUser,
                "telegramUsername" to verifiedTg,
                "withdrawEnabled" to withdrawEnabled,
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn,
                "payload" to encodedPayload,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (finalSalt.isNotBlank() && finalHash.isNotBlank()) {
                panelStatesPayload["passwordSalt"] = finalSalt
                panelStatesPayload["passwordHash"] = finalHash
            }
            panelStatesRef.set(panelStatesPayload, SetOptions.merge()).await()

            writeAgentDocResilient(
                agentRef = agentRef,
                existingSnap = existingAgentSnap,
                adminUid = adminUid,
                cleanName = cleanName,
                cleanStex = cleanStex,
                cleanMk = cleanMk,
                cleanSl = cleanSl,
                cleanArzen = cleanArzen,
                status = preservedStatus,
                portalStatus = preservedPortalStatus,
                channelMode = channelPair.first,
                channelUrl = channelPair.second,
                cleanUser = cleanUser,
                withdrawEnabled = withdrawEnabled,
                effStexOn = effStexOn,
                effMkOn = effMkOn,
                effSlOn = effSlOn,
                effArzenOn = effArzenOn,
                salt = finalSalt,
                hash = finalHash,
                updatePasswordFields = hashed != null
            )

            writeLockDocBestEffort(
                lockRef = lockRef,
                existingSnap = existingLockSnap,
                adminUid = adminUid,
                cleanName = cleanName,
                status = preservedStatus,
                portalStatus = preservedPortalStatus,
                channelMode = channelPair.first,
                channelUrl = channelPair.second,
                cleanUser = cleanUser,
                withdrawEnabled = withdrawEnabled,
                effStexOn = effStexOn,
                effMkOn = effMkOn,
                effSlOn = effSlOn,
                effArzenOn = effArzenOn,
                encodedPayload = encodedPayload,
                salt = finalSalt,
                hash = finalHash,
                updatePasswordFields = hashed != null,
                telegramUsername = verifiedTg
            )

            Result.success(
                AdminAgentDoc(
                    id = agentId,
                    adminUid = adminUid,
                    agentName = cleanName,
                    stexApiKey = cleanStex,
                    mkApiKey = cleanMk,
                    slApiKey = cleanSl,
                    arzenApiKey = cleanArzen,
                    status = preservedStatus,
                    portalStatus = preservedPortalStatus,
                    channelMode = channelPair.first,
                    channelUrl = channelPair.second,
                    username = cleanUser,
                    passwordSalt = finalSalt,
                    passwordHash = finalHash,
                    withdrawEnabled = withdrawEnabled,
                    stexActive = effStexOn,
                    mkActive = effMkOn,
                    slActive = effSlOn,
                    arzenActive = effArzenOn
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun setAgentPanelStates(
        adminUid: String,
        agent: AdminAgentDoc,
        stexActive: Boolean,
        mkActive: Boolean,
        slActive: Boolean,
        arzenActive: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val effStexOn = stexActive && agent.stexApiKey.isNotBlank()
        val effMkOn = mkActive && agent.mkApiKey.isNotBlank()
        val effSlOn = slActive && agent.slApiKey.isNotBlank()
        val effArzenOn = arzenActive && agent.arzenApiKey.isNotBlank()
        val lockPath = "agent_locks/${agent.id}"
        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agent.id)
            val lockRef = db.collection("agent_locks").document(agent.id)
            val panelStatesRef = db.collection("agents").document(agent.id)
                .collection("rates").document("panel_states")
            val encodedPayload = com.rc.admin.apk.AgentApkBuilder.encodePayload(
                stex = agent.stexApiKey,
                mk = agent.mkApiKey,
                sl = agent.slApiKey,
                arzen = agent.arzenApiKey,
                agentId = agent.id,
                channelMode = agent.channelMode,
                channelUrl = agent.channelUrl,
                withdrawEnabled = agent.withdrawEnabled,
                stexOn = effStexOn,
                mkOn = effMkOn,
                slOn = effSlOn,
                arzenOn = effArzenOn
            )
            val panelStatesPayload = mutableMapOf<String, Any?>(
                "adminUid" to adminUid,
                "agentName" to agent.agentName.ifBlank { "Agent" },
                "status" to agent.status.ifBlank { AdminAgentDoc.STATUS_ACTIVE },
                "portalStatus" to agent.portalStatus.ifBlank { AdminAgentDoc.STATUS_ACTIVE },
                "channelMode" to agent.channelMode.ifBlank { AdminAgentDoc.CHANNEL_MODE_GLOBAL },
                "channelUrl" to agent.channelUrl,
                "username" to agent.username,
                "withdrawEnabled" to agent.withdrawEnabled,
                "stexActive" to effStexOn,
                "mkActive" to effMkOn,
                "slActive" to effSlOn,
                "arzenActive" to effArzenOn,
                "payload" to encodedPayload,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (agent.passwordSalt.isNotBlank() && agent.passwordHash.isNotBlank()) {
                panelStatesPayload["passwordSalt"] = agent.passwordSalt
                panelStatesPayload["passwordHash"] = agent.passwordHash
            }
            panelStatesRef.set(panelStatesPayload, SetOptions.merge()).await()

            val lockSnap = try { lockRef.get().await() } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            if (lockSnap != null && lockSnap.exists()) {
                val fullLockUpdates = mapOf(
                    "stexActive" to effStexOn,
                    "mkActive" to effMkOn,
                    "slActive" to effSlOn,
                    "arzenActive" to effArzenOn,
                    "payload" to encodedPayload,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val payloadOnlyLockUpdates = mapOf(
                    "payload" to encodedPayload,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                try {
                    lockRef.update(fullLockUpdates).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (isPermissionDenied(e)) {
                        try { lockRef.update(payloadOnlyLockUpdates).await() } catch (ce: CancellationException) { throw ce } catch (_: Exception) {}
                    }
                }
            } else {
                try {
                    writeLockDocBestEffort(
                        lockRef = lockRef,
                        existingSnap = lockSnap,
                        adminUid = adminUid,
                        cleanName = agent.agentName.ifBlank { "Agent" },
                        status = agent.status.ifBlank { AdminAgentDoc.STATUS_ACTIVE },
                        portalStatus = agent.portalStatus.ifBlank { AdminAgentDoc.STATUS_ACTIVE },
                        channelMode = agent.channelMode.ifBlank { AdminAgentDoc.CHANNEL_MODE_GLOBAL },
                        channelUrl = agent.channelUrl,
                        cleanUser = agent.username,
                        withdrawEnabled = agent.withdrawEnabled,
                        effStexOn = effStexOn,
                        effMkOn = effMkOn,
                        effSlOn = effSlOn,
                        effArzenOn = effArzenOn,
                        encodedPayload = encodedPayload,
                        salt = agent.passwordSalt,
                        hash = agent.passwordHash,
                        updatePasswordFields = agent.passwordSalt.isNotBlank() && agent.passwordHash.isNotBlank()
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {}
            }

            try {
                agentRef.update(
                    mapOf(
                        "stexActive" to effStexOn,
                        "mkActive" to effMkOn,
                        "slActive" to effSlOn,
                        "arzenActive" to effArzenOn,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isPermissionDenied(e)) {
                    try {
                        agentRef.update(mapOf("updatedAt" to FieldValue.serverTimestamp())).await()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {}
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, lockPath)
            Result.failure(e)
        }
    }

    suspend fun setAgentBlockStates(
        adminUid: String,
        agentId: String,
        blockWorkerApp: Boolean,
        blockAgentPortal: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val newAppStatus = if (blockWorkerApp) AdminAgentDoc.STATUS_BLOCKED else AdminAgentDoc.STATUS_ACTIVE
        val newPortalStatus = if (blockAgentPortal) AdminAgentDoc.STATUS_BLOCKED else AdminAgentDoc.STATUS_ACTIVE
        val agentPath = "admins/$adminUid/agents/$agentId"
        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)
            val panelStatesRef = db.collection("agents").document(agentId)
                .collection("rates").document("panel_states")

            panelStatesRef.set(
                mapOf(
                    "status" to newAppStatus,
                    "portalStatus" to newPortalStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            val fullUpdates = mapOf(
                "status" to newAppStatus,
                "portalStatus" to newPortalStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val appStatusOnly = mapOf(
                "status" to newAppStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            try {
                val agentSnap = agentRef.get().await()
                if (agentSnap.exists()) {
                    try {
                        agentRef.update(fullUpdates).await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isPermissionDenied(e)) {
                            try { agentRef.update(appStatusOnly).await() } catch (ce: CancellationException) { throw ce } catch (_: Exception) {}
                        } else throw e
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isPermissionDenied(e)) throw e
            }

            try {
                val lockSnap = lockRef.get().await()
                if (lockSnap.exists()) {
                    try {
                        lockRef.update(fullUpdates).await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isPermissionDenied(e)) {
                            try { lockRef.update(appStatusOnly).await() } catch (ce: CancellationException) { throw ce } catch (_: Exception) {}
                        } else throw e
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isPermissionDenied(e)) throw e
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAgent(
        adminUid: String,
        agentId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val agentPath = "admins/$adminUid/agents/$agentId"
        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)
            val panelStatesRef = db.collection("agents").document(agentId)
                .collection("rates").document("panel_states")

            val agentSnap = agentRef.get().await()
            if (agentSnap.exists()) {
                agentRef.delete().await()
            }
            try {
                val lockSnap = lockRef.get().await()
                if (lockSnap.exists()) {
                    lockRef.delete().await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isPermissionDenied(e)) throw e
            }
            try {
                panelStatesRef.delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {}
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.DELETE, agentPath)
            Result.failure(e)
        }
    }

    fun observeBroadcastNotices(adminUid: String): Flow<Result<List<BroadcastNoticeDoc>>> {
        val path = "broadcast_notices"
        return flow {
            emitAll(
                db.collection("broadcast_notices")
                    .orderBy("noticeSeqId", Query.Direction.DESCENDING)
                    .limit(50)
                    .snapshots()
                    .map { snap ->
                        val items = snap.toObjects(
                            BroadcastNoticeDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).filter { it.adminUid == adminUid }
                        Result.success(items)
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.LIST, path)
            emit(Result.failure(root))
        }
    }

    private fun readAllBytesFromUriOrFile(uri: Uri): ByteArray {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val f = File(uri.path!!)
            if (f.exists() && f.length() > 0L) return f.readBytes()
        }
        return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("ফাইলটি পড়া যায়নি। আবার নির্বাচন করুন।")
    }

    private fun compressImageUriToJpegBytes(uri: Uri): ByteArray {
        val rawBytes = readAllBytesFromUriOrFile(uri)
        if (rawBytes.isEmpty()) {
            throw IllegalArgumentException("ছবিটি খালি। আবার নির্বাচন করুন।")
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxDim / sampleSize > 1280) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: throw IllegalArgumentException("ছবিটি ডিকোড করা যায়নি। অন্য ছবি নির্বাচন করুন।")

        val scaledBitmap = if (maxOf(rawBitmap.width, rawBitmap.height) > 1080) {
            val scale = 1080f / maxOf(rawBitmap.width, rawBitmap.height).toFloat()
            val nw = (rawBitmap.width * scale).toInt().coerceAtLeast(1)
            val nh = (rawBitmap.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rawBitmap, nw, nh, true).also {
                if (it !== rawBitmap) rawBitmap.recycle()
            }
        } else {
            rawBitmap
        }

        try {
            val qualities = listOf(78, 65, 52, 40)
            for (q in qualities) {
                val out = ByteArrayOutputStream()
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
                val bytes = out.toByteArray()
                if (bytes.size <= 450_000 || q == qualities.last()) {
                    return bytes
                }
            }
            val out = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 40, out)
            return out.toByteArray()
        } finally {
            scaledBitmap.recycle()
        }
    }

    private fun copyUriToTempFile(uri: Uri, prefix: String, ext: String): File {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val existing = File(uri.path!!)
            if (existing.exists() && existing.length() > 0L) return existing
        }
        val tmp = File(context.cacheDir, "${prefix}_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            tmp.outputStream().use { output ->
                input.copyTo(output, bufferSize = 32 * 1024)
            }
        } ?: throw IllegalArgumentException("ফাইলটি পড়া যায়নি। আবার নির্বাচন করুন।")
        if (!tmp.exists() || tmp.length() == 0L) {
            throw IllegalArgumentException("নির্বাচিত ফাইলটি খালি।")
        }
        return tmp
    }

    private suspend fun deleteMediaChunksBestEffort(noticeId: String) {
        try {
            val col = db.collection("broadcast_media").document(noticeId).collection("chunks")
            val snap = col.get().await()
            for (doc in snap.documents) {
                try { doc.reference.delete().await() } catch (_: Exception) {}
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {}
    }

    private suspend fun uploadNoticeMediaChunks(
        adminUid: String,
        noticeId: String,
        mediaUri: Uri,
        isVideo: Boolean,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var tempVideoFile: File? = null
        try {
            onProgress(0.04f)
            val col = db.collection("broadcast_media").document(noticeId).collection("chunks")
            if (!isVideo) {
                val compressedBytes = compressImageUriToJpegBytes(mediaUri)
                val b64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
                val chunkPayload = mapOf(
                    "adminUid" to adminUid,
                    "chunkIndex" to 0,
                    "totalChunks" to 1,
                    "data" to b64,
                    "mediaType" to "image",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                col.document("0").set(chunkPayload).await()
                onProgress(0.96f)
                return@withContext Result.success(Unit)
            }

            // Fast parallel chunked upload for videos (660 KB raw -> ~880 KB Base64, 8 concurrent writes per wave, up to 400 chunks ≈ 264 MB)
            val isAlreadyLocalFile = mediaUri.scheme == "file" && !mediaUri.path.isNullOrBlank()
            val videoFile = if (isAlreadyLocalFile) File(mediaUri.path!!) else copyUriToTempFile(mediaUri, "upload_vid", "mp4").also { tempVideoFile = it }
            val totalBytes = videoFile.length()
            if (totalBytes <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("নির্বাচিত ভিডিও ফাইলটি খালি।"))
            }
            val rawChunkSize = 660_000 // ~880 KB Base64 (safely under Firestore 900KB rule & 1MB doc limit)
            val totalChunks = ((totalBytes + rawChunkSize - 1L) / rawChunkSize).toInt().coerceAtLeast(1)
            if (totalChunks > 400) {
                return@withContext Result.failure(IllegalArgumentException("ভিডিও ফাইলটি ২৬০ MB এর বেশি। একটু ছোট ভিডিও দিন।"))
            }

            val parallelBatchSize = 8
            val uploadedCount = AtomicInteger(0)
            FileInputStream(videoFile).use { fis ->
                var nextIdx = 0
                while (nextIdx < totalChunks) {
                    val batchItems = ArrayList<Pair<Int, String>>(parallelBatchSize)
                    while (batchItems.size < parallelBatchSize && nextIdx < totalChunks) {
                        val buffer = ByteArray(rawChunkSize)
                        var filled = 0
                        while (filled < rawChunkSize) {
                            val read = fis.read(buffer, filled, rawChunkSize - filled)
                            if (read <= 0) break
                            filled += read
                        }
                        if (filled <= 0) {
                            nextIdx = totalChunks
                            break
                        }
                        val chunkBytes = if (filled == rawChunkSize) buffer else buffer.copyOf(filled)
                        val b64 = Base64.encodeToString(chunkBytes, Base64.NO_WRAP)
                        batchItems.add(nextIdx to b64)
                        nextIdx++
                    }
                    if (batchItems.isEmpty()) break

                    coroutineScope {
                        batchItems.map { (idx, b64) ->
                            async(Dispatchers.IO) {
                                val chunkPayload = mapOf(
                                    "adminUid" to adminUid,
                                    "chunkIndex" to idx,
                                    "totalChunks" to totalChunks,
                                    "data" to b64,
                                    "mediaType" to "video",
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                                var lastErr: Exception? = null
                                for (attempt in 0 until 3) {
                                    try {
                                        col.document(idx.toString()).set(chunkPayload).await()
                                        lastErr = null
                                        break
                                    } catch (ce: CancellationException) {
                                        throw ce
                                    } catch (e: Exception) {
                                        lastErr = e
                                        if (attempt < 2) delay(350L * (attempt + 1))
                                    }
                                }
                                if (lastErr != null) throw lastErr
                                val done = uploadedCount.incrementAndGet()
                                onProgress((done.toFloat() / totalChunks.toFloat()).coerceIn(0.05f, 0.96f))
                            }
                        }.awaitAll()
                    }
                }
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            deleteMediaChunksBestEffort(noticeId)
            throw ce
        } catch (e: Exception) {
            deleteMediaChunksBestEffort(noticeId)
            handleFirestoreError(e, AdminOpType.CREATE, "broadcast_media/$noticeId/chunks")
            Result.failure(e)
        } finally {
            try { tempVideoFile?.delete() } catch (_: Exception) {}
        }
    }

    suspend fun sendBroadcastNotice(
        adminUid: String,
        title: String,
        message: String,
        mediaUrl: String = "",
        mediaType: String = "none",
        mediaUri: Uri? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<BroadcastNoticeDoc> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val isMediaRequested = mediaType.trim().lowercase() in setOf("image", "photo", "video")
        val isVideo = mediaType.trim().lowercase() == "video"
        val cleanExternalUrl = if (mediaUri == null && isMediaRequested) normalizeAnyUrl(mediaUrl) else ""
        val noticeId = "nt_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val effectiveMediaType = when {
            mediaUri != null && isVideo -> "video"
            mediaUri != null -> "image"
            isMediaRequested && cleanExternalUrl.isNotEmpty() -> if (isVideo) "video" else "image"
            mediaType.trim().lowercase() == "text" -> "text"
            else -> "none"
        }
        val effectiveMediaUrl = when {
            mediaUri != null -> "firestore://$noticeId"
            cleanExternalUrl.isNotEmpty() -> cleanExternalUrl
            else -> ""
        }
        val cleanNoticeType = when (effectiveMediaType) {
            "image" -> "photo"
            "video" -> "video"
            else -> "text"
        }
        val cleanMessage = message.trim().ifEmpty {
            when (effectiveMediaType) {
                "image" -> "📷 ছবি নোটিশ"
                "video" -> "🎬 ভিডিও নোটিশ"
                else -> ""
            }
        }
        if (cleanTitle.length > 100) {
            return@withContext Result.failure(IllegalArgumentException("নোটিশ টাইটেল সর্বোচ্চ ১০০ অক্ষরের হতে হবে।"))
        }
        if (cleanMessage.isEmpty() || cleanMessage.length > 2000) {
            return@withContext Result.failure(IllegalArgumentException("নোটিশ বার্তা ১ থেকে ২০০০ অক্ষরের মধ্যে হতে হবে।"))
        }
        if (effectiveMediaUrl.length > 1000) {
            return@withContext Result.failure(IllegalArgumentException("মিডিয়া লিংক সর্বোচ্চ ১০০০ অক্ষরের হতে হবে।"))
        }

        if (mediaUri != null) {
            val uploadRes = uploadNoticeMediaChunks(
                adminUid = adminUid,
                noticeId = noticeId,
                mediaUri = mediaUri,
                isVideo = isVideo,
                onProgress = onProgress
            )
            if (uploadRes.isFailure) {
                return@withContext Result.failure(uploadRes.exceptionOrNull() ?: IllegalStateException("মিডিয়া আপলোড ব্যর্থ হয়েছে।"))
            }
        }

        val seqId = System.currentTimeMillis()
        val path = "broadcast_notices/$noticeId"
        try {
            val payload = mutableMapOf<String, Any>(
                "adminUid" to adminUid,
                "noticeSeqId" to seqId,
                "title" to cleanTitle,
                "message" to cleanMessage,
                "noticeType" to cleanNoticeType,
                "mediaUrl" to effectiveMediaUrl,
                "mediaType" to effectiveMediaType,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("broadcast_notices").document(noticeId).set(payload).await()
            onProgress(1f)
            Result.success(
                BroadcastNoticeDoc(
                    id = noticeId,
                    adminUid = adminUid,
                    noticeSeqId = seqId,
                    title = cleanTitle,
                    message = cleanMessage,
                    noticeType = cleanNoticeType,
                    mediaUrl = effectiveMediaUrl,
                    mediaType = effectiveMediaType
                )
            )
        } catch (e: CancellationException) {
            if (mediaUri != null) deleteMediaChunksBestEffort(noticeId)
            throw e
        } catch (e: Exception) {
            if (mediaUri != null) deleteMediaChunksBestEffort(noticeId)
            handleFirestoreError(e, AdminOpType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBroadcastNotice(noticeId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = "broadcast_notices/$noticeId"
        try {
            deleteMediaChunksBestEffort(noticeId)
            db.collection("broadcast_notices").document(noticeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeChannelSettings(adminUid: String): Flow<Result<AppSettingsDoc?>> {
        val path = "app_settings/$adminUid"
        return flow {
            emitAll(
                db.collection("app_settings")
                    .document(adminUid)
                    .snapshots()
                    .map { snap ->
                        val doc = if (snap.exists()) {
                            snap.toObject(
                                AppSettingsDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                        Result.success(doc)
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.GET, path)
            emit(Result.failure(root))
        }
    }

    suspend fun saveChannelSettings(
        adminUid: String,
        channelEnabled: Boolean,
        channelUrl: String,
        tutorialVideoUrl: String = "",
        newsChannelUrl: String = ""
    ): Result<AppSettingsDoc> = withContext(Dispatchers.IO) {
        val cleanUrl = if (channelEnabled) normalizeAnyUrl(channelUrl) else ""
        val cleanTutorial = normalizeAnyUrl(tutorialVideoUrl)
        val cleanNews = normalizeAnyUrl(newsChannelUrl)
        val path = "app_settings/$adminUid"
        try {
            val docRef = db.collection("app_settings").document(adminUid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "channelEnabled" to channelEnabled,
                        "channelUrl" to cleanUrl,
                        "tutorialVideoUrl" to cleanTutorial,
                        "newsChannelUrl" to cleanNews,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "adminUid" to adminUid,
                        "channelEnabled" to channelEnabled,
                        "channelUrl" to cleanUrl,
                        "tutorialVideoUrl" to cleanTutorial,
                        "newsChannelUrl" to cleanNews,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(
                AppSettingsDoc(
                    id = adminUid,
                    adminUid = adminUid,
                    channelEnabled = channelEnabled,
                    channelUrl = cleanUrl,
                    tutorialVideoUrl = cleanTutorial,
                    newsChannelUrl = cleanNews
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAdminCredentials(adminUid: String): Flow<Result<AdminCredentialsDoc?>> {
        val path = "admins/$adminUid/security/credentials"
        return flow {
            emitAll(
                db.collection("admins")
                    .document(adminUid)
                    .collection("security")
                    .document("credentials")
                    .snapshots()
                    .map { snapshot ->
                        if (!snapshot.exists()) {
                            Result.success(null)
                        } else {
                            val doc = snapshot.toObject(
                                AdminCredentialsDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                            Result.success(doc)
                        }
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.GET, path)
            emit(Result.failure(root))
        }
    }

    suspend fun claimAdminCredentials(
        adminUid: String,
        username: String,
        password: String
    ): Result<AdminCredentialsDoc> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        if (password.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"))
        }

        val path = "admins/$adminUid/security/credentials"
        try {
            val docRef = db.collection("admins").document(adminUid)
                .collection("security").document("credentials")
            val existing = docRef.get().await()
            if (existing.exists()) {
                return@withContext Result.failure(IllegalStateException("এই অ্যাডমিন অ্যাকাউন্টে ইতিমধ্যেই লগইন পাসওয়ার্ড সেট করা আছে।"))
            }

            val hashed = PasswordHasher.hashNewPassword(password)
            val payload = mapOf(
                "adminUid" to adminUid,
                "username" to cleanUser,
                "passwordSalt" to hashed.saltBase64,
                "passwordHash" to hashed.hashBase64,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                AdminCredentialsDoc(
                    id = "credentials",
                    adminUid = adminUid,
                    username = cleanUser,
                    passwordSalt = hashed.saltBase64,
                    passwordHash = hashed.hashBase64
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAdminCredentials(
        adminUid: String,
        newUsername: String,
        newPassword: String
    ): Result<AdminCredentialsDoc> = withContext(Dispatchers.IO) {
        val cleanUser = newUsername.trim()
        if (cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        if (newPassword.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("নতুন পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"))
        }

        val path = "admins/$adminUid/security/credentials"
        try {
            val docRef = db.collection("admins").document(adminUid)
                .collection("security").document("credentials")
            val hashed = PasswordHasher.hashNewPassword(newPassword)
            docRef.update(
                mapOf(
                    "username" to cleanUser,
                    "passwordSalt" to hashed.saltBase64,
                    "passwordHash" to hashed.hashBase64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                AdminCredentialsDoc(
                    id = "credentials",
                    adminUid = adminUid,
                    username = cleanUser,
                    passwordSalt = hashed.saltBase64,
                    passwordHash = hashed.hashBase64
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeTodayStatsForAgents(agents: List<AdminAgentDoc>): Flow<AdminOtpStatsSummary> {
        val todayKey = getBusinessDayKey()
        if (agents.isEmpty()) return flowOf(AdminOtpStatsSummary(dateKey = todayKey))
        val perAgentFlows = agents.map { agent ->
            db.collection("agents")
                .document(agent.id)
                .collection("stats")
                .document(todayKey)
                .snapshots()
                .map { snap ->
                    val stex = (snap.get("stexCount") as? Number)?.toLong() ?: 0L
                    val mk = (snap.get("mkCount") as? Number)?.toLong() ?: 0L
                    val sl = (snap.get("slCount") as? Number)?.toLong() ?: 0L
                    val arzen = (snap.get("arzenCount") as? Number)?.toLong() ?: 0L
                    val tot = (snap.get("totalCount") as? Number)?.toLong() ?: (stex + mk + sl + arzen)
                    agent.id to longArrayOf(tot, stex, mk, sl, arzen)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(agent.id to longArrayOf(0L, 0L, 0L, 0L, 0L))
                }
        }
        return combine(perAgentFlows) { entries ->
            var total = 0L
            var stex = 0L
            var mk = 0L
            var sl = 0L
            var arzen = 0L
            val perAgent = mutableMapOf<String, Long>()
            for ((agId, counts) in entries) {
                total += counts[0]
                stex += counts[1]
                mk += counts[2]
                sl += counts[3]
                arzen += counts[4]
                perAgent[agId] = counts[0]
            }
            AdminOtpStatsSummary(
                dateKey = todayKey,
                totalCount = total,
                stexCount = stex,
                mkCount = mk,
                slCount = sl,
                arzenCount = arzen,
                perAgentTotals = perAgent
            )
        }.catch { e ->
            if (e is CancellationException) throw e
            emit(AdminOtpStatsSummary(dateKey = todayKey))
        }
    }

    private fun parseAppUpdateSnap(snap: DocumentSnapshot): AppUpdateDoc? {
        if (!snap.exists()) return null
        val versionCode = (snap.get("versionCode") as? Number)?.toInt() ?: 0
        val apkUrl = snap.getString("apkUrl")?.trim().orEmpty()
        if (versionCode <= 0 || apkUrl.isEmpty()) return null
        return AppUpdateDoc(
            id = snap.id,
            adminUid = snap.getString("adminUid")?.trim().orEmpty(),
            versionCode = versionCode,
            versionName = snap.getString("versionName")?.trim().orEmpty().ifBlank { versionCode.toString() },
            apkUrl = apkUrl,
            notes = snap.getString("notes")?.trim().orEmpty(),
            mandatory = snap.getBoolean("mandatory") ?: false,
            targetAgentId = snap.getString("targetAgentId")?.trim().orEmpty(),
            targetAgentName = snap.getString("targetAgentName")?.trim().orEmpty()
        )
    }

    fun observeAppUpdate(adminUid: String): Flow<Result<AppUpdateDoc?>> {
        val cleanUid = adminUid.trim()
        if (cleanUid.isEmpty()) return flowOf(Result.success(null))
        return flow {
            val primaryFlow = db.collection("app_updates")
                .document(cleanUid)
                .snapshots()
                .map { snap -> parseAppUpdateSnap(snap) }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(null)
                }

            val fallbackFlow = db.collection("agents")
                .document(cleanUid)
                .collection("rates")
                .document("app_update")
                .snapshots()
                .map { snap -> parseAppUpdateSnap(snap) }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(null)
                }

            emitAll(
                combine(primaryFlow, fallbackFlow) { primary, fallback ->
                    Result.success(fallback ?: primary)
                }
            )
        }.catch { e ->
            if (e is CancellationException) throw e
            emit(Result.success(null))
        }
    }

    suspend fun publishAppUpdate(
        adminUid: String,
        versionCode: Int,
        versionName: String,
        apkUrl: String,
        notes: String,
        mandatory: Boolean,
        targetAgentId: String? = null,
        targetAgentName: String = ""
    ): Result<AppUpdateDoc> = withContext(Dispatchers.IO) {
        val cleanVerName = versionName.trim()
        val cleanUrl = apkUrl.trim()
        val cleanNotes = notes.trim()
        val cleanTargetAgent = targetAgentId?.trim().orEmpty()
        if (versionCode <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Version Code অবশ্যই ১ বা তার বেশি হতে হবে।"))
        }
        if (cleanVerName.isEmpty() || cleanVerName.length > 40) {
            return@withContext Result.failure(IllegalArgumentException("Version Name ১ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val normalizedApkUrl = normalizeAnyUrl(cleanUrl)
        if (normalizedApkUrl.isEmpty() || normalizedApkUrl.length > 1024) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক APK Download URL দিন।"))
        }
        if (cleanNotes.length > 1000) {
            return@withContext Result.failure(IllegalArgumentException("আপডেট নোট সর্বোচ্চ ১০০০ অক্ষরের হতে হবে।"))
        }

        val path = "agents/$adminUid/rates/app_update"
        val updatePayload = mapOf(
            "adminUid" to adminUid,
            "versionCode" to versionCode,
            "versionName" to cleanVerName,
            "apkUrl" to normalizedApkUrl,
            "notes" to cleanNotes,
            "mandatory" to mandatory,
            "targetAgentId" to cleanTargetAgent,
            "targetAgentName" to targetAgentName.trim(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        var anyOk = false
        var lastErr: Exception? = null

        if (cleanTargetAgent.isEmpty()) {
            // Best-effort primary path (only for https:// links; rules restrict app_updates to http/https)
            if (!normalizedApkUrl.startsWith("rcfs://")) {
                try {
                    db.collection("app_updates").document(adminUid)
                        .set(updatePayload, SetOptions.merge())
                        .await()
                    anyOk = true
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    lastErr = e
                }
            }

            // Admin-level fallback record under open agents/{adminUid}/rates/app_update
            try {
                db.collection("agents").document(adminUid)
                    .collection("rates").document("app_update")
                    .set(updatePayload, SetOptions.merge())
                    .await()
                anyOk = true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                lastErr = e
            }
        } else {
            // Also remember the latest publish metadata for Admin sheet preview
            try {
                db.collection("agents").document(adminUid)
                    .collection("rates").document("app_update")
                    .set(updatePayload, SetOptions.merge())
                    .await()
                anyOk = true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                lastErr = e
            }
        }

        val targetAgentIds: Set<String> = if (cleanTargetAgent.isNotEmpty()) {
            setOf(cleanTargetAgent)
        } else {
            val collected = linkedSetOf<String>()
            try {
                val agentsSnap = db.collection("admins").document(adminUid).collection("agents").get().await()
                agentsSnap.documents.forEach { collected.add(it.id) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
            try {
                val locksSnap = db.collection("agent_locks").whereEqualTo("adminUid", adminUid).get().await()
                locksSnap.documents.forEach { collected.add(it.id) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
            collected
        }

        for (agId in targetAgentIds) {
            try {
                db.collection("agents")
                    .document(agId)
                    .collection("rates")
                    .document("app_update")
                    .set(updatePayload, SetOptions.merge())
                    .await()
                anyOk = true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                lastErr = e
            }
        }

        if (anyOk) {
            Result.success(
                AppUpdateDoc(
                    id = cleanTargetAgent.ifBlank { adminUid },
                    adminUid = adminUid,
                    versionCode = versionCode,
                    versionName = cleanVerName,
                    apkUrl = cleanUrl,
                    notes = cleanNotes,
                    mandatory = mandatory,
                    targetAgentId = cleanTargetAgent,
                    targetAgentName = targetAgentName.trim()
                )
            )
        } else {
            handleFirestoreError(lastErr ?: IllegalStateException("পাবলিশ করা যায়নি"), AdminOpType.WRITE, path)
            Result.failure(lastErr ?: IllegalStateException("আপডেট পাবলিশ করা যায়নি।"))
        }
    }

    suspend fun clearAppUpdate(adminUid: String, targetAgentId: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanTarget = targetAgentId?.trim().orEmpty()
        try {
            if (cleanTarget.isEmpty()) {
                db.collection("app_updates").document(adminUid).delete().await()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
        try {
            val adminPreviewRef = db.collection("agents").document(adminUid)
                .collection("rates").document("app_update")
            if (cleanTarget.isEmpty()) {
                adminPreviewRef.delete().await()
            } else {
                val previewSnap = adminPreviewRef.get().await()
                if (previewSnap.exists() &&
                    previewSnap.getString("targetAgentId")?.trim().orEmpty() == cleanTarget
                ) {
                    adminPreviewRef.delete().await()
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }

        val targetIds: Set<String> = if (cleanTarget.isNotEmpty()) {
            setOf(cleanTarget)
        } else {
            val collected = linkedSetOf<String>()
            try {
                db.collection("admins").document(adminUid).collection("agents").get().await()
                    .documents.forEach { collected.add(it.id) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
            try {
                db.collection("agent_locks").whereEqualTo("adminUid", adminUid).get().await()
                    .documents.forEach { collected.add(it.id) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
            collected
        }
        for (agId in targetIds) {
            try {
                db.collection("agents")
                    .document(agId)
                    .collection("rates")
                    .document("app_update")
                    .delete()
                    .await()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
        Result.success(Unit)
    }

    private suspend fun collectAllAgentIds(adminUid: String): Set<String> {
        val collected = linkedSetOf<String>()
        try {
            db.collection("admins").document(adminUid).collection("agents").get().await()
                .documents.forEach { collected.add(it.id) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
        try {
            db.collection("agent_locks").whereEqualTo("adminUid", adminUid).get().await()
                .documents.forEach { collected.add(it.id) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
        return collected
    }

    fun observeVersionControl(adminUid: String): Flow<Result<VersionControlDoc>> {
        val cleanUid = adminUid.trim()
        if (cleanUid.isEmpty()) return flowOf(Result.success(VersionControlDoc()))
        return db.collection("agents")
            .document(cleanUid)
            .collection("rates")
            .document("version_control")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) {
                    Result.success(VersionControlDoc())
                } else {
                    Result.success(
                        VersionControlDoc(
                            blockOldVersions = snap.getBoolean("blockOldVersions") ?: false,
                            minSupportedVersionCode = (snap.get("minSupportedVersionCode") as? Number)?.toInt()
                                ?.coerceAtLeast(1) ?: 4,
                            blockMessage = snap.getString("blockMessage")?.trim().orEmpty()
                                .ifBlank { "আপনার অ্যাপটির পুরোনো ভার্সন বন্ধ করা হয়েছে। অনুগ্রহ করে নতুন ভার্সন আপডেট করুন।" },
                            updatedAtMs = (snap.get("updatedAtMs") as? Number)?.toLong() ?: 0L
                        )
                    )
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(Result.success(VersionControlDoc()))
            }
    }

    suspend fun saveVersionControl(
        adminUid: String,
        blockOldVersions: Boolean,
        minSupportedVersionCode: Int,
        blockMessage: String
    ): Result<VersionControlDoc> = withContext(Dispatchers.IO) {
        val cleanUid = adminUid.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Admin UID পাওয়া যায়নি।"))
        }
        val cleanMinCode = minSupportedVersionCode.coerceIn(1, 9999)
        val cleanMsg = blockMessage.trim()
            .ifBlank { "আপনার অ্যাপটির পুরোনো ভার্সন বন্ধ করা হয়েছে। অনুগ্রহ করে নতুন ভার্সন আপডেট করুন।" }
            .take(500)
        val nowMs = System.currentTimeMillis()
        val payload = mapOf(
            "adminUid" to cleanUid,
            "blockOldVersions" to blockOldVersions,
            "minSupportedVersionCode" to cleanMinCode,
            "blockMessage" to cleanMsg,
            "updatedAtMs" to nowMs,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        var anyOk = false
        var lastErr: Exception? = null
        val targetDocs = linkedSetOf(cleanUid).apply { addAll(collectAllAgentIds(cleanUid)) }
        for (docId in targetDocs) {
            try {
                db.collection("agents")
                    .document(docId)
                    .collection("rates")
                    .document("version_control")
                    .set(payload, SetOptions.merge())
                    .await()
                anyOk = true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                lastErr = e
            }
        }
        if (anyOk) {
            Result.success(
                VersionControlDoc(
                    blockOldVersions = blockOldVersions,
                    minSupportedVersionCode = cleanMinCode,
                    blockMessage = cleanMsg,
                    updatedAtMs = nowMs
                )
            )
        } else {
            handleFirestoreError(lastErr ?: IllegalStateException("Save failed"), AdminOpType.WRITE, "agents/$cleanUid/rates/version_control")
            Result.failure(lastErr ?: IllegalStateException("Version control সেভ করা যায়নি।"))
        }
    }

    suspend fun publishDirectBuiltApkUpdate(
        adminUid: String,
        versionCode: Int,
        versionName: String,
        notes: String,
        mandatory: Boolean,
        targetAgent: AdminAgentDoc? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<AppUpdateDoc> = withContext(Dispatchers.IO) {
        val cleanUid = adminUid.trim()
        val cleanVerName = versionName.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Admin UID পাওয়া যায়নি।"))
        }
        if (versionCode <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Version Code ১ বা তার বেশি হতে হবে।"))
        }
        if (cleanVerName.isEmpty() || cleanVerName.length > 40) {
            return@withContext Result.failure(IllegalArgumentException("Version Name সঠিক দিন।"))
        }

        onProgress(0.05f)
        val builtResult = if (targetAgent != null) {
            com.rc.admin.apk.AgentApkBuilder.buildAndExportAgentApk(context, targetAgent)
        } else {
            com.rc.admin.apk.AgentApkBuilder.buildUniversalUpdateApk(context, cleanUid, cleanVerName)
        }
        val builtApk = builtResult.getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val apkFile = builtApk.cacheFile
        if (!apkFile.exists() || apkFile.length() <= 1024L) {
            return@withContext Result.failure(IllegalStateException("APK ফাইল তৈরি হয়নি।"))
        }

        onProgress(0.15f)
        val apkBytes = apkFile.readBytes()
        val digest = MessageDigest.getInstance("SHA-256")
        val shaHex = digest.digest(apkBytes).joinToString("") { "%02x".format(it) }

        val chunkSize = 620_000
        val totalBytes = apkBytes.size
        val totalChunks = (totalBytes + chunkSize - 1) / chunkSize
        val updateId = "u${System.currentTimeMillis()}"
        val scopeId = targetAgent?.id?.trim()?.takeIf { it.isNotEmpty() } ?: cleanUid
        val ratesRef = db.collection("agents").document(scopeId).collection("rates")

        val doneCount = AtomicInteger(0)
        val indices = (0 until totalChunks).toList()
        for (wave in indices.chunked(8)) {
            coroutineScope {
                wave.map { idx ->
                    async {
                        val start = idx * chunkSize
                        val end = minOf(totalBytes, start + chunkSize)
                        val slice = apkBytes.copyOfRange(start, end)
                        val b64 = Base64.encodeToString(slice, Base64.NO_WRAP)
                        val chunkDoc = mapOf(
                            "updateId" to updateId,
                            "index" to idx,
                            "totalChunks" to totalChunks,
                            "data" to b64,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        ratesRef.document("upd_chunk_${updateId}_$idx")
                            .set(chunkDoc)
                            .await()
                        val done = doneCount.incrementAndGet()
                        onProgress(0.15f + 0.78f * (done.toFloat() / totalChunks.coerceAtLeast(1)))
                    }
                }.awaitAll()
            }
        }

        // Clean up older chunk docs so Firestore stays lightweight
        try {
            val existing = ratesRef.get().await()
            val prefixCurrent = "upd_chunk_${updateId}_"
            existing.documents
                .filter { it.id.startsWith("upd_chunk_") && !it.id.startsWith(prefixCurrent) }
                .forEach { oldDoc ->
                    try { oldDoc.reference.delete().await() } catch (_: Exception) {}
                }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }

        onProgress(0.96f)
        val directUrl = "rcfs://$scopeId/$updateId/$totalChunks/$totalBytes/$shaHex"
        val published = publishAppUpdate(
            adminUid = cleanUid,
            versionCode = versionCode,
            versionName = cleanVerName,
            apkUrl = directUrl,
            notes = notes,
            mandatory = mandatory,
            targetAgentId = targetAgent?.id,
            targetAgentName = targetAgent?.agentName.orEmpty()
        )
        onProgress(1f)
        published
    }

    private fun mapAgentUserDoc(doc: DocumentSnapshot, agent: AdminAgentDoc): AdminAgentUserDoc {
        val uid = doc.getString("userUid")?.takeIf { it.isNotBlank() } ?: doc.id
        return AdminAgentUserDoc(
            userUid = uid,
            userName = doc.getString("userName")?.takeIf { it.isNotBlank() } ?: uid,
            agentId = doc.getString("agentId")?.takeIf { it.isNotBlank() } ?: agent.id,
            agentName = agent.agentName,
            balance = (doc.get("balance") as? Number)?.toDouble() ?: 0.0,
            totalEarned = (doc.get("totalEarned") as? Number)?.toDouble() ?: 0.0,
            totalWithdrawn = (doc.get("totalWithdrawn") as? Number)?.toDouble() ?: 0.0,
            totalOtps = (doc.get("totalOtps") as? Number)?.toLong() ?: 0L,
            customRate = (doc.get("customRate") as? Number)?.toDouble(),
            isBlocked = doc.getBoolean("isBlocked") ?: false,
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    fun observeUsersForAgents(agents: List<AdminAgentDoc>): Flow<Result<List<AdminAgentUserDoc>>> {
        if (agents.isEmpty()) return flowOf(Result.success(emptyList()))
        val perAgentFlows = agents.map { agent ->
            db.collection("agents")
                .document(agent.id)
                .collection("users")
                .limit(2000)
                .snapshots()
                .map { snap -> snap.documents.map { doc -> mapAgentUserDoc(doc, agent) } }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, AdminOpType.LIST, "agents/${agent.id}/users")
                    emit(emptyList())
                }
        }
        return combine(perAgentFlows) { arrays ->
            Result.success(arrays.flatMap { it })
        }.catch { e ->
            if (e is CancellationException) throw e
            emit(Result.failure(e))
        }
    }

    suspend fun setAgentUserBlocked(
        agentId: String,
        userUid: String,
        blocked: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanAgent = agentId.trim()
        val cleanUid = userUid.trim()
        if (cleanAgent.isEmpty() || cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ইউজার বা এজেন্ট তথ্য পাওয়া যায়নি।"))
        }
        val path = "agents/$cleanAgent/users/$cleanUid"
        try {
            db.collection("agents")
                .document(cleanAgent)
                .collection("users")
                .document(cleanUid)
                .set(
                    mapOf(
                        "userUid" to cleanUid,
                        "agentId" to cleanAgent,
                        "isBlocked" to blocked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetAgentUserPassword(
        agentId: String,
        userUid: String,
        newPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanAgent = agentId.trim()
        val cleanUid = userUid.trim()
        val cleanPass = newPassword.trim()
        if (cleanAgent.isEmpty() || cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ইউজার বা এজেন্ট তথ্য পাওয়া যায়নি।"))
        }
        if (cleanPass.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("পাসওয়ার্ড কমপক্ষে ৪ অক্ষরের হতে হবে।"))
        }
        val path = "agents/$cleanAgent/users/$cleanUid"
        try {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("rc_user_${cleanUid}_$cleanPass".toByteArray(Charsets.UTF_8))
            val passwordHash = digest.joinToString("") { "%02x".format(it) }
            db.collection("agents")
                .document(cleanAgent)
                .collection("users")
                .document(cleanUid)
                .set(
                    mapOf(
                        "userUid" to cleanUid,
                        "agentId" to cleanAgent,
                        "passwordHash" to passwordHash,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, path)
            Result.failure(e)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeUserAppUpdates(adminUid: String): Flow<Result<Map<String, AppUpdateDoc>>> {
        return flow {
            val primaryFlow = db.collection("app_updates")
                .document(adminUid)
                .collection("user_updates")
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        val parsed = parseAppUpdateSnap(doc) ?: return@mapNotNull null
                        doc.id to parsed.copy(id = doc.id)
                    }.toMap()
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyMap())
                }

            val fallbackFlow: Flow<Map<String, AppUpdateDoc>> = db.collection("admins")
                .document(adminUid)
                .collection("agents")
                .snapshots()
                .map { snap -> snap.documents.map { it.id } }
                .distinctUntilChanged()
                .flatMapLatest { agentIds ->
                    if (agentIds.isEmpty()) {
                        flowOf(emptyMap())
                    } else {
                        val perAgentFlows = agentIds.map { agId ->
                            db.collection("agents")
                                .document(agId)
                                .collection("rates")
                                .snapshots()
                                .map { rateSnap ->
                                    rateSnap.documents.mapNotNull { doc ->
                                        if (!doc.id.startsWith("user_update_")) return@mapNotNull null
                                        val uid = doc.id.removePrefix("user_update_").trim()
                                        if (uid.isEmpty()) return@mapNotNull null
                                        val parsed = parseAppUpdateSnap(doc) ?: return@mapNotNull null
                                        uid to parsed.copy(id = uid)
                                    }.toMap()
                                }
                                .catch { e ->
                                    if (e is CancellationException) throw e
                                    emit(emptyMap())
                                }
                        }
                        combine(perAgentFlows) { maps ->
                            val merged = linkedMapOf<String, AppUpdateDoc>()
                            maps.forEach { merged.putAll(it) }
                            merged
                        }
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyMap())
                }

            emitAll(
                combine(primaryFlow, fallbackFlow) { primary, fallback ->
                    Result.success(fallback + primary)
                }
            )
        }.catch { e ->
            if (e is CancellationException) throw e
            emit(Result.success(emptyMap()))
        }
    }

    suspend fun publishUserAppUpdate(
        adminUid: String,
        userUid: String,
        versionCode: Int,
        versionName: String,
        apkUrl: String,
        notes: String,
        mandatory: Boolean,
        agentId: String = ""
    ): Result<AppUpdateDoc> = withContext(Dispatchers.IO) {
        val cleanUid = userUid.trim()
        val cleanVerName = versionName.trim()
        val cleanUrl = apkUrl.trim()
        val cleanNotes = notes.trim()
        val cleanAgentId = agentId.trim()
        if (cleanUid.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("ইউজার আইডি পাওয়া যায়নি।"))
        }
        if (versionCode <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Version Code অবশ্যই ১ বা তার বেশি হতে হবে।"))
        }
        if (cleanVerName.isEmpty() || cleanVerName.length > 40) {
            return@withContext Result.failure(IllegalArgumentException("Version Name ১ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val normalizedTargetApkUrl = normalizeAnyUrl(cleanUrl)
        if (normalizedTargetApkUrl.isEmpty() || normalizedTargetApkUrl.length > 1024) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক APK Download URL দিন।"))
        }
        if (cleanNotes.length > 1000) {
            return@withContext Result.failure(IllegalArgumentException("আপডেট নোট সর্বোচ্চ ১০০০ অক্ষরের হতে হবে।"))
        }

        val payload = mapOf(
            "adminUid" to adminUid,
            "versionCode" to versionCode,
            "versionName" to cleanVerName,
            "apkUrl" to normalizedTargetApkUrl,
            "notes" to cleanNotes,
            "mandatory" to mandatory,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        var anyOk = false
        var lastErr: Exception? = null

        if (cleanAgentId.isNotEmpty()) {
            try {
                db.collection("agents")
                    .document(cleanAgentId)
                    .collection("rates")
                    .document("user_update_$cleanUid")
                    .set(payload, SetOptions.merge())
                    .await()
                anyOk = true
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                lastErr = e
            }
        }

        try {
            db.collection("app_updates")
                .document(adminUid)
                .collection("user_updates")
                .document(cleanUid)
                .set(payload, SetOptions.merge())
                .await()
            anyOk = true
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            lastErr = e
        }

        if (anyOk) {
            Result.success(
                AppUpdateDoc(
                    id = cleanUid,
                    adminUid = adminUid,
                    versionCode = versionCode,
                    versionName = cleanVerName,
                    apkUrl = cleanUrl,
                    notes = cleanNotes,
                    mandatory = mandatory
                )
            )
        } else {
            val path = if (cleanAgentId.isNotEmpty()) "agents/$cleanAgentId/rates/user_update_$cleanUid" else "app_updates/$adminUid/user_updates/$cleanUid"
            handleFirestoreError(lastErr ?: IllegalStateException("পাবলিশ করা যায়নি"), AdminOpType.WRITE, path)
            Result.failure(lastErr ?: IllegalStateException("আপডেট পাবলিশ করা যায়নি।"))
        }
    }

    suspend fun clearUserAppUpdate(adminUid: String, userUid: String, agentId: String = ""): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanUid = userUid.trim()
        val cleanAgentId = agentId.trim()
        if (cleanUid.isEmpty()) return@withContext Result.success(Unit)
        try {
            if (cleanAgentId.isNotEmpty()) {
                db.collection("agents")
                    .document(cleanAgentId)
                    .collection("rates")
                    .document("user_update_$cleanUid")
                    .delete()
                    .await()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
        try {
            db.collection("app_updates")
                .document(adminUid)
                .collection("user_updates")
                .document(cleanUid)
                .delete()
                .await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
        Result.success(Unit)
    }

    fun observeSupportTickets(): Flow<List<AdminSupportTicketDoc>> = flow {
        emitAll(
            db.collection("support_tickets")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.documents.map { doc ->
                        AdminSupportTicketDoc(
                            id = doc.id,
                            category = doc.getString("category") ?: AdminSupportTicketDoc.CATEGORY_PAYMENT,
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
                            status = doc.getString("status") ?: AdminSupportTicketDoc.STATUS_OPEN,
                            adminReply = doc.getString("adminReply").orEmpty(),
                            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }.catch { e ->
        if (e is CancellationException) throw e
        emit(emptyList())
    }

    suspend fun submitAdminTicket(
        adminUid: String,
        senderName: String,
        category: String,
        subject: String,
        message: String,
        senderTelegram: String,
        screenshotBase64: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanSubject = subject.trim()
        val cleanMsg = message.trim()
        if (cleanSubject.length !in 3..120) {
            return@withContext Result.failure(IllegalArgumentException("বিষয় ৩ থেকে ১২০ অক্ষরের মধ্যে লিখুন।"))
        }
        if (cleanMsg.length !in 5..2000) {
            return@withContext Result.failure(IllegalArgumentException("বিস্তারিত লিখুন (কমপক্ষে ৫ অক্ষর)।"))
        }
        if (screenshotBase64.length > 420_000) {
            return@withContext Result.failure(IllegalArgumentException("স্ক্রিনশট সাইজ অনেক বড়। ছোট ছবি নির্বাচন করুন।"))
        }
        val cleanTg = TelegramUsernameVerifier.normalize(senderTelegram)
        val safeCat = when (category.trim().uppercase()) {
            AdminSupportTicketDoc.CATEGORY_SCAM -> AdminSupportTicketDoc.CATEGORY_SCAM
            AdminSupportTicketDoc.CATEGORY_OTHER -> AdminSupportTicketDoc.CATEGORY_OTHER
            else -> AdminSupportTicketDoc.CATEGORY_PAYMENT
        }
        val id = "tk_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        try {
            db.collection("support_tickets").document(id).set(
                mapOf(
                    "category" to safeCat,
                    "subject" to cleanSubject,
                    "message" to cleanMsg,
                    "senderName" to senderName.ifBlank { "Admin" }.take(40),
                    "senderId" to "admin_${adminUid.take(24)}",
                    "senderTelegram" to if (cleanTg.isNotEmpty()) "@$cleanTg" else "",
                    "senderRole" to "ADMIN",
                    "agentId" to "",
                    "agentName" to senderName.ifBlank { "Admin" }.take(40),
                    "adminUid" to adminUid.trim(),
                    "screenshotBase64" to screenshotBase64,
                    "status" to AdminSupportTicketDoc.STATUS_OPEN,
                    "adminReply" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun replyAndResolveTicket(
        ticketId: String,
        status: String,
        adminReply: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val safeStatus = when (status.trim().uppercase()) {
            AdminSupportTicketDoc.STATUS_RESOLVED -> AdminSupportTicketDoc.STATUS_RESOLVED
            AdminSupportTicketDoc.STATUS_REJECTED -> AdminSupportTicketDoc.STATUS_REJECTED
            else -> AdminSupportTicketDoc.STATUS_OPEN
        }
        try {
            db.collection("support_tickets").document(ticketId.trim())
                .update(
                    mapOf(
                        "status" to safeStatus,
                        "adminReply" to adminReply.trim().take(1500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
