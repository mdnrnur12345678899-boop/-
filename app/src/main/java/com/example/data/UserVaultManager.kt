package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

object UserVaultManager {

    private const val PREF_NAME = PasswordHelper.PREF_NAME
    private const val CHUNK_CHAR_SIZE = 650_000

    private const val KEY_PASSWORD = PasswordHelper.KEY_PASSWORD
    private const val KEY_RANDOM_PASSWORD = PasswordHelper.KEY_RANDOM_PASSWORD
    private const val KEY_USE_PASSWORD_DATE = PasswordHelper.KEY_USE_PASSWORD_DATE
    private const val KEY_PASSWORD_DATE_SUFFIX = PasswordHelper.KEY_PASSWORD_DATE_SUFFIX
    private const val KEY_ACTIVE_SESSION_PASSWORD = PasswordHelper.KEY_ACTIVE_SESSION_PASSWORD

    private const val KEY_SAVED_SHEET = "saved_excel_sheet_data_v12"
    private const val KEY_SHEET_COL_COUNT = "saved_excel_sheet_col_count_v1"
    private const val KEY_UID_CHECK_STATUSES = "uid_check_statuses_v1"
    private const val KEY_PERSISTENT_RANGE = "persistent_range_input"
    private const val KEY_SHEET_MODE = "sheet_mode_type_v1"
    private const val KEY_SPEED_MULTIPLIER = "automation_speed_multiplier_v1"
    private const val KEY_LAST_2FA_SECRET = "last_saved_2fa_secret_key"
    private const val KEY_CHECK_VERIFICATION = "is_number_verification_enabled_v1"
    private const val KEY_CHECK_CONCURRENCY = "number_check_concurrency_v1"
    private const val KEY_SELECTED_RANGE = "selected_range_rid"
    private const val KEY_SAVED_MAIL_MOD_LIST = "saved_mail_mod_list_v1"
    private const val KEY_DONGVAN_API_KEY = "dongvan_api_key_v1"
    private const val KEY_CUSTOM_NAMES_LIST = "saved_custom_names_list_v1"
    private const val KEY_FB_LOCALE = "selected_fb_locale_v1"
    private const val KEY_AUTO_LANGUAGE_ENABLED = "auto_language_enabled_v1"
    private const val KEY_AUTO_CREATE_GENDER = "auto_create_gender_v1"
    private const val KEY_USE_REAL_DEVICE_IDENTITY = "use_real_phone_device_v1"
    private const val KEY_COOKIE_CAPTURE_MODE = "cookie_capture_mode_v1"

