package com.anarbastanov.adskipper

import android.content.Context
import android.content.SharedPreferences
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import androidx.annotation.PluralsRes
import androidx.core.content.edit

enum class Option(val key: String, val default: Boolean) {
    SKIP_ADS("skip_ads", true),
    MUTE_ADS("mute_ads", true),
    CLOSE_BANNERS("close_banners", true),
    DISMISS_PROMOS("dismiss_promos", true),
    KEEP_PLAYING("keep_playing", false),
    YOUTUBE("youtube", true),
    YOUTUBE_MUSIC("youtube_music", true),
    CHECK_FOR_UPDATES("check_for_updates", true),
}

enum class Counter(val key: String, @PluralsRes val text: Int) {
    SKIPPED_ADS("skipped_ads", R.plurals.ads_skipped),
    CLOSED_BANNERS("closed_banners", R.plurals.banners_closed),
    RESUMED_VIDEOS("resumed_videos", R.plurals.videos_resumed),
}

class AppSettings(context: Context) : UpdateHistory {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private var listener: OnSharedPreferenceChangeListener? = null

    var mutedByUs: Boolean
        get() = prefs.getBoolean(MUTED_BY_US, false)
        set(value) = prefs.edit(commit = true) { putBoolean(MUTED_BY_US, value) }

    override var latestVersion: Version?
        get() = prefs.getString(LATEST_VERSION, null)?.let(Version::parse)
        set(value) = prefs.edit { putString(LATEST_VERSION, value?.toString()) }

    override var announcedVersion: Version?
        get() = prefs.getString(ANNOUNCED_VERSION, null)?.let(Version::parse)
        set(value) = prefs.edit { putString(ANNOUNCED_VERSION, value?.toString()) }

    override var lastUpdateCheck: Long?
        get() = prefs.getLong(LAST_UPDATE_CHECK, 0).takeIf { it > 0 }
        set(value) = prefs.edit { putLong(LAST_UPDATE_CHECK, value ?: 0) }

    operator fun get(option: Option): Boolean = prefs.getBoolean(option.key, option.default)

    operator fun set(option: Option, enabled: Boolean) =
        prefs.edit { putBoolean(option.key, enabled) }

    operator fun get(counter: Counter): Int = prefs.getInt(counter.key, 0)

    fun count(counter: Counter) {
        val count = this[counter] + 1
        prefs.edit { putInt(counter.key, count) }
    }

    /** Calls [onChange] after every change. Replaces the previous observer, null removes it. */
    fun observe(onChange: (() -> Unit)?) {
        listener?.let(prefs::unregisterOnSharedPreferenceChangeListener)
        listener = onChange?.let { OnSharedPreferenceChangeListener { _, _ -> it() } }
        listener?.let(prefs::registerOnSharedPreferenceChangeListener)
    }

    private companion object {
        const val MUTED_BY_US = "muted_by_us"
        const val LATEST_VERSION = "latest_version"
        const val ANNOUNCED_VERSION = "announced_version"
        const val LAST_UPDATE_CHECK = "last_update_check"
    }
}
