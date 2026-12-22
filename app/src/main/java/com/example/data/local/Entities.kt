package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "campaigns")
data class CampaignEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val universeType: String,
    val customUniverseDesc: String,
    val storyTone: String,
    val currentSceneTitle: String,
    val storySummary: String,
    val pendingRollJson: String?,
    val suggestedActionsJson: String,
    val journalJson: String = "{}",
    val combatJson: String = "{}",
    val roomPremise: String = "",
    val dmSecretNotes: String = "",
    val playerNotes: String = "",
    val chapterSummariesJson: String = "[]",
    val lastUndoSnapshotJson: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "characters",
    foreignKeys = [
        ForeignKey(
            entity = CampaignEntity::class,
            parentColumns = ["id"],
            childColumns = ["campaignId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["campaignId"], unique = true)]
)
data class CharacterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val campaignId: Long,
    val name: String,
    val race: String,
    val characterClass: String,
    val subclassPath: String,
    val backstory: String,
    val abilitiesJson: String,
    val level: Int,
    val hpCurrent: Int,
    val hpMax: Int,
    val xp: Int,
    val xpNextLevel: Int,
    val gold: Int,
    val str: Int,
    val dex: Int,
    val con: Int,
    val intel: Int,
    val wis: Int,
    val cha: Int,
    val spellSlotsCurrent: Int = 0,
    val spellSlotsMax: Int = 0,
    val inspiration: Int = 0,
    val statusEffectsJson: String,
    val abilityCooldownsJson: String = "[]"
)

@Entity(
    tableName = "inventory_items",
    foreignKeys = [
        ForeignKey(
            entity = CampaignEntity::class,
            parentColumns = ["id"],
            childColumns = ["campaignId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["campaignId"])]
)
data class InventoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val campaignId: Long,
    val name: String,
    val description: String,
    val category: String,
    val quantity: Int,
    val isEquipped: Boolean,
    val effectHp: Int
)

@Entity(
    tableName = "story_entries",
    foreignKeys = [
        ForeignKey(
            entity = CampaignEntity::class,
            parentColumns = ["id"],
            childColumns = ["campaignId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["campaignId", "sequenceIndex"])]
)
data class StoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val campaignId: Long,
    val sequenceIndex: Int,
    val role: String,
    val content: String,
    val sceneTitle: String?,
    val rollSummary: String?,
    val deltaBadgesJson: String,
    val aiProviderLabel: String? = null,
    val aiModelUsed: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "checkpoints",
    foreignKeys = [
        ForeignKey(
            entity = CampaignEntity::class,
            parentColumns = ["id"],
            childColumns = ["campaignId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["campaignId", "sequenceIndex"])]
)
data class CheckpointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val campaignId: Long,
    val sequenceIndex: Int,
    val label: String,
    val playerActionText: String,
    val snapshotJson: String,
    val createdAt: Long = System.currentTimeMillis()
)
