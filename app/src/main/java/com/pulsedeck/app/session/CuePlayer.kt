package com.pulsedeck.app.session

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.pulsedeck.app.data.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Beeps, haptics and spoken phase names. Everything is a no-op when the user turned that cue off. */
@Singleton
class CuePlayer @Inject constructor(@ApplicationContext private val context: Context) {

    private var tones: ToneGenerator? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    @Volatile private var duck = false

    private val audioManager: AudioManager by lazy { context.getSystemService(AudioManager::class.java) }

    // Transient "may duck" focus: other players lower their volume instead of pausing.
    private val duckRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(SPEECH_ATTRIBUTES)
            .build()
    }

    private val vibrator: Vibrator? by lazy {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
    }

    fun prepare(settings: UserSettings) {
        duck = settings.duckMusic
        // STREAM_MUSIC so cues mix with the user's music instead of pausing it.
        if (settings.sound && tones == null) tones = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 90) }.getOrNull()
        if (settings.voice && tts == null) {
            tts = TextToSpeech(context) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    tts?.language = Locale.getDefault()
                    tts?.setAudioAttributes(SPEECH_ATTRIBUTES)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit
                        override fun onDone(utteranceId: String?) = releaseDuck()
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) = releaseDuck()
                        override fun onStop(utteranceId: String?, interrupted: Boolean) = releaseDuck()
                    })
                }
            }
        }
    }

    fun countdown(settings: UserSettings, secondsLeft: Int) {
        if (settings.sound) tones?.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        if (settings.vibration) vibrate(40)
        if (settings.voice && !settings.sound) speak(secondsLeft.toString())
    }

    fun phaseStart(settings: UserSettings, label: String) {
        duck = settings.duckMusic
        if (settings.sound) tones?.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
        if (settings.vibration) vibrate(longArrayOf(0, 180, 90, 180))
        if (settings.voice) speak(label)
    }

    fun announce(settings: UserSettings, text: String) {
        duck = settings.duckMusic
        if (settings.voice) speak(text)
        if (settings.vibration) vibrate(longArrayOf(0, 300, 120, 300, 120, 300))
    }

    fun release() {
        releaseDuck()
        tones?.release()
        tones = null
        tts?.shutdown()
        tts = null
        ttsReady = false
    }

    private fun speak(text: String) {
        if (!ttsReady) return
        if (duck) audioManager.requestAudioFocus(duckRequest)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
    }

    private fun releaseDuck() {
        audioManager.abandonAudioFocusRequest(duckRequest)
    }

    private companion object {
        val SPEECH_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    private fun vibrate(ms: Long) {
        vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun vibrate(pattern: LongArray) {
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }
}
