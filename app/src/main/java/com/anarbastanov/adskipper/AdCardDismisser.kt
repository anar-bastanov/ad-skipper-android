package com.anarbastanov.adskipper

/** Closes the ad cards that have no close button by opening their menu and choosing to dismiss. */
class AdCardDismisser(
    private val now: () -> Long,
    private val labelsFor: (TargetApp) -> AdCard.Labels = { AdCard.Labels() },
) {
    private var openedAt: Long? = null
    private var isDismissed = false
    private var isCardTried = false
    private var cardGoneSince: Long? = null

    val isActive: Boolean
        get() = openedAt != null

    fun openMenu(screens: List<AppScreen>) {
        if (isActive || screens.any { it.isMenu() }) return

        if (screens.none { it.showsAny(AdCard.menuButtons) }) {
            cardGoneSince = cardGoneSince ?: now()
            return
        }

        if (now() - (cardGoneSince ?: now()) >= NEW_CARD_MS) isCardTried = false
        cardGoneSince = null
        if (isCardTried) return

        val opened = screens
            .filter {
                it.isFocused &&
                    !it.isInPictureInPicture &&
                    !it.showsAny(it.app.bannerCloseButtons)
            }
            .any { screen ->
                val labels = labelsFor(screen.app).menuButtons
                AdCard.menuButtons.any { button -> screen.pressInside(button, labels) }
            }
        if (opened) {
            openedAt = now()
            isDismissed = false
            isCardTried = true
        }
    }

    fun dismissCard(screens: List<AppScreen>): Boolean {
        val isLate = now() - (openedAt ?: return false) >= MENU_TIMEOUT_MS

        val dismissing = screens
            .filter { it.isMenu() && it.textsOf(AdCard.MENU_ENTRY).size <= AdCard.MAX_MENU_ITEMS }
            .any { screen ->
                screen.pressItem(AdCard.MENU_ENTRY, labelsFor(screen.app).safeDismissLabels)
            }
        if (dismissing) {
            isDismissed = true
        } else if (isLate && !isDismissed) {
            screens.filter { it.isMenu() }.any { it.press(AdCard.OUTSIDE_MENU) }
        }

        if (isLate || (isDismissed && !dismissing)) openedAt = null
        return dismissing
    }

    private companion object {
        const val MENU_TIMEOUT_MS = 1_500L

        /** A card that is missing for less than this was only hidden, such as by its own menu. */
        const val NEW_CARD_MS = 1_000L
    }
}
