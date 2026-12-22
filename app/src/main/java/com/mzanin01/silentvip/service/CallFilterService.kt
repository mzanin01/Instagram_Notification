package com.mzanin01.silentvip.service

import android.app.Notification
import android.app.NotificationManager
import android.app.Person
import android.content.ComponentName
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import android.util.Log
import com.mzanin01.silentvip.data.VipPreferences
import com.mzanin01.silentvip.util.ContactMatcher
import com.mzanin01.silentvip.util.PermissionHelper
import com.mzanin01.silentvip.util.PhoneMatcher
import java.util.Collections
import java.util.Locale

class CallFilterService : NotificationListenerService() {

    private val vipPreferences: VipPreferences by lazy {
        VipPreferences.getInstance(applicationContext)
    }

    private val audioManager: AudioManager? by lazy {
        getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val notificationManager: NotificationManager? by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    }

    private val telecomManager: TelecomManager? by lazy {
        getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    }

    private val vipRingHandler = Handler(Looper.getMainLooper())
    private val blockedMuteHandler = Handler(Looper.getMainLooper())

    private val activeVipCallKeys: MutableSet<String> =
        Collections.synchronizedSet(mutableSetOf())

    @Volatile
    private var previousVipInterruptionFilter: Int? = null
    private var fallbackRingtone: Ringtone? = null
    private var fallbackStartElapsedMs: Long = 0L

