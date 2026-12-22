package com.example.data.ai

import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder

object AiEndpointMiddleware {

    private val LOCAL_CLEARTEXT_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2")

    fun normalizeCompatibleBaseUrl(rawUrl: String): String {
        var url = rawUrl.trim()
        if (url.isBlank()) return AiProviderType.OPENAI_COMPATIBLE.defaultBaseUrl
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            val lower = url.lowercase()
            val isLocal = lower.startsWith("localhost") || lower.startsWith("127.0.0.1") || lower.startsWith("10.0.2.2")
            url = if (isLocal) "http://$url" else "https://$url"
        }
        url = url.trimEnd('/')
        if (url.endsWith("/chat/completions", ignoreCase = true)) {
            url = url.dropLast("/chat/completions".length).trimEnd('/')
        } else if (url.endsWith("/models", ignoreCase = true)) {
            url = url.dropLast("/models".length).trimEnd('/')
        }
        val parsed = runCatching { URI(url) }.getOrNull()
        val path = parsed?.path.orEmpty().trimEnd('/')
        val hasKnownVersion = path.endsWith("/v1", ignoreCase = true) ||
            path.endsWith("/v2", ignoreCase = true) ||
            path.endsWith("/v3", ignoreCase = true) ||
            path.endsWith("/v1beta", ignoreCase = true) ||
            path.endsWith("/v1beta/openai", ignoreCase = true) ||
            path.contains("/v1/", ignoreCase = true)
        if (!hasKnownVersion && (path.isEmpty() || path.equals("/api", ignoreCase = true) || path.equals("/openai", ignoreCase = true))) {
            url = "$url/v1"
        }
        return url
    }

    fun validateUrlSecurity(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull()
            ?: return "Geçerli bir sunucu adresi (URL) girin."
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return "Sunucu adresinde geçerli bir alan adı veya IP bulunamadı."
        if (scheme != "https" && scheme != "http") {
            return "Yalnızca https:// veya yerel http:// adresleri desteklenir."
        }
        if (scheme == "http" && host !in LOCAL_CLEARTEXT_HOSTS) {
            return "Güvenlik gereği harici sunucularda https:// kullanılmalıdır (şifresiz http:// yalnızca localhost, 127.0.0.1 ve 10.0.2.2 için açıktır)."
        }
        return null
    }

    fun buildModelsUrl(
        provider: AiProviderType,
        compatibleBaseUrl: String,
        pageToken: String? = null
    ): String = when (provider) {
        AiProviderType.GEMINI -> {
            val base = "${provider.defaultBaseUrl}/v1beta/models?pageSize=100"
            if (pageToken.isNullOrBlank()) base
            else "$base&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}"
        }
        AiProviderType.OPENAI -> "${provider.defaultBaseUrl}/models"
        AiProviderType.ANTHROPIC -> "${provider.defaultBaseUrl}/v1/models?limit=100"
        AiProviderType.OPENAI_COMPATIBLE -> "${normalizeCompatibleBaseUrl(compatibleBaseUrl)}/models"
    }

    fun buildChatUrl(
        provider: AiProviderType,
        compatibleBaseUrl: String,
        modelId: String
    ): String = when (provider) {
        AiProviderType.GEMINI -> {
            val cleanModel = modelId.trim().removePrefix("models/")
            val encodedModel = URLEncoder.encode(cleanModel, "UTF-8").replace("+", "%20")
            "${provider.defaultBaseUrl}/v1beta/models/$encodedModel:generateContent"
        }
        AiProviderType.OPENAI -> "${provider.defaultBaseUrl}/chat/completions"
        AiProviderType.ANTHROPIC -> "${provider.defaultBaseUrl}/v1/messages"
        AiProviderType.OPENAI_COMPATIBLE -> "${normalizeCompatibleBaseUrl(compatibleBaseUrl)}/chat/completions"
    }
}

object StructuredOutputMiddleware {

    private val THINK_TAG_REGEX = Regex("<think>[\\s\\S]*?</think>", RegexOption.IGNORE_CASE)
    private val FENCE_START_REGEX = Regex("^```(?:json)?\\s*", RegexOption.IGNORE_CASE)
    private val FENCE_END_REGEX = Regex("\\s*```$")

    fun extractAndValidateJson(
        rawText: String,
        requiredNonBlankKeys: List<String> = emptyList()
    ): JSONObject {
        val stripped = stripReasoningAndFences(rawText)
        val obj = runCatching { JSONObject(stripped) }.getOrNull()
            ?: extractBalancedJsonObject(stripped)
            ?: throw IllegalStateException("Yapay zekâ geçerli bir JSON nesnesi döndürmedi.")

        for (key in requiredNonBlankKeys) {
            val value = obj.optString(key, "").trim()
            if (value.isBlank()) {
                throw IllegalStateException("Yapay zekâ yanıtında zorunlu '$key' alanı boş geldi.")
            }
        }
        return obj
    }

    fun stripReasoningAndFences(rawText: String): String {
        var text = rawText.trim()
        text = THINK_TAG_REGEX.replace(text, "").trim()
        if (text.startsWith("```")) {
            text = FENCE_START_REGEX.replace(text, "")
            text = FENCE_END_REGEX.replace(text, "").trim()
        }
        return text
    }

    private fun extractBalancedJsonObject(text: String): JSONObject? {
        var startIdx = text.indexOf('{')
        while (startIdx >= 0) {
            var depth = 0
            var inString = false
            var escaped = false
            for (i in startIdx until text.length) {
                val c = text[i]
                if (escaped) {
                    escaped = false
                    continue
                }
                if (c == '\\' && inString) {
                    escaped = true
                    continue
                }
                if (c == '"') {
                    inString = !inString
                    continue
                }
                if (!inString) {
                    if (c == '{') depth++
                    else if (c == '}') {
                        depth--
                        if (depth == 0) {
                            val candidate = text.substring(startIdx, i + 1)
                            val parsed = runCatching { JSONObject(candidate) }.getOrNull()
                            if (parsed != null) return parsed
                            break
                        }
                    }
                }
            }
            startIdx = text.indexOf('{', startIdx + 1)
        }
        return null
    }
}
