package com.example.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.example.data.ai.AiModelOption
import com.example.data.ai.AiProviderConfigState
import com.example.data.ai.AiProviderType
import com.example.domain.model.AmbientSoundscape
import com.example.domain.model.ReadingFontStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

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

class AppSettingsManager(
    context: Context,
    private val secretsStore: ByokSecretsStore = AndroidKeyStoreByokSecretsStore(context.applicationContext)
) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _isTestModeEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_TEST_MODE_ENABLED, false)
    )
    val isTestModeEnabled: StateFlow<Boolean> = _isTestModeEnabled.asStateFlow()

    private val _readerAndAudioSettings = MutableStateFlow(loadReaderAndAudio())
    val readerAndAudioSettings: StateFlow<ReaderAndAudioSettings> = _readerAndAudioSettings.asStateFlow()

    private val _aiProviderConfig = MutableStateFlow(loadAiProviderConfig())
    val aiProviderConfig: StateFlow<AiProviderConfigState> = _aiProviderConfig.asStateFlow()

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

    private fun loadAiProviderConfig(): AiProviderConfigState {
        val activeProvider = AiProviderType.fromName(prefs.getString(KEY_AI_ACTIVE_PROVIDER, AiProviderType.GEMINI.name))
        val compatibleBaseUrl = prefs.getString(
            KEY_AI_COMPATIBLE_BASE_URL,
            AiProviderType.OPENAI_COMPATIBLE.defaultBaseUrl
        ).orEmpty().ifBlank { AiProviderType.OPENAI_COMPATIBLE.defaultBaseUrl }

        val selectedMap = mutableMapOf<AiProviderType, String>()
        val fallbackMap = mutableMapOf<AiProviderType, String>()
        val fetchedMap = mutableMapOf<AiProviderType, List<AiModelOption>>()
        val masksMap = mutableMapOf<AiProviderType, String>()
        val testedMap = mutableMapOf<AiProviderType, String>()

        AiProviderType.entries.forEach { provider ->
            val selected = prefs.getString(selectedModelPrefKey(provider), "").orEmpty().trim()
            if (selected.isNotBlank()) selectedMap[provider] = selected

            val fallback = prefs.getString(fallbackModelPrefKey(provider), "").orEmpty().trim()
            if (fallback.isNotBlank()) fallbackMap[provider] = fallback

            val fetchedJson = prefs.getString(fetchedModelsPrefKey(provider), "").orEmpty()
            val fetched = decodeModelsJson(fetchedJson)
            if (fetched.isNotEmpty()) fetchedMap[provider] = fetched

            val mask = runCatching { secretsStore.maskedApiKey(provider) }.getOrDefault("")
            if (mask.isNotBlank()) masksMap[provider] = mask

            val testedStatus = prefs.getString(testedStatusPrefKey(provider), "").orEmpty().trim()
            if (testedStatus.isNotBlank()) testedMap[provider] = testedStatus
        }

        return AiProviderConfigState(
            activeProvider = activeProvider,
            compatibleBaseUrl = compatibleBaseUrl,
            selectedModelByProvider = selectedMap,
            fallbackModelByProvider = fallbackMap,
            fetchedModelsByProvider = fetchedMap,
            configuredKeyMaskByProvider = masksMap,
            lastTestedStatusByProvider = testedMap
        )
    }

    fun setActiveAiProvider(provider: AiProviderType) {
        prefs.edit().putString(KEY_AI_ACTIVE_PROVIDER, provider.name).apply()
        _aiProviderConfig.value = _aiProviderConfig.value.copy(activeProvider = provider)
    }

    fun setCompatibleBaseUrl(url: String) {
        val trimmed = url.trim()
        prefs.edit().putString(KEY_AI_COMPATIBLE_BASE_URL, trimmed).apply()
        _aiProviderConfig.value = _aiProviderConfig.value.copy(compatibleBaseUrl = trimmed)
    }

    fun getApiKey(provider: AiProviderType): String =
        runCatching { secretsStore.getApiKey(provider) }.getOrDefault("")

    fun setApiKey(provider: AiProviderType, apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isBlank()) {
            clearApiKey(provider)
            return
        }
        secretsStore.setApiKey(provider, clean)
        val mask = secretsStore.maskedApiKey(provider)
        val updatedMasks = _aiProviderConfig.value.configuredKeyMaskByProvider.toMutableMap()
        if (mask.isNotBlank()) updatedMasks[provider] = mask else updatedMasks.remove(provider)
        _aiProviderConfig.value = _aiProviderConfig.value.copy(configuredKeyMaskByProvider = updatedMasks)
    }

    fun clearApiKey(provider: AiProviderType) {
        secretsStore.clearApiKey(provider)
        val updatedMasks = _aiProviderConfig.value.configuredKeyMaskByProvider.toMutableMap()
        updatedMasks.remove(provider)
        val updatedTested = _aiProviderConfig.value.lastTestedStatusByProvider.toMutableMap()
        updatedTested.remove(provider)
        prefs.edit().remove(testedStatusPrefKey(provider)).apply()
        _aiProviderConfig.value = _aiProviderConfig.value.copy(
            configuredKeyMaskByProvider = updatedMasks,
            lastTestedStatusByProvider = updatedTested
        )
    }

    fun setSelectedModel(provider: AiProviderType, modelId: String) {
        val clean = modelId.trim()
        val editor = prefs.edit().putString(selectedModelPrefKey(provider), clean)
        val updated = _aiProviderConfig.value.selectedModelByProvider.toMutableMap()
        if (clean.isBlank()) updated.remove(provider) else updated[provider] = clean

        // Clear explicit fallback if user sets primary equal to it so fallback stays distinct
        val updatedFallback = _aiProviderConfig.value.fallbackModelByProvider.toMutableMap()
        val currentFallback = updatedFallback[provider].orEmpty()
        if (clean.isNotBlank() && currentFallback.equals(clean, ignoreCase = true)) {
            updatedFallback.remove(provider)
            editor.remove(fallbackModelPrefKey(provider))
        }
        editor.apply()
        _aiProviderConfig.value = _aiProviderConfig.value.copy(
            selectedModelByProvider = updated,
            fallbackModelByProvider = updatedFallback
        )
    }

    fun setFallbackModel(provider: AiProviderType, modelId: String) {
        val clean = modelId.trim()
        val primary = _aiProviderConfig.value.selectedModelFor(provider)
        val effective = if (clean.isBlank() || clean.equals(primary, ignoreCase = true)) "" else clean
        val editor = prefs.edit()
        val updatedFallback = _aiProviderConfig.value.fallbackModelByProvider.toMutableMap()
        if (effective.isBlank()) {
            editor.remove(fallbackModelPrefKey(provider))
            updatedFallback.remove(provider)
        } else {
            editor.putString(fallbackModelPrefKey(provider), effective)
            updatedFallback[provider] = effective
        }
        editor.apply()
        _aiProviderConfig.value = _aiProviderConfig.value.copy(fallbackModelByProvider = updatedFallback)
    }

    fun saveFetchedModels(
        provider: AiProviderType,
        models: List<AiModelOption>,
        autoSelectModelId: String?,
        statusMessage: String
    ) {
        val encoded = encodeModelsJson(models)
        val editor = prefs.edit()
            .putString(fetchedModelsPrefKey(provider), encoded)
            .putString(testedStatusPrefKey(provider), statusMessage)

        val currentSelected = _aiProviderConfig.value.selectedModelFor(provider)
        val shouldKeepCurrent = currentSelected.isNotBlank() &&
            (models.isEmpty() || models.any { it.id == currentSelected })
        val resolvedModel = when {
            shouldKeepCurrent -> currentSelected
            !autoSelectModelId.isNullOrBlank() -> autoSelectModelId
            models.isNotEmpty() -> models.first().id
            else -> currentSelected
        }
        if (resolvedModel.isNotBlank()) {
            editor.putString(selectedModelPrefKey(provider), resolvedModel)
        }
        editor.apply()

        val updatedModels = _aiProviderConfig.value.fetchedModelsByProvider.toMutableMap()
        updatedModels[provider] = models

        val updatedSelected = _aiProviderConfig.value.selectedModelByProvider.toMutableMap()
        if (resolvedModel.isNotBlank()) updatedSelected[provider] = resolvedModel

        val updatedStatus = _aiProviderConfig.value.lastTestedStatusByProvider.toMutableMap()
        if (statusMessage.isNotBlank()) updatedStatus[provider] = statusMessage

        _aiProviderConfig.value = _aiProviderConfig.value.copy(
            fetchedModelsByProvider = updatedModels,
            selectedModelByProvider = updatedSelected,
            lastTestedStatusByProvider = updatedStatus
        )
    }

    /**
     * Caches models discovered lazily during a fallback attempt without overwriting the user's primary selection.
     */
    fun cacheFetchedModels(
        provider: AiProviderType,
        models: List<AiModelOption>,
        statusMessage: String = ""
    ) {
        if (models.isEmpty()) return
        val encoded = encodeModelsJson(models)
        val editor = prefs.edit().putString(fetchedModelsPrefKey(provider), encoded)
        if (statusMessage.isNotBlank()) {
            editor.putString(testedStatusPrefKey(provider), statusMessage)
        }
        editor.apply()

        val updatedModels = _aiProviderConfig.value.fetchedModelsByProvider.toMutableMap()
        updatedModels[provider] = models
        val updatedStatus = _aiProviderConfig.value.lastTestedStatusByProvider.toMutableMap()
        if (statusMessage.isNotBlank()) updatedStatus[provider] = statusMessage

        _aiProviderConfig.value = _aiProviderConfig.value.copy(
            fetchedModelsByProvider = updatedModels,
            lastTestedStatusByProvider = updatedStatus
        )
    }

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

    private fun selectedModelPrefKey(provider: AiProviderType) = "ai_selected_model_${provider.name.lowercase()}"
    private fun fallbackModelPrefKey(provider: AiProviderType) = "ai_fallback_model_${provider.name.lowercase()}"
    private fun fetchedModelsPrefKey(provider: AiProviderType) = "ai_fetched_models_${provider.name.lowercase()}"
    private fun testedStatusPrefKey(provider: AiProviderType) = "ai_tested_status_${provider.name.lowercase()}"

    private fun encodeModelsJson(models: List<AiModelOption>): String {
        val arr = JSONArray()
        models.forEach { m ->
            val obj = JSONObject()
                .put("id", m.id)
                .put("displayName", m.displayName)
                .put("subtitle", m.subtitle)
                .put("isRecommended", m.isRecommended)
            m.supportsVision?.let { obj.put("supportsVision", it) }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeModelsJson(json: String): List<AiModelOption> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").trim()
                if (id.isBlank()) return@mapNotNull null
                val supportsVision = if (obj.has("supportsVision") && !obj.isNull("supportsVision")) {
                    obj.optBoolean("supportsVision")
                } else null
                AiModelOption(
                    id = id,
                    displayName = obj.optString("displayName", id).ifBlank { id },
                    subtitle = obj.optString("subtitle", ""),
                    isRecommended = obj.optBoolean("isRecommended", false),
                    supportsVision = supportsVision
                )
            }
        }.getOrDefault(emptyList())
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
        const val KEY_AI_ACTIVE_PROVIDER = "ai_active_provider"
        const val KEY_AI_COMPATIBLE_BASE_URL = "ai_compatible_base_url"
    }
}
