package com.anarbastanov.adskipper

import android.media.AudioManager

class SystemMediaVolume(private val audio: AudioManager) : MediaVolume {

    override val isMuted: Boolean
        get() = audio.isStreamMute(AudioManager.STREAM_MUSIC)

    override val isSilent: Boolean
        get() = isMuted || audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0

    override fun mute() = adjust(AudioManager.ADJUST_MUTE)

    override fun unmute() = adjust(AudioManager.ADJUST_UNMUTE)

    private fun adjust(direction: Int) =
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
}
