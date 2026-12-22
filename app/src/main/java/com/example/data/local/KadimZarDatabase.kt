package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CampaignEntity::class,
        CharacterEntity::class,
        InventoryItemEntity::class,
        StoryEntryEntity::class,
        CheckpointEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class KadimZarDatabase : RoomDatabase() {
    abstract fun campaignDao(): CampaignDao
    abstract fun characterDao(): CharacterDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun storyDao(): StoryDao
    abstract fun checkpointDao(): CheckpointDao

    companion object {
        @Volatile
        private var INSTANCE: KadimZarDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE campaigns ADD COLUMN lastUndoSnapshotJson TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE campaigns ADD COLUMN journalJson TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE campaigns ADD COLUMN combatJson TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE characters ADD COLUMN spellSlotsCurrent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE characters ADD COLUMN spellSlotsMax INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE characters ADD COLUMN inspiration INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS checkpoints (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        campaignId INTEGER NOT NULL,
                        sequenceIndex INTEGER NOT NULL,
                        label TEXT NOT NULL,
                        playerActionText TEXT NOT NULL,
                        snapshotJson TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(campaignId) REFERENCES campaigns(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_checkpoints_campaignId_sequenceIndex ON checkpoints(campaignId, sequenceIndex)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE campaigns ADD COLUMN roomPremise TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE campaigns ADD COLUMN dmSecretNotes TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE campaigns ADD COLUMN playerNotes TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE campaigns ADD COLUMN chapterSummariesJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE characters ADD COLUMN abilityCooldownsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE story_entries ADD COLUMN aiProviderLabel TEXT")
                db.execSQL("ALTER TABLE story_entries ADD COLUMN aiModelUsed TEXT")
            }
        }

        fun getInstance(context: Context): KadimZarDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KadimZarDatabase::class.java,
                    "kadim_zar.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7
                    )
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
