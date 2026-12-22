package com.mzanin01.silentvip.data

import android.content.Context
import android.content.SharedPreferences
import com.mzanin01.silentvip.util.ContactMatcher
import com.mzanin01.silentvip.util.PhoneMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VipPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    // --- Instagram state ---
    private val _isFilteringEnabled = MutableStateFlow(readBoolean(KEY_FILTERING_ENABLED, true))
    val isFilteringEnabled: StateFlow<Boolean> = _isFilteringEnabled.asStateFlow()

    private val _isBlacklistEnabled = MutableStateFlow(readBoolean(KEY_BLACKLIST_ENABLED, true))
    val isBlacklistEnabled: StateFlow<Boolean> = _isBlacklistEnabled.asStateFlow()

    private val _vipContacts = MutableStateFlow(readContactSet(KEY_VIP_CONTACTS))
    val vipContacts: StateFlow<List<String>> = _vipContacts.asStateFlow()

    private val _blacklistedContacts = MutableStateFlow(readContactSet(KEY_BLACKLIST_CONTACTS))
    val blacklistedContacts: StateFlow<List<String>> = _blacklistedContacts.asStateFlow()

    private val _recentContacts = MutableStateFlow(readInstagramRecentContacts())
    val recentContacts: StateFlow<List<String>> = _recentContacts.asStateFlow()

    // --- Phone Calls state ---
    private val _isPhoneVipEnabled = MutableStateFlow(readBoolean(KEY_PHONE_VIP_ENABLED, true))
    val isPhoneVipEnabled: StateFlow<Boolean> = _isPhoneVipEnabled.asStateFlow()

    private val _isPhoneBlacklistEnabled = MutableStateFlow(readBoolean(KEY_PHONE_BLACKLIST_ENABLED, true))
    val isPhoneBlacklistEnabled: StateFlow<Boolean> = _isPhoneBlacklistEnabled.asStateFlow()

    private val _phoneVipContacts = MutableStateFlow(readContactSet(KEY_PHONE_VIP_CONTACTS))
    val phoneVipContacts: StateFlow<List<String>> = _phoneVipContacts.asStateFlow()

    private val _phoneBlacklistedContacts = MutableStateFlow(readContactSet(KEY_PHONE_BLACKLIST_CONTACTS))
    val phoneBlacklistedContacts: StateFlow<List<String>> = _phoneBlacklistedContacts.asStateFlow()

    private val _phoneBlockedPrefixes = MutableStateFlow(readContactSet(KEY_PHONE_BLOCKED_PREFIXES))
    val phoneBlockedPrefixes: StateFlow<List<String>> = _phoneBlockedPrefixes.asStateFlow()

    private val _recentPhoneCallers = MutableStateFlow(readPhoneRecentCallers())
    val recentPhoneCallers: StateFlow<List<String>> = _recentPhoneCallers.asStateFlow()

    // --- Global app state ---
    private val _hasCompletedTutorial = MutableStateFlow(readBoolean(KEY_TUTORIAL_COMPLETED, false))
    val hasCompletedTutorial: StateFlow<Boolean> = _hasCompletedTutorial.asStateFlow()

    private val _appLanguage = MutableStateFlow(readAppLanguage())
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    // Strong reference required: SharedPreferences holds listeners via WeakReference.
    private val preferenceChangeListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                KEY_FILTERING_ENABLED -> _isFilteringEnabled.value = readBoolean(KEY_FILTERING_ENABLED, true)
                KEY_BLACKLIST_ENABLED -> _isBlacklistEnabled.value = readBoolean(KEY_BLACKLIST_ENABLED, true)
                KEY_VIP_CONTACTS -> _vipContacts.value = readContactSet(KEY_VIP_CONTACTS)
                KEY_BLACKLIST_CONTACTS -> _blacklistedContacts.value = readContactSet(KEY_BLACKLIST_CONTACTS)
                KEY_RECENT_CONTACTS, KEY_LAST_SEEN_CONTACT -> _recentContacts.value = readInstagramRecentContacts()

                KEY_PHONE_VIP_ENABLED -> _isPhoneVipEnabled.value = readBoolean(KEY_PHONE_VIP_ENABLED, true)
                KEY_PHONE_BLACKLIST_ENABLED -> _isPhoneBlacklistEnabled.value = readBoolean(KEY_PHONE_BLACKLIST_ENABLED, true)
                KEY_PHONE_VIP_CONTACTS -> _phoneVipContacts.value = readContactSet(KEY_PHONE_VIP_CONTACTS)
                KEY_PHONE_BLACKLIST_CONTACTS -> _phoneBlacklistedContacts.value = readContactSet(KEY_PHONE_BLACKLIST_CONTACTS)
                KEY_PHONE_BLOCKED_PREFIXES -> _phoneBlockedPrefixes.value = readContactSet(KEY_PHONE_BLOCKED_PREFIXES)
                KEY_PHONE_RECENT_CALLERS -> _recentPhoneCallers.value = readPhoneRecentCallers()

                KEY_TUTORIAL_COMPLETED -> _hasCompletedTutorial.value = readBoolean(KEY_TUTORIAL_COMPLETED, false)
                KEY_APP_LANGUAGE -> _appLanguage.value = readAppLanguage()
            }
        }

    init {
        sanitizeLegacyDetectedContacts()
        prefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    // --- Global setters ---

    fun setTutorialCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_TUTORIAL_COMPLETED, completed).apply()
        _hasCompletedTutorial.value = completed
    }

    fun setAppLanguage(languageCode: String) {
        prefs.edit().putString(KEY_APP_LANGUAGE, languageCode).apply()
        _appLanguage.value = languageCode
    }

    // --- Instagram methods ---

    fun setFilteringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FILTERING_ENABLED, enabled).apply()
        _isFilteringEnabled.value = enabled
    }

    fun setBlacklistEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLACKLIST_ENABLED, enabled).apply()
        _isBlacklistEnabled.value = enabled
    }

    fun addVipContact(rawName: String): Boolean {
        val cleaned = ContactMatcher.cleanForDisplay(rawName)
        if (cleaned.isEmpty()) return false

        val currentVip = prefs.getStringSet(KEY_VIP_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (currentVip.any { ContactMatcher.matches(cleaned, it) }) return false

        val currentBlacklist = prefs.getStringSet(KEY_BLACKLIST_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val removedFromBlacklist = currentBlacklist.removeAll { ContactMatcher.matches(cleaned, it) }

        currentVip.add(cleaned)
        val editor = prefs.edit().putStringSet(KEY_VIP_CONTACTS, currentVip)
        if (removedFromBlacklist) {
            editor.putStringSet(KEY_BLACKLIST_CONTACTS, currentBlacklist)
            _blacklistedContacts.value = currentBlacklist.sortedBy { it.lowercase() }
        }
        editor.apply()
        _vipContacts.value = currentVip.sortedBy { it.lowercase() }
        return true
    }

    fun removeVipContact(name: String) {
        removeEntryFromSet(KEY_VIP_CONTACTS, name) { _vipContacts.value = it }
    }

    fun addBlacklistedContact(rawName: String): Boolean {
        val cleaned = ContactMatcher.cleanForDisplay(rawName)
        if (cleaned.isEmpty()) return false

        val currentBlacklist = prefs.getStringSet(KEY_BLACKLIST_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (currentBlacklist.any { ContactMatcher.matches(cleaned, it) }) return false

        val currentVip = prefs.getStringSet(KEY_VIP_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val removedFromVip = currentVip.removeAll { ContactMatcher.matches(cleaned, it) }

        currentBlacklist.add(cleaned)
        val editor = prefs.edit().putStringSet(KEY_BLACKLIST_CONTACTS, currentBlacklist)
        if (removedFromVip) {
            editor.putStringSet(KEY_VIP_CONTACTS, currentVip)
            _vipContacts.value = currentVip.sortedBy { it.lowercase() }
        }
        editor.apply()
        _blacklistedContacts.value = currentBlacklist.sortedBy { it.lowercase() }
        return true
    }

    fun removeBlacklistedContact(name: String) {
        removeEntryFromSet(KEY_BLACKLIST_CONTACTS, name) { _blacklistedContacts.value = it }
    }

    fun isVip(callerCandidates: Iterable<String>): Boolean =
        ContactMatcher.matchesAny(callerCandidates, _vipContacts.value)

    fun isBlacklisted(senderCandidates: Iterable<String>): Boolean =
        ContactMatcher.matchesAny(senderCandidates, _blacklistedContacts.value)

    fun recordDetectedContact(rawName: String?) {
        val raw = rawName ?: return
        if (ContactMatcher.isSystemNotificationTitle(raw)) return

        val displayContact = ContactMatcher.extractDisplayContact(raw)
        if (displayContact.isEmpty() || ContactMatcher.isSystemNotificationTitle(displayContact)) return

        val existing = _recentContacts.value.toMutableList()
        existing.removeAll { ContactMatcher.matches(displayContact, it) }
        existing.add(0, displayContact)
        val updated = existing.take(MAX_RECENT_CONTACTS)

        if (updated == _recentContacts.value) return

        prefs.edit()
            .putString(KEY_RECENT_CONTACTS, updated.joinToString(RECENT_SEPARATOR))
            .putString(KEY_LAST_SEEN_CONTACT, displayContact)
            .apply()
        _recentContacts.value = updated
    }

    fun clearRecentContacts() {
        prefs.edit()
            .remove(KEY_RECENT_CONTACTS)
            .remove(KEY_LAST_SEEN_CONTACT)
            .apply()
        _recentContacts.value = emptyList()
    }

    // --- Phone Calls methods ---

    fun setPhoneVipEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PHONE_VIP_ENABLED, enabled).apply()
        _isPhoneVipEnabled.value = enabled
    }

    fun setPhoneBlacklistEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PHONE_BLACKLIST_ENABLED, enabled).apply()
        _isPhoneBlacklistEnabled.value = enabled
    }

    fun addPhoneVipContact(rawEntry: String): Boolean {
        val cleaned = ContactMatcher.cleanForDisplay(rawEntry)
        if (cleaned.isEmpty()) return false

        val currentVip = prefs.getStringSet(KEY_PHONE_VIP_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (currentVip.any { PhoneMatcher.matchesPhoneEntry(cleaned, it) }) return false

        val currentBlacklist = prefs.getStringSet(KEY_PHONE_BLACKLIST_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val removedFromBlacklist = currentBlacklist.removeAll { PhoneMatcher.matchesPhoneEntry(cleaned, it) }

        currentVip.add(cleaned)
        val editor = prefs.edit().putStringSet(KEY_PHONE_VIP_CONTACTS, currentVip)
        if (removedFromBlacklist) {
            editor.putStringSet(KEY_PHONE_BLACKLIST_CONTACTS, currentBlacklist)
            _phoneBlacklistedContacts.value = currentBlacklist.sortedBy { it.lowercase() }
        }
        editor.apply()
        _phoneVipContacts.value = currentVip.sortedBy { it.lowercase() }
        return true
    }

    fun removePhoneVipContact(entry: String) {
        removeEntryFromSet(KEY_PHONE_VIP_CONTACTS, entry) { _phoneVipContacts.value = it }
    }

    fun addPhoneBlacklistedContact(rawEntry: String): Boolean {
        val cleaned = ContactMatcher.cleanForDisplay(rawEntry)
        if (cleaned.isEmpty()) return false

        val currentBlacklist = prefs.getStringSet(KEY_PHONE_BLACKLIST_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (currentBlacklist.any { PhoneMatcher.matchesPhoneEntry(cleaned, it) }) return false

        val currentVip = prefs.getStringSet(KEY_PHONE_VIP_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val removedFromVip = currentVip.removeAll { PhoneMatcher.matchesPhoneEntry(cleaned, it) }

        currentBlacklist.add(cleaned)
        val editor = prefs.edit().putStringSet(KEY_PHONE_BLACKLIST_CONTACTS, currentBlacklist)
        if (removedFromVip) {
            editor.putStringSet(KEY_PHONE_VIP_CONTACTS, currentVip)
            _phoneVipContacts.value = currentVip.sortedBy { it.lowercase() }
        }
        editor.apply()
        _phoneBlacklistedContacts.value = currentBlacklist.sortedBy { it.lowercase() }
        return true
    }

    fun removePhoneBlacklistedContact(entry: String) {
        removeEntryFromSet(KEY_PHONE_BLACKLIST_CONTACTS, entry) { _phoneBlacklistedContacts.value = it }
    }

    /**
     * Adds a blocked phone prefix (e.g. "01 62", "09").
     * Returns AddPrefixResult indicating success, invalid format, or duplicate.
     */
    fun addPhoneBlockedPrefix(rawPrefix: String): AddPrefixResult {
        val formatted = PhoneMatcher.normalizeAndValidatePrefixForDisplay(rawPrefix)
            ?: return AddPrefixResult.INVALID

        val newVariants = PhoneMatcher.expandDialVariants(formatted)
        val current = prefs.getStringSet(KEY_PHONE_BLOCKED_PREFIXES, emptySet())?.toMutableSet() ?: mutableSetOf()
        val alreadyExists = current.any { existing ->
            PhoneMatcher.expandDialVariants(existing).any { it in newVariants }
        }
        if (alreadyExists) return AddPrefixResult.DUPLICATE

        current.add(formatted)
        prefs.edit().putStringSet(KEY_PHONE_BLOCKED_PREFIXES, current).apply()
        _phoneBlockedPrefixes.value = current.sortedBy { it.lowercase() }
        return AddPrefixResult.ADDED
    }

    fun removePhoneBlockedPrefix(prefix: String) {
        removeEntryFromSet(KEY_PHONE_BLOCKED_PREFIXES, prefix) { _phoneBlockedPrefixes.value = it }
    }

    fun isPhoneVip(callerCandidates: Iterable<String>): Boolean =
        PhoneMatcher.matchesAnyPhoneEntry(callerCandidates, _phoneVipContacts.value)

    fun isPhoneExplicitlyBlacklisted(callerCandidates: Iterable<String>): Boolean =
        PhoneMatcher.matchesAnyPhoneEntry(callerCandidates, _phoneBlacklistedContacts.value)

    fun matchesPhoneBlockedPrefix(callerCandidates: Iterable<String>): Boolean =
        PhoneMatcher.matchesAnyPrefix(callerCandidates, _phoneBlockedPrefixes.value)

    fun recordDetectedPhoneCaller(rawDisplay: String?) {
        val cleaned = rawDisplay?.let { ContactMatcher.cleanForDisplay(it) } ?: return
        if (cleaned.isEmpty() || PhoneMatcher.isGenericDialerLabel(cleaned)) return

        val existing = _recentPhoneCallers.value.toMutableList()
        existing.removeAll { PhoneMatcher.matchesPhoneEntry(cleaned, it) }
        existing.add(0, cleaned)
        val updated = existing.take(MAX_RECENT_CONTACTS)

        if (updated == _recentPhoneCallers.value) return

        prefs.edit()
            .putString(KEY_PHONE_RECENT_CALLERS, updated.joinToString(RECENT_SEPARATOR))
            .apply()
        _recentPhoneCallers.value = updated
    }

    fun clearRecentPhoneCallers() {
        prefs.edit().remove(KEY_PHONE_RECENT_CALLERS).apply()
        _recentPhoneCallers.value = emptyList()
    }

    // --- Internal helpers ---

    private fun removeEntryFromSet(
        key: String,
        entry: String,
        onUpdated: (List<String>) -> Unit
    ) {
        val current = prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (current.remove(entry)) {
            prefs.edit().putStringSet(key, current).apply()
            onUpdated(current.sortedBy { it.lowercase() })
        }
    }

    private fun sanitizeLegacyDetectedContacts() {
        val cleaned = readInstagramRecentContacts()
        val rawLegacy = prefs.getString(KEY_LAST_SEEN_CONTACT, null)
        if (rawLegacy != null && ContactMatcher.isSystemNotificationTitle(rawLegacy)) {
            prefs.edit().remove(KEY_LAST_SEEN_CONTACT).apply()
        }
        _recentContacts.value = cleaned
    }

    private fun readBoolean(key: String, default: Boolean): Boolean =
        prefs.getBoolean(key, default)

    private fun readAppLanguage(): String =
        prefs.getString(KEY_APP_LANGUAGE, LANGUAGE_SYSTEM) ?: LANGUAGE_SYSTEM

    private fun readContactSet(key: String): List<String> =
        prefs.getStringSet(key, emptySet())
            ?.map { ContactMatcher.cleanForDisplay(it) }
            ?.filter { it.isNotBlank() }
            ?.sortedBy { it.lowercase() }
            ?: emptyList()

    private fun readInstagramRecentContacts(): List<String> {
        val serialized = prefs.getString(KEY_RECENT_CONTACTS, null)
        val rawItems = if (!serialized.isNullOrBlank()) {
            serialized.split(RECENT_SEPARATOR)
        } else {
            listOfNotNull(prefs.getString(KEY_LAST_SEEN_CONTACT, null))
        }

        val deduplicated = mutableListOf<String>()
        for (item in rawItems) {
            if (ContactMatcher.isSystemNotificationTitle(item)) continue
            val display = ContactMatcher.extractDisplayContact(item)
            if (display.isNotEmpty() &&
                !ContactMatcher.isSystemNotificationTitle(display) &&
                deduplicated.none { ContactMatcher.matches(display, it) }
            ) {
                deduplicated.add(display)
            }
        }
        return deduplicated.take(MAX_RECENT_CONTACTS)
    }

    private fun readPhoneRecentCallers(): List<String> {
        val serialized = prefs.getString(KEY_PHONE_RECENT_CALLERS, null) ?: return emptyList()
        val deduplicated = mutableListOf<String>()
        for (item in serialized.split(RECENT_SEPARATOR)) {
            val cleaned = ContactMatcher.cleanForDisplay(item)
            if (cleaned.isNotEmpty() &&
                !PhoneMatcher.isGenericDialerLabel(cleaned) &&
                deduplicated.none { PhoneMatcher.matchesPhoneEntry(cleaned, it) }
            ) {
                deduplicated.add(cleaned)
            }
        }
        return deduplicated.take(MAX_RECENT_CONTACTS)
    }

    enum class AddPrefixResult {
        ADDED,
        DUPLICATE,
        INVALID
    }

    companion object {
        private const val PREFS_NAME = "silent_vip_prefs"

        // Instagram keys
        private const val KEY_FILTERING_ENABLED = "filtering_enabled"
        private const val KEY_BLACKLIST_ENABLED = "blacklist_enabled"
        private const val KEY_VIP_CONTACTS = "vip_contacts"
        private const val KEY_BLACKLIST_CONTACTS = "blacklist_contacts"
        private const val KEY_LAST_SEEN_CONTACT = "last_seen_contact"
        private const val KEY_RECENT_CONTACTS = "recent_contacts_v2"

        // Phone keys
        private const val KEY_PHONE_VIP_ENABLED = "phone_vip_enabled"
        private const val KEY_PHONE_BLACKLIST_ENABLED = "phone_blacklist_enabled"
        private const val KEY_PHONE_VIP_CONTACTS = "phone_vip_contacts"
        private const val KEY_PHONE_BLACKLIST_CONTACTS = "phone_blacklist_contacts"
        private const val KEY_PHONE_BLOCKED_PREFIXES = "phone_blocked_prefixes"
        private const val KEY_PHONE_RECENT_CALLERS = "phone_recent_callers"

        // Global keys
        private const val KEY_TUTORIAL_COMPLETED = "tutorial_completed"
        private const val KEY_APP_LANGUAGE = "app_language"

        private const val RECENT_SEPARATOR = "\n"
        private const val MAX_RECENT_CONTACTS = 4

        const val LANGUAGE_SYSTEM = "system"
        const val LANGUAGE_FR = "fr"
        const val LANGUAGE_EN = "en"
        const val LANGUAGE_ES = "es"

        @Volatile
        private var instance: VipPreferences? = null

        fun getInstance(context: Context): VipPreferences {
            return instance ?: synchronized(this) {
                instance ?: VipPreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}
