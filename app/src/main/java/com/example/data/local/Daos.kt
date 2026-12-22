package com.example.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CampaignWithCharacter(
    @Embedded val campaign: CampaignEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "campaignId"
    )
    val character: CharacterEntity?
)

@Dao
interface CampaignDao {
    @Transaction
    @Query("SELECT * FROM campaigns ORDER BY lastPlayedAt DESC")
    fun observeAllCampaignsWithCharacters(): Flow<List<CampaignWithCharacter>>

    @Query("SELECT * FROM campaigns WHERE id = :campaignId LIMIT 1")
    fun observeCampaign(campaignId: Long): Flow<CampaignEntity?>

    @Query("SELECT * FROM campaigns WHERE id = :campaignId LIMIT 1")
    suspend fun getCampaignById(campaignId: Long): CampaignEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCampaign(campaign: CampaignEntity): Long

    @Update
    suspend fun updateCampaign(campaign: CampaignEntity)

    @Query("DELETE FROM campaigns WHERE id = :campaignId")
    suspend fun deleteCampaignById(campaignId: Long)
}

@Dao
interface CharacterDao {
    @Query("SELECT * FROM characters WHERE campaignId = :campaignId LIMIT 1")
    fun observeCharacter(campaignId: Long): Flow<CharacterEntity?>

    @Query("SELECT * FROM characters WHERE campaignId = :campaignId LIMIT 1")
    suspend fun getCharacter(campaignId: Long): CharacterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCharacter(character: CharacterEntity): Long

    @Update
    suspend fun updateCharacter(character: CharacterEntity)
}

@Dao
interface InventoryDao {
    @Query("SELECT * FROM inventory_items WHERE campaignId = :campaignId ORDER BY isEquipped DESC, category ASC, id ASC")
    fun observeInventory(campaignId: Long): Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM inventory_items WHERE campaignId = :campaignId")
    suspend fun getInventory(campaignId: Long): List<InventoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: InventoryItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<InventoryItemEntity>)

    @Update
    suspend fun updateItem(item: InventoryItemEntity)

    @Query("DELETE FROM inventory_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("UPDATE inventory_items SET isEquipped = 0 WHERE campaignId = :campaignId AND category = :category")
    suspend fun unequipCategory(campaignId: Long, category: String)

    @Query("DELETE FROM inventory_items WHERE campaignId = :campaignId")
    suspend fun deleteAllForCampaign(campaignId: Long)
}

@Dao
interface StoryDao {
    @Query("SELECT * FROM story_entries WHERE campaignId = :campaignId ORDER BY sequenceIndex ASC")
    fun observeEntries(campaignId: Long): Flow<List<StoryEntryEntity>>

    @Query("SELECT * FROM story_entries WHERE campaignId = :campaignId ORDER BY sequenceIndex ASC")
    suspend fun getEntries(campaignId: Long): List<StoryEntryEntity>

    @Query("SELECT COALESCE(MAX(sequenceIndex), 0) FROM story_entries WHERE campaignId = :campaignId")
    suspend fun getMaxSequenceIndex(campaignId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: StoryEntryEntity): Long

    @Update
    suspend fun updateEntry(entry: StoryEntryEntity)

    @Query("DELETE FROM story_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Query("DELETE FROM story_entries WHERE campaignId = :campaignId AND sequenceIndex >= :fromSequence")
    suspend fun deleteFromSequence(campaignId: Long, fromSequence: Int)
}

@Dao
interface CheckpointDao {
    @Query("SELECT * FROM checkpoints WHERE campaignId = :campaignId ORDER BY sequenceIndex DESC")
    fun observeCheckpoints(campaignId: Long): Flow<List<CheckpointEntity>>

    @Query("SELECT * FROM checkpoints WHERE campaignId = :campaignId ORDER BY sequenceIndex DESC")
    suspend fun getCheckpoints(campaignId: Long): List<CheckpointEntity>

    @Query("SELECT * FROM checkpoints WHERE id = :checkpointId LIMIT 1")
    suspend fun getCheckpointById(checkpointId: Long): CheckpointEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCheckpoint(checkpoint: CheckpointEntity): Long

    @Query("DELETE FROM checkpoints WHERE campaignId = :campaignId AND sequenceIndex >= :fromSequence")
    suspend fun deleteFromSequence(campaignId: Long, fromSequence: Int)

    @Query("DELETE FROM checkpoints WHERE campaignId = :campaignId AND id NOT IN (SELECT id FROM checkpoints WHERE campaignId = :campaignId ORDER BY sequenceIndex DESC LIMIT :maxCount)")
    suspend fun trimOldCheckpoints(campaignId: Long, maxCount: Int)
}
