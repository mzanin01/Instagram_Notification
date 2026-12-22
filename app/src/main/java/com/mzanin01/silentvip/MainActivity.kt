package com.mzanin01.silentvip

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mzanin01.silentvip.data.VipPreferences
import com.mzanin01.silentvip.ui.MainScreen
import com.mzanin01.silentvip.ui.theme.SilentVIPTheme
import com.mzanin01.silentvip.util.LocaleHelper
import com.mzanin01.silentvip.util.PermissionHelper

class MainActivity : ComponentActivity() {

    private val vipPreferences: VipPreferences by lazy {
        VipPreferences.getInstance(applicationContext)
    }

    private var isNotificationAccessGranted by mutableStateOf(false)
    private var isDndAccessGranted by mutableStateOf(false)
    private var isBatteryUnrestricted by mutableStateOf(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        refreshPermissionStates()

        setContent {
            SilentVIPTheme {
                MainScreen(
                    vipPreferences = vipPreferences,
                    isNotificationAccessGranted = isNotificationAccessGranted,
                    isDndAccessGranted = isDndAccessGranted,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    onSelectLanguage = { languageCode ->
                        LocaleHelper.applyLanguage(
                            context = this,
                            activity = this,
                            vipPreferences = vipPreferences,
                            languageCode = languageCode
                        )
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionStates()
    }

    private fun refreshPermissionStates() {
        val notifGranted = PermissionHelper.isNotificationListenerEnabled(this)
        val dndGranted = PermissionHelper.isDndAccessGranted(this)

        isNotificationAccessGranted = notifGranted
        isDndAccessGranted = dndGranted
        isBatteryUnrestricted = PermissionHelper.isIgnoringBatteryOptimizations(this)

        if (notifGranted) {
            PermissionHelper.requestServiceRebind(this)
        }
    }
}
