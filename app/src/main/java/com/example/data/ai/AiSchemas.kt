package com.example.data.ai

import org.json.JSONArray
import org.json.JSONObject

data class AiSchemaSpec(
    val schemaName: String,
    val toolDescription: String,
    val requiredNonBlankKeys: List<String>,
    val maxOutputTokens: Int,
    private val geminiSchemaFactory: () -> JSONObject,
    private val strictJsonSchemaFactory: () -> JSONObject,
    private val promptGuideText: String
) {
    fun toGeminiSchema(): JSONObject = geminiSchemaFactory()
    fun toStrictJsonSchema(): JSONObject = strictJsonSchemaFactory()
    fun toPromptGuide(): String = promptGuideText
}

object AiSchemas {

    private fun obj(
        properties: Map<String, JSONObject>,
        required: List<String> = properties.keys.toList(),
        nullable: Boolean = false,
        strictAdditionalPropertiesFalse: Boolean = false
    ): JSONObject {
        val propsObj = JSONObject()
        properties.forEach { (k, v) -> propsObj.put(k, v) }
        val root = JSONObject()
        if (nullable && strictAdditionalPropertiesFalse) {
            root.put("type", JSONArray().put("object").put("null"))
        } else {
            root.put("type", "object")
            if (nullable) root.put("nullable", true)
        }
        root.put("properties", propsObj)
        if (required.isNotEmpty()) {
            root.put("required", JSONArray(required))
        }
        if (strictAdditionalPropertiesFalse) {
            root.put("additionalProperties", false)
        }
        return root
    }

    private fun str(desc: String? = null, nullable: Boolean = false, strictUnionNull: Boolean = false): JSONObject =
        JSONObject().apply {
            if (nullable && strictUnionNull) put("type", JSONArray().put("string").put("null"))
            else {
                put("type", "string")
                if (nullable) put("nullable", true)
            }
            if (!desc.isNullOrBlank()) put("description", desc)
        }

    private fun intType(desc: String? = null): JSONObject = JSONObject().apply {
        put("type", "integer")
        if (!desc.isNullOrBlank()) put("description", desc)
    }

    private fun boolType(): JSONObject = JSONObject().put("type", "boolean")

    private fun enumStr(values: List<String>): JSONObject = JSONObject().apply {
        put("type", "string")
        put("enum", JSONArray(values))
    }

    private fun arr(items: JSONObject): JSONObject = JSONObject().apply {
        put("type", "array")
        put("items", items)
    }

    private fun buildCharacterSchema(strict: Boolean): JSONObject = obj(
        strictAdditionalPropertiesFalse = strict,
        properties = linkedMapOf(
            "name" to str("Evrene uygun karakter adı"),
            "race" to str("Irk veya köken"),
            "characterClass" to str("Ana sınıf veya arketip"),
            "subclassPath" to str("Alt sınıf, yol, yemin veya anlaşma (yoksa boş)"),
            "level" to intType("1 ile 20 arası seviye"),
            "backstory" to str("2-3 cümlelik Türkçe geçmiş hikâyesi"),
            "abilities" to arr(str()),
            "gold" to intType(),
            "str" to intType(),
            "dex" to intType(),
            "con" to intType(),
            "intel" to intType(),
            "wis" to intType(),
            "cha" to intType(),
            "startingItems" to arr(
                obj(
                    strictAdditionalPropertiesFalse = strict,
                    properties = linkedMapOf(
                        "name" to str(),
                        "description" to str(),
                        "category" to enumStr(listOf("WEAPON", "ARMOR", "CONSUMABLE", "QUEST", "MISC")),
                        "quantity" to intType(),
                        "effectHp" to intType()
                    )
                )
            )
        )
    )

