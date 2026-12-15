package com.example.escanerpos.device

import android.media.AudioManager
import android.media.ToneGenerator

/** Pitido corto al escanear: uno si salió bien, otro si no. */
class Beeper {
    private val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
    fun ok() = tone.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
    fun error() = tone.startTone(ToneGenerator.TONE_PROP_NACK, 150)
}
