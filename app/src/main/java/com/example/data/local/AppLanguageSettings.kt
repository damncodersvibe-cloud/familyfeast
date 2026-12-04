package com.example.data.local

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.example.R

internal enum class AppLanguage(val tag: String, @StringRes val label: Int) {
    DEVICE("", R.string.settings_language_device),
    ENGLISH("en", R.string.settings_language_english),
    HINDI("hi", R.string.settings_language_hindi);

    companion object {
        fun fromTag(tag: String): AppLanguage =
            entries.firstOrNull { it.tag == tag.substringBefore('-') } ?: DEVICE
    }
}

internal object AppLanguageSettings {
    private const val FILE = "family_feast_language"
    private const val KEY = "language_tag"

    fun selected(context: Context): AppLanguage {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales?.get(0)?.toLanguageTag()
                ?: ""
        } else {
            legacyTag(context)
        }
        return AppLanguage.fromTag(tag)
    }

    fun set(activity: Activity, language: AppLanguage) {
        if (selected(activity) == language) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java)?.applicationLocales =
                LocaleList.forLanguageTags(language.tag)
        } else {
            activity.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(KEY, language.tag) }
            activity.recreate()
        }
    }

    fun wrapLegacyContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        return localizedContext(base, AppLanguage.fromTag(legacyTag(base)))
    }

    internal fun localizedContext(base: Context, language: AppLanguage): Context {
        if (language == AppLanguage.DEVICE) return base
        val override = Configuration()
        override.setLocales(LocaleList.forLanguageTags(language.tag))
        return base.createConfigurationContext(override)
    }

    private fun legacyTag(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
}