    private fun buildGmTurnSchema(strict: Boolean): JSONObject = obj(
        strictAdditionalPropertiesFalse = strict,
        properties = linkedMapOf(
            "sceneTitle" to str(),
            "narrative" to str(),
            "suggestedActions" to arr(str()),
            "pendingRoll" to obj(
                nullable = true,
                strictAdditionalPropertiesFalse = strict,
                properties = linkedMapOf(
                    "actionLabel" to str(),
                    "stat" to enumStr(listOf("STR", "DEX", "CON", "INT", "WIS", "CHA")),
                    "dc" to intType(),
                    "reason" to str(),
                    "rollMode" to enumStr(listOf("NORMAL", "ADVANTAGE", "DISADVANTAGE"))
                )
            ),
            "stateDelta" to obj(
                strictAdditionalPropertiesFalse = strict,
                properties = linkedMapOf(
                    "hpChange" to intType(),
                    "xpGain" to intType(),
                    "goldChange" to intType(),
                    "spellSlotsChange" to intType(),
                    "inspirationChange" to intType(),
                    "itemsAdded" to arr(
                        obj(
                            strictAdditionalPropertiesFalse = strict,
                            properties = linkedMapOf(
                                "name" to str(),
                                "description" to str(),
                                "category" to enumStr(listOf("WEAPON", "ARMOR", "CONSUMABLE", "QUEST", "MISC")),
                                "quantity" to intType(),
                                "effectHp" to intType()
                            )
                        )
                    ),
                    "itemsRemoved" to arr(str()),
                    "statusAdded" to arr(str()),
                    "statusRemoved" to arr(str())
                )
            ),
            "journalUpdate" to obj(
                nullable = true,
                strictAdditionalPropertiesFalse = strict,
                properties = linkedMapOf(
                    "quests" to arr(
                        obj(
                            strictAdditionalPropertiesFalse = strict,
                            properties = linkedMapOf(
                                "title" to str(),
                                "summary" to str(),
                                "status" to enumStr(listOf("ACTIVE", "COMPLETED", "FAILED"))
                            )
                        )
                    ),
                    "npcs" to arr(
                        obj(
                            strictAdditionalPropertiesFalse = strict,
                            properties = linkedMapOf(
                                "name" to str(),
                                "role" to str(),
                                "attitude" to enumStr(listOf("FRIENDLY", "NEUTRAL", "HOSTILE")),
                                "relationshipLabel" to str("Oyuncuyla ilişki durumu"),
                                "relationshipScore" to intType("0 ile 100 arası ilişki seviyesi"),
                                "appearance" to str("Kısa fiziksel görünüş etiketi"),
                                "voiceStyle" to str("Konuşma tarzı etiketi"),
                                "memoryEvent" to str("İlişkiyi etkileyen kısa olay"),
                                "memoryDelta" to intType("Olay puanı etkisi"),
                                "note" to str()
                            )
                        )
                    ),
                    "locations" to arr(
                        obj(
                            strictAdditionalPropertiesFalse = strict,
                            properties = linkedMapOf(
                                "name" to str("Mekân adı"),
                                "typeOrOwner" to str("Ne olduğu veya kime ait olduğu"),
                                "note" to str("Mekânla ilgili kısa not veya ipucu")
                            )
                        )
                    )
                )
            ),
            "combatUpdate" to obj(
                nullable = true,
                strictAdditionalPropertiesFalse = strict,
                properties = linkedMapOf(
                    "isActive" to boolType(),
                    "round" to intType(),
                    "initiativeOrder" to arr(str()),
                    "enemies" to arr(
                        obj(
                            strictAdditionalPropertiesFalse = strict,
                            properties = linkedMapOf(
                                "name" to str(),
                                "hpCurrent" to intType(),
                                "hpMax" to intType(),
                                "ac" to intType(),
                                "status" to str(),
                                "rangeBand" to enumStr(listOf("NEAR", "MID", "FAR"))
                            )
                        )
                    )
                )
            ),
            "storySummaryUpdate" to str(),
            "roomPremiseUpdate" to str("Oda kurgusu; değişiklik yoksa boş string"),
            "dmSecretNotesUpdate" to str("DM gizli notları; değişiklik yoksa boş string"),
            "isCharacterFallen" to boolType()
        ),
        required = if (strict) {
            listOf(
                "sceneTitle", "narrative", "suggestedActions", "pendingRoll",
                "stateDelta", "journalUpdate", "combatUpdate",
                "storySummaryUpdate", "roomPremiseUpdate", "dmSecretNotesUpdate", "isCharacterFallen"
            )
        } else {
            listOf("sceneTitle", "narrative", "suggestedActions", "stateDelta", "storySummaryUpdate", "isCharacterFallen")
        }
    )

