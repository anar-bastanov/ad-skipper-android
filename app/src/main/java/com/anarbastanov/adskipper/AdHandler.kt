package com.anarbastanov.adskipper

/** One window of a [TargetApp], reduced to the few things that are done with it. */
interface AppScreen {
    val app: TargetApp

    /** The text of the visible view called [name], empty if it has none, or null if there is no such view. */
    fun textOf(name: String): String?

    /** Presses the visible view called [name]. Returns false if there is none or it did not react. */
    fun press(name: String): Boolean
}

/** Decides what to do about the ads on screen. Knows nothing about Android, so it can be tested alone. */
class AdHandler(
    private val isEnabled: (Option) -> Boolean,
    private val muter: AdMuter,
    private val count: (Counter) -> Unit,
) {
    private var skipPressed = false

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

        return adPlaying || skippable || muter.isMuting
    }

    private fun AppScreen.showsAny(names: List<String>) = names.any { textOf(it) != null }

    private fun AppScreen.pressAny(names: List<String>) = names.any(::press)
}
