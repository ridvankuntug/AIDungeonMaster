package com.example.ui.components

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Lightweight, zero-asset sound effects for dice rolls using Android's ToneGenerator.
 * All calls are safely guarded so devices or emulators without audio output never crash.
 */
class DiceSoundPlayer {
    private var toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 40)
    }.getOrNull()

    fun playRollTick() {
        runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 35)
        }
    }

    fun playOutcome(isCriticalSuccess: Boolean, isCriticalFailure: Boolean, isSuccess: Boolean?) {
        runCatching {
            val tone = when {
                isCriticalSuccess -> ToneGenerator.TONE_PROP_ACK
                isCriticalFailure -> ToneGenerator.TONE_SUP_ERROR
                isSuccess == true -> ToneGenerator.TONE_PROP_BEEP2
                isSuccess == false -> ToneGenerator.TONE_PROP_NACK
                else -> ToneGenerator.TONE_PROP_BEEP
            }
            toneGenerator?.startTone(tone, if (isCriticalSuccess || isCriticalFailure) 220 else 120)
        }
    }

    fun release() {
        runCatching {
            toneGenerator?.release()
        }
        toneGenerator = null
    }
}
