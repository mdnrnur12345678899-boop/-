package com.example.data

import java.text.Normalizer
import java.util.Locale

internal object DefaultNameBank {

    const val MAX_NAME_POOL_SIZE: Int = 2_000

    private val BLOCKED_NAME_TOKENS: Set<String> = setOf(
        "md", "mr", "mrs", "ms", "miss", "dr", "prof", "sir", "madam", "mx",
        "st", "sk", "al", "el", "de", "la", "da", "di", "le", "do",
        "van", "der", "den", "ben", "bin", "ibn", "abu",
        "test", "admin", "user", "facebook", "meta", "fb", "fake", "demo",
        "null", "none", "unknown", "account", "official", "support"
    )

    private val VALID_PART_REGEX = Regex("^[A-Z][a-z]{2,19}$")

    fun isValidFacebookNamePart(raw: String): Boolean {
        val trimmed = raw.trim()
        return VALID_PART_REGEX.matches(trimmed) && trimmed.lowercase(Locale.US) !in BLOCKED_NAME_TOKENS
    }

    fun sanitizeNamePart(raw: String, fallback: String): String {
        val tokens = extractValidTokens(raw)
        return tokens.firstOrNull() ?: fallback
    }

    private fun extractValidTokens(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val preMapped = buildString(raw.length) {
            for (ch in raw) {
                when (ch) {
                    'İ' -> append('I')
                    'ı' -> append('i')
                    'Ł' -> append('L')
                    'ł' -> append('l')
                    'Ø' -> append('O')
                    'ø' -> append('o')
                    'Đ' -> append('D')
                    'đ' -> append('d')
                    'ß' -> append("ss")
                    'Æ' -> append("Ae")
                    'æ' -> append("ae")
                    'Œ' -> append("Oe")
                    'œ' -> append("oe")
                    else -> append(ch)
                }
            }
        }
        val normalized = Normalizer.normalize(preMapped, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return normalized
            .split(Regex("[^A-Za-z]+"))
            .mapNotNull { token ->
                val lower = token.lowercase(Locale.US)
                if (lower.length in 3..20 && lower !in BLOCKED_NAME_TOKENS) {
                    lower.replaceFirstChar { it.uppercaseChar() }
                } else {
                    null
                }
            }
    }

    fun resolveNamePair(
        customNamesList: String,
        targetGender: String,
        index: Int,
        rangeInput: String = "",
        nextIndexOut: ((Int) -> Unit)? = null
    ): Triple<String, String, String> {
        val normGender = if (targetGender.equals("female", ignoreCase = true)) "female" else "male"
        val fallbackTriple = getName(normGender, index, rangeInput)
        val trimmedList = customNamesList.trim()
        if (trimmedList.isNotEmpty()) {
            val allLines = trimmedList
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(MAX_NAME_POOL_SIZE)
            if (allLines.isNotEmpty()) {
                val matchingLines = allLines.filter { line ->
                    val parts = if (line.contains("|")) line.split("|") else line.split(Regex("\\s+"))
                    val g = parts.getOrNull(2)?.trim()?.lowercase(Locale.US).orEmpty()
                    if (normGender == "female") g.startsWith("f") else g.startsWith("m")
                }
                val pool = if (matchingLines.isNotEmpty()) matchingLines else allLines
                val currentIndex = index.mod(pool.size)
                val nextIndex = (currentIndex + 1).mod(pool.size)
                nextIndexOut?.invoke(nextIndex)
                val line = pool[currentIndex]
                if (line.contains("|")) {
                    val parts = line.split("|")
                    val fName = sanitizeNamePart(parts.getOrNull(0).orEmpty(), fallbackTriple.first)
                    val lName = sanitizeNamePart(parts.getOrNull(1).orEmpty(), fallbackTriple.second)
                    val safeLast = if (lName.equals(fName, ignoreCase = true) && !fallbackTriple.second.equals(fName, ignoreCase = true)) {
                        fallbackTriple.second
                    } else {
                        lName
                    }
                    return Triple(fName, safeLast, normGender)
                } else {
                    val tokens = extractValidTokens(line)
                    if (tokens.isNotEmpty()) {
                        val fName = tokens[0]
                        val lName = tokens.drop(1).firstOrNull { !it.equals(fName, ignoreCase = true) }
                            ?: fallbackTriple.second
                        return Triple(fName, lName, normGender)
                    }
                }
            }
        }
        nextIndexOut?.invoke((index + 1).mod(MAX_NAME_POOL_SIZE))
        return fallbackTriple
    }

    fun getName(targetGender: String, index: Int, rangeInput: String = ""): Triple<String, String, String> {
        val cappedIndex = index.mod(MAX_NAME_POOL_SIZE)
        if (rangeInput.isNotBlank()) {
            return RegionalNameBank.getNameForRange(rangeInput, targetGender, cappedIndex)
        }
        val isFemale = targetGender.equals("female", ignoreCase = true)
        val firstList = if (isFemale) femaleFirst else maleFirst
        val lastList = if (isFemale) femaleLast else maleLast
        val fName = firstList[cappedIndex.mod(firstList.size)]
        val lName = lastList[(cappedIndex / firstList.size).mod(lastList.size)]
        return Triple(fName, lName, if (isFemale) "female" else "male")
    }

    private val maleFirst = listOf(
        "David", "James", "John", "Robert", "Michael", "William", "Richard", "Joseph", "Thomas", "Charles",
        "Christopher", "Daniel", "Matthew", "Anthony", "Mark", "Donald", "Steven", "Paul", "Andrew", "Joshua"
    )
    private val maleLast = listOf(
        "Smith", "Johnson", "Williams", "Brown", "Jones", "Miller", "Davis", "Garcia", "Rodriguez", "Wilson",
        "Martinez", "Anderson", "Taylor", "Thomas", "Hernandez", "Moore", "Martin", "Jackson", "Thompson", "White"
    )
    private val femaleFirst = listOf(
        "Mary", "Patricia", "Jennifer", "Linda", "Elizabeth", "Barbara", "Susan", "Jessica", "Sarah", "Karen",
        "Lisa", "Nancy", "Betty", "Margaret", "Sandra", "Ashley", "Kimberly", "Emily", "Donna", "Michelle"
    )
    private val femaleLast = listOf(
        "Miller", "Smith", "Johnson", "Williams", "Brown", "Jones", "Davis", "Garcia", "Rodriguez", "Wilson",
        "Martinez", "Anderson", "Taylor", "Thomas", "Hernandez", "Moore", "Martin", "Jackson", "Thompson", "White"
    )
}
