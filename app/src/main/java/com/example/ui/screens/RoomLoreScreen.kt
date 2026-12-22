package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CampaignEntity
import com.example.data.repository.JsonListCodec
import com.example.domain.model.StoryTone
import com.example.domain.model.UniverseType
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomLoreScreen(
    campaign: CampaignEntity,
    isTestModeEnabled: Boolean,
    isSummarizingChapter: Boolean = false,
    chapterSummaryStatus: String? = null,
    onGenerateChapterSummary: () -> Unit = {},
    onDeleteChapterSummary: (Int) -> Unit = {},
    onSaveLoreAndSecrets: (roomPremise: String, storySummary: String, dmSecretNotes: String) -> Unit,
    onSavePlayerNotes: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val universe = remember(campaign.universeType) { UniverseType.fromName(campaign.universeType) }
    val tone = remember(campaign.storyTone) { StoryTone.fromName(campaign.storyTone) }
    val chapters = remember(campaign.chapterSummariesJson) { JsonListCodec.decodeChapterSummaries(campaign.chapterSummariesJson) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showPlayerNotesDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Oda Kurgusu",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = campaign.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("room_lore_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Oyun masasına dön")
                    }
                },
                actions = {
                    if (isTestModeEnabled) {
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("edit_room_lore_top_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Kurguyu ve gizli notları düzenle",
                                tint = CriticalGold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianVoid)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Universe & Tone Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, universe.accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = universe.accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "EVREN & TON",
                                style = MaterialTheme.typography.labelSmall,
                                color = universe.accentColor
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = universe.accentColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = universe.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = universe.accentColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = tone.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        val worldGuide = if (universe == UniverseType.CUSTOM && campaign.customUniverseDesc.isNotBlank()) {
                            campaign.customUniverseDesc
                        } else {
                            universe.promptGuidance
                        }
                        Text(
                            text = worldGuide,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Aktif Sahne: ${campaign.currentSceneTitle}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // DM's Room Premise Card (Visible to all players)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "DM'İN ODA KURGUSU",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val premiseText = campaign.roomPremise.ifBlank {
                            "Bu oda için DM kurgusu bir sonraki sahne akışında otomatik oluşacak."
                        }
                        Text(
                            text = premiseText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (campaign.roomPremise.isNotBlank()) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Story Summary Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "GÜNCEL HİKÂYE ÖZETİ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = campaign.storySummary.ifBlank { "Macera henüz yeni başlıyor." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Chronicle / Chapter Summaries Card (Long-Term Memory)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chronicle_chapters_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HistoryEdu,
                                    contentDescription = "Kronik ve bölüm özetleri",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "KRONİK & BÖLÜM ÖZETLERİ (${chapters.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (chapters.isEmpty()) {
                            Text(
                                text = "Macera ilerledikçe (her ~12 sahne kaydında bir) otomatik bölüm özeti oluşturulur ve DM hafızasında tutulur. İstersen aşağıdan elle de özet çıkarabilirsin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            chapters.forEach { chapter ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SlateElevated,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Bölüm ${chapter.chapterNumber}: ${chapter.title}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isTestModeEnabled) {
                                                IconButton(
                                                    onClick = { onDeleteChapterSummary(chapter.chapterNumber) }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.DeleteOutline,
                                                        contentDescription = "Bölüm özetini sil",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = chapter.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        if (!chapterSummaryStatus.isNullOrBlank()) {
                            Text(
                                text = chapterSummaryStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onGenerateChapterSummary,
                            enabled = !isSummarizingChapter,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("generate_chapter_summary_button")
                        ) {
                            if (isSummarizingChapter) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Özetleniyor…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Yeni Bölüm Özeti Çıkar", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Player Personal Notes Card (visible & editable by all players, NOT sent as DM secret)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_personal_notes_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = "Kişisel notlar",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "KİŞİSEL NOTLARIM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = campaign.playerNotes.ifBlank {
                                "İpuçları, teorilerin veya hatırlamak istediğin detaylar için kendi özel defterin. DM bu notları değiştirmez."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (campaign.playerNotes.isNotBlank()) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showPlayerNotesDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("edit_player_notes_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (campaign.playerNotes.isBlank()) "Not Ekle" else "Notlarımı Düzenle",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // DM Secret Notes Card — ONLY visible & editable when global Test Mode is ON
                if (isTestModeEnabled) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = CriticalGold.copy(alpha = 0.08f),
                        border = BorderStroke(1.5.dp, CriticalGold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dm_secret_notes_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Gizli DM notları",
                                        tint = CriticalGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "DM GİZLİ NOTLARI (TEST MODU)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CriticalGold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CriticalGold.copy(alpha = 0.18f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Build, contentDescription = null, tint = CriticalGold, modifier = Modifier.size(11.dp))
                                        Text("TEST", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                                    }
                                }
                            }
                            Text(
                                text = campaign.dmSecretNotes.ifBlank {
                                    "Henüz gizli DM notu yok. Bir sonraki turda AI oluşturur ya da aşağıdan kendin yazabilirsin."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (campaign.dmSecretNotes.isNotBlank()) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("edit_dm_secret_notes_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, tint = CriticalGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kurgu ve Gizli Notları Düzenle", style = MaterialTheme.typography.labelLarge, color = CriticalGold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    if (showEditDialog && isTestModeEnabled) {
        RoomLoreEditDialog(
            initialPremise = campaign.roomPremise,
            initialSummary = campaign.storySummary,
            initialSecrets = campaign.dmSecretNotes,
            onSave = onSaveLoreAndSecrets,
            onDismiss = { showEditDialog = false }
        )
    }

    if (showPlayerNotesDialog) {
        PlayerNotesEditDialog(
            initialNotes = campaign.playerNotes,
            onSave = onSavePlayerNotes,
            onDismiss = { showPlayerNotesDialog = false }
        )
    }
}

@Composable
private fun PlayerNotesEditDialog(
    initialNotes: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var notes by remember(initialNotes) { mutableStateOf(initialNotes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Kişisel Notlarım", style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notların (yalnızca bu cihazda saklanır)") },
                minLines = 5,
                maxLines = 12,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_notes_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(notes)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_player_notes_button")
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
private fun RoomLoreEditDialog(
    initialPremise: String,
    initialSummary: String,
    initialSecrets: String,
    onSave: (roomPremise: String, storySummary: String, dmSecretNotes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var premise by remember(initialPremise) { mutableStateOf(initialPremise) }
    var summary by remember(initialSummary) { mutableStateOf(initialSummary) }
    var secrets by remember(initialSecrets) { mutableStateOf(initialSecrets) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Kurgu & Gizli Notlar (Test)",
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
                    value = premise,
                    onValueChange = { premise = it },
                    label = { Text("Oda Kurgusu (Oyuncuya Açık)") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_room_premise_input")
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Güncel Hikâye Özeti") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = secrets,
                    onValueChange = { secrets = it },
                    label = { Text("DM Gizli Notları (Sadece DM & Test Modu)") },
                    minLines = 3,
                    maxLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_dm_secret_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(premise, summary, secrets)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_room_lore_edit_button")
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}
