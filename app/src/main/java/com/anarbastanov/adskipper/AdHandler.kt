package com.anarbastanov.adskipper

/** One window of a [TargetApp], reduced to the few things that are done with it. */
interface AppScreen {
    val app: TargetApp
    val isFocused: Boolean
    val isInPictureInPicture: Boolean

    /** The text of the visible view called [name], empty if it has none, or null if there is no such view. */
    fun textOf(name: String): String?

    /** Presses the visible view called [name]. Returns false if there is none or it did not react. */
    fun press(name: String): Boolean

    /** Like [press], but for a nameless button inside [name] that screen readers call one of [labels]. */
    fun pressInside(name: String, labels: Set<String>): Boolean

    fun showsAny(names: List<String>): Boolean = names.any { textOf(it) != null }
}

/** Decides what to do about the ads on screen. Knows nothing about Android, so it can be tested alone. */
class AdHandler(
    private val isEnabled: (Option) -> Boolean,
    private val muter: AdMuter,
    private val count: (Counter) -> Unit,
    private val now: () -> Long,
    isPictureInPictureOpen: () -> Boolean,
) {
    private val tracker = AdTracker({ idleTime }, isPictureInPictureOpen)
    private var skipPressed = false
    private var skippedUntil = 0L
    private var lastPresses = emptySet<Press>()

    /** Leaves out the time spent on the screens, because a busy app can block that for seconds. */
    private var idleTime = 0L
    private var finishedAt = now()

    /**
     * Acts on everything that the screens returned by [readScreens] show right now.
     *
     * Returns after how many milliseconds the caller must call this again even if the apps report no
     * change, or null if nothing is left to wait for. That is also what ends the silence if an app
     * disappears in the middle of an ad, or if Android refused to end it before.
     */
    fun handle(readScreens: () -> List<AppScreen>): Long? {
        idleTime += now() - finishedAt
        val delay = handle(readScreens())
        finishedAt = now()
        return delay
    }

    private fun handle(screens: List<AppScreen>): Long? {
        val skippable = screens.any { it.showsAny(it.app.skipButtons) }

        // A press only counts once the button is gone, since the app is free to ignore it.
        if (skipPressed && !skippable) {
            count(Counter.SKIPPED_ADS)
            skippedUntil = idleTime + LABEL_FADE_MS
        }
        val pressed = skippable && isEnabled(Option.SKIP_ADS) &&
            screens.any { it.pressAny(it.app.skipButtons) }
        skipPressed = skippable && (skipPressed || pressed)
        val skipping = skipPressed || idleTime < skippedUntil
        val adPlaying = muteAd(screens, skipping)

        val asking = findPausePrompts(screens)
        countPresses(closeBanners(screens) + dismissPromos(screens) + keepPlaying(asking))

        return when {
            skipping || tracker.isAdMissing -> SHORT_DELAY_MS
            adPlaying || skippable || asking.isNotEmpty() || muter.isMuting -> DELAY_MS
            else -> null
        }
    }

    /**
     * Sound returns with the first press already, so that the video never starts silent. It then
     * stays on while the button goes away, even if the app refuses to be pressed again.
     */
    private fun muteAd(screens: List<AppScreen>, skipping: Boolean): Boolean {
        if (skipping) tracker.forgetAd()

        val adPlaying = !skipping && tracker.isAdPlaying(screens)
        if (adPlaying && isEnabled(Option.MUTE_ADS)) muter.mute() else muter.unmute()
        return adPlaying
    }

    private fun closeBanners(screens: List<AppScreen>): List<Press> {
        if (!isEnabled(Option.CLOSE_BANNERS)) return emptyList()

        return screens
            .flatMap { screen ->
                val panel = AdPanel.HEADER.takeIf { screen.pressInside(it, AdPanel.closeLabels) }
                screen.app.bannerCloseButtons.filter(screen::press) + listOfNotNull(panel)
            }
            .map { Press(it, Counter.CLOSED_BANNERS) }
    }

    private fun dismissPromos(screens: List<AppScreen>): List<Press> {
        if (!isEnabled(Option.DISMISS_PROMOS)) return emptyList()

        return screens
            .flatMap { screen -> screen.app.promoDismissButtons.filter(screen::press) }
            .map { Press(it, Counter.CLOSED_BANNERS) }
    }

    private fun findPausePrompts(screens: List<AppScreen>): List<AppScreen> {
        if (!isEnabled(Option.KEEP_PLAYING)) return emptyList()

        return screens.filter { it.textOf(PausePrompt.MESSAGE) in PausePrompt.questions }
    }

    private fun keepPlaying(asking: List<AppScreen>): List<Press> = asking
        .filter { it.press(PausePrompt.CONFIRM_BUTTON) }
        .map { Press(PausePrompt.CONFIRM_BUTTON, Counter.RESUMED_VIDEOS) }

    /** Counts a button once it is gone, because one press may not be enough. */
    private fun countPresses(presses: List<Press>) {
        for (press in lastPresses - presses.toSet()) count(press.counter)
        lastPresses = presses.toSet()
    }

    private fun AppScreen.pressAny(names: List<String>) = names.any(::press)

    private data class Press(val button: String, val counter: Counter)

    private companion object {
        const val DELAY_MS = 1000L
        const val SHORT_DELAY_MS = 100L

        /** How long the label of a skipped ad may stay on top of the video. */
        const val LABEL_FADE_MS = 500L
    }
}
