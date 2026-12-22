package com.example.data.repository

import com.example.domain.model.AbilityCooldownEntry
import com.example.domain.model.AbilityStat
import com.example.domain.model.ChapterSummaryEntry
import com.example.domain.model.CombatEnemy
import com.example.domain.model.CombatRange
import com.example.domain.model.CombatState
import com.example.domain.model.JournalState
import com.example.domain.model.LocationEntry
import com.example.domain.model.NpcAttitude
import com.example.domain.model.NpcEntry
import com.example.domain.model.NpcMemoryEvent
import com.example.domain.model.PendingRoll
import com.example.domain.model.QuestEntry
import com.example.domain.model.QuestStatus
import com.example.domain.model.RollMode
import org.json.JSONArray
import org.json.JSONObject

object JsonListCodec {
    fun encodeStrings(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeStrings(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx).takeIf { it.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }

    fun encodePendingRoll(roll: PendingRoll?): String? {
        if (roll == null) return null
        return JSONObject()
            .put("actionLabel", roll.actionLabel)
            .put("stat", roll.stat.key)
            .put("dc", roll.dc)
            .put("reason", roll.reason)
            .put("rollMode", roll.rollMode.name)
            .toString()
    }

    fun decodePendingRoll(json: String?): PendingRoll? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(json)
            PendingRoll(
                actionLabel = obj.optString("actionLabel", "Zar Kontrolü"),
                stat = AbilityStat.fromKey(obj.optString("stat", "WIS")),
                dc = obj.optInt("dc", 12).coerceIn(5, 25),
                reason = obj.optString("reason", ""),
                rollMode = RollMode.fromName(obj.optString("rollMode", "NORMAL"))
            )
        }.getOrNull()
    }

    fun encodeJournal(journal: JournalState): String {
        val questsArr = JSONArray()
        journal.quests.forEach { q ->
            questsArr.put(
                JSONObject()
                    .put("title", q.title)
                    .put("summary", q.summary)
                    .put("status", q.status.name)
            )
        }
        val npcsArr = JSONArray()
        journal.npcs.forEach { n ->
            val historyArr = JSONArray()
            n.history.takeLast(12).forEach { ev ->
                historyArr.put(
                    JSONObject()
                        .put("summary", ev.summary)
                        .put("delta", ev.delta)
                        .put("sceneTitle", ev.sceneTitle)
                )
            }
            npcsArr.put(
                JSONObject()
                    .put("name", n.name)
                    .put("role", n.role)
                    .put("attitude", n.attitude.name)
                    .put("relationshipLabel", n.relationshipLabel)
                    .put("relationshipScore", n.relationshipScore.coerceIn(0, 100))
                    .put("note", n.note)
                    .put("appearance", n.appearance)
                    .put("voiceStyle", n.voiceStyle)
                    .put("history", historyArr)
            )
        }
        val locArr = JSONArray()
        journal.locations.forEach { loc ->
            locArr.put(
                JSONObject()
                    .put("name", loc.name)
                    .put("typeOrOwner", loc.typeOrOwner)
                    .put("note", loc.note)
            )
        }

        return JSONObject()
            .put("quests", questsArr)
            .put("npcs", npcsArr)
            .put("locations", locArr)
            .toString()
    }

    private fun defaultRelationshipScore(attitude: NpcAttitude): Int = when (attitude) {
        NpcAttitude.FRIENDLY -> 75
        NpcAttitude.NEUTRAL -> 50
        NpcAttitude.HOSTILE -> 20
    }

    fun decodeJournal(json: String?): JournalState {
        if (json.isNullOrBlank() || json == "{}") return JournalState()
        return runCatching {
            val obj = JSONObject(json)
            val quests = mutableListOf<QuestEntry>()
            obj.optJSONArray("quests")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val qObj = arr.optJSONObject(i) ?: continue
                    val title = qObj.optString("title").trim()
                    if (title.isNotBlank()) {
                        quests.add(
                            QuestEntry(
                                title = title,
                                summary = qObj.optString("summary", "").trim(),
                                status = QuestStatus.fromName(qObj.optString("status"))
                            )
                        )
                    }
                }
            }
            val npcs = mutableListOf<NpcEntry>()
            obj.optJSONArray("npcs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val nObj = arr.optJSONObject(i) ?: continue
                    val name = nObj.optString("name").trim()
                    if (name.isNotBlank()) {
                        val attitude = NpcAttitude.fromName(nObj.optString("attitude"))
                        val rawScore = if (nObj.has("relationshipScore") && !nObj.isNull("relationshipScore")) {
                            nObj.optInt("relationshipScore", defaultRelationshipScore(attitude))
                        } else {
                            defaultRelationshipScore(attitude)
                        }
                        val history = mutableListOf<NpcMemoryEvent>()
                        nObj.optJSONArray("history")?.let { hArr ->
                            for (j in 0 until hArr.length()) {
                                val hObj = hArr.optJSONObject(j) ?: continue
                                val summary = hObj.optString("summary").trim()
                                if (summary.isNotBlank()) {
                                    history.add(
                                        NpcMemoryEvent(
                                            summary = summary,
                                            delta = hObj.optInt("delta", 0),
                                            sceneTitle = hObj.optString("sceneTitle", "").trim()
                                        )
                                    )
                                }
                            }
                        }
                        npcs.add(
                            NpcEntry(
                                name = name,
                                role = nObj.optString("role", "").trim(),
                                attitude = attitude,
                                relationshipLabel = nObj.optString("relationshipLabel", "").trim(),
                                relationshipScore = rawScore.coerceIn(0, 100),
                                note = nObj.optString("note", "").trim(),
                                appearance = nObj.optString("appearance", "").trim(),
                                voiceStyle = nObj.optString("voiceStyle", "").trim(),
                                history = history
                            )
                        )
                    }
                }
            }
            val locations = mutableListOf<LocationEntry>()
            obj.optJSONArray("locations")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val lObj = arr.optJSONObject(i)
                    if (lObj != null) {
                        val lName = lObj.optString("name").trim()
                        if (lName.isNotBlank()) {
                            locations.add(
                                LocationEntry(
                                    name = lName,
                                    typeOrOwner = lObj.optString("typeOrOwner", "").trim(),
                                    note = lObj.optString("note", "").trim()
                                )
                            )
                        }
                    } else {
                        val loc = arr.optString(i).trim()
                        if (loc.isNotBlank()) locations.add(LocationEntry(name = loc))
                    }
                }
            }
            JournalState(quests = quests, npcs = npcs, locations = locations)
        }.getOrDefault(JournalState())
    }

    fun mergeJournal(existing: JournalState, update: JournalState): JournalState {
        val questsMap = existing.quests.associateBy { it.title.lowercase() }.toMutableMap()
        update.quests.forEach { q ->
            if (q.title.isNotBlank()) questsMap[q.title.lowercase()] = q
        }
        val npcsMap = existing.npcs.associateBy { it.name.lowercase() }.toMutableMap()
        update.npcs.forEach { n ->
            if (n.name.isNotBlank()) {
                val key = n.name.lowercase()
                val prev = npcsMap[key]
                npcsMap[key] = if (prev != null) {
                    val combinedHistory = prev.history.toMutableList()
                    n.history.forEach { ev ->
                        val exists = combinedHistory.any {
                            it.summary.equals(ev.summary, ignoreCase = true)
                        }
                        if (!exists && ev.summary.isNotBlank()) {
                            combinedHistory.add(ev)
                        }
                    }
                    n.copy(
                        role = n.role.ifBlank { prev.role },
                        relationshipLabel = n.relationshipLabel.ifBlank { prev.relationshipLabel },
                        relationshipScore = n.relationshipScore.coerceIn(0, 100),
                        note = n.note.ifBlank { prev.note },
                        appearance = n.appearance.ifBlank { prev.appearance },
                        voiceStyle = n.voiceStyle.ifBlank { prev.voiceStyle },
                        history = combinedHistory.takeLast(12)
                    )
                } else {
                    n.copy(
                        relationshipScore = n.relationshipScore.coerceIn(0, 100),
                        history = n.history.takeLast(12)
                    )
                }
            }
        }
        val locMap = existing.locations.associateBy { it.name.lowercase() }.toMutableMap()
        update.locations.forEach { loc ->
            val cleanName = loc.name.trim()
            if (cleanName.isNotBlank()) {
                val key = cleanName.lowercase()
                val prev = locMap[key]
                locMap[key] = if (prev != null) {
                    LocationEntry(
                        name = cleanName,
                        typeOrOwner = loc.typeOrOwner.trim().ifBlank { prev.typeOrOwner },
                        note = loc.note.trim().ifBlank { prev.note }
                    )
                } else {
                    loc.copy(
                        name = cleanName,
                        typeOrOwner = loc.typeOrOwner.trim(),
                        note = loc.note.trim()
                    )
                }
            }
        }

        return JournalState(
            quests = questsMap.values.toList(),
            npcs = npcsMap.values.toList(),
            locations = locMap.values.toList()
        )
    }

    fun encodeCombat(combat: CombatState): String {
        val enemiesArr = JSONArray()
        combat.enemies.forEach { e ->
            enemiesArr.put(
                JSONObject()
                    .put("name", e.name)
                    .put("hpCurrent", e.hpCurrent)
                    .put("hpMax", e.hpMax)
                    .put("ac", e.ac)
                    .put("status", e.status)
                    .put("rangeBand", e.rangeBand.name)
            )
        }
        val initArr = JSONArray()
        combat.initiativeOrder.forEach { initArr.put(it) }

        return JSONObject()
            .put("isActive", combat.isActive)
            .put("round", combat.round)
            .put("initiativeOrder", initArr)
            .put("enemies", enemiesArr)
            .toString()
    }

    fun decodeCombat(json: String?): CombatState {
        if (json.isNullOrBlank() || json == "{}") return CombatState()
        return runCatching {
            val obj = JSONObject(json)
            val enemies = mutableListOf<CombatEnemy>()
            obj.optJSONArray("enemies")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val eObj = arr.optJSONObject(i) ?: continue
                    val name = eObj.optString("name").trim()
                    if (name.isNotBlank()) {
                        val hpMax = eObj.optInt("hpMax", 10).coerceAtLeast(1)
                        val hpCurrent = eObj.optInt("hpCurrent", hpMax).coerceIn(0, hpMax)
                        enemies.add(
                            CombatEnemy(
                                name = name,
                                hpCurrent = hpCurrent,
                                hpMax = hpMax,
                                ac = eObj.optInt("ac", 12).coerceIn(6, 25),
                                status = eObj.optString("status", "").trim(),
                                rangeBand = CombatRange.fromName(eObj.optString("rangeBand", CombatRange.NEAR.name))
                            )
                        )
                    }
                }
            }
            val initOrder = mutableListOf<String>()
            obj.optJSONArray("initiativeOrder")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { initOrder.add(it) }
                }
            }
            CombatState(
                isActive = obj.optBoolean("isActive", false),
                round = obj.optInt("round", 1).coerceAtLeast(1),
                initiativeOrder = initOrder,
                enemies = enemies
            )
        }.getOrDefault(CombatState())
    }

    fun encodeChapterSummaries(chapters: List<ChapterSummaryEntry>): String {
        val arr = JSONArray()
        chapters.forEach { ch ->
            arr.put(
                JSONObject()
                    .put("chapterNumber", ch.chapterNumber)
                    .put("title", ch.title)
                    .put("summary", ch.summary)
                    .put("upToSequence", ch.upToSequence)
                    .put("createdAt", ch.createdAt)
            )
        }
        return arr.toString()
    }

    fun decodeChapterSummaries(json: String?): List<ChapterSummaryEntry> {
        if (json.isNullOrBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val summary = obj.optString("summary").trim()
                if (summary.isBlank()) return@mapNotNull null
                ChapterSummaryEntry(
                    chapterNumber = obj.optInt("chapterNumber", i + 1).coerceAtLeast(1),
                    title = obj.optString("title", "Bölüm ${i + 1}").trim(),
                    summary = summary,
                    upToSequence = obj.optInt("upToSequence", 0),
                    createdAt = obj.optLong("createdAt", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeAbilityCooldowns(cooldowns: List<AbilityCooldownEntry>): String {
        val arr = JSONArray()
        cooldowns.forEach { cd ->
            arr.put(
                JSONObject()
                    .put("abilityName", cd.abilityName)
                    .put("isExhausted", cd.isExhausted)
                    .put("remainingRounds", cd.remainingRounds.coerceAtLeast(0))
                    .put("resetOnShortRest", cd.resetOnShortRest)
            )
        }
        return arr.toString()
    }

    fun decodeAbilityCooldowns(json: String?): List<AbilityCooldownEntry> {
        if (json.isNullOrBlank() || json == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("abilityName").trim()
                if (name.isBlank()) return@mapNotNull null
                AbilityCooldownEntry(
                    abilityName = name,
                    isExhausted = obj.optBoolean("isExhausted", false),
                    remainingRounds = obj.optInt("remainingRounds", 0).coerceAtLeast(0),
                    resetOnShortRest = obj.optBoolean("resetOnShortRest", true)
                )
            }
        }.getOrDefault(emptyList())
    }
}
