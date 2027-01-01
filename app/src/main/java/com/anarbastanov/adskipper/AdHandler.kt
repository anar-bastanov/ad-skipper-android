package com.anarbastanov.adskipper

/** A window of a [TargetApp], whose views are addressed by their resource entry names. */
interface AppScreen {
    val app: TargetApp
    val isFocused: Boolean
    val isInPictureInPicture: Boolean

    /** Returns the text of a visible view, or null if there is no such view. */
    fun textOf(name: String): String?

    /** Returns the texts of all visible views matching [name]. */
    fun textsOf(name: String): List<String>

    /** Presses a visible view and returns whether it accepted the press. */
    fun press(name: String): Boolean

    /** Presses a visible view inside [name] whose content description is one of [labels]. */
    fun pressInside(name: String, labels: Set<String>): Boolean

    /** Presses the item that contains a visible view [name] whose text is one of [labels]. */
    fun pressItem(name: String, labels: Set<String>): Boolean

    fun showsAny(names: List<String>): Boolean = names.any { textOf(it) != null }
}

fun AppScreen.isMenu(): Boolean = textOf(AdCard.MENU) != null

class AdHandler(
    private val isEnabled: (Option) -> Boolean,
    private val muter: AdMuter,
    private val count: (Counter) -> Unit,
    private val now: () -> Long,
    isPictureInPictureOpen: () -> Boolean,
    adCardLabels: (TargetApp) -> AdCard.Labels = { AdCard.Labels() },
) {
    private val tracker = AdTracker({ idleTime }, isPictureInPictureOpen)
    private val cardDismisser = AdCardDismisser({ idleTime }, adCardLabels)
    private var skipPressed = false
    private var skippedUntil = 0L
    private var lastPresses = emptySet<Press>()

    /** Leaves out the time spent on the screens, because a busy app can block that for seconds. */
    private var idleTime = 0L
    private var finishedAt = now()

    /**
     * Skips, mutes and closes the ads on the screens that [readScreens] returns.
     *
     * Returns after how many milliseconds this has to be called again even if nothing on the
     * screens changes, or null if that is not necessary.
     */
    fun handle(readScreens: () -> List<AppScreen>): Long? {
        idleTime += now() - finishedAt
        val delay = handle(readScreens())
        finishedAt = now()
        return delay
    }

    private fun handle(screens: List<AppScreen>): Long? {
        val skippable = screens.any { it.showsAny(it.app.skipButtons) }

        val skipping = skipAd(screens, skippable)
        val adPlaying = muteAd(screens, skipping)
        val asking = findPausePrompts(screens)
        val canOpenMenu = !skippable && !skipping && !tracker.isAdMissing
        countPresses(
            closeBanners(screens) + closeCards(screens, canOpenMenu) +
                dismissPromos(screens) + keepPlaying(asking),
        )

        return when {
            skipping || tracker.isAdMissing || cardDismisser.isActive -> SHORT_DELAY_MS
            adPlaying || skippable || asking.isNotEmpty() || muter.isMuting -> DELAY_MS
            else -> null
        }
    }

    private fun skipAd(screens: List<AppScreen>, skippable: Boolean): Boolean {
        if (skipPressed && !skippable) {
            count(Counter.SKIPPED_ADS)
            skippedUntil = idleTime + LABEL_FADE_MS
        }

        val pressed = skippable && isEnabled(Option.SKIP_ADS) &&
            screens.any { it.pressAny(it.app.skipButtons) }

        // The button rejects further presses while it disappears, although the ad is already over.
        skipPressed = skippable && (skipPressed || pressed)
        return skipPressed || idleTime < skippedUntil
    }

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

    private fun closeCards(screens: List<AppScreen>, canOpenMenu: Boolean): List<Press> {
        val dismissed = cardDismisser.dismissCard(screens)
        if (canOpenMenu && isEnabled(Option.CLOSE_BANNERS)) cardDismisser.openMenu(screens)

        val press = Press(AdCard.MENU_ENTRY, Counter.CLOSED_BANNERS)
        return if (dismissed) listOf(press) else emptyList()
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
