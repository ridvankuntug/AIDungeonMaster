package com.example.domain.rules

import com.example.domain.model.AbilityStat
import com.example.domain.model.CharacterStats
import com.example.domain.model.DiceRollResult
import com.example.domain.model.DiceType
import com.example.domain.model.InventoryDeltaItem
import com.example.domain.model.ItemCategory
import com.example.domain.model.PendingRoll
import kotlin.math.floor
import kotlin.random.Random

object RpgRulesEngine {
    const val POINT_BUY_TOTAL = 75
    const val MIN_POINT_BUY_STAT = 8
    const val MAX_POINT_BUY_STAT = 16
    const val MAX_LEVEL = 20

    fun abilityModifier(score: Int): Int = floor((score - 10) / 2.0).toInt()

    fun formatModifier(modifier: Int): String = if (modifier >= 0) "+$modifier" else "$modifier"

    fun proficiencyBonus(level: Int): Int = 2 + ((level.coerceIn(1, MAX_LEVEL) - 1) / 4)

    fun hitDieForClass(characterClass: String): Int {
        val c = characterClass.lowercase()
        return when {
            "barbar" in c -> 12
            "savaşçı" in c || "savasci" in c || "fighter" in c || "paladin" in c ||
                "şövalye" in c || "korucu" in c || "ranger" in c || "solo" in c -> 10
            "büyücü" in c || "buyucu" in c || "wizard" in c || "sorcerer" in c ||
                "netrunner" in c || "okült" in c || "okult" in c -> 6
            else -> 8
        }
    }

    fun calculateMaxHp(level: Int, constitution: Int, characterClass: String): Int {
        val safeLevel = level.coerceIn(1, MAX_LEVEL)
        val conMod = abilityModifier(constitution)
        val hitDie = hitDieForClass(characterClass)
        val firstLevelHp = (hitDie + conMod).coerceAtLeast(6)
        val perNextLevel = ((hitDie / 2) + 1 + conMod).coerceAtLeast(3)
        return firstLevelHp + (safeLevel - 1) * perNextLevel
    }

    fun xpThresholdForNextLevel(level: Int): Int {
        val safeLevel = level.coerceIn(1, MAX_LEVEL)
        return when (safeLevel) {
            1 -> 100
            2 -> 250
            3 -> 450
            4 -> 700
            5 -> 1000
            else -> 1000 + (safeLevel - 5) * 400
        }
    }

    fun spellSlotsForClassAndLevel(characterClass: String, level: Int): Int {
        val c = characterClass.lowercase()
        val safeLevel = level.coerceIn(1, MAX_LEVEL)
        return when {
            "warlock" in c -> when {
                safeLevel <= 1 -> 1
                safeLevel <= 10 -> 2
                safeLevel <= 16 -> 3
                else -> 4
            }
            "büyücü" in c || "buyucu" in c || "wizard" in c || "sorcerer" in c ||
                "rah" in c || "cleric" in c || "ozan" in c || "bard" in c ||
                "druid" in c || "okült" in c || "okult" in c || "netrunner" in c ->
                (2 + (safeLevel - 1)).coerceAtMost(9)
            "paladin" in c || "korucu" in c || "ranger" in c ->
                if (safeLevel < 2) 0 else (1 + (safeLevel / 2)).coerceAtMost(6)
            else -> 0
        }
    }

    fun rollDie(sides: Int, random: Random = Random.Default): Int = random.nextInt(1, sides + 1)

    fun rollCheck(
        pendingRoll: PendingRoll,
        stats: CharacterStats,
        level: Int,
        effectiveMode: com.example.domain.model.RollMode = pendingRoll.rollMode,
        usedInspiration: Boolean = false,
        random: Random = Random.Default
    ): DiceRollResult {
        val first = rollDie(20, random)
        val second = if (effectiveMode != com.example.domain.model.RollMode.NORMAL) {
            rollDie(20, random)
        } else {
            null
        }
        val chosen = when (effectiveMode) {
            com.example.domain.model.RollMode.ADVANTAGE -> maxOf(first, second ?: first)
            com.example.domain.model.RollMode.DISADVANTAGE -> minOf(first, second ?: first)
            com.example.domain.model.RollMode.NORMAL -> first
        }
        val discarded = when {
            second == null -> null
            chosen == first -> second
            else -> first
        }
        val mod = abilityModifier(stats.valueFor(pendingRoll.stat))
        val total = chosen + mod
        val isCritSuccess = chosen == 20
        val isCritFailure = chosen == 1
        val isSuccess = when {
            isCritSuccess -> true
            isCritFailure -> false
            else -> total >= pendingRoll.dc
        }
        return DiceRollResult(
            diceLabel = "D20",
            rawRoll = chosen,
            secondRawRoll = discarded,
            rollMode = effectiveMode,
            usedInspiration = usedInspiration,
            modifier = mod,
            total = total,
            dc = pendingRoll.dc,
            stat = pendingRoll.stat,
            actionLabel = pendingRoll.actionLabel,
            isCriticalSuccess = isCritSuccess,
            isCriticalFailure = isCritFailure,
            isSuccess = isSuccess
        )
    }

