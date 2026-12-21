package com.rc.admin.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class TelegramVerifyResult(
    val isValid: Boolean,
    val normalizedUsername: String = "",
    val displayName: String = "",
    val errorMessage: String = ""
)

object TelegramUsernameVerifier {
    private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{5,32}$")
    private val TITLE_REGEX = Regex(
        """<div\s+class="tgme_page_title"[^>]*>\s*<span[^>]*>(.*?)</span>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val TITLE_FALLBACK_REGEX = Regex(
        """<div\s+class="tgme_page_title"[^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val EXTRA_REGEX = Regex(
        """<div\s+class="tgme_page_extra"[^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val OG_TITLE_REGEX = Regex(
        """<meta\s+property="og:title"\s+content="([^"]*)"""",
        RegexOption.IGNORE_CASE
    )
    private val TAG_REGEX = Regex("<[^>]+>")

    fun normalize(raw: String): String {
        return raw.trim().removePrefix("@").removePrefix("https://t.me/").removePrefix("http://t.me/")
            .removePrefix("t.me/").trim().trimEnd('/')
    }

    suspend fun verify(rawUsername: String): TelegramVerifyResult = withContext(Dispatchers.IO) {
        val clean = normalize(rawUsername)
        if (!USERNAME_REGEX.matches(clean)) {
            return@withContext TelegramVerifyResult(
                isValid = false,
                normalizedUsername = clean,
                errorMessage = "সঠিক Telegram @username দিন (৫–৩২ অক্ষর, শুধু ইংরেজি অক্ষর, সংখ্যা ও _)।"
            )
        }

        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://t.me/$clean")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
            val code = conn.responseCode
            if (code == 404) {
                return@withContext TelegramVerifyResult(
                    isValid = false,
                    normalizedUsername = clean,
                    errorMessage = "@$clean এই নামে কোনো Telegram অ্যাকাউন্ট পাওয়া যায়নি।"
                )
            }
            if (code !in 200..299) {
                return@withContext TelegramVerifyResult(
                    isValid = false,
                    normalizedUsername = clean,
                    errorMessage = "Telegram যাচাই করা যায়নি (HTTP $code)। আবার চেষ্টা করুন।"
                )
            }
            val html = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                val sb = StringBuilder()
                val buf = CharArray(4096)
                var total = 0
                while (total < 65536) {
                    val n = reader.read(buf)
                    if (n <= 0) break
                    sb.append(buf, 0, n)
                    total += n
                }
                sb.toString()
            }

            val rawTitle = TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
                ?: TITLE_FALLBACK_REGEX.find(html)?.groupValues?.getOrNull(1)
                ?: ""
            val cleanTitle = rawTitle.replace(TAG_REGEX, "").trim()
            val cleanExtra = EXTRA_REGEX.find(html)?.groupValues?.getOrNull(1)
                ?.replace(TAG_REGEX, "")?.trim().orEmpty()
            val ogTitle = OG_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim().orEmpty()

            val ogLooksGeneric = ogTitle.isEmpty() ||
                ogTitle.equals("Telegram: Contact @$clean", ignoreCase = true) ||
                ogTitle.equals("Telegram: Launch @", ignoreCase = true) ||
                ogTitle.startsWith("Telegram: Contact @", ignoreCase = true)

            val exists = cleanTitle.isNotEmpty() || cleanExtra.isNotEmpty() || !ogLooksGeneric
            if (!exists) {
                return@withContext TelegramVerifyResult(
                    isValid = false,
                    normalizedUsername = clean,
                    errorMessage = "@$clean এই ইউজারনেমে কোনো Telegram অ্যাকাউন্ট পাওয়া যায়নি!"
                )
            }

            TelegramVerifyResult(
                isValid = true,
                normalizedUsername = clean,
                displayName = cleanTitle.ifBlank { ogTitle.ifBlank { "@$clean" } }
            )
        } catch (_: Exception) {
            TelegramVerifyResult(
                isValid = false,
                normalizedUsername = clean,
                errorMessage = "Telegram যাচাই করা যায়নি। ইন্টারনেট চেক করে আবার চেষ্টা করুন।"
            )
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {}
        }
    }
}
