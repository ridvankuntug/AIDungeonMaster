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
    fun `gateway filters Gemini models across pagination and picks flash default`() = runTest {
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
                        {"name":"models/gemini-2.5-pro","displayName":"Gemini 2.5 Pro","supportedGenerationMethods":["generateContent"]}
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
                        {"name":"models/gemini-2.5-flash","displayName":"Gemini 2.5 Flash","supportedGenerationMethods":["generateContent"]},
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
        assertEquals(listOf("gemini-2.5-flash", "gemini-2.5-pro"), result.models.map { it.id })
        assertEquals("gemini-2.5-flash", result.recommendedModelId)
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
                    {"id":"o3-mini","owned_by":"openai"}
                  ]
                }
                """.trimIndent()
            )
        }
        val gateway = AiProviderGateway(transport)
        val result = gateway.fetchModels(AiProviderType.OPENAI, "sk-test", "")

        val ids = result.models.map { it.id }
        assertTrue("gpt-4o" in ids && "gpt-4o-mini" in ids && "o3-mini" in ids)
        assertFalse("whisper-1" in ids || "tts-1" in ids || "dall-e-3" in ids || "text-embedding-3-large" in ids)
        assertEquals("gpt-4o-mini", result.recommendedModelId)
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
        assertEquals("gpt-4o-mini-2024-07-18", result.actualModelUsed)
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

        assertEquals("claude-sonnet-4-20250514", result.actualModelUsed)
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
}
