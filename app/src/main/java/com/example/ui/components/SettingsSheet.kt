package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiProviderConfigState
import com.example.data.ai.AiUsageSnapshot
import com.example.data.settings.ReaderAndAudioSettings
import com.example.domain.model.AmbientSoundscape
import com.example.domain.model.ReadingFontStyle
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.VitalityCrimson

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    isTestModeEnabled: Boolean,
    readerAndAudioSettings: ReaderAndAudioSettings = ReaderAndAudioSettings(),
    aiUsage: AiUsageSnapshot,
    aiProviderConfig: AiProviderConfigState = AiProviderConfigState(),
    onToggleTestMode: (Boolean) -> Unit,
    onSetAutoRead: (Boolean) -> Unit = {},
    onSetSpeechRate: (Float) -> Unit = {},
    onSetVoiceName: (String) -> Unit = {},
    onSetFontScale: (Float) -> Unit = {},
    onSetFontStyle: (ReadingFontStyle) -> Unit = {},
    onSetDiceHaptics: (Boolean) -> Unit = {},
    onSetDiceSound: (Boolean) -> Unit = {},
    onSetAmbientSoundscape: (AmbientSoundscape) -> Unit = {},
    onSetAmbientVolume: (Float) -> Unit = {},
    onOpenAiQuota: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text("Ayarlar", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Tüm maceralar için geçerli genel ayarlar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Global Test Mode Switch
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateElevated,
                border = BorderStroke(
                    1.dp,
                    if (isTestModeEnabled) CriticalGold.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Build,
                        contentDescription = null,
                        tint = if (isTestModeEnabled) CriticalGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Test Modu (Düzenleme)",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isTestModeEnabled) CriticalGold else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Açıldığında tüm oyunlarda NPC ilişkileri, DM'in son yazdığı metin, zar sonuçları ve karakter değerleri düzenlenebilir olur.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isTestModeEnabled,
                        onCheckedChange = onToggleTestMode,
                        modifier = Modifier.testTag("test_mode_switch")
                    )
                }
            }

            ReaderAndAudioControlsSection(
                settings = readerAndAudioSettings,
                availableVoices = emptyList(),
                onSetAutoRead = onSetAutoRead,
                onSetSpeechRate = onSetSpeechRate,
                onSetVoiceName = onSetVoiceName,
                onSetFontScale = onSetFontScale,
                onSetFontStyle = onSetFontStyle,
                onSetDiceHaptics = onSetDiceHaptics,
                onSetDiceSound = onSetDiceSound,
                onSetAmbientSoundscape = onSetAmbientSoundscape,
                onSetAmbientVolume = onSetAmbientVolume
            )

            // AI Provider, Model & Quota Entry inside Settings
            val isProviderReady = aiProviderConfig.isProviderReady()
            val aiBorderColor = when {
                aiUsage.quotaErrorsToday > 0 -> VitalityCrimson.copy(alpha = 0.55f)
                !isProviderReady -> CriticalGold.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            val aiIconTint = when {
                aiUsage.quotaErrorsToday > 0 -> VitalityCrimson
                !isProviderReady -> CriticalGold
                else -> MaterialTheme.colorScheme.primary
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, aiBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenAiQuota)
                    .testTag("settings_ai_quota_row")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DataUsage,
                        contentDescription = null,
                        tint = aiIconTint,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "AI Sağlayıcı, Model & Kota",
                            style = MaterialTheme.typography.titleSmall
                        )
                        val providerLine = aiProviderConfig.activeStatusSummary()
                        val quotaSummary = when {
                            aiUsage.quotaErrorsToday > 0 ->
                                "$providerLine • ${aiUsage.quotaErrorsToday} kota uyarısı"
                            aiUsage.requestsToday > 0 ->
                                "$providerLine • Bugün ${aiUsage.requestsToday} istek"
                            else -> providerLine
                        }
                        Text(
                            text = quotaSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                aiUsage.quotaErrorsToday > 0 -> VitalityCrimson
                                !isProviderReady -> CriticalGold
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Aç",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("close_settings_sheet_button")
            ) {
                Text("Tamam", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
