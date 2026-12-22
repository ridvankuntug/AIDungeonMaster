package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CharacterEntity
import com.example.data.local.CheckpointEntity
import com.example.data.local.InventoryItemEntity
import com.example.domain.model.AbilityStat
import com.example.domain.model.CharacterStats
import com.example.domain.model.CombatEnemy
import com.example.domain.model.CombatRange
import com.example.domain.model.CombatState
import com.example.domain.model.ItemCategory
import com.example.domain.model.JournalState
import com.example.domain.model.LocationEntry
import com.example.domain.model.NpcAttitude
import com.example.domain.model.NpcEntry
import com.example.domain.model.QuestEntry
import com.example.domain.model.QuestStatus
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.ExperienceEmerald
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.VitalityCrimson

@Composable
fun CompactCombatStrip(
    combat: CombatState,
    onOpenCombatTab: () -> Unit
) {
    if (!combat.isActive || combat.enemies.isEmpty()) return
    Surface(
        color = VitalityCrimson.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, VitalityCrimson.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenCombatTab)
            .testTag("compact_combat_strip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Aktif savaş",
                tint = VitalityCrimson,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SAVAŞ AKTİF • TUR ${combat.round}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VitalityCrimson
                )
                val summary = combat.enemies.joinToString(" · ") { "${it.name} (${it.hpCurrent}/${it.hpMax})" }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Detay →",
                style = MaterialTheme.typography.labelSmall,
                color = VitalityCrimson
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabbedGameDrawerPanel(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    character: CharacterEntity,
    inventory: List<InventoryItemEntity>,
    journal: JournalState,
    combat: CombatState,
    onToggleEquip: (InventoryItemEntity) -> Unit,
    onUseItem: (InventoryItemEntity) -> Unit,
    onDropItem: (InventoryItemEntity) -> Unit,
    onAdjustSpellSlot: (Int) -> Unit,
    onShortRest: () -> Unit,
    onLongRest: () -> Unit,
    onLevelUp: (AbilityStat) -> Unit,
    isTestModeEnabled: Boolean = false,
    onSaveNpc: (originalName: String?, updated: NpcEntry) -> Unit = { _, _ -> },
    onDeleteNpc: (String) -> Unit = {},
    onSaveQuest: (originalTitle: String?, updated: QuestEntry) -> Unit = { _, _ -> },
    onDeleteQuest: (String) -> Unit = {},
    onSaveLocation: (originalName: String?, updated: LocationEntry) -> Unit = { _, _ -> },
    onDeleteLocation: (String) -> Unit = {},
    onUpdateCombatState: (CombatState) -> Unit = {},
    onUpdateCharacterTestStats: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onUpdateCharacterProfileTest: (CharacterStats, List<String>, List<String>, String) -> Unit = { _, _, _, _ -> },
    onSaveInventoryItem: (Long?, String, String, ItemCategory, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onToggleAbilityCooldown: (String) -> Unit = {},
    onToggleAbilityRestType: (String) -> Unit = {},
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val safeTab = selectedTab.coerceIn(0, 3)
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PrimaryTabRow(
                selectedTabIndex = safeTab,
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.weight(1f)
            ) {
                Tab(
                    selected = safeTab == 0,
                    onClick = { onSelectTab(0) },
                    modifier = Modifier.testTag("drawer_tab_character"),
                    text = {
                        Text(
                            "Karakter",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
                Tab(
                    selected = safeTab == 1,
                    onClick = { onSelectTab(1) },
                    modifier = Modifier.testTag("drawer_tab_quests"),
                    text = {
                        Text(
                            "Görevler",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
                Tab(
                    selected = safeTab == 2,
                    onClick = { onSelectTab(2) },
                    modifier = Modifier.testTag("drawer_tab_people"),
                    text = {
                        Text(
                            "Kişiler",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
                Tab(
                    selected = safeTab == 3,
                    onClick = { onSelectTab(3) },
                    modifier = Modifier.testTag("drawer_tab_combat"),
                    text = {
                        Text(
                            text = if (combat.isActive && combat.enemies.isNotEmpty()) "Savaş!" else "Savaş",
                            color = if (combat.isActive && combat.enemies.isNotEmpty()) VitalityCrimson else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
            }
            if (onClose != null) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_drawer_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Paneli kapat")
                }
            }
        }

        when (safeTab) {
            0 -> CharacterSheetPanel(
                character = character,
                inventory = inventory,
                onToggleEquip = onToggleEquip,
                onUseItem = onUseItem,
                onDropItem = onDropItem,
                onAdjustSpellSlot = onAdjustSpellSlot,
                onShortRest = onShortRest,
                onLongRest = onLongRest,
                onLevelUp = onLevelUp,
                isTestModeEnabled = isTestModeEnabled,
                onUpdateCharacterTestStats = onUpdateCharacterTestStats,
                onUpdateCharacterProfileTest = onUpdateCharacterProfileTest,
                onSaveInventoryItem = onSaveInventoryItem,
                onToggleAbilityCooldown = onToggleAbilityCooldown,
                onToggleAbilityRestType = onToggleAbilityRestType,
                onClose = null,
                modifier = Modifier.weight(1f)
            )
            1 -> QuestsPanel(
                quests = journal.quests,
                isTestModeEnabled = isTestModeEnabled,
                onSaveQuest = onSaveQuest,
                onDeleteQuest = onDeleteQuest,
                modifier = Modifier.weight(1f)
            )
            2 -> PeopleAndLocationsPanel(
                npcs = journal.npcs,
                locations = journal.locations,
                isTestModeEnabled = isTestModeEnabled,
                onSaveNpc = onSaveNpc,
                onDeleteNpc = onDeleteNpc,
                onSaveLocation = onSaveLocation,
                onDeleteLocation = onDeleteLocation,
                modifier = Modifier.weight(1f)
            )
            else -> CombatTrackerPanel(
                combat = combat,
                isTestModeEnabled = isTestModeEnabled,
                onUpdateCombatState = onUpdateCombatState,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuestsPanel(
    quests: List<QuestEntry>,
    isTestModeEnabled: Boolean = false,
    onSaveQuest: (originalTitle: String?, updated: QuestEntry) -> Unit = { _, _ -> },
    onDeleteQuest: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var questBeingEdited by remember { mutableStateOf<QuestEntry?>(null) }
    var showAddQuestDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("GÖREVLER (${quests.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (isTestModeEnabled) {
                OutlinedButton(
                    onClick = { showAddQuestDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CriticalGold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Görev Ekle", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                }
            }
        }
        if (quests.isEmpty()) {
            Text(
                "Henüz kaydedilmiş bir görev yok. Hikâye ilerledikçe AI otomatik ekleyecek.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            quests.forEach { quest ->
                val color = when (quest.status) {
                    QuestStatus.ACTIVE -> CriticalGold
                    QuestStatus.COMPLETED -> ExperienceEmerald
                    QuestStatus.FAILED -> VitalityCrimson
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(quest.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.14f)) {
                                Text(
                                    quest.status.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (isTestModeEnabled) {
                                IconButton(onClick = { questBeingEdited = quest }) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "${quest.title} görevini düzenle",
                                        tint = CriticalGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (quest.summary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(quest.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showAddQuestDialog) {
        QuestEditDialog(
            initialQuest = null,
            onSave = onSaveQuest,
            onDelete = null,
            onDismiss = { showAddQuestDialog = false }
        )
    }
    questBeingEdited?.let { editing ->
        QuestEditDialog(
            initialQuest = editing,
            onSave = onSaveQuest,
            onDelete = onDeleteQuest,
            onDismiss = { questBeingEdited = null }
        )
    }
}

@Composable
private fun PeopleAndLocationsPanel(
    npcs: List<NpcEntry>,
    locations: List<LocationEntry>,
    isTestModeEnabled: Boolean = false,
    onSaveNpc: (originalName: String?, updated: NpcEntry) -> Unit = { _, _ -> },
    onDeleteNpc: (String) -> Unit = {},
    onSaveLocation: (originalName: String?, updated: LocationEntry) -> Unit = { _, _ -> },
    onDeleteLocation: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var npcBeingEdited by remember { mutableStateOf<NpcEntry?>(null) }
    var showAddNpcDialog by remember { mutableStateOf(false) }
    var locationBeingEdited by remember { mutableStateOf<LocationEntry?>(null) }
    var showAddLocationDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("TANINAN KİŞİLER (${npcs.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (isTestModeEnabled) {
                OutlinedButton(
                    onClick = { showAddNpcDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("test_add_npc_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CriticalGold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kişi Ekle", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                }
            }
        }
        if (npcs.isEmpty()) {
            Text("Henüz tanışılan önemli bir kişi yok.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            npcs.forEach { npc ->
                val relLabel = npc.relationshipLabel.ifBlank { npc.attitude.displayName }
                val score = npc.relationshipScore.coerceIn(0, 100)
                val lowerLabel = relLabel.lowercase()
                val relColor = when {
                    listOf("aşk", "sevgi", "tutku", "hayran").any { it in lowerLabel } -> CriticalGold
                    score >= 70 -> ExperienceEmerald
                    score <= 35 || npc.attitude == NpcAttitude.HOSTILE -> VitalityCrimson
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, relColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(npc.name, style = MaterialTheme.typography.titleSmall)
                                if (npc.role.isNotBlank()) {
                                    Text(npc.role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = relColor.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, relColor.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "$relLabel • $score",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = relColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (isTestModeEnabled) {
                                IconButton(
                                    onClick = { npcBeingEdited = npc },
                                    modifier = Modifier.testTag("edit_npc_${npc.name}")
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "${npc.name} ilişkisini düzenle",
                                        tint = CriticalGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        LinearProgressIndicator(
                            progress = { score / 100f },
                            color = relColor,
                            trackColor = relColor.copy(alpha = 0.16f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tutum: ${npc.attitude.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$score / 100",
                                style = MaterialTheme.typography.labelSmall,
                                color = relColor
                            )
                        }
                        if (npc.appearance.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Face,
                                    contentDescription = "Görünüm",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp).padding(top = 2.dp)
                                )
                                Text(
                                    text = npc.appearance,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (npc.voiceStyle.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = "Konuşma tarzı",
                                    tint = CriticalGold,
                                    modifier = Modifier.size(14.dp).padding(top = 2.dp)
                                )
                                Text(
                                    text = npc.voiceStyle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (npc.note.isNotBlank()) {
                            Text(npc.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (npc.history.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "İLİŞKİ GEÇMİŞİ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                npc.history.takeLast(4).reversed().forEach { ev ->
                                    val deltaColor = when {
                                        ev.delta > 0 -> ExperienceEmerald
                                        ev.delta < 0 -> VitalityCrimson
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (ev.delta != 0) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = deltaColor.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = if (ev.delta > 0) "+${ev.delta}" else "${ev.delta}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = deltaColor,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ev.summary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (ev.sceneTitle.isNotBlank()) {
                                                Text(
                                                    text = ev.sceneTitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("KEŞFEDİLEN MEKÂNLAR (${locations.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(
                onClick = { showAddLocationDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_location_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Mekân Ekle", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (locations.isEmpty()) {
            Text("Henüz keşfedilen bir mekân yok.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                locations.forEach { loc ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SlateElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isTestModeEnabled) CriticalGold.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { locationBeingEdited = loc }
                            .testTag("location_card_${loc.name}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = loc.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { locationBeingEdited = loc },
                                    modifier = Modifier.testTag("edit_location_${loc.name}")
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "${loc.name} notunu düzenle",
                                        tint = if (isTestModeEnabled) CriticalGold else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (loc.typeOrOwner.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = loc.typeOrOwner,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (loc.note.isNotBlank()) {
                                Text(
                                    text = loc.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (loc.typeOrOwner.isBlank()) {
                                Text(
                                    text = "Türü, sahibi veya ipucu notu eklemek için dokun",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showAddNpcDialog) {
        NpcEditDialog(
            initialNpc = null,
            onSave = onSaveNpc,
            onDelete = null,
            onDismiss = { showAddNpcDialog = false }
        )
    }
    npcBeingEdited?.let { editing ->
        NpcEditDialog(
            initialNpc = editing,
            onSave = onSaveNpc,
            onDelete = onDeleteNpc,
            onDismiss = { npcBeingEdited = null }
        )
    }

    if (showAddLocationDialog) {
        LocationEditDialog(
            initialLocation = null,
            isTestModeEnabled = isTestModeEnabled,
            onSave = onSaveLocation,
            onDelete = null,
            onDismiss = { showAddLocationDialog = false }
        )
    }
    locationBeingEdited?.let { editing ->
        LocationEditDialog(
            initialLocation = editing,
            isTestModeEnabled = isTestModeEnabled,
            onSave = onSaveLocation,
            onDelete = onDeleteLocation,
            onDismiss = { locationBeingEdited = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CombatTrackerPanel(
    combat: CombatState,
    isTestModeEnabled: Boolean = false,
    onUpdateCombatState: (CombatState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showAddEnemyDialog by remember { mutableStateOf(false) }
    var editingEnemyIndex by remember { mutableStateOf<Int?>(null) }
    var showInitiativeDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isTestModeEnabled) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CriticalGold.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SAVAŞ YÖNETİMİ (TEST)", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateCombatState(combat.copy(isActive = !combat.isActive)) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(
                                text = if (combat.isActive) "Savaşı Bitir" else "Savaş Başlat",
                                style = MaterialTheme.typography.labelSmall,
                                color = CriticalGold
                            )
                        }
                        OutlinedButton(
                            onClick = { showAddEnemyDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CriticalGold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Düşman Ekle", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                        }
                    }
                    OutlinedButton(
                        onClick = { showInitiativeDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp), tint = CriticalGold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tur & İnisiyatif Sırasını Düzenle", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                    }
                }
            }
        }

        if (!combat.isActive && combat.enemies.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Aktif Savaş Yok", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Bir çatışma başladığında düşmanlar, AC değerleri, HP çubukları ve inisiyatif sırası burada otomatik görünür.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VitalityCrimson.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, VitalityCrimson.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (combat.isActive) "Savaş Turu" else "Savaş (Pasif)", style = MaterialTheme.typography.titleSmall, color = VitalityCrimson)
                    Text("TUR ${combat.round}", style = MaterialTheme.typography.labelMedium, color = VitalityCrimson)
                }
            }

            if (combat.initiativeOrder.isNotEmpty()) {
                Text("İNİSİYATİF SIRASI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    combat.initiativeOrder.forEachIndexed { idx, actor ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Text(
                                "${idx + 1}. $actor",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Text("DÜŞMANLAR (${combat.enemies.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            combat.enemies.forEachIndexed { idx, enemy ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(enemy.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text("AC ${enemy.ac}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            if (isTestModeEnabled) {
                                IconButton(onClick = { editingEnemyIndex = idx }) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "${enemy.name} düşmanını düzenle",
                                        tint = CriticalGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (enemy.hpCurrent.toFloat() / enemy.hpMax.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            color = VitalityCrimson,
                            trackColor = VitalityCrimson.copy(alpha = 0.2f),
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(enemy.status.ifBlank { "Sağlam" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${enemy.hpCurrent}/${enemy.hpMax} HP", style = MaterialTheme.typography.labelSmall, color = VitalityCrimson)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Mesafe:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CombatRange.entries.forEach { range ->
                                val selected = enemy.rangeBand == range
                                val chipColor = when (range) {
                                    CombatRange.NEAR -> VitalityCrimson
                                    CombatRange.MID -> CriticalGold
                                    CombatRange.FAR -> ExperienceEmerald
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) chipColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) chipColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val updatedList = combat.enemies.toMutableList()
                                            updatedList[idx] = enemy.copy(rangeBand = range)
                                            onUpdateCombatState(combat.copy(enemies = updatedList))
                                        }
                                        .testTag("enemy_range_${idx}_${range.name}")
                                ) {
                                    Text(
                                        text = range.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) chipColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showAddEnemyDialog) {
        CombatEnemyEditDialog(
            initialEnemy = null,
            onSave = { newEnemy ->
                onUpdateCombatState(
                    combat.copy(
                        isActive = true,
                        enemies = combat.enemies + newEnemy
                    )
                )
            },
            onDelete = null,
            onDismiss = { showAddEnemyDialog = false }
        )
    }

    editingEnemyIndex?.let { idx ->
        val current = combat.enemies.getOrNull(idx)
        if (current != null) {
            CombatEnemyEditDialog(
                initialEnemy = current,
                onSave = { updated ->
                    val list = combat.enemies.toMutableList()
                    list[idx] = updated
                    onUpdateCombatState(combat.copy(enemies = list))
                },
                onDelete = {
                    val list = combat.enemies.toMutableList()
                    list.removeAt(idx)
                    onUpdateCombatState(combat.copy(enemies = list))
                },
                onDismiss = { editingEnemyIndex = null }
            )
        } else {
            editingEnemyIndex = null
        }
    }

    if (showInitiativeDialog) {
        CombatInitiativeEditDialog(
            round = combat.round,
            initiativeOrder = combat.initiativeOrder,
            onSave = { newRound, newOrder ->
                onUpdateCombatState(combat.copy(round = newRound, initiativeOrder = newOrder))
            },
            onDismiss = { showInitiativeDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckpointsBranchSheet(
    checkpoints: List<CheckpointEntity>,
    onRestore: (CheckpointEntity) -> Unit,
    onBranch: (CheckpointEntity) -> Unit,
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
            Text("Zaman Çizelgesi & Dallandırma", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Önceki bir kontrol noktasına geri dönebilir veya orijinal hikâyeyi bozmadan o noktadan yeni bir dal (paralel macera) açabilirsin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (checkpoints.isEmpty()) {
                Text(
                    text = "Henüz kayıtlı bir kontrol noktası yok. Yeni hamleler yaptıkça otomatik eklenecek.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                checkpoints.forEach { cp ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SlateElevated,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(cp.label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onRestore(cp) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Geri Dön", style = MaterialTheme.typography.labelLarge)
                                }
                                Button(
                                    onClick = { onBranch(cp) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Dallandır", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
