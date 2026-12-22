package com.example.data.repository

import com.example.data.local.CampaignDao
import com.example.data.local.CampaignEntity
import com.example.data.local.CampaignWithCharacter
import com.example.data.local.CharacterDao
import com.example.data.local.CharacterEntity
import com.example.data.local.CheckpointDao
import com.example.data.local.CheckpointEntity
import com.example.data.local.InventoryDao
import com.example.data.local.InventoryItemEntity
import com.example.data.local.StoryDao
import com.example.data.local.StoryEntryEntity
import com.example.domain.model.AbilityCooldownEntry
import com.example.domain.model.AbilityStat
import com.example.domain.model.ChapterSummaryEntry
import com.example.domain.model.CharacterSheetDraft
import com.example.domain.model.CharacterStats
import com.example.domain.model.CombatState
import com.example.domain.model.GmTurnResponse
import com.example.domain.model.ItemCategory
import com.example.domain.model.LocationEntry
import com.example.domain.model.NpcEntry
import com.example.domain.model.QuestEntry
import com.example.domain.model.StateDelta
import com.example.domain.model.StoryRole
import com.example.domain.model.StoryTone
import com.example.domain.model.UniverseType
import com.example.domain.rules.RpgRulesEngine
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

private const val MAX_CHECKPOINTS_PER_CAMPAIGN = 120

fun CharacterEntity.toStats(): CharacterStats = CharacterStats(
    strength = str,
    dexterity = dex,
    constitution = con,
    intelligence = intel,
    wisdom = wis,
    charisma = cha
)

