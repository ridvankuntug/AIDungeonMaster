package com.example.domain.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CosmicHorrorAccent
import com.example.ui.theme.CosmicHorrorSecondary
import com.example.ui.theme.CustomWorldAccent
import com.example.ui.theme.CustomWorldSecondary
import com.example.ui.theme.CyberpunkAccent
import com.example.ui.theme.CyberpunkSecondary
import com.example.ui.theme.DarkFantasyAccent
import com.example.ui.theme.DarkFantasySecondary
import com.example.ui.theme.HighFantasyAccent
import com.example.ui.theme.HighFantasySecondary
import com.example.ui.theme.PostApocAccent
import com.example.ui.theme.PostApocSecondary

enum class UniverseType(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val promptGuidance: String,
    val accentColor: Color,
    val secondaryColor: Color,
    val suggestedClasses: List<String>,
    val suggestedRaces: List<String>,
    val sampleCharacterPrompts: List<String>
) {
    DARK_FANTASY(
        displayName = "Karanlık Orta Çağ",
        shortLabel = "Karanlık Fantezi",
        description = "Sisli bataklıklar, lanetli kaleler, antik anlaşmalar ve acımasız gölgeler.",
        promptGuidance = "Gotik ve karanlık orta çağ fantezisi; sisli hanlar, lanetli kaleler, unutulmuş tanrılar ve yüksek risk.",
        accentColor = DarkFantasyAccent,
        secondaryColor = DarkFantasySecondary,
        suggestedClasses = listOf("Warlock", "Paladin", "Savaşçı", "Hırsız", "Büyücü", "Karanlık Korucu"),
        suggestedRaces = listOf("İnsan", "Tiefling", "Yarı-Elf", "Gölge Elf", "Cüce"),
        sampleCharacterPrompts = listOf(
            "Tiefling, 3. seviye Warlock, Fiend yolu, eski bir mühür bekçisi",
            "İnsan, 2. seviye Paladin, İntikam Yemini, lanetli kardeşini arayan şövalye",
            "Yarı-Elf Hırsız, 1. seviye, gölge loncasından kaçmış dedektif"
        )
    ),
    HIGH_FANTASY(
        displayName = "Yüksek Fantezi",
        shortLabel = "Yüksek Fantezi",
        description = "Uçan kuleler, ejderha dağları, kadim rünler ve destansı krallıklar.",
        promptGuidance = "Klasik destansı yüksek fantezi; sihirli ormanlar, kadim rünler, krallık entrikaları ve efsanevi yaratıklar.",
        accentColor = HighFantasyAccent,
        secondaryColor = HighFantasySecondary,
        suggestedClasses = listOf("Büyücü", "Korucu", "Ozan", "Rahip", "Barbar", "Warlock"),
        suggestedRaces = listOf("Elf", "Cüce", "İnsan", "Tiefling", "Ejderdoğan", "Buçukluk"),
        sampleCharacterPrompts = listOf(
            "Elf, 2. seviye Korucu, Gloom Stalker yolu, yalnız izci",
            "Cüce, 3. seviye Rahip, Demir Dövme yolu, rün ustası",
            "Ejderdoğan Ozan, 1. seviye, kadim efsaneler avcısı"
        )
    ),
    CYBERPUNK(
        displayName = "Siberpunk 2099",
        shortLabel = "Siberpunk",
        description = "Neon yağmuru altında megakentler, ağ korsanları ve kurumsal gölgeler.",
        promptGuidance = "Yağmurlu neon metropol, siber implantlar, megakorp komploları, yeraltı hacker ağları ve yüksek tempolu noir.",
        accentColor = CyberpunkAccent,
        secondaryColor = CyberpunkSecondary,
        suggestedClasses = listOf("Netrunner", "Solo", "Teknisyen", "Aracı", "Göçebe", "Gizli Ajan"),
        suggestedRaces = listOf("İnsan", "Siber-İnsan", "Sentetik", "Melez Biyo-Birim"),
        sampleCharacterPrompts = listOf(
            "Siber-İnsan, 2. seviye Netrunner, Hayalet Ağ yolu, eski şirket korsanı",
            "Sentetik, 3. seviye Solo, Sokak Samurayı yolu, soğukkanlı koruma",
            "İnsan Teknisyen, 1. seviye, drone tamircisi ve bilgi tüccarı"
        )
    ),
    COSMIC_HORROR(
        displayName = "Kozmik Gizem",
        shortLabel = "Kozmik Gizem",
        description = "Unutulmuş kütüphaneler, yasak yıldız haritaları ve sisli liman kasabaları.",
        promptGuidance = "1920'ler havasında gizem, bilinmeyenin gerilimi, yasak el yazmaları, akıl yürütme ve tekinsiz varlıklar.",
        accentColor = CosmicHorrorAccent,
        secondaryColor = CosmicHorrorSecondary,
        suggestedClasses = listOf("Araştırmacı", "Arkeolog", "Okültist", "Hekim", "Gazeteci", "Antikacı"),
        suggestedRaces = listOf("İnsan", "Lanetli Soy", "Yıldız Göçmeni"),
        sampleCharacterPrompts = listOf(
            "İnsan, 2. seviye Okültist, Yasak Kütüphane yolu, eski üniversite hocası",
            "İnsan Araştırmacı, 1. seviye, kayıp kardeşi izleyen gazeteci",
            "Lanetli Soy, 3. seviye Hekim, rüyalarında semboller gören cerrah"
        )
    ),
    POST_APOC(
        displayName = "Kül Çağı",
        shortLabel = "Kıyamet Sonrası",
        description = "Çorak bozkırlar, paslı sığınaklar, kervan yolları ve hayatta kalma mücadelesi.",
        promptGuidance = "Kıyamet sonrası çorak topraklar; su ve enerji kıtlığı, hurda teknolojisi, yağmacı klanlar ve kervan diplomasisi.",
        accentColor = PostApocAccent,
        secondaryColor = PostApocSecondary,
        suggestedClasses = listOf("Bozkır İzci", "Hurda Ustası", "Kervan Muhafızı", "Şifacı", "Müzakereci"),
        suggestedRaces = listOf("İnsan", "Radyo-Mutant", "Sığınak Doğumlu", "Otomaton"),
        sampleCharacterPrompts = listOf(
            "Sığınak Doğumlu, 2. seviye Hurda Ustası, Taret Mühendisi yolu",
            "Radyo-Mutant, 3. seviye Bozkır İzci, göçebe avcı",
            "İnsan Şifacı, 1. seviye, eski saha doktoru"
        )
    ),
    CUSTOM(
        displayName = "Özel Evren",
        shortLabel = "Özel Evren",
        description = "Kendi dünyanı, kurallarını ve atmosferini tek paragrafla tanımla.",
        promptGuidance = "Kullanıcının belirlediği özel evren tanımına sıkı sıkıya bağlı kal.",
        accentColor = CustomWorldAccent,
        secondaryColor = CustomWorldSecondary,
        suggestedClasses = listOf("Gezgin", "Savaşçı", "Bilgin", "Hırsız", "Mistisizm Ustası"),
        suggestedRaces = listOf("İnsan", "Elf", "Tiefling", "Cüce", "Özel Köken"),
        sampleCharacterPrompts = listOf(
            "Yarı-Elf, 2. seviye Gökyüzü Korsanı, Fırtına Kaptanı yolu",
            "İnsan, 1. seviye Simyacı, gizli lonca çırağı",
            "Tiefling, 3. seviye Warlock, Kadim Yıldız yolu"
        )
    );

    companion object {
        fun fromName(value: String): UniverseType =
            entries.firstOrNull { it.name == value } ?: DARK_FANTASY
    }
}

