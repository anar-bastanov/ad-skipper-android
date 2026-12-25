package com.anarbastanov.adskipper

/** The media volume of the device. */
interface MediaVolume {
    /** Whether nothing can be heard, because the volume is either muted or zero. */
    val isSilent: Boolean
    val isMuted: Boolean
    fun mute()
    fun unmute()
}

/**
 * Silences the media volume during ads, and only ever undoes its own silence.
 *
 * Android has no way to mute a single app, and keeps the volume muted even after the app that muted
 * it is gone. The fact that it was us is therefore saved before muting, so that [restore] can clean
 * up if the process dies in the middle of an ad.
 */
class AdMuter(
    private val volume: MediaVolume,
    private val isMutedByUs: () -> Boolean,
    private val setMutedByUs: (Boolean) -> Unit,
) {
    private var handledThisAd = false

    /** Whether the silence is ours. Stays true after [unmute] if Android refused it. */
    val isMuting: Boolean get() = isMutedByUs()

    fun mute() {
        // Muting only once, not on every call, leaves the user in charge if they turn the sound back on.
        if (handledThisAd) {
            if (isMutedByUs() && !volume.isSilent) setMutedByUs(false)
            return
        }
        handledThisAd = true

        if (volume.isSilent) return
        setMutedByUs(true)
        volume.mute()
    }

    fun unmute() {
        handledThisAd = false
        restore()
    }

    fun restore() {
        if (!isMutedByUs()) return
        if (volume.isMuted) volume.unmute()

        // Android 17 ignores the call while the device sleeps. The next call then has to try again.
        if (!volume.isMuted) setMutedByUs(false)
    }
}
