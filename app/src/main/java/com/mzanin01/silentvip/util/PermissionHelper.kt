package com.mzanin01.silentvip.util

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import com.mzanin01.silentvip.R
import com.mzanin01.silentvip.service.CallFilterService

data class BatteryGuide(
    @param:StringRes val instructionResId: Int,
    val showAutostartShortcut: Boolean
)

object PermissionHelper {

    fun isNotificationListenerEnabled(context: Context): Boolean {
        return NotificationManagerCompat
            .getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun isDndAccessGranted(context: Context): Boolean {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false
        return notificationManager.isNotificationPolicyAccessGranted
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager =
            context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openNotificationListenerSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val componentName = ComponentName(context, CallFilterService::class.java)
            val directIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
                putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    componentName.flattenToString()
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startActivitySafely(context, directIntent)) return
        }

        val fallbackIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(context, fallbackIntent)
    }

    fun openDndAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(context, intent)
    }

    fun requestServiceRebind(context: Context) {
        if (!isNotificationListenerEnabled(context)) return
        val componentName = ComponentName(context, CallFilterService::class.java)
        runCatching {
            NotificationListenerService.requestRebind(componentName)
        }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(context, intent)
    }

    fun getBatteryGuideForCurrentDevice(): BatteryGuide {
        val brand = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        return when {
            brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") -> {
                BatteryGuide(
                    instructionResId = R.string.battery_guide_xiaomi,
                    showAutostartShortcut = true
                )
            }
            brand.contains("samsung") -> {
                BatteryGuide(
                    instructionResId = R.string.battery_guide_samsung,
                    showAutostartShortcut = false
                )
            }
            brand.contains("oppo") || brand.contains("oneplus") || brand.contains("realme") -> {
                BatteryGuide(
                    instructionResId = R.string.battery_guide_oppo,
                    showAutostartShortcut = false
                )
            }
            brand.contains("huawei") || brand.contains("honor") -> {
                BatteryGuide(
                    instructionResId = R.string.battery_guide_huawei,
                    showAutostartShortcut = false
                )
            }
            else -> {
                BatteryGuide(
                    instructionResId = R.string.battery_guide_default,
                    showAutostartShortcut = false
                )
            }
        }
    }

    fun openXiaomiAutostartSettings(context: Context) {
        val intent = Intent().apply {
            component = ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!startActivitySafely(context, intent)) {
            openAppDetailsSettings(context)
        }
    }

    fun openExternalUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(context, intent)
    }

    private fun startActivitySafely(context: Context, intent: Intent): Boolean {
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