    private fun buildChapterSummarySchema(strict: Boolean): JSONObject = obj(
        strictAdditionalPropertiesFalse = strict,
        properties = linkedMapOf(
            "title" to str("Bölüm için kısa, edebi Türkçe başlık"),
            "summary" to str("Önemli kararları, NPC gelişmelerini ve ipuçlarını içeren 3-5 cümlelik bölüm özeti")
        )
    )

    val characterSchema = AiSchemaSpec(
        schemaName = "rpg_character_sheet",
        toolDescription = "Üretilen Türkçe RPG karakter kâğıdını döndür.",
        requiredNonBlankKeys = listOf("name", "characterClass"),
        maxOutputTokens = 4096,
        geminiSchemaFactory = { buildCharacterSchema(strict = false) },
        strictJsonSchemaFactory = { buildCharacterSchema(strict = true) },
        promptGuideText = """
            YALNIZCA geçerli bir JSON nesnesi döndür. Şema alanları:
            {
              "name": string, "race": string, "characterClass": string, "subclassPath": string,
              "level": int (1-20), "backstory": string, "abilities": string[], "gold": int,
              "str": int, "dex": int, "con": int, "intel": int, "wis": int, "cha": int,
              "startingItems": [{"name": string, "description": string, "category": "WEAPON"|"ARMOR"|"CONSUMABLE"|"QUEST"|"MISC", "quantity": int, "effectHp": int}]
            }
        """.trimIndent()
    )

    val gmTurnSchema = AiSchemaSpec(
        schemaName = "rpg_gm_turn_response",
        toolDescription = "Kadim Zar Oyun Yöneticisi sahne yanıtını ve durum güncellemelerini döndür.",
        requiredNonBlankKeys = listOf("narrative"),
        maxOutputTokens = 6144,
        geminiSchemaFactory = { buildGmTurnSchema(strict = false) },
        strictJsonSchemaFactory = { buildGmTurnSchema(strict = true) },
        promptGuideText = """
            YALNIZCA geçerli bir JSON nesnesi döndür. Şema alanları:
            {
              "sceneTitle": string, "narrative": string (zorunlu, dolu Türkçe anlatım), "suggestedActions": string[],
              "pendingRoll": null | {"actionLabel": string, "stat": "STR"|"DEX"|"CON"|"INT"|"WIS"|"CHA", "dc": int, "reason": string, "rollMode": "NORMAL"|"ADVANTAGE"|"DISADVANTAGE"},
              "stateDelta": {"hpChange": int, "xpGain": int, "goldChange": int, "spellSlotsChange": int, "inspirationChange": int, "itemsAdded": [{"name": string, "description": string, "category": "WEAPON"|"ARMOR"|"CONSUMABLE"|"QUEST"|"MISC", "quantity": int, "effectHp": int}], "itemsRemoved": string[], "statusAdded": string[], "statusRemoved": string[]},
              "journalUpdate": null | {"quests": [{"title": string, "summary": string, "status": "ACTIVE"|"COMPLETED"|"FAILED"}], "npcs": [{"name": string, "role": string, "attitude": "FRIENDLY"|"NEUTRAL"|"HOSTILE", "relationshipLabel": string, "relationshipScore": int, "appearance": string, "voiceStyle": string, "memoryEvent": string, "memoryDelta": int, "note": string}], "locations": [{"name": string, "typeOrOwner": string, "note": string}]},
              "combatUpdate": null | {"isActive": boolean, "round": int, "initiativeOrder": string[], "enemies": [{"name": string, "hpCurrent": int, "hpMax": int, "ac": int, "status": string, "rangeBand": "NEAR"|"MID"|"FAR"}]},
              "storySummaryUpdate": string, "roomPremiseUpdate": string, "dmSecretNotesUpdate": string, "isCharacterFallen": boolean
            }
        """.trimIndent()
    )

    val chapterSummarySchema = AiSchemaSpec(
        schemaName = "rpg_chapter_summary",
        toolDescription = "Bölüm başlığı ve özetini döndür.",
        requiredNonBlankKeys = listOf("summary"),
        maxOutputTokens = 1024,
        geminiSchemaFactory = { buildChapterSummarySchema(strict = false) },
        strictJsonSchemaFactory = { buildChapterSummarySchema(strict = true) },
        promptGuideText = """
            YALNIZCA geçerli bir JSON nesnesi döndür:
            {"title": string, "summary": string}
        """.trimIndent()
    )
}
