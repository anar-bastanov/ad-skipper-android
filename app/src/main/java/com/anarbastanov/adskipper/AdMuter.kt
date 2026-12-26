package com.anarbastanov.adskipper

interface MediaVolume {
    val isMuted: Boolean

    /** Whether nothing can be heard, be it muted or turned down to zero. */
    val isSilent: Boolean

    fun mute()

    fun unmute()
}

/**
 * Mutes ads without ever undoing a mute that the user set.
 *
 * A mute outlives the process that set it, so [isMutedByUs] has to be stored persistently.
 */
class AdMuter(
    private val volume: MediaVolume,
    private val isMutedByUs: () -> Boolean,
    private val setMutedByUs: (Boolean) -> Unit,
) {
    private var adHandled = false

    val isMuting: Boolean
        get() = isMutedByUs()

    /** Mutes the current ad, unless the user has turned its sound back on. */
    fun mute() {
        if (adHandled) {
            if (isMutedByUs() && !volume.isSilent) setMutedByUs(false)
            return
        }

        adHandled = true
        if (!volume.isSilent) {
            setMutedByUs(true)
            volume.mute()
        }
    }

    /** Ends the current ad and turns the sound back on. */
    fun unmute() {
        adHandled = false
        restore()
    }

    /** Turns the sound back on if it is still off because of an ad. */
    fun restore() {
        if (!isMutedByUs()) return

        // Android 17 ignores this while the device sleeps, in which case it has to be repeated.
        if (volume.isMuted) volume.unmute()
        if (!volume.isMuted) setMutedByUs(false)
    }
}
