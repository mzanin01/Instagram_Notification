package com.mzanin01.silentvip.util

import java.text.Normalizer
import java.util.Locale

object ContactMatcher {

    // Invisible directional & zero-width formatting chars often injected by Android BidiFormatter
    // Note: \u200D (ZWJ) and \uFE0F (VS16) are intentionally preserved so compound emojis stay intact.
    private val INVISIBLE_FORMAT_REGEX =
        Regex("[\\u200B\\u200C\\u200E\\u200F\\u202A-\\u202E\\u2060-\\u206F\\uFEFF]")

    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val BRACKET_PREFIX_REGEX = Regex("^\\[([^\\]]+)\\]\\s*(.+)$")
    private val ACCOUNT_COLON_PREFIX_REGEX = Regex("^[^:]{1,40}\\s*:\\s+(.+)$")
    private val COMBINING_DIACRITICS_REGEX = Regex("\\p{Mn}+")
    private val TRAILING_ELLIPSIS_PUNCT_REGEX = Regex("[.…!?:;\\s]+$")

    private val NEW_MESSAGES_COUNT_REGEX = Regex(
        "^\\d+\\s+(nouveau(x)?\\s+message(s)?|new\\s+message(s)?|nuevo(s)?\\s+mensaje(s)?|" +
            "nouvelle(s)?\\s+notification(s)?|new\\s+notification(s)?|nueva(s)?\\s+notificacion(es)?).*$"
    )

    private val EXACT_SYSTEM_TITLES = setOf(
        "instagram",
        "instagram direct",
        "direct",
        "threads",
        "meta",
        "envoi",
        "envoie",
        "sending",
        "enviando",
        "vous",
        "you",
        "tu"
    )

    private val SYSTEM_TITLE_PREFIXES = listOf(
        // Français
        "envoi du message",
        "envoie du message",
        "envoi de message",
        "envoie de message",
        "envoi d'un message",
        "envoi d un message",
        "envoi des messages",
        "envoi en cours",
        "message envoye",
        "messages envoyes",
        "echec de l'envoi",
        "echec de l envoi",
        "echec d'envoi",
        "echec d envoi",
        "impossible d'envoyer",
        "impossible d envoyer",
        "message non envoye",
        "publication en cours",
        "importation en cours",
        "telechargement en cours",
        "preparation en cours",
        "appel video entrant",
        "appel audio entrant",
        "appel entrant",
        "appel en cours",
        "appel video en cours",
        "appel audio en cours",
        "appel manque",
        "appel video manque",
        "appel audio manque",
        "appel termine",
        "nouveau message",
        "nouveaux messages",
        "nouvelle notification",
        "nouvelles notifications",
        // English
        "sending message",
        "sending messages",
        "sending a message",
        "message sent",
        "messages sent",
        "failed to send",
        "couldn't send",
        "could not send",
        "message not sent",
        "posting to",
        "uploading",
        "downloading",
        "finishing up",
        "incoming video call",
        "incoming audio call",
        "incoming call",
        "ongoing call",
        "ongoing video call",
        "ongoing audio call",
        "missed call",
        "missed video call",
        "missed audio call",
        "call ended",
        "new message",
        "new messages",
        "new notification",
        "new notifications",
        // Español
        "enviando mensaje",
        "enviando mensajes",
        "enviando un mensaje",
        "mensaje enviado",
        "mensajes enviados",
        "error al enviar",
        "no se pudo enviar",
        "fallo al enviar",
        "publicando",
        "subiendo",
        "descargando",
        "videollamada entrante",
        "llamada de audio entrante",
        "llamada entrante",
        "llamada en curso",
        "videollamada en curso",
        "llamada perdida",
        "videollamada perdida",
        "llamada finalizada",
        "nuevo mensaje",
        "nuevos mensajes",
        "nueva notificacion",
        "nuevas notificaciones"
    )