    // Audio state saved before temporarily muting a blacklisted cellular phone call
    @Volatile
    private var isBlacklistMuteActive: Boolean = false
    private var preMuteRingerMode: Int = AudioManager.RINGER_MODE_NORMAL
    private var preMuteRingVolume: Int = 0
    private var preMuteInterruptionFilter: Int? = null
    private var blacklistMuteStartElapsedMs: Long = 0L

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "NotificationListenerService connecté.")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "NotificationListenerService déconnecté par le système.")
        activeVipCallKeys.clear()
        stopFallbackRingtone()
        blockedMuteHandler.removeCallbacksAndMessages(null)
        restorePreBlacklistAudioState()

        if (PermissionHelper.isNotificationListenerEnabled(applicationContext)) {
            runCatching {
                requestRebind(ComponentName(applicationContext, CallFilterService::class.java))
            }
        }
    }

    override fun onDestroy() {
        stopFallbackRingtone()
        blockedMuteHandler.removeCallbacksAndMessages(null)
        restorePreBlacklistAudioState()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        val notification = sbn.notification ?: return

        when {
            pkg == INSTAGRAM_PACKAGE -> handleInstagramNotification(sbn, notification)
            isPhoneDialerPackage(pkg) -> handlePhoneNotification(sbn, notification)
        }
    }

    override fun onNotificationRemoved(
        sbn: StatusBarNotification?,
        rankingMap: RankingMap?,
        reason: Int
    ) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return

        if (pkg == INSTAGRAM_PACKAGE || isPhoneDialerPackage(pkg)) {
            val wasActiveVipCall = activeVipCallKeys.remove(sbn.key)
            if (wasActiveVipCall && activeVipCallKeys.isEmpty()) {
                Log.d(TAG, "Fin de l'appel VIP -> arrêt sonnerie et retour en mode silencieux.")
                stopFallbackRingtone()
                restoreSilentModeAfterVipCall()
            }
        }
    }

    // --- Instagram filtering ---

    private fun handleInstagramNotification(
        sbn: StatusBarNotification,
        notification: Notification
    ) {
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        if (activeVipCallKeys.contains(sbn.key) && isCallAnswered()) {
            stopFallbackRingtone()
            return
        }

        val isIncomingCall = isIncomingCallNotification(notification)
        if (!isIncomingCall && isTransientProgressOrStatusNotification(notification)) {
            return
        }

        val senderCandidates = extractInstagramSenderCandidates(notification)
        if (senderCandidates.isEmpty()) return

        // 1. Blacklist check
        if (vipPreferences.isBlacklistEnabled.value && vipPreferences.isBlacklisted(senderCandidates)) {
            Log.d(TAG, "Notification Instagram masquée par liste noire (${senderCandidates.first()}).")
            suppressBlacklistedNotification(sbn, notification)
            return
        }

        // 2. Record detected Instagram contact
        vipPreferences.recordDetectedContact(senderCandidates.first())

        // 3. VIP call check
        if (!vipPreferences.isFilteringEnabled.value || !isIncomingCall) return

        if (vipPreferences.isVip(senderCandidates)) {
            if (activeVipCallKeys.add(sbn.key)) {
                Log.d(TAG, "Appel Instagram VIP détecté (${senderCandidates.first()}) -> sonnerie max.")
                enableMaxRinger()
                scheduleFallbackRingtoneCheck()
            }
        }
    }

    // --- Phone Calls filtering ---

    private fun handlePhoneNotification(
        sbn: StatusBarNotification,
        notification: Notification
    ) {
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        if (activeVipCallKeys.contains(sbn.key) && isCallAnswered()) {
            stopFallbackRingtone()
            return
        }

        val isIncomingCall = isIncomingCallNotification(notification)
        val isMissedCall = !isIncomingCall && isMissedCallNotification(notification)
        if (!isIncomingCall && !isMissedCall) return

        val callerData = extractPhoneCallerData(notification)
        if (callerData.allCandidates.isEmpty()) return

        val blacklistEnabled = vipPreferences.isPhoneBlacklistEnabled.value

        // 1. Explicit Phone Blacklist (contact name or exact number)
        if (blacklistEnabled && vipPreferences.isPhoneExplicitlyBlacklisted(callerData.allCandidates)) {
            Log.d(TAG, "Appel/notif Téléphone bloqué par liste noire (${callerData.displayLabel}).")
            if (isIncomingCall) {
                muteRingerForBlockedPhoneCall()
            }
            suppressBlacklistedNotification(sbn, notification)
            return
        }

        // 2. Explicit Phone VIP Whitelist (takes priority over generic 0X prefix rules)
        if (vipPreferences.isPhoneVip(callerData.allCandidates)) {
            vipPreferences.recordDetectedPhoneCaller(callerData.displayLabel)
            if (isIncomingCall && vipPreferences.isPhoneVipEnabled.value) {
                if (activeVipCallKeys.add(sbn.key)) {
                    Log.d(TAG, "Appel Téléphone VIP détecté (${callerData.displayLabel}) -> sonnerie max.")
                    enableMaxRinger()
                    scheduleFallbackRingtoneCheck()
                }
            }
            return
        }

        // 3. Phone Blocked Prefixes (0X, 0X XX, etc.)
        if (blacklistEnabled && vipPreferences.matchesPhoneBlockedPrefix(callerData.allCandidates)) {
            Log.d(TAG, "Appel/notif Téléphone bloqué par préfixe 0X (${callerData.displayLabel}).")
            if (isIncomingCall) {
                muteRingerForBlockedPhoneCall()
            }
            suppressBlacklistedNotification(sbn, notification)
            return
        }

        // 4. Unlisted caller: record in recent phone callers for 1-tap addition
        vipPreferences.recordDetectedPhoneCaller(callerData.displayLabel)
    }

    private fun isPhoneDialerPackage(pkg: String): Boolean {
        if (pkg == INSTAGRAM_PACKAGE || pkg in THIRD_PARTY_VOIP_PACKAGES) return false
        if (pkg in KNOWN_PHONE_PACKAGES) return true
        val defaultDialer = runCatching { telecomManager?.defaultDialerPackage }.getOrNull()
        return !defaultDialer.isNullOrEmpty() && pkg == defaultDialer
    }

    private fun isMissedCallNotification(notification: Notification): Boolean {
        if (notification.category == CATEGORY_MISSED_CALL_COMPAT) return true
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return false

        if (notification.category == Notification.CATEGORY_CALL) return true

        val extras = notification.extras ?: return false
        val combinedText = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        ).joinToString(" ").lowercase(Locale.ROOT)

        return MISSED_CALL_KEYWORDS.any { combinedText.contains(it) }
    }

    private data class PhoneCallerData(
        val allCandidates: List<String>,
        val displayLabel: String?
    )

    private fun extractPhoneCallerData(notification: Notification): PhoneCallerData {
        val extras = notification.extras ?: return PhoneCallerData(emptyList(), null)
        val candidates = mutableListOf<String>()

        fun addCandidate(raw: String?) {
            val cleaned = raw?.let { ContactMatcher.cleanForDisplay(it) }.orEmpty()
            if (cleaned.isEmpty()) return
            if (!cleaned.startsWith("tel:", ignoreCase = true) &&
                PhoneMatcher.isGenericDialerLabel(cleaned)
            ) {
                return
            }
            if (cleaned !in candidates) {
                candidates.add(cleaned)
            }
        }

        // 1. CallStyle Person (API 31+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val person = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_CALL_PERSON, Person::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable<Person>(Notification.EXTRA_CALL_PERSON)
            }
            addCandidate(person?.name?.toString())
            addCandidate(person?.uri?.let { Uri.decode(it) })
        }

        // 2. Standard notification text fields
        addCandidate(extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        addCandidate(extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString())
        addCandidate(extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString())
        addCandidate(extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        addCandidate(extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString())

        // 3. People list / tel: URIs attached by Dialer
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val peopleList: List<Person>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST, Person::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST)
            }
            peopleList?.forEach { person ->
                addCandidate(person.name?.toString())
                addCandidate(person.uri?.let { Uri.decode(it) })
            }
        }

        @Suppress("DEPRECATION")
        extras.getStringArray(Notification.EXTRA_PEOPLE)?.forEach { uriStr ->
            addCandidate(Uri.decode(uriStr))
        }

        val humanLabel = candidates.firstOrNull { !it.startsWith("tel:", ignoreCase = true) }
            ?: candidates.firstOrNull { it.startsWith("tel:", ignoreCase = true) }
                ?.substring(4)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

        return PhoneCallerData(
            allCandidates = candidates,
            displayLabel = humanLabel
        )
    }

    // --- Shared notification suppression & audio control ---

    private fun suppressBlacklistedNotification(
        sbn: StatusBarNotification,
        notification: Notification
    ) {
        val isOngoingOrNonClearable =
            (notification.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR)) != 0

        runCatching {
            cancelNotification(sbn.key)
        }

        if (isOngoingOrNonClearable) {
            runCatching {
                snoozeNotification(sbn.key, BLACKLIST_SNOOZE_DURATION_MS)
            }
        }

        val targetGroupKey = sbn.groupKey
        if (!targetGroupKey.isNullOrEmpty()) {
            runCatching {
                val remainingInGroup = activeNotifications?.filter { active ->
                    active.packageName == sbn.packageName &&
                        active.groupKey == targetGroupKey &&
                        active.key != sbn.key
                }.orEmpty()

                if (remainingInGroup.isNotEmpty() &&
                    remainingInGroup.all { (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0 }
                ) {
                    remainingInGroup.forEach { summary ->
                        cancelNotification(summary.key)
                    }
                }
            }
        }
    }

    private fun muteRingerForBlockedPhoneCall() {
        val nm = notificationManager ?: return
        val am = audioManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return

        runCatching {
            if (!isBlacklistMuteActive) {
                preMuteRingerMode = am.ringerMode
                preMuteRingVolume = am.getStreamVolume(AudioManager.STREAM_RING)
                preMuteInterruptionFilter = nm.currentInterruptionFilter
                isBlacklistMuteActive = true
                blacklistMuteStartElapsedMs = SystemClock.elapsedRealtime()
            }

            am.setStreamVolume(AudioManager.STREAM_RING, 0, 0)
            am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_MUTE, 0)
            am.ringerMode = AudioManager.RINGER_MODE_SILENT

            scheduleBlockedCallEndMonitor()
        }.onFailure { error ->
            Log.e(TAG, "Erreur lors de la coupure de sonnerie (appel bloqué)", error)
        }
    }

    /**
     * Monitors AudioManager.mode until the blocked incoming call stops ringing (leaves MODE_RINGTONE),
     * then restores the user's previous ringer state.
     */
    private fun scheduleBlockedCallEndMonitor() {
        blockedMuteHandler.removeCallbacksAndMessages(null)
        blockedMuteHandler.postDelayed(object : Runnable {
            override fun run() {
                if (!isBlacklistMuteActive) return

                val elapsed = SystemClock.elapsedRealtime() - blacklistMuteStartElapsedMs
                val isStillRinging = audioManager?.mode == AudioManager.MODE_RINGTONE

                if (!isStillRinging || elapsed >= MAX_BLOCKED_MUTE_DURATION_MS) {
                    restorePreBlacklistAudioState()
                } else {
                    blockedMuteHandler.postDelayed(this, FALLBACK_MONITOR_INTERVAL_MS)
                }
            }
        }, BLOCKED_CALL_INITIAL_CHECK_MS)
    }

    private fun restorePreBlacklistAudioState() {
        if (!isBlacklistMuteActive) return
        isBlacklistMuteActive = false

        val nm = notificationManager ?: return
        val am = audioManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return

        runCatching {
            preMuteInterruptionFilter?.let { filter ->
                nm.setInterruptionFilter(filter)
                preMuteInterruptionFilter = null
            }

            am.ringerMode = preMuteRingerMode
            if (preMuteRingerMode == AudioManager.RINGER_MODE_NORMAL) {
                am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_UNMUTE, 0)
                if (preMuteRingVolume > 0) {
                    am.setStreamVolume(AudioManager.STREAM_RING, preMuteRingVolume, 0)
                }
            }
        }.onFailure { error ->
            Log.e(TAG, "Erreur lors de la restauration audio après appel bloqué", error)
        }
    }

    private fun isIncomingCallNotification(notification: Notification): Boolean {
        if (isCallAnswered()) return false
        val isCallCategory = notification.category == Notification.CATEGORY_CALL
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val hasFullScreenIntent = notification.fullScreenIntent != null
        val template = notification.extras?.getString(Notification.EXTRA_TEMPLATE)
        val isCallStyle = template?.contains("CallStyle", ignoreCase = true) == true
        return hasFullScreenIntent || isCallStyle || (isCallCategory && isOngoing)
    }

    private fun isTransientProgressOrStatusNotification(notification: Notification): Boolean {
        val category = notification.category
        if (category == Notification.CATEGORY_PROGRESS ||
            category == Notification.CATEGORY_STATUS ||
            category == Notification.CATEGORY_SERVICE ||
            category == Notification.CATEGORY_TRANSPORT ||
            category == Notification.CATEGORY_SYSTEM ||
            category == Notification.CATEGORY_ERROR
        ) {
            return true
        }

        val extras = notification.extras
        if (extras != null) {
            val hasProgress = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 ||
                extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
            if (hasProgress) return true
        }

        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) {
            return true
        }

        return false
    }

    private fun extractInstagramSenderCandidates(notification: Notification): List<String> {
        val extras = notification.extras ?: return emptyList()

        val callPersonName: CharSequence? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val person = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_CALL_PERSON, Person::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable<Person>(Notification.EXTRA_CALL_PERSON)
            }
            person?.name
        } else {
            null
        }

        val rawCandidates = listOf(
            callPersonName,
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TITLE_BIG),
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
        )

        val validCandidates = mutableListOf<String>()
        for (candidate in rawCandidates) {
            val text = candidate?.toString()?.let { ContactMatcher.cleanForDisplay(it) }.orEmpty()
            if (text.isNotEmpty() && !ContactMatcher.isSystemNotificationTitle(text)) {
                if (text !in validCandidates) {
                    validCandidates.add(text)
                }
            }
        }
        return validCandidates
    }

    private fun enableMaxRinger() {
        val nm = notificationManager ?: return
        val am = audioManager ?: return

        if (!nm.isNotificationPolicyAccessGranted) {
            Log.w(TAG, "Permission ACCESS_NOTIFICATION_POLICY manquante.")
            return
        }

        runCatching {
            val currentFilter = nm.currentInterruptionFilter
            if (currentFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                previousVipInterruptionFilter = currentFilter
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            }

            am.ringerMode = AudioManager.RINGER_MODE_NORMAL
            am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_UNMUTE, 0)
            val maxRingVolume = am.getStreamMaxVolume(AudioManager.STREAM_RING)
            am.setStreamVolume(AudioManager.STREAM_RING, maxRingVolume, 0)
        }.onFailure { error ->
            Log.e(TAG, "Erreur lors de l'activation de la sonnerie max", error)
        }
    }

    private fun scheduleFallbackRingtoneCheck() {
        vipRingHandler.removeCallbacksAndMessages(null)
        vipRingHandler.postDelayed({
            if (activeVipCallKeys.isEmpty() || isCallAnswered()) return@postDelayed

            val am = audioManager ?: return@postDelayed
            if (isRingtoneAlreadyPlaying(am)) {
                Log.d(TAG, "Sonnerie déjà active, pas de secours nécessaire.")
                return@postDelayed
            }

            startFallbackRingtone()
        }, FALLBACK_CHECK_DELAY_MS)
    }

    private fun isRingtoneAlreadyPlaying(am: AudioManager): Boolean {
        return runCatching {
            am.activePlaybackConfigurations.any { config ->
                val usage = config.audioAttributes.usage
                usage == AudioAttributes.USAGE_NOTIFICATION_RINGTONE ||
                    usage == AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING
            }
        }.getOrDefault(false)
    }

    private fun isCallAnswered(): Boolean {
        val mode = audioManager?.mode ?: return false
        return mode == AudioManager.MODE_IN_COMMUNICATION || mode == AudioManager.MODE_IN_CALL
    }

    private fun startFallbackRingtone() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: return

            val ringtone = RingtoneManager.getRingtone(applicationContext, uri) ?: return
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }

            fallbackRingtone?.takeIf { it.isPlaying }?.stop()
            fallbackRingtone = ringtone
            fallbackStartElapsedMs = SystemClock.elapsedRealtime()
            ringtone.play()

            scheduleFallbackMonitor()
        }.onFailure { error ->
            Log.e(TAG, "Impossible de lancer la sonnerie de secours", error)
        }
    }

    private fun scheduleFallbackMonitor() {
        vipRingHandler.postDelayed(object : Runnable {
            override fun run() {
                val elapsed = SystemClock.elapsedRealtime() - fallbackStartElapsedMs
                if (activeVipCallKeys.isEmpty() ||
                    isCallAnswered() ||
                    elapsed >= MAX_FALLBACK_DURATION_MS
                ) {
                    stopFallbackRingtone()
                    return
                }
                if (fallbackRingtone?.isPlaying == true) {
                    vipRingHandler.postDelayed(this, FALLBACK_MONITOR_INTERVAL_MS)
                }
            }
        }, FALLBACK_MONITOR_INTERVAL_MS)
    }

    private fun stopFallbackRingtone() {
        vipRingHandler.removeCallbacksAndMessages(null)
        vipRingHandler.post {
            runCatching {
                fallbackRingtone?.takeIf { it.isPlaying }?.stop()
            }
            fallbackRingtone = null
        }
    }

    private fun restoreSilentModeAfterVipCall() {
        val nm = notificationManager ?: return
        val am = audioManager ?: return

        if (!nm.isNotificationPolicyAccessGranted) return

        runCatching {
            am.ringerMode = AudioManager.RINGER_MODE_SILENT

            previousVipInterruptionFilter?.let { previousFilter ->
                nm.setInterruptionFilter(previousFilter)
                previousVipInterruptionFilter = null
            }
        }.onFailure { error ->
            Log.e(TAG, "Erreur lors du retour en mode silencieux", error)
        }
    }

    companion object {
        private const val TAG = "SilentVIP.Service"
        private const val INSTAGRAM_PACKAGE = "com.instagram.android"
        private const val CATEGORY_MISSED_CALL_COMPAT = "missed_call"

        private const val FALLBACK_CHECK_DELAY_MS = 500L
        private const val FALLBACK_MONITOR_INTERVAL_MS = 500L
        private const val MAX_FALLBACK_DURATION_MS = 45_000L
        private const val BLOCKED_CALL_INITIAL_CHECK_MS = 1_500L
        private const val MAX_BLOCKED_MUTE_DURATION_MS = 65_000L
        private const val BLACKLIST_SNOOZE_DURATION_MS = 3_600_000L

        private val KNOWN_PHONE_PACKAGES = setOf(
            "com.google.android.dialer",
            "com.android.dialer",
            "com.android.incallui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.contacts",
            "com.samsung.android.incallui",
            "com.samsung.android.dialer",
            "com.samsung.android.app.telephonyui",
            "com.miui.incallui",
            "com.oplus.incallui",
            "com.oppo.incallui",
            "com.oneplus.dialer",
            "com.coloros.phonemanager",
            "com.huawei.contacts",
            "com.hihonor.contacts",
            "com.asus.asusincallui",
            "com.asus.contacts",
            "com.sonymobile.android.dialer",
            "com.lge.ltecall",
            "com.motorola.incallui"
        )

        private val THIRD_PARTY_VOIP_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "com.facebook.orca",
            "com.snapchat.android",
            "com.discord",
            "org.thoughtcrime.securesms",
            "com.viber.voip",
            "com.skype.raider",
            "us.zoom.videomeetings",
            "com.microsoft.teams",
            "com.google.android.apps.tachyon"
        )

        private val MISSED_CALL_KEYWORDS = listOf(
            "appel manqué",
            "appels manqués",
            "missed call",
            "missed calls",
            "llamada perdida",
            "llamadas perdidas"
        )
    }
}
