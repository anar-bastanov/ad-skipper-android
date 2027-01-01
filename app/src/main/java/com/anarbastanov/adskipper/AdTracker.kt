package com.anarbastanov.adskipper

/**
 * Tells whether an ad is playing, even while it cannot be seen for a moment.
 *
 * Apps hide the label of an ad while it enters or leaves picture-in-picture. How long it has to be
 * missing until the ad counts as over depends on what has happened to the window.
 */
class AdTracker(private val now: () -> Long, private val isPictureInPictureOpen: () -> Boolean) {
    private var adApp: TargetApp? = null
    private var window = Window.GONE
    private var windowChanged = false
    private var missingSince: Long? = null

    /** Whether the ad cannot be seen right now, but does not count as over yet. */
    val isAdMissing: Boolean
        get() = adApp != null && missingSince != null

    fun isAdPlaying(screens: List<AppScreen>): Boolean {
        val adScreen = screens.find { it.showsAd() }
        if (adScreen != null) {
            adApp = adScreen.app
            window = windowOf(adScreen)
            windowChanged = false
            missingSince = null
            return true
        }

        if (adApp != null && isMissingForLong(screens)) forgetAd()
        return adApp != null
    }

    fun forgetAd() {
        adApp = null
    }

    private fun isMissingForLong(screens: List<AppScreen>): Boolean {
        val current = windowOf(screens.find { it.app == adApp && !it.isMenu() })
        if (current != window) {
            window = current
            windowChanged = true
            missingSince = null
        }

        val since = missingSince ?: now().also { missingSince = it }
        val limit = when {
            window == Window.IN_FRONT && !windowChanged -> CONFIRM_MS
            window == Window.COVERED -> COVERED_MS
            else -> SWITCH_MS
        }
        return now() - since >= limit
    }

    private fun windowOf(screen: AppScreen?) = when {
        screen == null -> if (isPictureInPictureOpen()) Window.COVERED else Window.GONE
        screen.isInPictureInPicture -> Window.PICTURE_IN_PICTURE
        screen.isFocused -> Window.IN_FRONT
        else -> Window.WITHOUT_FOCUS
    }

    private fun AppScreen.showsAd() = showsAny(app.adMarkers) ||
        (isInPictureInPicture && showsAny(app.pictureInPictureAdMarkers))

    private enum class Window {
        IN_FRONT,
        WITHOUT_FOCUS,
        PICTURE_IN_PICTURE,

        /** Up to Android 11, the system hides a small window behind its own controls at first. */
        COVERED,
        GONE,
    }

    private companion object {
        /** An app loses the focus before it shrinks, but Android may report that a little late. */
        const val CONFIRM_MS = 100L

        /** How long an app may take to show the label again after its window has changed. */
        const val SWITCH_MS = 2_000L

        const val COVERED_MS = 10_000L
    }
}
