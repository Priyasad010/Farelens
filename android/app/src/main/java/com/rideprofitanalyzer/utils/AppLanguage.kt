package com.rideprofitanalyzer.utils

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Languages the app ships in. [nativeName] is shown in its own script on
 * purpose (a Sinhala reader looks for "සිංහල", not "Sinhala").
 * [tag] null = follow the phone's language.
 */
enum class AppLanguage(val tag: String?, val nativeName: String?) {
    SYSTEM(null, null),
    ENGLISH("en", "English"),
    SINHALA("si", "සිංහල"),
    TAMIL("ta", "தமிழ்");

    companion object {
        /**
         * The language chosen in the app. Uses AppCompat's per-app locale API:
         * on Android 13+ this is the system per-app language setting; on older
         * versions AppCompat stores it (see AppLocalesMetadataHolderService in
         * the manifest).
         */
        fun current(): AppLanguage {
            val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            if (tags.isEmpty()) return SYSTEM
            return entries.firstOrNull { it.tag != null && tags.startsWith(it.tag) } ?: SYSTEM
        }

        /**
         * Switches the app's language. Open activities are recreated in the new
         * language right away. On Android 13+ services (the overlay, the
         * notification) follow too; restart the overlay to refresh its text.
         */
        fun apply(language: AppLanguage) {
            val locales = language.tag
                ?.let { LocaleListCompat.forLanguageTags(it) }
                ?: LocaleListCompat.getEmptyLocaleList()
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
}
