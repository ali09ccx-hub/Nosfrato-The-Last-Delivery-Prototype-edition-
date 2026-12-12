package com.example

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.model.GameScreenMode
import com.example.game.state.GameViewModel
import com.example.game.ui.CapturedOverlay
import com.example.game.ui.DayTransitionOverlay
import com.example.game.ui.EndingScreen
import com.example.game.ui.GameHud
import com.example.game.ui.GameViewport
import com.example.game.ui.IntroOverlay
import com.example.game.ui.InventoryModal
import com.example.game.ui.PauseModal
import com.example.game.ui.SettingsServicesModal
import com.example.game.ui.TitleScreen
import com.example.ui.theme.NosferatuTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    private val pressedKeys = mutableSetOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        enableTrueFullscreen()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            NosferatuTheme {
                val state by gameViewModel.hudState.collectAsStateWithLifecycle()

                BackHandler(
                    enabled = state.showSettingsModal ||
                        state.mode == GameScreenMode.INVENTORY ||
                        state.mode == GameScreenMode.PAUSED ||
                        state.mode == GameScreenMode.PLAYING
                ) {
                    when {
                        state.showSettingsModal -> gameViewModel.closeSettingsModal()
                        state.activeNoteTextAr.isNotEmpty() -> gameViewModel.dismissNote()
                        state.mode == GameScreenMode.INVENTORY -> gameViewModel.toggleInventory()
                        state.mode == GameScreenMode.PAUSED -> gameViewModel.togglePause()
                        state.mode == GameScreenMode.PLAYING -> gameViewModel.togglePause()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (state.mode != GameScreenMode.TITLE) {
                        GameViewport(
                            snapshotProvider = { gameViewModel.getRenderSnapshot() },
                            onLookDrag = { dyaw, dpitch -> gameViewModel.addLookDelta(dyaw, dpitch) },
                            batDisruptionTimer = state.player.batDisruptionTimer,
                            dangerLevel = state.player.dangerLevel,
                            timeSec = state.elapsedSeconds,
                            isHiding = state.player.isHiding,
                            lookSensitivity = state.settings.lookSensitivity,
                            graphicsQuality = state.settings.graphicsQuality,
                            captureProgress = state.captureCutscene?.let { (it.timer / it.duration).coerceIn(0f, 1f) }
                        )
                    }

                    when (state.mode) {
                        GameScreenMode.TITLE -> TitleScreen(
                            hasContinue = state.hasContinueSave,
                            isMuted = state.isMuted,
                            difficulty = state.difficulty,
                            onSelectDifficulty = { gameViewModel.setDifficulty(it) },
                            onNewGame = { gameViewModel.startNewGame() },
                            onContinue = { gameViewModel.continueSavedGame() },
                            onToggleMute = { gameViewModel.toggleMute() },
                            onOpenSettings = { gameViewModel.openSettingsModal() }
                        )
                        GameScreenMode.INTRO -> IntroOverlay(
                            state = state,
                            onInteractKnock = { gameViewModel.interact() },
                            onSkipIntro = { gameViewModel.skipIntroToDayOne() }
                        )
                        GameScreenMode.CAPTURED -> CapturedOverlay(
                            captorNameAr = state.captureCutscene?.captorNameAr ?: state.caughtByNameAr
                        )
                        GameScreenMode.DAY_TRANSITION -> DayTransitionOverlay(
                            day = state.currentDay,
                            caughtBy = state.caughtByNameAr
                        )
                        GameScreenMode.PLAYING -> GameHud(
                            state = state,
                            onMoveInput = { x, y ->
                                gameViewModel.moveInputX = x
                                gameViewModel.moveInputY = y
                            },
                            onInteract = { gameViewModel.interact() },
                            onToggleSprint = { gameViewModel.toggleSprintButton() },
                            onToggleCrouch = { gameViewModel.toggleCrouch() },
                            onToggleFlashlight = { gameViewModel.toggleFlashlight() },
                            onThrowHeldTool = { gameViewModel.throwHeldTool() },
                            onSelectHotbarItem = { gameViewModel.selectInventoryItem(it) },
                            onQuickShove = { gameViewModel.performQuickShove() },
                            onOpenInventory = { gameViewModel.toggleInventory() },
                            onPause = { gameViewModel.togglePause() },
                            onDismissNote = { gameViewModel.dismissNote() }
                        )
                        GameScreenMode.INVENTORY -> InventoryModal(
                            state = state,
                            onSelectItem = { gameViewModel.selectInventoryItem(it) },
                            onDropItem = { gameViewModel.dropInventoryItem(it) },
                            onClose = { gameViewModel.toggleInventory() }
                        )
                        GameScreenMode.PAUSED -> PauseModal(
                            isMuted = state.isMuted,
                            difficulty = state.difficulty,
                            onResume = { gameViewModel.togglePause() },
                            onToggleMute = { gameViewModel.toggleMute() },
                            onOpenSettings = { gameViewModel.openSettingsModal() },
                            onRestart = { gameViewModel.startNewGame(skipIntro = true) },
                            onMainMenu = { gameViewModel.returnToTitle() }
                        )
                        GameScreenMode.GAME_OVER -> EndingScreen(
                            escaped = false,
                            daysUsed = state.currentDay,
                            caughtBy = state.caughtByNameAr,
                            elapsedSeconds = state.elapsedSeconds,
                            onPlayAgain = { gameViewModel.startNewGame() },
                            onMainMenu = { gameViewModel.returnToTitle() }
                        )
                        GameScreenMode.ESCAPED -> EndingScreen(
                            escaped = true,
                            escapeEndingTitleAr = state.escapeEndingTitleAr,
                            daysUsed = state.currentDay,
                            caughtBy = "",
                            elapsedSeconds = state.elapsedSeconds,
                            onPlayAgain = { gameViewModel.startNewGame() },
                            onMainMenu = { gameViewModel.returnToTitle() }
                        )
                    }

                    if (state.showSettingsModal) {
                        SettingsServicesModal(
                            settings = state.settings,
                            onUpdateSettings = { gameViewModel.updateSettings(it) },
                            onClose = { gameViewModel.closeSettingsModal() }
                        )
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event?.repeatCount == 0) {
            when (keyCode) {
                KeyEvent.KEYCODE_E -> {
                    gameViewModel.interact()
                    return true
                }
                KeyEvent.KEYCODE_C -> {
                    gameViewModel.toggleCrouch()
                    return true
                }
                KeyEvent.KEYCODE_F -> {
                    gameViewModel.toggleFlashlight()
                    return true
                }
                KeyEvent.KEYCODE_Q -> {
                    gameViewModel.throwHeldTool()
                    return true
                }
                KeyEvent.KEYCODE_SPACE -> {
                    gameViewModel.performQuickShove()
                    return true
                }
                KeyEvent.KEYCODE_I, KeyEvent.KEYCODE_TAB -> {
                    gameViewModel.toggleInventory()
                    return true
                }
                KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_P -> {
                    gameViewModel.togglePause()
                    return true
                }
            }
        }
        if (keyCode in listOf(
                KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_D,
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT
            )
        ) {
            pressedKeys.add(keyCode)
            syncKeyboardAxes()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (pressedKeys.remove(keyCode)) {
            syncKeyboardAxes()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun syncKeyboardAxes() {
        var x = 0f
        var y = 0f
        if (KeyEvent.KEYCODE_W in pressedKeys || KeyEvent.KEYCODE_DPAD_UP in pressedKeys) y += 1f
        if (KeyEvent.KEYCODE_S in pressedKeys || KeyEvent.KEYCODE_DPAD_DOWN in pressedKeys) y -= 1f
        if (KeyEvent.KEYCODE_D in pressedKeys || KeyEvent.KEYCODE_DPAD_RIGHT in pressedKeys) x += 1f
        if (KeyEvent.KEYCODE_A in pressedKeys || KeyEvent.KEYCODE_DPAD_LEFT in pressedKeys) x -= 1f
        gameViewModel.moveInputX = x
        gameViewModel.moveInputY = y
        gameViewModel.sprintHeld =
            KeyEvent.KEYCODE_SHIFT_LEFT in pressedKeys || KeyEvent.KEYCODE_SHIFT_RIGHT in pressedKeys
    }

    override fun onResume() {
        super.onResume()
        enableTrueFullscreen()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enableTrueFullscreen()
        }
    }

    private fun enableTrueFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
