package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.model.BETA_010_ACTIVE
import com.example.game.model.GameScreenMode
import com.example.game.model.ItemId
import com.example.game.state.GameViewModel
import com.example.game.ui.DayTransitionOverlay
import com.example.game.ui.DeathCutsceneOverlay
import com.example.game.ui.EndingVictoryOverlay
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
import com.example.game.ui.StartupSplashOverlay
import com.example.game.ui.TitleMenuOverlay
import com.example.game.world.EscapeEndingKind
import com.example.ui.theme.NosferatuTheme
import kotlinx.coroutines.isActive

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
        gameViewModel.pauseAudio()
        gameViewModel.saveCurrentProgress()
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
        gameViewModel.resumeAudio()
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
    var mouseHoverLookEnabled by remember { mutableStateOf(false) }
    var showStartupSplash by rememberSaveable { mutableStateOf(true) }

    val focusRequester = remember { FocusRequester() }
    val pressedKeys = remember { HashSet<Key>() }
    var turningKeysMask by remember { mutableStateOf(0) } // bit 1 = left, bit 2 = right

    val pointerCaptureEnabled = !showStartupSplash &&
        hudState.mode == GameScreenMode.PLAYING &&
        !hudState.showSettingsModal &&
        !hudState.showInventoryModal &&
        hudState.activeNoteTitleAr == null &&
        !showLanguagePicker

    fun updateMovementFromKeys() {
        var jx = 0f
        var jy = 0f
        if (Key.W in pressedKeys || Key.DirectionUp in pressedKeys) jy += 1f
        if (Key.S in pressedKeys || Key.DirectionDown in pressedKeys) jy -= 1f
        if (Key.A in pressedKeys || Key.DirectionLeft in pressedKeys) jx -= 1f
        if (Key.D in pressedKeys || Key.DirectionRight in pressedKeys) jx += 1f
        viewModel.setJoystickInput(jx, jy)
        var turnMask = 0
        if (Key.Q in pressedKeys) turnMask = turnMask or 1
        turningKeysMask = turnMask
    }

    LaunchedEffect(
        hudState.mode,
        hudState.showSettingsModal,
        hudState.showInventoryModal,
        hudState.activeNoteTitleAr,
        showLanguagePicker
    ) {
        if (hudState.mode != GameScreenMode.PLAYING ||
            hudState.showSettingsModal ||
            hudState.showInventoryModal ||
            hudState.activeNoteTitleAr != null ||
            showLanguagePicker
        ) {
            pressedKeys.clear()
            turningKeysMask = 0
            viewModel.setJoystickInput(0f, 0f)
            viewModel.setSprintHeld(false)
        }
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(hudState.mode, turningKeysMask) {
        if (hudState.mode != GameScreenMode.PLAYING || turningKeysMask == 0) return@LaunchedEffect
        var prevNs = 0L
        while (isActive) {
            withFrameNanos { ns ->
                if (prevNs != 0L) {
                    val dt = ((ns - prevNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val sens = hudState.settings.lookSensitivity
                    if ((turningKeysMask and 1) != 0) viewModel.addLookDelta(-2.25f * dt * sens, 0f)
                    if ((turningKeysMask and 2) != 0) viewModel.addLookDelta(2.25f * dt * sens, 0f)
                }
                prevNs = ns
            }
        }
    }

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09070E))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val k = keyEvent.key
                if (keyEvent.type == KeyEventType.KeyUp) {
                    val removed = pressedKeys.remove(k)
                    if (k == Key.ShiftLeft || k == Key.ShiftRight) {
                        viewModel.setSprintHeld(false)
                    }
                    if (removed) updateMovementFromKeys()
                    return@onPreviewKeyEvent false
                }
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                val isFirstPress = pressedKeys.add(k)
                updateMovementFromKeys()

                if (k == Key.ShiftLeft || k == Key.ShiftRight) {
                    if (hudState.mode == GameScreenMode.PLAYING && (isFirstPress || keyEvent.nativeKeyEvent.repeatCount == 0)) {
                        viewModel.triggerQuickShove()
                        return@onPreviewKeyEvent true
                    }
                }
                if (!isFirstPress && keyEvent.nativeKeyEvent.repeatCount > 0) {
                    return@onPreviewKeyEvent k == Key.W || k == Key.A || k == Key.S || k == Key.D ||
                        k == Key.DirectionUp || k == Key.DirectionDown || k == Key.DirectionLeft || k == Key.DirectionRight
                }

                when (k) {
                    Key.Escape, Key.P -> {
                        when {
                            showLanguagePicker -> showLanguagePicker = false
                            hudState.activeNoteTitleAr != null -> viewModel.dismissNote()
                            hudState.showSettingsModal -> viewModel.openSettings(false)
                            hudState.showInventoryModal -> viewModel.toggleInventoryModal()
                            hudState.mode == GameScreenMode.PAUSED -> viewModel.resumeGame()
                            hudState.mode == GameScreenMode.PLAYING -> viewModel.pauseGame()
                            hudState.mode == GameScreenMode.LOBBY -> viewModel.returnToTitle()
                        }
                        true
                    }
                    Key.E, Key.Enter, Key.NumPadEnter -> {
                        when (hudState.mode) {
                            GameScreenMode.INTRO -> viewModel.skipIntro()
                            GameScreenMode.PART2_INTRO -> viewModel.skipPart2Intro()
                            GameScreenMode.PLAYING -> {
                                if (hudState.activeNoteTitleAr != null) {
                                    viewModel.dismissNote()
                                } else {
                                    viewModel.interactWithAimTarget()
                                }
                            }
                            else -> {}
                        }
                        hudState.mode == GameScreenMode.PLAYING || hudState.mode == GameScreenMode.INTRO || hudState.mode == GameScreenMode.PART2_INTRO
                    }
                    Key.Spacebar -> {
                        when (hudState.mode) {
                            GameScreenMode.INTRO -> {
                                viewModel.skipIntro()
                                true
                            }
                            GameScreenMode.PART2_INTRO -> {
                                viewModel.skipPart2Intro()
                                true
                            }
                            GameScreenMode.PLAYING -> {
                                if (hudState.activeNoteTitleAr != null) {
                                    viewModel.dismissNote()
                                } else {
                                    viewModel.toggleCrouch()
                                }
                                true
                            }
                            else -> false
                        }
                    }
                    Key.C, Key.CtrlLeft, Key.CtrlRight -> {
                        if (hudState.mode == GameScreenMode.PLAYING) {
                            viewModel.toggleCrouch()
                            true
                        } else false
                    }
                    Key.F -> {
                        if (hudState.mode == GameScreenMode.PLAYING) {
                            viewModel.toggleFlashlight()
                            true
                        } else false
                    }
                    Key.G -> {
                        if (hudState.mode == GameScreenMode.PLAYING) {
                            viewModel.throwEquippedItem()
                            true
                        } else false
                    }
                    Key.R -> {
                        if (hudState.mode == GameScreenMode.PLAYING) {
                            if (BETA_010_ACTIVE) {
                                viewModel.triggerQuickShove()
                            } else {
                                when (hudState.activeHeldItem) {
                                    ItemId.FOREST_KNIFE -> viewModel.slashForestKnife()
                                    ItemId.WOODEN_TRANQ_GUN -> viewModel.fireWoodenTranqGun()
                                    else -> viewModel.triggerQuickShove()
                                }
                            }
                            true
                        } else false
                    }
                    Key.V -> {
                        if (hudState.mode == GameScreenMode.PLAYING) {
                            viewModel.triggerQuickShove()
                            true
                        } else false
                    }
                    Key.Tab, Key.I -> {
                        if (hudState.mode == GameScreenMode.PLAYING) {
                            viewModel.toggleInventoryModal()
                            true
                        } else false
                    }
                    Key.M -> {
                        mouseHoverLookEnabled = !mouseHoverLookEnabled
                        true
                    }
                    else -> false
                }
            }
    ) {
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
        val onPrimaryMouse = remember(viewModel, hudState.mode) {
            {
                when (hudState.mode) {
                    GameScreenMode.INTRO -> viewModel.skipIntro()
                    GameScreenMode.PART2_INTRO -> viewModel.skipPart2Intro()
                    GameScreenMode.PLAYING -> viewModel.interactWithAimTarget()
                    else -> {}
                }
            }
        }
        val onSecondaryMouse = remember(viewModel, hudState.mode, hudState.activeHeldItem) {
            {
                if (hudState.mode == GameScreenMode.PLAYING) {
                    if (BETA_010_ACTIVE) {
                        viewModel.interactWithAimTarget()
                    } else {
                        when (hudState.activeHeldItem) {
                            ItemId.FOREST_KNIFE -> viewModel.slashForestKnife()
                            ItemId.WOODEN_TRANQ_GUN -> viewModel.fireWoodenTranqGun()
                            else -> viewModel.interactWithAimTarget()
                        }
                    }
                }
            }
        }
        GameViewport(
            snapshotProvider = snapshotProvider,
            onLookDrag = onLookDrag,
            batDisruptionTimer = activeBatTimer,
            dangerLevel = hudState.dangerIntensity,
            timeSec = overlayAnimTime,
            isHiding = hudState.player.isHiding,
            lookSensitivity = hudState.settings.lookSensitivity,
            graphicsQuality = hudState.settings.graphicsQuality,
            resolutionIndex = hudState.settings.resolutionIndex,
            captureProgress = captureProgress,
            onPrimaryMouseClick = onPrimaryMouse,
            onSecondaryMouseClick = onSecondaryMouse,
            mouseHoverLookEnabled = mouseHoverLookEnabled,
            onToggleMouseHoverLook = { mouseHoverLookEnabled = !mouseHoverLookEnabled },
            pointerCaptureEnabled = pointerCaptureEnabled
        )

        when (hudState.mode) {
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
                    onStartNew = { viewModel.beginLobbyStartReveal() },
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

        if (showStartupSplash) {
            StartupSplashOverlay(
                onFinished = {
                    showStartupSplash = false
                    runCatching { focusRequester.requestFocus() }
                }
            )
        }
    }
}
