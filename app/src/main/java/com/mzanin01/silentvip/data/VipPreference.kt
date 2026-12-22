package com.mzanin01.silentvip.data

import android.content.Context
import android.content.SharedPreferences
import com.mzanin01.silentvip.util.ContactMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VipPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _isFilteringEnabled = MutableStateFlow(readFilteringEnabled())
    val isFilteringEnabled: StateFlow<Boolean> = _isFilteringEnabled.asStateFlow()

    private val _isBlacklistEnabled = MutableStateFlow(readBlacklistEnabled())
    val isBlacklistEnabled: StateFlow<Boolean> = _isBlacklistEnabled.asStateFlow()

    private val _vipContacts = MutableStateFlow(readContactSet(KEY_VIP_CONTACTS))
    val vipContacts: StateFlow<List<String>> = _vipContacts.asStateFlow()

    private val _blacklistedContacts = MutableStateFlow(readContactSet(KEY_BLACKLIST_CONTACTS))
    val blacklistedContacts: StateFlow<List<String>> = _blacklistedContacts.asStateFlow()

    private val _recentContacts = MutableStateFlow(readRecentContacts())
    val recentContacts: StateFlow<List<String>> = _recentContacts.asStateFlow()

    private val _hasCompletedTutorial = MutableStateFlow(readHasCompletedTutorial())
    val hasCompletedTutorial: StateFlow<Boolean> = _hasCompletedTutorial.asStateFlow()

    private val _appLanguage = MutableStateFlow(readAppLanguage())
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    // Strong reference required: SharedPreferences holds listeners via WeakReference.
    private val preferenceChangeListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                KEY_FILTERING_ENABLED -> _isFilteringEnabled.value = readFilteringEnabled()
                KEY_BLACKLIST_ENABLED -> _isBlacklistEnabled.value = readBlacklistEnabled()
                KEY_VIP_CONTACTS -> _vipContacts.value = readContactSet(KEY_VIP_CONTACTS)
                KEY_BLACKLIST_CONTACTS -> _blacklistedContacts.value = readContactSet(KEY_BLACKLIST_CONTACTS)
                KEY_RECENT_CONTACTS, KEY_LAST_SEEN_CONTACT -> _recentContacts.value = readRecentContacts()
                KEY_TUTORIAL_COMPLETED -> _hasCompletedTutorial.value = readHasCompletedTutorial()
                KEY_APP_LANGUAGE -> _appLanguage.value = readAppLanguage()
            }
        }

    init {
        sanitizeLegacyDetectedContacts()
        prefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    fun setFilteringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FILTERING_ENABLED, enabled).apply()
        _isFilteringEnabled.value = enabled
    }

    fun setBlacklistEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLACKLIST_ENABLED, enabled).apply()
        _isBlacklistEnabled.value = enabled
    }

    fun setTutorialCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_TUTORIAL_COMPLETED, completed).apply()
        _hasCompletedTutorial.value = completed
    }

    fun setAppLanguage(languageCode: String) {
        prefs.edit().putString(KEY_APP_LANGUAGE, languageCode).apply()
        _appLanguage.value = languageCode
    }

    fun addVipContact(rawName: String): Boolean {
        val cleaned = ContactMatcher.cleanForDisplay(rawName)
        if (cleaned.isEmpty()) return false

        val currentVip = prefs.getStringSet(KEY_VIP_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (currentVip.any { ContactMatcher.matches(cleaned, it) }) return false

        // Ensure mutual exclusivity: remove from blacklist if previously blocked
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
        val current = prefs.getStringSet(KEY_VIP_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (current.remove(name)) {
            prefs.edit().putStringSet(KEY_VIP_CONTACTS, current).apply()
            _vipContacts.value = current.sortedBy { it.lowercase() }
        }
    }

    fun addBlacklistedContact(rawName: String): Boolean {
        val cleaned = ContactMatcher.cleanForDisplay(rawName)
        if (cleaned.isEmpty()) return false

        val currentBlacklist = prefs.getStringSet(KEY_BLACKLIST_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (currentBlacklist.any { ContactMatcher.matches(cleaned, it) }) return false

        // Ensure mutual exclusivity: remove from VIP list if previously whitelisted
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
        val current = prefs.getStringSet(KEY_BLACKLIST_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (current.remove(name)) {
            prefs.edit().putStringSet(KEY_BLACKLIST_CONTACTS, current).apply()
            _blacklistedContacts.value = current.sortedBy { it.lowercase() }
        }
    }

    fun isVip(callerCandidates: Iterable<String>): Boolean {
        return ContactMatcher.matchesAny(callerCandidates, _vipContacts.value)
    }

    fun isVip(callerName: String): Boolean {
        return isVip(listOf(callerName))
    }

    fun isBlacklisted(senderCandidates: Iterable<String>): Boolean {
        return ContactMatcher.matchesAny(senderCandidates, _blacklistedContacts.value)
    }

    fun isBlacklisted(senderName: String): Boolean {
        return isBlacklisted(listOf(senderName))
    }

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

    private fun sanitizeLegacyDetectedContacts() {
        val cleaned = readRecentContacts()
        val rawLegacy = prefs.getString(KEY_LAST_SEEN_CONTACT, null)
        if (rawLegacy != null && ContactMatcher.isSystemNotificationTitle(rawLegacy)) {
            prefs.edit().remove(KEY_LAST_SEEN_CONTACT).apply()
        }
        _recentContacts.value = cleaned
    }

    private fun readFilteringEnabled(): Boolean =
        prefs.getBoolean(KEY_FILTERING_ENABLED, true)

    private fun readBlacklistEnabled(): Boolean =
        prefs.getBoolean(KEY_BLACKLIST_ENABLED, true)

    private fun readHasCompletedTutorial(): Boolean =
        prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false)

    private fun readAppLanguage(): String =
        prefs.getString(KEY_APP_LANGUAGE, LANGUAGE_SYSTEM) ?: LANGUAGE_SYSTEM

    private fun readContactSet(key: String): List<String> =
        prefs.getStringSet(key, emptySet())
            ?.map { ContactMatcher.cleanForDisplay(it) }
            ?.filter { it.isNotBlank() }
            ?.sortedBy { it.lowercase() }
            ?: emptyList()

    private fun readRecentContacts(): List<String> {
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

    companion object {
        private const val PREFS_NAME = "silent_vip_prefs"
        private const val KEY_FILTERING_ENABLED = "filtering_enabled"
        private const val KEY_BLACKLIST_ENABLED = "blacklist_enabled"
        private const val KEY_VIP_CONTACTS = "vip_contacts"
        private const val KEY_BLACKLIST_CONTACTS = "blacklist_contacts"
        private const val KEY_LAST_SEEN_CONTACT = "last_seen_contact"
        private const val KEY_RECENT_CONTACTS = "recent_contacts_v2"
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