    data class VaultSyncOutcome(
        val restoredFromCloud: Boolean,
        val uploadedToCloud: Boolean,
        val accountCount: Int,
        val hasPassword: Boolean,
        val message: String
    )

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private fun buildLocalSnapshotJson(sp: SharedPreferences): JSONObject {
        return JSONObject().apply {
            put("v", 1)
            put("savedPassword", sp.getString(KEY_PASSWORD, "") ?: "")
            put("isRandomPassword", sp.getBoolean(KEY_RANDOM_PASSWORD, false))
            put("usePasswordDate", sp.getBoolean(KEY_USE_PASSWORD_DATE, false))
            put("passwordDateSuffix", sp.getString(KEY_PASSWORD_DATE_SUFFIX, "") ?: "")
            put("activeSessionPassword", sp.getString(KEY_ACTIVE_SESSION_PASSWORD, "") ?: "")
            put("savedSheetData", sp.getString(KEY_SAVED_SHEET, "") ?: "")
            put("sheetColCount", sp.getInt(KEY_SHEET_COL_COUNT, 5))
            put("sheetModeType", sp.getInt(KEY_SHEET_MODE, 1))
            put("uidCheckStatusesJson", sp.getString(KEY_UID_CHECK_STATUSES, "") ?: "")
            put("customNamesList", sp.getString(KEY_CUSTOM_NAMES_LIST, "") ?: "")
            put("mailModList", sp.getString(KEY_SAVED_MAIL_MOD_LIST, "") ?: "")
            put("last2FaSecret", sp.getString(KEY_LAST_2FA_SECRET, "") ?: "")
            put("dongVanApiKey", sp.getString(KEY_DONGVAN_API_KEY, "") ?: "")
            put("rangeInput", sp.getString(KEY_PERSISTENT_RANGE, "") ?: "")
            put("selectedRid", sp.getString(KEY_SELECTED_RANGE, "") ?: "")
            put("fbLocale", sp.getString(KEY_FB_LOCALE, "en_US") ?: "en_US")
            put("isAutoLanguageEnabled", sp.getBoolean(KEY_AUTO_LANGUAGE_ENABLED, false))
            put("autoCreateGender", sp.getString(KEY_AUTO_CREATE_GENDER, "male") ?: "male")
            put("cookieCaptureMode", sp.getString(KEY_COOKIE_CAPTURE_MODE, "S") ?: "S")
            put("useRealDeviceIdentity", sp.getBoolean(KEY_USE_REAL_DEVICE_IDENTITY, false))
            put("isCheckEnabled", sp.getBoolean(KEY_CHECK_VERIFICATION, true))
            put("checkConcurrency", sp.getInt(KEY_CHECK_CONCURRENCY, 1))
            put("speedMultiplier", sp.getFloat(KEY_SPEED_MULTIPLIER, 2.0f).toDouble())
        }
    }

    private fun countNonEmptyRows(sheetData: String): Int {
        if (sheetData.isBlank()) return 0
        return sheetData.lineSequence().count { it.trim().isNotEmpty() }
    }

