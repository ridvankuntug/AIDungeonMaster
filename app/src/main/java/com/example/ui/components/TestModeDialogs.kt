package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CharacterEntity
import com.example.data.local.StoryEntryEntity
import com.example.domain.model.NpcAttitude
import com.example.domain.model.NpcEntry
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.VitalityCrimson
import kotlin.math.roundToInt

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape as DialogRoundedShape
import com.example.domain.model.NpcMemoryEvent
import com.example.ui.theme.SlateElevated

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NpcEditDialog(
    initialNpc: NpcEntry?,
    onSave: (originalName: String?, updated: NpcEntry) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isNew = initialNpc == null
    var name by remember(initialNpc) { mutableStateOf(initialNpc?.name.orEmpty()) }
    var role by remember(initialNpc) { mutableStateOf(initialNpc?.role.orEmpty()) }
    var attitude by remember(initialNpc) { mutableStateOf(initialNpc?.attitude ?: NpcAttitude.NEUTRAL) }
    var relLabel by remember(initialNpc) { mutableStateOf(initialNpc?.relationshipLabel.orEmpty()) }
    var relScore by remember(initialNpc) { mutableFloatStateOf((initialNpc?.relationshipScore ?: 50).toFloat()) }
    var appearance by remember(initialNpc) { mutableStateOf(initialNpc?.appearance.orEmpty()) }
    var voiceStyle by remember(initialNpc) { mutableStateOf(initialNpc?.voiceStyle.orEmpty()) }
    var note by remember(initialNpc) { mutableStateOf(initialNpc?.note.orEmpty()) }
    var history by remember(initialNpc) { mutableStateOf(initialNpc?.history.orEmpty()) }
    var newEventSummary by remember { mutableStateOf("") }
    var newEventDelta by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isNew) "NPC Ekle (Test)" else "NPC Düzenle (Test)",
                style = MaterialTheme.typography.headlineSmall,
                color = CriticalGold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("İsim") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Rol / Meslek") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = appearance,
                    onValueChange = { appearance = it },
                    label = { Text("Görünüş (ör. Kızıl pelerinli, yara izli)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = voiceStyle,
                    onValueChange = { voiceStyle = it },
                    label = { Text("Konuşma Tarzı (ör. Sert, alaycı, sıcak)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Genel Tutum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NpcAttitude.entries.forEach { att ->
                        FilterChip(
                            selected = attitude == att,
                            onClick = { attitude = att },
                            label = { Text(att.displayName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = relLabel,
                    onValueChange = { relLabel = it },
                    label = { Text("İlişki Durumu (Aşk, Nefret, Ortaklık…)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("npc_edit_rel_label")
                )
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("İlişki Seviyesi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${relScore.roundToInt()} / 100", style = MaterialTheme.typography.labelMedium, color = CriticalGold)
                    }
                    Slider(
                        value = relScore,
                        onValueChange = { relScore = it },
                        valueRange = 0f..100f
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("İlişki Geçmişi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                history.forEachIndexed { idx, ev ->
                    Surface(
                        shape = DialogRoundedShape(10.dp),
                        color = SlateElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val dStr = if (ev.delta > 0) " (+${ev.delta})" else if (ev.delta < 0) " (${ev.delta})" else ""
                            Text(
                                text = "${ev.summary}$dStr",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { history = history.toMutableList().also { it.removeAt(idx) } }
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Olayı sil", tint = VitalityCrimson)
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newEventSummary,
                        onValueChange = { newEventSummary = it },
                        label = { Text("Olay ekle") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newEventDelta,
                        onValueChange = { txt -> newEventDelta = txt.filter { it.isDigit() || it == '-' || it == '+' } },
                        label = { Text("±") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(0.24f)
                    )
                    IconButton(
                        onClick = {
                            val clean = newEventSummary.trim()
                            if (clean.isNotBlank()) {
                                val d = newEventDelta.toIntOrNull() ?: 0
                                history = history + NpcMemoryEvent(summary = clean, delta = d)
                                newEventSummary = ""
                                newEventDelta = "0"
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Geçmişe ekle", tint = CriticalGold)
                    }
                }
                if (!isNew && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(initialNpc.name)
                            onDismiss()
                        },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("NPC'yi Sil", color = VitalityCrimson)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isNotBlank()) {
                        onSave(
                            initialNpc?.name,
                            NpcEntry(
                                name = cleanName,
                                role = role.trim(),
                                attitude = attitude,
                                relationshipLabel = relLabel.trim(),
                                relationshipScore = relScore.roundToInt().coerceIn(0, 100),
                                note = note.trim(),
                                appearance = appearance.trim(),
                                voiceStyle = voiceStyle.trim(),
                                history = history.takeLast(12)
                            )
                        )
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_npc_edit_button")
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
fun StoryTextEditDialog(
    entry: StoryEntryEntity,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var content by remember(entry) { mutableStateOf(entry.content) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Anlatıcı Metnini Düzenle (Test)", style = MaterialTheme.typography.headlineSmall, color = CriticalGold)
        },
        text = {
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("DM Mesajı") },
                minLines = 5,
                maxLines = 12,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gm_text_edit_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (content.isNotBlank()) {
                        onSave(content.trim())
                        onDismiss()
                    }
                },
                enabled = content.isNotBlank(),
                modifier = Modifier.testTag("save_gm_text_edit_button")
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
fun DiceResultEditDialog(
    entry: StoryEntryEntity,
    onSave: (newContent: String, newRollSummary: String) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember(entry) { mutableStateOf(entry.content) }
    var summary by remember(entry) { mutableStateOf(entry.rollSummary.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Zar Sonucunu Düzenle (Test)", style = MaterialTheme.typography.headlineSmall, color = CriticalGold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Eylem Başlığı") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Zar Özeti") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dice_summary_edit_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(label.trim().ifBlank { "Zar Sonucu" }, summary.trim())
                    onDismiss()
                },
                modifier = Modifier.testTag("save_dice_edit_button")
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
fun CharacterTestEditDialog(
    character: CharacterEntity,
    onSave: (hpCurrent: Int, hpMax: Int, xp: Int, gold: Int, level: Int, slotsCur: Int, slotsMax: Int, insp: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var hpCur by remember(character) { mutableStateOf(character.hpCurrent.toString()) }
    var hpMax by remember(character) { mutableStateOf(character.hpMax.toString()) }
    var xp by remember(character) { mutableStateOf(character.xp.toString()) }
    var gold by remember(character) { mutableStateOf(character.gold.toString()) }
    var level by remember(character) { mutableStateOf(character.level.toString()) }
    var slotsCur by remember(character) { mutableStateOf(character.spellSlotsCurrent.toString()) }
    var slotsMax by remember(character) { mutableStateOf(character.spellSlotsMax.toString()) }
    var insp by remember(character) { mutableStateOf(character.inspiration.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Karakter Değerleri (Test)", style = MaterialTheme.typography.headlineSmall, color = CriticalGold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("HP", hpCur, { hpCur = it }, Modifier.weight(1f))
                    NumField("Maks HP", hpMax, { hpMax = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Seviye", level, { level = it }, Modifier.weight(1f))
                    NumField("İlham", insp, { insp = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("XP", xp, { xp = it }, Modifier.weight(1f))
                    NumField("Altın", gold, { gold = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Büyü Y.", slotsCur, { slotsCur = it }, Modifier.weight(1f))
                    NumField("Maks Büyü", slotsMax, { slotsMax = it }, Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        hpCur.toIntOrNull() ?: character.hpCurrent,
                        hpMax.toIntOrNull() ?: character.hpMax,
                        xp.toIntOrNull() ?: character.xp,
                        gold.toIntOrNull() ?: character.gold,
                        level.toIntOrNull() ?: character.level,
                        slotsCur.toIntOrNull() ?: character.spellSlotsCurrent,
                        slotsMax.toIntOrNull() ?: character.spellSlotsMax,
                        insp.toIntOrNull() ?: character.inspiration
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("save_char_test_edit_button")
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
private fun NumField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { txt -> onValueChange(txt.filter { it.isDigit() }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    )
}
