package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiProviderConfigState
import com.example.data.ai.AiUsageSnapshot
import com.example.data.local.CampaignWithCharacter
import com.example.data.settings.ReaderAndAudioSettings
import com.example.domain.model.AmbientSoundscape
import com.example.domain.model.ReadingFontStyle
import com.example.domain.model.StoryTone
import com.example.domain.model.UniverseType
import com.example.ui.components.FacetedD20Emblem
import com.example.ui.components.SettingsSheet
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.VitalityCrimson
import kotlinx.coroutines.launch

private enum class CampaignSortMode(val label: String) {
    LAST_PLAYED("Son Oynanan"),
    NEWEST("En Yeni"),
    NAME("İsim"),
    LEVEL("Seviye")
}

@Composable
fun HomeScreen(
    campaigns: List<CampaignWithCharacter>,
    aiUsage: AiUsageSnapshot = AiUsageSnapshot(),
    aiProviderConfig: AiProviderConfigState = AiProviderConfigState(),
    isTestModeEnabled: Boolean = false,
    readerAndAudioSettings: ReaderAndAudioSettings = ReaderAndAudioSettings(),
    onToggleTestMode: (Boolean) -> Unit = {},
    onSetAutoRead: (Boolean) -> Unit = {},
    onSetSpeechRate: (Float) -> Unit = {},
    onSetVoiceName: (String) -> Unit = {},
    onSetFontScale: (Float) -> Unit = {},
    onSetFontStyle: (ReadingFontStyle) -> Unit = {},
    onSetDiceHaptics: (Boolean) -> Unit = {},
    onSetDiceSound: (Boolean) -> Unit = {},
    onSetAmbientSoundscape: (AmbientSoundscape) -> Unit = {},
    onSetAmbientVolume: (Float) -> Unit = {},
    onOpenAiConfig: () -> Unit = {},
    onNewAdventure: () -> Unit,
    onOpenCampaign: (Long) -> Unit,
    onDeleteCampaign: (Long) -> Unit,
    onRenameCampaign: (Long, String) -> Unit = { _, _ -> },
    onDuplicateCampaign: (Long) -> Unit = {}
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var campaignToDelete by remember { mutableStateOf<CampaignWithCharacter?>(null) }
    var campaignToRename by remember { mutableStateOf<CampaignWithCharacter?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(CampaignSortMode.LAST_PLAYED) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var bannerDismissed by remember { mutableStateOf(false) }

    val filteredCampaigns = remember(campaigns, searchQuery, sortMode) {
        val q = searchQuery.trim().lowercase()
        val matched = if (q.isBlank()) {
            campaigns
        } else {
            campaigns.filter { item ->
                item.campaign.title.lowercase().contains(q) ||
                    item.campaign.currentSceneTitle.lowercase().contains(q) ||
                    item.character?.name?.lowercase()?.contains(q) == true ||
                    item.character?.characterClass?.lowercase()?.contains(q) == true
            }
        }
        when (sortMode) {
            CampaignSortMode.LAST_PLAYED -> matched.sortedByDescending { it.campaign.lastPlayedAt }
            CampaignSortMode.NEWEST -> matched.sortedByDescending { it.campaign.createdAt }
            CampaignSortMode.NAME -> matched.sortedBy { it.campaign.title.lowercase() }
            CampaignSortMode.LEVEL -> matched.sortedByDescending { it.character?.level ?: 0 }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(300.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        FacetedD20Emblem(
                            size = 42.dp,
                            numberText = "20",
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text("Kadim Zar", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Masaüstü FRP Stüdyosu",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(14.dp))

                    NavigationDrawerItem(
                        label = { Text("Maceralar", style = MaterialTheme.typography.titleSmall) },
                        selected = true,
                        onClick = { scope.launch { drawerState.close() } },
                        icon = { Icon(Icons.Rounded.MenuBook, contentDescription = null) },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("drawer_home_item")
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val isProviderReady = aiProviderConfig.isProviderReady()
                    NavigationDrawerItem(
                        label = {
                            Column {
                                Text("AI Sağlayıcı, Model & Kota", style = MaterialTheme.typography.titleSmall)
                                val drawerSummary = when {
                                    aiUsage.quotaErrorsToday > 0 ->
                                        "${aiProviderConfig.activeStatusSummary()} • ${aiUsage.quotaErrorsToday} uyarı"
                                    else -> aiProviderConfig.activeStatusSummary()
                                }
                                Text(
                                    text = drawerSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        aiUsage.quotaErrorsToday > 0 -> VitalityCrimson
                                        !isProviderReady -> CriticalGold
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onOpenAiConfig()
                        },
                        icon = {
                            Icon(
                                Icons.Rounded.DataUsage,
                                contentDescription = null,
                                tint = when {
                                    aiUsage.quotaErrorsToday > 0 -> VitalityCrimson
                                    !isProviderReady -> CriticalGold
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        modifier = Modifier.testTag("drawer_ai_quota_item")
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    NavigationDrawerItem(
                        label = {
                            Column {
                                Text("Ayarlar", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (isTestModeEnabled) "Test Modu Açık" else "Test modu ve tercihler",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isTestModeEnabled) CriticalGold else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showSettingsSheet = true
                        },
                        icon = {
                            Icon(
                                Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = if (isTestModeEnabled) CriticalGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.testTag("drawer_settings_item")
                    )
                }
            }
        }
    ) {
        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.navigationBars,
            floatingActionButton = {
                if (campaigns.isNotEmpty()) {
                    ExtendedFloatingActionButton(
                        onClick = onNewAdventure,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = "Yeni macera") },
                        text = { Text("Yeni Macera", style = MaterialTheme.typography.labelLarge) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("new_adventure_fab")
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                                ObsidianVoid,
                                ObsidianVoid
                            )
                        )
                    )
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = 20.dp)
                ) {
                    Spacer(modifier = Modifier.height(44.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SlateElevated,
                            border = BorderStroke(
                                1.dp,
                                if (isTestModeEnabled) CriticalGold.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("home_hamburger_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Menüyü aç",
                                    tint = if (isTestModeEnabled) CriticalGold else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        FacetedD20Emblem(
                            size = 46.dp,
                            numberText = "20",
                            accentColor = MaterialTheme.colorScheme.primary
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kadim Zar",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Yapay zekâ destekli FRP masan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isTestModeEnabled) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CriticalGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showSettingsSheet = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Build,
                                        contentDescription = "Test modu açık",
                                        tint = CriticalGold,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text("TEST", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (!aiProviderConfig.isProviderReady() && !bannerDismissed) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CriticalGold.copy(alpha = 0.11f),
                            border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                                .testTag("byok_setup_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = CriticalGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Kendi AI Anahtarını Bağla (BYOK)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CriticalGold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { bannerDismissed = true },
                                        modifier = Modifier.testTag("dismiss_byok_banner_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Uyarıyı gizle",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Oyun Yöneticisi için Google Gemini, OpenAI, Anthropic Claude veya OpenAI-Uyumlu (OpenRouter, Groq, Ollama) anahtarını cihazına kaydet ve modelini seç.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = onOpenAiConfig,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_byok_setup_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Anahtar & Model Seç", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    if (campaigns.isEmpty()) {
                        EmptyCampaignState(
                            onNewAdventure = onNewAdventure,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    } else {
                        if (campaigns.size >= 2 || searchQuery.isNotBlank()) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Macera, karakter veya sahne ara…", style = MaterialTheme.typography.bodySmall) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    if (searchQuery.isNotBlank()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Aramayı temizle", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("campaign_search_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CampaignSortMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = sortMode == mode,
                                        onClick = { sortMode = mode },
                                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        Text(
                            text = "KAYITLI MACERALAR (${filteredCampaigns.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (filteredCampaigns.isEmpty()) {
                            Text(
                                text = "Aramana uyan bir macera bulunamadı.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = 96.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(
                                    items = filteredCampaigns,
                                    key = { it.campaign.id }
                                ) { item ->
                                    CampaignCard(
                                        data = item,
                                        onClick = { onOpenCampaign(item.campaign.id) },
                                        onRenameClick = { campaignToRename = item },
                                        onDuplicateClick = { onDuplicateCampaign(item.campaign.id) },
                                        onDeleteClick = { campaignToDelete = item }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    campaignToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { campaignToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Macerayı Sil",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Text(
                    text = "\"${target.campaign.title}\" ve tüm karakter/hikâye kayıtları cihazdan kalıcı olarak silinecek.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCampaign(target.campaign.id)
                        campaignToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_campaign_button")
                ) {
                    Text("Sil", color = VitalityCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { campaignToDelete = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }

    campaignToRename?.let { target ->
        var newTitle by remember(target) { mutableStateOf(target.campaign.title) }
        AlertDialog(
            onDismissRequest = { campaignToRename = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Macerayı Yeniden Adlandır", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Yeni Başlık") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            onRenameCampaign(target.campaign.id, newTitle)
                            campaignToRename = null
                        }
                    },
                    enabled = newTitle.isNotBlank()
                ) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { campaignToRename = null }) { Text("Vazgeç") }
            }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            isTestModeEnabled = isTestModeEnabled,
            readerAndAudioSettings = readerAndAudioSettings,
            aiUsage = aiUsage,
            aiProviderConfig = aiProviderConfig,
            onToggleTestMode = onToggleTestMode,
            onSetAutoRead = onSetAutoRead,
            onSetSpeechRate = onSetSpeechRate,
            onSetVoiceName = onSetVoiceName,
            onSetFontScale = onSetFontScale,
            onSetFontStyle = onSetFontStyle,
            onSetDiceHaptics = onSetDiceHaptics,
            onSetDiceSound = onSetDiceSound,
            onSetAmbientSoundscape = onSetAmbientSoundscape,
            onSetAmbientVolume = onSetAmbientVolume,
            onOpenAiQuota = {
                showSettingsSheet = false
                onOpenAiConfig()
            },
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun EmptyCampaignState(
    onNewAdventure: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FacetedD20Emblem(
                    size = 92.dp,
                    numberText = "20",
                    accentColor = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Kaderin İlk Zarını At",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Kendi evrenini seç, karakterini tek cümlelik metinden AI ile üret ya da elle tasarla. Tüm hikâye ve zar kayıtların yalnızca cihazında saklanır.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onNewAdventure,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_first_adventure_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Yeni Macera Başlat",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(60.dp))
    }
}

@Composable
private fun CampaignCard(
    data: CampaignWithCharacter,
    onClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val universe = UniverseType.fromName(data.campaign.universeType)
    val tone = StoryTone.fromName(data.campaign.storyTone)
    val char = data.character
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("campaign_card_${data.campaign.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = universe.accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = universe.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = universe.accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tone.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("campaign_menu_${data.campaign.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Macera seçenekleri",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Yeniden Adlandır") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onRenameClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Kopyala") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onDuplicateClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sil", color = VitalityCrimson) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = VitalityCrimson) },
                            onClick = {
                                menuExpanded = false
                                onDeleteClick()
                            }
                        )
                    }
                }
            }

            if (char != null) {
                Text(
                    text = char.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val pathPart = char.subclassPath.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                Text(
                    text = "${char.race} • Sv.${char.level} ${char.characterClass}$pathPart",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { (char.hpCurrent.toFloat() / char.hpMax.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = VitalityCrimson,
                        trackColor = VitalityCrimson.copy(alpha = 0.2f),
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                    )
                    Text(
                        text = "${char.hpCurrent}/${char.hpMax} HP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    text = data.campaign.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Sahne: ${data.campaign.currentSceneTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = universe.accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Maceraya devam et",
                    tint = universe.accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
