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
import android.speech.tts.Voice
import com.pulsedeck.app.data.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred

/** Beeps, haptics and spoken phase names. Everything is a no-op when the user turned that cue off. */
@Singleton
class CuePlayer @Inject constructor(@ApplicationContext private val context: Context) {

    private var tones: ToneGenerator? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    @Volatile private var duck = false
    @Volatile private var voiceSettings = UserSettings()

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

    /** True between a workout's prepare() and release(); the settings preview must not shut TTS down then. */
    @Volatile private var sessionActive = false
    private var ttsInit: CompletableDeferred<Boolean>? = null
    private var appliedVoice: String? = null

    fun prepare(settings: UserSettings) {
        sessionActive = true
        duck = settings.duckMusic
        // STREAM_MUSIC so cues mix with the user's music instead of pausing it.
        if (settings.sound && tones == null) tones = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 90) }.getOrNull()
        if (settings.voice) ensureTts()
        voiceSettings = settings
    }

    /** Starts the TTS engine once; the deferred completes with whether it is usable. */
    private fun ensureTts(): CompletableDeferred<Boolean> {
        ttsInit?.let { return it }
        val ready = CompletableDeferred<Boolean>()
        ttsInit = ready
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
            ready.complete(ttsReady)
        }
        return ready
    }

    /** Voices installed for the phone's language, labelled for people rather than engines. */
    suspend fun voices(): List<VoiceOption> {
        if (!ensureTts().await()) return emptyList()
        val language = Locale.getDefault().language
        val installed = runCatching { tts?.voices.orEmpty() }.getOrDefault(emptySet())
            .filter { it.locale.language == language }
            .filterNot { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty() }
            .map { VoiceInfo(it.name, it.locale.displayCountry, it.isNetworkConnectionRequired, it.quality >= Voice.QUALITY_HIGH) }
        return VoiceLabels.label(installed)
    }

    /** Speaks a short sample with the given settings, so the user hears a choice before a workout. */
    suspend fun preview(settings: UserSettings, text: String = "Work. Three, two, one. Rest.") {
        if (!ensureTts().await()) return
        voiceSettings = settings
        speak(text)
    }

    /** Frees the engine after a settings preview, unless a workout is using it. */
    fun releasePreview() {
        if (sessionActive) return
        tts?.stop()
        shutdownTts()
    }

    fun countdown(settings: UserSettings, secondsLeft: Int) {
        voiceSettings = settings
        if (settings.sound) tones?.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        if (settings.vibration) vibrate(40)
        if (settings.voice && !settings.sound) speak(secondsLeft.toString())
    }

    fun phaseStart(settings: UserSettings, label: String) {
        voiceSettings = settings
        duck = settings.duckMusic
        if (settings.sound) tones?.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
        if (settings.vibration) vibrate(longArrayOf(0, 180, 90, 180))
        if (settings.voice) speak(label)
    }

    fun announce(settings: UserSettings, text: String) {
        voiceSettings = settings
        duck = settings.duckMusic
        if (settings.voice) speak(text)
        if (settings.vibration) vibrate(longArrayOf(0, 300, 120, 300, 120, 300))
    }

    fun release() {
        sessionActive = false
        releaseDuck()
        tones?.release()
        tones = null
        shutdownTts()
    }

    private fun shutdownTts() {
        tts?.shutdown()
        tts = null
        ttsReady = false
        ttsInit = null
        appliedVoice = null
    }

    private fun speak(text: String) {
        if (!ttsReady) return
        applyVoice(voiceSettings)
        if (duck) audioManager.requestAudioFocus(duckRequest)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
    }

    // Re-applied before each line so a change in Settings takes effect without restarting the engine.
    private fun applyVoice(settings: UserSettings) {
        val engine = tts ?: return
        if (appliedVoice != settings.voiceName) {
            val chosen = settings.voiceName.takeIf { it.isNotBlank() }
                ?.let { name -> runCatching { engine.voices }.getOrNull()?.firstOrNull { it.name == name } }
            if (chosen != null) engine.voice = chosen else engine.language = Locale.getDefault()
            appliedVoice = settings.voiceName
        }
        engine.setSpeechRate(settings.voiceSpeed.rate)
        engine.setPitch(settings.voicePitch.pitch)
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