enum class StoryTone(
    val displayName: String,
    val description: String,
    val promptInstruction: String
) {
    LIGHT_HEROIC(
        displayName = "Neşeli & Kahramanca",
        description = "Mizah, sıcak diyaloglar, merak uyandıran keşifler ve umut dolu macera.",
        promptInstruction = "Ton: Neşeli, aydınlık, merak uyandırıcı ve destansı. Keşif, bulmaca, sıcak diyaloglar ve mizaha ağırlık ver; çatışmalar tempolu ve iyimser tonda ilerlesin."
    ),
    BALANCED_PG13(
        displayName = "Dengeli Macera",
        description = "Klasik masaüstü FRP dengesi; keşif, tehlike, taktik ve dramatik anlar.",
        promptInstruction = "Ton: Klasik dengeli masaüstü FRP macerası. Keşif, entrika, tehlike, taktiksel dövüş ve dramatik dönüm noktaları dengeli olsun."
    ),
    TENSE_MYSTERY(
        displayName = "Zorlayıcı & Karanlık",
        description = "Yüksek risk, tekinsiz atmosfer, ağır kararlar ve gerilimli mücadele.",
        promptInstruction = "Ton: Karanlık, zorlayıcı, gergin ve tekinsiz atmosfer. Yüksek risk, tehditkâr gizemler, zorlu seçimler ve affetmeyen tehlikeler ön planda olsun."
    );

    companion object {
        fun fromName(value: String): StoryTone =
            entries.firstOrNull { it.name == value } ?: BALANCED_PG13
    }
}

