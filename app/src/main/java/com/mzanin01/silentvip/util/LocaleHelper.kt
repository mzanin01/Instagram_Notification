package com.mzanin01.silentvip.util

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.mzanin01.silentvip.data.VipPreferences
import java.util.Locale

object LocaleHelper {

    private const val PREFS_NAME = "silent_vip_prefs"
    private const val KEY_APP_LANGUAGE = "app_language"

    fun getSavedLanguage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_APP_LANGUAGE, VipPreferences.LANGUAGE_SYSTEM)
            ?: VipPreferences.LANGUAGE_SYSTEM

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val appLocales = localeManager?.applicationLocales
            if (appLocales != null && !appLocales.isEmpty) {
                val primary = appLocales.get(0)?.language
                if (primary in listOf(
                        VipPreferences.LANGUAGE_FR,
                        VipPreferences.LANGUAGE_EN,
                        VipPreferences.LANGUAGE_ES
                    )
                ) {
                    return primary!!
                }
            }
        }
        return saved
    }

    fun wrapContext(base: Context): Context {
        val prefs = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val langCode = prefs.getString(KEY_APP_LANGUAGE, VipPreferences.LANGUAGE_SYSTEM)
            ?: VipPreferences.LANGUAGE_SYSTEM

        val targetLocale: Locale = if (langCode == VipPreferences.LANGUAGE_SYSTEM) {
            val sysLocales = Resources.getSystem().configuration.locales
            if (!sysLocales.isEmpty) sysLocales.get(0) else Locale.getDefault()
        } else {
            Locale.forLanguageTag(langCode)
        }

        Locale.setDefault(targetLocale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(targetLocale))
        return base.createConfigurationContext(config)
    }

    fun applyLanguage(
        context: Context,
        activity: Activity?,
        vipPreferences: VipPreferences,
        languageCode: String
    ) {
        vipPreferences.setAppLanguage(languageCode)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val newLocales = if (languageCode == VipPreferences.LANGUAGE_SYSTEM) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(languageCode)
            }
            val previous = localeManager?.applicationLocales
            localeManager?.applicationLocales = newLocales
            if (previous == newLocales) {
                activity?.recreate()
            }
        } else {
            activity?.recreate()
        }
    }
}
