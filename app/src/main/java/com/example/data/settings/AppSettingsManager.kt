package com.example.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.model.AmbientSoundscape
import com.example.domain.model.ReadingFontStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ReaderAndAudioSettings(
    val autoReadGmMessages: Boolean = false,
    val ttsSpeechRate: Float = 1.0f,
    val ttsVoiceName: String = "",
    val readingFontScale: Float = 1.0f,
    val readingFontStyle: ReadingFontStyle = ReadingFontStyle.SERIF_BOOK,
    val diceHapticsEnabled: Boolean = true,
    val diceSoundEnabled: Boolean = true,
    val ambientSoundscape: AmbientSoundscape = AmbientSoundscape.OFF,
    val ambientVolume: Float = 0.25f
)

class AppSettingsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _isTestModeEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_TEST_MODE_ENABLED, false)
    )
    val isTestModeEnabled: StateFlow<Boolean> = _isTestModeEnabled.asStateFlow()

    private val _readerAndAudioSettings = MutableStateFlow(loadReaderAndAudio())
    val readerAndAudioSettings: StateFlow<ReaderAndAudioSettings> = _readerAndAudioSettings.asStateFlow()

    private fun loadReaderAndAudio(): ReaderAndAudioSettings = ReaderAndAudioSettings(
        autoReadGmMessages = prefs.getBoolean(KEY_AUTO_READ_GM, false),
        ttsSpeechRate = prefs.getFloat(KEY_TTS_SPEECH_RATE, 1.0f).coerceIn(0.75f, 1.5f),
        ttsVoiceName = prefs.getString(KEY_TTS_VOICE_NAME, "").orEmpty(),
        readingFontScale = prefs.getFloat(KEY_READING_FONT_SCALE, 1.0f).coerceIn(0.85f, 1.35f),
        readingFontStyle = ReadingFontStyle.fromName(prefs.getString(KEY_READING_FONT_STYLE, ReadingFontStyle.SERIF_BOOK.name)),
        diceHapticsEnabled = prefs.getBoolean(KEY_DICE_HAPTICS, true),
        diceSoundEnabled = prefs.getBoolean(KEY_DICE_SOUND, true),
        ambientSoundscape = AmbientSoundscape.fromName(prefs.getString(KEY_AMBIENT_SOUNDSCAPE, AmbientSoundscape.OFF.name)),
        ambientVolume = prefs.getFloat(KEY_AMBIENT_VOLUME, 0.25f).coerceIn(0f, 1f)
    )

    fun setTestModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TEST_MODE_ENABLED, enabled).apply()
        _isTestModeEnabled.value = enabled
    }

    fun setAutoReadGmMessages(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_READ_GM, enabled).apply()
        _readerAndAudioSettings.value = _readerAndAudioSettings.value.copy(autoReadGmMessages = enabled)
    }

    fun setTtsSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.75f, 1.5f)
        prefs.edit().putFloat(KEY_TTS_SPEECH_RATE, clamped).apply()
        _readerAndAudioSettings.value = _readerAndAudioSettings.value.copy(ttsSpeechRate = clamped)
    }

    fun setTtsVoiceName(voiceName: String) {
        prefs.edit().putString(KEY_TTS_VOICE_NAME, voiceName).apply()
        _readerAndAudioSettings.value = _readerAndAudioSettings.value.copy(ttsVoiceName = voiceName)
    }

    fun setReadingFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.35f)
        prefs.edit().putFloat(KEY_READING_FONT_SCALE, clamped).apply()
        _readerAndAudioSettings.value = _readerAndAudioSettings.value.copy(readingFontScale = clamped)
    }

    fun setReadingFontStyle(style: ReadingFontStyle) {
        prefs.edit().putString(KEY_READING_FONT_STYLE, style.name).apply()
        _readerAndAudioSettings.value = _readerAndAudioSettings.value.copy(readingFontStyle = style)
    }

    fun setDiceHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DICE_HAPTICS, enabled).apply()
        _readerAndAudioSettings.value = _readerAndAudioSettings.value.copy(diceHapticsEnabled = enabled)
    }

    fun setDiceSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DICE_SOUND, enabled).apply()
        _readerAndAudioSettings.value = _readerAndAudioSettings.value.copy(diceSoundEnabled = enabled)
    }

    fun setAmbientSoundscape(soundscape: AmbientSoundscape) {
        prefs.edit().putString(KEY_AMBIENT_SOUNDSCAPE, soundscape.name).apply()
        _readerAndAudioSettings.value = _readerAndAudioSettings.value.copy(ambientSoundscape = soundscape)
    }

    fun setAmbientVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        prefs.edit().putFloat(KEY_AMBIENT_VOLUME, clamped).apply()
        _readerAndAudioSettings.value = _readerAndAudioSettings.value.copy(ambientVolume = clamped)
    }

    private companion object {
        const val PREFS_NAME = "kadim_zar_settings"
        const val KEY_TEST_MODE_ENABLED = "test_mode_enabled"
        const val KEY_AUTO_READ_GM = "auto_read_gm"
        const val KEY_TTS_SPEECH_RATE = "tts_speech_rate"
        const val KEY_TTS_VOICE_NAME = "tts_voice_name"
        const val KEY_READING_FONT_SCALE = "reading_font_scale"
        const val KEY_READING_FONT_STYLE = "reading_font_style"
        const val KEY_DICE_HAPTICS = "dice_haptics_enabled"
        const val KEY_DICE_SOUND = "dice_sound_enabled"
        const val KEY_AMBIENT_SOUNDSCAPE = "ambient_soundscape"
        const val KEY_AMBIENT_VOLUME = "ambient_volume"
    }
}
