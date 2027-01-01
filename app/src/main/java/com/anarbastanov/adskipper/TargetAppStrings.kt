package com.anarbastanov.adskipper

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import java.util.Locale

/**
 * Resolves localized UI labels directly from a [TargetApp]'s own installed resources so ad card
 * menus work in any language YouTube supports, without maintaining per-language word lists.
 */
class TargetAppStrings(private val context: Context) {

    private var cachedLocales: LocaleList? = null
    private val cache = mutableMapOf<TargetApp, AdCard.Labels>()

    fun adCardLabels(app: TargetApp): AdCard.Labels {
        val locales = context.resources.configuration.locales
        if (locales != cachedLocales) {
            cache.clear()
            cachedLocales = locales
        }
        return cache.getOrPut(app) { resolveAdCardLabels(app) }
    }

    private fun resolveAdCardLabels(app: TargetApp): AdCard.Labels {
        val menuButtons = AdCard.menuButtonLabels.toMutableSet()
        val dismiss = AdCard.dismissLabels.toMutableSet()
        val excluded = AdCard.excludedLabels.toMutableSet()

        for (resources in resourcesFor(app.packageName)) {
            for (name in AdCard.menuButtonResources) {
                readString(resources, app.packageName, name)?.let(menuButtons::add)
            }
            for (name in AdCard.dismissResources) {
                readString(resources, app.packageName, name)?.let(dismiss::add)
            }
            for (name in AdCard.excludedResources) {
                readString(resources, app.packageName, name)?.let(excluded::add)
            }
        }

        return AdCard.Labels(
            menuButtons = menuButtons,
            dismiss = dismiss,
            excluded = excluded,
        )
    }

    @SuppressLint("AppBundleLocaleChanges")
    private fun resourcesFor(packageName: String): List<Resources> {
        val result = mutableListOf<Resources>()

        try {
            result += context.packageManager.getResourcesForApplication(packageName)
        } catch (_: PackageManager.NameNotFoundException) {
            return result
        }

        // Also check every configured system locale and installed language split APK in case
        // YouTube uses an in-app language different from the primary system locale.
        try {
            val pkgContext = context.createPackageContext(packageName, 0)
            val splitNames = pkgContext.applicationInfo.splitNames
            for (locale in candidateLocales(splitNames)) {
                val config = Configuration(pkgContext.resources.configuration).apply {
                    setLocale(locale)
                }
                result += pkgContext.createConfigurationContext(config).resources
            }
        } catch (_: PackageManager.NameNotFoundException) {
        } catch (_: SecurityException) {
        }

        return result
    }

    private fun candidateLocales(splitNames: Array<String>?): List<Locale> {
        val locales = LinkedHashSet<Locale>()
        val systemLocales = context.resources.configuration.locales
        for (i in 0 until systemLocales.size()) {
            locales += systemLocales[i]
        }
        splitNames?.forEach { split ->
            parseSplitLocale(split)?.let(locales::add)
        }
        return locales.toList()
    }

    @SuppressLint("DiscouragedApi")
    private fun readString(resources: Resources, packageName: String, name: String): String? {
        val id = resources.getIdentifier(name, "string", packageName)
        if (id == 0) return null
        return try {
            resources.getString(id).trim().takeIf(String::isNotEmpty)
        } catch (_: Resources.NotFoundException) {
            null
        }
    }

    internal companion object {
        private val SPLIT_LOCALE_PATTERN =
            Regex("""^config\.([a-z]{2,3})(?:_([a-zA-Z]{2}|\d{3}))?$""")
        private val NON_LOCALE_SPLITS = setOf("arm", "x86", "dpi", "tv")

        /** Extracts a [Locale] from an App Bundle split name like `config.ru` or `config.pt_br`. */
        fun parseSplitLocale(splitName: String): Locale? {
            val match = SPLIT_LOCALE_PATTERN.matchEntire(splitName) ?: return null
            val language = match.groupValues[1]
            val region = match.groupValues[2]
            if (language in NON_LOCALE_SPLITS) return null
            val tag = if (region.isEmpty()) language else "$language-$region"
            return Locale.forLanguageTag(tag)
        }
    }
}
