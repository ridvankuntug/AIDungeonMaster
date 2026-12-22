package com.example.domain.model

data class CharacterStats(
    val strength: Int = 10,
    val dexterity: Int = 10,
    val constitution: Int = 10,
    val intelligence: Int = 10,
    val wisdom: Int = 10,
    val charisma: Int = 10
) {
    fun valueFor(stat: AbilityStat): Int = when (stat) {
        AbilityStat.STR -> strength
        AbilityStat.DEX -> dexterity
        AbilityStat.CON -> constitution
        AbilityStat.INT -> intelligence
        AbilityStat.WIS -> wisdom
        AbilityStat.CHA -> charisma
    }

    fun updateStat(stat: AbilityStat, newValue: Int): CharacterStats {
        val clamped = newValue.coerceIn(3, 20)
        return when (stat) {
            AbilityStat.STR -> copy(strength = clamped)
            AbilityStat.DEX -> copy(dexterity = clamped)
            AbilityStat.CON -> copy(constitution = clamped)
            AbilityStat.INT -> copy(intelligence = clamped)
            AbilityStat.WIS -> copy(wisdom = clamped)
            AbilityStat.CHA -> copy(charisma = clamped)
        }
    }

    fun totalPoints(): Int = strength + dexterity + constitution + intelligence + wisdom + charisma
}

data class PendingRoll(
    val actionLabel: String,
    val stat: AbilityStat,
    val dc: Int,
    val reason: String,
    val rollMode: RollMode = RollMode.NORMAL
)

data class DiceRollResult(
    val diceLabel: String,
    val rawRoll: Int,
    val secondRawRoll: Int? = null,
    val rollMode: RollMode = RollMode.NORMAL,
    val usedInspiration: Boolean = false,
    val modifier: Int,
    val total: Int,
    val dc: Int?,
    val stat: AbilityStat?,
    val actionLabel: String,
    val isCriticalSuccess: Boolean,
    val isCriticalFailure: Boolean,
    val isSuccess: Boolean?
) {
    fun toCompactSummary(): String {
        val modPart = if (modifier >= 0) "+$modifier" else "$modifier"
        val statPart = stat?.let { "${it.shortCode} " } ?: ""
        val dcPart = dc?.let { " / DC $it" } ?: ""
        val dualPart = if (secondRawRoll != null && rollMode != RollMode.NORMAL) {
            val tag = if (rollMode == RollMode.ADVANTAGE) "Avantaj" else "Dezavantaj"
            val insp = if (usedInspiration) "·İlham" else ""
            " [$tag$insp: $rawRoll, $secondRawRoll -> seçilen $rawRoll]"
        } else {
            ""
        }
        val outcomePart = when {
            isCriticalSuccess -> " [Kritik Başarı!]"
            isCriticalFailure -> " [Kritik Hata!]"
            isSuccess == true -> " [Başarılı]"
            isSuccess == false -> " [Başarısız]"
            else -> ""
        }
        return "$statPart$diceLabel: $rawRoll ($modPart) = $total$dcPart$dualPart$outcomePart"
    }
}

data class InventoryDeltaItem(
    val name: String,
    val description: String,
    val category: ItemCategory,
    val quantity: Int = 1,
    val effectHp: Int = 0
)

data class NpcMemoryEvent(
    val summary: String,
    val delta: Int = 0,
    val sceneTitle: String = ""
)

data class NpcEntry(
    val name: String,
    val role: String,
    val attitude: NpcAttitude = NpcAttitude.NEUTRAL,
    val relationshipLabel: String = "",
    val relationshipScore: Int = 50,
    val note: String = "",
    val appearance: String = "",
    val voiceStyle: String = "",
    val history: List<NpcMemoryEvent> = emptyList()
)

data class ChapterSummaryEntry(
    val chapterNumber: Int,
    val title: String,
    val summary: String,
    val upToSequence: Int,
    val createdAt: Long = System.currentTimeMillis()
)

data class AbilityCooldownEntry(
    val abilityName: String,
    val isExhausted: Boolean = false,
    val remainingRounds: Int = 0,
    val resetOnShortRest: Boolean = true
)

data class QuestEntry(
    val title: String,
    val summary: String,
    val status: QuestStatus = QuestStatus.ACTIVE
)

data class LocationEntry(
    val name: String,
    val typeOrOwner: String = "",
    val note: String = ""
)

data class JournalState(
    val quests: List<QuestEntry> = emptyList(),
    val npcs: List<NpcEntry> = emptyList(),
    val locations: List<LocationEntry> = emptyList()
)

data class CombatEnemy(
    val name: String,
    val hpCurrent: Int,
    val hpMax: Int,
    val ac: Int = 12,
    val status: String = "",
    val rangeBand: CombatRange = CombatRange.NEAR
)

data class CombatState(
    val isActive: Boolean = false,
    val round: Int = 1,
    val initiativeOrder: List<String> = emptyList(),
    val enemies: List<CombatEnemy> = emptyList()
)

data class StateDelta(
    val hpChange: Int = 0,
    val xpGain: Int = 0,
    val goldChange: Int = 0,
    val spellSlotsChange: Int = 0,
    val inspirationChange: Int = 0,
    val itemsAdded: List<InventoryDeltaItem> = emptyList(),
    val itemsRemoved: List<String> = emptyList(),
    val statusAdded: List<String> = emptyList(),
    val statusRemoved: List<String> = emptyList()
) {
    fun hasAnyChange(): Boolean =
        hpChange != 0 ||
            xpGain != 0 ||
            goldChange != 0 ||
            spellSlotsChange != 0 ||
            inspirationChange != 0 ||
            itemsAdded.isNotEmpty() ||
            itemsRemoved.isNotEmpty() ||
            statusAdded.isNotEmpty() ||
            statusRemoved.isNotEmpty()
}

data class GmTurnResponse(
    val sceneTitle: String,
    val narrative: String,
    val suggestedActions: List<String>,
    val pendingRoll: PendingRoll?,
    val stateDelta: StateDelta,
    val storySummaryUpdate: String?,
    val isCharacterFallen: Boolean = false,
    val journalUpdate: JournalState? = null,
    val combatUpdate: CombatState? = null,
    val roomPremiseUpdate: String? = null,
    val dmSecretNotesUpdate: String? = null,
    val aiProviderLabel: String? = null,
    val aiModelUsed: String? = null
)

data class CharacterSheetDraft(
    val name: String = "",
    val race: String = "İnsan",
    val characterClass: String = "Savaşçı",
    val subclassPath: String = "",
    val level: Int = 1,
    val backstory: String = "",
    val abilities: List<String> = emptyList(),
    val gold: Int = 25,
    val stats: CharacterStats = CharacterStats(
        strength = 14,
        dexterity = 12,
        constitution = 13,
        intelligence = 10,
        wisdom = 11,
        charisma = 12
    ),
    val startingItems: List<InventoryDeltaItem> = emptyList()
)

data class CharacterGenerationResult(
    val draft: CharacterSheetDraft,
    val providerLabel: String,
    val modelUsed: String
)