class CampaignRepository(
    private val campaignDao: CampaignDao,
    private val characterDao: CharacterDao,
    private val inventoryDao: InventoryDao,
    private val storyDao: StoryDao,
    private val checkpointDao: CheckpointDao
) {
    fun observeCampaigns(): Flow<List<CampaignWithCharacter>> =
        campaignDao.observeAllCampaignsWithCharacters()

    fun observeCampaign(campaignId: Long): Flow<CampaignEntity?> =
        campaignDao.observeCampaign(campaignId)

    fun observeCharacter(campaignId: Long): Flow<CharacterEntity?> =
        characterDao.observeCharacter(campaignId)

    fun observeInventory(campaignId: Long): Flow<List<InventoryItemEntity>> =
        inventoryDao.observeInventory(campaignId)

    fun observeStory(campaignId: Long): Flow<List<StoryEntryEntity>> =
        storyDao.observeEntries(campaignId)

    fun observeCheckpoints(campaignId: Long): Flow<List<CheckpointEntity>> =
        checkpointDao.observeCheckpoints(campaignId)

    suspend fun getCampaign(campaignId: Long): CampaignEntity? =
        campaignDao.getCampaignById(campaignId)

    suspend fun getCharacter(campaignId: Long): CharacterEntity? =
        characterDao.getCharacter(campaignId)

    suspend fun getInventory(campaignId: Long): List<InventoryItemEntity> =
        inventoryDao.getInventory(campaignId)

    suspend fun getStory(campaignId: Long): List<StoryEntryEntity> =
        storyDao.getEntries(campaignId)

    suspend fun deleteCampaign(campaignId: Long) {
        campaignDao.deleteCampaignById(campaignId)
    }

    suspend fun renameCampaign(campaignId: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isBlank()) return
        val existing = campaignDao.getCampaignById(campaignId) ?: return
        campaignDao.updateCampaign(existing.copy(title = clean))
    }

    suspend fun duplicateCampaign(campaignId: Long): Long? {
        val source = campaignDao.getCampaignById(campaignId) ?: return null
        val now = System.currentTimeMillis()
        val newTitle = "${source.title.take(36)} (Kopya)"
        val newId = campaignDao.insertCampaign(
            source.copy(
                id = 0L,
                title = newTitle,
                lastUndoSnapshotJson = null,
                createdAt = now,
                lastPlayedAt = now
            )
        )
        characterDao.getCharacter(campaignId)?.let { ch ->
            characterDao.insertCharacter(ch.copy(id = 0L, campaignId = newId))
        }
        val items = inventoryDao.getInventory(campaignId).map { it.copy(id = 0L, campaignId = newId) }
        if (items.isNotEmpty()) inventoryDao.insertItems(items)
        val story = storyDao.getEntries(campaignId)
        story.forEach { entry ->
            storyDao.insertEntry(entry.copy(id = 0L, campaignId = newId))
        }
        val cps = checkpointDao.getCheckpoints(campaignId)
        cps.forEach { cp ->
            checkpointDao.insertCheckpoint(cp.copy(id = 0L, campaignId = newId))
        }
        return newId
    }

    suspend fun createCampaignWithCharacter(
        universe: UniverseType,
        customUniverseDesc: String,
        storyTone: StoryTone,
        draft: CharacterSheetDraft
    ): Long {
        val now = System.currentTimeMillis()
        val safeLevel = draft.level.coerceIn(1, RpgRulesEngine.MAX_LEVEL)
        val maxHp = RpgRulesEngine.calculateMaxHp(
            level = safeLevel,
            constitution = draft.stats.constitution,
            characterClass = draft.characterClass
        )
        val xpNext = RpgRulesEngine.xpThresholdForNextLevel(safeLevel)
        val maxSlots = RpgRulesEngine.spellSlotsForClassAndLevel(draft.characterClass, safeLevel)
        val titleSuffix = draft.name.ifBlank { "İsimsiz Kahraman" }
        val campaignTitle = "$titleSuffix — ${universe.shortLabel}"

        val campaignId = campaignDao.insertCampaign(
            CampaignEntity(
                title = campaignTitle,
                universeType = universe.name,
                customUniverseDesc = customUniverseDesc.trim(),
                storyTone = storyTone.name,
                currentSceneTitle = "Açılış Sahnesi",
                storySummary = "",
                pendingRollJson = null,
                suggestedActionsJson = "[]",
                journalJson = "{}",
                combatJson = "{}",
                roomPremise = "",
                dmSecretNotes = "",
                playerNotes = "",
                createdAt = now,
                lastPlayedAt = now
            )
        )

        characterDao.insertCharacter(
            CharacterEntity(
                campaignId = campaignId,
                name = draft.name.trim().ifBlank { "Adsız Yolcu" },
                race = draft.race.trim().ifBlank { "İnsan" },
                characterClass = draft.characterClass.trim().ifBlank { "Gezgin" },
                subclassPath = draft.subclassPath.trim(),
                backstory = draft.backstory.trim(),
                abilitiesJson = JsonListCodec.encodeStrings(draft.abilities),
                level = safeLevel,
                hpCurrent = maxHp,
                hpMax = maxHp,
                xp = 0,
                xpNextLevel = xpNext,
                gold = draft.gold.coerceAtLeast(0),
                str = draft.stats.strength,
                dex = draft.stats.dexterity,
                con = draft.stats.constitution,
                intel = draft.stats.intelligence,
                wis = draft.stats.wisdom,
                cha = draft.stats.charisma,
                spellSlotsCurrent = maxSlots,
                spellSlotsMax = maxSlots,
                inspiration = 1,
                statusEffectsJson = "[]"
            )
        )

        val starterItems = draft.startingItems.ifEmpty {
            RpgRulesEngine.starterPackForClass(
                characterClass = draft.characterClass,
                isSciFi = universe == UniverseType.CYBERPUNK || universe == UniverseType.POST_APOC
            )
        }
        val equippedCategories = mutableSetOf<String>()
        val itemEntities = starterItems.map { item ->
            val shouldEquip = (item.category == ItemCategory.WEAPON || item.category == ItemCategory.ARMOR) &&
                equippedCategories.add(item.category.name)
            InventoryItemEntity(
                campaignId = campaignId,
                name = item.name.trim(),
                description = item.description.trim(),
                category = item.category.name,
                quantity = item.quantity.coerceAtLeast(1),
                isEquipped = shouldEquip,
                effectHp = item.effectHp.coerceAtLeast(0)
            )
        }
        if (itemEntities.isNotEmpty()) {
            inventoryDao.insertItems(itemEntities)
        }
        return campaignId
    }

    suspend fun appendStoryEntry(
        campaignId: Long,
        role: StoryRole,
        content: String,
        sceneTitle: String? = null,
        rollSummary: String? = null,
        deltaBadges: List<String> = emptyList(),
        aiProviderLabel: String? = null,
        aiModelUsed: String? = null
    ): Long {
        val nextSeq = storyDao.getMaxSequenceIndex(campaignId) + 1
        val id = storyDao.insertEntry(
            StoryEntryEntity(
                campaignId = campaignId,
                sequenceIndex = nextSeq,
                role = role.name,
                content = content,
                sceneTitle = sceneTitle,
                rollSummary = rollSummary,
                deltaBadgesJson = JsonListCodec.encodeStrings(deltaBadges),
                aiProviderLabel = aiProviderLabel,
                aiModelUsed = aiModelUsed
            )
        )
        campaignDao.getCampaignById(campaignId)?.let { existing ->
            campaignDao.updateCampaign(existing.copy(lastPlayedAt = System.currentTimeMillis()))
        }
        return id
    }

    suspend fun applyGmTurnResponse(
        campaignId: Long,
        response: GmTurnResponse
    ): List<String> {
        val deltaBadges = applyStateDelta(campaignId, response.stateDelta)
        val existingCampaign = campaignDao.getCampaignById(campaignId)
        if (existingCampaign != null) {
            val newScene = response.sceneTitle.ifBlank { existingCampaign.currentSceneTitle }
            val updatedSummary = response.storySummaryUpdate
                ?.takeIf { it.isNotBlank() }
                ?: existingCampaign.storySummary

            val mergedJournalJson = if (response.journalUpdate != null) {
                val merged = JsonListCodec.mergeJournal(
                    JsonListCodec.decodeJournal(existingCampaign.journalJson),
                    response.journalUpdate
                )
                JsonListCodec.encodeJournal(merged)
            } else {
                existingCampaign.journalJson
            }

            val updatedCombatJson = if (response.combatUpdate != null) {
                JsonListCodec.encodeCombat(response.combatUpdate)
            } else {
                existingCampaign.combatJson
            }

            val updatedPremise = response.roomPremiseUpdate
                ?.takeIf { it.isNotBlank() }
                ?: existingCampaign.roomPremise

            val updatedSecretNotes = response.dmSecretNotesUpdate
                ?.takeIf { it.isNotBlank() }
                ?: existingCampaign.dmSecretNotes

            campaignDao.updateCampaign(
                existingCampaign.copy(
                    currentSceneTitle = newScene,
                    storySummary = updatedSummary,
                    pendingRollJson = JsonListCodec.encodePendingRoll(response.pendingRoll),
                    suggestedActionsJson = JsonListCodec.encodeStrings(response.suggestedActions),
                    journalJson = mergedJournalJson,
                    combatJson = updatedCombatJson,
                    roomPremise = updatedPremise,
                    dmSecretNotes = updatedSecretNotes,
                    lastPlayedAt = System.currentTimeMillis()
                )
            )
        }
        val badges = buildList {
            addAll(deltaBadges)
            if (response.isCharacterFallen) add("Karakter Yere Düştü")
        }
        appendStoryEntry(
            campaignId = campaignId,
            role = StoryRole.GM,
            content = response.narrative.trim(),
            sceneTitle = response.sceneTitle.ifBlank { null },
            deltaBadges = badges,
            aiProviderLabel = response.aiProviderLabel,
            aiModelUsed = response.aiModelUsed
        )
        return badges
    }

    suspend fun clearPendingRoll(campaignId: Long) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        campaignDao.updateCampaign(campaign.copy(pendingRollJson = null))
    }

    suspend fun consumeInspiration(campaignId: Long): Boolean {
        val char = characterDao.getCharacter(campaignId) ?: return false
        if (char.inspiration <= 0) return false
        characterDao.updateCharacter(char.copy(inspiration = char.inspiration - 1))
        return true
    }

    suspend fun adjustSpellSlot(campaignId: Long, delta: Int) {
        val char = characterDao.getCharacter(campaignId) ?: return
        if (char.spellSlotsMax <= 0) return
        val updated = (char.spellSlotsCurrent + delta).coerceIn(0, char.spellSlotsMax)
        characterDao.updateCharacter(char.copy(spellSlotsCurrent = updated))
    }

    suspend fun performShortRest(campaignId: Long) {
        val char = characterDao.getCharacter(campaignId) ?: return
        val heal = (char.hpMax * 0.4f).toInt().coerceAtLeast(4)
        val newHp = (char.hpCurrent + heal).coerceAtMost(char.hpMax)
        val actualHeal = newHp - char.hpCurrent
        val isWarlock = "warlock" in char.characterClass.lowercase()
        val restoredSlots = when {
            char.spellSlotsMax <= 0 -> 0
            isWarlock -> char.spellSlotsMax
            else -> (char.spellSlotsCurrent + 1).coerceAtMost(char.spellSlotsMax)
        }
        val slotDiff = restoredSlots - char.spellSlotsCurrent

        val currentCooldowns = JsonListCodec.decodeAbilityCooldowns(char.abilityCooldownsJson)
        val resetCooldowns = currentCooldowns.map { cd ->
            if (cd.resetOnShortRest) cd.copy(isExhausted = false, remainingRounds = 0) else cd
        }
        val resetCount = currentCooldowns.count { it.isExhausted && it.resetOnShortRest }

        characterDao.updateCharacter(
            char.copy(
                hpCurrent = newHp,
                spellSlotsCurrent = restoredSlots,
                abilityCooldownsJson = JsonListCodec.encodeAbilityCooldowns(resetCooldowns)
            )
        )
        val badges = buildList {
            if (actualHeal > 0) add("+$actualHeal HP")
            if (slotDiff > 0) add("+$slotDiff Büyü Yuvası")
            if (resetCount > 0) add("$resetCount Yetenek Yenilendi")
        }
        appendStoryEntry(
            campaignId = campaignId,
            role = StoryRole.SYSTEM,
            content = "Kısa mola verildi. ${if (actualHeal > 0) "+$actualHeal HP toparlandı." else "Can zaten dolu."} ${if (slotDiff > 0) "+$slotDiff büyü yuvası yenilendi." else ""} ${if (resetCount > 0) "$resetCount yetenek hazır." else ""}".trim(),
            deltaBadges = badges
        )
    }

    suspend fun performLongRest(campaignId: Long) {
        val char = characterDao.getCharacter(campaignId) ?: return
        val healDiff = char.hpMax - char.hpCurrent
        val slotDiff = char.spellSlotsMax - char.spellSlotsCurrent
        val statuses = JsonListCodec.decodeStrings(char.statusEffectsJson)
        val keptStatuses = statuses.filterNot { s ->
            val low = s.lowercase()
            "yorgun" in low || "bitkin" in low || "tüken" in low || "tired" in low
        }
        val currentCooldowns = JsonListCodec.decodeAbilityCooldowns(char.abilityCooldownsJson)
        val resetCooldowns = currentCooldowns.map { it.copy(isExhausted = false, remainingRounds = 0) }
        val resetCount = currentCooldowns.count { it.isExhausted || it.remainingRounds > 0 }
        characterDao.updateCharacter(
            char.copy(
                hpCurrent = char.hpMax,
                spellSlotsCurrent = char.spellSlotsMax,
                statusEffectsJson = JsonListCodec.encodeStrings(keptStatuses),
                abilityCooldownsJson = JsonListCodec.encodeAbilityCooldowns(resetCooldowns)
            )
        )
        val badges = buildList {
            if (healDiff > 0) add("Tam Can (+$healDiff)")
            if (slotDiff > 0) add("Büyüler Doldu (+$slotDiff)")
            if (resetCount > 0) add("Tüm Yetenekler Hazır")
        }
        appendStoryEntry(
            campaignId = campaignId,
            role = StoryRole.SYSTEM,
            content = "Kamp kurularak uzun dinlenme yapıldı. Can, büyü yuvaları ve tüm yetenek bekleme süreleri yenilendi.",
            deltaBadges = badges
        )
    }

    suspend fun prepareActionWithUndoSnapshot(
        campaignId: Long,
        playerActionText: String
    ) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        val character = characterDao.getCharacter(campaignId) ?: return
        val inventory = inventoryDao.getInventory(campaignId)
        val nextSeq = storyDao.getMaxSequenceIndex(campaignId) + 1

        val snapshotJson = encodeSnapshot(
            playerActionText = playerActionText,
            fromSequenceIndex = nextSeq,
            campaign = campaign,
            character = character,
            inventory = inventory
        )

        checkpointDao.insertCheckpoint(
            CheckpointEntity(
                campaignId = campaignId,
                sequenceIndex = nextSeq,
                label = "${campaign.currentSceneTitle} • ${playerActionText.take(36)}",
                playerActionText = playerActionText,
                snapshotJson = snapshotJson
            )
        )
        checkpointDao.trimOldCheckpoints(campaignId, MAX_CHECKPOINTS_PER_CAMPAIGN)

        campaignDao.updateCampaign(
            campaign.copy(
                pendingRollJson = null,
                lastUndoSnapshotJson = snapshotJson,
                lastPlayedAt = System.currentTimeMillis()
            )
        )

        storyDao.insertEntry(
            StoryEntryEntity(
                campaignId = campaignId,
                sequenceIndex = nextSeq,
                role = StoryRole.PLAYER.name,
                content = playerActionText,
                sceneTitle = null,
                rollSummary = null,
                deltaBadgesJson = "[]"
            )
        )
    }

    suspend fun undoLastAction(campaignId: Long): String? {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return null
        val snapshotRaw = campaign.lastUndoSnapshotJson ?: return null
        val restoredText = restoreFromSnapshotJson(campaignId, snapshotRaw) ?: return null

        val previousCheckpoint = checkpointDao.getCheckpoints(campaignId).firstOrNull()
        campaignDao.getCampaignById(campaignId)?.let { updated ->
            campaignDao.updateCampaign(
                updated.copy(lastUndoSnapshotJson = previousCheckpoint?.snapshotJson)
            )
        }
        return restoredText
    }

    suspend fun restoreToCheckpoint(checkpoint: CheckpointEntity): String? {
        val restoredText = restoreFromSnapshotJson(checkpoint.campaignId, checkpoint.snapshotJson) ?: return null
        val nextLatest = checkpointDao.getCheckpoints(checkpoint.campaignId).firstOrNull()
        campaignDao.getCampaignById(checkpoint.campaignId)?.let { updated ->
            campaignDao.updateCampaign(
                updated.copy(lastUndoSnapshotJson = nextLatest?.snapshotJson)
            )
        }
        return restoredText
    }

    suspend fun branchCampaignFromCheckpoint(checkpoint: CheckpointEntity): Long? {
        val sourceCampaign = campaignDao.getCampaignById(checkpoint.campaignId) ?: return null
        val snapshot = runCatching { JSONObject(checkpoint.snapshotJson) }.getOrNull() ?: return null
        val campObj = snapshot.optJSONObject("campaign")
        val charObj = snapshot.optJSONObject("character")
        val invArr = snapshot.optJSONArray("inventory")
        val fromSeq = snapshot.optInt("fromSequenceIndex", Int.MAX_VALUE)

        val newTitle = "${sourceCampaign.title.take(28)} (Dal)"
        val newCampaignId = campaignDao.insertCampaign(
            CampaignEntity(
                title = newTitle,
                universeType = sourceCampaign.universeType,
                customUniverseDesc = sourceCampaign.customUniverseDesc,
                storyTone = sourceCampaign.storyTone,
                currentSceneTitle = campObj?.optString("currentSceneTitle", sourceCampaign.currentSceneTitle)
                    ?: sourceCampaign.currentSceneTitle,
                storySummary = campObj?.optString("storySummary", sourceCampaign.storySummary)
                    ?: sourceCampaign.storySummary,
                pendingRollJson = campObj?.let {
                    if (it.isNull("pendingRollJson")) null else it.optString("pendingRollJson").takeIf { s -> s.isNotBlank() }
                },
                suggestedActionsJson = campObj?.optString("suggestedActionsJson", "[]") ?: "[]",
                journalJson = campObj?.optString("journalJson", "{}") ?: "{}",
                combatJson = campObj?.optString("combatJson", "{}") ?: "{}",
                roomPremise = campObj?.optString("roomPremise", sourceCampaign.roomPremise)
                    ?: sourceCampaign.roomPremise,
                dmSecretNotes = campObj?.optString("dmSecretNotes", sourceCampaign.dmSecretNotes)
                    ?: sourceCampaign.dmSecretNotes,
                playerNotes = campObj?.optString("playerNotes", sourceCampaign.playerNotes)
                    ?: sourceCampaign.playerNotes,
                chapterSummariesJson = campObj?.optString("chapterSummariesJson", sourceCampaign.chapterSummariesJson)
                    ?: sourceCampaign.chapterSummariesJson,
                lastUndoSnapshotJson = null,
                createdAt = System.currentTimeMillis(),
                lastPlayedAt = System.currentTimeMillis()
            )
        )

        val sourceChar = characterDao.getCharacter(checkpoint.campaignId)
        if (sourceChar != null && charObj != null) {
            characterDao.insertCharacter(
                sourceChar.copy(
                    id = 0L,
                    campaignId = newCampaignId,
                    level = charObj.optInt("level", sourceChar.level),
                    hpCurrent = charObj.optInt("hpCurrent", sourceChar.hpCurrent),
                    hpMax = charObj.optInt("hpMax", sourceChar.hpMax),
                    xp = charObj.optInt("xp", sourceChar.xp),
                    xpNextLevel = charObj.optInt("xpNextLevel", sourceChar.xpNextLevel),
                    gold = charObj.optInt("gold", sourceChar.gold),
                    str = charObj.optInt("str", sourceChar.str),
                    dex = charObj.optInt("dex", sourceChar.dex),
                    con = charObj.optInt("con", sourceChar.con),
                    intel = charObj.optInt("intel", sourceChar.intel),
                    wis = charObj.optInt("wis", sourceChar.wis),
                    cha = charObj.optInt("cha", sourceChar.cha),
                    spellSlotsCurrent = charObj.optInt("spellSlotsCurrent", sourceChar.spellSlotsCurrent),
                    spellSlotsMax = charObj.optInt("spellSlotsMax", sourceChar.spellSlotsMax),
                    inspiration = charObj.optInt("inspiration", sourceChar.inspiration),
                    statusEffectsJson = charObj.optString("statusEffectsJson", sourceChar.statusEffectsJson),
                    abilitiesJson = charObj.optString("abilitiesJson", sourceChar.abilitiesJson),
                    abilityCooldownsJson = charObj.optString("abilityCooldownsJson", sourceChar.abilityCooldownsJson)
                )
            )
        }

        if (invArr != null) {
            val copiedItems = mutableListOf<InventoryItemEntity>()
            for (i in 0 until invArr.length()) {
                val itemObj = invArr.optJSONObject(i) ?: continue
                copiedItems.add(
                    InventoryItemEntity(
                        campaignId = newCampaignId,
                        name = itemObj.optString("name"),
                        description = itemObj.optString("description"),
                        category = itemObj.optString("category", ItemCategory.MISC.name),
                        quantity = itemObj.optInt("quantity", 1),
                        isEquipped = itemObj.optBoolean("isEquipped", false),
                        effectHp = itemObj.optInt("effectHp", 0)
                    )
                )
            }
            if (copiedItems.isNotEmpty()) inventoryDao.insertItems(copiedItems)
        }

        val entriesToCopy = storyDao.getEntries(checkpoint.campaignId)
            .filter { it.sequenceIndex < fromSeq }
        entriesToCopy.forEach { entry ->
            storyDao.insertEntry(entry.copy(id = 0L, campaignId = newCampaignId))
        }
        return newCampaignId
    }

    private suspend fun restoreFromSnapshotJson(campaignId: Long, snapshotRaw: String): String? {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return null
        val snapshot = runCatching { JSONObject(snapshotRaw) }.getOrNull() ?: return null
        val playerText = snapshot.optString("playerActionText", "")
        val fromSeq = snapshot.optInt("fromSequenceIndex", Int.MAX_VALUE)

        storyDao.deleteFromSequence(campaignId, fromSeq)
        checkpointDao.deleteFromSequence(campaignId, fromSeq)

        val charObj = snapshot.optJSONObject("character")
        val currentChar = characterDao.getCharacter(campaignId)
        if (charObj != null && currentChar != null) {
            characterDao.updateCharacter(
                currentChar.copy(
                    level = charObj.optInt("level", currentChar.level),
                    hpCurrent = charObj.optInt("hpCurrent", currentChar.hpCurrent),
                    hpMax = charObj.optInt("hpMax", currentChar.hpMax),
                    xp = charObj.optInt("xp", currentChar.xp),
                    xpNextLevel = charObj.optInt("xpNextLevel", currentChar.xpNextLevel),
                    gold = charObj.optInt("gold", currentChar.gold),
                    str = charObj.optInt("str", currentChar.str),
                    dex = charObj.optInt("dex", currentChar.dex),
                    con = charObj.optInt("con", currentChar.con),
                    intel = charObj.optInt("intel", currentChar.intel),
                    wis = charObj.optInt("wis", currentChar.wis),
                    cha = charObj.optInt("cha", currentChar.cha),
                    spellSlotsCurrent = charObj.optInt("spellSlotsCurrent", currentChar.spellSlotsCurrent),
                    spellSlotsMax = charObj.optInt("spellSlotsMax", currentChar.spellSlotsMax),
                    inspiration = charObj.optInt("inspiration", currentChar.inspiration),
                    statusEffectsJson = charObj.optString("statusEffectsJson", currentChar.statusEffectsJson),
                    abilitiesJson = charObj.optString("abilitiesJson", currentChar.abilitiesJson),
                    abilityCooldownsJson = charObj.optString("abilityCooldownsJson", currentChar.abilityCooldownsJson)
                )
            )
        }

        val invArr = snapshot.optJSONArray("inventory")
        if (invArr != null) {
            inventoryDao.deleteAllForCampaign(campaignId)
            val restoredItems = mutableListOf<InventoryItemEntity>()
            for (i in 0 until invArr.length()) {
                val itemObj = invArr.optJSONObject(i) ?: continue
                restoredItems.add(
                    InventoryItemEntity(
                        campaignId = campaignId,
                        name = itemObj.optString("name"),
                        description = itemObj.optString("description"),
                        category = itemObj.optString("category", ItemCategory.MISC.name),
                        quantity = itemObj.optInt("quantity", 1),
                        isEquipped = itemObj.optBoolean("isEquipped", false),
                        effectHp = itemObj.optInt("effectHp", 0)
                    )
                )
            }
            if (restoredItems.isNotEmpty()) inventoryDao.insertItems(restoredItems)
        }

        val campObj = snapshot.optJSONObject("campaign")
        campaignDao.updateCampaign(
            campaign.copy(
                currentSceneTitle = campObj?.optString("currentSceneTitle", campaign.currentSceneTitle)
                    ?: campaign.currentSceneTitle,
                storySummary = campObj?.optString("storySummary", campaign.storySummary)
                    ?: campaign.storySummary,
                pendingRollJson = campObj?.let {
                    if (it.isNull("pendingRollJson")) null else it.optString("pendingRollJson").takeIf { s -> s.isNotBlank() }
                },
                suggestedActionsJson = campObj?.optString("suggestedActionsJson", "[]") ?: "[]",
                journalJson = campObj?.optString("journalJson", campaign.journalJson) ?: campaign.journalJson,
                combatJson = campObj?.optString("combatJson", campaign.combatJson) ?: campaign.combatJson,
                roomPremise = campObj?.optString("roomPremise", campaign.roomPremise) ?: campaign.roomPremise,
                dmSecretNotes = campObj?.optString("dmSecretNotes", campaign.dmSecretNotes) ?: campaign.dmSecretNotes,
                playerNotes = campObj?.optString("playerNotes", campaign.playerNotes) ?: campaign.playerNotes,
                chapterSummariesJson = campObj?.optString("chapterSummariesJson", campaign.chapterSummariesJson)
                    ?: campaign.chapterSummariesJson,
                lastPlayedAt = System.currentTimeMillis()
            )
        )
        return playerText
    }

    private fun encodeSnapshot(
        playerActionText: String,
        fromSequenceIndex: Int,
        campaign: CampaignEntity,
        character: CharacterEntity,
        inventory: List<InventoryItemEntity>
    ): String {
        val campJson = JSONObject()
            .put("currentSceneTitle", campaign.currentSceneTitle)
            .put("storySummary", campaign.storySummary)
            .put("pendingRollJson", campaign.pendingRollJson ?: JSONObject.NULL)
            .put("suggestedActionsJson", campaign.suggestedActionsJson)
            .put("journalJson", campaign.journalJson)
            .put("combatJson", campaign.combatJson)
            .put("roomPremise", campaign.roomPremise)
            .put("dmSecretNotes", campaign.dmSecretNotes)
            .put("playerNotes", campaign.playerNotes)
            .put("chapterSummariesJson", campaign.chapterSummariesJson)

        val charJson = JSONObject()
            .put("level", character.level)
            .put("hpCurrent", character.hpCurrent)
            .put("hpMax", character.hpMax)
            .put("xp", character.xp)
            .put("xpNextLevel", character.xpNextLevel)
            .put("gold", character.gold)
            .put("str", character.str)
            .put("dex", character.dex)
            .put("con", character.con)
            .put("intel", character.intel)
            .put("wis", character.wis)
            .put("cha", character.cha)
            .put("spellSlotsCurrent", character.spellSlotsCurrent)
            .put("spellSlotsMax", character.spellSlotsMax)
            .put("inspiration", character.inspiration)
            .put("statusEffectsJson", character.statusEffectsJson)
            .put("abilitiesJson", character.abilitiesJson)
            .put("abilityCooldownsJson", character.abilityCooldownsJson)

        val invArr = JSONArray()
        inventory.forEach { item ->
            invArr.put(
                JSONObject()
                    .put("name", item.name)
                    .put("description", item.description)
                    .put("category", item.category)
                    .put("quantity", item.quantity)
                    .put("isEquipped", item.isEquipped)
                    .put("effectHp", item.effectHp)
            )
        }

        return JSONObject()
            .put("playerActionText", playerActionText)
            .put("fromSequenceIndex", fromSequenceIndex)
            .put("campaign", campJson)
            .put("character", charJson)
            .put("inventory", invArr)
            .toString()
    }

    private suspend fun applyStateDelta(
        campaignId: Long,
        delta: StateDelta
    ): List<String> {
        val badges = mutableListOf<String>()
        val char = characterDao.getCharacter(campaignId) ?: return badges

        val newHp = (char.hpCurrent + delta.hpChange.coerceIn(-40, 40)).coerceIn(0, char.hpMax)
        val actualHpDiff = newHp - char.hpCurrent
        if (actualHpDiff != 0) badges += if (actualHpDiff > 0) "+$actualHpDiff HP" else "$actualHpDiff HP"

        val safeXp = delta.xpGain.coerceIn(0, 500)
        val newXp = char.xp + safeXp
        if (safeXp > 0) badges += "+$safeXp XP"

        val newGold = (char.gold + delta.goldChange.coerceIn(-500, 1000)).coerceAtLeast(0)
        val actualGoldDiff = newGold - char.gold
        if (actualGoldDiff != 0) badges += if (actualGoldDiff > 0) "+$actualGoldDiff Altın" else "$actualGoldDiff Altın"

        val newSlots = if (char.spellSlotsMax > 0) {
            (char.spellSlotsCurrent + delta.spellSlotsChange.coerceIn(-4, 4)).coerceIn(0, char.spellSlotsMax)
        } else 0
        val slotDiff = newSlots - char.spellSlotsCurrent
        if (slotDiff != 0) badges += if (slotDiff > 0) "+$slotDiff Büyü Yuvası" else "$slotDiff Büyü Yuvası"

        val newInsp = (char.inspiration + delta.inspirationChange.coerceIn(-2, 2)).coerceIn(0, 5)
        val inspDiff = newInsp - char.inspiration
        if (inspDiff > 0) badges += "+$inspDiff İlham!"

        val currentStatuses = JsonListCodec.decodeStrings(char.statusEffectsJson).toMutableList()
        delta.statusAdded.forEach { s ->
            val trimmed = s.trim()
            if (trimmed.isNotBlank() && currentStatuses.none { it.equals(trimmed, ignoreCase = true) }) {
                currentStatuses.add(trimmed)
                badges += "Durum: $trimmed"
            }
        }
        delta.statusRemoved.forEach { s ->
            val trimmed = s.trim()
            if (currentStatuses.removeAll { it.equals(trimmed, ignoreCase = true) }) {
                badges += "Geçti: $trimmed"
            }
        }

        characterDao.updateCharacter(
            char.copy(
                hpCurrent = newHp,
                xp = newXp,
                gold = newGold,
                spellSlotsCurrent = newSlots,
                inspiration = newInsp,
                statusEffectsJson = JsonListCodec.encodeStrings(currentStatuses)
            )
        )

        if (delta.itemsAdded.isNotEmpty() || delta.itemsRemoved.isNotEmpty()) {
            val existingItems = inventoryDao.getInventory(campaignId).toMutableList()
            delta.itemsAdded.forEach { add ->
                val cleanName = add.name.trim()
                if (cleanName.isNotBlank()) {
                    val match = existingItems.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                    if (match != null) {
                        val updated = match.copy(quantity = match.quantity + add.quantity.coerceAtLeast(1))
                        inventoryDao.updateItem(updated)
                        val idx = existingItems.indexOf(match)
                        if (idx >= 0) existingItems[idx] = updated
                    } else {
                        val newEntity = InventoryItemEntity(
                            campaignId = campaignId,
                            name = cleanName,
                            description = add.description.trim(),
                            category = add.category.name,
                            quantity = add.quantity.coerceAtLeast(1),
                            isEquipped = false,
                            effectHp = add.effectHp.coerceAtLeast(0)
                        )
                        val id = inventoryDao.insertItem(newEntity)
                        existingItems.add(newEntity.copy(id = id))
                    }
                    badges += "+$cleanName"
                }
            }
            delta.itemsRemoved.forEach { rem ->
                val match = existingItems.firstOrNull { it.name.equals(rem.trim(), ignoreCase = true) }
                if (match != null) {
                    if (match.quantity > 1) {
                        inventoryDao.updateItem(match.copy(quantity = match.quantity - 1))
                    } else {
                        inventoryDao.deleteItemById(match.id)
                    }
                    badges += "-${match.name}"
                }
            }
        }
        return badges
    }

    suspend fun toggleEquipItem(campaignId: Long, item: InventoryItemEntity) {
        if (item.category != ItemCategory.WEAPON.name && item.category != ItemCategory.ARMOR.name) return
        if (item.isEquipped) {
            inventoryDao.updateItem(item.copy(isEquipped = false))
        } else {
            inventoryDao.unequipCategory(campaignId, item.category)
            inventoryDao.updateItem(item.copy(isEquipped = true))
        }
    }

    suspend fun useConsumableItem(campaignId: Long, item: InventoryItemEntity) {
        if (item.category != ItemCategory.CONSUMABLE.name) return
        val char = characterDao.getCharacter(campaignId) ?: return
        val heal = item.effectHp.coerceAtLeast(6)
        val newHp = (char.hpCurrent + heal).coerceAtMost(char.hpMax)
        val gained = newHp - char.hpCurrent
        characterDao.updateCharacter(char.copy(hpCurrent = newHp))

        if (item.quantity > 1) {
            inventoryDao.updateItem(item.copy(quantity = item.quantity - 1))
        } else {
            inventoryDao.deleteItemById(item.id)
        }
        appendStoryEntry(
            campaignId = campaignId,
            role = StoryRole.SYSTEM,
            content = "${item.name} kullanıldı. ${if (gained > 0) "+$gained HP yenilendi." else "Can zaten tamamen dolu."}",
            deltaBadges = if (gained > 0) listOf("+$gained HP") else emptyList()
        )
    }

    suspend fun dropInventoryItem(item: InventoryItemEntity) {
        inventoryDao.deleteItemById(item.id)
    }

    suspend fun levelUpCharacter(campaignId: Long, statToBoost: AbilityStat) {
        val char = characterDao.getCharacter(campaignId) ?: return
        if (char.xp < char.xpNextLevel || char.level >= RpgRulesEngine.MAX_LEVEL) return

        val nextLevel = char.level + 1
        val updatedStats = char.toStats().updateStat(statToBoost, char.toStats().valueFor(statToBoost) + 1)
        val newMaxHp = RpgRulesEngine.calculateMaxHp(
            level = nextLevel,
            constitution = updatedStats.constitution,
            characterClass = char.characterClass
        ).coerceAtLeast(char.hpMax + 4)
        val newMaxSlots = RpgRulesEngine.spellSlotsForClassAndLevel(char.characterClass, nextLevel)
            .coerceAtLeast(char.spellSlotsMax)
        val nextThreshold = char.xpNextLevel + RpgRulesEngine.xpThresholdForNextLevel(nextLevel)

        characterDao.updateCharacter(
            char.copy(
                level = nextLevel,
                hpMax = newMaxHp,
                hpCurrent = newMaxHp,
                xpNextLevel = nextThreshold,
                spellSlotsMax = newMaxSlots,
                spellSlotsCurrent = newMaxSlots,
                str = updatedStats.strength,
                dex = updatedStats.dexterity,
                con = updatedStats.constitution,
                intel = updatedStats.intelligence,
                wis = updatedStats.wisdom,
                cha = updatedStats.charisma
            )
        )
        appendStoryEntry(
            campaignId = campaignId,
            role = StoryRole.SYSTEM,
            content = "${char.name}, Seviye $nextLevel oldu! Maks. Can $newMaxHp seviyesine çıktı ve ${statToBoost.turkishName} +1 arttı.",
            deltaBadges = listOf("Seviye $nextLevel", "+1 ${statToBoost.shortCode}", "Tam Can")
        )
    }

    suspend fun reviveAtInn(campaignId: Long) {
        val char = characterDao.getCharacter(campaignId) ?: return
        val restored = (char.hpMax / 2).coerceAtLeast(6)
        characterDao.updateCharacter(char.copy(hpCurrent = restored))
        appendStoryEntry(
            campaignId = campaignId,
            role = StoryRole.SYSTEM,
            content = "${char.name} yaralı hâlde hayata döndü ($restored/${char.hpMax} HP). Macera kaldığı yerden devam edebilir.",
            deltaBadges = listOf("+$restored HP")
        )
    }

    // --- Test Mode editing helpers ---
    suspend fun updateJournalNpc(
        campaignId: Long,
        originalName: String?,
        updatedNpc: NpcEntry
    ) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        val cleanName = updatedNpc.name.trim()
        if (cleanName.isBlank()) return
        val journal = JsonListCodec.decodeJournal(campaign.journalJson)
        val normalizedNpc = updatedNpc.copy(
            name = cleanName,
            role = updatedNpc.role.trim(),
            relationshipLabel = updatedNpc.relationshipLabel.trim(),
            relationshipScore = updatedNpc.relationshipScore.coerceIn(0, 100),
            note = updatedNpc.note.trim(),
            appearance = updatedNpc.appearance.trim(),
            voiceStyle = updatedNpc.voiceStyle.trim(),
            history = updatedNpc.history.takeLast(12)
        )
        val updatedList = journal.npcs.toMutableList()
        val matchIdx = if (!originalName.isNullOrBlank()) {
            updatedList.indexOfFirst { it.name.equals(originalName, ignoreCase = true) }
        } else {
            updatedList.indexOfFirst { it.name.equals(cleanName, ignoreCase = true) }
        }
        if (matchIdx >= 0) {
            updatedList[matchIdx] = normalizedNpc
        } else {
            updatedList.add(normalizedNpc)
        }
        campaignDao.updateCampaign(
            campaign.copy(
                journalJson = JsonListCodec.encodeJournal(journal.copy(npcs = updatedList)),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteJournalNpc(campaignId: Long, npcName: String) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        val journal = JsonListCodec.decodeJournal(campaign.journalJson)
        val filtered = journal.npcs.filterNot { it.name.equals(npcName, ignoreCase = true) }
        campaignDao.updateCampaign(
            campaign.copy(
                journalJson = JsonListCodec.encodeJournal(journal.copy(npcs = filtered)),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateStoryEntry(entry: StoryEntryEntity) {
        storyDao.updateEntry(entry)
    }

    suspend fun deleteStoryEntry(entryId: Long) {
        storyDao.deleteEntryById(entryId)
    }

    suspend fun updatePlayerNotes(campaignId: Long, notes: String) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        campaignDao.updateCampaign(
            campaign.copy(
                playerNotes = notes.trim(),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveInventoryItem(
        campaignId: Long,
        existingId: Long?,
        name: String,
        description: String,
        category: ItemCategory,
        quantity: Int,
        effectHp: Int,
        isEquipped: Boolean
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val canEquip = category == ItemCategory.WEAPON || category == ItemCategory.ARMOR
        if (canEquip && isEquipped) {
            inventoryDao.unequipCategory(campaignId, category.name)
        }
        val entity = InventoryItemEntity(
            id = existingId ?: 0L,
            campaignId = campaignId,
            name = cleanName,
            description = description.trim(),
            category = category.name,
            quantity = quantity.coerceIn(1, 999),
            isEquipped = canEquip && isEquipped,
            effectHp = effectHp.coerceIn(0, 500)
        )
        if (existingId != null && existingId > 0L) {
            inventoryDao.updateItem(entity)
        } else {
            inventoryDao.insertItem(entity)
        }
    }

    suspend fun updateJournalQuest(
        campaignId: Long,
        originalTitle: String?,
        updatedQuest: QuestEntry
    ) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        val cleanTitle = updatedQuest.title.trim()
        if (cleanTitle.isBlank()) return
        val journal = JsonListCodec.decodeJournal(campaign.journalJson)
        val normalized = updatedQuest.copy(title = cleanTitle, summary = updatedQuest.summary.trim())
        val updatedList = journal.quests.toMutableList()
        val matchIdx = if (!originalTitle.isNullOrBlank()) {
            updatedList.indexOfFirst { it.title.equals(originalTitle, ignoreCase = true) }
        } else {
            updatedList.indexOfFirst { it.title.equals(cleanTitle, ignoreCase = true) }
        }
        if (matchIdx >= 0) updatedList[matchIdx] = normalized else updatedList.add(normalized)
        campaignDao.updateCampaign(
            campaign.copy(
                journalJson = JsonListCodec.encodeJournal(journal.copy(quests = updatedList)),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteJournalQuest(campaignId: Long, questTitle: String) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        val journal = JsonListCodec.decodeJournal(campaign.journalJson)
        val filtered = journal.quests.filterNot { it.title.equals(questTitle, ignoreCase = true) }
        campaignDao.updateCampaign(
            campaign.copy(
                journalJson = JsonListCodec.encodeJournal(journal.copy(quests = filtered)),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveJournalLocation(
        campaignId: Long,
        originalName: String?,
        updatedLocation: LocationEntry
    ) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        val cleanName = updatedLocation.name.trim()
        if (cleanName.isBlank()) return
        val normalized = LocationEntry(
            name = cleanName,
            typeOrOwner = updatedLocation.typeOrOwner.trim(),
            note = updatedLocation.note.trim()
        )
        val journal = JsonListCodec.decodeJournal(campaign.journalJson)
        val updatedList = journal.locations.toMutableList()
        val matchIdx = if (!originalName.isNullOrBlank()) {
            updatedList.indexOfFirst { it.name.equals(originalName, ignoreCase = true) }
        } else {
            updatedList.indexOfFirst { it.name.equals(cleanName, ignoreCase = true) }
        }
        if (matchIdx >= 0) updatedList[matchIdx] = normalized else updatedList.add(normalized)
        campaignDao.updateCampaign(
            campaign.copy(
                journalJson = JsonListCodec.encodeJournal(journal.copy(locations = updatedList)),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteJournalLocation(campaignId: Long, locationName: String) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        val journal = JsonListCodec.decodeJournal(campaign.journalJson)
        val filtered = journal.locations.filterNot { it.name.equals(locationName, ignoreCase = true) }
        campaignDao.updateCampaign(
            campaign.copy(
                journalJson = JsonListCodec.encodeJournal(journal.copy(locations = filtered)),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateCombatState(campaignId: Long, combat: CombatState) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        campaignDao.updateCampaign(
            campaign.copy(
                combatJson = JsonListCodec.encodeCombat(combat),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateCharacterTestStats(
        campaignId: Long,
        hpCurrent: Int,
        hpMax: Int,
        xp: Int,
        gold: Int,
        level: Int,
        spellSlotsCurrent: Int,
        spellSlotsMax: Int,
        inspiration: Int
    ) {
        val char = characterDao.getCharacter(campaignId) ?: return
        val safeHpMax = hpMax.coerceAtLeast(1)
        val safeSlotsMax = spellSlotsMax.coerceIn(0, 20)
        characterDao.updateCharacter(
            char.copy(
                level = level.coerceIn(1, RpgRulesEngine.MAX_LEVEL),
                hpMax = safeHpMax,
                hpCurrent = hpCurrent.coerceIn(0, safeHpMax),
                xp = xp.coerceAtLeast(0),
                gold = gold.coerceAtLeast(0),
                spellSlotsMax = safeSlotsMax,
                spellSlotsCurrent = spellSlotsCurrent.coerceIn(0, safeSlotsMax),
                inspiration = inspiration.coerceIn(0, 10)
            )
        )
    }

    suspend fun updateCharacterProfileTest(
        campaignId: Long,
        stats: CharacterStats,
        abilities: List<String>,
        statusEffects: List<String>,
        backstory: String
    ) {
        val char = characterDao.getCharacter(campaignId) ?: return
        characterDao.updateCharacter(
            char.copy(
                str = stats.strength.coerceIn(3, 20),
                dex = stats.dexterity.coerceIn(3, 20),
                con = stats.constitution.coerceIn(3, 20),
                intel = stats.intelligence.coerceIn(3, 20),
                wis = stats.wisdom.coerceIn(3, 20),
                cha = stats.charisma.coerceIn(3, 20),
                abilitiesJson = JsonListCodec.encodeStrings(abilities.map { it.trim() }.filter { it.isNotBlank() }),
                statusEffectsJson = JsonListCodec.encodeStrings(statusEffects.map { it.trim() }.filter { it.isNotBlank() }),
                backstory = backstory.trim()
            )
        )
    }

    suspend fun updateRoomLoreAndSecrets(
        campaignId: Long,
        roomPremise: String,
        storySummary: String,
        dmSecretNotes: String
    ) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        campaignDao.updateCampaign(
            campaign.copy(
                roomPremise = roomPremise.trim(),
                storySummary = storySummary.trim(),
                dmSecretNotes = dmSecretNotes.trim(),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun appendChapterSummary(campaignId: Long, entry: ChapterSummaryEntry) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        val existing = JsonListCodec.decodeChapterSummaries(campaign.chapterSummariesJson).toMutableList()
        existing.add(entry)
        campaignDao.updateCampaign(
            campaign.copy(
                chapterSummariesJson = JsonListCodec.encodeChapterSummaries(existing),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteChapterSummary(campaignId: Long, chapterNumber: Int) {
        val campaign = campaignDao.getCampaignById(campaignId) ?: return
        val filtered = JsonListCodec.decodeChapterSummaries(campaign.chapterSummariesJson)
            .filterNot { it.chapterNumber == chapterNumber }
        campaignDao.updateCampaign(
            campaign.copy(
                chapterSummariesJson = JsonListCodec.encodeChapterSummaries(filtered),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleAbilityCooldown(campaignId: Long, abilityName: String, resetOnShortRest: Boolean = true) {
        val char = characterDao.getCharacter(campaignId) ?: return
        val list = JsonListCodec.decodeAbilityCooldowns(char.abilityCooldownsJson).toMutableList()
        val idx = list.indexOfFirst { it.abilityName.equals(abilityName, ignoreCase = true) }
        if (idx >= 0) {
            val cur = list[idx]
            list[idx] = cur.copy(isExhausted = !cur.isExhausted, remainingRounds = if (!cur.isExhausted) 0 else 0)
        } else {
            list.add(AbilityCooldownEntry(abilityName = abilityName, isExhausted = true, resetOnShortRest = resetOnShortRest))
        }
        characterDao.updateCharacter(char.copy(abilityCooldownsJson = JsonListCodec.encodeAbilityCooldowns(list)))
    }

    suspend fun toggleAbilityRestType(campaignId: Long, abilityName: String) {
        val char = characterDao.getCharacter(campaignId) ?: return
        val list = JsonListCodec.decodeAbilityCooldowns(char.abilityCooldownsJson).toMutableList()
        val idx = list.indexOfFirst { it.abilityName.equals(abilityName, ignoreCase = true) }
        if (idx >= 0) {
            val cur = list[idx]
            list[idx] = cur.copy(resetOnShortRest = !cur.resetOnShortRest)
        } else {
            list.add(AbilityCooldownEntry(abilityName = abilityName, isExhausted = false, resetOnShortRest = false))
        }
        characterDao.updateCharacter(char.copy(abilityCooldownsJson = JsonListCodec.encodeAbilityCooldowns(list)))
    }
}
