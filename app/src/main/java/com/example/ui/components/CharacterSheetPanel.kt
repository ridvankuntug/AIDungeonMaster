package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CharacterEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.repository.JsonListCodec
import com.example.data.repository.toStats
import com.example.domain.model.AbilityStat
import com.example.domain.model.ItemCategory
import com.example.domain.rules.RpgRulesEngine
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.ExperienceEmerald
import com.example.ui.theme.ManaSlateBlue
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.VitalityCrimson

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterSheetPanel(
    character: CharacterEntity,
    inventory: List<InventoryItemEntity>,
    onToggleEquip: (InventoryItemEntity) -> Unit,
    onUseItem: (InventoryItemEntity) -> Unit,
    onDropItem: (InventoryItemEntity) -> Unit,
    onAdjustSpellSlot: (Int) -> Unit = {},
    onShortRest: () -> Unit = {},
    onLongRest: () -> Unit = {},
    onLevelUp: (AbilityStat) -> Unit,
    isTestModeEnabled: Boolean = false,
    onUpdateCharacterTestStats: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onUpdateCharacterProfileTest: (
        stats: com.example.domain.model.CharacterStats,
        abilities: List<String>,
        statusEffects: List<String>,
        backstory: String
    ) -> Unit = { _, _, _, _ -> },
    onSaveInventoryItem: (
        existingId: Long?,
        name: String,
        description: String,
        category: ItemCategory,
        quantity: Int,
        effectHp: Int,
        isEquipped: Boolean
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onToggleAbilityCooldown: (String) -> Unit = {},
    onToggleAbilityRestType: (String) -> Unit = {},
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val abilities = remember(character.abilitiesJson) {
        JsonListCodec.decodeStrings(character.abilitiesJson)
    }
    val abilityCooldowns = remember(character.abilityCooldownsJson) {
        JsonListCodec.decodeAbilityCooldowns(character.abilityCooldownsJson).associateBy { it.abilityName.lowercase() }
    }
    val statuses = remember(character.statusEffectsJson) {
        JsonListCodec.decodeStrings(character.statusEffectsJson)
    }
    val canLevelUp = character.xp >= character.xpNextLevel && character.level < RpgRulesEngine.MAX_LEVEL
    var showLevelUpDialog by remember { mutableStateOf(false) }
    var showTestEditDialog by remember { mutableStateOf(false) }
    var showProfileTestEditDialog by remember { mutableStateOf(false) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var itemBeingEdited by remember { mutableStateOf<InventoryItemEntity?>(null) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = character.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val pathSuffix = character.subclassPath.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                Text(
                    text = "${character.race} · ${character.characterClass}$pathSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (onClose != null) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_character_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Karakter kâğıdını kapat"
                    )
                }
            }
        }

        if (isTestModeEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showTestEditDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_edit_character_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = CriticalGold, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Değerler", style = MaterialTheme.typography.labelSmall, color = CriticalGold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { showProfileTestEditDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_edit_profile_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = CriticalGold, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Nitelik & Yetenek", style = MaterialTheme.typography.labelSmall, color = CriticalGold, maxLines = 1)
                }
            }
        }

        if (showTestEditDialog) {
            CharacterTestEditDialog(
                character = character,
                onSave = onUpdateCharacterTestStats,
                onDismiss = { showTestEditDialog = false }
            )
        }

        if (showProfileTestEditDialog) {
            CharacterProfileTestEditDialog(
                character = character,
                onSave = onUpdateCharacterProfileTest,
                onDismiss = { showProfileTestEditDialog = false }
            )
        }

        // Level up CTA
        if (canLevelUp) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CriticalGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showLevelUpDialog = true }
                    .testTag("level_up_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Seviye atla",
                        tint = CriticalGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Seviye Atlamaya Hazır!",
                            style = MaterialTheme.typography.titleSmall,
                            color = CriticalGold
                        )
                        Text(
                            text = "Dokun ve +1 özellik puanı seçerek Sv.${character.level + 1} ol.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // HP / XP / Gold Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SlateElevated,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Seviye",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Seviye ${character.level}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = "Altın",
                            tint = CriticalGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${character.gold} Altın",
                            style = MaterialTheme.typography.labelMedium,
                            color = CriticalGold
                        )
                    }
                }

                // HP bar
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Can (HP)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${character.hpCurrent} / ${character.hpMax}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VitalityCrimson
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (character.hpCurrent.toFloat() / character.hpMax.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = VitalityCrimson,
                        trackColor = VitalityCrimson.copy(alpha = 0.2f),
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                }

                // XP bar
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Deneyim (XP)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${character.xp} / ${character.xpNextLevel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ExperienceEmerald
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (character.xp.toFloat() / character.xpNextLevel.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = ExperienceEmerald,
                        trackColor = ExperienceEmerald.copy(alpha = 0.2f),
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                    )
                }

                // Spell slots & Inspiration row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (character.spellSlotsMax > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Büyü:", style = MaterialTheme.typography.bodySmall, color = ManaSlateBlue)
                            Text(
                                "${character.spellSlotsCurrent}/${character.spellSlotsMax}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ManaSlateBlue
                            )
                            TextButton(onClick = { onAdjustSpellSlot(-1) }) { Text("-1", color = ManaSlateBlue) }
                            TextButton(onClick = { onAdjustSpellSlot(1) }) { Text("+1", color = ManaSlateBlue) }
                        }
                    } else {
                        Text(
                            "İlham: ${character.inspiration}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CriticalGold
                        )
                    }
                    if (character.spellSlotsMax > 0) {
                        Text(
                            "İlham: ${character.inspiration}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CriticalGold
                        )
                    }
                }

                // Short & Long Rest buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onShortRest,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("short_rest_button")
                    ) {
                        Text("Kısa Mola", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(
                        onClick = onLongRest,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("long_rest_button")
                    ) {
                        Text("Uzun Mola", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // 6 Ability Stats
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "TEMEL ÖZELLİKLER",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val stats = character.toStats()
            val rows = AbilityStat.entries.chunked(3)
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { stat ->
                        val value = stats.valueFor(stat)
                        val mod = RpgRulesEngine.abilityModifier(value)
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stat.shortCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = value.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = RpgRulesEngine.formatModifier(mod),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Status Effects
        if (statuses.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DURUM ETKİLERİ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    statuses.forEach { status ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = status,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Abilities & Spells
        if (abilities.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "YETENEKLER & BÜYÜLER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                abilities.forEach { ability ->
                    val cd = abilityCooldowns[ability.lowercase()]
                    val isExhausted = cd?.isExhausted == true
                    val resetOnShort = cd?.resetOnShortRest ?: true
                    val stateColor = if (isExhausted) VitalityCrimson else ExperienceEmerald
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isExhausted) VitalityCrimson.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = ability,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isExhausted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = stateColor.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, stateColor.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onToggleAbilityCooldown(ability) }
                                        .testTag("toggle_ability_cd_$ability")
                                ) {
                                    Text(
                                        text = if (isExhausted) "Kullanıldı" else "Hazır",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = stateColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onToggleAbilityRestType(ability) }
                                        .testTag("toggle_ability_rest_$ability")
                                ) {
                                    Text(
                                        text = if (resetOnShort) "Kısa Mola" else "Uzun Mola",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Backstory
        if (character.backstory.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "GEÇMİŞ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = character.backstory,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Inventory
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ENVANTER (${inventory.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isTestModeEnabled) {
                    OutlinedButton(
                        onClick = { showAddItemDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("test_add_item_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = CriticalGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Eşya Ekle", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                    }
                }
            }
            if (inventory.isEmpty()) {
                Text(
                    text = "Çantan şimdilik boş.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                inventory.forEach { item ->
                    val category = ItemCategory.fromName(item.category)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SlateElevated,
                        border = BorderStroke(
                            1.dp,
                            if (item.isEquipped) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (item.quantity > 1) "${item.name} ×${item.quantity}" else item.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (item.isEquipped) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Kuşanılmış",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(category.displayName)
                                            if (item.effectHp > 0) append(" • +${item.effectHp} HP")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (isTestModeEnabled) {
                                    IconButton(
                                        onClick = { itemBeingEdited = item },
                                        modifier = Modifier.testTag("edit_item_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "${item.name} eşyasını düzenle",
                                            tint = CriticalGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDropItem(item) },
                                    modifier = Modifier.testTag("drop_item_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "${item.name} eşyasını bırak",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            when (category) {
                                ItemCategory.WEAPON, ItemCategory.ARMOR -> {
                                    OutlinedButton(
                                        onClick = { onToggleEquip(item) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("equip_item_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (item.isEquipped) "Çıkar" else "Kuşan",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                ItemCategory.CONSUMABLE -> {
                                    Button(
                                        onClick = { onUseItem(item) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ExperienceEmerald,
                                            contentColor = MaterialTheme.colorScheme.onTertiary
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("use_item_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalHospital,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Kullan (+${item.effectHp.coerceAtLeast(6)} HP)",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                else -> Box {}
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showLevelUpDialog) {
        LevelUpDialog(
            nextLevel = character.level + 1,
            stats = character.toStats(),
            onConfirm = { stat ->
                showLevelUpDialog = false
                onLevelUp(stat)
            },
            onDismiss = { showLevelUpDialog = false }
        )
    }

    if (showAddItemDialog) {
        InventoryItemEditDialog(
            initialItem = null,
            onSave = onSaveInventoryItem,
            onDelete = null,
            onDismiss = { showAddItemDialog = false }
        )
    }

    itemBeingEdited?.let { editing ->
        InventoryItemEditDialog(
            initialItem = editing,
            onSave = onSaveInventoryItem,
            onDelete = onDropItem,
            onDismiss = { itemBeingEdited = null }
        )
    }
}

@Composable
private fun LevelUpDialog(
    nextLevel: Int,
    stats: com.example.domain.model.CharacterStats,
    onConfirm: (AbilityStat) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Seviye $nextLevel Yükselmesi",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Canın tamamen yenilenecek ve Maks. HP artacak. +1 puan vermek istediğin özelliği seç:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                AbilityStat.entries.forEach { stat ->
                    val current = stats.valueFor(stat)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateElevated,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onConfirm(stat) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stat.turkishName,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "$current → ${(current + 1).coerceAtMost(20)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CriticalGold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}
