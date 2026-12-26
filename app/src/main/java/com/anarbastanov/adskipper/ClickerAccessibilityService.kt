package com.anarbastanov.adskipper

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

/**
 * Watches the apps in [TargetApp] and lets [AdHandler] act on what they show.
 *
 * Android remembers an enabled service by its class name. Renaming this class would silently turn
 * the service off for everyone who updates.
 */
class ClickerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val scanTask = Runnable { scan() }
    private var nextScanAt = NOT_SCHEDULED
    private var lastScanAt = 0L

    private lateinit var settings: AppSettings
    private lateinit var muter: AdMuter
    private lateinit var adHandler: AdHandler

    override fun onCreate() {
        super.onCreate()

        settings = AppSettings(this)
        muter = AdMuter(
            volume = SystemMediaVolume(getSystemService(AudioManager::class.java)),
            isMutedByUs = settings::mutedByUs,
            setMutedByUs = { settings.mutedByUs = it },
        )
        adHandler = AdHandler(
            isEnabled = settings::get,
            muter = muter,
            count = settings::count,
            now = SystemClock::uptimeMillis,
            isPictureInPictureOpen = { windows.any { it.isInPictureInPictureMode } },
        )
    }

    override fun onServiceConnected() {
        // The previous process may have died in the middle of an ad.
        muter.restore()

        settings.observe { scheduleScan(0) }
        scheduleScan(0)

        instance = this
        running.value = true
    }

    /** The kind of change tells nothing: Android merges events, and what appeared can get lost in that. */
    override fun onAccessibilityEvent(event: AccessibilityEvent) = scheduleScan(EVENT_DELAY_MS)

    /** Scans after [delay], or sooner if a scan is already due. Never drops the last of many events. */
    private fun scheduleScan(delay: Long) {
        val at = maxOf(SystemClock.uptimeMillis() + delay, lastScanAt + MIN_SCAN_INTERVAL_MS)
        if (at >= nextScanAt) return

        handler.removeCallbacks(scanTask)
        handler.postAtTime(scanTask, at)
        nextScanAt = at
    }

    private fun scan() {
        nextScanAt = NOT_SCHEDULED
        lastScanAt = SystemClock.uptimeMillis()

        adHandler.handle(::visibleScreens)?.let(::scheduleScan)
    }

    /** All windows of the enabled apps, including split screen, dialogs and picture-in-picture. */
    private fun visibleScreens(): List<AppScreen> {
        val apps = TargetApp.entries.filter { settings[it.option] }
        return windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }.mapNotNull { window ->
            val root = window.root ?: return@mapNotNull null
            val app = apps.find { it.packageName.contentEquals(root.packageName) }
            app?.let { WindowScreen(it, window, root) }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        settings.observe(null)
        handler.removeCallbacks(scanTask)
        muter.restore()
        instance = null
        running.value = false
        return super.onUnbind(intent)
    }

    companion object {
        private const val NOT_SCHEDULED = Long.MAX_VALUE
        private const val EVENT_DELAY_MS = 50L
        private const val MIN_SCAN_INTERVAL_MS = 250L

        private var instance: ClickerAccessibilityService? = null
        private val running = MutableLiveData(false)

        /** Whether Android is running the service right now. It shares its process with the UI. */
        val isRunning: LiveData<Boolean> = running

        /** Turns the service off in the system settings too. Only the user can turn it back on. */
        fun turnOff() = instance?.disableSelf()
    }
}
