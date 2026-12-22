package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.AiUsageTracker
import com.example.data.ai.GameMasterAiService
import com.example.data.local.KadimZarDatabase
import com.example.data.repository.CampaignRepository
import com.example.data.settings.AppSettingsManager
import com.example.domain.model.UniverseType
import com.example.ui.components.AiQuotaSheet
import com.example.ui.screens.GameTableScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SetupWizardScreen
import com.example.ui.theme.BrassGold
import com.example.ui.theme.DarkFantasySecondary
import com.example.ui.theme.KadimZarTheme
import com.example.ui.viewmodel.CampaignsAndSetupViewModel
import com.example.ui.viewmodel.GameSessionViewModel

sealed interface AppRoute {
    data object Home : AppRoute
    data object SetupWizard : AppRoute
    data class GameTable(val campaignId: Long) : AppRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        val database = KadimZarDatabase.getInstance(applicationContext)
        val repository = CampaignRepository(
            campaignDao = database.campaignDao(),
            characterDao = database.characterDao(),
            inventoryDao = database.inventoryDao(),
            storyDao = database.storyDao(),
            checkpointDao = database.checkpointDao()
        )
        val usageTracker = AiUsageTracker(applicationContext)
        val settingsManager = AppSettingsManager(applicationContext)
        val aiService = GameMasterAiService(
            settingsManager = settingsManager,
            usageTracker = usageTracker
        )

        setContent {
            KadimZarApp(
                repository = repository,
                aiService = aiService,
                usageTracker = usageTracker,
                settingsManager = settingsManager
            )
        }
    }
}

