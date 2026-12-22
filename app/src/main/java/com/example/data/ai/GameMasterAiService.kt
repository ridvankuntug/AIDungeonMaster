package com.example.data.ai

import android.util.Log
import com.example.data.local.CampaignEntity
import com.example.data.local.CharacterEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.StoryEntryEntity
import com.example.data.repository.JsonListCodec
import com.example.data.repository.toStats
import com.example.data.settings.AppSettingsManager
import com.example.domain.model.AbilityStat
import com.example.domain.model.ChapterSummaryEntry
import com.example.domain.model.CharacterGenerationResult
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
private const val AI_REQUEST_TIMEOUT_MS = 35_000L
private const val MAX_AI_ATTEMPTS = 3

private val TRANSIENT_HTTP_STATUS_CODES = setOf(408, 429, 500, 502, 503, 504)
private val NON_TRANSIENT_HTTP_STATUS_CODES = setOf(400, 401, 402, 403, 404)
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
    "cleartext",
    "eof"
)

class GameMasterAiService(
    private val settingsManager: AppSettingsManager,
    private val usageTracker: AiUsageTracker? = null,
    private val gateway: AiProviderGateway = AiProviderGateway()
) {

    private val characterSystemInstruction = """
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

    private val gmSystemInstruction = """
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

    private val chapterSummarySystemInstruction = """
        Sen bir masaüstü FRP kronik yazarısın. Verilen sahne kayıtlarından ve mevcut özete dayanarak hikâyenin o bölümünü akıcı, kısa ve sürükleyici bir TÜRKÇE bölüm özeti hâline getir.
        Önemli olayları, alınan kararları, NPC ilişki değişimlerini, keşfedilen ipuçlarını ve kaybedilen/kazanılan önemli şeyleri mutlaka koru.
        Ağır grafik vahşet veya açık yetişkin içerik kullanma.
    """.trimIndent()

    suspend fun testConnectionAndFetchModels(
        provider: AiProviderType,
        apiKey: String,
        compatibleBaseUrl: String
    ): AiModelFetchResult = gateway.fetchModels(
        provider = provider,
        apiKey = apiKey,
        compatibleBaseUrl = compatibleBaseUrl
    )

    private fun resolvePrimaryContext(): Triple<AiProviderType, String, String> {
        val config = settingsManager.aiProviderConfig.value
        val provider = config.activeProvider
        val apiKey = settingsManager.getApiKey(provider).trim()
        val modelId = config.selectedModelFor(provider).trim()
        val baseUrl = config.compatibleBaseUrl.trim()

        if (provider.requiresApiKey && apiKey.isBlank()) {
            throw MissingAiConfigurationException(
                "${provider.displayName} için API anahtarı tanımlanmamış. 'AI Sağlayıcı, Model & Kota' ekranından kendi anahtarını girip model seç."
            )
        }
        if (provider.supportsCustomBaseUrl && baseUrl.isBlank()) {
            throw MissingAiConfigurationException(
                "OpenAI-Uyumlu sunucu adresi (Base URL) boş. 'AI Sağlayıcı, Model & Kota' ekranından adres ve model tanımla."
            )
        }
        if (modelId.isBlank()) {
            throw MissingAiConfigurationException(
                "${provider.displayName} için henüz bir model seçilmedi. 'AI Sağlayıcı, Model & Kota' ekranından 'Test Et / Modelleri Getir' ile model seç."
            )
        }
        return Triple(provider, apiKey, baseUrl)
    }

    internal suspend fun executeWithRetries(
        systemInstruction: String,
        userPrompt: String,
        schemaSpec: AiSchemaSpec,
        onStatusUpdate: ((String) -> Unit)? = null,
        requiresVision: Boolean = false
    ): AiCompletionResult {
        val (provider, apiKey, baseUrl) = resolvePrimaryContext()
        val initialConfig = settingsManager.aiProviderConfig.value
        val primaryModel = initialConfig.selectedModelFor(provider).trim()
        val explicitFallback = initialConfig.fallbackModelFor(provider)
            .takeIf { it.isNotBlank() && !it.equals(primaryModel, ignoreCase = true) }

        val attempted = LinkedHashSet<String>()
        val candidateQueue = ArrayDeque<String>()
        val autoSource = initialConfig.fetchedModelsFor(provider)

        candidateQueue.addLast(primaryModel)
        if (!explicitFallback.isNullOrBlank()) {
            candidateQueue.addLast(explicitFallback)
        }

        val initialAutoModels = if (autoSource.isNotEmpty()) {
            autoSource
                .filter { !requiresVision || it.supportsVision != false }
                .map { it.id }
        } else {
            AiProviderGateway.defaultFallbackModelsFor(provider)
        }
        initialAutoModels.forEach { id ->
            val clean = id.trim()
            if (clean.isNotBlank() && candidateQueue.none { it.equals(clean, ignoreCase = true) }) {
                candidateQueue.addLast(clean)
            }
        }

        var lazyDiscoveryDone = autoSource.isNotEmpty()
        var lastError: Exception? = null

        while (attempted.size < MAX_AI_ATTEMPTS && candidateQueue.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val candidateModel = candidateQueue.removeFirst().trim()
            if (candidateModel.isBlank()) continue
            val candidateKey = candidateModel.lowercase()
            if (!attempted.add(candidateKey)) continue

            val isFallbackAttempt = !candidateModel.equals(primaryModel, ignoreCase = true)
            if (isFallbackAttempt) {
                onStatusUpdate?.invoke("Yedek modele geçiliyor: ${provider.shortLabel} ($candidateModel)…")
            }

            try {
                val result = withTimeout(AI_REQUEST_TIMEOUT_MS) {
                    gateway.generateStructuredJson(
                        provider = provider,
                        apiKey = apiKey,
                        compatibleBaseUrl = baseUrl,
                        modelId = candidateModel,
                        systemInstruction = systemInstruction,
                        userPrompt = userPrompt,
                        schemaSpec = schemaSpec,
                        timeoutMs = AI_REQUEST_TIMEOUT_MS.toInt(),
                        requiresVision = requiresVision
                    )
                }.copy(
                    usedFallback = isFallbackAttempt,
                    originalModel = if (isFallbackAttempt) primaryModel else null
                )

                val trackerProviderLabel = if (isFallbackAttempt) {
                    "${provider.shortLabel} (yedek)"
                } else {
                    provider.shortLabel
                }
                usageTracker?.recordSuccess(
                    providerName = trackerProviderLabel,
                    modelName = result.reportedModel.ifBlank { result.requestedModel },
                    promptTokens = result.promptTokens,
                    outputTokens = result.outputTokens,
                    totalTokens = result.totalTokens
                )
                return result
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "AI attempt ${attempted.size}/$MAX_AI_ATTEMPTS (${provider.shortLabel}:$candidateModel, fallback=$isFallbackAttempt) timed out", e)
                lastError = e
                if (!lazyDiscoveryDone && attempted.size < MAX_AI_ATTEMPTS && candidateQueue.isEmpty()) {
                    lazyDiscoveryDone = true
                    enqueueLazilyDiscoveredModels(
                        provider = provider,
                        apiKey = apiKey,
                        baseUrl = baseUrl,
                        explicitFallback = explicitFallback,
                        requiresVision = requiresVision,
                        attempted = attempted,
                        candidateQueue = candidateQueue,
                        onStatusUpdate = onStatusUpdate
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errorKind = classifyFallbackError(e, requiresVision)
                if (errorKind == AiFallbackErrorKind.RATE_LIMIT || isQuotaLikeError(e)) {
                    usageTracker?.recordQuotaError(e.localizedMessage ?: "Kota veya hız sınırı aşıldı")
                }
                if (!errorKind.shouldTriggerFallback) {
                    Log.w(TAG, "Non-fallback error ($errorKind) on ${provider.shortLabel}:$candidateModel", e)
                    throw e
                }
                Log.w(TAG, "Fallback-eligible error ($errorKind) on ${provider.shortLabel}:$candidateModel (${attempted.size}/$MAX_AI_ATTEMPTS)", e)
                lastError = e

                if (!lazyDiscoveryDone && attempted.size < MAX_AI_ATTEMPTS &&
                    (errorKind == AiFallbackErrorKind.MODEL_NOT_FOUND || candidateQueue.isEmpty())
                ) {
                    lazyDiscoveryDone = true
                    enqueueLazilyDiscoveredModels(
                        provider = provider,
                        apiKey = apiKey,
                        baseUrl = baseUrl,
                        explicitFallback = explicitFallback,
                        requiresVision = requiresVision,
                        attempted = attempted,
                        candidateQueue = candidateQueue,
                        onStatusUpdate = onStatusUpdate
                    )
                }
            }
        }
        throw lastError ?: IllegalStateException("Yapay zekâya $MAX_AI_ATTEMPTS denemede ulaşılamadı.")
    }

    private suspend fun enqueueLazilyDiscoveredModels(
        provider: AiProviderType,
        apiKey: String,
        baseUrl: String,
        explicitFallback: String?,
        requiresVision: Boolean,
        attempted: Set<String>,
        candidateQueue: ArrayDeque<String>,
        onStatusUpdate: ((String) -> Unit)?
    ) {
        onStatusUpdate?.invoke("${provider.shortLabel} için güncel modeller kontrol ediliyor…")
        val fetchResult = try {
            withTimeout(12_000L) {
                gateway.fetchModels(provider, apiKey, baseUrl)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Lazy model discovery timed out for ${provider.shortLabel}", e)
            return
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Lazy model discovery failed for ${provider.shortLabel}", e)
            return
        }
        if (fetchResult.models.isEmpty()) return

        settingsManager.cacheFetchedModels(
            provider = provider,
            models = fetchResult.models,
            statusMessage = "${fetchResult.models.size} uygun model otomatik keşfedildi"
        )

        val liveCompatible = fetchResult.models
            .filter { !requiresVision || it.supportsVision != false }
            .map { it.id.trim() }
            .filter { it.isNotBlank() && it.lowercase() !in attempted }

        val pendingExplicit = explicitFallback
            ?.takeIf { it.lowercase() !in attempted }
        val rebuilt = LinkedHashSet<String>()
        if (!pendingExplicit.isNullOrBlank()) {
            rebuilt.add(pendingExplicit)
        }
        liveCompatible.forEach { rebuilt.add(it) }

        candidateQueue.clear()
        rebuilt.forEach { candidateQueue.addLast(it) }
    }

    private fun providerAttributionLabel(completion: AiCompletionResult): String =
        completion.provider.shortLabel

    private fun modelDisplayLabel(completion: AiCompletionResult, includeOriginal: Boolean = false): String {
        val reported = completion.reportedModel.ifBlank { completion.requestedModel }
        if (!completion.usedFallback) return reported
        return if (includeOriginal && !completion.originalModel.isNullOrBlank()) {
            "$reported (yedek · ana: ${completion.originalModel})"
        } else {
            "$reported (yedek)"
        }
    }

    suspend fun generateCharacterFromPrompt(
        universe: UniverseType,
        customUniverseDesc: String,
        storyTone: StoryTone,
        characterPrompt: String,
        onStatusUpdate: ((String) -> Unit)? = null
    ): CharacterGenerationResult {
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
        val completion = executeWithRetries(
            systemInstruction = characterSystemInstruction,
            userPrompt = prompt,
            schemaSpec = AiSchemas.characterSchema,
            onStatusUpdate = onStatusUpdate
        )
        val draft = parseCharacterDraft(completion.rawJsonText)
        return CharacterGenerationResult(
            draft = draft,
            providerLabel = providerAttributionLabel(completion),
            modelUsed = modelDisplayLabel(completion, includeOriginal = true)
        )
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
        val completion = executeWithRetries(
            systemInstruction = gmSystemInstruction,
            userPrompt = prompt,
            schemaSpec = AiSchemas.gmTurnSchema,
            onStatusUpdate = onStatusUpdate
        )
        return parseGmTurnResponse(completion.rawJsonText).copy(
            aiProviderLabel = providerAttributionLabel(completion),
            aiModelUsed = modelDisplayLabel(completion)
        )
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
        val completion = executeWithRetries(
            systemInstruction = gmSystemInstruction,
            userPrompt = prompt,
            schemaSpec = AiSchemas.gmTurnSchema,
            onStatusUpdate = onStatusUpdate
        )
        return parseGmTurnResponse(completion.rawJsonText).copy(
            aiProviderLabel = providerAttributionLabel(completion),
            aiModelUsed = modelDisplayLabel(completion)
        )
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
        val completion = executeWithRetries(
            systemInstruction = chapterSummarySystemInstruction,
            userPrompt = prompt,
            schemaSpec = AiSchemas.chapterSummarySchema,
            onStatusUpdate = onStatusUpdate
        )
        val obj = JSONObject(completion.rawJsonText)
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

        fun classifyFallbackError(e: Throwable, requiresVision: Boolean = false): AiFallbackErrorKind {
            return when {
                e is MissingAiConfigurationException -> AiFallbackErrorKind.NOT_CONFIGURED
                e is AiParseException -> AiFallbackErrorKind.PARSE_ERROR
                e is AiHttpException -> {
                    val combined = "${e.responseBody} ${e.message}"
                    when {
                        e.statusCode == 401 || e.statusCode == 403 -> AiFallbackErrorKind.INVALID_KEY
                        e.statusCode == 402 -> AiFallbackErrorKind.BAD_REQUEST
                        e.statusCode == 404 -> AiFallbackErrorKind.MODEL_NOT_FOUND
                        e.statusCode == 400 && isDeprecatedOrUnsupportedModelMessage(combined) ->
                            AiFallbackErrorKind.MODEL_NOT_FOUND
                        e.statusCode == 400 && requiresVision && isVisionUnsupportedMessage(combined) ->
                            AiFallbackErrorKind.VISION_UNSUPPORTED
                        e.statusCode == 400 -> AiFallbackErrorKind.BAD_REQUEST
                        e.statusCode == 429 -> AiFallbackErrorKind.RATE_LIMIT
                        e.statusCode == 408 || e.statusCode == 504 -> AiFallbackErrorKind.TIMEOUT
                        e.statusCode in 500..599 -> AiFallbackErrorKind.SERVER_ERROR
                        else -> AiFallbackErrorKind.BAD_REQUEST
                    }
                }
                e is TimeoutCancellationException || e is SocketTimeoutException -> AiFallbackErrorKind.TIMEOUT
                e is UnknownHostException || e is ConnectException || e is IOException -> AiFallbackErrorKind.NETWORK
                else -> {
                    val msg = e.message.orEmpty().lowercase()
                    when {
                        "timed out" in msg || "timeout" in msg || "deadline exceeded" in msg ->
                            AiFallbackErrorKind.TIMEOUT
                        "429" in msg || "quota" in msg || "rate limit" in msg ||
                            "resource_exhausted" in msg || "resource exhausted" in msg ||
                            "too many requests" in msg ->
                            AiFallbackErrorKind.RATE_LIMIT
                        "overloaded" in msg || "high demand" in msg || "unavailable" in msg ->
                            AiFallbackErrorKind.SERVER_ERROR
                        NETWORK_ERROR_PHRASES.any { it in msg } ->
                            AiFallbackErrorKind.NETWORK
                        else -> AiFallbackErrorKind.UNKNOWN
                    }
                }
            }
        }

        fun isNonTransientConfigError(e: Throwable): Boolean {
            if (e is MissingAiConfigurationException) return true
            if (e is AiHttpException && e.statusCode in NON_TRANSIENT_HTTP_STATUS_CODES) return true
            val msg = e.message.orEmpty().lowercase()
            return "http 401" in msg || "http 403" in msg || "http 404" in msg || "api anahtar" in msg
        }

        fun isQuotaLikeError(e: Throwable): Boolean {
            var cur: Throwable? = e
            var depth = 0
            while (cur != null && depth < 5) {
                if (cur is AiHttpException && (cur.statusCode == 429 || cur.statusCode == 402)) return true
                val msg = cur.message.orEmpty().lowercase()
                if ("429" in msg || "quota" in msg || "resource_exhausted" in msg ||
                    "resource exhausted" in msg || "rate limit" in msg || "too many requests" in msg ||
                    "insufficient_quota" in msg || "credit" in msg || "billing" in msg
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
                if (cur is TimeoutCancellationException || cur is SocketTimeoutException) return true
                if (cur is AiHttpException && cur.statusCode in setOf(408, 500, 502, 503, 504)) return true
                val msg = cur.message.orEmpty().lowercase()
                if ("503" in msg || "504" in msg || "502" in msg || "overloaded" in msg ||
                    "high demand" in msg || "unavailable" in msg || "deadline exceeded" in msg
                ) {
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
                e is MissingAiConfigurationException -> AiFailureDiagnostic(
                    category = AiFailureCategory.CONFIG,
                    title = "AI Anahtarı / Model Gerekli",
                    message = e.message ?: "Önce 'AI Sağlayıcı, Model & Kota' ekranından kendi API anahtarını girip model seç."
                )
                e is AiParseException -> AiFailureDiagnostic(
                    category = AiFailureCategory.UNKNOWN,
                    title = "Yanıt Ayrıştırılamadı",
                    message = e.message?.takeIf { it.isNotBlank() } ?: "Yapay zekâ yanıtı beklenen JSON biçiminde değil."
                )
                e is AiHttpException && (e.statusCode == 401 || e.statusCode == 403) -> AiFailureDiagnostic(
                    category = AiFailureCategory.CONFIG,
                    title = "Geçersiz API Anahtarı veya Yetki Hatası",
                    message = "${e.message}. Sağlayıcı anahtarını ve izinlerini 'AI Sağlayıcı, Model & Kota' ekranından kontrol et."
                )
                e is AiHttpException && e.statusCode == 402 -> AiFailureDiagnostic(
                    category = AiFailureCategory.QUOTA,
                    title = "Yetersiz Bakiye / Kredi",
                    message = "${e.message}. Seçili sağlayıcı hesabındaki kredi veya faturalandırmayı kontrol et."
                )
                e is AiHttpException && e.statusCode == 404 -> AiFailureDiagnostic(
                    category = AiFailureCategory.CONFIG,
                    title = "Model veya Uç Nokta Bulunamadı",
                    message = "${e.message}. Seçili model ID'sini veya sunucu adresini kontrol et."
                )
                e is AiHttpException && e.statusCode == 400 && isDeprecatedOrUnsupportedModelMessage(e.responseBody + " " + e.message) -> AiFailureDiagnostic(
                    category = AiFailureCategory.CONFIG,
                    title = "Model Kullanılamıyor / Güncellenmeli",
                    message = "${e.message}. 'AI Sağlayıcı, Model & Kota' ekranından daha güncel bir metin modeli seç."
                )
                isQuotaLikeError(e) -> AiFailureDiagnostic(
                    category = AiFailureCategory.QUOTA,
                    title = "Kota / Hız Sınırı Aşıldı",
                    message = "Seçili API anahtarının kullanım kotası veya anlık istek limiti doldu (429). Kısa süre bekleyip tekrar deneyin."
                )
                isOverloadOrTimeoutError(e) -> AiFailureDiagnostic(
                    category = AiFailureCategory.OVERLOAD,
                    title = "Sunucu Yoğunluğu / Zaman Aşımı",
                    message = "Sağlayıcı yoğunluğu nedeniyle $MAX_AI_ATTEMPTS denemede zamanında yanıt alınamadı. Birazdan tekrar deneyin."
                )
                isLikelyNetworkFailure(e) -> AiFailureDiagnostic(
                    category = AiFailureCategory.NETWORK,
                    title = "Ağ Bağlantısı Kurulamadı",
                    message = "İnternet veya sunucu bağlantısı kurulamadı. Bağlantıyı kontrol edip tekrar deneyin."
                )
                isNonTransientConfigError(e) -> AiFailureDiagnostic(
                    category = AiFailureCategory.CONFIG,
                    title = "Sağlayıcı Yapılandırma Hatası",
                    message = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "AI sağlayıcı ayarları doğrulanamadı."
                )
                else -> AiFailureDiagnostic(
                    category = AiFailureCategory.UNKNOWN,
                    title = "Oyun Yöneticisi Ulaşılamadı",
                    message = e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
                )
            }
        }

        private fun isDeprecatedOrUnsupportedModelMessage(rawText: String): Boolean {
            val low = rawText.lowercase()
            return "not found" in low ||
                "deprecated" in low ||
                "no longer available" in low ||
                "no longer supported" in low ||
                "retired" in low ||
                "is not supported for generatecontent" in low ||
                "not supported for generatecontent" in low ||
                "shut down" in low
        }

        private fun isVisionUnsupportedMessage(rawText: String): Boolean {
            val low = rawText.lowercase()
            val mentionsMedia = "image" in low || "vision" in low || "multimodal" in low || "media" in low
            val mentionsUnsupported = "not support" in low || "unsupported" in low ||
                "does not support" in low || "cannot process" in low ||
                "not allowed" in low || "invalid" in low
            return mentionsMedia && mentionsUnsupported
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
