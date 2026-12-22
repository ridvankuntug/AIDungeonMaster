package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiFailureCategory
import com.example.data.ai.GameMasterAiService
import com.example.data.local.CampaignEntity
import com.example.data.local.CharacterEntity
import com.example.data.local.CheckpointEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.StoryEntryEntity
import com.example.data.repository.CampaignRepository
import com.example.data.repository.JsonListCodec
import com.example.data.repository.toStats
import com.example.data.settings.AppSettingsManager
import com.example.data.settings.ReaderAndAudioSettings
import com.example.domain.model.AbilityStat
import com.example.domain.model.AmbientSoundscape
import com.example.domain.model.ChapterSummaryEntry
import com.example.domain.model.CharacterStats
import com.example.domain.model.CombatState
import com.example.domain.model.DiceRollResult
import com.example.domain.model.DiceType
import com.example.domain.model.ItemCategory
import com.example.domain.model.JournalState
import com.example.domain.model.LocationEntry
import com.example.domain.model.NpcEntry
import com.example.domain.model.PendingRoll
import com.example.domain.model.QuestEntry
import com.example.domain.model.ReadingFontStyle
import com.example.domain.model.RollMode
import com.example.domain.model.StoryRole
import com.example.domain.rules.RpgRulesEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "GameSessionViewModel"

sealed interface TurnAiState {
    data object Idle : TurnAiState
    data class Loading(val label: String) : TurnAiState
    data class Error(
        val message: String,
        val retryAction: RetryRequest,
        val title: String = "Oyun Yöneticisi Ulaşılamadı",
        val category: AiFailureCategory = AiFailureCategory.UNKNOWN
    ) : TurnAiState
}

sealed interface RetryRequest {
    data object OpeningScene : RetryRequest
    data class PlayerAction(val text: String, val isRegenerate: Boolean = false) : RetryRequest
    data class DiceResolution(val result: DiceRollResult) : RetryRequest
    data object RegenerateLastGm : RetryRequest
}

data class DiceOverlayState(
    val isVisible: Boolean = false,
    val isRolling: Boolean = false,
    val pendingRoll: PendingRoll? = null,
    val rollMode: RollMode = RollMode.NORMAL,
    val displayNumber: Int = 20,
    val secondDisplayNumber: Int? = null,
    val finalResult: DiceRollResult? = null
)

