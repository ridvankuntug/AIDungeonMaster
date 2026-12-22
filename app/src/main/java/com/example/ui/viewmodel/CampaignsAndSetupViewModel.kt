package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiFailureCategory
import com.example.data.ai.AiProviderConfigState
import com.example.data.ai.AiProviderType
import com.example.data.ai.AiUsageSnapshot
import com.example.data.ai.AiUsageTracker
import com.example.data.ai.GameMasterAiService
import com.example.data.local.CampaignWithCharacter
import com.example.data.repository.CampaignRepository
import com.example.data.settings.AppSettingsManager
import com.example.data.settings.ReaderAndAudioSettings
import com.example.domain.model.AbilityStat
import com.example.domain.model.AmbientSoundscape
import com.example.domain.model.CharacterSheetDraft
import com.example.domain.model.ReadingFontStyle
import com.example.domain.model.StoryTone
import com.example.domain.model.UniverseType
import com.example.domain.rules.RpgRulesEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "SetupWizardViewModel"

enum class CreationMode {
    AUTO_FROM_TEXT,
    MANUAL
}

sealed interface CharacterGenState {
    data object Idle : CharacterGenState
    data class Loading(val label: String = "Karakter oluşturuluyor…") : CharacterGenState
    data class Success(val message: String, val modelAttribution: String = "") : CharacterGenState
    data class Error(val message: String, val isConfigError: Boolean = false) : CharacterGenState
}

sealed interface ModelFetchUiState {
    data object Idle : ModelFetchUiState
    data class Loading(val label: String = "Bağlantı test ediliyor ve modeller alınıyor…") : ModelFetchUiState
    data class Success(val message: String) : ModelFetchUiState
    data class Error(val message: String) : ModelFetchUiState
}

data class SetupWizardUiState(
    val currentStep: Int = 0, // 0: Evren & Ton, 1: Karakter, 2: Özet
    val selectedUniverse: UniverseType = UniverseType.DARK_FANTASY,
    val customUniverseDesc: String = "",
    val selectedTone: StoryTone = StoryTone.BALANCED_PG13,
    val creationMode: CreationMode = CreationMode.AUTO_FROM_TEXT,
    val characterPromptText: String = "",
    val draft: CharacterSheetDraft = CharacterSheetDraft(
        name = "",
        race = "İnsan",
        characterClass = "Savaşçı",
        subclassPath = "",
        level = 1,
        backstory = "",
        abilities = emptyList(),
        gold = 25
    ),
    val hasGeneratedFromPrompt: Boolean = false,
    val abilitiesTextInput: String = "",
    val statMethodPointBuy: Boolean = true,
    val genState: CharacterGenState = CharacterGenState.Idle,
    val isCreatingCampaign: Boolean = false,
    val validationError: String? = null
)

