package com.example.ui.screens

import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.AiFailureCategory
import com.example.data.local.CharacterEntity
import com.example.data.local.CheckpointEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.StoryEntryEntity
import com.example.data.repository.JsonListCodec
import com.example.data.repository.toStats
import com.example.domain.model.ItemCategory
import com.example.domain.model.ReadingFontStyle
import com.example.domain.model.StoryRole
import com.example.domain.rules.RpgRulesEngine
import com.example.ui.components.AmbientSoundPlayer
import com.example.ui.components.CompactCombatStrip
import com.example.ui.components.DiceResultEditDialog
import com.example.ui.components.DiceRollDialog
import com.example.ui.components.FreeDiceRollerSheet
import com.example.ui.components.PendingRollCard
import com.example.ui.components.ReaderAudioSettingsSheet
import com.example.ui.components.StoryTextEditDialog
import com.example.ui.components.TabbedGameDrawerPanel
import com.example.ui.components.TtsVoiceOption
import com.example.ui.theme.CriticalGold
import com.example.ui.theme.ExperienceEmerald
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.ManaSlateBlue
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.VitalityCrimson
import com.example.ui.viewmodel.GameSessionViewModel
import com.example.ui.viewmodel.TurnAiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameTableScreen(
    viewModel: GameSessionViewModel,
    onBackHome: () -> Unit,
    onOpenBranchedCampaign: (Long) -> Unit = {},
    onOpenAiConfig: () -> Unit = {}
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var speakingEntryId by remember { mutableStateOf<Long?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var availableVoices by remember { mutableStateOf<List<TtsVoiceOption>>(emptyList()) }

    val tts = remember(context) {
        var engineRef: TextToSpeech? = null
        val engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val trLocale = Locale.forLanguageTag("tr-TR")
                val result = engineRef?.setLanguage(trLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engineRef?.language = Locale.getDefault()
                }
                val loadedVoices = runCatching {
                    val all = engineRef?.voices.orEmpty()
                    val trVoices = all.filter { it.locale?.language.equals("tr", ignoreCase = true) }
                    val source = trVoices.ifEmpty { all.filter { it.locale?.language == Locale.getDefault().language } }
                    source.sortedBy { it.name }.mapIndexed { idx, v ->
                        val localTag = if (v.isNetworkConnectionRequired) "Çevrimiçi" else "Yerel"
                        TtsVoiceOption(id = v.name, label = "Ses ${idx + 1} ($localTag)")
                    }
                }.getOrDefault(emptyList())
                mainHandler.post {
                    availableVoices = loadedVoices
                    ttsReady = true
                }
            }
        }
        engineRef = engine
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                mainHandler.post { speakingEntryId = null }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post { speakingEntryId = null }
            }
        })
        engine
    }

    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    BackHandler { onBackHome() }

    val campaign by viewModel.campaign.collectAsStateWithLifecycle()
    val character by viewModel.character.collectAsStateWithLifecycle()
    val inventory by viewModel.inventory.collectAsStateWithLifecycle()
    val entries by viewModel.storyEntries.collectAsStateWithLifecycle()
    val checkpoints by viewModel.checkpoints.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val diceOverlay by viewModel.diceOverlay.collectAsStateWithLifecycle()
    val lastFreeRoll by viewModel.lastFreeRoll.collectAsStateWithLifecycle()
    val playerInput by viewModel.playerInput.collectAsStateWithLifecycle()
    val isTestModeEnabled by viewModel.isTestModeEnabled.collectAsStateWithLifecycle()
    val readerSettings by viewModel.readerAndAudioSettings.collectAsStateWithLifecycle()
    val isSummarizingChapter by viewModel.isSummarizingChapter.collectAsStateWithLifecycle()
    val chapterSummaryStatus by viewModel.chapterSummaryStatus.collectAsStateWithLifecycle()

    val ambientPlayer = remember { AmbientSoundPlayer() }
    val latestReaderSettings by rememberUpdatedState(readerSettings)
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(readerSettings.ambientSoundscape, readerSettings.ambientVolume) {
        ambientPlayer.update(readerSettings.ambientSoundscape, readerSettings.ambientVolume)
    }

    DisposableEffect(lifecycleOwner, ambientPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> ambientPlayer.stop()
                Lifecycle.Event.ON_RESUME -> ambientPlayer.update(
                    latestReaderSettings.ambientSoundscape,
                    latestReaderSettings.ambientVolume
                )
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            ambientPlayer.release()
        }
    }

    var showDrawerSheet by remember { mutableStateOf(false) }
    var selectedDrawerTab by remember { mutableIntStateOf(0) }
    var showFreeDiceSheet by remember { mutableStateOf(false) }
    var showRoomLoreScreen by remember { mutableStateOf(false) }
    var showReaderSettingsSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showUndoConfirmDialog by remember { mutableStateOf(false) }
    var pendingRestoreCheckpoint by remember { mutableStateOf<CheckpointEntity?>(null) }
    var pendingBranchCheckpoint by remember { mutableStateOf<CheckpointEntity?>(null) }
    var showRegenerateConfirmDialog by remember { mutableStateOf(false) }
    var gmEntryBeingEdited by remember { mutableStateOf<StoryEntryEntity?>(null) }
    var diceEntryBeingEdited by remember { mutableStateOf<StoryEntryEntity?>(null) }

    val canUndo = !campaign?.lastUndoSnapshotJson.isNullOrBlank() && aiState !is TurnAiState.Loading
    val checkpointsBySeq = remember(checkpoints) { checkpoints.associateBy { it.sequenceIndex } }
    val lastPlayerEntryId = remember(entries) {
        entries.lastOrNull { StoryRole.fromName(it.role) == StoryRole.PLAYER }?.id
    }
    val lastGmEntry = remember(entries) {
        entries.lastOrNull { StoryRole.fromName(it.role) == StoryRole.GM }
    }
    val lastGmEntryId = lastGmEntry?.id

    val pendingRoll = remember(campaign?.pendingRollJson) { viewModel.pendingRollFromCampaign(campaign) }
    val suggestedActions = remember(campaign?.suggestedActionsJson) { viewModel.suggestedActionsFromCampaign(campaign) }
    val journal = remember(campaign?.journalJson) { viewModel.journalFromCampaign(campaign) }
    val combat = remember(campaign?.combatJson) { viewModel.combatFromCampaign(campaign) }
    val canLevelUp = character?.let { it.xp >= it.xpNextLevel && it.level < RpgRulesEngine.MAX_LEVEL } == true

    val speakEntry: (StoryEntryEntity) -> Unit = { entry ->
        if (ttsReady) {
            tts.stop()
            tts.setSpeechRate(readerSettings.ttsSpeechRate)
            if (readerSettings.ttsVoiceName.isNotBlank()) {
                runCatching {
                    tts.voices?.firstOrNull { it.name == readerSettings.ttsVoiceName }?.let { v ->
                        tts.voice = v
                    }
                }
            }
            speakingEntryId = entry.id
            tts.speak(entry.content, TextToSpeech.QUEUE_FLUSH, null, "entry_${entry.id}")
        }
    }

    val toggleSpeak: (StoryEntryEntity) -> Unit = { entry ->
        if (speakingEntryId == entry.id) {
            tts.stop()
            speakingEntryId = null
        } else {
            speakEntry(entry)
        }
    }

    // Track the initial GM entry so opening an existing adventure doesn't auto-read old messages.
    var initialGmSeeded by remember(viewModel.campaignId) { mutableStateOf(false) }
    var lastAutoReadGmId by remember(viewModel.campaignId) { mutableStateOf<Long?>(null) }
    LaunchedEffect(lastGmEntryId, ttsReady) {
        val currentId = lastGmEntryId ?: return@LaunchedEffect
        if (!initialGmSeeded) {
            initialGmSeeded = true
            lastAutoReadGmId = currentId
            return@LaunchedEffect
        }
        if (ttsReady && readerSettings.autoReadGmMessages && currentId != lastAutoReadGmId) {
            lastAutoReadGmId = currentId
            lastGmEntry?.let(speakEntry)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(entries.size, aiState, pendingRoll) {
        val targetIndex = (entries.size + (if (pendingRoll != null) 1 else 0) + (if (aiState !is TurnAiState.Idle) 1 else 0) - 1)
            .coerceAtLeast(0)
        if (entries.isNotEmpty() || aiState !is TurnAiState.Idle) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedLayout = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = ObsidianVoid,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = campaign?.currentSceneTitle?.ifBlank { "Oyun Masası" } ?: "Oyun Masası",
                                    style = MaterialTheme.typography.headlineSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                character?.let { ch ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${ch.name} · Sv.${ch.level} ${ch.characterClass}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isTestModeEnabled) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = CriticalGold.copy(alpha = 0.18f),
                                                border = BorderStroke(1.dp, CriticalGold.copy(alpha = 0.5f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Build, contentDescription = "Test modu", tint = CriticalGold, modifier = Modifier.size(10.dp))
                                                    Text("TEST", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onBackHome,
                                modifier = Modifier.testTag("game_back_home_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Ana salona dön")
                            }
                        },
                        actions = {
                            if (isExpandedLayout) {
                                IconButton(
                                    onClick = { showRoomLoreScreen = true },
                                    modifier = Modifier.testTag("open_room_lore_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoStories,
                                        contentDescription = "Oda kurgusu ve notlar",
                                        tint = if (isTestModeEnabled) CriticalGold else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { showReaderSettingsSheet = true },
                                    modifier = Modifier.testTag("open_reader_settings_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Tune,
                                        contentDescription = "Okuma ve ses ayarları",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = onOpenAiConfig,
                                    modifier = Modifier.testTag("open_ai_config_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.DataUsage,
                                        contentDescription = "AI sağlayıcı, model ve kota",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!isExpandedLayout) {
                                IconButton(
                                    onClick = { showDrawerSheet = true },
                                    modifier = Modifier.testTag("open_character_sheet_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (canLevelUp || (combat.isActive && combat.enemies.isNotEmpty())) {
                                                Badge(
                                                    containerColor = if (combat.isActive && combat.enemies.isNotEmpty()) VitalityCrimson else CriticalGold
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Person, contentDescription = "Karakter, görevler, kişiler ve savaş")
                                    }
                                }
                                Box {
                                    IconButton(
                                        onClick = { showOverflowMenu = true },
                                        modifier = Modifier.testTag("game_overflow_menu_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.MoreVert,
                                            contentDescription = "Diğer araçlar",
                                            tint = if (isTestModeEnabled) CriticalGold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Oda Kurgusu & Notlar") },
                                            leadingIcon = { Icon(Icons.Rounded.AutoStories, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showRoomLoreScreen = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Okuma & Ses Ayarları") },
                                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                showReaderSettingsSheet = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("AI Sağlayıcı, Model & Kota") },
                                            leadingIcon = { Icon(Icons.Rounded.DataUsage, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenAiConfig()
                                            }
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianVoid)
                    )
                },
                bottomBar = {
                    GameActionComposer(
                        playerInput = playerInput,
                        suggestedActions = if (pendingRoll == null) suggestedActions else emptyList(),
                        character = character,
                        inventory = inventory,
                        isLoading = aiState is TurnAiState.Loading,
                        isFallen = character?.hpCurrent == 0,
                        onInputChange = viewModel::updatePlayerInput,
                        onSendAction = { viewModel.sendPlayerAction() },
                        onSuggestionClick = { viewModel.sendPlayerAction(it) },
                        onOpenFreeDiceClick = { showFreeDiceSheet = true }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    character?.let { ch ->
                        CompactHudStrip(
                            character = ch,
                            canLevelUp = canLevelUp,
                            onClick = {
                                selectedDrawerTab = 0
                                if (!isExpandedLayout) showDrawerSheet = true
                            }
                        )
                    }

                    CompactCombatStrip(
                        combat = combat,
                        onOpenCombatTab = {
                            selectedDrawerTab = 3
                            if (!isExpandedLayout) showDrawerSheet = true
                        }
                    )

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(items = entries, key = { it.id }) { entry ->
                            val role = StoryRole.fromName(entry.role)
                            val matchingCheckpoint = if (role == StoryRole.PLAYER) checkpointsBySeq[entry.sequenceIndex] else null
                            val allowInlineUndo = aiState !is TurnAiState.Loading && role == StoryRole.PLAYER &&
                                (matchingCheckpoint != null || (canUndo && entry.id == lastPlayerEntryId))
                            val allowInlineBranch = aiState !is TurnAiState.Loading && role == StoryRole.PLAYER && matchingCheckpoint != null
                            StoryEntryItem(
                                entry = entry,
                                fontScale = readerSettings.readingFontScale,
                                fontStyle = readerSettings.readingFontStyle,
                                showUndoOption = allowInlineUndo,
                                onUndoClick = {
                                    if (matchingCheckpoint != null) {
                                        pendingRestoreCheckpoint = matchingCheckpoint
                                    } else {
                                        showUndoConfirmDialog = true
                                    }
                                },
                                showBranchOption = allowInlineBranch,
                                onBranchClick = {
                                    matchingCheckpoint?.let { pendingBranchCheckpoint = it }
                                },
                                showRegenerateOption = role == StoryRole.GM && entry.id == lastGmEntryId && aiState !is TurnAiState.Loading,
                                onRegenerateClick = { showRegenerateConfirmDialog = true },
                                showEditGmOption = isTestModeEnabled && role == StoryRole.GM,
                                onEditGmClick = { gmEntryBeingEdited = entry },
                                showEditDiceOption = isTestModeEnabled && role == StoryRole.DICE,
                                onEditDiceClick = { diceEntryBeingEdited = entry },
                                isSpeaking = speakingEntryId == entry.id,
                                ttsReady = ttsReady,
                                onToggleSpeak = { toggleSpeak(entry) }
                            )
                        }

                        if (pendingRoll != null && character != null && aiState is TurnAiState.Idle) {
                            item(key = "pending_roll") {
                                val mod = RpgRulesEngine.abilityModifier(
                                    character!!.toStats().valueFor(pendingRoll.stat)
                                )
                                PendingRollCard(
                                    pendingRoll = pendingRoll,
                                    statModifier = mod,
                                    inspirationAvailable = character!!.inspiration,
                                    isTestModeEnabled = isTestModeEnabled,
                                    onRollClick = { spendInsp, forcedRoll ->
                                        viewModel.triggerPendingRoll(pendingRoll, spendInsp, forcedRoll)
                                    }
                                )
                            }
                        }

                        if (character?.hpCurrent == 0 && aiState is TurnAiState.Idle) {
                            item(key = "fallen_banner") {
                                FallenHeroBanner(
                                    onRevive = viewModel::reviveCharacter,
                                    onBackHome = onBackHome
                                )
                            }
                        }

                        when (val s = aiState) {
                            is TurnAiState.Loading -> {
                                item(key = "ai_loading") {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = SlateElevated,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                            Text(s.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            is TurnAiState.Error -> {
                                item(key = "ai_error") {
                                    val badgeBg = when (s.category) {
                                        AiFailureCategory.QUOTA -> CriticalGold.copy(alpha = 0.22f)
                                        AiFailureCategory.NETWORK -> VitalityCrimson.copy(alpha = 0.22f)
                                        AiFailureCategory.OVERLOAD -> ManaSlateBlue.copy(alpha = 0.28f)
                                        AiFailureCategory.CONFIG,
                                        AiFailureCategory.UNKNOWN -> MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.14f)
                                    }
                                    val badgeTextColor = when (s.category) {
                                        AiFailureCategory.QUOTA -> CriticalGold
                                        AiFailureCategory.NETWORK -> MaterialTheme.colorScheme.onErrorContainer
                                        AiFailureCategory.OVERLOAD -> MaterialTheme.colorScheme.onErrorContainer
                                        AiFailureCategory.CONFIG,
                                        AiFailureCategory.UNKNOWN -> MaterialTheme.colorScheme.onErrorContainer
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        border = BorderStroke(1.dp, VitalityCrimson.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_error_banner")
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Rounded.ErrorOutline, contentDescription = "Hata", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp))
                                                Text(
                                                    text = s.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                                    Text(
                                                        text = s.category.badgeLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = badgeTextColor,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (s.category == AiFailureCategory.CONFIG) {
                                                    Button(
                                                        onClick = onOpenAiConfig,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .height(48.dp)
                                                            .testTag("error_open_ai_config_button")
                                                    ) {
                                                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("AI Ayarlarını Aç")
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = viewModel::retryLastError,
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("retry_ai_button")
                                                ) {
                                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Tekrar Dene")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            TurnAiState.Idle -> {}
                        }
                    }
                }
            }

            if (isExpandedLayout && character != null) {
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .width(360.dp)
                        .fillMaxHeight()
                ) {
                    TabbedGameDrawerPanel(
                        selectedTab = selectedDrawerTab,
                        onSelectTab = { selectedDrawerTab = it },
                        character = character!!,
                        inventory = inventory,
                        journal = journal,
                        combat = combat,
                        onToggleEquip = viewModel::toggleEquipItem,
                        onUseItem = viewModel::useItem,
                        onDropItem = viewModel::dropItem,
                        onAdjustSpellSlot = viewModel::adjustSpellSlot,
                        onShortRest = viewModel::shortRest,
                        onLongRest = viewModel::longRest,
                        onLevelUp = viewModel::levelUp,
                        isTestModeEnabled = isTestModeEnabled,
                        onSaveNpc = viewModel::saveNpc,
                        onDeleteNpc = viewModel::deleteNpc,
                        onSaveQuest = viewModel::saveQuest,
                        onDeleteQuest = viewModel::deleteQuest,
                        onSaveLocation = viewModel::saveLocation,
                        onDeleteLocation = viewModel::deleteLocation,
                        onUpdateCombatState = viewModel::updateCombatState,
                        onUpdateCharacterTestStats = viewModel::updateCharacterTestStats,
                        onUpdateCharacterProfileTest = viewModel::updateCharacterProfileTest,
                        onSaveInventoryItem = viewModel::saveInventoryItem,
                        onToggleAbilityCooldown = viewModel::toggleAbilityCooldown,
                        onToggleAbilityRestType = viewModel::toggleAbilityRestType,
                        onClose = null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    if (showDrawerSheet && character != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDrawerSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            TabbedGameDrawerPanel(
                selectedTab = selectedDrawerTab,
                onSelectTab = { selectedDrawerTab = it },
                character = character!!,
                inventory = inventory,
                journal = journal,
                combat = combat,
                onToggleEquip = viewModel::toggleEquipItem,
                onUseItem = viewModel::useItem,
                onDropItem = viewModel::dropItem,
                onAdjustSpellSlot = viewModel::adjustSpellSlot,
                onShortRest = viewModel::shortRest,
                onLongRest = viewModel::longRest,
                onLevelUp = viewModel::levelUp,
                isTestModeEnabled = isTestModeEnabled,
                onSaveNpc = viewModel::saveNpc,
                onDeleteNpc = viewModel::deleteNpc,
                onSaveQuest = viewModel::saveQuest,
                onDeleteQuest = viewModel::deleteQuest,
                onSaveLocation = viewModel::saveLocation,
                onDeleteLocation = viewModel::deleteLocation,
                onUpdateCombatState = viewModel::updateCombatState,
                onUpdateCharacterTestStats = viewModel::updateCharacterTestStats,
                onUpdateCharacterProfileTest = viewModel::updateCharacterProfileTest,
                onSaveInventoryItem = viewModel::saveInventoryItem,
                onToggleAbilityCooldown = viewModel::toggleAbilityCooldown,
                onToggleAbilityRestType = viewModel::toggleAbilityRestType,
                onClose = { showDrawerSheet = false },
                modifier = Modifier.fillMaxHeight(0.86f)
            )
        }
    }

    if (showFreeDiceSheet) {
        FreeDiceRollerSheet(
            lastRoll = lastFreeRoll,
            hapticsEnabled = readerSettings.diceHapticsEnabled,
            soundEnabled = readerSettings.diceSoundEnabled,
            onRollDie = viewModel::rollFreeDie,
            onDismiss = { showFreeDiceSheet = false }
        )
    }

    if (showReaderSettingsSheet) {
        ReaderAudioSettingsSheet(
            settings = readerSettings,
            availableVoices = availableVoices,
            onSetAutoRead = viewModel::setAutoReadGmMessages,
            onSetSpeechRate = viewModel::setTtsSpeechRate,
            onSetVoiceName = viewModel::setTtsVoiceName,
            onSetFontScale = viewModel::setReadingFontScale,
            onSetFontStyle = viewModel::setReadingFontStyle,
            onSetDiceHaptics = viewModel::setDiceHapticsEnabled,
            onSetDiceSound = viewModel::setDiceSoundEnabled,
            onSetAmbientSoundscape = viewModel::setAmbientSoundscape,
            onSetAmbientVolume = viewModel::setAmbientVolume,
            onDismiss = { showReaderSettingsSheet = false }
        )
    }

    DiceRollDialog(
        state = diceOverlay,
        hapticsEnabled = readerSettings.diceHapticsEnabled,
        soundEnabled = readerSettings.diceSoundEnabled,
        onContinue = viewModel::confirmDiceResultAndContinue
    )

    if (showUndoConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showUndoConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Son Hamleyi Geri Al?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Son yazdığın mesaj, gelen cevap ve bu hamleyle oluşan tüm etkiler (can, XP, altın, büyü yuvası, eşya, durum, günlük ve savaş) geri alınacak. Metin düzenleyebilmen için mesaj kutusuna yerleştirilecek. Emin misin?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUndoConfirmDialog = false
                        viewModel.undoLastTurn()
                    },
                    modifier = Modifier.testTag("confirm_undo_button")
                ) { Text("Evet, Geri Al") }
            },
            dismissButton = {
                TextButton(onClick = { showUndoConfirmDialog = false }) { Text("Vazgeç") }
            }
        )
    }

    pendingRestoreCheckpoint?.let { cp ->
        AlertDialog(
            onDismissRequest = { pendingRestoreCheckpoint = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Bu Mesaja Geri Al?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Seçilen mesaj ve sonrasındaki tüm yanıtlar ile durum değişiklikleri geri alınacak. Metin düzenleyebilmen için mesaj kutusuna yerleştirilecek. Devam etmek istiyor musun?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreCheckpoint = null
                        viewModel.restoreToCheckpoint(cp)
                    },
                    modifier = Modifier.testTag("confirm_restore_checkpoint_button")
                ) { Text("Evet, Geri Al") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreCheckpoint = null }) { Text("Vazgeç") }
            }
        )
    }

    pendingBranchCheckpoint?.let { cp ->
        AlertDialog(
            onDismissRequest = { pendingBranchCheckpoint = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Bu Noktadan Dallandır?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Bu hamlenin öncesinden bağımsız bir alternatif hikâye dalı oluşturulacak. Mevcut maceran aynen korunur.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = cp
                        pendingBranchCheckpoint = null
                        viewModel.branchFromCheckpoint(target) { newId ->
                            onOpenBranchedCampaign(newId)
                        }
                    },
                    modifier = Modifier.testTag("confirm_branch_checkpoint_button")
                ) { Text("Dallandır") }
            },
            dismissButton = {
                TextButton(onClick = { pendingBranchCheckpoint = null }) { Text("Vazgeç") }
            }
        )
    }

    gmEntryBeingEdited?.let { editing ->
        StoryTextEditDialog(
            entry = editing,
            onSave = { newText -> viewModel.updateStoryEntryContent(editing, newText) },
            onDismiss = { gmEntryBeingEdited = null }
        )
    }

    diceEntryBeingEdited?.let { editing ->
        DiceResultEditDialog(
            entry = editing,
            onSave = { newLabel, newSummary ->
                viewModel.updateStoryEntryContent(editing, newLabel, newSummary)
            },
            onDismiss = { diceEntryBeingEdited = null }
        )
    }

    if (showRegenerateConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRegenerateConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Son Cevabı Yeniden Üret?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "Son DM yanıtı silinecek ve yerine aynı hamle/zar üzerinden farklı bir anlatım istenecek.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRegenerateConfirmDialog = false
                        viewModel.regenerateLastGmResponse()
                    },
                    modifier = Modifier.testTag("confirm_regenerate_button")
                ) { Text("Yeniden Üret") }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateConfirmDialog = false }) { Text("Vazgeç") }
            }
        )
    }

    if (showRoomLoreScreen && campaign != null) {
        RoomLoreScreen(
            campaign = campaign!!,
            isTestModeEnabled = isTestModeEnabled,
            isSummarizingChapter = isSummarizingChapter,
            chapterSummaryStatus = chapterSummaryStatus,
            onGenerateChapterSummary = { viewModel.generateNextChapterSummary(isAuto = false) },
            onDeleteChapterSummary = viewModel::deleteChapterSummary,
            onSaveLoreAndSecrets = viewModel::updateRoomLoreAndSecrets,
            onSavePlayerNotes = viewModel::updatePlayerNotes,
            onBack = { showRoomLoreScreen = false }
        )
    }
}

@Composable
private fun CompactHudStrip(
    character: CharacterEntity,
    canLevelUp: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("HP", style = MaterialTheme.typography.labelSmall, color = VitalityCrimson)
                        Text("${character.hpCurrent}/${character.hpMax}", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { (character.hpCurrent.toFloat() / character.hpMax.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = VitalityCrimson,
                        trackColor = VitalityCrimson.copy(alpha = 0.2f),
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (canLevelUp) "SEVİYE!" else "XP", style = MaterialTheme.typography.labelSmall, color = if (canLevelUp) CriticalGold else ExperienceEmerald)
                        Text("${character.xp}/${character.xpNextLevel}", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { (character.xp.toFloat() / character.xpNextLevel.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = if (canLevelUp) CriticalGold else ExperienceEmerald,
                        trackColor = ExperienceEmerald.copy(alpha = 0.2f),
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                    )
                }

                Surface(shape = RoundedCornerShape(8.dp), color = CriticalGold.copy(alpha = 0.14f)) {
                    Text("${character.gold}A", style = MaterialTheme.typography.labelSmall, color = CriticalGold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                }
            }

            if (character.spellSlotsMax > 0 || character.inspiration > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (character.spellSlotsMax > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("BÜYÜ", style = MaterialTheme.typography.labelSmall, color = ManaSlateBlue)
                            repeat(character.spellSlotsMax.coerceAtMost(9)) { idx ->
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (idx < character.spellSlotsCurrent) ManaSlateBlue else ManaSlateBlue.copy(alpha = 0.22f))
                                )
                            }
                            Text("${character.spellSlotsCurrent}/${character.spellSlotsMax}", style = MaterialTheme.typography.labelSmall, color = ManaSlateBlue)
                        }
                    }
                    if (character.inspiration > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = "İlham", tint = CriticalGold, modifier = Modifier.size(13.dp))
                            Text("İlham ${character.inspiration}", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoryEntryItem(
    entry: StoryEntryEntity,
    fontScale: Float = 1.0f,
    fontStyle: ReadingFontStyle = ReadingFontStyle.SERIF_BOOK,
    showUndoOption: Boolean = false,
    onUndoClick: () -> Unit = {},
    showBranchOption: Boolean = false,
    onBranchClick: () -> Unit = {},
    showRegenerateOption: Boolean = false,
    onRegenerateClick: () -> Unit = {},
    showEditGmOption: Boolean = false,
    onEditGmClick: () -> Unit = {},
    showEditDiceOption: Boolean = false,
    onEditDiceClick: () -> Unit = {},
    isSpeaking: Boolean = false,
    ttsReady: Boolean = false,
    onToggleSpeak: () -> Unit = {}
) {
    val role = StoryRole.fromName(entry.role)
    val badges = remember(entry.deltaBadgesJson) { JsonListCodec.decodeStrings(entry.deltaBadgesJson) }
    val narrativeFontFamily = when (fontStyle) {
        ReadingFontStyle.SERIF_BOOK -> LoraFontFamily
        ReadingFontStyle.MODERN_SANS -> PlusJakartaSansFontFamily
    }
    val gmBodyStyle = MaterialTheme.typography.bodyLarge.let {
        it.copy(
            fontFamily = narrativeFontFamily,
            fontSize = it.fontSize * fontScale,
            lineHeight = it.lineHeight * fontScale
        )
    }
    val playerBodyStyle = MaterialTheme.typography.bodyMedium.let {
        it.copy(fontSize = it.fontSize * fontScale, lineHeight = it.lineHeight * fontScale)
    }

    when (role) {
        StoryRole.GM -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (!entry.sceneTitle.isNullOrBlank()) {
                            Text(
                                text = entry.sceneTitle.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        Text(
                            text = entry.content,
                            style = gmBodyStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (badges.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                badges.forEach { badge ->
                                    val badgeColor = when {
                                        badge.startsWith("+") && "HP" in badge -> ExperienceEmerald
                                        badge.startsWith("-") && "HP" in badge -> VitalityCrimson
                                        "XP" in badge -> ExperienceEmerald
                                        "Altın" in badge || "İlham" in badge -> CriticalGold
                                        "Büyü" in badge -> ManaSlateBlue
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                    Surface(shape = RoundedCornerShape(8.dp), color = badgeColor.copy(alpha = 0.14f)) {
                                        Text(badge, style = MaterialTheme.typography.labelSmall, color = badgeColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                // Read-aloud and optional Test Mode Edit button directly beneath the GM message box
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onToggleSpeak,
                        enabled = ttsReady,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("read_aloud_${entry.id}")
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isSpeaking) "Okumayı durdur" else "Mesajı oku",
                            tint = if (isSpeaking) CriticalGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSpeaking) "Durdur" else "Oku",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSpeaking) CriticalGold else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (showRegenerateOption) {
                        TextButton(
                            onClick = onRegenerateClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("regenerate_last_gm_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Son cevabı yeniden üret",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Yeniden Üret",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (showEditGmOption) {
                        TextButton(
                            onClick = onEditGmClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("edit_gm_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Anlatıcı metnini düzenle",
                                tint = CriticalGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Düzenle",
                                style = MaterialTheme.typography.labelSmall,
                                color = CriticalGold
                            )
                        }
                    }
                }
                if (!entry.aiModelUsed.isNullOrBlank()) {
                    val providerPrefix = entry.aiProviderLabel?.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                    Row(
                        modifier = Modifier
                            .padding(start = 14.dp, bottom = 2.dp)
                            .testTag("gm_model_badge_${entry.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "$providerPrefix${entry.aiModelUsed}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        StoryRole.PLAYER -> {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                Surface(
                    shape = RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(0.86f)
                ) {
                    Text(
                        text = entry.content,
                        style = playerBodyStyle,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                    )
                }
                if (showUndoOption || showBranchOption) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showUndoOption) {
                            TextButton(
                                onClick = onUndoClick,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("inline_undo_${entry.id}")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = "Geri al",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Geri Al", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (showBranchOption) {
                            TextButton(
                                onClick = onBranchClick,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("inline_branch_${entry.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.AccountTree,
                                    contentDescription = "Bu noktadan dallandır",
                                    tint = CriticalGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Dallandır", style = MaterialTheme.typography.labelSmall, color = CriticalGold)
                            }
                        }
                    }
                }
            }
        }
        StoryRole.DICE -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Casino, contentDescription = "Zar sonucu", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.content, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(entry.rollSummary.orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    if (showEditDiceOption) {
                        IconButton(
                            onClick = onEditDiceClick,
                            modifier = Modifier.testTag("edit_dice_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Zar sonucunu düzenle",
                                tint = CriticalGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        StoryRole.SYSTEM -> {
            Surface(shape = RoundedCornerShape(12.dp), color = ExperienceEmerald.copy(alpha = 0.1f), modifier = Modifier.fillMaxWidth()) {
                Text(entry.content, style = MaterialTheme.typography.bodySmall, color = ExperienceEmerald, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun FallenHeroBanner(onRevive: () -> Unit, onBackHome: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, VitalityCrimson),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Kahramanın Yere Düştü", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Canın 0'a ulaştı. Macerayı burada noktalayabilir ya da yaralı hâlde hayata dönüp hikâyeyi sürdürebilirsin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onRevive, shape = RoundedCornerShape(10.dp), modifier = Modifier.height(48.dp)) { Text("Yaralı Devam Et") }
                TextButton(onClick = onBackHome, modifier = Modifier.height(48.dp)) { Text("Ana Salona Dön", color = MaterialTheme.colorScheme.onErrorContainer) }
            }
        }
    }
}

private data class UsableAbilityMenuItem(
    val title: String,
    val detail: String,
    val isFromItem: Boolean,
    val isExhausted: Boolean
)

@Composable
private fun GameActionComposer(
    playerInput: String,
    suggestedActions: List<String>,
    character: CharacterEntity?,
    inventory: List<InventoryItemEntity>,
    isLoading: Boolean,
    isFallen: Boolean,
    onInputChange: (String) -> Unit,
    onSendAction: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onOpenFreeDiceClick: () -> Unit
) {
    var abilitiesMenuExpanded by remember { mutableStateOf(false) }
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = playerInput, selection = TextRange(playerInput.length)))
    }
    LaunchedEffect(playerInput) {
        if (playerInput != textFieldValue.text) {
            textFieldValue = TextFieldValue(
                text = playerInput,
                selection = TextRange(playerInput.length)
            )
        }
    }

    val usableAbilities = remember(character?.abilitiesJson, character?.abilityCooldownsJson, character?.spellSlotsCurrent, character?.spellSlotsMax, inventory) {
        val list = mutableListOf<UsableAbilityMenuItem>()
        val abilities = JsonListCodec.decodeStrings(character?.abilitiesJson)
        val cooldownMap = JsonListCodec.decodeAbilityCooldowns(character?.abilityCooldownsJson)
            .associateBy { it.abilityName.lowercase() }
        val slotSuffix = character?.takeIf { it.spellSlotsMax > 0 }?.let {
            " · Yuva ${it.spellSlotsCurrent}/${it.spellSlotsMax}"
        }.orEmpty()

        abilities.forEach { ability ->
            val cd = cooldownMap[ability.lowercase()]
            val exhausted = cd?.isExhausted == true
            val restLabel = if (cd?.resetOnShortRest != false) "Kısa Mola" else "Uzun Mola"
            val detail = if (exhausted) {
                "Kullanıldı ($restLabel ile yenilenir)"
            } else {
                "Karakter Yeteneği/Büyüsü$slotSuffix"
            }
            list.add(
                UsableAbilityMenuItem(
                    title = ability,
                    detail = detail,
                    isFromItem = false,
                    isExhausted = exhausted
                )
            )
        }

        inventory.forEach { item ->
            val cat = ItemCategory.fromName(item.category)
            val hasSpecialUse = cat == ItemCategory.CONSUMABLE ||
                item.isEquipped ||
                item.effectHp > 0 ||
                item.description.isNotBlank()
            if (hasSpecialUse) {
                val tag = when {
                    cat == ItemCategory.CONSUMABLE -> "Eşya · Tüketilebilir (x${item.quantity})"
                    item.isEquipped -> "Eşya · Kuşanılı"
                    else -> "Eşya · ${cat.displayName}"
                }
                val extra = item.description.ifBlank {
                    if (item.effectHp > 0) "+${item.effectHp} HP etki" else ""
                }
                val detail = if (extra.isNotBlank()) "$tag — ${extra.take(48)}" else tag
                list.add(
                    UsableAbilityMenuItem(
                        title = item.name,
                        detail = detail,
                        isFromItem = true,
                        isExhausted = false
                    )
                )
            }
        }
        list
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .padding(top = 8.dp, bottom = 10.dp)
        ) {
            if (!isLoading && !isFallen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateElevated,
                            border = BorderStroke(
                                1.dp,
                                if (usableAbilities.any { !it.isExhausted }) {
                                    CriticalGold.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { abilitiesMenuExpanded = true }
                                .testTag("abilities_dropdown_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Kullanılabilir yetenekler",
                                    tint = CriticalGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Yetenekler & Eşyalar (${usableAbilities.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Listeyi aç",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = abilitiesMenuExpanded,
                            onDismissRequest = { abilitiesMenuExpanded = false }
                        ) {
                            if (usableAbilities.isEmpty()) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Henüz tanımlı yetenek veya özel eşya yok.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = { abilitiesMenuExpanded = false }
                                )
                            } else {
                                usableAbilities.forEach { item ->
                                    DropdownMenuItem(
                                        enabled = !item.isExhausted,
                                        text = {
                                            Column {
                                                Text(
                                                    text = if (item.isExhausted) "${item.title} (Beklemede)" else item.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = when {
                                                        item.isExhausted -> MaterialTheme.colorScheme.onSurfaceVariant
                                                        item.isFromItem -> MaterialTheme.colorScheme.primary
                                                        else -> CriticalGold
                                                    }
                                                )
                                                Text(
                                                    text = item.detail,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        onClick = {
                                            abilitiesMenuExpanded = false
                                            val updatedText = buildString {
                                                append(playerInput)
                                                if (playerInput.isNotEmpty() && !playerInput.last().isWhitespace()) {
                                                    append(' ')
                                                }
                                                append(item.title)
                                                append(' ')
                                            }
                                            onInputChange(updatedText)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateElevated,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenFreeDiceClick() }
                            .testTag("open_free_dice_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Casino,
                                contentDescription = "Serbest zar tepsisi",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Zar",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            if (suggestedActions.isNotEmpty() && !isLoading && !isFallen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestedActions.forEach { action ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSuggestionClick(action) }
                        ) {
                            Text(action, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = textFieldValue,
                    onValueChange = { newValue ->
                        textFieldValue = newValue
                        onInputChange(newValue.text)
                    },
                    placeholder = { Text("Ne yapıyorsun?") },
                    enabled = !isLoading && !isFallen,
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_action_input")
                )
                IconButton(
                    onClick = onSendAction,
                    enabled = playerInput.isNotBlank() && !isLoading && !isFallen,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(if (playerInput.isNotBlank() && !isLoading && !isFallen) MaterialTheme.colorScheme.primary else SlateElevated)
                        .testTag("send_action_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Eylemi gönder",
                        tint = if (playerInput.isNotBlank() && !isLoading && !isFallen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
