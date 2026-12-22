package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiEndpointMiddleware
import com.example.data.ai.AiProviderConfigState
import com.example.data.ai.AiProviderType
import com.example.data.ai.AiUsageSnapshot
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.ExperienceEmerald
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.VitalityCrimson
import com.example.ui.viewmodel.ModelFetchUiState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val COMPATIBLE_PRESETS = listOf(
    "OpenRouter" to "https://openrouter.ai/api/v1",
    "Groq" to "https://api.groq.com/openai/v1",
    "Ollama (Emülatör)" to "http://10.0.2.2:11434/v1",
    "Ollama (Yerel)" to "http://localhost:11434/v1"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiQuotaSheet(
    usage: AiUsageSnapshot,
    providerConfig: AiProviderConfigState = AiProviderConfigState(),
    modelFetchState: ModelFetchUiState = ModelFetchUiState.Idle,
    readStoredApiKey: (AiProviderType) -> String = { "" },
    onSelectProvider: (AiProviderType) -> Unit = {},
    onUpdateCompatibleBaseUrl: (String) -> Unit = {},
    onSaveApiKey: (AiProviderType, String) -> Unit = { _, _ -> },
    onClearApiKey: (AiProviderType) -> Unit = {},
    onSelectModel: (AiProviderType, String) -> Unit = { _, _ -> },
    onSetFallbackEnabled: (Boolean) -> Unit = {},
    onSetFallbackProvider: (AiProviderType) -> Unit = {},
    onSetFallbackModel: (String) -> Unit = {},
    onTestAndFetchModels: (AiProviderType, String, String) -> Unit = { _, _, _ -> },
    onRefresh: () -> Unit,
    onResetStats: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showResetConfirm by remember { mutableStateOf(false) }

    val activeProvider = providerConfig.activeProvider
    var apiKeyDraft by remember(activeProvider) { mutableStateOf(readStoredApiKey(activeProvider)) }
    var baseUrlDraft by remember(providerConfig.compatibleBaseUrl) { mutableStateOf(providerConfig.compatibleBaseUrl) }
    var showKeyText by remember(activeProvider) { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var modelSearchQuery by remember(activeProvider) { mutableStateOf("") }
    var showManualModelInput by remember(activeProvider) { mutableStateOf(false) }
    var manualModelDraft by remember(activeProvider, providerConfig.selectedModelFor(activeProvider)) {
        mutableStateOf(providerConfig.selectedModelFor(activeProvider))
    }

    val fetchedModels = providerConfig.fetchedModelsFor(activeProvider)
    val selectedModel = providerConfig.selectedModelFor(activeProvider)

    val fallbackProvider = providerConfig.effectiveFallbackProvider()
    val fallbackFetchedModels = providerConfig.fetchedModelsFor(fallbackProvider)
    val fallbackModel = providerConfig.fallbackModelId
    var fallbackMenuExpanded by remember { mutableStateOf(false) }
    var showFallbackManualInput by remember(fallbackProvider) { mutableStateOf(false) }
    var fallbackManualDraft by remember(fallbackProvider, fallbackModel) { mutableStateOf(fallbackModel) }

    LaunchedEffect(activeProvider, fetchedModels.size) {
        if (fetchedModels.isEmpty() && activeProvider == AiProviderType.OPENAI_COMPATIBLE) {
            showManualModelInput = true
        }
    }

    val filteredModels = remember(fetchedModels, modelSearchQuery) {
        val q = modelSearchQuery.trim().lowercase()
        if (q.isBlank()) fetchedModels
        else fetchedModels.filter {
            it.id.lowercase().contains(q) || it.displayName.lowercase().contains(q)
        }
    }

    val nf = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("tr-TR")) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("tr-TR")) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text("AI Sağlayıcı, Model & Kota", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Kendi API anahtarın (BYOK), model seçimi ve kullanım takibi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_ai_quota_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "İstatistikleri yenile"
                    )
                }
            }

            // Provider selection chips
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "YAPAY ZEKÂ SAĞLAYICISI (BYOK)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AiProviderType.entries.forEach { provider ->
                            val isSelected = provider == activeProvider
                            val hasKey = providerConfig.hasApiKeyFor(provider)
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectProvider(provider) },
                                leadingIcon = if (hasKey) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = ExperienceEmerald,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(
                                        text = provider.displayName,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier.testTag("provider_chip_${provider.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = activeProvider.keyHelpHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (activeProvider.supportsCustomBaseUrl) {
                        Text(
                            text = "HIZLI UÇ NOKTALAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            COMPATIBLE_PRESETS.forEach { (label, presetUrl) ->
                                FilterChip(
                                    selected = AiEndpointMiddleware.normalizeCompatibleBaseUrl(baseUrlDraft)
                                        .equals(presetUrl, ignoreCase = true),
                                    onClick = {
                                        baseUrlDraft = presetUrl
                                        onUpdateCompatibleBaseUrl(presetUrl)
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = baseUrlDraft,
                            onValueChange = {
                                baseUrlDraft = it
                                onUpdateCompatibleBaseUrl(it)
                            },
                            label = { Text("Sunucu Adresi (Base URL)") },
                            placeholder = { Text("https://openrouter.ai/api/v1") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compatible_base_url_input")
                        )
                        val resolvedModelsUrl = AiEndpointMiddleware.buildModelsUrl(
                            AiProviderType.OPENAI_COMPATIBLE,
                            baseUrlDraft
                        )
                        Text(
                            text = "Çözümlenen uç nokta: $resolvedModelsUrl",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = {
                            apiKeyDraft = it
                            onSaveApiKey(activeProvider, it)
                        },
                        label = {
                            Text(
                                if (activeProvider.requiresApiKey) "${activeProvider.shortLabel} API Anahtarı"
                                else "API Anahtarı (İsteğe bağlı)"
                            )
                        },
                        placeholder = { Text(activeProvider.keyPlaceholder) },
                        singleLine = true,
                        visualTransformation = if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { showKeyText = !showKeyText }) {
                                    Icon(
                                        imageVector = if (showKeyText) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showKeyText) "Anahtarı gizle" else "Anahtarı göster",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (apiKeyDraft.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            apiKeyDraft = ""
                                            onClearApiKey(activeProvider)
                                        },
                                        modifier = Modifier.testTag("clear_api_key_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Clear,
                                            contentDescription = "Anahtarı sil",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("byok_api_key_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = ExperienceEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Anahtarın Android Keystore ile şifrelenir, yedeklenmez ve doğrudan seçtiğin sağlayıcıya gönderilir.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = {
                            onTestAndFetchModels(activeProvider, apiKeyDraft, baseUrlDraft)
                        },
                        enabled = modelFetchState !is ModelFetchUiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_fetch_models_button")
                    ) {
                        if (modelFetchState is ModelFetchUiState.Loading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Modeller Getiriliyor…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Test Et / Modelleri Getir", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    when (modelFetchState) {
                        is ModelFetchUiState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ExperienceEmerald.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, ExperienceEmerald.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = modelFetchState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ExperienceEmerald,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        is ModelFetchUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VitalityCrimson.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, VitalityCrimson.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = modelFetchState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VitalityCrimson,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        else -> Unit
                    }
                }
            }

            // Model selection card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateElevated,
                border = BorderStroke(
                    1.dp,
                    if (selectedModel.isNotBlank()) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else CriticalGold.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MODEL SEÇİMİ (${activeProvider.shortLabel.uppercase()})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { showManualModelInput = !showManualModelInput },
                            modifier = Modifier.testTag("toggle_manual_model_button")
                        ) {
                            Text(
                                text = if (showManualModelInput && fetchedModels.isNotEmpty()) "Listeden Seç" else "Elle Model ID",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    if (fetchedModels.isNotEmpty() && !showManualModelInput) {
                        if (fetchedModels.size > 10) {
                            OutlinedTextField(
                                value = modelSearchQuery,
                                onValueChange = { modelSearchQuery = it },
                                placeholder = { Text("Model ara… (${fetchedModels.size} model)", style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { modelMenuExpanded = true }
                                    .testTag("model_selector_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val selectedOption = fetchedModels.firstOrNull { it.id == selectedModel }
                                        Text(
                                            text = selectedOption?.displayName ?: selectedModel.ifBlank { "Model seçin…" },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selectedModel.isNotBlank()) MaterialTheme.colorScheme.onSurface else CriticalGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (selectedModel.isNotBlank()) {
                                            Text(
                                                text = buildString {
                                                    append(selectedModel)
                                                    if (selectedOption?.isRecommended == true) append(" · Önerilen")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Model listesini aç"
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = modelMenuExpanded,
                                onDismissRequest = { modelMenuExpanded = false },
                                modifier = Modifier.heightIn(max = 320.dp)
                            ) {
                                filteredModels.forEach { option ->
                                    val isCurrent = option.id == selectedModel
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            if (isCurrent) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        },
                                        text = {
                                            Column {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = option.displayName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (option.isRecommended) {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = ExperienceEmerald.copy(alpha = 0.16f)
                                                        ) {
                                                            Text(
                                                                text = "Önerilen",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = ExperienceEmerald,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                if (option.id != option.displayName || option.subtitle.isNotBlank()) {
                                                    Text(
                                                        text = if (option.id != option.displayName) "${option.id} · ${option.subtitle}" else option.subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            onSelectModel(activeProvider, option.id)
                                            manualModelDraft = option.id
                                            modelMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        if (fetchedModels.isEmpty()) {
                            Text(
                                text = "Henüz model listesi çekilmedi. Yukarıdan 'Test Et / Modelleri Getir'e dokunabilir veya model ID'sini elle girebilirsin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualModelDraft,
                                onValueChange = { manualModelDraft = it },
                                label = { Text("Model ID") },
                                placeholder = {
                                    Text(
                                        when (activeProvider) {
                                            AiProviderType.GEMINI -> "gemini-3.5-flash-lite"
                                            AiProviderType.OPENAI -> "gpt-4.1-mini"
                                            AiProviderType.ANTHROPIC -> "claude-sonnet-4-20250514"
                                            AiProviderType.OPENAI_COMPATIBLE -> "llama3.1 / openrouter model"
                                        }
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("manual_model_id_input")
                            )
                            Button(
                                onClick = { onSelectModel(activeProvider, manualModelDraft) },
                                enabled = manualModelDraft.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("apply_manual_model_button")
                            ) {
                                Text("Uygula")
                            }
                        }
                    }
                }
            }

            // Fallback (Backup) Provider & Model card
            val fallbackReady = providerConfig.isFallbackReady()
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateElevated,
                border = BorderStroke(
                    1.dp,
                    when {
                        !providerConfig.fallbackEnabled -> MaterialTheme.colorScheme.outlineVariant
                        fallbackReady -> ExperienceEmerald.copy(alpha = 0.5f)
                        else -> CriticalGold.copy(alpha = 0.55f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fallback_config_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = when {
                                !providerConfig.fallbackEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                fallbackReady -> ExperienceEmerald
                                else -> CriticalGold
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "YEDEK MODEL (FALLBACK)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = providerConfig.fallbackStatusSummary(),
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    !providerConfig.fallbackEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                    fallbackReady -> ExperienceEmerald
                                    else -> CriticalGold
                                }
                            )
                        }
                        Switch(
                            checked = providerConfig.fallbackEnabled,
                            onCheckedChange = onSetFallbackEnabled,
                            modifier = Modifier.testTag("fallback_enabled_switch")
                        )
                    }

                    Text(
                        text = "Ana model kota/yoğunluk, zaman aşımı veya kullanılamıyor hatası verirse otomatik olarak yedek modele geçer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (providerConfig.fallbackEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AiProviderType.entries.forEach { provider ->
                                val isSelected = provider == fallbackProvider
                                val hasKey = providerConfig.hasApiKeyFor(provider)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSetFallbackProvider(provider) },
                                    leadingIcon = if (hasKey) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = ExperienceEmerald,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = { Text(provider.shortLabel, style = MaterialTheme.typography.labelMedium) },
                                    modifier = Modifier.testTag("fallback_provider_chip_${provider.name.lowercase()}")
                                )
                            }
                        }

                        if (fallbackProvider.requiresApiKey && !providerConfig.hasApiKeyFor(fallbackProvider)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CriticalGold.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${fallbackProvider.displayName} için önce yukarıdan bu sağlayıcıyı seçip API anahtarını gir ve modellerini çek.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CriticalGold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "YEDEK MODEL (${fallbackProvider.shortLabel.uppercase()})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = { showFallbackManualInput = !showFallbackManualInput },
                                    modifier = Modifier.testTag("toggle_fallback_manual_model_button")
                                ) {
                                    Text(
                                        text = if (showFallbackManualInput && fallbackFetchedModels.isNotEmpty()) "Listeden Seç" else "Elle Model ID",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }

                            if (fallbackFetchedModels.isNotEmpty() && !showFallbackManualInput) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { fallbackMenuExpanded = true }
                                            .testTag("fallback_model_selector_dropdown")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                val opt = fallbackFetchedModels.firstOrNull { it.id == fallbackModel }
                                                Text(
                                                    text = opt?.displayName ?: fallbackModel.ifBlank { "Yedek model seçin…" },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = if (fallbackModel.isNotBlank() && !providerConfig.isSameAsPrimary(fallbackProvider, fallbackModel)) {
                                                        MaterialTheme.colorScheme.onSurface
                                                    } else {
                                                        CriticalGold
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (fallbackModel.isNotBlank()) {
                                                    Text(
                                                        text = fallbackModel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Yedek model listesini aç"
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = fallbackMenuExpanded,
                                        onDismissRequest = { fallbackMenuExpanded = false },
                                        modifier = Modifier.heightIn(max = 300.dp)
                                    ) {
                                        fallbackFetchedModels.forEach { option ->
                                            val isPrimarySame = providerConfig.isSameAsPrimary(fallbackProvider, option.id)
                                            val isCurrent = option.id == fallbackModel
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    if (isCurrent) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                },
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = if (isPrimarySame) "${option.displayName} (Ana)" else option.displayName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = if (isPrimarySame) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        if (option.id != option.displayName || option.subtitle.isNotBlank()) {
                                                            Text(
                                                                text = if (option.id != option.displayName) "${option.id} · ${option.subtitle}" else option.subtitle,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    onSetFallbackModel(option.id)
                                                    fallbackManualDraft = option.id
                                                    fallbackMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = fallbackManualDraft,
                                        onValueChange = { fallbackManualDraft = it },
                                        label = { Text("Yedek Model ID") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("fallback_manual_model_input")
                                    )
                                    Button(
                                        onClick = { onSetFallbackModel(fallbackManualDraft) },
                                        enabled = fallbackManualDraft.isNotBlank(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(52.dp)
                                            .testTag("fallback_apply_manual_model_button")
                                    ) {
                                        Text("Uygula")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quota / rate status card
            if (usage.quotaErrorsToday > 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VitalityCrimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VitalityCrimson.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Kota uyarısı",
                            tint = VitalityCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Bugün ${usage.quotaErrorsToday} kez kota / limit uyarısı alındı",
                                style = MaterialTheme.typography.titleSmall,
                                color = VitalityCrimson
                            )
                            val errTime = if (usage.lastQuotaErrorTimeMs > 0L) {
                                timeFmt.format(Date(usage.lastQuotaErrorTimeMs))
                            } else ""
                            if (usage.lastQuotaErrorMessage.isNotBlank()) {
                                Text(
                                    text = "${if (errTime.isNotBlank()) "$errTime · " else ""}${usage.lastQuotaErrorMessage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 2x2 Key Metrics
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                UsageMetricCard(
                    label = "BUGÜN İSTEK",
                    value = nf.format(usage.requestsToday),
                    subtext = usage.todayKey.ifBlank { "Bugün" },
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                UsageMetricCard(
                    label = "BU AY İSTEK",
                    value = nf.format(usage.requestsThisMonth),
                    subtext = usage.monthKey.ifBlank { "Bu ay" },
                    accent = CriticalGold,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                UsageMetricCard(
                    label = "SON 1 DAKİKA",
                    value = "${usage.requestsLastMinute} istek",
                    subtext = "Anlık çağrı hızı",
                    accent = if (usage.requestsLastMinute >= 8) VitalityCrimson else ExperienceEmerald,
                    modifier = Modifier.weight(1f)
                )
                val tokenText = if (usage.hasTokenMetadata) nf.format(usage.tokensToday) else "—"
                val tokenSub = if (usage.hasTokenMetadata) {
                    "G:${nf.format(usage.promptTokensToday)} / Ç:${nf.format(usage.outputTokensToday)}"
                } else {
                    "Henüz veri gelmedi"
                }
                UsageMetricCard(
                    label = "TOKEN (BUGÜN)",
                    value = tokenText,
                    subtext = tokenSub,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Active provider & Totals
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("AKTİF YAPI & GENEL TOPLAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    UsageRow("Aktif Yapı", providerConfig.activeStatusSummary())
                    UsageRow("Yedek Yapı", providerConfig.fallbackStatusSummary())
                    val lastUsed = if (usage.lastRequestTimeMs > 0L) {
                        val providerPart = usage.lastProviderUsed.takeIf { it.isNotBlank() }?.let { "$it · " } ?: ""
                        "$providerPart${usage.lastModelUsed.ifBlank { "—" }} · ${timeFmt.format(Date(usage.lastRequestTimeMs))}"
                    } else "Henüz çağrı yok"
                    UsageRow("Son Yanıt Veren Model", lastUsed)
                    UsageRow("Toplam İstek", nf.format(usage.requestsTotal))
                    UsageRow("Aylık Token", if (usage.hasTokenMetadata) nf.format(usage.tokensThisMonth) else "—")
                    UsageRow("Toplam Token", if (usage.hasTokenMetadata) nf.format(usage.tokensTotal) else "—")
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reset_ai_usage_button")
                ) {
                    Text("Sayaçları Sıfırla", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("close_ai_quota_button")
                ) {
                    Text("Tamam", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Sayaçları Sıfırla", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Bu cihazda tutulan yerel AI kullanım ve token sayaçları sıfırlanacak. Kayıtlı API anahtarların ve oyunların etkilenmez.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetStats()
                        showResetConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_reset_ai_usage_button")
                ) {
                    Text("Sıfırla", color = VitalityCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun UsageMetricCard(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent)
            Text(subtext, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UsageRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.9f))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
