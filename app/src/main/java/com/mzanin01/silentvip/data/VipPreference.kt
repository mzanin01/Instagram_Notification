package com.mzanin01.silentvip.data

import android.content.Context
import android.content.SharedPreferences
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

    private val _vipContacts = MutableStateFlow(readVipContacts())
    val vipContacts: StateFlow<List<String>> = _vipContacts.asStateFlow()

    private val _lastSeenContact = MutableStateFlow(readLastSeenContact())
    val lastSeenContact: StateFlow<String?> = _lastSeenContact.asStateFlow()

    // Référence forte obligatoire : SharedPreferences stocke ses listeners en WeakReference.
    // Sans cette propriété, le Garbage Collector finirait par supprimer l'écouteur.
    private val preferenceChangeListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                KEY_FILTERING_ENABLED -> _isFilteringEnabled.value = readFilteringEnabled()
                KEY_VIP_CONTACTS -> _vipContacts.value = readVipContacts()
                KEY_LAST_SEEN_CONTACT -> _lastSeenContact.value = readLastSeenContact()
            }
        }

    init {
        prefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    fun setFilteringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FILTERING_ENABLED, enabled).apply()
        _isFilteringEnabled.value = enabled
    }

    fun addVipContact(rawName: String): Boolean {
        val cleaned = rawName.trim()
        if (cleaned.isEmpty()) return false

        // Toujours copier le Set renvoyé par getStringSet() avant modification (piège Android classique)
        val current = prefs.getStringSet(KEY_VIP_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val alreadyExists = current.any { it.equals(cleaned, ignoreCase = true) }
        if (alreadyExists) return false

        current.add(cleaned)
        prefs.edit().putStringSet(KEY_VIP_CONTACTS, current).apply()
        _vipContacts.value = current.sortedBy { it.lowercase() }
        return true
    }

    fun removeVipContact(name: String) {
        val current = prefs.getStringSet(KEY_VIP_CONTACTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (current.remove(name)) {
            prefs.edit().putStringSet(KEY_VIP_CONTACTS, current).apply()
            _vipContacts.value = current.sortedBy { it.lowercase() }
        }
    }

    fun isVip(callerName: String): Boolean {
        val cleaned = callerName.trim()
        if (cleaned.isEmpty()) return false
        return _vipContacts.value.any { it.equals(cleaned, ignoreCase = true) }
    }

    fun setLastSeenContact(rawName: String?) {
        val cleaned = rawName?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (cleaned == _lastSeenContact.value) return
        prefs.edit().putString(KEY_LAST_SEEN_CONTACT, cleaned).apply()
        _lastSeenContact.value = cleaned
    }

    private fun readFilteringEnabled(): Boolean =
        prefs.getBoolean(KEY_FILTERING_ENABLED, true)

    private fun readVipContacts(): List<String> =
        prefs.getStringSet(KEY_VIP_CONTACTS, emptySet())
            ?.filter { it.isNotBlank() }
            ?.sortedBy { it.lowercase() }
            ?: emptyList()

    private fun readLastSeenContact(): String? =
        prefs.getString(KEY_LAST_SEEN_CONTACT, null)?.takeIf { it.isNotBlank() }

    companion object {
        private const val PREFS_NAME = "silent_vip_prefs"
        private const val KEY_FILTERING_ENABLED = "filtering_enabled"
        private const val KEY_VIP_CONTACTS = "vip_contacts"
        private const val KEY_LAST_SEEN_CONTACT = "last_seen_contact"

        @Volatile
        private var instance: VipPreferences? = null

        fun getInstance(context: Context): VipPreferences {
            return instance ?: synchronized(this) {
                instance ?: VipPreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}