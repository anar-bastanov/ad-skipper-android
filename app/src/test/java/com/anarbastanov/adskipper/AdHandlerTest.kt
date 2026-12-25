package com.anarbastanov.adskipper

import com.anarbastanov.adskipper.TargetApp.YOUTUBE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdHandlerTest {

    private val enabled = Option.entries.toMutableSet()
    private val counts = mutableListOf<Counter>()
    private val skippedAds get() = counts.count { it == Counter.SKIPPED_ADS }

    private val handler = AdHandler(
        isEnabled = { it in enabled },
        count = { counts += it },
    )

    private val skippableAd = arrayOf("ad_progress_text" to "Sponsored", "skip_ad_button" to "")

    @Test
    fun `leaves a normal video alone`() {
        val screen = FakeScreen(YOUTUBE, "watch_player" to "")

        assertFalse(handler.handle(listOf(screen)))
        assertEquals(emptyList<String>(), screen.pressed)
    }

    @Test
    fun `presses skip and keeps checking until the button is gone`() {
        val screen = FakeScreen(YOUTUBE, *skippableAd)

        assertTrue(handler.handle(listOf(screen)))
        assertEquals(listOf("skip_ad_button"), screen.pressed)
        assertFalse(handler.handle(listOf(FakeScreen(YOUTUBE))))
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
        assertEquals(0, skippedAds)
    }

    @Test
    fun `counts an ad when only the first press is accepted`() {
        handler.handle(listOf(FakeScreen(YOUTUBE, *skippableAd)))
        repeat(2) { handler.handle(listOf(FakeScreen(YOUTUBE, *skippableAd).apply { reacts = false })) }

        handler.handle(listOf(FakeScreen(YOUTUBE)))
        assertEquals(1, skippedAds)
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
    fun `does nothing when everything is off`() {
        enabled.clear()
        val screen = FakeScreen(
            YOUTUBE,
            *skippableAd,
        )
        handler.handle(listOf(screen))

        assertEquals(emptyList<String>(), screen.pressed)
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
}
