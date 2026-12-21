package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom

data class TempMailMessage(
    val mailId: Long,
    val from: String,
    val subject: String,
    val text: String,
    val otp: String
)

sealed class TempMailInboxResult {
    data class Success(val messages: List<TempMailMessage>) : TempMailInboxResult()
    data class Error(val message: String) : TempMailInboxResult()
}

object TempMailPlusClient {

    private const val BASE_URL = "https://tempmail.plus/api"
    private val random = SecureRandom()

    val SUPPORTED_DOMAINS = listOf(
        "mailto.plus",
        "fexpost.com",
        "fexbox.org",
        "mailbox.in.ua",
        "rover.info",
        "inpwa.com",
        "intopwa.com",
        "tofeat.com",
        "chitthi.in"
    )

    private val PREFIX_WORDS = listOf(
        "alex", "mason", "noah", "liam", "ethan", "lucas", "jacob", "logan",
        "ryan", "owen", "caleb", "nate", "evan", "dylan", "tyler", "adam",
        "leo", "zack", "cole", "max", "sara", "maya", "aria", "nora",
        "chloe", "emma", "lily", "zoe", "ruby", "mila", "hana", "lena"
    )

    fun generateFreshEmailAddress(previousEmail: String = ""): String {
        val prevDomain = previousEmail.substringAfter('@', "").lowercase()
        val domainPool = SUPPORTED_DOMAINS.filterNot { it == prevDomain }.ifEmpty { SUPPORTED_DOMAINS }
        val domain = domainPool[random.nextInt(domainPool.size)]
        val word = PREFIX_WORDS[random.nextInt(PREFIX_WORDS.size)]
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val suffix = buildString(6) {
            repeat(6) { append(chars[random.nextInt(chars.length)]) }
        }
        return "$word$suffix@$domain"
    }

    suspend fun createAndVerifyMailbox(previousEmail: String = ""): Result<String> = withContext(Dispatchers.IO) {
        var lastError: Throwable = IllegalStateException("TempMail creation failed")
        repeat(3) {
            val candidate = generateFreshEmailAddress(previousEmail)
            when (val probe = fetchInbox(candidate, firstId = 0L)) {
                is TempMailInboxResult.Success -> return@withContext Result.success(candidate)
                is TempMailInboxResult.Error -> {
                    lastError = IllegalStateException(probe.message)
                }
            }
        }
        Result.failure(lastError)
    }

    suspend fun fetchInbox(email: String, firstId: Long = 0L): TempMailInboxResult = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@")) {
            return@withContext TempMailInboxResult.Error("Invalid email")
        }
        try {
            val encodedEmail = URLEncoder.encode(cleanEmail, "UTF-8")
            val raw = httpGet("$BASE_URL/mails?email=$encodedEmail&first_id=$firstId&epin=")
            val root = JSONObject(raw)
            val err = root.optString("err").trim()
            if (err.isNotEmpty() && err != "false" && err != "null") {
                return@withContext TempMailInboxResult.Error(err)
            }
            val arr = root.optJSONArray("mail_list") ?: JSONArray()
            val out = ArrayList<TempMailMessage>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optLong("mail_id", 0L)
                if (id <= 0L) continue
                val from = obj.optString("from_mail").ifBlank { obj.optString("from_name") }
                val subject = obj.optString("subject")
                var bodyText = obj.optString("text").ifBlank { obj.optString("html") }
                if (bodyText.isBlank()) {
                    bodyText = fetchSingleMailBody(cleanEmail, id)
                }
                val combined = "$subject\n$bodyText"
                val otp = extractOtpFromMail(combined)
                out.add(
                    TempMailMessage(
                        mailId = id,
                        from = from,
                        subject = subject,
                        text = bodyText,
                        otp = otp
                    )
                )
            }
            TempMailInboxResult.Success(out)
        } catch (t: Throwable) {
            TempMailInboxResult.Error(t.message ?: "Network error")
        }
    }

    private fun fetchSingleMailBody(email: String, mailId: Long): String {
        return try {
            val encodedEmail = URLEncoder.encode(email, "UTF-8")
            val raw = httpGet("$BASE_URL/mails/$mailId?email=$encodedEmail&epin=")
            val obj = JSONObject(raw)
            val plain = obj.optString("text")
            if (plain.isNotBlank()) plain
            else obj.optString("html").replace(Regex("<[^>]+>"), " ")
        } catch (_: Throwable) {
            ""
        }
    }

    fun extractOtpFromMail(rawText: String): String {
        if (rawText.isBlank()) return ""
        val clean = rawText
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val fbCodeMatch = Regex("""\bFB-(\d{4,8})\b""", RegexOption.IGNORE_CASE).find(clean)
        if (fbCodeMatch != null) return fbCodeMatch.groupValues[1]

        val keywordCode = Regex(
            """(?i)(?:code|otp|confirm(?:ation)?|verification|pin|is|কোড)[:\s#-]*([0-9]{4,8})\b"""
        ).find(clean)
        if (keywordCode != null) return keywordCode.groupValues[1]

        val fiveToEightDigits = Regex("""\b(\d{5,8})\b""").find(clean)
        if (fiveToEightDigits != null) return fiveToEightDigits.groupValues[1]

        val fourDigits = Regex("""\b(\d{4})\b""").find(clean)
        return fourDigits?.groupValues?.get(1).orEmpty()
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 10000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("Referer", "https://tempmail.plus/en/")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { s ->
                BufferedReader(InputStreamReader(s)).readText()
            }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            body
        } finally {
            conn.disconnect()
        }
    }
}