    fun rollFreeDie(
        diceType: DiceType,
        modifier: Int = 0,
        random: Random = Random.Default
    ): DiceRollResult {
        val raw = rollDie(diceType.sides, random)
        return DiceRollResult(
            diceLabel = diceType.label,
            rawRoll = raw,
            modifier = modifier,
            total = raw + modifier,
            dc = null,
            stat = null,
            actionLabel = "${diceType.label} Serbest Atış",
            isCriticalSuccess = diceType == DiceType.D20 && raw == 20,
            isCriticalFailure = diceType == DiceType.D20 && raw == 1,
            isSuccess = null
        )
    }

    fun roll4d6DropLowest(random: Random = Random.Default): Int {
        val rolls = List(4) { rollDie(6, random) }.sortedDescending()
        return rolls.take(3).sum()
    }

    fun rollAllStats(random: Random = Random.Default): CharacterStats = CharacterStats(
        strength = roll4d6DropLowest(random),
        dexterity = roll4d6DropLowest(random),
        constitution = roll4d6DropLowest(random),
        intelligence = roll4d6DropLowest(random),
        wisdom = roll4d6DropLowest(random),
        charisma = roll4d6DropLowest(random)
    )

    fun remainingPointBuy(stats: CharacterStats): Int = POINT_BUY_TOTAL - stats.totalPoints()

    fun starterPackForClass(characterClass: String, isSciFi: Boolean = false): List<InventoryDeltaItem> {
        val c = characterClass.lowercase()
        return if (isSciFi) {
            listOf(
                InventoryDeltaItem(
                    name = if ("netrunner" in c) "Siber-Deck Mk.II" else "Kinetik Tabanca",
                    description = "Güvenilir başlangıç ekipmanı.",
                    category = ItemCategory.WEAPON,
                    quantity = 1
                ),
                InventoryDeltaItem(
                    name = "Kevlar Ceket",
                    description = "Hafif koruma sağlayan şehir zırhı.",
                    category = ItemCategory.ARMOR,
                    quantity = 1
                ),
                InventoryDeltaItem(
                    name = "Nano-Onarım Kiti",
                    description = "Kısa sürede 10 HP yeniler.",
                    category = ItemCategory.CONSUMABLE,
                    quantity = 2,
                    effectHp = 10
                )
            )
        } else {
            val weaponName = when {
                "warlock" in c || "büyücü" in c || "buyucu" in c || "okült" in c -> "Rünlü Asa"
                "hırsız" in c || "hirsiz" in c || "rogue" in c -> "İkiz Hançer"
                "korucu" in c || "ranger" in c -> "Uzun Yay"
                "rah" in c || "cleric" in c -> "Gümüş Gürz"
                else -> "Çelik Uzun Kılıç"
            }
            listOf(
                InventoryDeltaItem(
                    name = weaponName,
                    description = "Yolculuğa hazır kaliteli bir silah.",
                    category = ItemCategory.WEAPON,
                    quantity = 1
                ),
                InventoryDeltaItem(
                    name = "Deri Zırh",
                    description = "Hafif ve esnek koruma sağlar.",
                    category = ItemCategory.ARMOR,
                    quantity = 1
                ),
                InventoryDeltaItem(
                    name = "Şifa İksiri",
                    description = "İçildiğinde 10 HP yeniler.",
                    category = ItemCategory.CONSUMABLE,
                    quantity = 2,
                    effectHp = 10
                ),
                InventoryDeltaItem(
                    name = "Yolcu Feneri",
                    description = "Karanlık dehlizleri aydınlatır.",
                    category = ItemCategory.MISC,
                    quantity = 1
                )
            )
        }
    }

    fun formatStatBlockForPrompt(stats: CharacterStats): String =
        AbilityStat.entries.joinToString(", ") { stat ->
            val v = stats.valueFor(stat)
            val mod = formatModifier(abilityModifier(v))
            "${stat.turkishName} $v ($mod)"
        }
}