class GameSessionViewModel(
    val campaignId: Long,
    private val repository: CampaignRepository,
    private val aiService: GameMasterAiService,
    val isTestModeEnabled: StateFlow<Boolean> = MutableStateFlow(false),
    private val settingsManager: AppSettingsManager? = null
) : ViewModel() {

    val readerAndAudioSettings: StateFlow<ReaderAndAudioSettings> =
        settingsManager?.readerAndAudioSettings ?: MutableStateFlow(ReaderAndAudioSettings()).asStateFlow()

    fun setAutoReadGmMessages(enabled: Boolean) = settingsManager?.setAutoReadGmMessages(enabled)
    fun setTtsSpeechRate(rate: Float) = settingsManager?.setTtsSpeechRate(rate)
    fun setTtsVoiceName(voiceName: String) = settingsManager?.setTtsVoiceName(voiceName)
    fun setReadingFontScale(scale: Float) = settingsManager?.setReadingFontScale(scale)
    fun setReadingFontStyle(style: ReadingFontStyle) = settingsManager?.setReadingFontStyle(style)
    fun setDiceHapticsEnabled(enabled: Boolean) = settingsManager?.setDiceHapticsEnabled(enabled)
    fun setDiceSoundEnabled(enabled: Boolean) = settingsManager?.setDiceSoundEnabled(enabled)
    fun setAmbientSoundscape(soundscape: AmbientSoundscape) = settingsManager?.setAmbientSoundscape(soundscape)
    fun setAmbientVolume(volume: Float) = settingsManager?.setAmbientVolume(volume)

    private val _isSummarizingChapter = MutableStateFlow(false)
    val isSummarizingChapter: StateFlow<Boolean> = _isSummarizingChapter.asStateFlow()

    private val _chapterSummaryStatus = MutableStateFlow<String?>(null)
    val chapterSummaryStatus: StateFlow<String?> = _chapterSummaryStatus.asStateFlow()

    val campaign: StateFlow<CampaignEntity?> = repository.observeCampaign(campaignId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val character: StateFlow<CharacterEntity?> = repository.observeCharacter(campaignId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val inventory: StateFlow<List<InventoryItemEntity>> = repository.observeInventory(campaignId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storyEntries: StateFlow<List<StoryEntryEntity>> = repository.observeStory(campaignId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val checkpoints: StateFlow<List<CheckpointEntity>> = repository.observeCheckpoints(campaignId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _aiState = MutableStateFlow<TurnAiState>(TurnAiState.Idle)
    val aiState: StateFlow<TurnAiState> = _aiState.asStateFlow()

    private val _diceOverlay = MutableStateFlow(DiceOverlayState())
    val diceOverlay: StateFlow<DiceOverlayState> = _diceOverlay.asStateFlow()

    private val _lastFreeRoll = MutableStateFlow<DiceRollResult?>(null)
    val lastFreeRoll: StateFlow<DiceRollResult?> = _lastFreeRoll.asStateFlow()

    private val _playerInput = MutableStateFlow("")
    val playerInput: StateFlow<String> = _playerInput.asStateFlow()

    private var openingChecked = false

    init {
        viewModelScope.launch {
            val entries = repository.getStory(campaignId)
            if (entries.isEmpty() && !openingChecked) {
                openingChecked = true
                requestOpeningScene()
            }
        }
    }

    fun updatePlayerInput(text: String) {
        _playerInput.value = text
    }

    fun requestOpeningScene(isRegenerate: Boolean = false) {
        if (_aiState.value is TurnAiState.Loading) return
        viewModelScope.launch {
            val camp = repository.getCampaign(campaignId) ?: return@launch
            val char = repository.getCharacter(campaignId) ?: return@launch
            val inv = repository.getInventory(campaignId)

            _aiState.value = TurnAiState.Loading(
                if (isRegenerate) "Alternatif açılış sahnesi kuruluyor…" else "Oyun Yöneticisi sahneyi kuruyor…"
            )
            try {
                val response = aiService.generateOpeningScene(
                    campaign = camp,
                    character = char,
                    inventory = inv,
                    isRegenerate = isRegenerate,
                    onStatusUpdate = { status -> _aiState.value = TurnAiState.Loading(status) }
                )
                repository.applyGmTurnResponse(campaignId, response)
                _aiState.value = TurnAiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Opening scene timed out", e)
                val diag = GameMasterAiService.diagnoseError(e, "Açılış sahnesi zaman aşımına uğradı.")
                _aiState.value = TurnAiState.Error(diag.message, RetryRequest.OpeningScene, diag.title, diag.category)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Opening scene failed", e)
                val diag = GameMasterAiService.diagnoseError(e, "Açılış sahnesi oluşturulamadı.")
                _aiState.value = TurnAiState.Error(diag.message, RetryRequest.OpeningScene, diag.title, diag.category)
            }
        }
    }

    private fun formatAiErrorMessage(e: Exception, fallback: String): String {
        val diag = GameMasterAiService.diagnoseError(e, fallback)
        return "${diag.title}: ${diag.message}"
    }

    fun sendPlayerAction(actionOverride: String? = null) {
        val actionText = (actionOverride ?: _playerInput.value).trim()
        if (actionText.isBlank() || _aiState.value is TurnAiState.Loading) return
        _playerInput.value = ""

        viewModelScope.launch {
            repository.prepareActionWithUndoSnapshot(
                campaignId = campaignId,
                playerActionText = actionText
            )
            runPlayerActionAi(actionText)
        }
    }

    fun undoLastTurn() {
        if (_aiState.value is TurnAiState.Loading) return
        viewModelScope.launch {
            val restoredText = repository.undoLastAction(campaignId) ?: return@launch
            _aiState.value = TurnAiState.Idle
            _diceOverlay.value = DiceOverlayState(isVisible = false)
            _playerInput.value = restoredText
        }
    }

    fun restoreToCheckpoint(checkpoint: CheckpointEntity) {
        if (_aiState.value is TurnAiState.Loading) return
        viewModelScope.launch {
            val restoredText = repository.restoreToCheckpoint(checkpoint) ?: return@launch
            _aiState.value = TurnAiState.Idle
            _diceOverlay.value = DiceOverlayState(isVisible = false)
            _playerInput.value = restoredText
        }
    }

    fun branchFromCheckpoint(checkpoint: CheckpointEntity, onBranched: (Long) -> Unit) {
        viewModelScope.launch {
            val newId = repository.branchCampaignFromCheckpoint(checkpoint) ?: return@launch
            onBranched(newId)
        }
    }

    fun regenerateLastGmResponse() {
        if (_aiState.value is TurnAiState.Loading) return
        viewModelScope.launch {
            val entries = repository.getStory(campaignId)
            val lastGm = entries.lastOrNull { StoryRole.fromName(it.role) == StoryRole.GM } ?: return@launch
            val gmIdx = entries.indexOfFirst { it.id == lastGm.id }
            val preceding = if (gmIdx > 0) entries.subList(0, gmIdx) else emptyList()
            val prevEntry = preceding.lastOrNull()

            if (preceding.isEmpty()) {
                repository.deleteStoryEntry(lastGm.id)
                requestOpeningScene(isRegenerate = true)
                return@launch
            }

            if (prevEntry != null && StoryRole.fromName(prevEntry.role) == StoryRole.DICE) {
                repository.deleteStoryEntry(lastGm.id)
                runDiceRegenerateAi(
                    actionLabel = prevEntry.content,
                    rollSummary = prevEntry.rollSummary.orEmpty()
                )
                return@launch
            }

            val camp = repository.getCampaign(campaignId)
            val hasUndo = !camp?.lastUndoSnapshotJson.isNullOrBlank()
            val restoredPlayerText = if (hasUndo && prevEntry != null && StoryRole.fromName(prevEntry.role) == StoryRole.PLAYER) {
                repository.undoLastAction(campaignId) ?: prevEntry.content
            } else {
                repository.deleteStoryEntry(lastGm.id)
                prevEntry?.content.orEmpty()
            }

            if (restoredPlayerText.isNotBlank() && hasUndo && prevEntry != null && StoryRole.fromName(prevEntry.role) == StoryRole.PLAYER) {
                repository.prepareActionWithUndoSnapshot(campaignId, restoredPlayerText)
                runPlayerActionAi(restoredPlayerText, isRegenerate = true)
            } else if (restoredPlayerText.isNotBlank()) {
                runPlayerActionAi(restoredPlayerText, isRegenerate = true)
            } else {
                requestOpeningScene(isRegenerate = true)
            }
        }
    }

    private suspend fun runDiceRegenerateAi(actionLabel: String, rollSummary: String) {
        val camp = repository.getCampaign(campaignId) ?: return
        val char = repository.getCharacter(campaignId) ?: return
        val inv = repository.getInventory(campaignId)
        val entries = repository.getStory(campaignId)

        _aiState.value = TurnAiState.Loading("Alternatif sonuç yazılıyor…")
        try {
            val response = aiService.advanceTurn(
                campaign = camp,
                character = char,
                inventory = inv,
                recentEntries = entries,
                playerAction = actionLabel,
                diceResult = null,
                diceSummaryOverride = rollSummary,
                isRegenerate = true,
                onStatusUpdate = { status -> _aiState.value = TurnAiState.Loading(status) }
            )
            repository.applyGmTurnResponse(campaignId, response)
            _aiState.value = TurnAiState.Idle
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Dice regenerate timed out", e)
            val diag = GameMasterAiService.diagnoseError(e, "Alternatif yanıt zaman aşımına uğradı.")
            _aiState.value = TurnAiState.Error(diag.message, RetryRequest.RegenerateLastGm, diag.title, diag.category)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Dice regenerate failed", e)
            val diag = GameMasterAiService.diagnoseError(e, "Alternatif yanıt oluşturulamadı.")
            _aiState.value = TurnAiState.Error(diag.message, RetryRequest.RegenerateLastGm, diag.title, diag.category)
        }
    }

    private suspend fun runPlayerActionAi(actionText: String, isRegenerate: Boolean = false) {
        val camp = repository.getCampaign(campaignId) ?: return
        val char = repository.getCharacter(campaignId) ?: return
        val inv = repository.getInventory(campaignId)
        val entries = repository.getStory(campaignId)

        _aiState.value = TurnAiState.Loading(if (isRegenerate) "Alternatif yanıt yazılıyor…" else "Kader yazılıyor…")
        try {
            val response = aiService.advanceTurn(
                campaign = camp,
                character = char,
                inventory = inv,
                recentEntries = entries,
                playerAction = actionText,
                diceResult = null,
                isRegenerate = isRegenerate,
                onStatusUpdate = { status -> _aiState.value = TurnAiState.Loading(status) }
            )
            repository.applyGmTurnResponse(campaignId, response)
            _aiState.value = TurnAiState.Idle
            maybeAutoSummarizeChapter()
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Turn timed out", e)
            val diag = GameMasterAiService.diagnoseError(e, "Oyun Yöneticisi zaman aşımına uğradı.")
            _aiState.value = TurnAiState.Error(diag.message, RetryRequest.PlayerAction(actionText, isRegenerate), diag.title, diag.category)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Turn failed", e)
            val diag = GameMasterAiService.diagnoseError(e, "Bir hata oluştu.")
            _aiState.value = TurnAiState.Error(diag.message, RetryRequest.PlayerAction(actionText, isRegenerate), diag.title, diag.category)
        }
    }

    fun triggerPendingRoll(
        pendingRoll: PendingRoll,
        spendInspiration: Boolean = false,
        forcedRawRoll: Int? = null
    ) {
        if (_aiState.value is TurnAiState.Loading || _diceOverlay.value.isRolling) return
        viewModelScope.launch {
            val char = repository.getCharacter(campaignId) ?: return@launch
            val didSpend = if (spendInspiration && pendingRoll.rollMode != RollMode.ADVANTAGE) {
                repository.consumeInspiration(campaignId)
            } else {
                false
            }
            val effectiveMode = when {
                didSpend && pendingRoll.rollMode == RollMode.DISADVANTAGE -> RollMode.NORMAL
                didSpend -> RollMode.ADVANTAGE
                else -> pendingRoll.rollMode
            }
            val isDual = effectiveMode != RollMode.NORMAL

            val baseResult = RpgRulesEngine.rollCheck(
                pendingRoll = pendingRoll,
                stats = char.toStats(),
                level = char.level,
                effectiveMode = effectiveMode,
                usedInspiration = didSpend
            )
            val result = if (forcedRawRoll != null && isTestModeEnabled.value) {
                val clamped = forcedRawRoll.coerceIn(1, 20)
                val total = clamped + baseResult.modifier
                baseResult.copy(
                    rawRoll = clamped,
                    total = total,
                    isCriticalSuccess = clamped == 20,
                    isCriticalFailure = clamped == 1,
                    isSuccess = when {
                        clamped == 20 -> true
                        clamped == 1 -> false
                        else -> total >= pendingRoll.dc
                    }
                )
            } else {
                baseResult
            }

            _diceOverlay.value = DiceOverlayState(
                isVisible = true,
                isRolling = true,
                pendingRoll = pendingRoll,
                rollMode = effectiveMode,
                displayNumber = RpgRulesEngine.rollDie(20),
                secondDisplayNumber = if (isDual) RpgRulesEngine.rollDie(20) else null,
                finalResult = null
            )

            repeat(12) { idx ->
                delay(42L + idx * 13L)
                _diceOverlay.update {
                    it.copy(
                        displayNumber = RpgRulesEngine.rollDie(20),
                        secondDisplayNumber = if (isDual) RpgRulesEngine.rollDie(20) else null
                    )
                }
            }

            _diceOverlay.update {
                it.copy(
                    isRolling = false,
                    displayNumber = result.rawRoll,
                    secondDisplayNumber = result.secondRawRoll,
                    finalResult = result
                )
            }
        }
    }

    fun confirmDiceResultAndContinue() {
        val result = _diceOverlay.value.finalResult ?: return
        _diceOverlay.value = DiceOverlayState(isVisible = false)

        viewModelScope.launch {
            repository.clearPendingRoll(campaignId)
            repository.appendStoryEntry(
                campaignId = campaignId,
                role = StoryRole.DICE,
                content = result.actionLabel,
                rollSummary = result.toCompactSummary()
            )
            runDiceResolutionAi(result)
        }
    }

    private suspend fun runDiceResolutionAi(result: DiceRollResult) {
        val camp = repository.getCampaign(campaignId) ?: return
        val char = repository.getCharacter(campaignId) ?: return
        val inv = repository.getInventory(campaignId)
        val entries = repository.getStory(campaignId)

        _aiState.value = TurnAiState.Loading("Zar sonucu değerlendiriliyor…")
        try {
            val response = aiService.advanceTurn(
                campaign = camp,
                character = char,
                inventory = inv,
                recentEntries = entries,
                playerAction = "",
                diceResult = result,
                onStatusUpdate = { status -> _aiState.value = TurnAiState.Loading(status) }
            )
            repository.applyGmTurnResponse(campaignId, response)
            _aiState.value = TurnAiState.Idle
            maybeAutoSummarizeChapter()
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Dice resolution timed out", e)
            val diag = GameMasterAiService.diagnoseError(e, "Zar sonucu işlenirken zaman aşımı oluştu.")
            _aiState.value = TurnAiState.Error(diag.message, RetryRequest.DiceResolution(result), diag.title, diag.category)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Dice resolution failed", e)
            val diag = GameMasterAiService.diagnoseError(e, "Zar sonucu işlenemedi.")
            _aiState.value = TurnAiState.Error(diag.message, RetryRequest.DiceResolution(result), diag.title, diag.category)
        }
    }

    fun retryLastError() {
        val err = _aiState.value as? TurnAiState.Error ?: return
        viewModelScope.launch {
            when (val req = err.retryAction) {
                is RetryRequest.OpeningScene -> requestOpeningScene()
                is RetryRequest.PlayerAction -> runPlayerActionAi(req.text, req.isRegenerate)
                is RetryRequest.DiceResolution -> runDiceResolutionAi(req.result)
                is RetryRequest.RegenerateLastGm -> regenerateLastGmResponse()
            }
        }
    }

    fun rollFreeDie(diceType: DiceType) {
        val result = RpgRulesEngine.rollFreeDie(diceType)
        _lastFreeRoll.value = result
        viewModelScope.launch {
            repository.appendStoryEntry(
                campaignId = campaignId,
                role = StoryRole.DICE,
                content = "${diceType.label} serbest zar atışı",
                rollSummary = result.toCompactSummary()
            )
        }
    }

    fun toggleEquipItem(item: InventoryItemEntity) {
        viewModelScope.launch { repository.toggleEquipItem(campaignId, item) }
    }

    fun useItem(item: InventoryItemEntity) {
        viewModelScope.launch { repository.useConsumableItem(campaignId, item) }
    }

    fun dropItem(item: InventoryItemEntity) {
        viewModelScope.launch { repository.dropInventoryItem(item) }
    }

    fun adjustSpellSlot(delta: Int) {
        viewModelScope.launch { repository.adjustSpellSlot(campaignId, delta) }
    }

    fun shortRest() {
        viewModelScope.launch { repository.performShortRest(campaignId) }
    }

    fun longRest() {
        viewModelScope.launch { repository.performLongRest(campaignId) }
    }

    fun levelUp(statToBoost: AbilityStat) {
        viewModelScope.launch { repository.levelUpCharacter(campaignId, statToBoost) }
    }

    fun reviveCharacter() {
        viewModelScope.launch { repository.reviveAtInn(campaignId) }
    }

    fun saveNpc(originalName: String?, npc: NpcEntry) {
        viewModelScope.launch { repository.updateJournalNpc(campaignId, originalName, npc) }
    }

    fun deleteNpc(npcName: String) {
        viewModelScope.launch { repository.deleteJournalNpc(campaignId, npcName) }
    }

    fun updateStoryEntryContent(
        entry: StoryEntryEntity,
        newContent: String,
        newRollSummary: String? = entry.rollSummary
    ) {
        viewModelScope.launch {
            repository.updateStoryEntry(
                entry.copy(
                    content = newContent.trim(),
                    rollSummary = newRollSummary?.trim()
                )
            )
        }
    }

    fun updateCharacterTestStats(
        hpCurrent: Int,
        hpMax: Int,
        xp: Int,
        gold: Int,
        level: Int,
        spellSlotsCurrent: Int,
        spellSlotsMax: Int,
        inspiration: Int
    ) {
        viewModelScope.launch {
            repository.updateCharacterTestStats(
                campaignId = campaignId,
                hpCurrent = hpCurrent,
                hpMax = hpMax,
                xp = xp,
                gold = gold,
                level = level,
                spellSlotsCurrent = spellSlotsCurrent,
                spellSlotsMax = spellSlotsMax,
                inspiration = inspiration
            )
        }
    }

    fun updateRoomLoreAndSecrets(
        roomPremise: String,
        storySummary: String,
        dmSecretNotes: String
    ) {
        viewModelScope.launch {
            repository.updateRoomLoreAndSecrets(
                campaignId = campaignId,
                roomPremise = roomPremise,
                storySummary = storySummary,
                dmSecretNotes = dmSecretNotes
            )
        }
    }

    fun updatePlayerNotes(notes: String) {
        viewModelScope.launch { repository.updatePlayerNotes(campaignId, notes) }
    }

    fun saveInventoryItem(
        existingId: Long?,
        name: String,
        description: String,
        category: ItemCategory,
        quantity: Int,
        effectHp: Int,
        isEquipped: Boolean
    ) {
        viewModelScope.launch {
            repository.saveInventoryItem(campaignId, existingId, name, description, category, quantity, effectHp, isEquipped)
        }
    }

    fun saveQuest(originalTitle: String?, quest: QuestEntry) {
        viewModelScope.launch { repository.updateJournalQuest(campaignId, originalTitle, quest) }
    }

    fun deleteQuest(title: String) {
        viewModelScope.launch { repository.deleteJournalQuest(campaignId, title) }
    }

    fun saveLocation(originalName: String?, location: LocationEntry) {
        viewModelScope.launch { repository.saveJournalLocation(campaignId, originalName, location) }
    }

    fun deleteLocation(locationName: String) {
        viewModelScope.launch { repository.deleteJournalLocation(campaignId, locationName) }
    }

    fun updateCombatState(combat: CombatState) {
        viewModelScope.launch { repository.updateCombatState(campaignId, combat) }
    }

    fun updateCharacterProfileTest(
        stats: CharacterStats,
        abilities: List<String>,
        statusEffects: List<String>,
        backstory: String
    ) {
        viewModelScope.launch {
            repository.updateCharacterProfileTest(campaignId, stats, abilities, statusEffects, backstory)
        }
    }

    fun toggleAbilityCooldown(abilityName: String) {
        viewModelScope.launch {
            repository.toggleAbilityCooldown(campaignId, abilityName)
        }
    }

    fun toggleAbilityRestType(abilityName: String) {
        viewModelScope.launch {
            repository.toggleAbilityRestType(campaignId, abilityName)
        }
    }

    fun deleteChapterSummary(chapterNumber: Int) {
        viewModelScope.launch {
            repository.deleteChapterSummary(campaignId, chapterNumber)
        }
    }

    fun generateNextChapterSummary(isAuto: Boolean = false) {
        if (_isSummarizingChapter.value) return
        viewModelScope.launch {
            val camp = repository.getCampaign(campaignId) ?: return@launch
            val existing = JsonListCodec.decodeChapterSummaries(camp.chapterSummariesJson)
            val lastSeq = existing.maxOfOrNull { it.upToSequence } ?: 0
            val unsummarized = repository.getStory(campaignId)
                .filter { it.sequenceIndex > lastSeq && StoryRole.fromName(it.role) != StoryRole.SYSTEM }
            if (unsummarized.size < (if (isAuto) 10 else 2)) {
                if (!isAuto) _chapterSummaryStatus.value = "Özet için en az 2 yeni sahne kaydı gerekli."
                return@launch
            }
            _isSummarizingChapter.value = true
            _chapterSummaryStatus.value = if (isAuto) "Yeni bölüm özeti hazırlanıyor…" else "Bölüm özeti oluşturuluyor…"
            try {
                val chapter = aiService.generateChapterSummary(
                    campaign = camp,
                    chapterNumber = existing.size + 1,
                    entriesToSummarize = unsummarized.takeLast(20),
                    onStatusUpdate = { status -> _chapterSummaryStatus.value = status }
                )
                repository.appendChapterSummary(campaignId, chapter)
                _chapterSummaryStatus.value = "Bölüm ${chapter.chapterNumber} kaydedildi."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Chapter summary failed", e)
                if (!isAuto) {
                    _chapterSummaryStatus.value = formatAiErrorMessage(e, "Bölüm özeti oluşturulamadı.")
                } else {
                    _chapterSummaryStatus.value = null
                }
            } finally {
                _isSummarizingChapter.value = false
            }
        }
    }

    private fun maybeAutoSummarizeChapter() {
        viewModelScope.launch {
            val camp = repository.getCampaign(campaignId) ?: return@launch
            val existing = JsonListCodec.decodeChapterSummaries(camp.chapterSummariesJson)
            val lastSeq = existing.maxOfOrNull { it.upToSequence } ?: 0
            val count = repository.getStory(campaignId)
                .count { it.sequenceIndex > lastSeq && StoryRole.fromName(it.role) != StoryRole.SYSTEM }
            if (count >= 12) {
                generateNextChapterSummary(isAuto = true)
            }
        }
    }

    fun pendingRollFromCampaign(campaignEntity: CampaignEntity?): PendingRoll? =
        JsonListCodec.decodePendingRoll(campaignEntity?.pendingRollJson)

    fun suggestedActionsFromCampaign(campaignEntity: CampaignEntity?): List<String> =
        JsonListCodec.decodeStrings(campaignEntity?.suggestedActionsJson)

    fun journalFromCampaign(campaignEntity: CampaignEntity?): JournalState =
        JsonListCodec.decodeJournal(campaignEntity?.journalJson)

    fun combatFromCampaign(campaignEntity: CampaignEntity?): CombatState =
        JsonListCodec.decodeCombat(campaignEntity?.combatJson)

    fun chaptersFromCampaign(campaignEntity: CampaignEntity?): List<ChapterSummaryEntry> =
        JsonListCodec.decodeChapterSummaries(campaignEntity?.chapterSummariesJson)

    class Factory(
        private val campaignId: Long,
        private val repository: CampaignRepository,
        private val aiService: GameMasterAiService,
        private val isTestModeEnabled: StateFlow<Boolean> = MutableStateFlow(false),
        private val settingsManager: AppSettingsManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GameSessionViewModel(campaignId, repository, aiService, isTestModeEnabled, settingsManager) as T
    }
}
