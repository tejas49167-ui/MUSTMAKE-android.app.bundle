package com.mustmake.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.mustmake.app.R

/**
 * Plays the bundled MUSTMAKE audio cues (nice_rep, finishsession, discardsession) completely offline.
 */
class SoundCuePlayer(context: Context) {
    private val soundPool: SoundPool
    private val niceRepId: Int
    private val finishSessionId: Int
    private val discardSessionId: Int

    @Volatile
    private var released = false

    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(attributes)
            .build()
        niceRepId = soundPool.load(context, R.raw.nice_rep, 1)
        finishSessionId = soundPool.load(context, R.raw.finishsession, 1)
        discardSessionId = soundPool.load(context, R.raw.discardsession, 1)
    }

    fun playRepSound() {
        play(niceRepId)
    }

    fun playFinishSound() {
        play(finishSessionId)
    }

    fun playDiscardSound() {
        play(discardSessionId)
    }

    private fun play(soundId: Int) {
        if (released || soundId == 0) return
        soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
    }

    fun release() {
        if (released) return
        released = true
        soundPool.release()
    }
}
