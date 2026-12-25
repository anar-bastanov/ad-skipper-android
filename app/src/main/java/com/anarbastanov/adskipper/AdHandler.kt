package com.anarbastanov.adskipper

/** One window of a [TargetApp], reduced to the few things that are done with it. */
interface AppScreen {
    val app: TargetApp

    /** The text of the visible view called [name], empty if it has none, or null if there is no such view. */
    fun textOf(name: String): String?

    /** Presses the visible view called [name]. Returns false if there is none or it did not react. */
    fun press(name: String): Boolean

    /** Like [press], but for a nameless button inside [name] that screen readers call one of [labels]. */
    fun pressInside(name: String, labels: Set<String>): Boolean
}

/** Decides what to do about the ads on screen. Knows nothing about Android, so it can be tested alone. */
class AdHandler(
    private val isEnabled: (Option) -> Boolean,
    private val muter: AdMuter,
    private val count: (Counter) -> Unit,
) {
    private var skipPressed = false
    private var lastPresses = emptySet<Press>()

    /**
     * Acts on everything that [screens] show right now.
     *
     * Returns true while something is left to wait for, such as the end of an ad. The caller must
     * then call this again soon, even if the apps report no change. That is also what ends the
     * silence if an app disappears in the middle of an ad, or if Android refused to end it before.
     */
    fun handle(screens: List<AppScreen>): Boolean {
        val adPlaying = screens.any { it.showsAny(it.app.adMarkers) }
        val skippable = screens.any { it.showsAny(it.app.skipButtons) }

        // A press only counts once the button is gone, since the app is free to ignore it.
        if (skipPressed && !skippable) count(Counter.SKIPPED_ADS)
        val pressed = skippable && isEnabled(Option.SKIP_ADS) &&
            screens.any { it.pressAny(it.app.skipButtons) }
        skipPressed = skippable && (skipPressed || pressed)

        // Sound returns with the first press already, so that the video never starts silent. It then
        // stays on while the button goes away, even if the app refuses to be pressed again.
        if (adPlaying && !skipPressed && isEnabled(Option.MUTE_ADS)) muter.mute() else muter.unmute()

        val asking = findPausePrompts(screens)
        countPresses(closeBanners(screens) + dismissPromos(screens) + keepPlaying(asking))

        return adPlaying || skippable || asking.isNotEmpty() || muter.isMuting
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

    private fun AppScreen.showsAny(names: List<String>) = names.any { textOf(it) != null }

    private fun AppScreen.pressAny(names: List<String>) = names.any(::press)

    private data class Press(val button: String, val counter: Counter)
}
