package com.anarbastanov.adskipper

import com.anarbastanov.adskipper.TargetApp.YOUTUBE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdHandlerTest {

    private val handler = AdHandler()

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
    fun `tries again when the press has no effect`() {
        val screen = FakeScreen(YOUTUBE, *skippableAd).apply { reacts = false }
        repeat(2) { assertTrue(handler.handle(listOf(screen))) }

        assertEquals(listOf("skip_ad_button", "skip_ad_button"), screen.pressed)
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
}

private class FakeScreen(override val app: TargetApp, vararg views: Pair<String, String>) : AppScreen {
    private val views = views.toMap()
    val pressed = mutableListOf<String>()
    var reacts = true

    override fun textOf(name: String) = views[name]

    override fun press(name: String): Boolean {
        if (name !in views) return false
        pressed += name
        return reacts
    }
}
