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
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.mzanin01.silentvip.data.VipPreferences
import com.mzanin01.silentvip.util.PermissionHelper
import java.util.Collections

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

    private val mainHandler = Handler(Looper.getMainLooper())

    private val activeVipCallKeys: MutableSet<String> =
        Collections.synchronizedSet(mutableSetOf())

    @Volatile
    private var previousInterruptionFilter: Int? = null

    private var fallbackRingtone: Ringtone? = null
    private var fallbackStartElapsedMs: Long = 0L

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "NotificationListenerService connecté.")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "NotificationListenerService déconnecté par le système.")
        activeVipCallKeys.clear()
        stopFallbackRingtone()

        if (PermissionHelper.isNotificationListenerEnabled(applicationContext)) {
            runCatching {
                requestRebind(ComponentName(applicationContext, CallFilterService::class.java))
            }
        }
    }

    override fun onDestroy() {
        stopFallbackRingtone()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName != INSTAGRAM_PACKAGE) return

        val notification = sbn.notification ?: return

        // Ignore les notifications de résumé de groupe ("Instagram", "3 nouveaux messages")
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        // Si l'utilisateur vient de décrocher un appel VIP déjà suivi, coupe la sonnerie de secours
        if (activeVipCallKeys.contains(sbn.key) && isCallAnswered()) {
            stopFallbackRingtone()
            return
        }

        val callerName = extractSenderTitle(notification) ?: return

        // 1. Auto-capture du dernier contact vu sur Instagram
        if (!callerName.equals(GENERIC_APP_TITLE, ignoreCase = true)) {
            vipPreferences.setLastSeenContact(callerName)
        }

        // 2. Vérifie l'interrupteur global (On/Off)
        if (!vipPreferences.isFilteringEnabled.value) return

        // 3. Vérifie s'il s'agit bien d'un appel entrant
        if (!isIncomingCallNotification(notification)) return

        // 4. Vérifie si l'appelant est dans la liste blanche VIP
        if (vipPreferences.isVip(callerName)) {
            val added = activeVipCallKeys.add(sbn.key)
            if (added) {
                Log.d(TAG, "Appel VIP détecté ($callerName) -> activation sonnerie max.")
                enableMaxRinger()
                scheduleFallbackRingtoneCheck()
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName != INSTAGRAM_PACKAGE) return

        val wasActiveVipCall = activeVipCallKeys.remove(sbn.key)
        if (!wasActiveVipCall) return

        if (activeVipCallKeys.isEmpty()) {
            Log.d(TAG, "Fin de l'appel VIP -> arrêt sonnerie et retour en mode silencieux.")
            stopFallbackRingtone()
            restoreSilentMode()
        }
    }

    private fun isIncomingCallNotification(notification: Notification): Boolean {
        val isCallCategory = notification.category == Notification.CATEGORY_CALL
        val hasFullScreenIntent = notification.fullScreenIntent != null
        val template = notification.extras?.getString(Notification.EXTRA_TEMPLATE)
        val isCallStyle = template?.contains("CallStyle", ignoreCase = true) == true
        return isCallCategory || hasFullScreenIntent || isCallStyle
    }

    private fun extractSenderTitle(notification: Notification): String? {
        val extras = notification.extras ?: return null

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

        val candidates = listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            callPersonName,
            extras.getCharSequence(Notification.EXTRA_TITLE_BIG),
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
        )
        return candidates
            .firstOrNull { !it.isNullOrBlank() }
            ?.toString()
            ?.trim()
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
                previousInterruptionFilter = currentFilter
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

    /**
     * Si Instagram n'a pas déclenché sa propre sonnerie (car le téléphone était silencieux
     * au moment où l'appel est arrivé en veille), lance la sonnerie par défaut du téléphone.
     */
    private fun scheduleFallbackRingtoneCheck() {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (activeVipCallKeys.isEmpty() || isCallAnswered()) return@postDelayed

            val am = audioManager ?: return@postDelayed
            if (isRingtoneAlreadyPlaying(am)) {
                Log.d(TAG, "Sonnerie déjà active via Instagram, pas de secours nécessaire.")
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

            Log.d(TAG, "Sonnerie de secours lancée (Instagram silencieux en veille).")
            scheduleFallbackMonitor()
        }.onFailure { error ->
            Log.e(TAG, "Impossible de lancer la sonnerie de secours", error)
        }
    }

    /**
     * Surveille l'appel toutes les 500 ms pour couper instantanément la sonnerie de secours
     * dès que l'utilisateur décroche (MODE_IN_COMMUNICATION) ou au bout de 45 s maximum.
     */
    private fun scheduleFallbackMonitor() {
        mainHandler.postDelayed(object : Runnable {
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
                    mainHandler.postDelayed(this, FALLBACK_MONITOR_INTERVAL_MS)
                }
            }
        }, FALLBACK_MONITOR_INTERVAL_MS)
    }

    private fun stopFallbackRingtone() {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            runCatching {
                fallbackRingtone?.takeIf { it.isPlaying }?.stop()
            }
            fallbackRingtone = null
        }
    }

    private fun restoreSilentMode() {
        val nm = notificationManager ?: return
        val am = audioManager ?: return

        if (!nm.isNotificationPolicyAccessGranted) return

        runCatching {
            am.ringerMode = AudioManager.RINGER_MODE_SILENT

            previousInterruptionFilter?.let { previousFilter ->
                nm.setInterruptionFilter(previousFilter)
                previousInterruptionFilter = null
            }
        }.onFailure { error ->
            Log.e(TAG, "Erreur lors du retour en mode silencieux", error)
        }
    }

    companion object {
        private const val TAG = "SilentVIP.Service"
        private const val INSTAGRAM_PACKAGE = "com.instagram.android"
        private const val GENERIC_APP_TITLE = "Instagram"
        private const val FALLBACK_CHECK_DELAY_MS = 500L
        private const val FALLBACK_MONITOR_INTERVAL_MS = 500L
        private const val MAX_FALLBACK_DURATION_MS = 45_000L
    }
}