@Composable
private fun KadimZarApp(
    repository: CampaignRepository,
    aiService: GameMasterAiService,
    usageTracker: AiUsageTracker,
    settingsManager: AppSettingsManager
) {
    val hubViewModel: CampaignsAndSetupViewModel = viewModel(
        factory = CampaignsAndSetupViewModel.Factory(repository, aiService, usageTracker, settingsManager)
    )
    val campaigns by hubViewModel.campaigns.collectAsStateWithLifecycle()
    val aiUsage by hubViewModel.aiUsage.collectAsStateWithLifecycle()
    val aiProviderConfig by hubViewModel.aiProviderConfig.collectAsStateWithLifecycle()
    val modelFetchState by hubViewModel.modelFetchState.collectAsStateWithLifecycle()
    val isTestModeEnabled by hubViewModel.isTestModeEnabled.collectAsStateWithLifecycle()
    val readerAndAudioSettings by hubViewModel.readerAndAudioSettings.collectAsStateWithLifecycle()
    val wizardState by hubViewModel.wizardState.collectAsStateWithLifecycle()

    var currentRoute by remember { mutableStateOf<AppRoute>(AppRoute.Home) }
    var showAiConfigSheet by remember { mutableStateOf(false) }

    val openAiConfigSheet: () -> Unit = {
        hubViewModel.refreshAiUsage()
        hubViewModel.clearModelFetchState()
        showAiConfigSheet = true
    }

    val (accentColor, secondaryColor) = when (val route = currentRoute) {
        AppRoute.Home -> BrassGold to DarkFantasySecondary
        AppRoute.SetupWizard -> wizardState.selectedUniverse.accentColor to wizardState.selectedUniverse.secondaryColor
        is AppRoute.GameTable -> {
            val activeUniverse = campaigns
                .firstOrNull { it.campaign.id == route.campaignId }
                ?.let { UniverseType.fromName(it.campaign.universeType) }
            (activeUniverse?.accentColor ?: BrassGold) to (activeUniverse?.secondaryColor ?: DarkFantasySecondary)
        }
    }

    KadimZarTheme(
        accentColor = accentColor,
        secondaryColor = secondaryColor
    ) {
        Crossfade(
            targetState = currentRoute,
            label = "app_route"
        ) { route ->
            when (route) {
                AppRoute.Home -> {
                    HomeScreen(
                        campaigns = campaigns,
                        aiUsage = aiUsage,
                        aiProviderConfig = aiProviderConfig,
                        isTestModeEnabled = isTestModeEnabled,
                        readerAndAudioSettings = readerAndAudioSettings,
                        onToggleTestMode = hubViewModel::setTestModeEnabled,
                        onSetAutoRead = hubViewModel::setAutoReadGmMessages,
                        onSetSpeechRate = hubViewModel::setTtsSpeechRate,
                        onSetVoiceName = hubViewModel::setTtsVoiceName,
                        onSetFontScale = hubViewModel::setReadingFontScale,
                        onSetFontStyle = hubViewModel::setReadingFontStyle,
                        onSetDiceHaptics = hubViewModel::setDiceHapticsEnabled,
                        onSetDiceSound = hubViewModel::setDiceSoundEnabled,
                        onSetAmbientSoundscape = hubViewModel::setAmbientSoundscape,
                        onSetAmbientVolume = hubViewModel::setAmbientVolume,
                        onOpenAiConfig = openAiConfigSheet,
                        onNewAdventure = {
                            hubViewModel.resetWizard()
                            currentRoute = AppRoute.SetupWizard
                        },
                        onOpenCampaign = { id ->
                            currentRoute = AppRoute.GameTable(id)
                        },
                        onDeleteCampaign = { id ->
                            hubViewModel.deleteCampaign(id)
                        },
                        onRenameCampaign = { id, newTitle ->
                            hubViewModel.renameCampaign(id, newTitle)
                        },
                        onDuplicateCampaign = { id ->
                            hubViewModel.duplicateCampaign(id)
                        }
                    )
                }

                AppRoute.SetupWizard -> {
                    SetupWizardScreen(
                        state = wizardState,
                        onBackHome = { currentRoute = AppRoute.Home },
                        onPrevStep = hubViewModel::goPreviousStep,
                        onNextStep = hubViewModel::goNextStep,
                        onSelectUniverse = hubViewModel::selectUniverse,
                        onUpdateCustomUniverse = hubViewModel::updateCustomUniverseDesc,
                        onSelectTone = hubViewModel::selectStoryTone,
                        onSetCreationMode = hubViewModel::setCreationMode,
                        onUpdateCharacterPrompt = hubViewModel::updateCharacterPrompt,
                        onApplySamplePrompt = hubViewModel::applySamplePrompt,
                        onGenerateFromText = hubViewModel::generateCharacterFromText,
                        onSwitchToManualEdit = hubViewModel::switchToManualEditFromGenerated,
                        onUpdateName = hubViewModel::updateDraftName,
                        onUpdateRace = hubViewModel::updateDraftRace,
                        onUpdateClass = hubViewModel::updateDraftClass,
                        onUpdateSubclass = hubViewModel::updateDraftSubclass,
                        onUpdateLevel = hubViewModel::updateDraftLevel,
                        onUpdateBackstory = hubViewModel::updateDraftBackstory,
                        onUpdateAbilitiesText = hubViewModel::updateAbilitiesText,
                        onToggleStatMethod = hubViewModel::toggleStatMethod,
                        onAdjustStat = hubViewModel::adjustStat,
                        onRollStats4d6 = hubViewModel::rollStats4d6,
                        onCreateCampaign = {
                            hubViewModel.createCampaignAndLaunch { newId ->
                                currentRoute = AppRoute.GameTable(newId)
                            }
                        },
                        onOpenAiConfig = openAiConfigSheet
                    )
                }

                is AppRoute.GameTable -> {
                    val gameViewModel: GameSessionViewModel = viewModel(
                        key = "game_session_${route.campaignId}",
                        factory = GameSessionViewModel.Factory(
                            campaignId = route.campaignId,
                            repository = repository,
                            aiService = aiService,
                            isTestModeEnabled = settingsManager.isTestModeEnabled,
                            settingsManager = settingsManager
                        )
                    )
                    GameTableScreen(
                        viewModel = gameViewModel,
                        onBackHome = { currentRoute = AppRoute.Home },
                        onOpenBranchedCampaign = { branchedId ->
                            currentRoute = AppRoute.GameTable(branchedId)
                        },
                        onOpenAiConfig = openAiConfigSheet
                    )
                }
            }
        }

        if (showAiConfigSheet) {
            AiQuotaSheet(
                usage = aiUsage,
                providerConfig = aiProviderConfig,
                modelFetchState = modelFetchState,
                readStoredApiKey = hubViewModel::getStoredApiKey,
                onSelectProvider = hubViewModel::selectAiProvider,
                onUpdateCompatibleBaseUrl = hubViewModel::setCompatibleBaseUrl,
                onSaveApiKey = hubViewModel::saveApiKey,
                onClearApiKey = hubViewModel::clearApiKey,
                onSelectModel = hubViewModel::selectAiModel,
                onSetFallbackEnabled = hubViewModel::setFallbackEnabled,
                onSetFallbackProvider = hubViewModel::setFallbackProvider,
                onSetFallbackModel = hubViewModel::setFallbackModel,
                onTestAndFetchModels = hubViewModel::testConnectionAndFetchModels,
                onRefresh = hubViewModel::refreshAiUsage,
                onResetStats = hubViewModel::resetAiUsage,
                onDismiss = { showAiConfigSheet = false }
            )
        }
    }
}
