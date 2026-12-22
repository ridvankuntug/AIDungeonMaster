package com.example.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

data class HttpExchangeResponse(
    val statusCode: Int,
    val body: String
)

interface AiHttpTransport {
    suspend fun execute(
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String?,
        timeoutMs: Int
    ): HttpExchangeResponse
}

class UrlConnectionAiHttpTransport : AiHttpTransport {
    override suspend fun execute(
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String?,
        timeoutMs: Int
    ): HttpExchangeResponse = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = timeoutMs.coerceIn(5_000, 30_000)
            readTimeout = timeoutMs.coerceIn(10_000, 60_000)
            useCaches = false
            doInput = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                    writer.write(body)
                    writer.flush()
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val responseText = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            HttpExchangeResponse(statusCode = code, body = responseText)
        } finally {
            conn.disconnect()
        }
    }
}

class AiProviderGateway(
    private val transport: AiHttpTransport = UrlConnectionAiHttpTransport()
) {

    suspend fun fetchModels(
        provider: AiProviderType,
        apiKey: String,
        compatibleBaseUrl: String
    ): AiModelFetchResult {
        val trimmedKey = apiKey.trim()
        if (provider.requiresApiKey && trimmedKey.isBlank()) {
            throw MissingAiConfigurationException("${provider.displayName} için geçerli bir API anahtarı girmelisin.")
        }

        if (provider.supportsCustomBaseUrl) {
            val normalizedUrl = AiEndpointMiddleware.normalizeCompatibleBaseUrl(compatibleBaseUrl)
            AiEndpointMiddleware.validateUrlSecurity(normalizedUrl)?.let {
                throw MissingAiConfigurationException(it)
            }
        }

        return when (provider) {
            AiProviderType.GEMINI -> fetchGeminiModels(trimmedKey)
            AiProviderType.OPENAI -> fetchOpenAiModels(trimmedKey)
            AiProviderType.ANTHROPIC -> fetchAnthropicModels(trimmedKey)
            AiProviderType.OPENAI_COMPATIBLE -> fetchCompatibleModels(trimmedKey, compatibleBaseUrl)
        }
    }

    private suspend fun fetchGeminiModels(apiKey: String): AiModelFetchResult {
        val collected = mutableListOf<AiModelOption>()
        var pageToken: String? = null
        var page = 0
        do {
            val url = AiEndpointMiddleware.buildModelsUrl(AiProviderType.GEMINI, "", pageToken)
            val resp = transport.execute(
                url = url,
                method = "GET",
                headers = mapOf("x-goog-api-key" to apiKey),
                body = null,
                timeoutMs = 15_000
            )
            ensureSuccess(resp, AiProviderType.GEMINI)
            val root = JSONObject(resp.body)
            val arr = root.optJSONArray("models") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val rawName = obj.optString("name", "").trim()
                val id = rawName.removePrefix("models/").trim()
                if (id.isBlank()) continue
                val methods = obj.optJSONArray("supportedGenerationMethods")?.let { mArr ->
                    (0 until mArr.length()).map { mArr.optString(it) }
                }.orEmpty()
                if ("generateContent" !in methods) continue
                val displayName = obj.optString("displayName", id).ifBlank { id }
                val description = obj.optString("description", "").trim()
                if (!isSuitableGeminiChatModel(id, displayName, description)) continue
                val isDeprecated = isDeprecatedModelHint(id, description)
                val version = obj.optString("version", "").trim()
                val subtitle = buildString {
                    if (isDeprecated) append("Eski / Kullanımdan kalkabilir · ")
                    if (version.isNotBlank()) append("v$version · ")
                    append("generateContent")
                }
                collected.add(AiModelOption(id = id, displayName = displayName, subtitle = subtitle))
            }
            pageToken = root.optString("nextPageToken", "").takeIf { it.isNotBlank() }
            page++
        } while (pageToken != null && page < 5)

        val deduped = collected.distinctBy { it.id }
        val hasNewGenGemini = deduped.any {
            extractVersion(it.id.lowercase().removePrefix("gemini-")) >= 3.0
        }
        val generationFiltered = if (hasNewGenGemini) {
            deduped.filter { option ->
                val ver = extractVersion(option.id.lowercase().removePrefix("gemini-"))
                ver == 0.0 || ver >= 3.0
            }
        } else {
            deduped
        }
        val unique = generationFiltered
            .sortedWith(
                compareByDescending<AiModelOption> { geminiScore(it.id, it.subtitle) }
                    .thenBy { it.id }
            )
        val recommendedId = pickRecommendedGeminiModel(unique)
        val marked = unique.map { it.copy(isRecommended = it.id == recommendedId) }
        return AiModelFetchResult(
            models = marked,
            recommendedModelId = recommendedId,
            endpointSupportsListing = true,
            infoMessage = if (marked.isEmpty()) "Anahtar doğrulandı ancak uygun Gemini metin modeli bulunamadı." else null
        )
    }

    private suspend fun fetchOpenAiModels(apiKey: String): AiModelFetchResult {
        val url = AiEndpointMiddleware.buildModelsUrl(AiProviderType.OPENAI, "")
        val resp = transport.execute(
            url = url,
            method = "GET",
            headers = mapOf("Authorization" to "Bearer $apiKey"),
            body = null,
            timeoutMs = 15_000
        )
        ensureSuccess(resp, AiProviderType.OPENAI)
        val root = JSONObject(resp.body)
        val arr = root.optJSONArray("data") ?: JSONArray()
        val list = mutableListOf<AiModelOption>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            if (id.isBlank() || !isSuitableOpenAiChatModel(id)) continue
            val owner = obj.optString("owned_by", "").trim()
            list.add(
                AiModelOption(
                    id = id,
                    displayName = id,
                    subtitle = if (owner.isNotBlank()) owner else "OpenAI Chat"
                )
            )
        }
        val unique = list.distinctBy { it.id }
            .sortedWith(compareByDescending<AiModelOption> { openAiScore(it.id) }.thenBy { it.id })
        val recommendedId = pickRecommendedOpenAiModel(unique)
        val marked = unique.map { it.copy(isRecommended = it.id == recommendedId) }
        return AiModelFetchResult(
            models = marked,
            recommendedModelId = recommendedId,
            endpointSupportsListing = true,
            infoMessage = if (marked.isEmpty()) "Anahtar doğrulandı ancak sohbet modeli bulunamadı." else null
        )
    }

    private suspend fun fetchAnthropicModels(apiKey: String): AiModelFetchResult {
        val url = AiEndpointMiddleware.buildModelsUrl(AiProviderType.ANTHROPIC, "")
        val resp = transport.execute(
            url = url,
            method = "GET",
            headers = mapOf(
                "x-api-key" to apiKey,
                "anthropic-version" to ANTHROPIC_VERSION
            ),
            body = null,
            timeoutMs = 15_000
        )
        ensureSuccess(resp, AiProviderType.ANTHROPIC)
        val root = JSONObject(resp.body)
        val arr = root.optJSONArray("data") ?: JSONArray()
        val list = mutableListOf<AiModelOption>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            if (id.isBlank()) continue
            val display = obj.optString("display_name", id).ifBlank { id }
            list.add(
                AiModelOption(
                    id = id,
                    displayName = display,
                    subtitle = id
                )
            )
        }
        val unique = list.distinctBy { it.id }
            .sortedWith(compareByDescending<AiModelOption> { anthropicScore(it.id) }.thenByDescending { it.id })
        val recommendedId = pickRecommendedAnthropicModel(unique)
        val marked = unique.map { it.copy(isRecommended = it.id == recommendedId) }
        return AiModelFetchResult(
            models = marked,
            recommendedModelId = recommendedId,
            endpointSupportsListing = true,
            infoMessage = if (marked.isEmpty()) "Hesapta listelenen Claude modeli bulunamadı." else null
        )
    }

    private suspend fun fetchCompatibleModels(apiKey: String, compatibleBaseUrl: String): AiModelFetchResult {
        val url = AiEndpointMiddleware.buildModelsUrl(AiProviderType.OPENAI_COMPATIBLE, compatibleBaseUrl)
        val headers = buildMap {
            if (apiKey.isNotBlank()) put("Authorization", "Bearer $apiKey")
        }
        val resp = transport.execute(
            url = url,
            method = "GET",
            headers = headers,
            body = null,
            timeoutMs = 15_000
        )
        if (resp.statusCode == 404 || resp.statusCode == 405 || resp.statusCode == 501) {
            return AiModelFetchResult(
                models = emptyList(),
                recommendedModelId = null,
                endpointSupportsListing = false,
                infoMessage = "Bu sunucu /models listesini desteklemiyor (${resp.statusCode}). Aşağıya model ID'sini elle yazabilirsin."
            )
        }
        ensureSuccess(resp, AiProviderType.OPENAI_COMPATIBLE)

        val parsedJson = runCatching { JSONObject(resp.body) }.getOrNull()
        val dataArr = parsedJson?.optJSONArray("data")
            ?: parsedJson?.optJSONArray("models")
            ?: JSONArray()
        val list = mutableListOf<AiModelOption>()
        for (i in 0 until dataArr.length()) {
            val obj = dataArr.optJSONObject(i) ?: continue
            val id = obj.optString("id", obj.optString("name", "")).trim()
            if (id.isBlank()) continue
            val name = obj.optString("name", id).ifBlank { id }
            val description = obj.optString("description", "").trim()
            val arch = obj.optJSONObject("architecture")
            val inputModalities = arch?.optJSONArray("input_modalities")?.let { mArr ->
                (0 until mArr.length()).map { mArr.optString(it).trim().lowercase() }
            }.orEmpty()
            val outputModalities = arch?.optJSONArray("output_modalities")?.let { mArr ->
                (0 until mArr.length()).map { mArr.optString(it).trim().lowercase() }
            }.orEmpty()
            val modality = arch?.optString("modality", "").orEmpty().trim().lowercase()
            if (!isSuitableCompatibleModel(id, name, description, outputModalities, modality)) continue
            val supportsVision: Boolean? = when {
                "image" in inputModalities -> true
                "->" in modality && "image" in modality.substringBefore("->") -> true
                inputModalities.isNotEmpty() -> false
                "->" in modality -> false
                else -> null
            }
            val ownedBy = obj.optString("owned_by", "").trim()
            list.add(
                AiModelOption(
                    id = id,
                    displayName = name,
                    subtitle = if (ownedBy.isNotBlank() && ownedBy != name) ownedBy else id,
                    supportsVision = supportsVision
                )
            )
        }
        if (list.isEmpty()) {
            return AiModelFetchResult(
                models = emptyList(),
                recommendedModelId = null,
                endpointSupportsListing = false,
                infoMessage = "Sunucu model listesi döndürmedi; aşağıya model ID'sini elle yazabilirsin."
            )
        }
        val unique = list.distinctBy { it.id }
            .sortedWith(compareByDescending<AiModelOption> { compatibleScore(it.id) }.thenBy { it.id })
        val recommendedId = pickRecommendedCompatibleModel(unique)
        val marked = unique.map { it.copy(isRecommended = it.id == recommendedId) }
        return AiModelFetchResult(
            models = marked,
            recommendedModelId = recommendedId,
            endpointSupportsListing = true
        )
    }

    suspend fun generateStructuredJson(
        provider: AiProviderType,
        apiKey: String,
        compatibleBaseUrl: String,
        modelId: String,
        systemInstruction: String,
        userPrompt: String,
        schemaSpec: AiSchemaSpec,
        timeoutMs: Int,
        requiresVision: Boolean = false
    ): AiCompletionResult {
        val cleanModel = modelId.trim()
        if (provider.requiresApiKey && apiKey.isBlank()) {
            throw MissingAiConfigurationException("${provider.displayName} için API anahtarı tanımlı değil.")
        }
        if (cleanModel.isBlank()) {
            throw MissingAiConfigurationException("${provider.displayName} için henüz bir model seçilmedi.")
        }
        if (provider.supportsCustomBaseUrl) {
            val normalizedUrl = AiEndpointMiddleware.normalizeCompatibleBaseUrl(compatibleBaseUrl)
            AiEndpointMiddleware.validateUrlSecurity(normalizedUrl)?.let {
                throw MissingAiConfigurationException(it)
            }
        }

        val firstAttempt = executeCompletionSinglePass(
            provider = provider,
            apiKey = apiKey.trim(),
            compatibleBaseUrl = compatibleBaseUrl,
            modelId = cleanModel,
            systemInstruction = systemInstruction,
            userPrompt = userPrompt,
            schemaSpec = schemaSpec,
            timeoutMs = timeoutMs
        )

        val validated = runCatching {
            StructuredOutputMiddleware.extractAndValidateJson(
                rawText = firstAttempt.rawJsonText,
                requiredNonBlankKeys = schemaSpec.requiredNonBlankKeys
            )
        }
        if (validated.isSuccess) {
            return firstAttempt.copy(rawJsonText = validated.getOrThrow().toString())
        }

        // Silent single-turn JSON repair middleware pass for malformed or incomplete JSON
        val repairPrompt = """
            $userPrompt

            ÖNCEKİ YANITIN GEÇERLİ VEYA EKSİKSİZ JSON DEĞİLDİ (${validated.exceptionOrNull()?.message}).
            Önceki bozuk çıktı özeti:
            ${firstAttempt.rawJsonText.take(1200)}

            Lütfen HİÇBİR ek açıklama veya markdown ``` eklemeden YALNIZCA şu sözleşmeye tam uyan tek bir geçerli JSON nesnesi döndür:
            ${schemaSpec.toPromptGuide()}
        """.trimIndent()

        val repaired = executeCompletionSinglePass(
            provider = provider,
            apiKey = apiKey.trim(),
            compatibleBaseUrl = compatibleBaseUrl,
            modelId = cleanModel,
            systemInstruction = systemInstruction,
            userPrompt = repairPrompt,
            schemaSpec = schemaSpec,
            timeoutMs = timeoutMs
        )

        val repairedJson = StructuredOutputMiddleware.extractAndValidateJson(
            rawText = repaired.rawJsonText,
            requiredNonBlankKeys = schemaSpec.requiredNonBlankKeys
        )
        return repaired.copy(rawJsonText = repairedJson.toString())
    }

    private suspend fun executeCompletionSinglePass(
        provider: AiProviderType,
        apiKey: String,
        compatibleBaseUrl: String,
        modelId: String,
        systemInstruction: String,
        userPrompt: String,
        schemaSpec: AiSchemaSpec,
        timeoutMs: Int
    ): AiCompletionResult = when (provider) {
        AiProviderType.GEMINI -> callGemini(apiKey, modelId, systemInstruction, userPrompt, schemaSpec, timeoutMs)
        AiProviderType.OPENAI -> callOpenAi(apiKey, modelId, systemInstruction, userPrompt, schemaSpec, timeoutMs)
        AiProviderType.ANTHROPIC -> callAnthropic(apiKey, modelId, systemInstruction, userPrompt, schemaSpec, timeoutMs)
        AiProviderType.OPENAI_COMPATIBLE -> callCompatible(apiKey, compatibleBaseUrl, modelId, systemInstruction, userPrompt, schemaSpec, timeoutMs)
    }

    private suspend fun callGemini(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        userPrompt: String,
        schemaSpec: AiSchemaSpec,
        timeoutMs: Int
    ): AiCompletionResult {
        val url = AiEndpointMiddleware.buildChatUrl(AiProviderType.GEMINI, "", modelId)
        val headers = mapOf("x-goog-api-key" to apiKey)

        fun buildPayload(includeSchema: Boolean): String {
            val genConfig = JSONObject()
                .put("responseMimeType", "application/json")
                .put("maxOutputTokens", schemaSpec.maxOutputTokens)
            if (includeSchema) {
                genConfig.put("responseSchema", schemaSpec.toGeminiSchema())
            }
            val promptText = if (includeSchema) {
                userPrompt
            } else {
                "$userPrompt\n\n${schemaSpec.toPromptGuide()}"
            }
            return JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                )
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", promptText)))
                    )
                )
                .put("generationConfig", genConfig)
                .toString()
        }

        var resp = transport.execute(url, "POST", headers, buildPayload(includeSchema = true), timeoutMs)
        if (resp.statusCode == 400 && (
                resp.body.contains("responseSchema", ignoreCase = true) ||
                    resp.body.contains("response_schema", ignoreCase = true) ||
                    resp.body.contains("json mode", ignoreCase = true)
                )
        ) {
            resp = transport.execute(url, "POST", headers, buildPayload(includeSchema = false), timeoutMs)
        }
        ensureSuccess(resp, AiProviderType.GEMINI)

        val root = parseResponseJson(resp.body, AiProviderType.GEMINI)
        val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
        val parts = candidate?.optJSONObject("content")?.optJSONArray("parts")
        val text = buildString {
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val p = parts.optJSONObject(i) ?: continue
                    if (p.optBoolean("thought", false)) continue
                    append(p.optString("text", ""))
                }
            }
        }
        if (text.isBlank()) {
            val finishReason = candidate?.optString("finishReason", "").orEmpty()
            throw AiParseException(
                if (finishReason.isNotBlank()) "Gemini boş yanıt döndürdü ($finishReason)."
                else "Gemini boş yanıt döndürdü."
            )
        }
        val usage = root.optJSONObject("usageMetadata")
        val promptTok = usage?.takeIf { it.has("promptTokenCount") }?.optInt("promptTokenCount")
        val outTok = usage?.takeIf { it.has("candidatesTokenCount") }?.optInt("candidatesTokenCount")
        val totalTok = usage?.takeIf { it.has("totalTokenCount") }?.optInt("totalTokenCount")
        val actualModel = root.optString("modelVersion", modelId).ifBlank { modelId }

        return AiCompletionResult(
            rawJsonText = text,
            provider = AiProviderType.GEMINI,
            requestedModel = modelId,
            reportedModel = actualModel,
            promptTokens = promptTok,
            outputTokens = outTok,
            totalTokens = totalTok
        )
    }

    private suspend fun callOpenAi(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        userPrompt: String,
        schemaSpec: AiSchemaSpec,
        timeoutMs: Int
    ): AiCompletionResult {
        val url = AiEndpointMiddleware.buildChatUrl(AiProviderType.OPENAI, "", modelId)
        val headers = mapOf("Authorization" to "Bearer $apiKey")

        fun buildBody(mode: String, useMaxCompletionTokens: Boolean): String {
            val sysText = if (mode == "json_schema") systemInstruction else "$systemInstruction\n\n${schemaSpec.toPromptGuide()}"
            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", sysText))
                .put(JSONObject().put("role", "user").put("content", userPrompt))
            val payload = JSONObject()
                .put("model", modelId)
                .put("messages", messages)
            if (useMaxCompletionTokens) {
                payload.put("max_completion_tokens", schemaSpec.maxOutputTokens)
            } else {
                payload.put("max_tokens", schemaSpec.maxOutputTokens)
            }
            when (mode) {
                "json_schema" -> payload.put(
                    "response_format",
                    JSONObject()
                        .put("type", "json_schema")
                        .put(
                            "json_schema",
                            JSONObject()
                                .put("name", schemaSpec.schemaName)
                                .put("strict", true)
                                .put("schema", schemaSpec.toStrictJsonSchema())
                        )
                )
                "json_object" -> payload.put("response_format", JSONObject().put("type", "json_object"))
            }
            return payload.toString()
        }

        var resp = transport.execute(url, "POST", headers, buildBody("json_schema", useMaxCompletionTokens = true), timeoutMs)
        if (resp.statusCode == 400) {
            val low = resp.body.lowercase()
            val isTokenCompatErr = "max_completion_tokens" in low
            val isFormatCompatErr = "json_schema" in low || "response_format" in low || "schema" in low
            if (isTokenCompatErr || isFormatCompatErr) {
                val useMaxComp = !isTokenCompatErr
                val nextMode = if (isFormatCompatErr) "json_object" else "json_schema"
                resp = transport.execute(url, "POST", headers, buildBody(nextMode, useMaxComp), timeoutMs)
                if (resp.statusCode == 400 && nextMode == "json_object" && "response_format" in resp.body.lowercase()) {
                    resp = transport.execute(url, "POST", headers, buildBody("none", useMaxComp), timeoutMs)
                }
            }
        }
        ensureSuccess(resp, AiProviderType.OPENAI)

        return parseOpenAiStyleCompletion(resp.body, AiProviderType.OPENAI, modelId)
    }

    private suspend fun callAnthropic(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        userPrompt: String,
        schemaSpec: AiSchemaSpec,
        timeoutMs: Int
    ): AiCompletionResult {
        val url = AiEndpointMiddleware.buildChatUrl(AiProviderType.ANTHROPIC, "", modelId)
        val headers = mapOf(
            "x-api-key" to apiKey,
            "anthropic-version" to ANTHROPIC_VERSION
        )
        val toolName = schemaSpec.schemaName
        val toolDef = JSONObject()
            .put("name", toolName)
            .put("description", schemaSpec.toolDescription)
            .put("input_schema", schemaSpec.toStrictJsonSchema())

        fun buildPayload(useTools: Boolean): String {
            val sysText = if (useTools) systemInstruction else "$systemInstruction\n\n${schemaSpec.toPromptGuide()}"
            val obj = JSONObject()
                .put("model", modelId)
                .put("max_tokens", schemaSpec.maxOutputTokens)
                .put("system", sysText)
                .put(
                    "messages",
                    JSONArray().put(
                        JSONObject().put("role", "user").put("content", userPrompt)
                    )
                )
            if (useTools) {
                obj.put("tools", JSONArray().put(toolDef))
                obj.put("tool_choice", JSONObject().put("type", "tool").put("name", toolName))
            }
            return obj.toString()
        }

        var resp = transport.execute(url, "POST", headers, buildPayload(useTools = true), timeoutMs)
        if (resp.statusCode == 400 && ("tool" in resp.body.lowercase() || "schema" in resp.body.lowercase())) {
            resp = transport.execute(url, "POST", headers, buildPayload(useTools = false), timeoutMs)
        }
        ensureSuccess(resp, AiProviderType.ANTHROPIC)

        val root = parseResponseJson(resp.body, AiProviderType.ANTHROPIC)
        val contentArr = root.optJSONArray("content") ?: JSONArray()
        var toolInputJson: String? = null
        val textBuffer = StringBuilder()

        for (i in 0 until contentArr.length()) {
            val block = contentArr.optJSONObject(i) ?: continue
            when (block.optString("type")) {
                "tool_use" -> {
                    val inputObj = block.optJSONObject("input")
                    if (inputObj != null) {
                        toolInputJson = inputObj.toString()
                        break
                    }
                }
                "text" -> textBuffer.append(block.optString("text", ""))
            }
        }
        val rawOutput = toolInputJson ?: textBuffer.toString()
        if (rawOutput.isBlank()) throw AiParseException("Claude boş yanıt döndürdü.")

        val usage = root.optJSONObject("usage")
        val inTok = usage?.takeIf { it.has("input_tokens") }?.optInt("input_tokens")
        val outTok = usage?.takeIf { it.has("output_tokens") }?.optInt("output_tokens")
        val totalTok = if (inTok != null || outTok != null) (inTok ?: 0) + (outTok ?: 0) else null
        val actualModel = root.optString("model", modelId).ifBlank { modelId }

        return AiCompletionResult(
            rawJsonText = rawOutput,
            provider = AiProviderType.ANTHROPIC,
            requestedModel = modelId,
            reportedModel = actualModel,
            promptTokens = inTok,
            outputTokens = outTok,
            totalTokens = totalTok
        )
    }

    private suspend fun callCompatible(
        apiKey: String,
        compatibleBaseUrl: String,
        modelId: String,
        systemInstruction: String,
        userPrompt: String,
        schemaSpec: AiSchemaSpec,
        timeoutMs: Int
    ): AiCompletionResult {
        val url = AiEndpointMiddleware.buildChatUrl(AiProviderType.OPENAI_COMPATIBLE, compatibleBaseUrl, modelId)
        val headers = buildMap {
            if (apiKey.isNotBlank()) put("Authorization", "Bearer $apiKey")
        }

        fun buildPayload(responseFormatMode: String): String {
            val fullSystem = "$systemInstruction\n\n${schemaSpec.toPromptGuide()}"
            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", fullSystem))
                .put(JSONObject().put("role", "user").put("content", userPrompt))
            val obj = JSONObject()
                .put("model", modelId)
                .put("messages", messages)
                .put("max_tokens", schemaSpec.maxOutputTokens)
            when (responseFormatMode) {
                "json_object" -> obj.put("response_format", JSONObject().put("type", "json_object"))
            }
            return obj.toString()
        }

        var resp = transport.execute(url, "POST", headers, buildPayload("json_object"), timeoutMs)
        if (resp.statusCode == 400 || resp.statusCode == 422) {
            val low = resp.body.lowercase()
            val isModelOrVisionError = "not found" in low ||
                "deprecated" in low ||
                "no longer available" in low ||
                "no longer supported" in low ||
                "retired" in low ||
                (("image" in low || "vision" in low || "multimodal" in low) &&
                    ("not support" in low || "unsupported" in low || "does not support" in low))
            if (!isModelOrVisionError) {
                resp = transport.execute(url, "POST", headers, buildPayload("none"), timeoutMs)
            }
        }
        ensureSuccess(resp, AiProviderType.OPENAI_COMPATIBLE)

        return parseOpenAiStyleCompletion(resp.body, AiProviderType.OPENAI_COMPATIBLE, modelId)
    }

    private fun parseOpenAiStyleCompletion(
        body: String,
        provider: AiProviderType,
        requestedModel: String
    ): AiCompletionResult {
        val root = parseResponseJson(body, provider)
        val choice = root.optJSONArray("choices")?.optJSONObject(0)
        val message = choice?.optJSONObject("message")
        val content = message?.optString("content", "").orEmpty()
        if (content.isBlank()) {
            throw AiParseException("${provider.displayName} boş yanıt döndürdü.")
        }
        val usage = root.optJSONObject("usage")
        val promptTok = usage?.takeIf { it.has("prompt_tokens") }?.optInt("prompt_tokens")
        val outTok = usage?.takeIf { it.has("completion_tokens") }?.optInt("completion_tokens")
        val totalTok = usage?.takeIf { it.has("total_tokens") }?.optInt("total_tokens")
        val actualModel = root.optString("model", requestedModel).ifBlank { requestedModel }
        return AiCompletionResult(
            rawJsonText = content,
            provider = provider,
            requestedModel = requestedModel,
            reportedModel = actualModel,
            promptTokens = promptTok,
            outputTokens = outTok,
            totalTokens = totalTok
        )
    }

    private fun parseResponseJson(body: String, provider: AiProviderType): JSONObject =
        try {
            JSONObject(body)
        } catch (e: Exception) {
            throw AiParseException("${provider.displayName} yanıtı geçerli JSON olarak ayrıştırılamadı.", e)
        }

    private fun ensureSuccess(resp: HttpExchangeResponse, provider: AiProviderType) {
        if (resp.statusCode in 200..299) return
        val apiMsg = extractErrorMessage(resp.body)
        val label = "${provider.displayName} HTTP ${resp.statusCode}"
        val detail = if (apiMsg.isNotBlank()) "$label: $apiMsg" else label
        throw AiHttpException(resp.statusCode, resp.body, detail)
    }

    private fun extractErrorMessage(body: String): String {
        if (body.isBlank()) return ""
        return runCatching {
            val root = JSONObject(body)
            val errObj = root.optJSONObject("error")
            errObj?.optString("message", "")?.takeIf { it.isNotBlank() }
                ?: root.optString("message", "").takeIf { it.isNotBlank() }
                ?: root.optString("detail", "")
        }.getOrDefault(body.take(200)).take(240)
    }

    companion object {
        private const val ANTHROPIC_VERSION = "2023-06-01"

        private val DEFAULT_FALLBACK_MODELS: Map<AiProviderType, List<String>> = mapOf(
            AiProviderType.GEMINI to listOf("gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-hydrogen"),
            AiProviderType.OPENAI to listOf("gpt-4.1-mini", "gpt-4o-mini", "gpt-4.1"),
            AiProviderType.ANTHROPIC to listOf("claude-sonnet-4-5", "claude-sonnet-4-20250514", "claude-3-7-sonnet-latest"),
            AiProviderType.OPENAI_COMPATIBLE to emptyList()
        )

        fun defaultFallbackModelsFor(provider: AiProviderType): List<String> =
            DEFAULT_FALLBACK_MODELS[provider].orEmpty()

        private val GEMINI_EXCLUDED_FRAGMENTS = listOf(
            "embedding", "embed", "aqa", "imagen", "image", "banana", "veo",
            "tts", "speech", "audio", "music", "lyria", "robotics",
            "computer-use", "native-audio", "live", "bisect", "learnlm",
            "deep-research", "medlm", "moderation", "video"
        )
        private val NON_TEXT_META_FRAGMENTS = listOf(
            "nano banana", "image generation", "image editing", "generate images",
            "text-to-image", "video generation", "music generation",
            "audio generation", "speech generation", "text-to-speech"
        )
        private val DEPRECATED_DESC_FRAGMENTS = listOf(
            "deprecated", "no longer available", "shut down", "shutdown", "retired"
        )
        private val KNOWN_DEPRECATED_GEMINI_IDS = setOf(
            "gemini-2.5-flash",
            "gemini-2.0-flash",
            "gemini-1.5-flash",
            "gemini-1.5-pro"
        )
        private val OPENAI_EXCLUDED_FRAGMENTS = listOf(
            "whisper", "tts", "dall-e", "embedding", "moderation", "babbage",
            "davinci", "realtime", "audio", "transcribe", "sora", "image",
            "banana", "video", "search", "instruct", "codex"
        )
        private val COMPATIBLE_EXCLUDED_FRAGMENTS = listOf(
            "whisper", "tts", "dall-e", "embedding", "embed", "moderation",
            "rerank", "image", "imagen", "banana", "veo", "flux",
            "stable-diffusion", "sdxl", "midjourney", "ideogram", "recraft",
            "sora", "kling", "runway", "pika", "video", "music", "suno",
            "udio", "transcribe", "speech", "audio"
        )
        private val VERSION_REGEX = Regex("""(\d+)(?:[.\-](\d+))?""")

        fun isSuitableGeminiChatModel(
            modelId: String,
            displayName: String = "",
            description: String = ""
        ): Boolean {
            val lowId = modelId.lowercase()
            if (!lowId.startsWith("gemini")) return false
            if (GEMINI_EXCLUDED_FRAGMENTS.any { it in lowId }) return false
            val meta = "${displayName.lowercase()} ${description.lowercase()}"
            if (NON_TEXT_META_FRAGMENTS.any { it in meta }) return false
            if ("banana" in meta) return false
            return true
        }

        fun isSuitableOpenAiChatModel(modelId: String): Boolean {
            val low = modelId.lowercase()
            val isChatPrefix = low.startsWith("gpt-") ||
                low.startsWith("o1") ||
                low.startsWith("o3") ||
                low.startsWith("o4") ||
                low.startsWith("o5") ||
                low.startsWith("chatgpt-")
            if (!isChatPrefix) return false
            return OPENAI_EXCLUDED_FRAGMENTS.none { it in low }
        }

        fun isSuitableCompatibleModel(
            modelId: String,
            displayName: String = "",
            description: String = "",
            outputModalities: List<String> = emptyList(),
            modality: String = ""
        ): Boolean {
            if (outputModalities.any { it.trim().lowercase() == "image" }) return false
            val lowModality = modality.trim().lowercase()
            if ("->image" in lowModality) return false
            val lowId = modelId.lowercase()
            if (COMPATIBLE_EXCLUDED_FRAGMENTS.any { it in lowId }) return false
            val meta = "${displayName.lowercase()} ${description.lowercase()}"
            if (NON_TEXT_META_FRAGMENTS.any { it in meta }) return false
            if ("banana" in meta) return false
            return true
        }

        private fun isDeprecatedModelHint(modelId: String, description: String): Boolean {
            val lowId = modelId.lowercase()
            if (lowId in KNOWN_DEPRECATED_GEMINI_IDS) return true
            val lowDesc = description.lowercase()
            return DEPRECATED_DESC_FRAGMENTS.any { it in lowDesc }
        }

        private fun extractVersion(id: String): Double {
            val match = VERSION_REGEX.find(id) ?: return 0.0
            val major = match.groupValues[1].toIntOrNull() ?: return 0.0
            val minorStr = match.groupValues.getOrNull(2).orEmpty()
            // Ignore date-like suffixes such as 2025 or 0514
            if (minorStr.length >= 3) return major.toDouble()
            val minor = minorStr.toIntOrNull() ?: 0
            return major + (minor / 10.0)
        }

        private fun geminiScore(id: String, subtitle: String = ""): Int {
            val low = id.lowercase()
            val version = extractVersion(low.removePrefix("gemini-"))
            var score = (version * 30).toInt()
            score += when {
                "flash-lite" in low -> 24
                "flash" in low -> 30
                "pro" in low -> 18
                else -> 5
            }
            if ("preview" in low) score -= 12
            if ("exp" in low) score -= 20
            if (Regex("""-\d{3}$""").containsMatchIn(low) || Regex("""-\d{2}-\d{4}$""").containsMatchIn(low)) {
                score -= 6
            }
            if (low in KNOWN_DEPRECATED_GEMINI_IDS || "kullanımdan" in subtitle.lowercase()) {
                score -= 120
            }
            return score
        }

        private fun openAiScore(id: String): Int {
            val low = id.lowercase()
            val isSnapshot = Regex("""-\d{4}-\d{2}-\d{2}$""").containsMatchIn(low)
            val version = when {
                low.startsWith("gpt-") -> extractVersion(low.removePrefix("gpt-"))
                low.startsWith("o") -> extractVersion(low.drop(1))
                else -> 0.0
            }
            var score = (version * 20).toInt()
            score += when {
                low.startsWith("gpt-") && "mini" in low -> 26
                low.startsWith("gpt-") && "nano" in low -> 12
                low.startsWith("gpt-") -> 20
                low.startsWith("o") && "mini" in low -> 14
                low.startsWith("o") -> 10
                else -> 0
            }
            if (low.startsWith("chatgpt-")) score -= 10
            if (isSnapshot) score -= 8
            if ("preview" in low) score -= 10
            return score
        }

        private fun anthropicScore(id: String): Int {
            val low = id.lowercase()
            val ver = extractVersion(low.removePrefix("claude-"))
            var score = (ver * 20).toInt()
            score += when {
                "sonnet" in low -> 30
                "haiku" in low -> 20
                "opus" in low -> 15
                else -> 0
            }
            return score
        }

        private fun compatibleScore(id: String): Int {
            val low = id.lowercase()
            return when {
                "gemini" in low && "flash" in low && low.substringAfter("gemini-").let(::extractVersion) >= 3.0 -> 100
                "gemini-2.5-flash-lite" in low -> 92
                "gpt-5" in low && "mini" in low -> 95
                "gpt-4.1-mini" in low || "gpt-4o-mini" in low -> 88
                "claude-sonnet" in low -> 86
                "llama-4" in low || "llama-3.3" in low || "qwen3" in low || "qwen2.5" in low -> 76
                "deepseek" in low -> 72
                "gemini-2.5-flash" in low -> 55
                else -> 40
            }
        }

        private fun pickRecommendedGeminiModel(models: List<AiModelOption>): String? =
            models.firstOrNull { "kullanımdan" !in it.subtitle.lowercase() }?.id
                ?: models.firstOrNull()?.id

        private fun pickRecommendedOpenAiModel(models: List<AiModelOption>): String? =
            models.firstOrNull()?.id

        private fun pickRecommendedAnthropicModel(models: List<AiModelOption>): String? =
            models.firstOrNull()?.id

        private fun pickRecommendedCompatibleModel(models: List<AiModelOption>): String? =
            models.firstOrNull()?.id
    }
}
