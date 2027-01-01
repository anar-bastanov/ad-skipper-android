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
 * Runs [AdHandler] on the windows of every [TargetApp].
 *
 * Android identifies an enabled service by its class name. Renaming this class would turn it off
 * for everyone who updates.
 */
class ClickerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val scanTask = Runnable(::scan)
    private var nextScanAt = NOT_SCHEDULED
    private var lastScanAt = 0L

    private lateinit var settings: AppSettings
    private lateinit var muter: AdMuter
    private lateinit var targetStrings: TargetAppStrings
    private lateinit var adHandler: AdHandler

    override fun onCreate() {
        super.onCreate()

        settings = AppSettings(this)
        muter = AdMuter(
            volume = SystemMediaVolume(getSystemService(AudioManager::class.java)),
            isMutedByUs = settings::mutedByUs,
            setMutedByUs = { settings.mutedByUs = it },
        )
        targetStrings = TargetAppStrings(this)
        adHandler = AdHandler(
            isEnabled = settings::get,
            muter = muter,
            count = settings::count,
            now = SystemClock::uptimeMillis,
            isPictureInPictureOpen = { windows.any { it.isInPictureInPictureMode } },
            adCardLabels = targetStrings::adCardLabels,
        )
    }

    override fun onServiceConnected() {
        muter.restore()
        settings.observe { scheduleScan(delay = 0) }
        scheduleScan(delay = 0)

        instance = this
        running.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) = scheduleScan(EVENT_DELAY_MS)

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        settings.observe(null)
        handler.removeCallbacks(scanTask)
        muter.restore()

        instance = null
        running.value = false
        return super.onUnbind(intent)
    }

    private fun scheduleScan(delay: Long) {
        val earliest = lastScanAt + MIN_SCAN_INTERVAL_MS
        val scanAt = maxOf(SystemClock.uptimeMillis() + delay, earliest)
        if (scanAt >= nextScanAt) return

        handler.removeCallbacks(scanTask)
        handler.postAtTime(scanTask, scanAt)
        nextScanAt = scanAt
    }

    private fun scan() {
        nextScanAt = NOT_SCHEDULED
        lastScanAt = SystemClock.uptimeMillis()

        adHandler.handle(::visibleScreens)?.let(::scheduleScan)
    }

    private fun visibleScreens(): List<AppScreen> {
        val apps = TargetApp.entries.filter { settings[it.option] }

        return windows
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { window ->
                val root = window.root ?: return@mapNotNull null
                apps.find { it.packageName.contentEquals(root.packageName) }
                    ?.let { app -> WindowScreen(app, window, root) }
            }
    }

    companion object {
        private const val NOT_SCHEDULED = Long.MAX_VALUE
        private const val EVENT_DELAY_MS = 50L
        private const val MIN_SCAN_INTERVAL_MS = 250L

        private var instance: ClickerAccessibilityService? = null
        private val running = MutableLiveData(false)

        val isRunning: LiveData<Boolean> = running

        /** Turns the service off in the system settings, where only the user can turn it back on. */
        fun turnOff() = instance?.disableSelf()
    }
}
