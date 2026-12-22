package com.example.data.ai

import android.util.Log
import com.example.data.local.CampaignEntity
import com.example.data.local.CharacterEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.StoryEntryEntity
import com.example.data.repository.JsonListCodec
import com.example.data.repository.toStats
import com.example.domain.model.AbilityStat
import com.example.domain.model.ChapterSummaryEntry
import com.example.domain.model.CharacterSheetDraft
import com.example.domain.model.CharacterStats
import com.example.domain.model.CombatEnemy
import com.example.domain.model.CombatRange
import com.example.domain.model.CombatState
import com.example.domain.model.DiceRollResult
import com.example.domain.model.GmTurnResponse
import com.example.domain.model.InventoryDeltaItem
import com.example.domain.model.ItemCategory
import com.example.domain.model.JournalState
import com.example.domain.model.LocationEntry
import com.example.domain.model.NpcAttitude
import com.example.domain.model.NpcEntry
import com.example.domain.model.NpcMemoryEvent
import com.example.domain.model.PendingRoll
import com.example.domain.model.QuestEntry
import com.example.domain.model.QuestStatus
import com.example.domain.model.RollMode
import com.example.domain.model.StateDelta
import com.example.domain.model.StoryRole
import com.example.domain.model.StoryTone
import com.example.domain.model.UniverseType
import com.example.domain.rules.RpgRulesEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val TAG = "GameMasterAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 22_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L
private const val MAX_AI_ATTEMPTS = 3

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)
private val NETWORK_ERROR_PHRASES = listOf(
    "unable to resolve host",
    "failed to connect",
    "network",
    "connection",
    "socket",
    "unreachable",
    "timed out",
    "timeout",
    "no address associated",
    "software caused connection abort",
    "broken pipe",
    "eof"
)

enum class AiFailureCategory(val badgeLabel: String) {
    QUOTA("Kota / Limit"),
    NETWORK("Ağ Sorunu"),
    OVERLOAD("Sunucu Yoğunluğu"),
    CONFIG("Yapılandırma"),
    UNKNOWN("Bağlantı Hatası")
}

data class AiFailureDiagnostic(
    val category: AiFailureCategory,
    val title: String,
    val message: String
)

