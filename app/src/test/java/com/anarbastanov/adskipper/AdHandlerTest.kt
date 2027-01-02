package com.anarbastanov.adskipper

import com.anarbastanov.adskipper.TargetApp.YOUTUBE
import com.anarbastanov.adskipper.TargetApp.YOUTUBE_MUSIC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdHandlerTest {

    private val enabled = Option.entries.toMutableSet()
    private val volume = FakeVolume()
    private var mutedByUs = false
    private val counts = mutableListOf<Counter>()
    private val skippedAds get() = counts.count { it == Counter.SKIPPED_ADS }
    private var now = 0L
    private var pictureInPictureOpen = false

    private val handler = AdHandler(
        isEnabled = { it in enabled },
        muter = AdMuter(volume, { mutedByUs }, { mutedByUs = it }),
        count = { counts += it },
        now = { now },
        isPictureInPictureOpen = { pictureInPictureOpen },
    )

    private val ad = arrayOf("ad_details_container_layout" to "")
    private val smallAd = arrayOf("player_overlays/ad_badge" to "Sponsored")
    private val skippableAd = arrayOf(*ad, "skip_ad_button" to "")
    private val card = arrayOf(MENU_BUTTON to "More options")

    @Test
    fun `leaves a normal video alone`() {
        val screen = FakeScreen(
            YOUTUBE,
            "watch_player" to "",
            "snackbar/message" to "Added to Watch later",
            "snackbar/action" to "Change",
        )

        assertFalse(handle(listOf(screen)))
        assertEquals(emptyList<String>(), screen.pressed)
        assertFalse(volume.isSilent)
    }

    @Test
    fun `mutes an ad and keeps checking until it is over`() {
        assertTrue(handle(listOf(FakeScreen(YOUTUBE, *ad))))
        assertTrue(volume.isSilent)

        assertTrue(handle(listOf(FakeScreen(YOUTUBE))))
        now += 100
        assertFalse(handle(listOf(FakeScreen(YOUTUBE))))
        assertFalse(volume.isSilent)
    }

    @Test
    fun `presses skip and turns the sound back on right away`() {
        val screen = FakeScreen(YOUTUBE, *skippableAd)
        handle(listOf(FakeScreen(YOUTUBE, *ad)))

        assertTrue(handle(listOf(screen)))
        assertEquals(listOf("skip_ad_button"), screen.pressed)
        assertFalse(volume.isSilent)
    }

    @Test
    fun `looks again sooner while it is unclear whether an ad is over`() {
        val playing = handler.handle { listOf(FakeScreen(YOUTUBE, *ad)) }!!
        val unclear = handler.handle { listOf(FakeScreen(YOUTUBE)) }!!

        assertTrue(unclear < playing)
    }

    @Test
    fun `counts an ad once, and only when the button is gone`() {
        repeat(3) { handle(listOf(FakeScreen(YOUTUBE, *skippableAd))) }
        assertEquals(0, skippedAds)

        repeat(3) { handle(listOf(FakeScreen(YOUTUBE))) }
        assertEquals(1, skippedAds)
    }

    @Test
    fun `leaves a button that appears during a scan to the next scan`() {
        val screen = FakeScreen(YOUTUBE, *skippableAd).apply { notSeenYet = "skip_ad_button" }
        handle(listOf(screen))
        assertEquals(emptyList<String>(), screen.pressed)

        screen.notSeenYet = null
        handle(listOf(screen))
        handle(listOf(FakeScreen(YOUTUBE)))
        assertEquals(1, skippedAds)
    }

    @Test
    fun `does not count an ad that the user skipped`() {
        enabled -= Option.SKIP_ADS
        val screen = FakeScreen(YOUTUBE, *skippableAd)
        handle(listOf(screen))
        handle(listOf(FakeScreen(YOUTUBE)))

        assertEquals(emptyList<String>(), screen.pressed)
        assertEquals(0, skippedAds)
    }

    @Test
    fun `tries again when the press has no effect`() {
        val screen = FakeScreen(YOUTUBE, *skippableAd).apply { reacts = false }
        repeat(2) { assertTrue(handle(listOf(screen))) }

        assertEquals(listOf("skip_ad_button", "skip_ad_button"), screen.pressed)
        assertTrue(volume.isSilent)
        assertEquals(0, skippedAds)
    }

    @Test
    fun `keeps the sound on when only the first press is accepted`() {
        handle(listOf(FakeScreen(YOUTUBE, *skippableAd)))
        repeat(2) {
            handle(listOf(FakeScreen(YOUTUBE, *skippableAd).apply { reacts = false }))
            assertFalse(volume.isSilent)
        }

        handle(listOf(FakeScreen(YOUTUBE)))
        assertEquals(1, skippedAds)
    }

    @Test
    fun `keeps the sound on while the label of a skipped ad disappears`() {
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        assertTrue(volume.isSilent)

        handle(listOf(FakeScreen(YOUTUBE, *skippableAd)))
        repeat(2) {
            assertTrue(handle(listOf(FakeScreen(YOUTUBE, *ad))))
            assertFalse(volume.isSilent)
            now += 249
        }
        now += 250

        assertFalse(handle(listOf(FakeScreen(YOUTUBE))))
        assertFalse(volume.isSilent)
    }

    @Test
    fun `mutes the second ad after skipping the first`() {
        handle(listOf(FakeScreen(YOUTUBE, *skippableAd)))
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        now += 500
        handle(listOf(FakeScreen(YOUTUBE, *ad)))

        assertTrue(volume.isSilent)
        assertEquals(1, skippedAds)
    }

    @Test
    fun `turns the sound back on when the app disappears`() {
        val music = FakeScreen(YOUTUBE_MUSIC)
        for (screens in listOf(emptyList(), listOf(music))) {
            handle(listOf(FakeScreen(YOUTUBE, *ad)))
            assertTrue(handle(screens))
            assertTrue(volume.isSilent)

            now += 2000
            assertFalse(handle(screens))
            assertFalse(volume.isSilent)
        }
    }

    @Test
    fun `mutes an ad in the full player and in the miniplayer`() {
        for (marker in YOUTUBE.adMarkers) {
            handle(listOf(FakeScreen(YOUTUBE, marker to "")))
            assertTrue(volume.isSilent)

            handle(listOf(FakeScreen(YOUTUBE)))
            now += 100
            handle(listOf(FakeScreen(YOUTUBE)))
            assertFalse(volume.isSilent)
        }
    }

    @Test
    fun `mutes an ad in picture-in-picture`() {
        for (marker in YOUTUBE.pictureInPictureAdMarkers) {
            handle(listOf(smallScreen(marker to "")))
            assertTrue(volume.isSilent)

            handle(listOf(smallScreen()))
            now += 2000
            handle(listOf(smallScreen()))
            assertFalse(volume.isSilent)
        }
    }

    @Test
    fun `ignores the picture-in-picture markers in other windows`() {
        for (marker in YOUTUBE.pictureInPictureAdMarkers) {
            assertFalse(handle(listOf(FakeScreen(YOUTUBE, marker to ""))))
            assertFalse(volume.isSilent)
        }
    }

    @Test
    fun `stays muted while an ad enters picture-in-picture`() {
        assertStaysMuted(
            FakeScreen(YOUTUBE, *ad),
            unfocusedScreen(*ad),
            unfocusedScreen(),
            null,
            smallScreen(*ad),
            smallScreen(),
            smallScreen(*smallAd),
        )
    }

    @Test
    fun `stays muted when the lost focus is reported late`() {
        assertStaysMuted(
            FakeScreen(YOUTUBE, *ad),
            FakeScreen(YOUTUBE),
            smallScreen(),
            smallScreen(*smallAd),
            pause = 40,
        )
    }

    @Test
    fun `stays muted while an ad leaves picture-in-picture`() {
        assertStaysMuted(
            smallScreen(*smallAd),
            null,
            FakeScreen(YOUTUBE),
            FakeScreen(YOUTUBE, *ad),
        )
    }

    @Test
    fun `stays muted when the user returns before the small window is seen`() {
        assertStaysMuted(
            FakeScreen(YOUTUBE, *ad),
            null,
            FakeScreen(YOUTUBE),
            FakeScreen(YOUTUBE, *ad),
        )
    }

    @Test
    fun `stays muted while the system covers the small window`() {
        handle(listOf(smallScreen(*smallAd)))
        for (open in listOf(true, false)) {
            pictureInPictureOpen = open
            assertStaysMuted(null)
        }

        assertStaysMuted(smallScreen(), smallScreen(*smallAd))
    }

    @Test
    fun `turns the sound back on when another window stays in picture-in-picture`() {
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        pictureInPictureOpen = true
        assertTrue(handle(emptyList()))
        now += 9_999
        assertTrue(handle(emptyList()))
        now += 1

        assertFalse(handle(emptyList()))
        assertFalse(volume.isSilent)
    }

    @Test
    fun `stays muted when the app freezes while an ad enters picture-in-picture`() {
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        now += 5000

        assertTrue(handle(listOf(smallScreen())))
        assertTrue(volume.isSilent)
    }

    @Test
    fun `stays muted when a busy app delays the answers`() {
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        repeat(3) {
            handler.handle {
                now += 5000
                listOf(smallScreen())
            }
            assertTrue(volume.isSilent)
        }
    }

    @Test
    fun `turns the sound back on when an ad ends while it enters picture-in-picture`() {
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        assertTrue(handle(listOf(smallScreen())))
        now += 2000

        assertFalse(handle(listOf(smallScreen())))
        assertFalse(volume.isSilent)
    }

    @Test
    fun `turns the sound back on when an ad ends in a window without focus`() {
        handle(listOf(unfocusedScreen(*ad)))
        assertTrue(handle(listOf(unfocusedScreen())))
        now += 2000

        assertFalse(handle(listOf(unfocusedScreen())))
        assertFalse(volume.isSilent)
    }

    @Test
    fun `leaves the sound on after an override when an ad enters picture-in-picture`() {
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        volume.isMuted = false
        handle(emptyList())
        handle(listOf(smallScreen(*smallAd)))

        assertFalse(volume.isSilent)
    }

    @Test
    fun `mutes the next ad in picture-in-picture after an override`() {
        handle(listOf(smallScreen(*smallAd)))
        volume.isMuted = false
        assertTrue(handle(listOf(smallScreen())))
        now += 2000
        assertFalse(handle(listOf(smallScreen())))

        handle(listOf(smallScreen(*smallAd)))
        assertTrue(volume.isSilent)
    }

    @Test
    fun `keeps checking until the sound is really back`() {
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        handle(listOf(FakeScreen(YOUTUBE)))
        now += 100
        volume.refusesToUnmute = true
        assertTrue(handle(listOf(FakeScreen(YOUTUBE))))

        volume.refusesToUnmute = false
        assertFalse(handle(listOf(FakeScreen(YOUTUBE))))
        assertFalse(volume.isSilent)
    }

    @Test
    fun `turns the sound back on when muting is switched off`() {
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        enabled -= Option.MUTE_ADS
        handle(listOf(FakeScreen(YOUTUBE, *ad)))

        assertFalse(volume.isSilent)
    }

    @Test
    fun `skips in the miniplayer of every known version`() {
        val buttons = listOf(
            "modern_skip_ad_button",
            "modern_miniplayer_skip_ad_button",
            "modern_miniplayer_icon_only_skip_ad_button",
        )
        for (button in buttons) {
            val screen = FakeScreen(YOUTUBE, "modern_miniplayer_ad_badge" to "Ad", button to "")
            handle(listOf(screen))

            assertEquals(listOf(button), screen.pressed)
        }
    }

    @Test
    fun `handles windows of both apps at once`() {
        val music = FakeScreen(YOUTUBE_MUSIC, *skippableAd)
        handle(listOf(FakeScreen(YOUTUBE), music))

        assertEquals(listOf("skip_ad_button"), music.pressed)
    }

    @Test
    fun `closes leftover banners and promotions`() {
        val screen = FakeScreen(
            YOUTUBE,
            "leave_behind_close_button" to "",
            "mealbar_dismiss_button" to "No thanks",
        )
        handle(listOf(screen))

        assertEquals(listOf("leave_behind_close_button", "mealbar_dismiss_button"), screen.pressed)
    }

    @Test
    fun `closes the panel of an ad, but no other panel`() {
        val labels = listOf(
            "Close ad panel",
            "Collapse ad",
            "Reklam panelini bağlayın",
            "Reklamı yığışdırın",
        )
        for (label in labels) {
            val adPanel = FakeScreen(YOUTUBE, *ad, AdPanel.HEADER to label)
            val comments = FakeScreen(YOUTUBE, *ad, AdPanel.HEADER to "Close")
            handle(listOf(adPanel, comments))

            assertEquals(listOf(AdPanel.HEADER), adPanel.pressed)
            assertEquals(emptyList<String>(), comments.pressed)
        }
    }

    @Test
    fun `closes a card from its menu and counts it once`() {
        val labels = mapOf("More options" to "Dismiss", "Digər seçimlər" to "Qapadın")
        for ((button, entry) in labels) {
            counts.clear()
            val player = FakeScreen(YOUTUBE, MENU_BUTTON to button)
            repeat(2) { assertTrue(handle(listOf(player))) }
            assertEquals(listOf(MENU_BUTTON), player.pressed)

            val menu = menuScreen(entry)
            handle(listOf(menu, unfocusedScreen()))
            assertEquals(listOf(AdCard.MENU_ENTRY), menu.pressed)
            assertEquals(emptyList<Counter>(), counts)

            repeat(2) { assertFalse(handle(listOf(FakeScreen(YOUTUBE)))) }
            assertEquals(listOf(Counter.CLOSED_BANNERS), counts)
            now += 1000
        }
    }

    @Test
    fun `opens the menu of a card that stays after an ad unless it has a close button`() {
        for (label in listOf("More options", "Digər variantlar")) {
            val card = arrayOf(LEFT_MENU_BUTTON to label)
            val closable = FakeScreen(YOUTUBE, *card, "leave_behind_close_button" to "")
            handle(listOf(closable))
            assertEquals(listOf("leave_behind_close_button"), closable.pressed)

            val menuOnly = FakeScreen(YOUTUBE, *card)
            handle(listOf(menuOnly))
            assertEquals(listOf(LEFT_MENU_BUTTON), menuOnly.pressed)

            handle(listOf(menuScreen("Dismiss")))
            handle(listOf(FakeScreen(YOUTUBE)))
            now += 1000
        }
    }

    @Test
    fun `stays muted while the menu of a card covers an ad`() {
        for (player in listOf(null, unfocusedScreen())) {
            handle(listOf(FakeScreen(YOUTUBE, *ad, *card)))
            repeat(3) {
                assertTrue(handle(listOfNotNull(menuScreen("Loading"), player)))
                assertTrue(volume.isSilent)
                now += 800
            }
            assertStaysMuted(FakeScreen(YOUTUBE, *ad))
        }
    }

    @Test
    fun `does not open a menu in an unknown language`() {
        val screen = FakeScreen(YOUTUBE, MENU_BUTTON to "Weitere Optionen")

        assertFalse(handle(listOf(screen)))
        assertEquals(emptyList<String>(), screen.pressed)
    }

    @Test
    fun `closes a menu without a known entry and does not open it again`() {
        val player = FakeScreen(YOUTUBE, *card)
        val menu = menuScreen("Report")
        handle(listOf(player))
        now += 1499
        assertTrue(handle(listOf(menu)))
        assertEquals(emptyList<String>(), menu.pressed)

        now += 1
        repeat(2) { assertFalse(handle(listOf(menu, unfocusedScreen()))) }
        assertEquals(listOf(AdCard.OUTSIDE_MENU), menu.pressed)

        handle(listOf(FakeScreen(YOUTUBE)))
        now += 999
        repeat(2) {
            assertFalse(handle(listOf(player)))
            now += 60_000
        }
        assertEquals(1, player.pressed.size)
        assertEquals(emptyList<Counter>(), counts)
    }

    @Test
    fun `closes the next card after the previous one is gone`() {
        repeat(3) {
            val player = FakeScreen(YOUTUBE, *card)
            handle(listOf(player))
            handle(listOf(menuScreen("Dismiss")))
            handle(listOf(player))
            handle(listOf(FakeScreen(YOUTUBE)))
            now += 1000

            assertEquals(listOf(MENU_BUTTON), player.pressed)
        }
        assertEquals(List(3) { Counter.CLOSED_BANNERS }, counts)
    }

    @Test
    fun `stops trying if the menu does not open`() {
        val player = FakeScreen(YOUTUBE, *card)
        handle(listOf(player))
        now += 1500

        assertFalse(handle(listOf(player)))
        assertEquals(listOf(MENU_BUTTON), player.pressed)
    }

    @Test
    fun `leaves the menus that the user opens alone`() {
        val menu = menuScreen("Dismiss")
        assertFalse(handle(listOf(menu)))

        handle(listOf(FakeScreen(YOUTUBE, *card)))
        handle(listOf(menuScreen("Dismiss")))
        now += 2000
        val otherMenu = menuScreen("Quality")
        handle(listOf(otherMenu))

        assertEquals(emptyList<String>(), menu.pressed + otherMenu.pressed)
    }

    @Test
    fun `does not cover the skip button with a menu`() {
        val screen = FakeScreen(YOUTUBE, *skippableAd, *card)
        handle(listOf(screen))

        assertEquals(listOf("skip_ad_button"), screen.pressed)
    }

    @Test
    fun `does not cover the skip button when the user wants to press it`() {
        enabled -= Option.SKIP_ADS
        val screen = FakeScreen(YOUTUBE, *skippableAd, *card)
        handle(listOf(screen))

        assertEquals(emptyList<String>(), screen.pressed)
    }

    @Test
    fun `turns the sound on before it opens the menu of a card that outlives its ad`() {
        handle(listOf(FakeScreen(YOUTUBE, *ad)))
        val screen = FakeScreen(YOUTUBE, *card)
        handle(listOf(screen))
        assertEquals(emptyList<String>(), screen.pressed)

        now += 100
        handle(listOf(screen))
        assertFalse(volume.isSilent)
        assertEquals(listOf(MENU_BUTTON), screen.pressed)
    }

    @Test
    fun `closes an open menu even if closing banners is switched off meanwhile`() {
        handle(listOf(FakeScreen(YOUTUBE, *card)))
        enabled -= Option.CLOSE_BANNERS
        val menu = menuScreen("Dismiss")
        handle(listOf(menu))
        assertEquals(listOf(AdCard.MENU_ENTRY), menu.pressed)

        assertFalse(handle(listOf(FakeScreen(YOUTUBE, *card))))
    }

    @Test
    fun `answers the pause prompt until it is gone`() {
        for (question in PausePrompt.questions) {
            val screen = FakeScreen(
                YOUTUBE,
                "snackbar/message" to question,
                "snackbar/action" to "Yes",
            )

            assertTrue(handle(listOf(screen)))
            assertEquals(listOf("snackbar/action"), screen.pressed)
        }
    }

    @Test
    fun `counts what it closes and answers, but only once it is gone`() {
        val banner = FakeScreen(
            YOUTUBE,
            "leave_behind_close_button" to "",
            "engagement_panel/panel_header" to "Close ad panel",
        )
        val promo = FakeScreen(YOUTUBE, "mealbar_dismiss_button" to "No thanks")
        val prompt = FakeScreen(
            YOUTUBE,
            "snackbar/message" to PausePrompt.questions.first(),
            "snackbar/action" to "Yes",
        )
        repeat(3) { handle(listOf(banner)) }
        assertEquals(emptyList<Counter>(), counts)

        repeat(3) { handle(listOf(promo)) }
        assertEquals(List(2) { Counter.CLOSED_BANNERS }, counts)

        repeat(3) { handle(listOf(prompt)) }
        repeat(3) { handle(listOf(FakeScreen(YOUTUBE))) }
        assertEquals(List(3) { Counter.CLOSED_BANNERS } + Counter.RESUMED_VIDEOS, counts)
    }

    @Test
    fun `does not count a button that does not react`() {
        val screen = FakeScreen(
            YOUTUBE,
            "leave_behind_close_button" to "",
            "mealbar_dismiss_button" to "No thanks",
            "snackbar/message" to PausePrompt.questions.first(),
            "snackbar/action" to "Yes",
        )
        handle(listOf(screen.apply { reacts = false }))
        handle(listOf(FakeScreen(YOUTUBE)))

        assertEquals(emptyList<Counter>(), counts)
    }

    @Test
    fun `answers only the window that asks`() {
        val asking = FakeScreen(
            YOUTUBE,
            "snackbar/message" to PausePrompt.questions.first(),
            "snackbar/action" to "Yes",
        )
        val other = FakeScreen(
            YOUTUBE_MUSIC,
            "snackbar/message" to "Song removed",
            "snackbar/action" to "Undo",
        )
        handle(listOf(asking, other))

        assertEquals(emptyList<String>(), other.pressed)
    }

    @Test
    fun `does nothing when everything is off`() {
        enabled.clear()
        val screen = FakeScreen(
            YOUTUBE,
            *skippableAd,
            "leave_behind_close_button" to "",
            "engagement_panel/panel_header" to "Close ad panel",
            "mealbar_dismiss_button" to "",
            *card,
            "snackbar/message" to PausePrompt.questions.first(),
            "snackbar/action" to "Yes",
        )
        handle(listOf(screen))

        assertEquals(emptyList<String>(), screen.pressed)
        assertFalse(volume.isSilent)
    }

    /** Returns whether the handler wants to be called again. */
    private fun handle(screens: List<AppScreen>) = handler.handle { screens } != null

    /** Shows the screens one after the other, where null means that there is no window. */
    private fun assertStaysMuted(vararg screens: AppScreen?, pause: Long = 1500) {
        for (screen in screens) {
            repeat(2) {
                assertTrue(handle(listOfNotNull(screen)))
                assertTrue(volume.isSilent)
                now += pause
            }
        }
    }

    private fun menuScreen(entry: String) = FakeScreen(
        YOUTUBE,
        AdCard.MENU to "",
        AdCard.MENU_ENTRY to entry,
        AdCard.OUTSIDE_MENU to "",
    )

    private fun smallScreen(vararg views: Pair<String, String>) =
        unfocusedScreen(*views).apply { isInPictureInPicture = true }

    private fun unfocusedScreen(vararg views: Pair<String, String>) =
        FakeScreen(YOUTUBE, *views).apply { isFocused = false }
}

private const val MENU_BUTTON = "collapsible_ad_cta_overlay_container/overflow_button"
private const val LEFT_MENU_BUTTON = "ad_leave_behind_cta_overflow_button"

private class FakeScreen(override val app: TargetApp, vararg views: Pair<String, String>) :
    AppScreen {
    private val views = views.toMap()
    val pressed = mutableListOf<String>()
    override var isFocused = true
    override var isInPictureInPicture = false
    var reacts = true
    var notSeenYet: String? = null

    override fun textOf(name: String) = views[name].takeIf { name != notSeenYet }

    override fun press(name: String): Boolean {
        if (name !in views) return false
        pressed += name
        return reacts
    }

    override fun pressInside(name: String, labels: Set<String>) =
        views[name] in labels && press(name)

    override fun pressItem(name: String, labels: Set<String>) = pressInside(name, labels)
}