enum class AbilityStat(
    val key: String,
    val turkishName: String,
    val shortCode: String
) {
    STR("STR", "Güç", "GÜÇ"),
    DEX("DEX", "Çeviklik", "ÇEV"),
    CON("CON", "Dayanıklılık", "DAY"),
    INT("INT", "Zekâ", "ZEK"),
    WIS("WIS", "Bilgelik", "BİL"),
    CHA("CHA", "Karizma", "KAR");

    companion object {
        fun fromKey(raw: String): AbilityStat {
            val normalized = raw.trim().uppercase()
            return when (normalized) {
                "STR", "STRENGTH", "GÜÇ", "GUC", "GÜC" -> STR
                "DEX", "DEXTERITY", "ÇEVİKLİK", "CEVIKLIK", "ÇEV", "CEV" -> DEX
                "CON", "CONSTITUTION", "DAYANIKLILIK", "DAY" -> CON
                "INT", "INTELLIGENCE", "ZEKA", "ZEKÂ", "ZEK" -> INT
                "WIS", "WISDOM", "BİLGELİK", "BILGELIK", "BİL", "BIL" -> WIS
                "CHA", "CHARISMA", "KARİZMA", "KARIZMA", "KAR" -> CHA
                else -> WIS
            }
        }
    }
}

enum class ItemCategory(val displayName: String) {
    WEAPON("Silah"),
    ARMOR("Zırh"),
    CONSUMABLE("Tüketilebilir"),
    QUEST("Görev"),
    MISC("Eşya");

    companion object {
        fun fromName(raw: String): ItemCategory {
            val normalized = raw.trim().uppercase()
            return entries.firstOrNull { it.name == normalized } ?: MISC
        }
    }
}

enum class StoryRole {
    GM,
    PLAYER,
    DICE,
    SYSTEM;

    companion object {
        fun fromName(raw: String): StoryRole =
            entries.firstOrNull { it.name == raw } ?: GM
    }
}

enum class DiceType(val sides: Int, val label: String) {
    D4(4, "D4"),
    D6(6, "D6"),
    D8(8, "D8"),
    D10(10, "D10"),
    D12(12, "D12"),
    D20(20, "D20")
}

enum class RollMode(val displayName: String) {
    NORMAL("Normal"),
    ADVANTAGE("Avantajlı (2D20)"),
    DISADVANTAGE("Dezavantajlı (2D20)");

    companion object {
        fun fromName(raw: String?): RollMode {
            return when (raw?.trim()?.uppercase()) {
                "ADVANTAGE", "AVANTAJ" -> ADVANTAGE
                "DISADVANTAGE", "DEZAVANTAJ" -> DISADVANTAGE
                else -> NORMAL
            }
        }
    }
}

enum class NpcAttitude(val displayName: String) {
    FRIENDLY("Dost"),
    NEUTRAL("Nötr"),
    HOSTILE("Düşman");

    companion object {
        fun fromName(raw: String?): NpcAttitude {
            return when (raw?.trim()?.uppercase()) {
                "FRIENDLY", "DOST", "ALLY" -> FRIENDLY
                "HOSTILE", "DÜŞMAN", "DUSMAN", "ENEMY" -> HOSTILE
                else -> NEUTRAL
            }
        }
    }
}

enum class QuestStatus(val displayName: String) {
    ACTIVE("Aktif"),
    COMPLETED("Tamamlandı"),
    FAILED("Başarısız");

    companion object {
        fun fromName(raw: String?): QuestStatus {
            return when (raw?.trim()?.uppercase()) {
                "COMPLETED", "TAMAMLANDI", "DONE" -> COMPLETED
                "FAILED", "BAŞARISIZ", "BASARISIZ" -> FAILED
                else -> ACTIVE
            }
        }
    }
}

enum class CombatRange(val displayName: String, val shortLabel: String) {
    NEAR("Yakın Mesafe", "Yakın"),
    MID("Orta Mesafe", "Orta"),
    FAR("Uzak Mesafe", "Uzak");

    companion object {
        fun fromName(raw: String?): CombatRange {
            return when (raw?.trim()?.uppercase()) {
                "NEAR", "YAKIN", "MELEE", "CLOSE" -> NEAR
                "FAR", "UZAK", "LONG", "RANGED" -> FAR
                else -> MID
            }
        }
    }
}

enum class ReadingFontStyle(val displayName: String) {
    SERIF_BOOK("Kitap (Serif)"),
    MODERN_SANS("Modern (Sade)");

    companion object {
        fun fromName(raw: String?): ReadingFontStyle {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: SERIF_BOOK
        }
    }
}

enum class AmbientSoundscape(val displayName: String, val shortLabel: String) {
    OFF("Kapalı", "Kapalı"),
    TAVERN("Han & Şömine", "Han"),
    RAIN("Gece Yağmuru", "Yağmur"),
    FOREST("Orman & Rüzgâr", "Orman"),
    DUNGEON("Zindan Yankısı", "Zindan");

    companion object {
        fun fromName(raw: String?): AmbientSoundscape {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OFF
        }
    }
}

