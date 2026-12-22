package com.mzanin01.silentvip.util

object PhoneMatcher {

    private val PHONE_ALLOWED_CHARS_REGEX = Regex("^[+0-9\\s.()\\-/]+$")
    private val NON_DIGIT_OR_PLUS_REGEX = Regex("[^+0-9]")
    private val EMBEDDED_PHONE_REGEX = Regex("(\\+\\d[\\d\\s.()\\-]{4,}\\d|0\\d[\\d\\s.()\\-]{4,}\\d)")
    private val PREFIX_SPLIT_CHARS_REGEX = Regex("[\\s.()\\-/]+")

    // Country codes that use a leading '0' trunk prefix in national dialing format (France +33, Belgium +32, Switzerland +41, UK +44, Germany +49)
    private val TRUNK_ZERO_COUNTRY_CODES = listOf("33", "32", "41", "44", "49")
    // Country codes without trunk '0' (Spain +34)
    private val DIRECT_COUNTRY_CODES = listOf("34")

    /**
     * Formats and validates a user-entered blocked prefix (e.g., "01 62", "09", "+33 1 62").
     * Returns null if invalid or shorter than 2 digits (to prevent blocking all calls with "0").
     */
    fun normalizeAndValidatePrefixForDisplay(rawPrefix: String): String? {
        val cleaned = ContactMatcher.cleanForDisplay(rawPrefix)
        if (cleaned.isEmpty() || !PHONE_ALLOWED_CHARS_REGEX.matches(cleaned)) return null

        val compact = compactDialString(cleaned)
        val digitCount = compact.count { it.isDigit() }
        if (digitCount < 2) return null

        // Ensure '+' only appears at index 0 if present
        if (compact.indexOf('+', startIndex = 1) != -1) return null

        // Format French 0X... prefixes cleanly in pairs ("0162" -> "01 62", "094" -> "09 4")
        return if (!compact.startsWith("+") && compact.startsWith("0") && compact.length <= 10) {
            compact.chunked(2).joinToString(" ")
        } else {
            cleaned.replace(PREFIX_SPLIT_CHARS_REGEX, " ").trim()
        }
    }

    /**
     * Extracts canonical dial strings from a phone number or prefix so national ("0162...")
     * and international ("+33162...", "0033162...") representations match seamlessly.
     */
    fun expandDialVariants(rawDial: String): Set<String> {
        val compact0 = compactDialString(rawDial)
        if (compact0.count { it.isDigit() } < 2) return emptySet()

        val base = if (compact0.startsWith("00") && compact0.length > 4) {
            "+" + compact0.substring(2)
        } else {
            compact0
        }

        val variants = linkedSetOf(base)

        if (base.startsWith("+")) {
            val withoutPlus = base.substring(1)
            for (cc in TRUNK_ZERO_COUNTRY_CODES) {
                if (withoutPlus.startsWith(cc) && withoutPlus.length > cc.length) {
                    val nationalRest = withoutPlus.substring(cc.length).trimStart('0')
                    if (nationalRest.isNotEmpty()) {
                        variants.add("0$nationalRest")
                    }
                }
            }
            for (cc in DIRECT_COUNTRY_CODES) {
                if (withoutPlus.startsWith(cc) && withoutPlus.length > cc.length) {
                    variants.add(withoutPlus.substring(cc.length))
                }
            }
        } else if (base.startsWith("0") && base.length >= 2 && base[1] != '0') {
            val withoutTrunk = base.substring(1)
            for (cc in TRUNK_ZERO_COUNTRY_CODES) {
                variants.add("+$cc$withoutTrunk")
            }
        }

        return variants
    }

    /**
     * Extracts all phone number strings present inside a notification candidate or "Name · 06 12 34 56 78" label.
     */
    fun extractPhoneNumbersFromText(rawText: String): Set<String> {
        val cleaned = ContactMatcher.cleanForDisplay(rawText)
        if (cleaned.isEmpty()) return emptySet()

        val results = linkedSetOf<String>()

        if (cleaned.startsWith("tel:", ignoreCase = true)) {
            val telPart = cleaned.substring(4).trim()
            results.addAll(expandDialVariants(telPart))
        }

        if (looksLikePurePhoneNumber(cleaned)) {
            results.addAll(expandDialVariants(cleaned))
        } else {
            for (match in EMBEDDED_PHONE_REGEX.findAll(cleaned)) {
                results.addAll(expandDialVariants(match.value))
            }
        }

        return results.filter { it.count(Char::isDigit) >= 4 }.toSet()
    }

    fun looksLikePurePhoneNumber(text: String): Boolean {
        val cleaned = ContactMatcher.cleanForDisplay(text)
        if (cleaned.isEmpty() || !PHONE_ALLOWED_CHARS_REGEX.matches(cleaned)) return false
        return cleaned.count { it.isDigit() } >= 4
    }

