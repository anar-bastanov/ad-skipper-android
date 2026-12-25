package com.anarbastanov.adskipper

import android.view.accessibility.AccessibilityNodeInfo

/**
 * An [AppScreen] on top of a real window, given by its [root] node.
 *
 * In picture-in-picture the views can be seen but not pressed: Android reports nothing inside such a
 * window as clickable, and sends all actions to its own controls instead. Ads are only muted there.
 */
class WindowScreen(
    override val app: TargetApp,
    private val root: AccessibilityNodeInfo,
) : AppScreen {

    override fun textOf(name: String) = find(name).firstOrNull()?.let { it.text?.toString().orEmpty() }

    override fun press(name: String) = find(name).any(::pressNode)

    override fun pressInside(name: String, labels: Set<String>) =
        find(name).flatMap(::withDescendants).any {
            it.isVisibleToUser && it.contentDescription?.toString() in labels && pressNode(it)
        }

    private fun pressNode(node: AccessibilityNodeInfo) =
        node.isClickable && node.isEnabled && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)

    private fun withDescendants(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> =
        listOf(node) + (0 until node.childCount).mapNotNull(node::getChild).flatMap(::withDescendants)

    private fun find(name: String): List<AccessibilityNodeInfo> =
        name.split('/')
            .fold(listOf(root)) { parents, id ->
                parents.flatMap { it.findAccessibilityNodeInfosByViewId("${root.packageName}:id/$id").orEmpty() }
            }
            .filter { it.isVisibleToUser }
}
