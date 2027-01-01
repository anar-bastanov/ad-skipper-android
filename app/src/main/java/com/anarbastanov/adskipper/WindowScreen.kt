package com.anarbastanov.adskipper

import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/** In a picture-in-picture window, views can be read but not pressed, because Android forbids it. */
class WindowScreen(
    override val app: TargetApp,
    private val window: AccessibilityWindowInfo,
    private val root: AccessibilityNodeInfo,
) : AppScreen {

    override val isFocused: Boolean
        get() = window.isFocused

    override val isInPictureInPicture: Boolean
        get() = window.isInPictureInPictureMode

    override fun textOf(name: String): String? =
        find(name).firstOrNull()?.let { it.text?.toString().orEmpty() }

    override fun textsOf(name: String): List<String> =
        find(name).map { it.text?.toString().orEmpty() }

    override fun press(name: String): Boolean = find(name).any(::click)

    override fun pressInside(name: String, labels: Set<String>): Boolean = find(name)
        .flatMap(::withDescendants)
        .filter { it.isVisibleToUser && matchesAny(it.contentDescription, labels) }
        .any(::click)

    override fun pressItem(name: String, labels: Set<String>): Boolean = find(name)
        .filter { matchesAny(it.text, labels) }
        .mapNotNull { text ->
            generateSequence(text) { it.parent }.take(MAX_ANCESTOR_DEPTH).find { it.isClickable }
        }
        .any(::click)

    private fun find(name: String): List<AccessibilityNodeInfo> = name.split('/')
        .fold(listOf(root)) { parents, id -> parents.flatMap { findInside(it, id) } }
        .filter { it.isVisibleToUser }

    private fun findInside(parent: AccessibilityNodeInfo, id: String) =
        parent.findAccessibilityNodeInfosByViewId("${root.packageName}:id/$id").orEmpty()

    private fun withDescendants(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> =
        listOf(node) + children(node).flatMap(::withDescendants)

    private fun children(node: AccessibilityNodeInfo) =
        (0 until node.childCount).mapNotNull(node::getChild)

    private fun matchesAny(value: CharSequence?, labels: Set<String>): Boolean {
        val text = value?.toString()?.trim()?.takeIf(String::isNotEmpty) ?: return false
        return labels.any { it.equals(text, ignoreCase = true) }
    }

    private fun click(node: AccessibilityNodeInfo) = node.isClickable && node.isEnabled &&
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)

    private companion object {
        const val MAX_ANCESTOR_DEPTH = 5
    }
}
