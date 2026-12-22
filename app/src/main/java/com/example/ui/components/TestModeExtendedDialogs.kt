package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CharacterEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.repository.JsonListCodec
import com.example.domain.model.CharacterStats
import com.example.domain.model.CombatEnemy
import com.example.domain.model.CombatRange
import com.example.domain.model.ItemCategory
import com.example.domain.model.LocationEntry
import com.example.domain.model.QuestEntry
import com.example.domain.model.QuestStatus
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.VitalityCrimson

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InventoryItemEditDialog(
    initialItem: InventoryItemEntity?,
    onSave: (
        existingId: Long?,
        name: String,
        description: String,
        category: ItemCategory,
        quantity: Int,
        effectHp: Int,
        isEquipped: Boolean
    ) -> Unit,
    onDelete: ((InventoryItemEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isNew = initialItem == null
    var name by remember(initialItem) { mutableStateOf(initialItem?.name.orEmpty()) }
    var description by remember(initialItem) { mutableStateOf(initialItem?.description.orEmpty()) }
    var category by remember(initialItem) {
        mutableStateOf(initialItem?.let { ItemCategory.fromName(it.category) } ?: ItemCategory.MISC)
    }
    var quantityText by remember(initialItem) { mutableStateOf((initialItem?.quantity ?: 1).toString()) }
    var effectHpText by remember(initialItem) { mutableStateOf((initialItem?.effectHp ?: 0).toString()) }
    var isEquipped by remember(initialItem) { mutableStateOf(initialItem?.isEquipped ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isNew) "Eşya Ekle (Test)" else "Eşya Düzenle (Test)",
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
                    label = { Text("Eşya Adı") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_item_name_input")
                )
                Text("Kategori", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ItemCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtNumField("Adet", quantityText, { quantityText = it }, Modifier.weight(1f))
                    ExtNumField("HP Etkisi", effectHpText, { effectHpText = it }, Modifier.weight(1f))
                }
                if (category == ItemCategory.WEAPON || category == ItemCategory.ARMOR) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isEquipped, onCheckedChange = { isEquipped = it })
                        Text("Kuşanılı olarak işaretle", style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Açıklama") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isNew && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(initialItem)
                            onDismiss()
                        },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Eşyayı Sil", color = VitalityCrimson)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotBlank()) {
                        onSave(
                            initialItem?.id,
                            clean,
                            description.trim(),
                            category,
                            quantityText.toIntOrNull()?.coerceIn(1, 999) ?: 1,
                            effectHpText.toIntOrNull()?.coerceIn(0, 500) ?: 0,
                            isEquipped
                        )
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_test_item_button")
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
fun CharacterProfileTestEditDialog(
    character: CharacterEntity,
    onSave: (
        stats: CharacterStats,
        abilities: List<String>,
        statusEffects: List<String>,
        backstory: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var str by remember(character) { mutableStateOf(character.str.toString()) }
    var dex by remember(character) { mutableStateOf(character.dex.toString()) }
    var con by remember(character) { mutableStateOf(character.con.toString()) }
    var intel by remember(character) { mutableStateOf(character.intel.toString()) }
    var wis by remember(character) { mutableStateOf(character.wis.toString()) }
    var cha by remember(character) { mutableStateOf(character.cha.toString()) }
    var abilitiesText by remember(character) {
        mutableStateOf(JsonListCodec.decodeStrings(character.abilitiesJson).joinToString("\n"))
    }
    var statusesText by remember(character) {
        mutableStateOf(JsonListCodec.decodeStrings(character.statusEffectsJson).joinToString(", "))
    }
    var backstory by remember(character) { mutableStateOf(character.backstory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Nitelikler, Yetenekler & Geçmiş (Test)", style = MaterialTheme.typography.headlineSmall, color = CriticalGold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("TEMEL NİTELİKLER (3–20)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtNumField("STR", str, { str = it }, Modifier.weight(1f))
                    ExtNumField("DEX", dex, { dex = it }, Modifier.weight(1f))
                    ExtNumField("CON", con, { con = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtNumField("INT", intel, { intel = it }, Modifier.weight(1f))
                    ExtNumField("WIS", wis, { wis = it }, Modifier.weight(1f))
                    ExtNumField("CHA", cha, { cha = it }, Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = statusesText,
                    onValueChange = { statusesText = it },
                    label = { Text("Durum Etkileri (virgülle ayır)") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = abilitiesText,
                    onValueChange = { abilitiesText = it },
                    label = { Text("Yetenekler & Büyüler (her satır bir tane)") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = backstory,
                    onValueChange = { backstory = it },
                    label = { Text("Geçmiş Hikâye") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val stats = CharacterStats(
                        strength = (str.toIntOrNull() ?: character.str).coerceIn(3, 20),
                        dexterity = (dex.toIntOrNull() ?: character.dex).coerceIn(3, 20),
                        constitution = (con.toIntOrNull() ?: character.con).coerceIn(3, 20),
                        intelligence = (intel.toIntOrNull() ?: character.intel).coerceIn(3, 20),
                        wisdom = (wis.toIntOrNull() ?: character.wis).coerceIn(3, 20),
                        charisma = (cha.toIntOrNull() ?: character.cha).coerceIn(3, 20)
                    )
                    val abilities = abilitiesText.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val statuses = statusesText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    onSave(stats, abilities, statuses, backstory.trim())
                    onDismiss()
                },
                modifier = Modifier.testTag("save_char_profile_test_button")
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestEditDialog(
    initialQuest: QuestEntry?,
    onSave: (originalTitle: String?, updated: QuestEntry) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isNew = initialQuest == null
    var title by remember(initialQuest) { mutableStateOf(initialQuest?.title.orEmpty()) }
    var summary by remember(initialQuest) { mutableStateOf(initialQuest?.summary.orEmpty()) }
    var status by remember(initialQuest) { mutableStateOf(initialQuest?.status ?: QuestStatus.ACTIVE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isNew) "Görev Ekle (Test)" else "Görev Düzenle (Test)",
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
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Görev Başlığı") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Özet") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Durum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuestStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (!isNew && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(initialQuest.title)
                            onDismiss()
                        },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Görevi Sil", color = VitalityCrimson)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isNotBlank()) {
                        onSave(initialQuest?.title, QuestEntry(clean, summary.trim(), status))
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank()
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
fun LocationEditDialog(
    initialLocation: LocationEntry?,
    isTestModeEnabled: Boolean = true,
    onSave: (originalName: String?, updated: LocationEntry) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isNew = initialLocation == null
    var name by remember(initialLocation) { mutableStateOf(initialLocation?.name.orEmpty()) }
    var typeOrOwner by remember(initialLocation) { mutableStateOf(initialLocation?.typeOrOwner.orEmpty()) }
    var note by remember(initialLocation) { mutableStateOf(initialLocation?.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = when {
                    isNew && isTestModeEnabled -> "Mekân Ekle (Test)"
                    isNew -> "Mekân Ekle"
                    isTestModeEnabled -> "Mekân Düzenle (Test)"
                    else -> "Mekân Notu"
                },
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
                    enabled = isNew || isTestModeEnabled,
                    label = { Text("Mekân Adı") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = typeOrOwner,
                    onValueChange = { typeOrOwner = it },
                    label = { Text("Türü / Kime Ait? (ör. Han · Sahibi: Mara)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Kısa Not (ipucu, tehlike, detay…)") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isNew && isTestModeEnabled && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(initialLocation.name)
                            onDismiss()
                        },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Mekânı Sil", color = VitalityCrimson)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotBlank()) {
                        onSave(
                            initialLocation?.name,
                            LocationEntry(
                                name = clean,
                                typeOrOwner = typeOrOwner.trim(),
                                note = note.trim()
                            )
                        )
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_location_dialog_button")
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CombatEnemyEditDialog(
    initialEnemy: CombatEnemy?,
    onSave: (CombatEnemy) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isNew = initialEnemy == null
    var name by remember(initialEnemy) { mutableStateOf(initialEnemy?.name.orEmpty()) }
    var hpCur by remember(initialEnemy) { mutableStateOf((initialEnemy?.hpCurrent ?: 18).toString()) }
    var hpMax by remember(initialEnemy) { mutableStateOf((initialEnemy?.hpMax ?: 18).toString()) }
    var ac by remember(initialEnemy) { mutableStateOf((initialEnemy?.ac ?: 12).toString()) }
    var status by remember(initialEnemy) { mutableStateOf(initialEnemy?.status.orEmpty()) }
    var rangeBand by remember(initialEnemy) { mutableStateOf(initialEnemy?.rangeBand ?: CombatRange.NEAR) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isNew) "Düşman Ekle (Test)" else "Düşman Düzenle (Test)",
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
                    label = { Text("Düşman Adı") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExtNumField("HP", hpCur, { hpCur = it }, Modifier.weight(1f))
                    ExtNumField("Maks HP", hpMax, { hpMax = it }, Modifier.weight(1f))
                    ExtNumField("AC", ac, { ac = it }, Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = status,
                    onValueChange = { status = it },
                    label = { Text("Durum (Sağlam, Yaralı, Sersem…)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Mesafe", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CombatRange.entries.forEach { range ->
                        FilterChip(
                            selected = rangeBand == range,
                            onClick = { rangeBand = range },
                            label = { Text(range.shortLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (!isNew && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Düşmanı Sil", color = VitalityCrimson)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotBlank()) {
                        val safeMax = (hpMax.toIntOrNull() ?: 18).coerceAtLeast(1)
                        val safeCur = (hpCur.toIntOrNull() ?: safeMax).coerceIn(0, safeMax)
                        val safeAc = (ac.toIntOrNull() ?: 12).coerceIn(1, 30)
                        onSave(CombatEnemy(clean, safeCur, safeMax, safeAc, status.trim(), rangeBand))
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank()
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
fun CombatInitiativeEditDialog(
    round: Int,
    initiativeOrder: List<String>,
    onSave: (newRound: Int, newOrder: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var roundText by remember(round) { mutableStateOf(round.toString()) }
    var orderText by remember(initiativeOrder) { mutableStateOf(initiativeOrder.joinToString("\n")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Savaş Turu & İnisiyatif (Test)", style = MaterialTheme.typography.headlineSmall, color = CriticalGold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExtNumField("Tur Sayısı", roundText, { roundText = it }, Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = orderText,
                    onValueChange = { orderText = it },
                    label = { Text("İnisiyatif Sırası (her satır bir isim)") },
                    minLines = 3,
                    maxLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeRound = (roundText.toIntOrNull() ?: 1).coerceAtLeast(1)
                    val list = orderText.lines().map { it.trim() }.filter { it.isNotBlank() }
                    onSave(safeRound, list)
                    onDismiss()
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
private fun ExtNumField(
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
