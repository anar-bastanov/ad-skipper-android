package com.anarbastanov.adskipper

import android.accessibilityservice.AccessibilityService
import android.app.Instrumentation
import android.app.UiAutomation
import android.content.Intent
import android.media.AudioManager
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

/** Runs [AdHandler] on real windows of another process, the way the service does. */
@RunWith(AndroidJUnit4::class)
class WindowScreenTest {

    private val instrumentation: Instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation: UiAutomation = instrumentation.uiAutomation
    private val testPackage = instrumentation.context.packageName

    private var mutedByUs = false
    private val counts = mutableListOf<Counter>()
    private val volume =
        SystemMediaVolume(instrumentation.targetContext.getSystemService(AudioManager::class.java))
    private val handler = AdHandler({ true }, AdMuter(volume, { mutedByUs }, { mutedByUs = it }), { counts += it })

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
        automation.executeShellCommand("am force-stop $testPackage").close()
        waitUntil("the player is closed") { playerWindow() == null }
    }

    @Test
    fun mutesAndSkipsAnAd() {
        startPlayer(pictureInPicture = false)
        waitUntil("the ad is muted") { handler.handle(screens()) && volume.isSilent }

        waitUntil("the ad is over") { !handler.handle(screens()) || Counter.SKIPPED_ADS in counts }
        assertNull(screens().single().textOf("ad_progress_text"))
        assertFalse(volume.isSilent)
        assertEquals(Counter.entries, counts.sorted())
    }

    /** If this ever fails, Android has started to allow presses there, and ads can be skipped too. */
    @Test
    fun onlyMutesInPictureInPicture() {
        startPlayer(pictureInPicture = true)

        // Android 8 hides the window for a few seconds, behind its own controls.
        waitUntil("the button appears") { screens().singleOrNull()?.textOf("skip_ad_button") != null }

        assertTrue(handler.handle(screens()))
        assertTrue(volume.isSilent)
        assertFalse(screens().single().press("skip_ad_button"))
    }

    @Test
    fun turnsTheSoundOnWhenTheAppIsGone() {
        startPlayer(pictureInPicture = false)
        waitUntil("the ad is muted") { handler.handle(screens()) && volume.isSilent }
        automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)

        waitUntil("the sound is back") { !handler.handle(screens()) }
        assertFalse(volume.isSilent)
    }

    @Test
    fun answersOnlyInsideTheBar() {
        startPlayer(pictureInPicture = false)
        val screen = screens().single()

        assertEquals("Video paused. Continue watching?", screen.textOf(PausePrompt.MESSAGE))
        assertFalse("Not clickable, so nothing may happen", screen.press("message"))
        assertTrue(screen.press(PausePrompt.CONFIRM_BUTTON))
        waitUntil("the bar is gone") { screen.textOf(PausePrompt.MESSAGE) == null }
        assertEquals("The player is still open", "Sponsored", screen.textOf("ad_progress_text"))
    }

    @Test
    fun closesOnlyThePanelOfAnAd() {
        startPlayer(pictureInPicture = false)
        val screen = screens().single()

        assertFalse("Another panel", screen.pressInside(AdPanel.HEADER, setOf("Close", "Name of the advertiser")))
        assertTrue(screen.pressInside(AdPanel.HEADER, AdPanel.closeLabels))
        waitUntil("the panel is closed") { screen.textOf(AdPanel.HEADER) == null }
        assertEquals("The player is still open", "Sponsored", screen.textOf("ad_progress_text"))
    }

    @Test
    fun ignoresHiddenAndUnknownViews() {
        startPlayer(pictureInPicture = false)
        val screen = screens().single()

        assertNull("Not visible yet", screen.textOf("skip_ad_button"))
        assertNull(screen.textOf("no_such_view"))
        assertFalse(screen.press("no_such_view"))
        waitUntil("the button appears") { screen.textOf("skip_ad_button") != null }
        assertEquals("", screen.textOf("skip_ad_button"))
    }

    private fun startPlayer(pictureInPicture: Boolean) {
        instrumentation.context.startActivity(
            Intent(instrumentation.context, FakePlayerActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(FakePlayerActivity.PICTURE_IN_PICTURE, pictureInPicture)
        )
        waitUntil("the player is open") {
            playerWindow()?.isInPictureInPictureMode == pictureInPicture &&
                screens().singleOrNull()?.textOf("ad_progress_text") != null
        }
    }

    private fun playerWindow(): AccessibilityWindowInfo? =
        automation.windows.find {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName == testPackage
        }

    private fun screens(): List<AppScreen> =
        listOfNotNull(playerWindow()?.root?.let { WindowScreen(TargetApp.YOUTUBE, it) })

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (!condition()) {
            if (SystemClock.uptimeMillis() > deadline) fail("Timed out waiting until $what")
            SystemClock.sleep(100)
        }
    }
}
