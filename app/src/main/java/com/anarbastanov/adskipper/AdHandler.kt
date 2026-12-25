package com.anarbastanov.adskipper

/** One window of a [TargetApp], reduced to the few things that are done with it. */
interface AppScreen {
    val app: TargetApp

    /** The text of the visible view called [name], empty if it has none, or null if there is no such view. */
    fun textOf(name: String): String?

    /** Presses the visible view called [name]. Returns false if there is none or it did not react. */
    fun press(name: String): Boolean
}

/** Decides what to do about the ads on screen. Knows nothing about Android, so it can be tested alone. */
class AdHandler {

    /**
     * Acts on everything that [screens] show right now.
     *
     * Returns true while a skip button is left to wait for. The caller must then call this again
     * soon, even if the apps report no change.
     */
    fun handle(screens: List<AppScreen>): Boolean {
        val skippable = screens.any { it.showsAny(it.app.skipButtons) }

        screens.forEach { it.pressAny(it.app.skipButtons) }
        return skippable
    }

    private fun AppScreen.showsAny(names: List<String>) = names.any { textOf(it) != null }

    private fun AppScreen.pressAny(names: List<String>) = names.any(::press)
}
