package com.anarbastanov.adskipper

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdMuterTest {

    private val volume = FakeVolume()
    private var mutedByUs = false
    private val muter = newMuter()

    private fun newMuter() = AdMuter(volume, { mutedByUs }, { mutedByUs = it })

    @Test
    fun `mutes and unmutes`() {
        muter.mute()
        assertTrue(volume.isSilent)

        muter.unmute()
        assertFalse(volume.isSilent)
        assertFalse(mutedByUs)
    }

    @Test
    fun `never unmutes what the user muted`() {
        volume.isMuted = true
        muter.mute()
        muter.unmute()

        assertTrue(volume.isSilent)
    }

    @Test
    fun `does not mute again after the user turns the sound on`() {
        muter.mute()
        volume.isMuted = false
        muter.mute()

        assertFalse(volume.isSilent)
    }

    @Test
    fun `keeps a mute that the user set after an override`() {
        muter.mute()
        volume.isMuted = false
        muter.mute()
        volume.isMuted = true
        muter.mute()
        muter.unmute()

        assertTrue(volume.isSilent)
    }

    @Test
    fun `mutes the next ad after an override`() {
        muter.mute()
        volume.isMuted = false
        muter.unmute()
        muter.mute()

        assertTrue(volume.isSilent)
    }

    @Test
    fun `restores the sound after the process died during an ad`() {
        muter.mute()
        newMuter().restore()

        assertFalse(volume.isSilent)
    }

    @Test
    fun `tries again if Android refuses to turn the sound on`() {
        muter.mute()
        volume.refusesToUnmute = true
        muter.unmute()
        assertTrue(muter.isMuting)

        volume.refusesToUnmute = false
        muter.unmute()
        assertFalse(muter.isMuting)
        assertFalse(volume.isSilent)
    }

    @Test
    fun `leaves the volume at zero if the user turned it down during an ad`() {
        muter.mute()
        volume.level = 0
        muter.unmute()

        assertFalse(muter.isMuting)
        assertTrue(volume.isSilent)
    }

    @Test
    fun `remembers the mute before it happens`() {
        val crashing = object : MediaVolume {
            override val isSilent = false
            override val isMuted = false

            override fun mute() = assertTrue(mutedByUs)

            override fun unmute() = Unit
        }
        AdMuter(crashing, { mutedByUs }, { mutedByUs = it }).mute()
    }
}

class FakeVolume : MediaVolume {
    var level = 5
    var refusesToUnmute = false

    override var isMuted = false
    override val isSilent get() = isMuted || level == 0

    override fun mute() {
        isMuted = true
    }

    override fun unmute() {
        if (!refusesToUnmute) isMuted = false
    }
}