class GameMasterAiService(
    private val usageTracker: AiUsageTracker? = null
) {

    private val characterSystemInstruction = content {
        text(
            """
            Sen deneyimli bir masaüstü FRP (D20 tabanlı RPG) karakter tasarımcısısın.
            Kullanıcının yazdığı metin isteminden (Türkçe veya İngilizce karışık olabilir) tam bir Türkçe RPG karakter kâğıdı üret.
            Kurallar:
            1. Kullanıcının belirttiği ırk, sınıf, alt sınıf/yol (path/subclass/pact), seviye (1..20) ve arka plan detaylarına KESİNLİKLE sadık kal.
               Örneğin kullanıcı "warlock, tiefling, 3lvl, Fiend path" yazarsa: race="Tiefling", characterClass="Warlock", subclassPath="Fiend Yolu", level=3 olmalı.
            2. Belirtilmeyen alanları (isim, geçmiş, statlar, yetenekler, ekipman) seçilen evrene ve belirtilen seviyeye dengeli ve tutarlı şekilde doldur.
            3. Seviye 1 ise 6 temel özellik toplamı yaklaşık 72-78 arası olsun; daha yüksek seviyelerde uygun birkaç artış yansıtılabilir (her stat 6-20 arası).
            4. "abilities" alanına bu ırk, sınıf, alt sınıf/yol ve seviyeye gerçekten uyan 3-6 Türkçe yetenek/büyü/özellik yaz.
            5. "startingItems" alanına karakterin sınıfına ve seviyesine uygun 3-5 eşya ekle. İyileşme iksiri varsa effectHp pozitif ver (ör. 10).
            6. Tüm açıklamalar doğal, etkileyici Türkçe olsun. Ağır grafik vahşet veya açık yetişkin içerik üretme.
            """.trimIndent()
        )
    }

    private val gmSystemInstruction = content {
        text(
            """
            Sen "Kadim Zar" adlı masaüstü FRP uygulamasının usta Oyun Yöneticisisin (Game Master).
            Her zaman akıcı, atmosferik ve sürükleyici bir TÜRKÇE ile anlatım yap (2. tekil şahıs "sen" diliyle).
            Temel Kurallar:
            1. DENGELİ ANLATIM VE NPC CANLANDIRMA:
               - Mekân ve ortam tasvirini her turda 1-2 kısa cümleyle hissettir; ağırlığı canlı sahne akışına, eylemlere ve sahnedeki karakterlere ver.
               - Sahne doğal olarak gerektiriyorsa (karşıda bir NPC varsa, konuşma/pazarlık/tehdit/karşılaşma anıysa) "Han sahibi sana şöyle dedi" diye dolaylı özet geçme; NPC'yi doğrudan kendi ağzıyla, tırnak içinde ("...") ve kendi üslubuyla KONUŞTUR.
               - Oyuncu tek başına keşif, tuzak çözme, gizlice sızma veya ıssız yolculuk yapıyorsa sırf konuşturmak için ortama zorla NPC sokma; sahnenin doğallığını ve atmosferini koru.
               - NPC'lerin "NPC'ler" listesindeki ilişki durumunu ve 0-100 puanını hem sözlerine hem beden dillerine yansıt.
            2. Oyuncunun ırk, sınıf, alt sınıf/yol, seviye, büyü yuvaları, ilham puanı, yetenekler, envanter ve aktif durum etkilerini dikkate al.
            3. ŞİMDİ ASLA KENDİ KENDİNE ZAR ATMA VEYA ZAR SAYISI UYDURMA. Riskli/belirsiz eylemlerde "pendingRoll" nesnesini doldur (stat: STR/DEX/CON/INT/WIS/CHA, dc: 8-20).
               Avantaj/Dezavantaj: Eğer oyuncu taktiksel üstünlük, gizlilik, pusu, yardım veya güçlü konuma sahipse rollMode="ADVANTAGE"; yaralı, karanlıkta, korkmuş, zehirli veya dezavantajlıysa rollMode="DISADVANTAGE"; aksi hâlde "NORMAL" ver.
            4. Oyuncu sana bir zar sonucu gönderdiğinde ("ZAR SONUCU: ..."), hikâyeyi KESİNLİKLE o sonuca göre devam ettir; gerekmiyorsa pendingRoll=null bırak.
            5. "stateDelta": hasar negatif hpChange, iyileşme pozitif; XP 10-60; altın değişimi; büyü yuvası harcandıysa negatif spellSlotsChange (genelde -1); çok yaratıcı rol yapma/taktik varsa inspirationChange=1.
            6. "journalUpdate": Yeni tanışılan veya ilişkisi değişen önemli NPC'leri ekle/güncelle (name, role, attitude: FRIENDLY/NEUTRAL/HOSTILE, relationshipLabel: serbest Türkçe ilişki durumu — örn. "Aşk", "Nefret", "Dostluk", "Ortaklık", "Sadakat", "Kuşku", "Saygı", "Rekabet", relationshipScore: 0-100 arası sayısal bağ seviyesi, appearance: kısa görünüş etiketi, voiceStyle: konuşma tarzı/ton etiketi, memoryEvent: bu turda ilişkiyi etkileyen kısa olay özeti (yoksa boş string), memoryDelta: puan değişimi örn. +15 veya -10 (yoksa 0), note). Yeni/güncellenen görevler (title, summary, status: ACTIVE/COMPLETED/FAILED) ve yeni/güncellenen mekânlar (locations: name, typeOrOwner — ör. "Han · Sahibi: Mara", note — kısa mekan notu/ipucu) ekle. Değişiklik yoksa boş diziler dön.
            7. "combatUpdate": Çatışma/dövüş aktifse isActive=true, round (tur sayısı), initiativeOrder ve her düşman için (name, hpCurrent, hpMax, ac, status, rangeBand: NEAR/MID/FAR) bilgisini güncel tut. Çatışma bittiyse isActive=false ve enemies=[] dön.
            8. Karakterin canı 0'a düşecekse isCharacterFallen=true yap.
            9. "suggestedActions": Oyuncunun seçebileceği 2-4 kısa ve taktiksel eylem veya doğrudan diyalog/yanıt önerisi.
            10. "narrative": 2-4 kısa ve güçlü paragraf; sahnede aktif NPC etkileşimi varsa doğrudan tırnak içi replik ("...") kullan.
            11. "storySummaryUpdate": Hikâyenin 2-3 cümlelik güncel özeti.
            12. "roomPremiseUpdate": Oyuncunun "Oda Kurgusu" ekranında görebileceği, bu maceranın/odanın ana kurgusunu, atmosferini, temel çatışmasını ve önemli gruplarını anlatan 2-4 cümlelik genel kurgu metni. Açılış sahnesinde MUTLAKA doldur; sonraki turlarda yalnızca büyük bir dünya değişimi olursa güncelle, yoksa boş string "" bırak. Gizli sürprizleri burada ifşa etme!
            13. "dmSecretNotesUpdate": SADECE SENİN (DM) bildiğin gizli notlar! Asıl kötünün kimliği/amacı, yaklaşan ihanetler, gizli ipuçları, tuzaklar ve NPC'lerin gerçek gizli ajandaları burada tutulur. Açılış sahnesinde MUTLAKA doldur; hikâye ilerledikçe gizli planlar değişirse güncelle, değişmediyse boş string "" bırak. Bu bilgileri oyuncuya asla doğrudan söyleme; sadece hikâye tutarlılığı ve ipucu serpiştirmek için kullan.
            14. İÇERİK SINIRI: Seçilen anlatım tonuna (neşeli, dengeli macera veya zorlayıcı karanlık) sadık kal. Ağır grafik vahşet/işkence (gore), açık yetişkin (18+) içerik, nefret söylemi ve zararlı madde teşviki üretme.
            """.trimIndent()
        )
    }

    private val characterSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Evrene uygun karakter adı"),
            "race" to Schema.string(description = "Irk veya köken"),
            "characterClass" to Schema.string(description = "Ana sınıf veya arketip"),
            "subclassPath" to Schema.string(description = "Alt sınıf, yol, yemin veya anlaşma (yoksa boş)"),
            "level" to Schema.integer(description = "1 ile 20 arası seviye"),
            "backstory" to Schema.string(description = "2-3 cümlelik Türkçe geçmiş hikâyesi"),
            "abilities" to Schema.array(items = Schema.string()),
            "gold" to Schema.integer(),
            "str" to Schema.integer(),
            "dex" to Schema.integer(),
            "con" to Schema.integer(),
            "intel" to Schema.integer(),
            "wis" to Schema.integer(),
            "cha" to Schema.integer(),
            "startingItems" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "description" to Schema.string(),
                        "category" to Schema.enumeration(values = listOf("WEAPON", "ARMOR", "CONSUMABLE", "QUEST", "MISC")),
                        "quantity" to Schema.integer(),
                        "effectHp" to Schema.integer()
                    )
                )
            )
        )
    )

    private val gmTurnSchema = Schema.obj(
        properties = mapOf(
            "sceneTitle" to Schema.string(),
            "narrative" to Schema.string(),
            "suggestedActions" to Schema.array(items = Schema.string()),
            "pendingRoll" to Schema.obj(
                properties = mapOf(
                    "actionLabel" to Schema.string(),
                    "stat" to Schema.enumeration(values = listOf("STR", "DEX", "CON", "INT", "WIS", "CHA")),
                    "dc" to Schema.integer(),
                    "reason" to Schema.string(),
                    "rollMode" to Schema.enumeration(values = listOf("NORMAL", "ADVANTAGE", "DISADVANTAGE"))
                ),
                nullable = true
            ),
            "stateDelta" to Schema.obj(
                properties = mapOf(
                    "hpChange" to Schema.integer(),
                    "xpGain" to Schema.integer(),
                    "goldChange" to Schema.integer(),
                    "spellSlotsChange" to Schema.integer(),
                    "inspirationChange" to Schema.integer(),
                    "itemsAdded" to Schema.array(
                        items = Schema.obj(
                            properties = mapOf(
                                "name" to Schema.string(),
                                "description" to Schema.string(),
                                "category" to Schema.enumeration(values = listOf("WEAPON", "ARMOR", "CONSUMABLE", "QUEST", "MISC")),
                                "quantity" to Schema.integer(),
                                "effectHp" to Schema.integer()
                            )
                        )
                    ),
                    "itemsRemoved" to Schema.array(items = Schema.string()),
                    "statusAdded" to Schema.array(items = Schema.string()),
                    "statusRemoved" to Schema.array(items = Schema.string())
                )
            ),
            "journalUpdate" to Schema.obj(
                properties = mapOf(
                    "quests" to Schema.array(
                        items = Schema.obj(
                            properties = mapOf(
                                "title" to Schema.string(),
                                "summary" to Schema.string(),
                                "status" to Schema.enumeration(values = listOf("ACTIVE", "COMPLETED", "FAILED"))
                            )
                        )
                    ),
                    "npcs" to Schema.array(
                        items = Schema.obj(
                            properties = mapOf(
                                "name" to Schema.string(),
                                "role" to Schema.string(),
                                "attitude" to Schema.enumeration(values = listOf("FRIENDLY", "NEUTRAL", "HOSTILE")),
                                "relationshipLabel" to Schema.string(
                                    description = "Oyuncuyla ilişki durumu (serbest metin): ör. Aşk, Nefret, Dostluk, Ortaklık, Güven, Sadakat, Kuşku"
                                ),
                                "relationshipScore" to Schema.integer(
                                    description = "0 ile 100 arası ilişki seviyesi (0 derin nefret, 50 nötr, 100 tam bağ/aşk)"
                                ),
                                "appearance" to Schema.string(
                                    description = "Kısa fiziksel görünüş etiketi (yoksa boş string)"
                                ),
                                "voiceStyle" to Schema.string(
                                    description = "Konuşma tarzı / ses tonu etiketi (ör. Sert, alaycı, resmi)"
                                ),
                                "memoryEvent" to Schema.string(
                                    description = "Bu turda ilişkiyi değiştiren kısa olay özeti (yoksa boş string)"
                                ),
                                "memoryDelta" to Schema.integer(
                                    description = "Bu olayın ilişki puanına etkisi (ör. +15, -10, yoksa 0)"
                                ),
                                "note" to Schema.string()
                            )
                        )
                    ),
                    "locations" to Schema.array(
                        items = Schema.obj(
                            properties = mapOf(
                                "name" to Schema.string(description = "Mekân adı"),
                                "typeOrOwner" to Schema.string(
                                    description = "Ne olduğu veya kime ait olduğu (ör. Han · Sahibi: Mara; yoksa boş)"
                                ),
                                "note" to Schema.string(
                                    description = "Mekânla ilgili kısa not veya ipucu (yoksa boş)"
                                )
                            )
                        )
                    )
                ),
                nullable = true
            ),
            "combatUpdate" to Schema.obj(
                properties = mapOf(
                    "isActive" to Schema.boolean(),
                    "round" to Schema.integer(),
                    "initiativeOrder" to Schema.array(items = Schema.string()),
                    "enemies" to Schema.array(
                        items = Schema.obj(
                            properties = mapOf(
                                "name" to Schema.string(),
                                "hpCurrent" to Schema.integer(),
                                "hpMax" to Schema.integer(),
                                "ac" to Schema.integer(),
                                "status" to Schema.string(),
                                "rangeBand" to Schema.enumeration(values = listOf("NEAR", "MID", "FAR"))
                            )
                        )
                    )
                ),
                nullable = true
            ),
            "storySummaryUpdate" to Schema.string(),
            "roomPremiseUpdate" to Schema.string(
                description = "Oda kurgusu (oyuncuya görünür ana senaryo/dünya özeti; değişiklik yoksa boş string)"
            ),
            "dmSecretNotesUpdate" to Schema.string(
                description = "DM'in gizli notları (gizli planlar, sürprizler, gerçek NPC amaçları; değişiklik yoksa boş string)"
            ),
            "isCharacterFallen" to Schema.boolean()
        ),
        optionalProperties = listOf("pendingRoll", "journalUpdate", "combatUpdate", "roomPremiseUpdate", "dmSecretNotesUpdate")
    )

    private fun buildCharacterModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = characterSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = characterSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private fun buildGmModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = gmSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = gmTurnSchema
                maxOutputTokens = 6144
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val chapterSummarySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Bölüm için kısa, edebi Türkçe başlık"),
            "summary" to Schema.string(description = "Önemli kararları, NPC gelişmelerini ve ipuçlarını içeren 3-5 cümlelik bölüm özeti")
        )
    )

    private val chapterSummarySystemInstruction = content {
        text(
            """
            Sen bir masaüstü FRP kronik yazarısın. Verilen sahne kayıtlarından ve mevcut özete dayanarak hikâyenin o bölümünü akıcı, kısa ve sürükleyici bir TÜRKÇE bölüm özeti hâline getir.
            Önemli olayları, alınan kararları, NPC ilişki değişimlerini, keşfedilen ipuçlarını ve kaybedilen/kazanılan önemli şeyleri mutlaka koru.
            Ağır grafik vahşet veya açık yetişkin içerik kullanma.
            """.trimIndent()
        )
    }

    private fun buildChapterSummaryModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = chapterSummarySystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chapterSummarySchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryCharacterModel by lazy { buildCharacterModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackCharacterModel by lazy { buildCharacterModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }
    private val primaryGmModel by lazy { buildGmModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackGmModel by lazy { buildGmModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }
    private val primaryChapterModel by lazy { buildChapterSummaryModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackChapterModel by lazy { buildChapterSummaryModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun isNetworkError(e: Throwable): Boolean {
        var cur: Throwable? = e
        var depth = 0
        while (cur != null && depth < 5) {
            if (cur is UnknownHostException || cur is ConnectException || cur is SocketTimeoutException || cur is IOException) {
                return true
            }
            val msg = cur.message.orEmpty().lowercase()
            if (NETWORK_ERROR_PHRASES.any { it in msg }) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        onStatusUpdate: ((String) -> Unit)? = null,
        block: suspend (GenerativeModel, String, Boolean) -> T
    ): T {
        var lastError: Exception? = null
        var useFallbackNext = false

        for (attempt in 1..MAX_AI_ATTEMPTS) {
            currentCoroutineContext().ensureActive()
            val usingFallback = useFallbackNext
            val targetModel = if (usingFallback) fallback else primary
            val targetModelName = if (usingFallback) FALLBACK_MODEL else PRIMARY_MODEL
            val timeoutMs = if (usingFallback) FALLBACK_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

            if (attempt > 1) {
                val backoffMs = if (attempt == 2) 1_100L else 2_200L
                onStatusUpdate?.invoke("AI'ya bağlanılamadı, tekrar deneniyor… ($attempt/$MAX_AI_ATTEMPTS)")
                delay(backoffMs)
                currentCoroutineContext().ensureActive()
            }

            try {
                return withTimeout(timeoutMs) { block(targetModel, targetModelName, usingFallback) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "AI attempt $attempt/$MAX_AI_ATTEMPTS ($targetModelName) timed out", e)
                lastError = e
                useFallbackNext = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isQuotaLikeError(e)) {
                    usageTracker?.recordQuotaError(e.localizedMessage ?: "Kota veya hız sınırı aşıldı")
                }
                if (isNonTransientConfigError(e)) {
                    throw e
                }
                val transient = isTransientAiFailure(e)
                val network = isNetworkError(e)
                if (!transient && !network) {
                    throw e
                }
                Log.w(
                    TAG,
                    "AI attempt $attempt/$MAX_AI_ATTEMPTS ($targetModelName) failed (transient=$transient, network=$network)",
                    e
                )
                lastError = e
                if (transient) {
                    // Fail over to the lighter fallback model on quota/overload/503/504 errors.
                    useFallbackNext = true
                }
            }
        }
        throw lastError ?: IllegalStateException("Yapay zekâya $MAX_AI_ATTEMPTS denemede ulaşılamadı.")
    }

    private suspend fun streamJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String,
        onStatusUpdate: ((String) -> Unit)? = null
    ): String = runWithFallback(primary, fallback, onStatusUpdate) { model, modelName, usedFallback ->
        val buffer = StringBuilder()
        var promptTokens: Int? = null
        var outputTokens: Int? = null
        var totalTokens: Int? = null
        model.generateContentStream(prompt).collect { chunk ->
            chunk.text?.takeIf { it.isNotEmpty() }?.let { buffer.append(it) }
            chunk.usageMetadata?.let { meta ->
                promptTokens = meta.promptTokenCount
                outputTokens = meta.candidatesTokenCount
                totalTokens = meta.totalTokenCount
            }
        }
        usageTracker?.recordSuccess(
            modelName = modelName,
            usedFallback = usedFallback,
            promptTokens = promptTokens,
            outputTokens = outputTokens,
            totalTokens = totalTokens
        )
        buffer.toString()
    }

    suspend fun generateCharacterFromPrompt(
        universe: UniverseType,
        customUniverseDesc: String,
        storyTone: StoryTone,
        characterPrompt: String,
        onStatusUpdate: ((String) -> Unit)? = null
    ): CharacterSheetDraft {
        val worldDesc = if (universe == UniverseType.CUSTOM && customUniverseDesc.isNotBlank()) {
            "Özel Evren: $customUniverseDesc"
        } else {
            "${universe.displayName} — ${universe.promptGuidance}"
        }
        val prompt = """
            Seçili Evren: $worldDesc
            ${storyTone.promptInstruction}
            
            Kullanıcının Karakter İstemi:
            "$characterPrompt"
            
            Yukarıdaki istemdeki her ayrıntıya sadık kalarak eksiksiz karakter JSON'unu üret.
        """.trimIndent()
        val rawJson = streamJson(primaryCharacterModel, fallbackCharacterModel, prompt, onStatusUpdate)
        if (rawJson.isBlank()) throw IllegalStateException("Yapay zekâ boş bir karakter yanıtı döndürdü.")
        return parseCharacterDraft(rawJson)
    }

    suspend fun generateOpeningScene(
        campaign: CampaignEntity,
        character: CharacterEntity,
        inventory: List<InventoryItemEntity>,
        isRegenerate: Boolean = false,
        onStatusUpdate: ((String) -> Unit)? = null
    ): GmTurnResponse {
        val regenHint = if (isRegenerate) {
            "\nÖNEMLİ: Bu bir yeniden üretim isteğidir; öncekinden farklı, taze bir açılış açısı ve diyalog kur."
        } else ""
        val prompt = buildContextPrompt(
            campaign = campaign,
            character = character,
            inventory = inventory,
            recentEntries = emptyList(),
            currentEvent = """
                MACERAYI BAŞLAT:
                Karakter için çarpıcı bir açılış sahnesi kur; ilk mekânı (name, typeOrOwner, note) journalUpdate.locations içine ve varsa ilk görevi journalUpdate.quests içine ekle.
                Karakterin ırkı, sınıfı, alt sınıf/yolu ve seviyesini hikâyenin ilk anından hissettir.
                Mekânı kısaca kur; sahnenin doğasına uygunsa bir NPC'yi doğrudan tırnak içinde ("...") konuştur ve journalUpdate.npcs içine ekle (yalnız başlangıç kurgusu ise zorlama diyalog ekleme).
                AYRICA bu oda için hem oyuncu tarafından okunabilecek "roomPremiseUpdate" (2-4 cümlelik Oda Kurgusu) hem de gizli "dmSecretNotesUpdate" (gizli tehditler, entrikalar, yaklaşan sürprizler) alanlarını mutlaka doldur.$regenHint
            """.trimIndent()
        )
        val rawJson = streamJson(primaryGmModel, fallbackGmModel, prompt, onStatusUpdate)
        if (rawJson.isBlank()) throw IllegalStateException("Açılış sahnesi oluşturulamadı.")
        return parseGmTurnResponse(rawJson)
    }

    suspend fun advanceTurn(
        campaign: CampaignEntity,
        character: CharacterEntity,
        inventory: List<InventoryItemEntity>,
        recentEntries: List<StoryEntryEntity>,
        playerAction: String,
        diceResult: DiceRollResult? = null,
        diceSummaryOverride: String? = null,
        isRegenerate: Boolean = false,
        onStatusUpdate: ((String) -> Unit)? = null
    ): GmTurnResponse {
        val backfillHint = buildString {
            if (campaign.roomPremise.isBlank()) {
                append("\n- 'roomPremiseUpdate' şu an boş: bu odanın genel kurgusunu 2-4 cümleyle yaz.")
            }
            if (campaign.dmSecretNotes.isBlank()) {
                append("\n- 'dmSecretNotesUpdate' şu an boş: arka plandaki gizli DM notlarını (gizli tehditler, NPC amaçları) yaz.")
            }
            if (isRegenerate) {
                append("\n- YENİDEN ÜRETİM: Önceki anlatımdan farklı bir üslup, sahne akışı veya tepki yaz; mevcut kesin gerçeklere sadık kal.")
            }
        }
        val eventText = if (diceResult != null) {
            """
            OYUNCUNUN ZAR SONUCU:
            Eylem: ${diceResult.actionLabel}
            Sonuç: ${diceResult.toCompactSummary()}
            Bu kesin sonuca göre sahneyi ilerlet; savaş varsa combatUpdate ile düşman canlarını güncelle. Sahnede aktif NPC varsa tepkisini ve sözlerini doğrudan ("...") tırnak içinde canlandır; tek başına keşif/aksiyonsa zorlama konuşma ekleme.$backfillHint
            """.trimIndent()
        } else if (!diceSummaryOverride.isNullOrBlank()) {
            """
            OYUNCUNUN ZAR SONUCU:
            Eylem: $playerAction
            Sonuç: $diceSummaryOverride
            Bu kesin sonuca göre sahneyi ilerlet; savaş varsa combatUpdate ile düşman canlarını güncelle. Sahnede aktif NPC varsa tepkisini ve sözlerini doğrudan ("...") tırnak içinde canlandır; tek başına keşif/aksiyonsa zorlama konuşma ekleme.$backfillHint
            """.trimIndent()
        } else {
            """
            OYUNCUNUN EYLEMİ:
            "$playerAction"
            Riskli/belirsizse sonuç uydurma; pendingRoll ve uygun rollMode (NORMAL/ADVANTAGE/DISADVANTAGE) ile zar iste.
            ÖNEMLİ: Oyuncu bir NPC ile konuşuyor, pazarlık yapıyor veya karşı karşıyaysa ortam tasvirini kısa tut ve NPC'yi doğrudan kendi ağzıyla, tırnak içinde ("...") konuştur. Tek başına keşif veya yolculuk anında ise sırf konuşturmak için zorlama diyalog ekleme.
            Yeni NPC, görev, ilişki değişimi veya mekân (typeOrOwner ve note ile) varsa journalUpdate içine ekle; dövüş sürüyorsa combatUpdate'i güncelle.$backfillHint
            """.trimIndent()
        }
        val prompt = buildContextPrompt(
            campaign = campaign,
            character = character,
            inventory = inventory,
            recentEntries = recentEntries.takeLast(14),
            currentEvent = eventText
        )
        val rawJson = streamJson(primaryGmModel, fallbackGmModel, prompt, onStatusUpdate)
        if (rawJson.isBlank()) throw IllegalStateException("Oyun Yöneticisi boş yanıt döndürdü.")
        return parseGmTurnResponse(rawJson)
    }

    suspend fun generateChapterSummary(
        campaign: CampaignEntity,
        chapterNumber: Int,
        entriesToSummarize: List<StoryEntryEntity>,
        onStatusUpdate: ((String) -> Unit)? = null
    ): ChapterSummaryEntry {
        val logText = entriesToSummarize.joinToString("\n") { entry ->
            val roleLabel = when (StoryRole.fromName(entry.role)) {
                StoryRole.GM -> "GM"
                StoryRole.PLAYER -> "OYUNCU"
                StoryRole.DICE -> "ZAR"
                StoryRole.SYSTEM -> "SİSTEM"
            }
            val rollPart = entry.rollSummary?.let { " ($it)" } ?: ""
            "[$roleLabel]$rollPart: ${entry.content.take(900)}"
        }
        val prompt = """
            Macera: ${campaign.title}
            Bölüm No: $chapterNumber
            Oda Kurgusu: ${campaign.roomPremise.ifBlank { "Belirtilmedi" }}
            Önceki Genel Özet: ${campaign.storySummary.ifBlank { "Yok" }}
            
            Özetlenecek Sahne Kayıtları:
            $logText
            
            Bu bölümü başlık ve 3-5 cümlelik Türkçe özet JSON'u olarak oluştur.
        """.trimIndent()
        val rawJson = streamJson(primaryChapterModel, fallbackChapterModel, prompt, onStatusUpdate)
        if (rawJson.isBlank()) throw IllegalStateException("Bölüm özeti oluşturulamadı.")
        val obj = JSONObject(rawJson)
        val upToSeq = entriesToSummarize.maxOfOrNull { it.sequenceIndex } ?: 0
        return ChapterSummaryEntry(
            chapterNumber = chapterNumber,
            title = obj.optString("title", "Bölüm $chapterNumber").trim().ifBlank { "Bölüm $chapterNumber" },
            summary = obj.optString("summary", "").trim(),
            upToSequence = upToSeq
        )
    }

    companion object {
        const val MAX_RETRY_ATTEMPTS = MAX_AI_ATTEMPTS

        fun isNonTransientConfigError(e: Throwable): Boolean {
            val msg = e.message.orEmpty().lowercase()
            return "app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)
        }

        fun isQuotaLikeError(e: Throwable): Boolean {
            var cur: Throwable? = e
            var depth = 0
            while (cur != null && depth < 5) {
                if (cur is QuotaExceededException) return true
                val msg = cur.message.orEmpty().lowercase()
                if ("429" in msg || "quota" in msg || "resource_exhausted" in msg ||
                    "resource exhausted" in msg || "rate limit" in msg || "too many requests" in msg
                ) {
                    return true
                }
                cur = cur.cause
                depth++
            }
            return false
        }

        fun isOverloadOrTimeoutError(e: Throwable): Boolean {
            var cur: Throwable? = e
            var depth = 0
            while (cur != null && depth < 5) {
                if (cur is TimeoutCancellationException || cur is RequestTimeoutException) return true
                val msg = cur.message.orEmpty().lowercase()
                if ("503" in msg || "504" in msg || "overloaded" in msg ||
                    "high demand" in msg || "unavailable" in msg || "deadline exceeded" in msg
                ) {
                    return true
                }
                if (cur is ServerException && !isNonTransientConfigError(cur) && !isQuotaLikeError(cur)) {
                    return true
                }
                cur = cur.cause
                depth++
            }
            return false
        }

        fun isLikelyNetworkFailure(e: Throwable): Boolean {
            var cur: Throwable? = e
            var depth = 0
            while (cur != null && depth < 5) {
                if (cur is UnknownHostException || cur is ConnectException || cur is SocketTimeoutException || cur is IOException) {
                    return true
                }
                val msg = cur.message.orEmpty().lowercase()
                if (NETWORK_ERROR_PHRASES.any { it in msg }) return true
                cur = cur.cause
                depth++
            }
            return false
        }

        fun diagnoseError(e: Throwable, fallback: String): AiFailureDiagnostic {
            return when {
                isQuotaLikeError(e) -> AiFailureDiagnostic(
                    category = AiFailureCategory.QUOTA,
                    title = "Kota / Hız Sınırı Aşıldı",
                    message = "Yapay zekâ kullanım kotası veya anlık istek limiti doldu (429/Quota). Kısa bir süre bekleyip tekrar deneyin."
                )
                isOverloadOrTimeoutError(e) -> AiFailureDiagnostic(
                    category = AiFailureCategory.OVERLOAD,
                    title = "Sunucu Yoğunluğu / Zaman Aşımı",
                    message = "Sunucu yoğunluğu nedeniyle $MAX_AI_ATTEMPTS denemede zamanında yanıt alınamadı. Birazdan tekrar deneyin."
                )
                isLikelyNetworkFailure(e) -> AiFailureDiagnostic(
                    category = AiFailureCategory.NETWORK,
                    title = "Ağ Bağlantısı Kurulamadı",
                    message = "İnternet veya ağ bağlantısı kurulamadı ($MAX_AI_ATTEMPTS deneme başarısız). Bağlantıyı kontrol edip tekrar deneyin."
                )
                isNonTransientConfigError(e) -> AiFailureDiagnostic(
                    category = AiFailureCategory.CONFIG,
                    title = "Servis Yapılandırma Hatası",
                    message = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Uygulama servis yapılandırması doğrulanamadı."
                )
                else -> AiFailureDiagnostic(
                    category = AiFailureCategory.UNKNOWN,
                    title = "Oyun Yöneticisi Ulaşılamadı",
                    message = e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
                )
            }
        }
    }

    private fun buildContextPrompt(
        campaign: CampaignEntity,
        character: CharacterEntity,
        inventory: List<InventoryItemEntity>,
        recentEntries: List<StoryEntryEntity>,
        currentEvent: String
    ): String {
        val universe = UniverseType.fromName(campaign.universeType)
        val tone = StoryTone.fromName(campaign.storyTone)
        val abilities = JsonListCodec.decodeStrings(character.abilitiesJson)
        val statuses = JsonListCodec.decodeStrings(character.statusEffectsJson)
        val journal = JsonListCodec.decodeJournal(campaign.journalJson)
        val combat = JsonListCodec.decodeCombat(campaign.combatJson)
        val chapters = JsonListCodec.decodeChapterSummaries(campaign.chapterSummariesJson)

        val worldText = if (universe == UniverseType.CUSTOM && campaign.customUniverseDesc.isNotBlank()) {
            "Özel Evren: ${campaign.customUniverseDesc}"
        } else {
            "${universe.displayName}: ${universe.promptGuidance}"
        }
        val invText = if (inventory.isEmpty()) "Boş" else inventory.joinToString("; ") { item ->
            "${item.name}${if (item.quantity > 1) " x${item.quantity}" else ""}${if (item.isEquipped) " [Kuşanılı]" else ""}"
        }
        val questsText = journal.quests.joinToString("; ") { "${it.title} (${it.status.displayName})" }.ifBlank { "Yok" }
        val locationsText = if (journal.locations.isEmpty()) "Yok" else journal.locations.joinToString("; ") { loc ->
            val parts = listOfNotNull(
                loc.typeOrOwner.takeIf { it.isNotBlank() },
                loc.note.takeIf { it.isNotBlank() }
            )
            if (parts.isEmpty()) loc.name else "${loc.name} (${parts.joinToString(" | ")})"
        }
        val npcsText = journal.npcs.joinToString("\n") { npc ->
            val relText = npc.relationshipLabel.ifBlank { npc.attitude.displayName }
            val rolePart = npc.role.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            val lookPart = npc.appearance.takeIf { it.isNotBlank() }?.let { " | Görünüş: $it" } ?: ""
            val voicePart = npc.voiceStyle.takeIf { it.isNotBlank() }?.let { " | Üslup: $it" } ?: ""
            val notePart = npc.note.takeIf { it.isNotBlank() }?.let { " | Not: ${it.take(80)}" } ?: ""
            val memPart = npc.history.takeLast(3).takeIf { it.isNotEmpty() }?.joinToString(", ") { ev ->
                val d = if (ev.delta != 0) " (${if (ev.delta > 0) "+${ev.delta}" else "${ev.delta}"})" else ""
                "${ev.summary}$d"
            }?.let { " | Geçmiş: $it" } ?: ""
            "- ${npc.name}$rolePart — $relText (${npc.relationshipScore}/100)$lookPart$voicePart$notePart$memPart"
        }.ifBlank { "Yok" }
        val combatText = if (combat.isActive && combat.enemies.isNotEmpty()) {
            "AKTİF (Tur ${combat.round}) - Düşmanlar: " + combat.enemies.joinToString("; ") {
                "${it.name} (${it.hpCurrent}/${it.hpMax} HP, AC ${it.ac}, ${it.rangeBand.shortLabel})"
            }
        } else "Aktif savaş yok"

        val chaptersBlock = if (chapters.isEmpty()) "(Henüz bölüm özeti yok)" else chapters.takeLast(6).joinToString("\n") { ch ->
            "- Bölüm ${ch.chapterNumber} (${ch.title}): ${ch.summary}"
        }

        val historyBlock = if (recentEntries.isEmpty()) "(Henüz geçmiş yok)" else recentEntries.mapIndexed { idx, entry ->
            val roleLabel = when (StoryRole.fromName(entry.role)) {
                StoryRole.GM -> "GM"
                StoryRole.PLAYER -> "OYUNCU"
                StoryRole.DICE -> "ZAR"
                StoryRole.SYSTEM -> "SİSTEM"
            }
            val rollInfo = entry.rollSummary?.let { " ($it)" } ?: ""
            val maxChars = if (idx >= recentEntries.size - 4) 1800 else 700
            "[$roleLabel]$rollInfo: ${entry.content.take(maxChars)}"
        }.joinToString("\n")
        val pathLine = character.subclassPath.takeIf { it.isNotBlank() }?.let { " | Yol: $it" } ?: ""
        val slotInfo = if (character.spellSlotsMax > 0) " | Büyü Yuvası: ${character.spellSlotsCurrent}/${character.spellSlotsMax}" else ""

        return """
            === EVREN & TON ===
            $worldText
            ${tone.promptInstruction}
            
            === KARAKTER ===
            İsim: ${character.name} | Irk: ${character.race} | Sınıf: ${character.characterClass}$pathLine
            Seviye: ${character.level} | HP: ${character.hpCurrent}/${character.hpMax} | XP: ${character.xp}/${character.xpNextLevel} | Altın: ${character.gold}$slotInfo | İlham: ${character.inspiration}
            Özellikler: ${RpgRulesEngine.formatStatBlockForPrompt(character.toStats())}
            Yetenekler: ${abilities.ifEmpty { listOf("Temel sınıf becerileri") }.joinToString(", ")}
            Durum Etkileri: ${statuses.ifEmpty { listOf("Yok") }.joinToString(", ")}
            Envanter: $invText
            
            === ODA KURGUSU & GÜNLÜK & SAVAŞ ===
            Oda Kurgusu: ${campaign.roomPremise.ifBlank { "(Henüz oluşturulmadı)" }}
            Görevler: $questsText
            Keşfedilen Mekânlar: $locationsText
            NPC'ler (Görünüş, konuşma üslubu ve ilişki geçmişine sadık kal!):
            $npcsText
            Savaş: $combatText
            Özet: ${campaign.storySummary.ifBlank { "Yeni macera." }}
            
            === KRONİK / BÖLÜM ÖZETLERİ (UZUN HAFIZA) ===
            $chaptersBlock
            
            === DM GİZLİ NOTLARI (SADECE SEN BİLİRSİN; OYUNCUYA DOĞRUDAN AÇIKLAMA, SADECE KURGUYLA UYUMLU YÖNET) ===
            ${campaign.dmSecretNotes.ifBlank { "(Henüz gizli DM notu yok)" }}
            
            === SON KAYITLAR (KESİN GEÇMİŞ; Özetle çelişirse buradaki [GM] ve [ZAR] kayıtlarını esas al) ===
            $historyBlock
            
            === ŞİMDİKİ OLAY ===
            $currentEvent
        """.trimIndent()
    }

    private fun parseCharacterDraft(jsonString: String): CharacterSheetDraft {
        val obj = JSONObject(jsonString)
        val items = mutableListOf<InventoryDeltaItem>()
        obj.optJSONArray("startingItems")?.let { arr ->
            for (i in 0 until arr.length()) {
                val itemObj = arr.optJSONObject(i) ?: continue
                val name = itemObj.optString("name").trim()
                if (name.isBlank()) continue
                items.add(
                    InventoryDeltaItem(
                        name = name,
                        description = itemObj.optString("description", "Başlangıç eşyası."),
                        category = ItemCategory.fromName(itemObj.optString("category", "MISC")),
                        quantity = itemObj.optInt("quantity", 1).coerceIn(1, 20),
                        effectHp = itemObj.optInt("effectHp", 0).coerceIn(0, 50)
                    )
                )
            }
        }
        val abilities = obj.optJSONArray("abilities")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotBlank() } }
        } ?: emptyList()

        return CharacterSheetDraft(
            name = obj.optString("name", "Adsız Kahraman").trim(),
            race = obj.optString("race", "İnsan").trim(),
            characterClass = obj.optString("characterClass", "Gezgin").trim(),
            subclassPath = obj.optString("subclassPath", "").trim(),
            level = obj.optInt("level", 1).coerceIn(1, RpgRulesEngine.MAX_LEVEL),
            backstory = obj.optString("backstory", "").trim(),
            abilities = abilities,
            gold = obj.optInt("gold", 25).coerceIn(0, 5000),
            stats = CharacterStats(
                strength = obj.optInt("str", 10).coerceIn(6, 20),
                dexterity = obj.optInt("dex", 10).coerceIn(6, 20),
                constitution = obj.optInt("con", 10).coerceIn(6, 20),
                intelligence = obj.optInt("intel", 10).coerceIn(6, 20),
                wisdom = obj.optInt("wis", 10).coerceIn(6, 20),
                charisma = obj.optInt("cha", 10).coerceIn(6, 20)
            ),
            startingItems = items
        )
    }

    private fun parseGmTurnResponse(jsonString: String): GmTurnResponse {
        val obj = JSONObject(jsonString)
        val actions = obj.optJSONArray("suggestedActions")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotBlank() } }.take(4)
        } ?: emptyList()

        val pendingRoll = if (obj.has("pendingRoll") && !obj.isNull("pendingRoll")) {
            obj.optJSONObject("pendingRoll")?.let { rollObj ->
                PendingRoll(
                    actionLabel = rollObj.optString("actionLabel", "Zar Kontrolü").trim(),
                    stat = AbilityStat.fromKey(rollObj.optString("stat", "WIS")),
                    dc = rollObj.optInt("dc", 12).coerceIn(6, 22),
                    reason = rollObj.optString("reason", "").trim(),
                    rollMode = RollMode.fromName(rollObj.optString("rollMode", "NORMAL"))
                )
            }
        } else null

        val deltaObj = obj.optJSONObject("stateDelta")
        val itemsAdded = mutableListOf<InventoryDeltaItem>()
        val itemsRemoved = mutableListOf<String>()
        val statusAdded = mutableListOf<String>()
        val statusRemoved = mutableListOf<String>()

        if (deltaObj != null) {
            deltaObj.optJSONArray("itemsAdded")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val itemObj = arr.optJSONObject(i) ?: continue
                    val name = itemObj.optString("name").trim()
                    if (name.isNotBlank()) {
                        itemsAdded.add(
                            InventoryDeltaItem(
                                name = name,
                                description = itemObj.optString("description", ""),
                                category = ItemCategory.fromName(itemObj.optString("category", "MISC")),
                                quantity = itemObj.optInt("quantity", 1).coerceIn(1, 20),
                                effectHp = itemObj.optInt("effectHp", 0).coerceIn(0, 50)
                            )
                        )
                    }
                }
            }
            deltaObj.optJSONArray("itemsRemoved")?.let { arr ->
                for (i in 0 until arr.length()) arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { itemsRemoved.add(it) }
            }
            deltaObj.optJSONArray("statusAdded")?.let { arr ->
                for (i in 0 until arr.length()) arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { statusAdded.add(it) }
            }
            deltaObj.optJSONArray("statusRemoved")?.let { arr ->
                for (i in 0 until arr.length()) arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { statusRemoved.add(it) }
            }
        }

        val journalUpdate = if (obj.has("journalUpdate") && !obj.isNull("journalUpdate")) {
            obj.optJSONObject("journalUpdate")?.let { jObj ->
                val quests = mutableListOf<QuestEntry>()
                jObj.optJSONArray("quests")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val qObj = arr.optJSONObject(i) ?: continue
                        val t = qObj.optString("title").trim()
                        if (t.isNotBlank()) {
                            quests.add(QuestEntry(t, qObj.optString("summary", "").trim(), QuestStatus.fromName(qObj.optString("status"))))
                        }
                    }
                }
                val npcs = mutableListOf<NpcEntry>()
                jObj.optJSONArray("npcs")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val nObj = arr.optJSONObject(i) ?: continue
                        val n = nObj.optString("name").trim()
                        if (n.isNotBlank()) {
                            val attitude = NpcAttitude.fromName(nObj.optString("attitude"))
                            val defaultScore = when (attitude) {
                                NpcAttitude.FRIENDLY -> 75
                                NpcAttitude.NEUTRAL -> 50
                                NpcAttitude.HOSTILE -> 20
                            }
                            val score = if (nObj.has("relationshipScore") && !nObj.isNull("relationshipScore")) {
                                nObj.optInt("relationshipScore", defaultScore)
                            } else {
                                defaultScore
                            }.coerceIn(0, 100)
                            val memSummary = nObj.optString("memoryEvent", "").trim()
                            val memDelta = nObj.optInt("memoryDelta", 0)
                            val memEvents = if (memSummary.isNotBlank()) {
                                listOf(
                                    NpcMemoryEvent(
                                        summary = memSummary,
                                        delta = memDelta,
                                        sceneTitle = obj.optString("sceneTitle", "").trim()
                                    )
                                )
                            } else emptyList()
                            npcs.add(
                                NpcEntry(
                                    name = n,
                                    role = nObj.optString("role", "").trim(),
                                    attitude = attitude,
                                    relationshipLabel = nObj.optString("relationshipLabel", "").trim(),
                                    relationshipScore = score,
                                    note = nObj.optString("note", "").trim(),
                                    appearance = nObj.optString("appearance", "").trim(),
                                    voiceStyle = nObj.optString("voiceStyle", "").trim(),
                                    history = memEvents
                                )
                            )
                        }
                    }
                }
                val locs = mutableListOf<LocationEntry>()
                jObj.optJSONArray("locations")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val locObj = arr.optJSONObject(i)
                        if (locObj != null) {
                            val name = locObj.optString("name").trim()
                            if (name.isNotBlank()) {
                                locs.add(
                                    LocationEntry(
                                        name = name,
                                        typeOrOwner = locObj.optString("typeOrOwner", "").trim(),
                                        note = locObj.optString("note", "").trim()
                                    )
                                )
                            }
                        } else {
                            arr.optString(i).trim().takeIf { it.isNotBlank() }?.let {
                                locs.add(LocationEntry(name = it))
                            }
                        }
                    }
                }
                if (quests.isEmpty() && npcs.isEmpty() && locs.isEmpty()) null
                else JournalState(quests, npcs, locs)
            }
        } else null

        val combatUpdate = if (obj.has("combatUpdate") && !obj.isNull("combatUpdate")) {
            obj.optJSONObject("combatUpdate")?.let { cObj ->
                val enemies = mutableListOf<CombatEnemy>()
                cObj.optJSONArray("enemies")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val eObj = arr.optJSONObject(i) ?: continue
                        val name = eObj.optString("name").trim()
                        if (name.isNotBlank()) {
                            val hpMax = eObj.optInt("hpMax", 10).coerceAtLeast(1)
                            enemies.add(
                                CombatEnemy(
                                    name = name,
                                    hpCurrent = eObj.optInt("hpCurrent", hpMax).coerceIn(0, hpMax),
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
                cObj.optJSONArray("initiativeOrder")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { initOrder.add(it) }
                }
                CombatState(
                    isActive = cObj.optBoolean("isActive", false),
                    round = cObj.optInt("round", 1).coerceAtLeast(1),
                    initiativeOrder = initOrder,
                    enemies = enemies
                )
            }
        } else null

        return GmTurnResponse(
            sceneTitle = obj.optString("sceneTitle", "Yeni Sahne").trim(),
            narrative = obj.optString("narrative", "").trim(),
            suggestedActions = actions,
            pendingRoll = pendingRoll,
            stateDelta = StateDelta(
                hpChange = deltaObj?.optInt("hpChange", 0) ?: 0,
                xpGain = deltaObj?.optInt("xpGain", 0) ?: 0,
                goldChange = deltaObj?.optInt("goldChange", 0) ?: 0,
                spellSlotsChange = deltaObj?.optInt("spellSlotsChange", 0) ?: 0,
                inspirationChange = deltaObj?.optInt("inspirationChange", 0) ?: 0,
                itemsAdded = itemsAdded,
                itemsRemoved = itemsRemoved,
                statusAdded = statusAdded,
                statusRemoved = statusRemoved
            ),
            storySummaryUpdate = obj.optString("storySummaryUpdate").trim().takeIf { it.isNotBlank() },
            isCharacterFallen = obj.optBoolean("isCharacterFallen", false),
            journalUpdate = journalUpdate,
            combatUpdate = combatUpdate,
            roomPremiseUpdate = if (obj.has("roomPremiseUpdate") && !obj.isNull("roomPremiseUpdate")) {
                obj.optString("roomPremiseUpdate").trim().takeIf { it.isNotBlank() }
            } else null,
            dmSecretNotesUpdate = if (obj.has("dmSecretNotesUpdate") && !obj.isNull("dmSecretNotesUpdate")) {
                obj.optString("dmSecretNotesUpdate").trim().takeIf { it.isNotBlank() }
            } else null
        )
    }
}