    /**
     * Checks if any phone number extracted from [incomingCandidates] starts with any prefix in [blockedPrefixes].
     * Example: blocked prefix "01 62" matches incoming "01 62 34 56 78", "+33 1 62 34 56 78", and "0033162345678".
     */
    fun matchesAnyPrefix(
        incomingCandidates: Iterable<String>,
        blockedPrefixes: Iterable<String>
    ): Boolean {
        val incomingNumberVariants = incomingCandidates
            .flatMap { extractPhoneNumbersFromText(it) }
            .toSet()
        if (incomingNumberVariants.isEmpty()) return false

        for (rawPrefix in blockedPrefixes) {
            val prefixVariants = expandDialVariants(rawPrefix)
            for (pVar in prefixVariants) {
                if (incomingNumberVariants.any { num -> num.startsWith(pVar) }) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Matches an incoming phone caller (by contact name, phone number, or "Name · Number" format)
     * against a saved phone VIP or Blacklist entry.
     */
    fun matchesPhoneEntry(incomingCandidate: String, savedEntry: String): Boolean {
        return matchesAnyPhoneEntry(listOf(incomingCandidate), listOf(savedEntry))
    }

    fun matchesAnyPhoneEntry(
        incomingCandidates: Iterable<String>,
        savedList: Iterable<String>
    ): Boolean {
        val candidatesList = incomingCandidates.map { ContactMatcher.cleanForDisplay(it) }.filter { it.isNotEmpty() }
        if (candidatesList.isEmpty()) return false

        val incomingNumbers = candidatesList.flatMap { extractPhoneNumbersFromText(it) }.toSet()
        val incomingNameKeys = candidatesList
            .filterNot { it.startsWith("tel:", ignoreCase = true) || looksLikePurePhoneNumber(it) }
            .flatMap { extractNameParts(it) }
            .map { ContactMatcher.normalizeComparisonKey(it) }
            .filter { it.isNotEmpty() }
            .toSet()

        for (saved in savedList) {
            val cleanedSaved = ContactMatcher.cleanForDisplay(saved)
            if (cleanedSaved.isEmpty()) continue

            // 1. Phone number match (handles 06... == +33 6...)
            val savedNumbers = extractPhoneNumbersFromText(cleanedSaved)
            if (savedNumbers.isNotEmpty() && incomingNumbers.isNotEmpty()) {
                if (savedNumbers.any { it in incomingNumbers }) {
                    return true
                }
            }

            // 2. Contact name match (handles "Maman · 06 12 34 56 78" matching incoming "Maman")
            if (!looksLikePurePhoneNumber(cleanedSaved)) {
                val savedNameKeys = extractNameParts(cleanedSaved)
                    .map { ContactMatcher.normalizeComparisonKey(it) }
                    .filter { it.isNotEmpty() }
                if (savedNameKeys.any { it in incomingNameKeys }) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Checks whether a notification text from a Dialer app is a generic system label
     * ("Appel entrant", "Appel manqué", "Incoming call", "Missed call", etc.) rather than a caller name/number.
     */
    fun isGenericDialerLabel(rawText: String): Boolean {
        val cleaned = ContactMatcher.cleanForDisplay(rawText)
        if (cleaned.isEmpty()) return true
        if (looksLikePurePhoneNumber(cleaned)) return false
        if (ContactMatcher.isSystemNotificationTitle(cleaned)) return true

        val key = ContactMatcher.normalizeComparisonKey(cleaned)
        return GENERIC_DIALER_KEYS.any { key == it || key.startsWith(it) }
    }

    private val GENERIC_DIALER_KEYS = listOf(
        "appelentrant",
        "appelmanque",
        "appelsmanques",
        "appelencours",
        "appelvocale",
        "appeltelephonique",
        "numeroinconnu",
        "numeromasque",
        "numeroprive",
        "inconnu",
        "telephone",
        "incomingcall",
        "missedcall",
        "missedcalls",
        "ongoingcall",
        "currentcall",
        "unknown",
        "unknowncaller",
        "privatenumber",
        "phone",
        "llamadaentrante",
        "llamadaperdida",
        "llamadasperdidas",
        "llamadaencurso",
        "numerodesconocido",
        "numerooculto",
        "telefono"
    )

    private fun extractNameParts(text: String): List<String> {
        val parts = mutableListOf(text)
        if (text.contains("·")) {
            text.split("·").map { it.trim() }.filter { it.isNotEmpty() && !looksLikePurePhoneNumber(it) }
                .let { parts.addAll(it) }
        }
        val withoutParenPhone = EMBEDDED_PHONE_REGEX.replace(text, "")
            .replace("()", "")
            .replace("·", "")
            .trim()
        if (withoutParenPhone.isNotEmpty()) {
            parts.add(withoutParenPhone)
        }
        return parts
    }

    private fun compactDialString(raw: String): String {
        val cleaned = ContactMatcher.cleanForDisplay(raw)
        return NON_DIGIT_OR_PLUS_REGEX.replace(cleaned, "")
    }
}
