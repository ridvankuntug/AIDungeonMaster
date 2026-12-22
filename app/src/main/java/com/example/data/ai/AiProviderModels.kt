package com.example.data.ai

enum class AiProviderType(
    val displayName: String,
    val shortLabel: String,
    val defaultBaseUrl: String,
    val requiresApiKey: Boolean,
    val supportsCustomBaseUrl: Boolean,
    val keyPlaceholder: String,
    val keyHelpHint: String
) {
    GEMINI(
        displayName = "Google Gemini",
        shortLabel = "Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        requiresApiKey = true,
        supportsCustomBaseUrl = false,
        keyPlaceholder = "AIza...",
        keyHelpHint = "Google AI Studio (aistudio.google.com) üzerinden kendi API anahtarını alıp kullanabilirsin."
    ),
    OPENAI(
        displayName = "OpenAI",
        shortLabel = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        requiresApiKey = true,
        supportsCustomBaseUrl = false,
        keyPlaceholder = "sk-...",
        keyHelpHint = "platform.openai.com hesabından oluşturduğun API anahtarını gir."
    ),
    ANTHROPIC(
        displayName = "Anthropic Claude",
        shortLabel = "Claude",
        defaultBaseUrl = "https://api.anthropic.com",
        requiresApiKey = true,
        supportsCustomBaseUrl = false,
        keyPlaceholder = "sk-ant-...",
        keyHelpHint = "console.anthropic.com üzerinden aldığın Claude API anahtarını gir."
    ),
    OPENAI_COMPATIBLE(
        displayName = "OpenAI-Uyumlu",
        shortLabel = "Uyumlu",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        requiresApiKey = false,
        supportsCustomBaseUrl = true,
        keyPlaceholder = "sk-or-... (Ollama için boş kalabilir)",
        keyHelpHint = "OpenRouter, Groq, Together, LM Studio veya Ollama (/v1) uç noktalarıyla çalışır."
    );

    companion object {
        fun fromName(name: String?): AiProviderType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GEMINI
    }
}

data class AiModelOption(
    val id: String,
    val displayName: String,
    val subtitle: String = "",
    val isRecommended: Boolean = false
)

data class AiProviderConfigState(
    val activeProvider: AiProviderType = AiProviderType.GEMINI,
    val compatibleBaseUrl: String = AiProviderType.OPENAI_COMPATIBLE.defaultBaseUrl,
    val selectedModelByProvider: Map<AiProviderType, String> = emptyMap(),
    val fetchedModelsByProvider: Map<AiProviderType, List<AiModelOption>> = emptyMap(),
    val configuredKeyMaskByProvider: Map<AiProviderType, String> = emptyMap(),
    val lastTestedStatusByProvider: Map<AiProviderType, String> = emptyMap(),
    val fallbackEnabled: Boolean = false,
    val fallbackProvider: AiProviderType? = null,
    val fallbackModelId: String = ""
) {
    fun selectedModelFor(provider: AiProviderType = activeProvider): String =
        selectedModelByProvider[provider].orEmpty().trim()

    fun fetchedModelsFor(provider: AiProviderType = activeProvider): List<AiModelOption> =
        fetchedModelsByProvider[provider].orEmpty()

    fun hasApiKeyFor(provider: AiProviderType = activeProvider): Boolean =
        !configuredKeyMaskByProvider[provider].isNullOrBlank()

    fun keyMaskFor(provider: AiProviderType = activeProvider): String =
        configuredKeyMaskByProvider[provider].orEmpty()

    fun isProviderReady(provider: AiProviderType = activeProvider): Boolean {
        val hasModel = selectedModelFor(provider).isNotBlank()
        val hasKey = !provider.requiresApiKey || hasApiKeyFor(provider)
        val hasUrl = !provider.supportsCustomBaseUrl || compatibleBaseUrl.trim().isNotBlank()
        return hasModel && hasKey && hasUrl
    }

    fun effectiveFallbackProvider(): AiProviderType = fallbackProvider ?: activeProvider

    fun isSameAsPrimary(provider: AiProviderType, modelId: String): Boolean =
        provider == activeProvider && modelId.trim().equals(selectedModelFor(activeProvider), ignoreCase = true)

    fun isFallbackReady(): Boolean {
        if (!fallbackEnabled) return false
        val targetProvider = effectiveFallbackProvider()
        val targetModel = fallbackModelId.trim()
        if (targetModel.isBlank()) return false
        if (targetProvider.requiresApiKey && !hasApiKeyFor(targetProvider)) return false
        if (targetProvider.supportsCustomBaseUrl && compatibleBaseUrl.trim().isBlank()) return false
        return !isSameAsPrimary(targetProvider, targetModel)
    }

    fun activeStatusSummary(): String {
        val model = selectedModelFor(activeProvider)
        return when {
            activeProvider.requiresApiKey && !hasApiKeyFor(activeProvider) ->
                "${activeProvider.shortLabel} · API anahtarı gerekli"
            model.isBlank() ->
                "${activeProvider.shortLabel} · Model seçilmedi"
            else ->
                "${activeProvider.shortLabel} · $model"
        }
    }

    fun fallbackStatusSummary(): String {
        if (!fallbackEnabled) return "Kapalı"
        val targetProvider = effectiveFallbackProvider()
        val targetModel = fallbackModelId.trim()
        return when {
            targetProvider.requiresApiKey && !hasApiKeyFor(targetProvider) ->
                "${targetProvider.shortLabel} · Anahtar gerekli"
            targetModel.isBlank() ->
                "${targetProvider.shortLabel} · Model seçilmedi"
            isSameAsPrimary(targetProvider, targetModel) ->
                "Ana modelle aynı (farklı seçin)"
            else ->
                "${targetProvider.shortLabel} · $targetModel"
        }
    }
}

data class AiModelFetchResult(
    val models: List<AiModelOption>,
    val recommendedModelId: String?,
    val endpointSupportsListing: Boolean = true,
    val infoMessage: String? = null
)

data class AiCompletionResult(
    val rawJsonText: String,
    val provider: AiProviderType,
    val requestedModel: String,
    val actualModelUsed: String,
    val promptTokens: Int?,
    val outputTokens: Int?,
    val totalTokens: Int?,
    val usedFallback: Boolean = false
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

class MissingAiConfigurationException(message: String) : IllegalStateException(message)

class AiHttpException(
    val statusCode: Int,
    val responseBody: String,
    message: String
) : RuntimeException(message)
