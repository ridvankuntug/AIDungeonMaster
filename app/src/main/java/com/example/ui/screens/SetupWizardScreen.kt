package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AbilityStat
import com.example.domain.model.StoryTone
import com.example.domain.model.UniverseType
import com.example.domain.rules.RpgRulesEngine
import com.example.ui.theme.ExperienceEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.VitalityCrimson
import com.example.ui.viewmodel.CharacterGenState
import com.example.ui.viewmodel.CreationMode
import com.example.ui.viewmodel.SetupWizardUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupWizardScreen(
    state: SetupWizardUiState,
    onBackHome: () -> Unit,
    onPrevStep: () -> Unit,
    onNextStep: () -> Unit,
    onSelectUniverse: (UniverseType) -> Unit,
    onUpdateCustomUniverse: (String) -> Unit,
    onSelectTone: (StoryTone) -> Unit,
    onSetCreationMode: (CreationMode) -> Unit,
    onUpdateCharacterPrompt: (String) -> Unit,
    onApplySamplePrompt: (String) -> Unit,
    onGenerateFromText: () -> Unit,
    onSwitchToManualEdit: () -> Unit,
    onUpdateName: (String) -> Unit,
    onUpdateRace: (String) -> Unit,
    onUpdateClass: (String) -> Unit,
    onUpdateSubclass: (String) -> Unit,
    onUpdateLevel: (Int) -> Unit,
    onUpdateBackstory: (String) -> Unit,
    onUpdateAbilitiesText: (String) -> Unit,
    onToggleStatMethod: (Boolean) -> Unit,
    onAdjustStat: (AbilityStat, Int) -> Unit,
    onRollStats4d6: () -> Unit,
    onCreateCampaign: () -> Unit,
    onOpenAiConfig: () -> Unit = {}
) {
    BackHandler {
        if (state.currentStep == 0) onBackHome() else onPrevStep()
    }

    val stepTitle = when (state.currentStep) {
        0 -> "Evren & Anlatım Tonu"
        1 -> "Karakter Oluşturucu"
        else -> "Son Kontrol & Başla"
    }

    Scaffold(
        containerColor = ObsidianVoid,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stepTitle,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Adım ${state.currentStep + 1} / 3",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { if (state.currentStep == 0) onBackHome() else onPrevStep() },
                        modifier = Modifier.testTag("wizard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianVoid)
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    if (state.validationError != null) {
                        Text(
                            text = state.validationError,
                            style = MaterialTheme.typography.bodySmall,
                            color = VitalityCrimson,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    if (state.currentStep < 2) {
                        Button(
                            onClick = onNextStep,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("wizard_next_button")
                        ) {
                            Text("Devam Et", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = onCreateCampaign,
                            enabled = !state.isCreatingCampaign,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("wizard_launch_button")
                        ) {
                            if (state.isCreatingCampaign) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Macerayı Başlat", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = state.currentStep,
                label = "wizard_step",
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) { step ->
                when (step) {
                    0 -> StepUniverseAndTone(
                        state = state,
                        onSelectUniverse = onSelectUniverse,
                        onUpdateCustomUniverse = onUpdateCustomUniverse,
                        onSelectTone = onSelectTone
                    )
                    1 -> StepCharacterBuilder(
                        state = state,
                        onSetCreationMode = onSetCreationMode,
                        onUpdateCharacterPrompt = onUpdateCharacterPrompt,
                        onApplySamplePrompt = onApplySamplePrompt,
                        onGenerateFromText = onGenerateFromText,
                        onSwitchToManualEdit = onSwitchToManualEdit,
                        onUpdateName = onUpdateName,
                        onUpdateRace = onUpdateRace,
                        onUpdateClass = onUpdateClass,
                        onUpdateSubclass = onUpdateSubclass,
                        onUpdateLevel = onUpdateLevel,
                        onUpdateBackstory = onUpdateBackstory,
                        onUpdateAbilitiesText = onUpdateAbilitiesText,
                        onToggleStatMethod = onToggleStatMethod,
                        onAdjustStat = onAdjustStat,
                        onRollStats4d6 = onRollStats4d6,
                        onOpenAiConfig = onOpenAiConfig
                    )
                    else -> StepSummaryReview(state = state)
                }
            }
        }
    }
}

@Composable
private fun StepUniverseAndTone(
    state: SetupWizardUiState,
    onSelectUniverse: (UniverseType) -> Unit,
    onUpdateCustomUniverse: (String) -> Unit,
    onSelectTone: (StoryTone) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "EVRENİNİ SEÇ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        UniverseType.entries.forEach { universe ->
            val selected = state.selectedUniverse == universe
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) universe.accentColor.copy(alpha = 0.14f) else SlateElevated,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) universe.accentColor else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectUniverse(universe) }
                    .testTag("universe_${universe.name.lowercase()}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = universe.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selected) universe.accentColor else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = universe.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.selectedUniverse == UniverseType.CUSTOM) {
            OutlinedTextField(
                value = state.customUniverseDesc,
                onValueChange = onUpdateCustomUniverse,
                label = { Text("Özel Evrenini Tanımla") },
                placeholder = { Text("Ör: Buhar teknolojisi ve ejderha loncalarının hüküm sürdüğü yüzen adalar...") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_universe_input")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "ANLATIM TONU",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        StoryTone.entries.forEach { tone ->
            val selected = state.selectedTone == tone
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else SlateElevated,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTone(tone) }
                    .testTag("tone_${tone.name.lowercase()}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = tone.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = tone.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StepCharacterBuilder(
    state: SetupWizardUiState,
    onSetCreationMode: (CreationMode) -> Unit,
    onUpdateCharacterPrompt: (String) -> Unit,
    onApplySamplePrompt: (String) -> Unit,
    onGenerateFromText: () -> Unit,
    onSwitchToManualEdit: () -> Unit,
    onUpdateName: (String) -> Unit,
    onUpdateRace: (String) -> Unit,
    onUpdateClass: (String) -> Unit,
    onUpdateSubclass: (String) -> Unit,
    onUpdateLevel: (Int) -> Unit,
    onUpdateBackstory: (String) -> Unit,
    onUpdateAbilitiesText: (String) -> Unit,
    onToggleStatMethod: (Boolean) -> Unit,
    onAdjustStat: (AbilityStat, Int) -> Unit,
    onRollStats4d6: () -> Unit,
    onOpenAiConfig: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = state.creationMode == CreationMode.AUTO_FROM_TEXT,
                onClick = { onSetCreationMode(CreationMode.AUTO_FROM_TEXT) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("mode_auto_text")
            ) {
                Text("Metinden Oluştur (AI)")
            }
            SegmentedButton(
                selected = state.creationMode == CreationMode.MANUAL,
                onClick = { onSetCreationMode(CreationMode.MANUAL) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("mode_manual")
            ) {
                Text("Manuel Tasarla")
            }
        }

        if (state.creationMode == CreationMode.AUTO_FROM_TEXT) {
            Text(
                text = "Karakterini serbest metin olarak yaz. Irk, sınıf, alt sınıf/yol (path), seviye ve geçmiş ayrıntılarını doğrudan algılayıp tüm karakter kâğıdını hazırlar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = state.characterPromptText,
                onValueChange = onUpdateCharacterPrompt,
                label = { Text("Karakter Tanımı") },
                placeholder = { Text("Ör: warlock, tiefling, 3lvl, Fiend path, karanlık geçmişli") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("character_prompt_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.selectedUniverse.sampleCharacterPrompts.forEach { sample ->
                    FilterChip(
                        selected = false,
                        onClick = { onApplySamplePrompt(sample) },
                        label = {
                            Text(
                                text = sample,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            Button(
                onClick = onGenerateFromText,
                enabled = state.genState !is CharacterGenState.Loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_character_button")
            ) {
                val loadingState = state.genState as? CharacterGenState.Loading
                if (loadingState != null) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(loadingState.label, maxLines = 1)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (state.hasGeneratedFromPrompt) "Yeniden Oluştur" else "Metinden Karakter Oluştur",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            when (val gs = state.genState) {
                is CharacterGenState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = gs.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (gs.isConfigError) {
                                OutlinedButton(
                                    onClick = onOpenAiConfig,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("wizard_open_ai_config_button")
                                ) {
                                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("AI Sağlayıcı & Anahtar Ayarla", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
                is CharacterGenState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ExperienceEmerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ExperienceEmerald.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = gs.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = ExperienceEmerald
                            )
                            if (gs.modelAttribution.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.testTag("wizard_model_attribution")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Yanıtlayan: ${gs.modelAttribution}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {}
            }

            if (state.hasGeneratedFromPrompt) {
                CharacterDraftPreviewCard(
                    state = state,
                    showEditAction = true,
                    onEditManually = onSwitchToManualEdit
                )
            }
        } else {
            // Manual Mode
            OutlinedTextField(
                value = state.draft.name,
                onValueChange = onUpdateName,
                label = { Text("Karakter Adı") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_name_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.draft.race,
                    onValueChange = onUpdateRace,
                    label = { Text("Irk / Köken") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.draft.characterClass,
                    onValueChange = onUpdateClass,
                    label = { Text("Sınıf / Arketip") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = state.draft.subclassPath,
                onValueChange = onUpdateSubclass,
                label = { Text("Alt Sınıf / Yol (Opsiyonel)") },
                placeholder = { Text("Ör: Fiend Yolu, İntikam Yemini") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Level stepper
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Başlangıç Seviyesi", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onUpdateLevel(state.draft.level - 1) },
                            modifier = Modifier.testTag("level_dec_button")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Seviyeyi azalt")
                        }
                        Text(
                            text = "Sv. ${state.draft.level}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { onUpdateLevel(state.draft.level + 1) },
                            modifier = Modifier.testTag("level_inc_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Seviyeyi artır")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.abilitiesTextInput,
                onValueChange = onUpdateAbilitiesText,
                label = { Text("Yetenekler / Büyüler (virgülle ayır)") },
                placeholder = { Text("Ör: Eldritch Blast, Karanlıkta Görüş, Cehennem Direnci") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.draft.backstory,
                onValueChange = onUpdateBackstory,
                label = { Text("Geçmiş Hikâyesi") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Stat distribution
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (state.statMethodPointBuy) {
                        "PUAN HAVUZU: ${RpgRulesEngine.remainingPointBuy(state.draft.stats)} KALDI"
                    } else {
                        "SERBEST / 4D6 ZAR"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.statMethodPointBuy,
                        onClick = { onToggleStatMethod(true) },
                        label = { Text("Havuz", style = MaterialTheme.typography.bodySmall) }
                    )
                    OutlinedButton(
                        onClick = onRollStats4d6,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("roll_4d6_stats_button")
                    ) {
                        Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("4d6 At", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            AbilityStat.entries.forEach { stat ->
                val value = state.draft.stats.valueFor(stat)
                val mod = RpgRulesEngine.formatModifier(RpgRulesEngine.abilityModifier(value))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stat.turkishName, style = MaterialTheme.typography.titleSmall)
                            Text("Zar Bonusu: $mod", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onAdjustStat(stat, -1) }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "${stat.turkishName} azalt")
                            }
                            Text(
                                text = value.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(onClick = { onAdjustStat(stat, 1) }) {
                                Icon(Icons.Rounded.Add, contentDescription = "${stat.turkishName} artır")
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun StepSummaryReview(state: SetupWizardUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = state.selectedUniverse.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ton: ${state.selectedTone.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        CharacterDraftPreviewCard(
            state = state,
            showEditAction = false,
            onEditManually = {}
        )
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharacterDraftPreviewCard(
    state: SetupWizardUiState,
    showEditAction: Boolean,
    onEditManually: () -> Unit
) {
    val draft = state.draft
    val maxHp = RpgRulesEngine.calculateMaxHp(draft.level, draft.stats.constitution, draft.characterClass)
    val starterItems = draft.startingItems.ifEmpty {
        RpgRulesEngine.starterPackForClass(
            draft.characterClass,
            isSciFi = state.selectedUniverse == UniverseType.CYBERPUNK || state.selectedUniverse == UniverseType.POST_APOC
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = draft.name.ifBlank { "Adsız Kahraman" },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val pathPart = draft.subclassPath.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                    Text(
                        text = "${draft.race} · Sv.${draft.level} ${draft.characterClass}$pathPart",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VitalityCrimson.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$maxHp HP",
                        style = MaterialTheme.typography.labelMedium,
                        color = VitalityCrimson,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (draft.backstory.isNotBlank()) {
                Text(
                    text = draft.backstory,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Stat grid
            val statRows = AbilityStat.entries.chunked(3)
            statRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { stat ->
                        val v = draft.stats.valueFor(stat)
                        val m = RpgRulesEngine.formatModifier(RpgRulesEngine.abilityModifier(v))
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianVoid
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(stat.shortCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text("$v ($m)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }

            if (draft.abilities.isNotEmpty()) {
                Text("YETENEKLER & BÜYÜLER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    draft.abilities.forEach { ability ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = ability,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = "BAŞLANGIÇ EKİPMANI (${draft.gold} Altın)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            starterItems.forEach { item ->
                Text(
                    text = "• ${item.name}${if (item.quantity > 1) " ×${item.quantity}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (showEditAction) {
                OutlinedButton(
                    onClick = onEditManually,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("edit_generated_manually_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Manuel Sekmede Düzenle", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
