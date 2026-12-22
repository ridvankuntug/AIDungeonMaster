package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.settings.ReaderAndAudioSettings
import com.example.domain.model.AmbientSoundscape
import com.example.domain.model.ReadingFontStyle
import com.example.ui.theme.SlateElevated
import kotlin.math.roundToInt

data class TtsVoiceOption(
    val id: String,
    val label: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderAndAudioControlsSection(
    settings: ReaderAndAudioSettings,
    availableVoices: List<TtsVoiceOption> = emptyList(),
    onSetAutoRead: (Boolean) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetVoiceName: (String) -> Unit,
    onSetFontScale: (Float) -> Unit,
    onSetFontStyle: (ReadingFontStyle) -> Unit = {},
    onSetDiceHaptics: (Boolean) -> Unit,
    onSetDiceSound: (Boolean) -> Unit,
    onSetAmbientSoundscape: (AmbientSoundscape) -> Unit = {},
    onSetAmbientVolume: (Float) -> Unit = {}
) {
    // Reading Font Size Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FormatSize,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text("Okuma Yazı Boyutu", style = MaterialTheme.typography.titleSmall)
            }
            val sizeOptions = listOf(
                0.9f to "Küçük",
                1.0f to "Normal",
                1.15f to "Büyük",
                1.3f to "Çok Büyük"
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sizeOptions.forEach { (scale, label) ->
                    FilterChip(
                        selected = kotlin.math.abs(settings.readingFontScale - scale) < 0.04f,
                        onClick = { onSetFontScale(scale) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Text("Yazı Tipi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingFontStyle.entries.forEach { style ->
                    FilterChip(
                        selected = settings.readingFontStyle == style,
                        onClick = { onSetFontStyle(style) },
                        label = { Text(style.displayName, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }

    // TTS Audio Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Otomatik Sesli Okuma", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Yeni DM mesajları geldiğinde otomatik okunur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.autoReadGmMessages,
                    onCheckedChange = onSetAutoRead,
                    modifier = Modifier.testTag("auto_read_switch")
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Okuma Hızı", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val rounded = (settings.ttsSpeechRate * 100f).roundToInt() / 100f
                    Text("${rounded}x", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = settings.ttsSpeechRate,
                    onValueChange = onSetSpeechRate,
                    valueRange = 0.75f..1.5f,
                    steps = 5
                )
            }

            if (availableVoices.isNotEmpty()) {
                Text("Ses Seçimi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = settings.ttsVoiceName.isBlank(),
                        onClick = { onSetVoiceName("") },
                        label = { Text("Varsayılan", style = MaterialTheme.typography.labelSmall) }
                    )
                    availableVoices.take(6).forEach { voice ->
                        FilterChip(
                            selected = settings.ttsVoiceName == voice.id,
                            onClick = { onSetVoiceName(voice.id) },
                            label = { Text(voice.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        )
                    }
                }
            }
        }
    }

    // Dice Effects Card (Haptics + Sound)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Vibration,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text("Zar Titreşimi", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.diceHapticsEnabled,
                    onCheckedChange = onSetDiceHaptics,
                    modifier = Modifier.testTag("dice_haptics_switch")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text("Zar Ses Efekti", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.diceSoundEnabled,
                    onCheckedChange = onSetDiceSound,
                    modifier = Modifier.testTag("dice_sound_switch")
                )
            }
        }
    }

    // Ambient Soundscape Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text("Ortam Sesi (Ambiyans)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Oyun masasında hafif arka plan sesi çalar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AmbientSoundscape.entries.forEach { scape ->
                    FilterChip(
                        selected = settings.ambientSoundscape == scape,
                        onClick = { onSetAmbientSoundscape(scape) },
                        label = { Text(scape.shortLabel, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            if (settings.ambientSoundscape != AmbientSoundscape.OFF) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ses Seviyesi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${(settings.ambientVolume * 100f).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.ambientVolume,
                        onValueChange = onSetAmbientVolume,
                        valueRange = 0.05f..1.0f
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderAudioSettingsSheet(
    settings: ReaderAndAudioSettings,
    availableVoices: List<TtsVoiceOption>,
    onSetAutoRead: (Boolean) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetVoiceName: (String) -> Unit,
    onSetFontScale: (Float) -> Unit,
    onSetFontStyle: (ReadingFontStyle) -> Unit = {},
    onSetDiceHaptics: (Boolean) -> Unit,
    onSetDiceSound: (Boolean) -> Unit,
    onSetAmbientSoundscape: (AmbientSoundscape) -> Unit = {},
    onSetAmbientVolume: (Float) -> Unit = {},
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Okuma, Ses & Oyun Hissi", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Yazı boyutu, sesli okuma hızı, ses seçimi ve zar efektlerini buradan ayarlayabilirsin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ReaderAndAudioControlsSection(
                settings = settings,
                availableVoices = availableVoices,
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
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Tamam", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
