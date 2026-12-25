package com.anarbastanov.adskipper

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.PluralsRes
import androidx.core.content.edit

/** Everything the user can turn on or off. The keys are stored on devices and must not change. */
enum class Option(val key: String, val default: Boolean) {
    SKIP_ADS("skip_ads", true),
    MUTE_ADS("mute_ads", true),
    CLOSE_BANNERS("close_banners", true),
    DISMISS_PROMOS("dismiss_promos", true),
    KEEP_PLAYING("keep_playing", false),
    YOUTUBE("youtube", true),
    YOUTUBE_MUSIC("youtube_music", true),
}

/** Everything that is counted. The keys are stored on devices and must not change. */
enum class Counter(val key: String, @PluralsRes val text: Int) {
    SKIPPED_ADS("skipped_ads", R.plurals.ads_skipped),
    CLOSED_BANNERS("closed_banners", R.plurals.banners_closed),
    RESUMED_VIDEOS("resumed_videos", R.plurals.videos_resumed),
}

class AppSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // SharedPreferences only keeps weak references to its listeners.
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    operator fun get(option: Option): Boolean = prefs.getBoolean(option.key, option.default)

    operator fun set(option: Option, enabled: Boolean) = prefs.edit { putBoolean(option.key, enabled) }

    operator fun get(counter: Counter): Int = prefs.getInt(counter.key, 0)

    fun count(counter: Counter) {
        val count = this[counter] + 1
        prefs.edit { putInt(counter.key, count) }
    }

    /** Whether the media volume is muted because of an ad. Written at once, so it survives a crash. */
    var mutedByUs: Boolean
        get() = prefs.getBoolean(MUTED_BY_US, false)
        set(value) = prefs.edit(commit = true) { putBoolean(MUTED_BY_US, value) }

    /** Calls [onChange] on the main thread after any value changes, until called again with null. */
    fun observe(onChange: (() -> Unit)?) {
        listener?.let(prefs::unregisterOnSharedPreferenceChangeListener)
        listener = onChange?.let { SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> it() } }
        listener?.let(prefs::registerOnSharedPreferenceChangeListener)
    }

    private companion object {
        const val MUTED_BY_US = "muted_by_us"
    }
}
