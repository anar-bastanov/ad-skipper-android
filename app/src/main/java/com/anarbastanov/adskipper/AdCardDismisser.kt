package com.anarbastanov.adskipper

/** Closes the ad cards that have no close button by opening their menu and choosing to dismiss. */
class AdCardDismisser(private val now: () -> Long) {
    private var openedAt: Long? = null
    private var isDismissed = false
    private var isCardTried = false
    private var cardGoneSince: Long? = null

    val isActive: Boolean
        get() = openedAt != null

    fun openMenu(screens: List<AppScreen>) {
        if (isActive) return

        if (screens.none { it.showsAny(AdCard.menuButtons) }) {
            cardGoneSince = cardGoneSince ?: now()
            return
        }

        if (now() - (cardGoneSince ?: now()) >= NEW_CARD_MS) isCardTried = false
        cardGoneSince = null
        if (isCardTried) return

        if (screens.any { it.pressMenuButton() }) {
            openedAt = now()
            isDismissed = false
            isCardTried = true
        }
    }

    fun dismissCard(screens: List<AppScreen>): Boolean {
        val isLate = now() - (openedAt ?: return false) >= MENU_TIMEOUT_MS

        val dismissing = screens.any { it.pressItem(AdCard.MENU_ENTRY, AdCard.dismissLabels) }
        if (dismissing) {
            isDismissed = true
        } else if (isLate && !isDismissed) {
            screens.filter { it.isMenu() }.any { it.press(AdCard.OUTSIDE_MENU) }
        }

        if (isLate || (isDismissed && !dismissing)) openedAt = null
        return dismissing
    }

    private fun AppScreen.pressMenuButton() = !showsAny(app.bannerCloseButtons) &&
        AdCard.menuButtons.any { pressInside(it, AdCard.menuButtonLabels) }

    private companion object {
        const val MENU_TIMEOUT_MS = 1_500L

        /** A card that is missing for less than this was only hidden, such as by its own menu. */
        const val NEW_CARD_MS = 1_000L
    }
}