    internal fun mergeSheetRows(localRaw: String, cloudRaw: String): String {
        val seen = linkedSetOf<String>()
        for (line in cloudRaw.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isNotEmpty()) seen.add(trimmed)
        }
        for (line in localRaw.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isNotEmpty()) seen.add(trimmed)
        }
        return seen.joinToString("\n")
    }

    private fun mergeUidStatusesJson(localJson: String, cloudJson: String): String {
        val merged = JSONObject()
        fun absorb(raw: String) {
            if (raw.isBlank()) return
            try {
                val obj = JSONObject(raw)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    merged.put(k, obj.opt(k))
                }
            } catch (_: Exception) {}
        }
        absorb(cloudJson)
        absorb(localJson)
        return if (merged.length() == 0) "" else merged.toString()
    }

    private fun applyMergedCloudToPrefs(
        sp: SharedPreferences,
        cloud: JSONObject,
        isFreshLogin: Boolean
    ): Boolean {
        val editor = sp.edit()
        var restoredAnything = false

        val localSheet = sp.getString(KEY_SAVED_SHEET, "") ?: ""
        val cloudSheet = cloud.optString("savedSheetData", "")
        val mergedSheet = mergeSheetRows(localSheet, cloudSheet)
        if (mergedSheet.isNotBlank() && mergedSheet != localSheet) {
            editor.putString(KEY_SAVED_SHEET, mergedSheet)
            restoredAnything = true
        }
        val cloudColCount = cloud.optInt("sheetColCount", 0)
        if (cloudColCount > 0 && (sp.getString(KEY_SAVED_SHEET, "").isNullOrBlank() || isFreshLogin)) {
            editor.putInt(KEY_SHEET_COL_COUNT, cloudColCount)
        }

        val localStatuses = sp.getString(KEY_UID_CHECK_STATUSES, "") ?: ""
        val cloudStatuses = cloud.optString("uidCheckStatusesJson", "")
        val mergedStatuses = mergeUidStatusesJson(localStatuses, cloudStatuses)
        if (mergedStatuses.isNotBlank() && mergedStatuses != localStatuses) {
            editor.putString(KEY_UID_CHECK_STATUSES, mergedStatuses)
            restoredAnything = true
        }

        val localPass = (sp.getString(KEY_PASSWORD, "") ?: "").trim()
        val localRandom = sp.getBoolean(KEY_RANDOM_PASSWORD, false)
        val cloudPass = cloud.optString("savedPassword", "").trim()
        val cloudRandom = cloud.optBoolean("isRandomPassword", false)
        val cloudUseDate = cloud.optBoolean("usePasswordDate", false)
        val cloudDateSuffix = cloud.optString("passwordDateSuffix", "")
        val cloudSessionPass = cloud.optString("activeSessionPassword", "").trim()
        val cloudHasPassConfig = cloudRandom || cloudPass.isNotEmpty()
        val localHasPassConfig = localRandom || localPass.isNotEmpty()

        if (cloudHasPassConfig && (isFreshLogin || !localHasPassConfig)) {
            editor.putString(KEY_PASSWORD, cloudPass)
            editor.putBoolean(KEY_RANDOM_PASSWORD, cloudRandom)
            editor.putBoolean(KEY_USE_PASSWORD_DATE, cloudUseDate)
            editor.putString(KEY_PASSWORD_DATE_SUFFIX, cloudDateSuffix)
            if (cloudSessionPass.isNotEmpty()) {
                editor.putString(KEY_ACTIVE_SESSION_PASSWORD, cloudSessionPass)
            }
            restoredAnything = true
        }

        fun restoreStrIfNeeded(key: String, cloudKey: String) {
            val cVal = cloud.optString(cloudKey, "").trim()
            if (cVal.isNotEmpty()) {
                val lVal = (sp.getString(key, "") ?: "").trim()
                if (isFreshLogin || lVal.isEmpty()) {
                    editor.putString(key, cVal)
                    if (lVal != cVal) restoredAnything = true
                }
            }
        }

        restoreStrIfNeeded(KEY_CUSTOM_NAMES_LIST, "customNamesList")
        restoreStrIfNeeded(KEY_SAVED_MAIL_MOD_LIST, "mailModList")
        restoreStrIfNeeded(KEY_LAST_2FA_SECRET, "last2FaSecret")
        restoreStrIfNeeded(KEY_DONGVAN_API_KEY, "dongVanApiKey")
        restoreStrIfNeeded(KEY_PERSISTENT_RANGE, "rangeInput")
        restoreStrIfNeeded(KEY_SELECTED_RANGE, "selectedRid")

        if (isFreshLogin) {
            cloud.optString("fbLocale", "").trim().takeIf { it.isNotEmpty() }?.let {
                editor.putString(KEY_FB_LOCALE, it)
            }
            if (cloud.has("isAutoLanguageEnabled")) {
                editor.putBoolean(KEY_AUTO_LANGUAGE_ENABLED, cloud.optBoolean("isAutoLanguageEnabled", false))
            }
            cloud.optString("autoCreateGender", "").trim().takeIf { it.isNotEmpty() }?.let {
                editor.putString(KEY_AUTO_CREATE_GENDER, it)
            }
            cloud.optString("cookieCaptureMode", "").trim().takeIf { it.isNotEmpty() }?.let {
                editor.putString(KEY_COOKIE_CAPTURE_MODE, it)
            }
            if (cloud.has("sheetModeType")) {
                editor.putInt(KEY_SHEET_MODE, cloud.optInt("sheetModeType", 1))
            }
            if (cloud.has("useRealDeviceIdentity")) {
                editor.putBoolean(KEY_USE_REAL_DEVICE_IDENTITY, cloud.optBoolean("useRealDeviceIdentity", false))
            }
            if (cloud.has("isCheckEnabled")) {
                editor.putBoolean(KEY_CHECK_VERIFICATION, cloud.optBoolean("isCheckEnabled", true))
            }
            if (cloud.has("checkConcurrency")) {
                editor.putInt(KEY_CHECK_CONCURRENCY, cloud.optInt("checkConcurrency", 1).coerceIn(1, 3))
            }
            if (cloud.has("speedMultiplier")) {
                editor.putFloat(KEY_SPEED_MULTIPLIER, cloud.optDouble("speedMultiplier", 2.0).toFloat())
            }
        }

        editor.apply()
        return restoredAnything
    }

    private fun compressGzipBase64(json: String): String {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { gzip ->
            gzip.write(json.toByteArray(Charsets.UTF_8))
        }
        return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }

    private fun decompressGzipBase64(b64: String): JSONObject? {
        if (b64.isBlank()) return null
        return try {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val jsonText = GZIPInputStream(ByteArrayInputStream(bytes)).use { gis ->
                gis.readBytes().toString(Charsets.UTF_8)
            }
            JSONObject(jsonText)
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun readCloudVault(
        context: Context,
        agentId: String,
        userUid: String,
        userSnap: DocumentSnapshot
    ): JSONObject? {
        val inlineB64 = userSnap.getString("vaultGzipB64")?.trim().orEmpty()
        if (inlineB64.isNotEmpty()) {
            return decompressGzipBase64(inlineB64)
        }
        val chunkCount = (userSnap.get("vaultChunkCount") as? Number)?.toInt() ?: 0
        if (chunkCount <= 0) return null

        val db = FirebaseManager.getFirestore(context.applicationContext)
        val ratesRef = db.collection(K.colAgents).document(agentId).collection(K.colAgentRates)
        val parts = coroutineScope {
            (0 until chunkCount).map { idx ->
                async {
                    val doc = ratesRef.document("uvault_${userUid}_$idx").get().await()
                    idx to doc.getString("data").orEmpty()
                }
            }.awaitAll()
        }.sortedBy { it.first }
        if (parts.any { it.second.isBlank() }) return null
        return decompressGzipBase64(parts.joinToString("") { it.second })
    }

    suspend fun uploadLocalSnapshot(
        context: Context,
        agentId: String,
        userUid: String
    ): Result<VaultSyncOutcome> = withContext(Dispatchers.IO) {
        val cleanAgent = agentId.trim()
        val cleanUser = userUid.trim()
        if (cleanAgent.isEmpty() || cleanUser.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Wallet logged in নেই"))
        }
        try {
            val sp = prefs(context)
            val json = buildLocalSnapshotJson(sp)
            val b64 = compressGzipBase64(json.toString())
            val accountCount = countNonEmptyRows(json.optString("savedSheetData", ""))
            val hasPassword = json.optBoolean("isRandomPassword", false) ||
                json.optString("savedPassword", "").trim().isNotEmpty()
            val nowMs = System.currentTimeMillis()

            val db = FirebaseManager.getFirestore(context.applicationContext)
            val userRef = db.collection(K.colAgents).document(cleanAgent)
                .collection(K.colAgentUsers).document(cleanUser)
            val ratesRef = db.collection(K.colAgents).document(cleanAgent)
                .collection(K.colAgentRates)

            if (b64.length <= CHUNK_CHAR_SIZE) {
                userRef.set(
                    mapOf(
                        "vaultGzipB64" to b64,
                        "vaultChunkCount" to 0,
                        "vaultUpdatedAtMs" to nowMs,
                        "vaultAccountCount" to accountCount,
                        "vaultHasPassword" to hasPassword,
                        "vaultLastBackedUp" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            } else {
                val chunks = b64.chunked(CHUNK_CHAR_SIZE)
                coroutineScope {
                    chunks.mapIndexed { idx, chunkStr ->
                        async {
                            ratesRef.document("uvault_${cleanUser}_$idx")
                                .set(
                                    mapOf(
                                        "userUid" to cleanUser,
                                        "index" to idx,
                                        "total" to chunks.size,
                                        "data" to chunkStr,
                                        "updatedAtMs" to nowMs
                                    )
                                )
                                .await()
                        }
                    }.awaitAll()
                }
                userRef.set(
                    mapOf(
                        "vaultGzipB64" to "",
                        "vaultChunkCount" to chunks.size,
                        "vaultUpdatedAtMs" to nowMs,
                        "vaultAccountCount" to accountCount,
                        "vaultHasPassword" to hasPassword,
                        "vaultLastBackedUp" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }

            Result.success(
                VaultSyncOutcome(
                    restoredFromCloud = false,
                    uploadedToCloud = true,
                    accountCount = accountCount,
                    hasPassword = hasPassword,
                    message = "☁️ ব্যাকআপ সম্পন্ন ($accountCount টি অ্যাকাউন্ট)"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun syncOnSessionActive(
        context: Context,
        agentId: String,
        userUid: String,
        isFreshLogin: Boolean
    ): Result<VaultSyncOutcome> = withContext(Dispatchers.IO) {
        val cleanAgent = agentId.trim()
        val cleanUser = userUid.trim()
        if (cleanAgent.isEmpty() || cleanUser.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Wallet logged in নেই"))
        }
        try {
            val appCtx = context.applicationContext
            val sp = prefs(appCtx)
            val db = FirebaseManager.getFirestore(appCtx)
            val userRef = db.collection(K.colAgents).document(cleanAgent)
                .collection(K.colAgentUsers).document(cleanUser)
            val userSnap = userRef.get().await()
            val cloudJson = readCloudVault(appCtx, cleanAgent, cleanUser, userSnap)

            var restored = false
            var uploaded = false

            if (cloudJson != null) {
                restored = applyMergedCloudToPrefs(sp, cloudJson, isFreshLogin = isFreshLogin)
                val mergedLocal = buildLocalSnapshotJson(sp)
                val mergedRows = mergedLocal.optString("savedSheetData", "")
                val cloudRows = cloudJson.optString("savedSheetData", "")
                val localHasPass = mergedLocal.optBoolean("isRandomPassword", false) ||
                    mergedLocal.optString("savedPassword", "").trim().isNotEmpty()
                val cloudHasPass = cloudJson.optBoolean("isRandomPassword", false) ||
                    cloudJson.optString("savedPassword", "").trim().isNotEmpty()
                if (mergedRows != cloudRows || (localHasPass && !cloudHasPass)) {
                    uploadLocalSnapshot(appCtx, cleanAgent, cleanUser)
                    uploaded = true
                }
            } else {
                // v3 -> v4 upgrade or existing local data: back up immediately if anything exists
                val localJson = buildLocalSnapshotJson(sp)
                val hasLocal = countNonEmptyRows(localJson.optString("savedSheetData", "")) > 0 ||
                    localJson.optBoolean("isRandomPassword", false) ||
                    localJson.optString("savedPassword", "").trim().isNotEmpty() ||
                    localJson.optString("customNamesList", "").trim().isNotEmpty()
                if (hasLocal) {
                    uploadLocalSnapshot(appCtx, cleanAgent, cleanUser)
                    uploaded = true
                }
            }

            val finalJson = buildLocalSnapshotJson(sp)
            val finalCount = countNonEmptyRows(finalJson.optString("savedSheetData", ""))
            val finalHasPass = finalJson.optBoolean("isRandomPassword", false) ||
                finalJson.optString("savedPassword", "").trim().isNotEmpty()

            val msg = when {
                restored -> "☁️ ক্লাউড থেকে $finalCount টি অ্যাকাউন্ট ও পাসওয়ার্ড রিস্টোর হয়েছে"
                uploaded -> "☁️ ব্যাকআপ সেভ হয়েছে ($finalCount টি অ্যাকাউন্ট)"
                finalCount > 0 -> "☁️ ডাটা সিঙ্ক আছে ($finalCount টি অ্যাকাউন্ট)"
                else -> "☁️ ক্লাউড ব্যাকআপ চালু"
            }

            Result.success(
                VaultSyncOutcome(
                    restoredFromCloud = restored,
                    uploadedToCloud = uploaded,
                    accountCount = finalCount,
                    hasPassword = finalHasPass,
                    message = msg
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
