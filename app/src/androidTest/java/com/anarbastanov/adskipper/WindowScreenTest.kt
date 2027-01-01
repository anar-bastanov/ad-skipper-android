package com.anarbastanov.adskipper

import android.accessibilityservice.AccessibilityService
import android.app.Instrumentation
import android.app.UiAutomation
import android.content.Intent
import android.media.AudioManager
import android.os.ParcelFileDescriptor.AutoCloseInputStream
import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityWindowInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WindowScreenTest {

    private val instrumentation: Instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation: UiAutomation = instrumentation.uiAutomation
    private val testPackage = instrumentation.context.packageName

    private val enabled = Option.entries.toMutableSet()
    private var mutedByUs = false
    private val counts = mutableListOf<Counter>()
    private val volume =
        SystemMediaVolume(instrumentation.targetContext.getSystemService(AudioManager::class.java))
    private val handler = AdHandler(
        isEnabled = enabled::contains,
        muter = AdMuter(volume, { mutedByUs }, { mutedByUs = it }),
        count = { counts += it },
        now = SystemClock::uptimeMillis,
        isPictureInPictureOpen = { automation.windows.any { it.isInPictureInPictureMode } },
    )

    @Before
    fun requestSameAccessAsTheService() {
        val context = instrumentation.targetContext
        val service = context.getSystemService(AccessibilityManager::class.java)
            .installedAccessibilityServiceList
            .single { it.resolveInfo.serviceInfo.packageName == context.packageName }
        automation.serviceInfo = automation.serviceInfo.apply { flags = service.flags }
        volume.unmute()
    }

    @After
    fun closePlayer() {
        volume.unmute()
        AutoCloseInputStream(automation.executeShellCommand("am force-stop $testPackage"))
            .use { it.readBytes() }
        waitUntil("the player is closed") { screens().isEmpty() }
    }

    @Test
    fun mutesAndSkipsAnAd() {
        startPlayer()
        waitUntil("the ad is muted") { handleAds() && volume.isSilent }

        waitUntil("the ad is skipped") { handleAds() && Counter.SKIPPED_ADS in counts }
        waitUntil("the ad is over") {
            assertFalse(volume.isSilent)
            !handleAds()
        }
        assertNull(screens().single().textOf("ad_progress_text"))
        assertEquals(Counter.entries, counts.sorted())
    }

    @Test
    fun onlyMutesInPictureInPicture() {
        startPlayer(allowPictureInPicture = true)
        pressHome()
        waitUntil("the player is small") { isPlayerOpen(pictureInPicture = true) }
        waitUntil("the button appears") { screens().single().textOf("skip_ad_button") != null }

        assertTrue(handleAds())
        assertTrue(volume.isSilent)
        assertFalse(screens().single().press("skip_ad_button"))
    }

    @Test
    fun staysMutedWhileEnteringAndLeavingPictureInPicture() {
        enabled -= Option.SKIP_ADS
        startPlayer(allowPictureInPicture = true)
        waitUntil("the ad is muted") { handleAds() && volume.isSilent }

        for (pictureInPicture in listOf(true, false)) {
            if (pictureInPicture) pressHome() else openPlayer(allowPictureInPicture = true)
            waitUntil("the player has switched") {
                handleAds()
                assertTrue(volume.isSilent)
                isPlayerOpen(pictureInPicture)
            }
        }
    }

    @Test
    fun turnsTheSoundOnWhenAnAdEnds() {
        enabled -= Option.SKIP_ADS
        startPlayer()
        waitUntil("the ad is muted") { handleAds() && volume.isSilent }
        waitUntil("the button appears") { screens().single().press("skip_ad_button") }
        waitUntil("the ad is over") { screens().single().textOf("ad_progress_text") == null }

        val end = SystemClock.uptimeMillis()
        waitUntil("the sound is back") { !handleAds() }
        assertFalse(volume.isSilent)
        assertTrue(SystemClock.uptimeMillis() - end < 1000)
    }

    @Test
    fun turnsTheSoundOnWhenTheAppIsGone() {
        startPlayer()
        waitUntil("the ad is muted") { handleAds() && volume.isSilent }
        pressHome()

        waitUntil("the sound is back") { !handleAds() }
        assertFalse(volume.isSilent)
    }

    @Test
    fun answersOnlyInsideTheBar() {
        startPlayer()
        val screen = screens().single()

        assertEquals("Video paused. Continue watching?", screen.textOf(PausePrompt.MESSAGE))
        assertFalse("Not clickable, so nothing may happen", screen.press("message"))
        assertTrue(screen.press(PausePrompt.CONFIRM_BUTTON))
        waitUntil("the bar is gone") { screen.textOf(PausePrompt.MESSAGE) == null }
        assertEquals("The player is still open", "Sponsored", screen.textOf("ad_progress_text"))
    }

    @Test
    fun closesOnlyThePanelOfAnAd() {
        startPlayer()
        val screen = screens().single()

        val otherLabels = setOf("Close", "Name of the advertiser")
        assertFalse(screen.pressInside(AdPanel.HEADER, otherLabels))
        assertTrue(screen.pressInside(AdPanel.HEADER, AdPanel.closeLabels))
        waitUntil("the panel is closed") { screen.textOf(AdPanel.HEADER) == null }
        assertEquals("The player is still open", "Sponsored", screen.textOf("ad_progress_text"))
    }

    @Test
    fun closesACardFromItsMenu() {
        enabled -= Option.SKIP_ADS
        startPlayer(cardMenuEntry = "Dismiss")
        waitUntil("the panel and the card are closed") {
            handleAdsWhileMuted() && counts.count { it == Counter.CLOSED_BANNERS } == 2
        }
        waitUntil("the player is back") { handleAdsWhileMuted() && isPlayerOpen() }

        assertNull(screens().single().textOf(AdCard.MENU_BUTTON))
        assertEquals("Sponsored", screens().single().textOf("ad_progress_text"))
    }

    @Test
    fun closesAMenuThatItDoesNotKnow() {
        enabled -= Option.SKIP_ADS
        startPlayer(cardMenuEntry = "Report")
        waitUntil("the menu is open") { handleAdsWhileMuted() && isMenuOpen() }
        waitUntil("the menu is closed") { handleAdsWhileMuted() && isPlayerOpen() }

        repeat(20) {
            handleAdsWhileMuted()
            assertFalse(isMenuOpen())
            SystemClock.sleep(100)
        }
        assertEquals("⋮", screens().single().textOf(AdCard.MENU_BUTTON))
    }

    @Test
    fun ignoresHiddenAndUnknownViews() {
        startPlayer()
        val screen = screens().single()

        assertNull("Not visible yet", screen.textOf("skip_ad_button"))
        assertNull(screen.textOf("no_such_view"))
        assertFalse(screen.press("no_such_view"))
        waitUntil("the button appears") { screen.textOf("skip_ad_button") != null }
        assertEquals("", screen.textOf("skip_ad_button"))
    }

    private fun startPlayer(
        allowPictureInPicture: Boolean = false,
        cardMenuEntry: String? = null,
    ) {
        openPlayer(allowPictureInPicture, cardMenuEntry)
        waitUntil("the player is open") { isPlayerOpen() }
    }

    private fun openPlayer(allowPictureInPicture: Boolean, cardMenuEntry: String? = null) =
        instrumentation.context.startActivity(
            Intent(instrumentation.context, FakePlayerActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(FakePlayerActivity.PICTURE_IN_PICTURE, allowPictureInPicture)
                .putExtra(FakePlayerActivity.CARD_MENU_ENTRY, cardMenuEntry),
        )

    private fun pressHome() =
        automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)

    private fun isPlayerOpen(pictureInPicture: Boolean = false): Boolean {
        val marker = if (pictureInPicture) "player_overlays/ad_badge" else "ad_progress_text"
        val screen = screens().singleOrNull() ?: return false
        return screen.isInPictureInPicture == pictureInPicture &&
            screen.isFocused != pictureInPicture &&
            screen.textOf(marker) != null
    }

    private fun isMenuOpen() = screens().any { it.isMenu() }

    private fun screens(): List<AppScreen> = automation.windows
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        .mapNotNull { window ->
            window.root?.takeIf { it.packageName == testPackage }
                ?.let { root -> WindowScreen(TargetApp.YOUTUBE, window, root) }
        }

    private fun handleAds() = handler.handle(::screens) != null

    private fun handleAdsWhileMuted(): Boolean {
        handleAds()
        assertTrue(volume.isSilent)
        return true
    }

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 20_000
        while (!condition()) {
            if (SystemClock.uptimeMillis() > deadline) fail("Timed out waiting until $what")
            SystemClock.sleep(100)
        }
    }
}
