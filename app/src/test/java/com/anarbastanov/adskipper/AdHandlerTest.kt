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

    private val handler = AdHandler(
        isEnabled = { it in enabled },
        muter = AdMuter(volume, { mutedByUs }, { mutedByUs = it }),
        count = { counts += it },
    )

    private val ad = arrayOf("ad_details_container_layout" to "")
    private val skippableAd = arrayOf(*ad, "skip_ad_button" to "")

    @Test
    fun `leaves a normal video alone`() {
        val screen = FakeScreen(YOUTUBE, "watch_player" to "", "snackbar/message" to "Added to Watch later", "snackbar/action" to "Change")

        assertFalse(handler.handle(listOf(screen)))
        assertEquals(emptyList<String>(), screen.pressed)
        assertFalse(volume.isSilent)
    }

    @Test
    fun `mutes an ad and keeps checking until it is over`() {
        assertTrue(handler.handle(listOf(FakeScreen(YOUTUBE, *ad))))
        assertTrue(volume.isSilent)

        assertFalse(handler.handle(listOf(FakeScreen(YOUTUBE))))
        assertFalse(volume.isSilent)
    }

    @Test
    fun `presses skip and turns the sound back on right away`() {
        val screen = FakeScreen(YOUTUBE, *skippableAd)
        handler.handle(listOf(FakeScreen(YOUTUBE, *ad)))

        assertTrue(handler.handle(listOf(screen)))
        assertEquals(listOf("skip_ad_button"), screen.pressed)
        assertFalse(volume.isSilent)
    }

    @Test
    fun `counts an ad once, and only when the button is gone`() {
        repeat(3) { handler.handle(listOf(FakeScreen(YOUTUBE, *skippableAd))) }
        assertEquals(0, skippedAds)

        repeat(3) { handler.handle(listOf(FakeScreen(YOUTUBE))) }
        assertEquals(1, skippedAds)
    }

    @Test
    fun `leaves a button that appears during a scan to the next scan`() {
        val screen = FakeScreen(YOUTUBE, *skippableAd).apply { notSeenYet = "skip_ad_button" }
        handler.handle(listOf(screen))
        assertEquals(emptyList<String>(), screen.pressed)

        screen.notSeenYet = null
        handler.handle(listOf(screen))
        handler.handle(listOf(FakeScreen(YOUTUBE)))
        assertEquals(1, skippedAds)
    }

    @Test
    fun `does not count an ad that the user skipped`() {
        enabled -= Option.SKIP_ADS
        val screen = FakeScreen(YOUTUBE, *skippableAd)
        handler.handle(listOf(screen))
        handler.handle(listOf(FakeScreen(YOUTUBE)))

        assertEquals(emptyList<String>(), screen.pressed)
        assertEquals(0, skippedAds)
    }

    @Test
    fun `tries again when the press has no effect`() {
        val screen = FakeScreen(YOUTUBE, *skippableAd).apply { reacts = false }
        repeat(2) { assertTrue(handler.handle(listOf(screen))) }

        assertEquals(listOf("skip_ad_button", "skip_ad_button"), screen.pressed)
        assertTrue(volume.isSilent)
        assertEquals(0, skippedAds)
    }

    @Test
    fun `keeps the sound on when only the first press is accepted`() {
        handler.handle(listOf(FakeScreen(YOUTUBE, *skippableAd)))
        repeat(2) {
            handler.handle(listOf(FakeScreen(YOUTUBE, *skippableAd).apply { reacts = false }))
            assertFalse(volume.isSilent)
        }

        handler.handle(listOf(FakeScreen(YOUTUBE)))
        assertEquals(1, skippedAds)
    }

    @Test
    fun `mutes the second ad after skipping the first`() {
        handler.handle(listOf(FakeScreen(YOUTUBE, *skippableAd)))
        handler.handle(listOf(FakeScreen(YOUTUBE, *ad)))

        assertTrue(volume.isSilent)
        assertEquals(1, skippedAds)
    }

    @Test
    fun `turns the sound back on when the app disappears`() {
        handler.handle(listOf(FakeScreen(YOUTUBE, *ad)))

        assertFalse(handler.handle(emptyList()))
        assertFalse(volume.isSilent)
    }

    @Test
    fun `mutes an ad in the full player and in the miniplayer`() {
        for (marker in YOUTUBE.adMarkers) {
            handler.handle(listOf(FakeScreen(YOUTUBE, marker to "")))
            assertTrue(volume.isSilent)

            handler.handle(listOf(FakeScreen(YOUTUBE)))
            assertFalse(volume.isSilent)
        }
    }

    @Test
    fun `keeps checking until the sound is really back`() {
        handler.handle(listOf(FakeScreen(YOUTUBE, *ad)))
        volume.refusesToUnmute = true
        assertTrue(handler.handle(emptyList()))

        volume.refusesToUnmute = false
        assertFalse(handler.handle(emptyList()))
        assertFalse(volume.isSilent)
    }

    @Test
    fun `turns the sound back on when muting is switched off`() {
        handler.handle(listOf(FakeScreen(YOUTUBE, *ad)))
        enabled -= Option.MUTE_ADS
        handler.handle(listOf(FakeScreen(YOUTUBE, *ad)))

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
            handler.handle(listOf(screen))

            assertEquals(listOf(button), screen.pressed)
        }
    }

    @Test
    fun `handles windows of both apps at once`() {
        val music = FakeScreen(YOUTUBE_MUSIC, *skippableAd)
        handler.handle(listOf(FakeScreen(YOUTUBE), music))

        assertEquals(listOf("skip_ad_button"), music.pressed)
    }

    @Test
    fun `closes leftover banners and promotions`() {
        val screen = FakeScreen(YOUTUBE, "leave_behind_close_button" to "", "mealbar_dismiss_button" to "No thanks")
        handler.handle(listOf(screen))

        assertEquals(listOf("leave_behind_close_button", "mealbar_dismiss_button"), screen.pressed)
    }

    @Test
    fun `closes the panel of an ad, but no other panel`() {
        val adPanel = FakeScreen(YOUTUBE, *ad, "engagement_panel/panel_header" to "Close ad panel")
        val comments = FakeScreen(YOUTUBE, *ad, "engagement_panel/panel_header" to "Close")
        handler.handle(listOf(adPanel, comments))

        assertEquals(listOf("engagement_panel/panel_header"), adPanel.pressed)
        assertEquals(emptyList<String>(), comments.pressed)
    }

    @Test
    fun `answers the pause prompt until it is gone`() {
        for (question in PausePrompt.questions) {
            val screen = FakeScreen(YOUTUBE, "snackbar/message" to question, "snackbar/action" to "Yes")

            assertTrue(handler.handle(listOf(screen)))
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
        repeat(3) { handler.handle(listOf(banner)) }
        assertEquals(emptyList<Counter>(), counts)

        repeat(3) { handler.handle(listOf(promo)) }
        assertEquals(List(2) { Counter.CLOSED_BANNERS }, counts)

        repeat(3) { handler.handle(listOf(prompt)) }
        repeat(3) { handler.handle(listOf(FakeScreen(YOUTUBE))) }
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
        handler.handle(listOf(screen.apply { reacts = false }))
        handler.handle(listOf(FakeScreen(YOUTUBE)))

        assertEquals(emptyList<Counter>(), counts)
    }

    @Test
    fun `answers only the window that asks`() {
        val asking = FakeScreen(YOUTUBE, "snackbar/message" to PausePrompt.questions.first(), "snackbar/action" to "Yes")
        val other = FakeScreen(YOUTUBE_MUSIC, "snackbar/message" to "Song removed", "snackbar/action" to "Undo")
        handler.handle(listOf(asking, other))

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
            "snackbar/message" to PausePrompt.questions.first(),
            "snackbar/action" to "Yes",
        )
        handler.handle(listOf(screen))

        assertEquals(emptyList<String>(), screen.pressed)
        assertFalse(volume.isSilent)
    }
}

private class FakeScreen(override val app: TargetApp, vararg views: Pair<String, String>) : AppScreen {
    private val views = views.toMap()
    val pressed = mutableListOf<String>()
    var reacts = true
    var notSeenYet: String? = null

    override fun textOf(name: String) = views[name].takeIf { name != notSeenYet }

    override fun press(name: String): Boolean {
        if (name !in views) return false
        pressed += name
        return reacts
    }

    override fun pressInside(name: String, labels: Set<String>) = views[name] in labels && press(name)
}