    /**
     * Cleans invisible Unicode formatting characters and normalizes whitespace for UI display.
     */
    fun cleanForDisplay(raw: String): String {
        return raw
            .replace(INVISIBLE_FORMAT_REGEX, "")
            .replace('\u00A0', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    /**
     * Extracts the clean contact display name by stripping Instagram multi-account prefixes
     * such as "Monpseudo : la personne" or "[Monpseudo] la personne".
     */
    fun extractDisplayContact(rawTitle: String): String {
        var current = cleanForDisplay(rawTitle)
        if (current.isEmpty()) return ""

        BRACKET_PREFIX_REGEX.matchEntire(current)?.let { match ->
            val remainder = match.groupValues[2].trim()
            if (remainder.isNotEmpty()) {
                current = remainder
            }
        }

        ACCOUNT_COLON_PREFIX_REGEX.matchEntire(current)?.let { match ->
            val remainder = match.groupValues[1].trim()
            if (remainder.isNotEmpty()) {
                current = remainder
            }
        }

        return current
    }

    /**
     * Returns true if the notification title is a generic/transient Instagram status message
     * (e.g. "Envoi du message...", "Sending message...", "Instagram", "3 nouveaux messages").
     */
    fun isSystemNotificationTitle(rawTitle: String): Boolean {
        val cleaned = cleanForDisplay(rawTitle)
        if (cleaned.isEmpty()) return true

        val stripped = extractDisplayContact(cleaned)
        return isSingleStringSystemTitle(cleaned) || isSingleStringSystemTitle(stripped)
    }

    private fun isSingleStringSystemTitle(text: String): Boolean {
        val normalized = stripAccents(text)
            .lowercase(Locale.ROOT)
            .replace('’', '\'')
            .replace(TRAILING_ELLIPSIS_PUNCT_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        if (normalized.isEmpty()) return true
        if (normalized in EXACT_SYSTEM_TITLES) return true
        if (NEW_MESSAGES_COUNT_REGEX.matches(normalized)) return true

        return SYSTEM_TITLE_PREFIXES.any { prefix ->
            normalized == prefix ||
                normalized.startsWith("$prefix ") ||
                normalized.startsWith("$prefix.") ||
                normalized.startsWith("$prefix…") ||
                normalized.startsWith("$prefix:")
        }
    }

    /**
     * Produces normalized keys for a notification sender string.
     * For "Monpseudo : la personne", returns normalized keys for BOTH
     * "Monpseudo : la personne" and "la personne", while NEVER returning "Monpseudo" alone.
     */
    fun extractCandidateKeys(rawText: String): Set<String> {
        val cleaned = cleanForDisplay(rawText)
        if (cleaned.isEmpty()) return emptySet()

        val variants = linkedSetOf<String>()
        variants.add(cleaned)

        // Strip leading [Account] prefix if present
        var working = cleaned
        BRACKET_PREFIX_REGEX.matchEntire(working)?.let { match ->
            val afterBracket = match.groupValues[2].trim()
            if (afterBracket.isNotEmpty()) {
                variants.add(afterBracket)
                working = afterBracket
            }
        }

        // Strip leading "Account :" prefix(es) (with or without spaces around ':')
        val firstColon = working.indexOf(':')
        if (firstColon in 1 until working.lastIndex) {
            val afterFirstColon = working.substring(firstColon + 1).trim()
            if (afterFirstColon.isNotEmpty()) {
                variants.add(afterFirstColon)
            }
            val lastColon = working.lastIndexOf(':')
            if (lastColon > firstColon && lastColon < working.lastIndex) {
                val afterLastColon = working.substring(lastColon + 1).trim()
                if (afterLastColon.isNotEmpty()) {
                    variants.add(afterLastColon)
                }
            }
        }

        return variants
            .map { normalizeComparisonKey(it) }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    /**
     * Normalizes a contact name for comparison so that:
     * - "la personne" == "Lapersonne" == "@la_personne" (case, spaces, accents, leading @ ignored)
     */
    fun normalizeComparisonKey(raw: String): String {
        val cleaned = cleanForDisplay(raw).trimStart('@')
        if (cleaned.isEmpty()) return ""

        val withoutAccents = stripAccents(cleaned)
        return withoutAccents
            .lowercase(Locale.ROOT)
            .replace(MULTI_SPACE_REGEX, "")
    }

    /**
     * Checks whether an incoming notification sender matches a saved whitelist/blacklist entry.
     */
    fun matches(incomingSender: String, savedEntry: String): Boolean {
        val incomingKeys = extractCandidateKeys(incomingSender)
        if (incomingKeys.isEmpty()) return false

        val savedKeys = extractCandidateKeys(savedEntry)
        if (savedKeys.isEmpty()) return false

        return incomingKeys.any { it in savedKeys }
    }

    /**
     * Checks whether any extracted sender candidate from a notification matches any entry in [savedList].
     */
    fun matchesAny(incomingCandidates: Iterable<String>, savedList: Iterable<String>): Boolean {
        val allIncomingKeys = incomingCandidates
            .flatMap { extractCandidateKeys(it) }
            .toSet()
        if (allIncomingKeys.isEmpty()) return false

        for (saved in savedList) {
            val savedKeys = extractCandidateKeys(saved)
            if (savedKeys.any { it in allIncomingKeys }) {
                return true
            }
        }
        return false
    }

    private fun stripAccents(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return COMBINING_DIACRITICS_REGEX.replace(decomposed, "")
    }
}
