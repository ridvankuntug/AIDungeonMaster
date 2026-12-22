package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiEndpointMiddleware
import com.example.data.ai.AiHttpTransport
import com.example.data.ai.AiProviderGateway
import com.example.data.ai.AiProviderType
import com.example.data.ai.AiSchemas
import com.example.data.ai.HttpExchangeResponse
import com.example.data.ai.StructuredOutputMiddleware
import com.example.data.settings.AppSettingsManager
import com.example.data.settings.InMemoryByokSecretsStore
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ByokMiddlewareTest {

    private class RecordedRequest(
        val url: String,
        val method: String,
        val headers: Map<String, String>,
        val body: String?
    )

    private class FakeTransport(
        private val responder: (RecordedRequest) -> HttpExchangeResponse
    ) : AiHttpTransport {
        val requests = mutableListOf<RecordedRequest>()
        override suspend fun execute(
            url: String,
            method: String,
            headers: Map<String, String>,
            body: String?,
            timeoutMs: Int
        ): HttpExchangeResponse {
            val req = RecordedRequest(url, method, headers, body)
            requests += req
            return responder(req)
        }
    }

    @Test
    fun `endpoint middleware normalizes compatible URLs and enforces HTTPS outside localhost`() {
        assertEquals(
            "https://openrouter.ai/api/v1",
            AiEndpointMiddleware.normalizeCompatibleBaseUrl("openrouter.ai/api/chat/completions")
        )
        assertEquals(
            "http://localhost:11434/v1",
            AiEndpointMiddleware.normalizeCompatibleBaseUrl("localhost:11434/v1/models")
        )
        assertEquals(
            "https://api.groq.com/openai/v1",
            AiEndpointMiddleware.normalizeCompatibleBaseUrl("https://api.groq.com/openai/v1/")
        )

        assertNotNull(AiEndpointMiddleware.validateUrlSecurity("http://api.example.com/v1"))
        assertNull(AiEndpointMiddleware.validateUrlSecurity("https://api.example.com/v1"))
        assertNull(AiEndpointMiddleware.validateUrlSecurity("http://10.0.2.2:11434/v1"))
        assertNull(AiEndpointMiddleware.validateUrlSecurity("http://127.0.0.1:11434/v1"))
    }

    @Test
    fun `structured output middleware strips think tags fences and enforces required keys`() {
        val raw = """
            <think>plan step by step</think>
            ```json
            {"narrative":"Karanlık koridorda meşalen titredi.","sceneTitle":"Zindan"}
            ```
        """.trimIndent()
        val parsed = StructuredOutputMiddleware.extractAndValidateJson(
            rawText = raw,
            requiredNonBlankKeys = listOf("narrative")
        )
        assertEquals("Zindan", parsed.optString("sceneTitle"))

        var threw = false
        try {
            StructuredOutputMiddleware.extractAndValidateJson(
                rawText = """{"narrative":"   "}""",
                requiredNonBlankKeys = listOf("narrative")
            )
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue("Expected blank required key to throw", threw)
    }

    @Test
    fun `gateway filters Gemini image and Nano Banana models and picks newer non-deprecated default`() = runTest {
        val transport = FakeTransport { req ->
            if (!req.url.contains("pageToken=")) {
                assertEquals("AIzaTestKey", req.headers["x-goog-api-key"])
                HttpExchangeResponse(
                    200,
                    """
                    {
                      "models": [
                        {"name":"models/text-embedding-004","supportedGenerationMethods":["embedContent"]},
                        {"name":"models/gemini-2.5-flash-preview-tts","supportedGenerationMethods":["generateContent"]},
                        {"name":"models/gemini-2.5-flash-image","displayName":"Nano Banana","supportedGenerationMethods":["generateContent"]},
                        {"name":"models/gemini-nano-banana-2.1","displayName":"Nano Banana 2.1","supportedGenerationMethods":["generateContent"]},
                        {"name":"models/gemini-custom-preview","displayName":"Experimental Visual","description":"Fast image generation model","supportedGenerationMethods":["generateContent"]},
                        {"name":"models/gemini-2.5-flash","displayName":"Gemini 2.5 Flash","description":"Deprecated model","supportedGenerationMethods":["generateContent"]}
                      ],
                      "nextPageToken":"page2"
                    }
                    """.trimIndent()
                )
            } else {
                HttpExchangeResponse(
                    200,
                    """
                    {
                      "models": [
                        {"name":"models/gemini-3.5-flash-lite","displayName":"Gemini 3.5 Flash Lite","supportedGenerationMethods":["generateContent"]},
                        {"name":"models/gemini-3.8-flash","displayName":"Gemini 3.8 Flash","supportedGenerationMethods":["generateContent"]},
                        {"name":"models/gemini-3.1-flash-lite-image","displayName":"Nano Banana 2 Lite","supportedGenerationMethods":["generateContent"]},
                        {"name":"models/imagen-3.0-generate-002","supportedGenerationMethods":["generateContent"]}
                      ]
                    }
                    """.trimIndent()
                )
            }
        }
        val gateway = AiProviderGateway(transport)
        val result = gateway.fetchModels(AiProviderType.GEMINI, "AIzaTestKey", "")

        assertTrue(result.endpointSupportsListing)
        val ids = result.models.map { it.id }
        assertEquals(listOf("gemini-3.8-flash", "gemini-3.5-flash-lite"), ids)
        assertEquals("gemini-3.8-flash", result.recommendedModelId)
    }

    @Test
    fun `gateway filters OpenAI chat models and excludes non-chat endpoints`() = runTest {
        val transport = FakeTransport {
            HttpExchangeResponse(
                200,
                """
                {
                  "data": [
                    {"id":"whisper-1","owned_by":"openai"},
                    {"id":"tts-1","owned_by":"openai"},
                    {"id":"dall-e-3","owned_by":"openai"},
                    {"id":"text-embedding-3-large","owned_by":"openai"},
                    {"id":"gpt-4o-realtime-preview","owned_by":"openai"},
                    {"id":"gpt-4o","owned_by":"openai"},
                    {"id":"gpt-4o-mini","owned_by":"openai"},
                    {"id":"gpt-4.1-mini","owned_by":"openai"},
                    {"id":"o3-mini","owned_by":"openai"}
                  ]
                }
                """.trimIndent()
            )
        }
        val gateway = AiProviderGateway(transport)
        val result = gateway.fetchModels(AiProviderType.OPENAI, "sk-test", "")

        val ids = result.models.map { it.id }
        assertTrue("gpt-4.1-mini" in ids && "gpt-4o" in ids && "gpt-4o-mini" in ids && "o3-mini" in ids)
        assertFalse("whisper-1" in ids || "tts-1" in ids || "dall-e-3" in ids || "text-embedding-3-large" in ids)
        assertEquals("gpt-4.1-mini", result.recommendedModelId)
    }

    @Test
    fun `gateway filters image and Nano Banana models and extracts vision metadata from OpenAI-compatible responses`() = runTest {
        val transport = FakeTransport {
            HttpExchangeResponse(
                200,
                """
                {
                  "data": [
                    {"id":"google/gemini-2.5-flash-image","name":"Nano Banana"},
                    {"id":"black-forest-labs/flux-1.1-pro","name":"FLUX 1.1 Pro"},
                    {"id":"custom/art-maker","name":"Art Maker","architecture":{"output_modalities":["image"]}},
                    {"id":"custom/painter-v2","name":"Painter V2","architecture":{"modality":"text+image->image"}},
                    {"id":"meta-llama/llama-3.3-70b-instruct","name":"Llama 3.3 70B","architecture":{"input_modalities":["text"],"output_modalities":["text"],"modality":"text->text"}},
                    {"id":"google/gemini-3.8-flash","name":"Gemini 3.8 Flash","architecture":{"input_modalities":["text","image"],"output_modalities":["text"],"modality":"text+image->text"}},
                    {"id":"qwen/qwen3-coder","name":"Qwen 3 Coder"}
                  ]
                }
                """.trimIndent()
            )
        }
        val gateway = AiProviderGateway(transport)
        val result = gateway.fetchModels(
            AiProviderType.OPENAI_COMPATIBLE,
            "sk-or-test",
            "https://openrouter.ai/api/v1"
        )
        val byId = result.models.associateBy { it.id }
        assertEquals(
            setOf("google/gemini-3.8-flash", "meta-llama/llama-3.3-70b-instruct", "qwen/qwen3-coder"),
            byId.keys
        )
        assertEquals(true, byId["google/gemini-3.8-flash"]?.supportsVision)
        assertEquals(false, byId["meta-llama/llama-3.3-70b-instruct"]?.supportsVision)
        assertNull(byId["qwen/qwen3-coder"]?.supportsVision)
    }

    @Test
    fun `gateway handles OpenAI-compatible servers without models endpoint gracefully`() = runTest {
        val transport = FakeTransport { HttpExchangeResponse(404, """{"error":"not found"}""") }
        val gateway = AiProviderGateway(transport)
        val result = gateway.fetchModels(
            AiProviderType.OPENAI_COMPATIBLE,
            "",
            "http://localhost:11434/v1"
        )
        assertFalse(result.endpointSupportsListing)
        assertTrue(result.models.isEmpty())
    }

    @Test
    fun `gateway falls back from json_schema to json_object and repairs malformed JSON once`() = runTest {
        var callCount = 0
        val transport = FakeTransport { req ->
            callCount++
            val bodyJson = JSONObject(req.body ?: "{}")
            val formatType = bodyJson.optJSONObject("response_format")?.optString("type").orEmpty()
            when (callCount) {
                1 -> {
                    assertEquals("json_schema", formatType)
                    HttpExchangeResponse(400, """{"error":{"message":"json_schema not supported for this model"}}""")
                }
                2 -> {
                    assertEquals("json_object", formatType)
                    HttpExchangeResponse(
                        200,
                        """
                        {
                          "model":"gpt-4o-mini-2024-07-18",
                          "choices":[{"message":{"content":"Bozuk yanıt json değil"}}],
                          "usage":{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15}
                        }
                        """.trimIndent()
                    )
                }
                else -> HttpExchangeResponse(
                    200,
                    """
                    {
                      "model":"gpt-4o-mini-2024-07-18",
                      "choices":[{"message":{"content":"{\"title\":\"Gölge\",\"summary\":\"Kahraman kapıyı açtı.\"}"}}],
                      "usage":{"prompt_tokens":20,"completion_tokens":12,"total_tokens":32}
                    }
                    """.trimIndent()
                )
            }
        }
        val gateway = AiProviderGateway(transport)
        val result = gateway.generateStructuredJson(
            provider = AiProviderType.OPENAI,
            apiKey = "sk-test",
            compatibleBaseUrl = "",
            modelId = "gpt-4o-mini",
            systemInstruction = "Sistem",
            userPrompt = "Özetle",
            schemaSpec = AiSchemas.chapterSummarySchema,
            timeoutMs = 15_000
        )

        assertEquals(3, callCount)
        assertEquals("gpt-4o-mini-2024-07-18", result.reportedModel)
        assertEquals("Kahraman kapıyı açtı.", JSONObject(result.rawJsonText).optString("summary"))
    }

    @Test
    fun `gateway extracts Anthropic tool_use JSON and actual model`() = runTest {
        val transport = FakeTransport { req ->
            assertEquals("sk-ant-test", req.headers["x-api-key"])
            HttpExchangeResponse(
                200,
                """
                {
                  "model":"claude-sonnet-4-20250514",
                  "content":[
                    {"type":"tool_use","id":"t1","name":"rpg_chapter_summary","input":{"title":"İlk Gece","summary":"Hana ulaşıldı."}}
                  ],
                  "usage":{"input_tokens":30,"output_tokens":18}
                }
                """.trimIndent()
            )
        }
        val gateway = AiProviderGateway(transport)
        val result = gateway.generateStructuredJson(
            provider = AiProviderType.ANTHROPIC,
            apiKey = "sk-ant-test",
            compatibleBaseUrl = "",
            modelId = "claude-sonnet-4-20250514",
            systemInstruction = "Sistem",
            userPrompt = "Özetle",
            schemaSpec = AiSchemas.chapterSummarySchema,
            timeoutMs = 15_000
        )

        assertEquals("claude-sonnet-4-20250514", result.reportedModel)
        assertEquals(48, result.totalTokens)
        assertEquals("İlk Gece", JSONObject(result.rawJsonText).optString("title"))
    }

    @Test
    fun `settings manager persists BYOK config and masks secrets without exposing raw keys`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val secrets = InMemoryByokSecretsStore()
        val manager = AppSettingsManager(context, secrets)

        assertFalse(manager.aiProviderConfig.value.isProviderReady(AiProviderType.OPENAI))
        manager.setActiveAiProvider(AiProviderType.OPENAI)
        manager.setApiKey(AiProviderType.OPENAI, "sk-proj-secret-9988")
        manager.setSelectedModel(AiProviderType.OPENAI, "gpt-4o-mini")

        val state = manager.aiProviderConfig.value
        assertEquals(AiProviderType.OPENAI, state.activeProvider)
        assertTrue(state.isProviderReady(AiProviderType.OPENAI))
        assertEquals("sk-p••••9988", state.keyMaskFor(AiProviderType.OPENAI))
        assertFalse(state.keyMaskFor(AiProviderType.OPENAI).contains("secret"))
        assertEquals("sk-proj-secret-9988", manager.getApiKey(AiProviderType.OPENAI))
    }

    @Test
    fun `diagnoseError flags deprecated model HTTP 400 as CONFIG with update guidance`() {
        val err = com.example.data.ai.AiHttpException(
            statusCode = 400,
            responseBody = """{"error":{"message":"This model gemini-2.5-flash is deprecated and no longer available."}}""",
            message = "Google Gemini HTTP 400: model deprecated"
        )
        val diag = com.example.data.ai.GameMasterAiService.diagnoseError(err, "fallback")
        assertEquals(com.example.data.ai.AiFailureCategory.CONFIG, diag.category)
        assertTrue(diag.title.contains("Kullanılamıyor"))
    }

    @Test
    fun `fallback follows primary then explicit fallback then auto model capped at 3 distinct attempts`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val secrets = InMemoryByokSecretsStore()
        val manager = AppSettingsManager(context, secrets)

        manager.setActiveAiProvider(AiProviderType.GEMINI)
        manager.setApiKey(AiProviderType.GEMINI, "AIzaPrimary")
        manager.saveFetchedModels(
            provider = AiProviderType.GEMINI,
            models = listOf(
                com.example.data.ai.AiModelOption("gemini-3.8-flash", "Gemini 3.8 Flash", isRecommended = true),
                com.example.data.ai.AiModelOption("gemini-3.5-flash-lite", "Gemini 3.5 Flash Lite"),
                com.example.data.ai.AiModelOption("gemini-4-hydrogen", "Gemini 4 Hydrogen"),
                com.example.data.ai.AiModelOption("gemini-4-extra", "Gemini 4 Extra")
            ),
            autoSelectModelId = "gemini-3.8-flash",
            statusMessage = "ok"
        )
        manager.setSelectedModel(AiProviderType.GEMINI, "gemini-3.8-flash")
        manager.setFallbackModel(AiProviderType.GEMINI, "gemini-4-hydrogen")

        // Setting fallback equal to primary must be ignored/cleared
        manager.setFallbackModel(AiProviderType.GEMINI, "gemini-3.8-flash")
        assertEquals("", manager.aiProviderConfig.value.fallbackModelFor(AiProviderType.GEMINI))
        manager.setFallbackModel(AiProviderType.GEMINI, "gemini-4-hydrogen")

        val attemptedUrls = mutableListOf<String>()
        val transport = FakeTransport { req ->
            attemptedUrls += req.url
            when {
                req.url.contains("gemini-3.8-flash:generateContent") ->
                    HttpExchangeResponse(429, """{"error":{"message":"Quota exceeded"}}""")
                req.url.contains("gemini-4-hydrogen:generateContent") ->
                    HttpExchangeResponse(503, """{"error":{"message":"Service unavailable"}}""")
                req.url.contains("gemini-3.5-flash-lite:generateContent") ->
                    HttpExchangeResponse(
                        200,
                        """
                        {
                          "modelVersion":"gemini-3.5-flash-lite-001",
                          "candidates":[{"content":{"parts":[{"text":"{\"name\":\"Kael\",\"race\":\"İnsan\",\"characterClass\":\"Savaşçı\",\"subclassPath\":\"\",\"level\":1,\"backstory\":\"Cesur bir gezgin.\",\"abilities\":[\"Kalkan Duvarı\"],\"gold\":25,\"str\":15,\"dex\":12,\"con\":14,\"intel\":10,\"wis\":11,\"cha\":10,\"startingItems\":[]}"}]}}],
                          "usageMetadata":{"promptTokenCount":50,"candidatesTokenCount":40,"totalTokenCount":90}
                        }
                        """.trimIndent()
                    )
                else -> HttpExchangeResponse(500, """{"error":{"message":"Unexpected model call"}}""")
            }
        }
        val service = com.example.data.ai.GameMasterAiService(
            settingsManager = manager,
            usageTracker = null,
            gateway = AiProviderGateway(transport)
        )

        val statusMessages = mutableListOf<String>()
        val result = service.generateCharacterFromPrompt(
            universe = com.example.domain.model.UniverseType.DARK_FANTASY,
            customUniverseDesc = "",
            storyTone = com.example.domain.model.StoryTone.BALANCED_PG13,
            characterPrompt = "Savaşçı insan",
            onStatusUpdate = { statusMessages += it }
        )

        assertEquals(3, attemptedUrls.size)
        assertTrue(attemptedUrls[0].contains("gemini-3.8-flash:generateContent"))
        assertTrue(attemptedUrls[1].contains("gemini-4-hydrogen:generateContent"))
        assertTrue(attemptedUrls[2].contains("gemini-3.5-flash-lite:generateContent"))
        assertEquals("Gemini", result.providerLabel)
        assertTrue(result.modelUsed.contains("gemini-3.5-flash-lite-001 (yedek"))
        assertTrue(result.modelUsed.contains("ana: gemini-3.8-flash"))
        assertTrue(statusMessages.any { it.contains("Yedek") })
    }

    @Test
    fun `lazy discovery fetches live models on MODEL_NOT_FOUND without overwriting primary selection`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val secrets = InMemoryByokSecretsStore()
        val manager = AppSettingsManager(context, secrets)

        manager.setActiveAiProvider(AiProviderType.GEMINI)
        manager.setApiKey(AiProviderType.GEMINI, "AIzaLazy")
        manager.setSelectedModel(AiProviderType.GEMINI, "gemini-2.5-flash")

        val calls = mutableListOf<String>()
        val transport = FakeTransport { req ->
            calls += "${req.method} ${req.url}"
            when {
                req.url.contains("gemini-2.5-flash:generateContent") ->
                    HttpExchangeResponse(
                        400,
                        """{"error":{"message":"This model gemini-2.5-flash is deprecated and no longer available."}}"""
                    )
                req.method == "GET" && req.url.contains("/v1beta/models") ->
                    HttpExchangeResponse(
                        200,
                        """
                        {
                          "models": [
                            {"name":"models/gemini-3.8-flash","displayName":"Gemini 3.8 Flash","supportedGenerationMethods":["generateContent"]},
                            {"name":"models/gemini-2.5-flash","displayName":"Gemini 2.5 Flash","supportedGenerationMethods":["generateContent"]}
                          ]
                        }
                        """.trimIndent()
                    )
                req.url.contains("gemini-3.8-flash:generateContent") ->
                    HttpExchangeResponse(
                        200,
                        """
                        {
                          "modelVersion":"gemini-3.8-flash-live",
                          "candidates":[{"content":{"parts":[{"text":"{\"title\":\"Yedek\",\"summary\":\"Canlı model yanıtladı.\"}"}]}}]
                        }
                        """.trimIndent()
                    )
                else -> HttpExchangeResponse(404, """{"error":{"message":"not found"}}""")
            }
        }
        val service = com.example.data.ai.GameMasterAiService(
            settingsManager = manager,
            usageTracker = null,
            gateway = AiProviderGateway(transport)
        )

        val completion = service.executeWithRetries(
            systemInstruction = "Sistem",
            userPrompt = "Özetle",
            schemaSpec = AiSchemas.chapterSummarySchema
        )

        assertEquals("gemini-3.8-flash", completion.requestedModel)
        assertEquals("gemini-3.8-flash-live", completion.reportedModel)
        assertTrue(completion.usedFallback)
        assertEquals("gemini-2.5-flash", completion.originalModel)
        // Primary selection MUST NOT be overwritten by lazy discovery
        assertEquals("gemini-2.5-flash", manager.aiProviderConfig.value.selectedModelFor(AiProviderType.GEMINI))
        assertEquals(listOf("gemini-3.8-flash"), manager.aiProviderConfig.value.fetchedModelsFor(AiProviderType.GEMINI).map { it.id })
        assertEquals(1, calls.count { it.startsWith("GET ") })
    }

    @Test
    fun `vision requests skip models with supportsVision false and fallback on VISION_UNSUPPORTED`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val secrets = InMemoryByokSecretsStore()
        val manager = AppSettingsManager(context, secrets)

        manager.setActiveAiProvider(AiProviderType.OPENAI_COMPATIBLE)
        manager.setCompatibleBaseUrl("https://openrouter.ai/api/v1")
        manager.setApiKey(AiProviderType.OPENAI_COMPATIBLE, "sk-or-vis")
        manager.saveFetchedModels(
            provider = AiProviderType.OPENAI_COMPATIBLE,
            models = listOf(
                com.example.data.ai.AiModelOption("custom/primary-v", "Primary V", supportsVision = null),
                com.example.data.ai.AiModelOption("custom/text-only", "Text Only", supportsVision = false),
                com.example.data.ai.AiModelOption("custom/vision-ok", "Vision OK", supportsVision = true)
            ),
            autoSelectModelId = "custom/primary-v",
            statusMessage = "ok"
        )
        manager.setSelectedModel(AiProviderType.OPENAI_COMPATIBLE, "custom/primary-v")

        val requestedModels = mutableListOf<String>()
        val transport = FakeTransport { req ->
            val model = JSONObject(req.body ?: "{}").optString("model")
            requestedModels += model
            if (model == "custom/primary-v") {
                HttpExchangeResponse(400, """{"error":{"message":"Image input is not supported by this model"}}""")
            } else {
                HttpExchangeResponse(
                    200,
                    """
                    {
                      "model":"custom/vision-ok",
                      "choices":[{"message":{"content":"{\"title\":\"Görsel\",\"summary\":\"Başarılı.\"}"}}]
                    }
                    """.trimIndent()
                )
            }
        }
        val service = com.example.data.ai.GameMasterAiService(
            settingsManager = manager,
            usageTracker = null,
            gateway = AiProviderGateway(transport)
        )

        val completion = service.executeWithRetries(
            systemInstruction = "Sistem",
            userPrompt = "Görseli incele",
            schemaSpec = AiSchemas.chapterSummarySchema,
            requiresVision = true
        )

        assertEquals(listOf("custom/primary-v", "custom/vision-ok"), requestedModels)
        assertTrue(completion.usedFallback)
        assertEquals("custom/primary-v", completion.originalModel)
    }

    @Test
    fun `non-fallback errors fail immediately after one attempt without discovery or retry`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val secrets = InMemoryByokSecretsStore()
        val manager = AppSettingsManager(context, secrets)

        manager.setActiveAiProvider(AiProviderType.GEMINI)
        manager.setApiKey(AiProviderType.GEMINI, "AIzaBad")
        manager.setSelectedModel(AiProviderType.GEMINI, "gemini-3.8-flash")
        manager.setFallbackModel(AiProviderType.GEMINI, "gemini-3.5-flash-lite")

        val cases: List<Pair<String, (RecordedRequest) -> HttpExchangeResponse>> = listOf(
            "401 INVALID_KEY" to { HttpExchangeResponse(401, """{"error":{"message":"API key not valid"}}""") },
            "403 INVALID_KEY" to { HttpExchangeResponse(403, """{"error":{"message":"Forbidden"}}""") },
            "400 BAD_REQUEST" to { HttpExchangeResponse(400, """{"error":{"message":"Invalid JSON payload field"}}""") },
            "200 PARSE_ERROR" to { HttpExchangeResponse(200, """not-json-at-all""") }
        )

        cases.forEach { (label, responder) ->
            val transport = FakeTransport(responder)
            val service = com.example.data.ai.GameMasterAiService(
                settingsManager = manager,
                usageTracker = null,
                gateway = AiProviderGateway(transport)
            )
            var threw = false
            try {
                service.executeWithRetries(
                    systemInstruction = "Sistem",
                    userPrompt = "Özetle",
                    schemaSpec = AiSchemas.chapterSummarySchema
                )
            } catch (_: Exception) {
                threw = true
            }
            assertTrue("Expected $label to throw", threw)
            assertEquals("Expected $label to perform only 1 request without fallback", 1, transport.requests.size)
        }

        // Network error must also fail immediately without fallback
        val netTransport = object : AiHttpTransport {
            var count = 0
            override suspend fun execute(
                url: String,
                method: String,
                headers: Map<String, String>,
                body: String?,
                timeoutMs: Int
            ): HttpExchangeResponse {
                count++
                throw java.net.UnknownHostException("offline")
            }
        }
        val netService = com.example.data.ai.GameMasterAiService(
            settingsManager = manager,
            usageTracker = null,
            gateway = AiProviderGateway(netTransport)
        )
        var netThrew = false
        try {
            netService.executeWithRetries(
                systemInstruction = "Sistem",
                userPrompt = "Özetle",
                schemaSpec = AiSchemas.chapterSummarySchema
            )
        } catch (_: java.net.UnknownHostException) {
            netThrew = true
        }
        assertTrue(netThrew)
        assertEquals(1, netTransport.count)
    }

    @Test
    fun `classifyFallbackError distinguishes retryable and non-retryable error kinds`() {
        val classify = com.example.data.ai.GameMasterAiService.Companion::classifyFallbackError

        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.MODEL_NOT_FOUND,
            classify(com.example.data.ai.AiHttpException(404, "", "not found"), false)
        )
        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.MODEL_NOT_FOUND,
            classify(com.example.data.ai.AiHttpException(400, "model is not supported for generateContent", "bad"), false)
        )
        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.RATE_LIMIT,
            classify(com.example.data.ai.AiHttpException(429, "quota", "too many"), false)
        )
        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.SERVER_ERROR,
            classify(com.example.data.ai.AiHttpException(503, "overloaded", "down"), false)
        )
        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.TIMEOUT,
            classify(java.net.SocketTimeoutException("read timed out"), false)
        )
        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.VISION_UNSUPPORTED,
            classify(com.example.data.ai.AiHttpException(400, "image input unsupported", "bad"), true)
        )
        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.BAD_REQUEST,
            classify(com.example.data.ai.AiHttpException(400, "image input unsupported", "bad"), false)
        )
        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.INVALID_KEY,
            classify(com.example.data.ai.AiHttpException(401, "", "unauth"), false)
        )
        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.NETWORK,
            classify(java.net.UnknownHostException("no host"), false)
        )
        assertEquals(
            com.example.data.ai.AiFallbackErrorKind.PARSE_ERROR,
            classify(com.example.data.ai.AiParseException("bad json"), false)
        )
    }
}
