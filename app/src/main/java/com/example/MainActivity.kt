package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.model.GameScreenMode
import com.example.game.state.GameViewModel
import com.example.game.ui.DayTransitionOverlay
import com.example.game.ui.DeathCutsceneOverlay
import com.example.game.ui.EndingVictoryOverlay
import com.example.game.ui.FirstLaunchSetupOverlay
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.GameOverOverlay
import com.example.game.ui.GameViewport
import com.example.game.ui.IntroOverlay
import com.example.game.ui.InventoryAndRoutesModal
import com.example.game.ui.LanguagePickerModal
import com.example.game.ui.LoadingScreenOverlay
import com.example.game.ui.LobbySetupOverlay
import com.example.game.ui.NoteReaderModal
import com.example.game.ui.Part2GameOverOverlay
import com.example.game.ui.Part2IntroOverlay
import com.example.game.ui.PauseMenuOverlay
import com.example.game.ui.SettingsModal
import com.example.game.ui.TitleMenuOverlay
import com.example.game.world.EscapeEndingKind
import com.example.ui.theme.NosferatuTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enterImmersiveMode()

        setContent {
            NosferatuTheme {
                NosferatoAlpha1Root(
                    viewModel = gameViewModel,
                    onExitApp = { finishAffinity() }
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        gameViewModel.stopDiscAudio()
        gameViewModel.saveCurrentProgress()
    }

    override fun onDestroy() {
        gameViewModel.stopDiscAudio()
        super.onDestroy()
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun NosferatoAlpha1Root(
    viewModel: GameViewModel,
    onExitApp: () -> Unit
) {
    // Decoupled HUD state prevents 60Hz Compose recomposition -> silky 60 FPS!
    val hudState by viewModel.hudState.collectAsStateWithLifecycle()
    val lang = hudState.settings.language
    var showLanguagePicker by remember { mutableStateOf(false) }

    BackHandler(
        enabled = showLanguagePicker ||
            hudState.mode == GameScreenMode.PLAYING ||
            hudState.mode == GameScreenMode.LOBBY ||
            hudState.showSettingsModal ||
            hudState.showInventoryModal ||
            hudState.activeNoteTitleAr != null
    ) {
        when {
            showLanguagePicker -> showLanguagePicker = false
            hudState.activeNoteTitleAr != null -> viewModel.dismissNote()
            hudState.showSettingsModal -> viewModel.openSettings(false)
            hudState.showInventoryModal -> viewModel.toggleInventoryModal()
            hudState.mode == GameScreenMode.LOBBY -> viewModel.returnToTitle()
            hudState.mode == GameScreenMode.PLAYING -> viewModel.pauseGame()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF09070E))) {
        // 60 FPS OpenGL ES 2.0 3-Floor Palace Viewport (drives Title Tour, Lobby Lineup, and Gameplay)
        val activeBatTimer = hudState.bats.maxOfOrNull { if (it.active) it.flightTimer else 0f } ?: 0f
        val captureProgress = hudState.captureCutscene?.let {
            (it.timer / it.duration).coerceIn(0f, 1f)
        }
        val overlayAnimTime = if (hudState.dangerIntensity > 0.05f || activeBatTimer > 0f) {
            hudState.elapsedTimeSec
        } else {
            0f
        }
        val snapshotProvider = remember(viewModel) { { viewModel.latestRenderSnapshot() } }
        val onLookDrag = remember(viewModel) { { dyaw: Float, dpitch: Float -> viewModel.addLookDelta(dyaw, dpitch) } }
        GameViewport(
            snapshotProvider = snapshotProvider,
            onLookDrag = onLookDrag,
            batDisruptionTimer = activeBatTimer,
            dangerLevel = hudState.dangerIntensity,
            timeSec = overlayAnimTime,
            isHiding = hudState.player.isHiding,
            lookSensitivity = hudState.settings.lookSensitivity,
            graphicsQuality = hudState.settings.graphicsQuality,
            captureProgress = captureProgress
        )

        when (hudState.mode) {
            GameScreenMode.FIRST_LAUNCH_SETUP -> {
                FirstLaunchSetupOverlay(
                    initialLanguage = hudState.settings.language,
                    initialMusicEnabled = hudState.settings.musicEnabled,
                    onConfirm = { selectedLang, musicOn ->
                        viewModel.confirmInitialSetup(selectedLang, musicOn)
                    }
                )
            }
            GameScreenMode.TITLE -> {
                TitleMenuOverlay(
                    state = hudState,
                    onPlay = { viewModel.openLobby() },
                    onExit = onExitApp,
                    onOpenLanguage = { showLanguagePicker = true }
                )
            }
            GameScreenMode.LOBBY -> {
                LobbySetupOverlay(
                    state = hudState,
                    onStartNew = { viewModel.startNewGameWithLoading() },
                    onContinue = { viewModel.continueSavedGameWithLoading() },
                    onSelectDifficulty = { viewModel.setDifficulty(it) },
                    onUpdateSettings = { viewModel.updateSettings(it) },
                    onOpenLanguage = { showLanguagePicker = true },
                    onBack = { viewModel.returnToTitle() }
                )
            }
            GameScreenMode.LOADING -> {
                LoadingScreenOverlay(
                    lang = lang,
                    progress = hudState.loadingProgress
                )
            }
            GameScreenMode.INTRO -> {
                IntroOverlay(
                    lang = lang,
                    subtitle = hudState.intro.promptAr,
                    fadeBlack = hudState.intro.fadeBlack,
                    onSkip = { viewModel.skipIntro() }
                )
            }
            GameScreenMode.PLAYING -> {
                GameHudOverlay(
                    state = hudState,
                    onJoystick = { x, y -> viewModel.setJoystickInput(x, y) },
                    onSprintChanged = { viewModel.setSprintHeld(it) },
                    onToggleCrouch = { viewModel.toggleCrouch() },
                    onToggleFlashlight = { viewModel.toggleFlashlight() },
                    onInteract = { viewModel.interactWithAimTarget() },
                    onThrowItem = { viewModel.throwEquippedItem() },
                    onFireGun = { viewModel.fireWoodenTranqGun() },
                    onReloadGun = { viewModel.reloadWoodenTranqGun() },
                    onSelectSlot = { viewModel.selectHotbarSlot(it) },
                    onQuickShove = { viewModel.triggerQuickShove() },
                    onOpenInventory = { viewModel.toggleInventoryModal() },
                    onPause = { viewModel.pauseGame() },
                    onSlashKnife = { viewModel.slashForestKnife() }
                )
            }
            GameScreenMode.PAUSED -> {
                PauseMenuOverlay(
                    lang = lang,
                    onResume = { viewModel.resumeGame() },
                    onSettings = { viewModel.openSettings(true) },
                    onReturnTitle = { viewModel.returnToTitle() }
                )
            }
            GameScreenMode.CAPTURED -> {
                // Fullscreen dramatic jumpscare viewport handles capture shake & blackout
            }
            GameScreenMode.DEATH_CUTSCENE -> {
                hudState.deathCutscene?.let { cutscene ->
                    DeathCutsceneOverlay(
                        lang = lang,
                        cutscene = cutscene
                    )
                }
            }
            GameScreenMode.GAME_OVER -> {
                GameOverOverlay(
                    lang = lang,
                    caughtByName = hudState.caughtByNameAr,
                    onRetry = { viewModel.startNewGameWithLoading(skipIntro = true) },
                    onTitle = { viewModel.returnToTitle() }
                )
            }
            GameScreenMode.ESCAPED -> {
                EndingVictoryOverlay(
                    lang = lang,
                    ending = hudState.completedEnding ?: EscapeEndingKind.MOUNTAIN,
                    completedEndings = hudState.completedEndings,
                    onPlayAgain = { viewModel.startNewGameWithLoading(skipIntro = true) },
                    onTitle = { viewModel.returnToTitle() }
                )
            }
            GameScreenMode.DAY_TRANSITION -> {
                DayTransitionOverlay(
                    lang = lang,
                    day = hudState.currentDay,
                    caughtByName = hudState.caughtByNameAr,
                    onContinue = { viewModel.continueFromDayTransition() }
                )
            }
            GameScreenMode.PART2_INTRO -> {
                val p2 = hudState.part2Intro
                val p2Fade = if (p2 != null && p2.duration > 0.6f) {
                    ((p2.timer - (p2.duration - 0.6f)) / 0.6f).coerceIn(0f, 1f)
                } else 0f
                Part2IntroOverlay(
                    lang = lang,
                    subtitle = p2?.subtitle ?: "",
                    fadeBlack = p2Fade,
                    onSkip = { viewModel.skipPart2Intro() }
                )
            }
            GameScreenMode.PART2_GAME_OVER -> {
                Part2GameOverOverlay(
                    lang = lang,
                    onRetryForest = { viewModel.retryPart2Forest() },
                    onTitle = { viewModel.returnToTitle() }
                )
            }
            GameScreenMode.INVENTORY -> {}
        }

        if (hudState.showInventoryModal) {
            InventoryAndRoutesModal(
                state = hudState,
                onClose = { viewModel.toggleInventoryModal() }
            )
        }

        if (hudState.activeNoteTitleAr != null && hudState.activeNoteBodyAr != null) {
            NoteReaderModal(
                lang = lang,
                title = hudState.activeNoteTitleAr!!,
                body = hudState.activeNoteBodyAr!!,
                onClose = { viewModel.dismissNote() }
            )
        }

        if (hudState.showSettingsModal) {
            SettingsModal(
                settings = hudState.settings,
                onUpdate = { viewModel.updateSettings(it) },
                onOpenLanguage = { showLanguagePicker = true },
                onClose = { viewModel.openSettings(false) }
            )
        }

        if (showLanguagePicker) {
            LanguagePickerModal(
                currentLanguage = lang,
                onSelect = { selected ->
                    viewModel.updateSettings { it.copy(language = selected) }
                },
                onClose = { showLanguagePicker = false }
            )
        }
    }
}