class CampaignsAndSetupViewModel(
    private val repository: CampaignRepository,
    private val aiService: GameMasterAiService,
    private val usageTracker: AiUsageTracker? = null,
    private val settingsManager: AppSettingsManager? = null
) : ViewModel() {

    val campaigns: StateFlow<List<CampaignWithCharacter>> =
        repository.observeCampaigns().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val aiUsage: StateFlow<AiUsageSnapshot> =
        usageTracker?.usageFlow ?: MutableStateFlow(AiUsageSnapshot()).asStateFlow()

    val aiProviderConfig: StateFlow<AiProviderConfigState> =
        settingsManager?.aiProviderConfig ?: MutableStateFlow(AiProviderConfigState()).asStateFlow()

    private val _modelFetchState = MutableStateFlow<ModelFetchUiState>(ModelFetchUiState.Idle)
    val modelFetchState: StateFlow<ModelFetchUiState> = _modelFetchState.asStateFlow()

    val isTestModeEnabled: StateFlow<Boolean> =
        settingsManager?.isTestModeEnabled ?: MutableStateFlow(false).asStateFlow()

    val readerAndAudioSettings: StateFlow<ReaderAndAudioSettings> =
        settingsManager?.readerAndAudioSettings ?: MutableStateFlow(ReaderAndAudioSettings()).asStateFlow()

    fun setTestModeEnabled(enabled: Boolean) {
        settingsManager?.setTestModeEnabled(enabled)
    }

    fun setAutoReadGmMessages(enabled: Boolean) = settingsManager?.setAutoReadGmMessages(enabled)
    fun setTtsSpeechRate(rate: Float) = settingsManager?.setTtsSpeechRate(rate)
    fun setTtsVoiceName(voiceName: String) = settingsManager?.setTtsVoiceName(voiceName)
    fun setReadingFontScale(scale: Float) = settingsManager?.setReadingFontScale(scale)
    fun setReadingFontStyle(style: ReadingFontStyle) = settingsManager?.setReadingFontStyle(style)
    fun setDiceHapticsEnabled(enabled: Boolean) = settingsManager?.setDiceHapticsEnabled(enabled)
    fun setDiceSoundEnabled(enabled: Boolean) = settingsManager?.setDiceSoundEnabled(enabled)
    fun setAmbientSoundscape(soundscape: AmbientSoundscape) = settingsManager?.setAmbientSoundscape(soundscape)
    fun setAmbientVolume(volume: Float) = settingsManager?.setAmbientVolume(volume)

    fun selectAiProvider(provider: AiProviderType) {
        settingsManager?.setActiveAiProvider(provider)
        _modelFetchState.value = ModelFetchUiState.Idle
    }

    fun setCompatibleBaseUrl(url: String) {
        settingsManager?.setCompatibleBaseUrl(url)
    }

    fun getStoredApiKey(provider: AiProviderType): String =
        settingsManager?.getApiKey(provider).orEmpty()

    fun saveApiKey(provider: AiProviderType, apiKey: String) {
        settingsManager?.setApiKey(provider, apiKey)
    }

    fun clearApiKey(provider: AiProviderType) {
        settingsManager?.clearApiKey(provider)
        _modelFetchState.value = ModelFetchUiState.Idle
    }

    fun selectAiModel(provider: AiProviderType, modelId: String) {
        settingsManager?.setSelectedModel(provider, modelId)
    }

    fun setFallbackEnabled(enabled: Boolean) {
        settingsManager?.setFallbackEnabled(enabled)
    }

    fun setFallbackProvider(provider: AiProviderType) {
        settingsManager?.setFallbackProvider(provider)
    }

    fun setFallbackModel(modelId: String) {
        settingsManager?.setFallbackModel(modelId)
    }

    fun clearModelFetchState() {
        _modelFetchState.value = ModelFetchUiState.Idle
    }

    fun testConnectionAndFetchModels(
        provider: AiProviderType,
        apiKeyInput: String,
        compatibleBaseUrlInput: String
    ) {
        if (_modelFetchState.value is ModelFetchUiState.Loading) return
        val cleanKey = apiKeyInput.trim()
        val cleanUrl = compatibleBaseUrlInput.trim()

        if (cleanKey.isNotBlank()) {
            settingsManager?.setApiKey(provider, cleanKey)
        }
        if (provider.supportsCustomBaseUrl && cleanUrl.isNotBlank()) {
            settingsManager?.setCompatibleBaseUrl(cleanUrl)
        }

        val effectiveKey = if (cleanKey.isNotBlank()) cleanKey else settingsManager?.getApiKey(provider).orEmpty()
        val effectiveUrl = if (cleanUrl.isNotBlank()) cleanUrl else aiProviderConfig.value.compatibleBaseUrl

        viewModelScope.launch {
            _modelFetchState.value = ModelFetchUiState.Loading("${provider.displayName} doğrulanıyor ve modeller alınıyor…")
            try {
                val result = aiService.testConnectionAndFetchModels(
                    provider = provider,
                    apiKey = effectiveKey,
                    compatibleBaseUrl = effectiveUrl
                )
                val statusMsg = when {
                    result.models.isNotEmpty() -> {
                        val chosen = aiProviderConfig.value.selectedModelFor(provider)
                            .takeIf { cur -> cur.isNotBlank() && result.models.any { it.id == cur } }
                            ?: result.recommendedModelId
                            ?: result.models.first().id
                        "${result.models.size} uygun model bulundu • Seçili: $chosen"
                    }
                    !result.infoMessage.isNullOrBlank() -> result.infoMessage
                    else -> "Bağlantı doğrulandı."
                }
                settingsManager?.saveFetchedModels(
                    provider = provider,
                    models = result.models,
                    autoSelectModelId = result.recommendedModelId,
                    statusMessage = statusMsg
                )
                _modelFetchState.value = ModelFetchUiState.Success(statusMsg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to test/fetch models for ${provider.name}", e)
                val diag = GameMasterAiService.diagnoseError(e, "Bağlantı kurulamadı veya modeller alınamadı.")
                _modelFetchState.value = ModelFetchUiState.Error("${diag.title}: ${diag.message}")
            }
        }
    }

    fun refreshAiUsage() {
        usageTracker?.refresh()
    }

    fun resetAiUsage() {
        usageTracker?.resetAllStats()
    }

    private val _wizardState = MutableStateFlow(SetupWizardUiState())
    val wizardState: StateFlow<SetupWizardUiState> = _wizardState.asStateFlow()

    fun resetWizard() {
        _wizardState.value = SetupWizardUiState()
    }

    fun deleteCampaign(campaignId: Long) {
        viewModelScope.launch {
            repository.deleteCampaign(campaignId)
        }
    }

    fun renameCampaign(campaignId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameCampaign(campaignId, newTitle)
        }
    }

    fun duplicateCampaign(campaignId: Long, onDuplicated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val newId = repository.duplicateCampaign(campaignId) ?: return@launch
            onDuplicated(newId)
        }
    }

    fun selectUniverse(universe: UniverseType) {
        _wizardState.update { state ->
            state.copy(
                selectedUniverse = universe,
                draft = if (!state.hasGeneratedFromPrompt) {
                    state.draft.copy(
                        characterClass = universe.suggestedClasses.firstOrNull() ?: "Gezgin",
                        race = universe.suggestedRaces.firstOrNull() ?: "İnsan"
                    )
                } else state.draft,
                validationError = null
            )
        }
    }

    fun updateCustomUniverseDesc(text: String) {
        _wizardState.update { it.copy(customUniverseDesc = text, validationError = null) }
    }

    fun selectStoryTone(tone: StoryTone) {
        _wizardState.update { it.copy(selectedTone = tone) }
    }

    fun setCreationMode(mode: CreationMode) {
        _wizardState.update { it.copy(creationMode = mode, validationError = null) }
    }

    fun updateCharacterPrompt(text: String) {
        _wizardState.update { it.copy(characterPromptText = text, validationError = null) }
    }

    fun applySamplePrompt(sample: String) {
        _wizardState.update { it.copy(characterPromptText = sample, validationError = null) }
    }

    fun generateCharacterFromText() {
        val state = _wizardState.value
        val prompt = state.characterPromptText.trim()
        if (prompt.length < 4) {
            _wizardState.update {
                it.copy(genState = CharacterGenState.Error("Lütfen kısa da olsa bir karakter tanımı yazın (ör. Tiefling, 3. seviye Warlock, Fiend yolu)."))
            }
            return
        }

        viewModelScope.launch {
            _wizardState.update {
                it.copy(genState = CharacterGenState.Loading("Karakter oluşturuluyor…"), validationError = null)
            }
            try {
                val result = aiService.generateCharacterFromPrompt(
                    universe = state.selectedUniverse,
                    customUniverseDesc = state.customUniverseDesc,
                    storyTone = state.selectedTone,
                    characterPrompt = prompt,
                    onStatusUpdate = { statusMsg ->
                        _wizardState.update { it.copy(genState = CharacterGenState.Loading(statusMsg)) }
                    }
                )
                val generated = result.draft
                _wizardState.update {
                    it.copy(
                        draft = generated,
                        hasGeneratedFromPrompt = true,
                        abilitiesTextInput = generated.abilities.joinToString(", "),
                        genState = CharacterGenState.Success(
                            message = "${generated.name} (${generated.race} · Sv.${generated.level} ${generated.characterClass}) oluşturuldu!",
                            modelAttribution = "${result.providerLabel} · ${result.modelUsed}"
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Character generation timed out", e)
                val diag = GameMasterAiService.diagnoseError(e, "Karakter oluşturma zaman aşımına uğradı.")
                _wizardState.update {
                    it.copy(
                        genState = CharacterGenState.Error(
                            "${diag.title}: ${diag.message}",
                            isConfigError = diag.category == AiFailureCategory.CONFIG
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Character generation failed", e)
                val diag = GameMasterAiService.diagnoseError(e, "Karakter oluşturulurken bir hata oluştu.")
                _wizardState.update {
                    it.copy(
                        genState = CharacterGenState.Error(
                            "${diag.title}: ${diag.message}",
                            isConfigError = diag.category == AiFailureCategory.CONFIG
                        )
                    )
                }
            }
        }
    }

    fun switchToManualEditFromGenerated() {
        _wizardState.update { it.copy(creationMode = CreationMode.MANUAL, validationError = null) }
    }

    fun updateDraftName(name: String) {
        _wizardState.update { it.copy(draft = it.draft.copy(name = name), validationError = null) }
    }

    fun updateDraftRace(race: String) {
        _wizardState.update { it.copy(draft = it.draft.copy(race = race)) }
    }

    fun updateDraftClass(characterClass: String) {
        _wizardState.update { it.copy(draft = it.draft.copy(characterClass = characterClass)) }
    }

    fun updateDraftSubclass(subclass: String) {
        _wizardState.update { it.copy(draft = it.draft.copy(subclassPath = subclass)) }
    }

    fun updateDraftLevel(level: Int) {
        val clamped = level.coerceIn(1, RpgRulesEngine.MAX_LEVEL)
        _wizardState.update { it.copy(draft = it.draft.copy(level = clamped)) }
    }

    fun updateDraftBackstory(text: String) {
        _wizardState.update { it.copy(draft = it.draft.copy(backstory = text)) }
    }

    fun updateAbilitiesText(text: String) {
        val list = text.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        _wizardState.update {
            it.copy(
                abilitiesTextInput = text,
                draft = it.draft.copy(abilities = list)
            )
        }
    }

    fun toggleStatMethod(usePointBuy: Boolean) {
        _wizardState.update { it.copy(statMethodPointBuy = usePointBuy) }
    }

    fun adjustStat(stat: AbilityStat, delta: Int) {
        _wizardState.update { state ->
            val current = state.draft.stats.valueFor(stat)
            val target = current + delta
            if (state.statMethodPointBuy) {
                if (target < RpgRulesEngine.MIN_POINT_BUY_STAT || target > RpgRulesEngine.MAX_POINT_BUY_STAT) {
                    return@update state
                }
                val rem = RpgRulesEngine.remainingPointBuy(state.draft.stats)
                if (delta > 0 && rem < delta) {
                    return@update state
                }
            } else {
                if (target < 6 || target > 20) return@update state
            }
            state.copy(draft = state.draft.copy(stats = state.draft.stats.updateStat(stat, target)))
        }
    }

    fun rollStats4d6() {
        _wizardState.update { state ->
            state.copy(
                statMethodPointBuy = false,
                draft = state.draft.copy(stats = RpgRulesEngine.rollAllStats())
            )
        }
    }

    fun goNextStep() {
        val state = _wizardState.value
        when (state.currentStep) {
            0 -> {
                if (state.selectedUniverse == UniverseType.CUSTOM && state.customUniverseDesc.trim().length < 8) {
                    _wizardState.update {
                        it.copy(validationError = "Özel evren için lütfen en az birkaç kelimelik açıklama girin.")
                    }
                    return
                }
                _wizardState.update { it.copy(currentStep = 1, validationError = null) }
            }
            1 -> {
                if (state.creationMode == CreationMode.AUTO_FROM_TEXT && !state.hasGeneratedFromPrompt) {
                    _wizardState.update {
                        it.copy(validationError = "Önce 'Metinden Oluştur' ile karakterinizi üretin veya Manuel moda geçin.")
                    }
                    return
                }
                if (state.draft.name.trim().isBlank()) {
                    _wizardState.update {
                        it.copy(validationError = "Lütfen karakterinize bir isim verin.")
                    }
                    return
                }
                if (state.draft.characterClass.trim().isBlank()) {
                    _wizardState.update {
                        it.copy(validationError = "Lütfen bir sınıf veya arketip girin.")
                    }
                    return
                }
                _wizardState.update { it.copy(currentStep = 2, validationError = null) }
            }
        }
    }

    fun goPreviousStep() {
        _wizardState.update { state ->
            state.copy(
                currentStep = (state.currentStep - 1).coerceAtLeast(0),
                validationError = null
            )
        }
    }

    fun createCampaignAndLaunch(onCreated: (Long) -> Unit) {
        val state = _wizardState.value
        if (state.isCreatingCampaign) return
        viewModelScope.launch {
            _wizardState.update { it.copy(isCreatingCampaign = true, validationError = null) }
            try {
                val id = repository.createCampaignWithCharacter(
                    universe = state.selectedUniverse,
                    customUniverseDesc = state.customUniverseDesc,
                    storyTone = state.selectedTone,
                    draft = state.draft
                )
                _wizardState.update { it.copy(isCreatingCampaign = false) }
                onCreated(id)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save campaign", e)
                _wizardState.update {
                    it.copy(
                        isCreatingCampaign = false,
                        validationError = "Kampanya kaydedilemedi: ${e.localizedMessage ?: "Bilinmeyen hata"}"
                    )
                }
            }
        }
    }

    class Factory(
        private val repository: CampaignRepository,
        private val aiService: GameMasterAiService,
        private val usageTracker: AiUsageTracker? = null,
        private val settingsManager: AppSettingsManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CampaignsAndSetupViewModel(repository, aiService, usageTracker, settingsManager) as T
    }
}
