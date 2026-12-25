package com.anarbastanov.adskipper

import android.view.accessibility.AccessibilityNodeInfo

/**
 * An [AppScreen] on top of a real window, given by its [root] node.
 *
 * In picture-in-picture the views can be seen but not pressed: Android reports nothing inside such a
 * window as clickable, and sends all actions to its own controls instead. Ads cannot be skipped there.
 */
class WindowScreen(
    override val app: TargetApp,
    private val root: AccessibilityNodeInfo,
) : AppScreen {

    override fun textOf(name: String) = find(name).firstOrNull()?.let { it.text?.toString().orEmpty() }

    override fun press(name: String) = find(name).any {
        it.isClickable && it.isEnabled && it.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun find(name: String): List<AccessibilityNodeInfo> =
        root.findAccessibilityNodeInfosByViewId("${root.packageName}:id/$name").orEmpty()
            .filter { it.isVisibleToUser }
}
