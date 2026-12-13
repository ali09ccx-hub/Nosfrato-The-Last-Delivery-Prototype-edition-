package com.example.game.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.ai.EnemyAiEngine
import com.example.game.audio.SoundEffect
import com.example.game.audio.SoundEngine
import com.example.game.i18n.GameStrings
import com.example.game.i18n.GameWorldLocalization
import com.example.game.i18n.ToastKey
import com.example.game.model.AimTarget
import com.example.game.model.BatSwarm
import com.example.game.model.CaptureCutsceneState
import com.example.game.model.DifficultyLevel
import com.example.game.model.DoorId
import com.example.game.model.DoorState
import com.example.game.model.EnemyAiState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.FloorLevel
import com.example.game.model.FloorTrapKind
import com.example.game.model.FurnitureKind
import com.example.game.model.GameLanguage
import com.example.game.model.GameScreenMode
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.HidingSpot
import com.example.game.model.InteractionTargetKind
import com.example.game.model.InteractiveFurniture
import com.example.game.model.IntroState
import com.example.game.model.ItemId
import com.example.game.model.NoiseEvent
import com.example.game.model.NoiseFloorTrap
import com.example.game.model.PlayerState
import com.example.game.model.PuzzleProgress
import com.example.game.model.ThrownProjectile
import com.example.game.model.WorldItem
import com.example.game.render.RenderSceneSnapshot
import com.example.game.world.EscapeEndingKind
import com.example.game.world.ManorMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class GameUiState(
    val mode: GameScreenMode = GameScreenMode.TITLE,
    val difficulty: DifficultyLevel = DifficultyLevel.NORMAL,
    val settings: GameSettings = GameSettings(),
    val hasSavedGame: Boolean = false,
    val completedEndings: Set<EscapeEndingKind> = emptySet(),
    val player: PlayerState = PlayerState(
        floor = ManorMap.PLAYER_SPAWN_FLOOR,
        x = ManorMap.tileCenter(ManorMap.PLAYER_SPAWN_TILE.first, ManorMap.PLAYER_SPAWN_TILE.second).first,
        z = ManorMap.tileCenter(ManorMap.PLAYER_SPAWN_TILE.first, ManorMap.PLAYER_SPAWN_TILE.second).second,
        yaw = -PI.toFloat() * 0.5f,
        hasFlashlight = false,
        flashlightOn = false
    ),
    val doors: List<DoorState> = ManorMap.initialDoors(),
    val items: List<WorldItem> = ManorMap.initialWorldItems(),
    val furniture: List<InteractiveFurniture> = ManorMap.initialFurniture(),
    val hidingSpots: List<HidingSpot> = ManorMap.initialHidingSpots(),
    val floorTraps: List<NoiseFloorTrap> = ManorMap.initialFloorTraps(),
    val projectiles: List<ThrownProjectile> = emptyList(),
    val enemies: List<EnemyEntity> = ManorMap.initialEnemies(),
    val bats: List<BatSwarm> = ManorMap.initialBatSwarms(),
    val puzzle: PuzzleProgress = PuzzleProgress(),
    val inventory: List<ItemId> = emptyList(),
    val selectedSlot: Int = 0,
    val currentRoomAr: String = "",
    val aimTarget: AimTarget? = null,
    val aimEnemyInRange: Boolean = false,
    val aimEnemyNameAr: String = "",
    val showInventoryModal: Boolean = false,
    val showSettingsModal: Boolean = false,
    val activeNoteTitleAr: String? = null,
    val activeNoteBodyAr: String? = null,
    val toastMessageAr: String = "",
    val toastTimer: Float = 0f,
    val dangerIntensity: Float = 0f,
    val jumpscareFlash: Float = 0f,
    val activeShoveEnemyId: String? = null,
    val activeShoveEnemyNameAr: String = "",
    val shovePromptTimer: Float = 0f,
    val shoveCooldown: Float = 0f,
    val captureCutscene: CaptureCutsceneState? = null,
    val completedEnding: EscapeEndingKind? = null,
    val caughtByNameAr: String = "",
    val intro: IntroState = IntroState(),
    val loadingProgress: Float = 0f,
    val elapsedTimeSec: Float = 0f
) {
    val activeHeldItem: ItemId?
        get() = inventory.getOrNull(selectedSlot)
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val saveStore = GameSaveStore(application.applicationContext)
    private val soundEngine = SoundEngine()

    private val _state = MutableStateFlow(loadInitialUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    // Decoupled HUD flow: emits immediately on discrete changes & throttled (~8Hz) for smooth bars -> 60 FPS!
    private val _hudState = MutableStateFlow(_state.value)
    val hudState: StateFlow<GameUiState> = _hudState.asStateFlow()

    @Volatile
    private var moveInputX = 0f
    @Volatile
    private var moveInputY = 0f
    @Volatile
    private var sprintHeld = false

    private val lookLock = Any()
    private var pendingLookYaw = 0f
    private var pendingLookPitch = 0f

    private var pendingNoises = mutableListOf<NoiseEvent>()
    private var pendingProvokeScientist = false
    private var stepAccum = 0f
    private var heartbeatTimer = 0f
    private var autosaveTimer = 0f
    private var hudEmitAccum = 0f
    private var lastHudSignature = 0
    private var loadingJob: Job? = null

    init {
        val loadedSettings = saveStore.loadSettings()
        soundEngine.masterVolume = loadedSettings.masterVolume
        soundEngine.isMuted = loadedSettings.isMuted
        startGameLoop()
    }

    private fun currentLang(): GameLanguage = _state.value.settings.language

    private fun showToastKey(key: ToastKey, arg1: String = "", arg2: String = "") {
        showToast(GameWorldLocalization.toast(currentLang(), key, arg1, arg2))
    }

    private fun loadInitialUiState(): GameUiState {
        val settings = saveStore.loadSettings()
        val hasSave = saveStore.hasSave()
        val endings = saveStore.loadCompletedEndingKinds()
        return GameUiState(
            settings = settings,
            hasSavedGame = hasSave,
            completedEndings = endings,
            currentRoomAr = GameWorldLocalization.roomName(settings.language, "cell_1")
        )
    }

    fun latestRenderSnapshot(): RenderSceneSnapshot {
        val s = _state.value
        return RenderSceneSnapshot(
            mode = s.mode,
            player = s.player,
            doors = s.doors,
            items = s.items,
            furniture = s.furniture,
            hidingSpots = s.hidingSpots,
            enemies = s.enemies,
            bats = s.bats,
            floorTraps = s.floorTraps,
            projectiles = s.projectiles,
            puzzle = s.puzzle,
            intro = s.intro,
            heldItem = s.activeHeldItem,
            timeSec = s.elapsedTimeSec,
            settings = s.settings,
            captureCutscene = s.captureCutscene
        )
    }

    fun setJoystickInput(x: Float, y: Float) {
        moveInputX = x.coerceIn(-1f, 1f)
        moveInputY = y.coerceIn(-1f, 1f)
    }

    fun addLookDelta(deltaYawRad: Float, deltaPitchRad: Float) {
        synchronized(lookLock) {
            pendingLookYaw -= deltaYawRad
            pendingLookPitch += deltaPitchRad
        }
    }

    fun setSprintHeld(held: Boolean) {
        sprintHeld = held
    }

    fun toggleCrouch() {
        val s = _state.value
        if (s.mode != GameScreenMode.PLAYING || s.player.isHiding) return
        val nextCrouch = !s.player.isCrouching
        _state.value = s.copy(player = s.player.copy(isCrouching = nextCrouch))
        emitHudImmediate()
    }

    fun toggleFlashlight() {
        val s = _state.value
        if (s.mode != GameScreenMode.PLAYING) return
        if (!s.player.hasFlashlight) {
            showToastKey(ToastKey.NO_FLASHLIGHT)
            return
        }
        if (s.player.batteryLevel <= 1f) {
            showToastKey(ToastKey.BATTERY_EMPTY)
            return
        }
        val nextOn = !s.player.flashlightOn
        soundEngine.play(SoundEffect.EQUIP_TOOL, 0.55f)
        _state.value = s.copy(player = s.player.copy(flashlightOn = nextOn))
        emitHudImmediate()
    }

    fun selectHotbarSlot(index: Int) {
        val s = _state.value
        if (index !in 0..4) return
        soundEngine.play(SoundEffect.EQUIP_TOOL, 0.45f)
        _state.value = s.copy(selectedSlot = index)
        emitHudImmediate()
    }

    fun toggleInventoryModal() {
        val s = _state.value
        if (s.mode != GameScreenMode.PLAYING) return
        _state.value = s.copy(showInventoryModal = !s.showInventoryModal)
        emitHudImmediate()
    }

    fun dismissNote() {
        val s = _state.value
        _state.value = s.copy(activeNoteTitleAr = null, activeNoteBodyAr = null)
        emitHudImmediate()
    }

    fun openSettings(open: Boolean) {
        _state.value = _state.value.copy(showSettingsModal = open)
        emitHudImmediate()
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val s = _state.value
        val updated = transform(s.settings)
        saveStore.saveSettings(updated)
        soundEngine.masterVolume = updated.masterVolume
        soundEngine.isMuted = updated.isMuted
        val langChanged = updated.language != s.settings.language
        val nextRoom = if (langChanged) {
            GameWorldLocalization.roomName(updated.language, ManorMap.roomKeyAt(s.player.floor, s.player.x, s.player.z))
        } else {
            s.currentRoomAr
        }
        val nextIntro = if (langChanged && s.mode == GameScreenMode.INTRO) {
            s.intro.copy(promptAr = GameWorldLocalization.introSubtitle(updated.language, if (s.intro.timer < 1.9f) 0 else 1))
        } else {
            s.intro
        }
        _state.value = s.copy(
            settings = updated,
            currentRoomAr = nextRoom,
            intro = nextIntro,
            toastMessageAr = if (langChanged) "" else s.toastMessageAr,
            toastTimer = if (langChanged) 0f else s.toastTimer,
            activeNoteTitleAr = if (langChanged) null else s.activeNoteTitleAr,
            activeNoteBodyAr = if (langChanged) null else s.activeNoteBodyAr
        )
        emitHudImmediate()
    }

    fun setDifficulty(level: DifficultyLevel) {
        _state.value = _state.value.copy(difficulty = level)
        emitHudImmediate()
    }

    fun openLobby() {
        loadingJob?.cancel()
        moveInputX = 0f; moveInputY = 0f; sprintHeld = false
        _state.value = _state.value.copy(
            mode = GameScreenMode.LOBBY,
            showInventoryModal = false,
            showSettingsModal = false,
            activeNoteTitleAr = null,
            activeNoteBodyAr = null,
            hasSavedGame = saveStore.hasSave(),
            completedEndings = saveStore.loadCompletedEndingKinds()
        )
        emitHudImmediate()
    }

    fun pauseGame() {
        if (_state.value.mode == GameScreenMode.PLAYING) {
            saveCurrentProgress()
            _state.value = _state.value.copy(mode = GameScreenMode.PAUSED)
            emitHudImmediate()
        }
    }

    fun resumeGame() {
        if (_state.value.mode == GameScreenMode.PAUSED) {
            _state.value = _state.value.copy(mode = GameScreenMode.PLAYING)
            emitHudImmediate()
        }
    }

    fun returnToTitle() {
        loadingJob?.cancel()
        if (_state.value.mode == GameScreenMode.PLAYING || _state.value.mode == GameScreenMode.PAUSED) {
            saveCurrentProgress()
        }
        moveInputX = 0f; moveInputY = 0f; sprintHeld = false
        _state.value = _state.value.copy(
            mode = GameScreenMode.TITLE,
            showInventoryModal = false,
            showSettingsModal = false,
            activeNoteTitleAr = null,
            activeNoteBodyAr = null,
            hasSavedGame = saveStore.hasSave(),
            completedEndings = saveStore.loadCompletedEndingKinds()
        )
        emitHudImmediate()
    }

    fun startNewGameWithLoading(skipIntro: Boolean = false) {
        loadingJob?.cancel()
        moveInputX = 0f; moveInputY = 0f; sprintHeld = false
        _state.value = _state.value.copy(
            mode = GameScreenMode.LOADING,
            loadingProgress = 0f,
            showInventoryModal = false,
            showSettingsModal = false,
            activeNoteTitleAr = null,
            activeNoteBodyAr = null,
            toastMessageAr = "",
            toastTimer = 0f
        )
        emitHudImmediate()
        loadingJob = viewModelScope.launch {
            val steps = 20
            for (i in 1..steps) {
                delay(50L)
                _state.value = _state.value.copy(loadingProgress = i / steps.toFloat())
                emitHudImmediate()
            }
            delay(80L)
            startNewGame(skipIntro = skipIntro)
        }
    }

    fun continueSavedGameWithLoading() {
        loadingJob?.cancel()
        moveInputX = 0f; moveInputY = 0f; sprintHeld = false
        _state.value = _state.value.copy(
            mode = GameScreenMode.LOADING,
            loadingProgress = 0f,
            showInventoryModal = false,
            showSettingsModal = false,
            activeNoteTitleAr = null,
            activeNoteBodyAr = null,
            toastMessageAr = "",
            toastTimer = 0f
        )
        emitHudImmediate()
        loadingJob = viewModelScope.launch {
            val steps = 18
            for (i in 1..steps) {
                delay(48L)
                _state.value = _state.value.copy(loadingProgress = i / steps.toFloat())
                emitHudImmediate()
            }
            delay(70L)
            continueSavedGame()
        }
    }

    fun startNewGame(skipIntro: Boolean = false) {
        saveStore.clearSave()
        val lang = _state.value.settings.language
        val (sx, sz) = ManorMap.tileCenter(ManorMap.PLAYER_SPAWN_TILE.first, ManorMap.PLAYER_SPAWN_TILE.second)
        val freshPlayer = PlayerState(
            floor = ManorMap.PLAYER_SPAWN_FLOOR,
            x = sx,
            z = sz,
            yaw = -PI.toFloat() * 0.5f,
            pitch = 0f,
            hasFlashlight = false,
            flashlightOn = false,
            batteryLevel = 100f,
            stamina = 100f,
            spawnGraceTimer = _state.value.difficulty.spawnGraceSec
        )
        moveInputX = 0f; moveInputY = 0f; sprintHeld = false
        pendingNoises.clear()
        pendingProvokeScientist = false
        _state.value = GameUiState(
            mode = if (skipIntro) GameScreenMode.PLAYING else GameScreenMode.INTRO,
            difficulty = _state.value.difficulty,
            settings = _state.value.settings,
            hasSavedGame = false,
            completedEndings = saveStore.loadCompletedEndingKinds(),
            player = freshPlayer,
            doors = ManorMap.initialDoors(),
            items = ManorMap.initialWorldItems(),
            furniture = ManorMap.initialFurniture(),
            hidingSpots = ManorMap.initialHidingSpots(),
            floorTraps = ManorMap.initialFloorTraps(),
            enemies = ManorMap.initialEnemies(),
            bats = ManorMap.initialBatSwarms(),
            puzzle = PuzzleProgress(),
            inventory = emptyList(),
            currentRoomAr = GameWorldLocalization.roomName(lang, ManorMap.roomKeyAt(0, sx, sz)),
            intro = IntroState(timer = 0f, promptAr = GameWorldLocalization.introSubtitle(lang, 0))
        )
        soundEngine.play(SoundEffect.WIND_GUST, 0.55f)
        emitHudImmediate()
    }

    fun skipIntro() {
        if (_state.value.mode == GameScreenMode.INTRO) {
            _state.value = _state.value.copy(mode = GameScreenMode.PLAYING)
            emitHudImmediate()
        }
    }

    fun continueSavedGame() {
        val data = saveStore.loadProgress() ?: run {
            startNewGame()
            return
        }
        val lang = _state.value.settings.language
        val doors = ManorMap.initialDoors().map { d ->
            if (d.id in data.unlockedDoorIds) {
                d.copy(isLocked = false, isMetalBarred = false, isOpen = d.id == DoorId.CELL_1_DOOR, openProgress = if (d.id == DoorId.CELL_1_DOOR) 1f else 0f)
            } else d
        }
        val furniture = ManorMap.initialFurniture().map { f ->
            if (f.id in data.openedFurnitureIds) f.copy(isOpen = true, openProgress = 1f) else f
        }
        val revealedUids = furniture.filter { it.isOpen }.flatMap { it.containedItemUids }.toSet()
        val items = ManorMap.initialWorldItems().map { it ->
            val collected = it.uid in data.collectedUids
            val revealed = it.revealed || it.uid in revealedUids
            it.copy(collected = collected, revealed = revealed)
        }
        val player = PlayerState(
            floor = data.playerFloor.coerceIn(0, ManorMap.FLOOR_COUNT - 1),
            x = data.playerX,
            z = data.playerZ,
            yaw = data.playerYaw,
            hasFlashlight = data.hasFlashlight,
            flashlightOn = data.flashlightOn && data.hasFlashlight,
            batteryLevel = data.batteryLevel.coerceIn(0f, 100f),
            gunLoadedDarts = data.gunLoadedDarts.coerceIn(0, 2),
            reserveWoodenDarts = data.reserveWoodenDarts.coerceAtLeast(0)
        )
        _state.value = GameUiState(
            mode = GameScreenMode.PLAYING,
            difficulty = data.difficulty,
            settings = _state.value.settings,
            hasSavedGame = true,
            completedEndings = saveStore.loadCompletedEndingKinds(),
            player = player,
            doors = doors,
            items = items,
            furniture = furniture,
            hidingSpots = ManorMap.initialHidingSpots(),
            floorTraps = ManorMap.initialFloorTraps(),
            enemies = ManorMap.initialEnemies(),
            bats = ManorMap.initialBatSwarms(),
            puzzle = data.puzzle,
            inventory = data.inventory,
            selectedSlot = 0,
            currentRoomAr = GameWorldLocalization.roomName(lang, ManorMap.roomKeyAt(player.floor, player.x, player.z)),
            elapsedTimeSec = data.elapsedTimeSec
        )
        emitHudImmediate()
    }

    fun saveCurrentProgress() {
        val s = _state.value
        if (s.mode != GameScreenMode.PLAYING && s.mode != GameScreenMode.PAUSED) return
        val unlockedIds = s.doors.filter { !it.isLocked && !it.isMetalBarred }.map { it.id }.toSet()
        val openedFurnIds = s.furniture.filter { it.isOpen }.map { it.id }.toSet()
        val collectedUids = s.items.filter { it.collected }.map { it.uid }.toSet()
        saveStore.saveProgress(
            SavedGameData(
                playerFloor = s.player.floor,
                playerX = s.player.x,
                playerZ = s.player.z,
                playerYaw = s.player.yaw,
                hasFlashlight = s.player.hasFlashlight,
                flashlightOn = s.player.flashlightOn,
                batteryLevel = s.player.batteryLevel,
                gunLoadedDarts = s.player.gunLoadedDarts,
                reserveWoodenDarts = s.player.reserveWoodenDarts,
                difficulty = s.difficulty,
                inventory = s.inventory,
                collectedUids = collectedUids,
                unlockedDoorIds = unlockedIds,
                openedFurnitureIds = openedFurnIds,
                puzzle = s.puzzle,
                elapsedTimeSec = s.elapsedTimeSec
            )
        )
        _state.value = s.copy(hasSavedGame = true)
    }

    /**
     * Quick Shove Resist action — player taps rapidly when grabbed by an enemy to break free!
     */
    fun triggerQuickShove() {
        val s = _state.value
        val enemyId = s.activeShoveEnemyId ?: return
        soundEngine.play(SoundEffect.SHOVE_RESIST, 0.95f)
        val updatedEnemies = s.enemies.map { e ->
            if (e.id == enemyId) {
                val dx = e.x - s.player.x
                val dz = e.z - s.player.z
                val d = hypot(dx, dz).coerceAtLeast(0.01f)
                val pushX = e.x + (dx / d) * 1.2f
                val pushZ = e.z + (dz / d) * 1.2f
                val canPush = ManorMap.isWalkable(e.floor, pushX, pushZ, 0.36f, s.doors, s.puzzle)
                e.copy(
                    x = if (canPush) pushX else e.x,
                    z = if (canPush) pushZ else e.z,
                    stunnedTimer = 3.8f,
                    aiState = com.example.game.model.EnemyAiState.STUNNED
                )
            } else e
        }
        _state.value = s.copy(
            enemies = updatedEnemies,
            activeShoveEnemyId = null,
            activeShoveEnemyNameAr = "",
            shovePromptTimer = 0f,
            shoveCooldown = 14.0f
        )
        showToastKey(ToastKey.SHOVED_AWAY)
        emitHudImmediate()
    }

    /**
     * Throws the currently selected item forward with grounded 3D physics — creates a loud distraction sound
     * when it lands (great for distracting the Blind Mine Giant or Nosferatu!).
     */
    fun throwEquippedItem() {
        val s = _state.value
        if (s.mode != GameScreenMode.PLAYING || s.player.isHiding) return
        val itemId = s.activeHeldItem ?: return
        val newInv = s.inventory.toMutableList()
        if (s.selectedSlot !in newInv.indices) return
        newInv.removeAt(s.selectedSlot)

        val p = s.player
        val fx = -sin(p.yaw) * cos(p.pitch)
        val fy = sin(p.pitch).coerceIn(-0.25f, 0.45f) + 0.28f
        val fz = -cos(p.yaw) * cos(p.pitch)
        val baseY = ManorMap.groundElevationAt(p.floor, p.x, p.z)
        val droppedUid = "dropped_${itemId.name}_${System.nanoTime()}"
        val proj = ThrownProjectile(
            id = droppedUid,
            itemId = itemId,
            droppedItemUid = droppedUid,
            floor = p.floor,
            x = p.x + fx * 0.42f,
            y = baseY + (if (p.isCrouching) 0.92f else 1.42f),
            z = p.z + fz * 0.42f,
            vx = fx * 6.2f,
            vy = fy * 4.5f,
            vz = fz * 6.2f,
            rotY = p.yaw
        )
        soundEngine.play(SoundEffect.PEBBLE_TOSS, 0.65f)
        _state.value = s.copy(
            inventory = newInv,
            selectedSlot = s.selectedSlot.coerceAtMost((newInv.size - 1).coerceAtLeast(0)),
            projectiles = s.projectiles + proj
        )
        emitHudImmediate()
    }

    /**
     * Reloads the Wooden Tranquilizer Gun up to its 2-dart wooden magazine capacity.
     */
    fun reloadWoodenTranqGun() {
        val s = _state.value
        if (s.mode != GameScreenMode.PLAYING || s.player.isHiding) return
        if (s.activeHeldItem != ItemId.WOODEN_TRANQ_GUN) return
        val p = s.player
        if (p.gunReloadTimer > 0f) return
        if (p.gunLoadedDarts >= 2) {
            showToastKey(ToastKey.GUN_FULL)
            return
        }
        if (p.reserveWoodenDarts <= 0) {
            soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
            showToastKey(ToastKey.NO_RESERVE_DARTS)
            return
        }
        val toLoad = (2 - p.gunLoadedDarts).coerceAtMost(p.reserveWoodenDarts)
        val nextLoaded = p.gunLoadedDarts + toLoad
        val nextReserve = p.reserveWoodenDarts - toLoad
        soundEngine.play(SoundEffect.TRANQ_RELOAD, 0.90f)
        _state.value = s.copy(
            player = p.copy(
                gunLoadedDarts = nextLoaded,
                reserveWoodenDarts = nextReserve,
                gunReloadTimer = 0.85f
            )
        )
        showToastKey(ToastKey.GUN_RELOADED, nextLoaded.toString(), nextReserve.toString())
        emitHudImmediate()
    }

    /**
     * Fires a wooden tranquilizer dart at close or medium range (<= 12.5m) along the center crosshair.
     * - Regular characters collapse on 1 dart for difficulty.tranquilizeDurationSec (120 / 90 / 45 / 20s).
     * - Nosferatu suddenly dashes sharply LEFT on the 1st dart and collapses on the 2nd dart!
     */
    fun fireWoodenTranqGun() {
        val s = _state.value
        val lang = s.settings.language
        if (s.mode != GameScreenMode.PLAYING || s.player.isHiding) return
        if (s.activeHeldItem != ItemId.WOODEN_TRANQ_GUN) return
        val p = s.player
        if (p.gunRecoilTimer > 0f || p.gunReloadTimer > 0f) return

        if (p.gunLoadedDarts <= 0) {
            if (p.reserveWoodenDarts > 0) {
                reloadWoodenTranqGun()
            } else {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.75f)
                showToastKey(ToastKey.OUT_OF_DARTS)
            }
            return
        }

        val nextLoaded = p.gunLoadedDarts - 1
        soundEngine.play(SoundEffect.TRANQ_SHOOT, 0.95f)
        pendingNoises += NoiseEvent(
            floor = p.floor, x = p.x, z = p.z,
            radius = 12.5f, loudness = 0.65f,
            inLabZone = ManorMap.isInLabZone(p.floor, p.x, p.z)
        )

        val aimedEnemy = findAimedEnemyForGun(p, s.enemies, s.doors, s.puzzle, maxRange = 12.5f)
        if (aimedEnemy == null) {
            val farEnemy = findAimedEnemyForGun(p, s.enemies, s.doors, s.puzzle, maxRange = 28.0f)
            _state.value = s.copy(
                player = p.copy(gunLoadedDarts = nextLoaded, gunRecoilTimer = 0.28f)
            )
            if (farEnemy != null) {
                showToastKey(ToastKey.ENEMY_TOO_FAR)
            } else {
                showToastKey(ToastKey.AIM_CLOSER)
            }
            emitHudImmediate()
            return
        }

        var nextShoveId = s.activeShoveEnemyId
        var nextShoveName = s.activeShoveEnemyNameAr
        var nextShoveTimer = s.shovePromptTimer
        var feedbackMsg = ""

        val updatedEnemies = s.enemies.map { e ->
            if (e.id != aimedEnemy.id) {
                e
            } else if (e.type == EnemyType.NOSFERATU && e.nosferatuDartHits == 0) {
                // 1st wooden dart on Nosferatu -> SUDDEN SHARP DASH TO THE LEFT relative to player camera!
                val leftX = -cos(p.yaw)
                val leftZ = sin(p.yaw)
                val fwdX = -sin(p.yaw)
                val fwdZ = -cos(p.yaw)
                val dashCandidates = listOf(
                    2.25f to 0.0f,
                    1.80f to 0.25f,
                    1.80f to -0.25f,
                    1.35f to 0.0f,
                    1.00f to 0.20f,
                    0.75f to -0.20f
                )
                var destX = e.x
                var destZ = e.z
                for ((lDist, fOff) in dashCandidates) {
                    val cx = e.x + leftX * lDist + fwdX * fOff
                    val cz = e.z + leftZ * lDist + fwdZ * fOff
                    if (ManorMap.isWalkable(e.floor, cx, cz, 0.36f, s.doors, s.puzzle, ignoreUnlockedDoors = true)) {
                        destX = cx
                        destZ = cz
                        break
                    }
                }
                soundEngine.play(SoundEffect.NOSFERATU_DASH, 0.98f)
                feedbackMsg = GameWorldLocalization.toast(lang, ToastKey.NOSFERATU_DASHED)
                e.copy(
                    x = destX,
                    z = destZ,
                    nosferatuDartHits = 1,
                    dodgeFlashTimer = 0.55f,
                    aiState = EnemyAiState.CHASE,
                    targetFloor = p.floor,
                    targetX = p.x,
                    targetZ = p.z,
                    lastHeardNoiseFloor = p.floor,
                    lastHeardNoiseX = p.x,
                    lastHeardNoiseZ = p.z,
                    chaseMemoryTimer = 10.0f,
                    pathRecalcTimer = 0f
                )
            } else {
                // 1 dart collapses all regular characters; 2nd dart collapses Nosferatu!
                val koSec = s.difficulty.tranquilizeDurationSec
                soundEngine.play(SoundEffect.ENEMY_COLLAPSE, 0.95f)
                feedbackMsg = GameWorldLocalization.toast(
                    lang,
                    ToastKey.ENEMY_TRANQUILIZED,
                    GameWorldLocalization.enemyName(lang, e.type),
                    GameWorldLocalization.formatDuration(lang, koSec)
                )
                if (nextShoveId == e.id) {
                    nextShoveId = null
                    nextShoveName = ""
                    nextShoveTimer = 0f
                }
                e.copy(
                    aiState = EnemyAiState.TRANQUILIZED,
                    tranquilizedTimer = koSec,
                    nosferatuDartHits = 0,
                    dodgeFlashTimer = 0f,
                    stunnedTimer = 0f,
                    alertLevel = 0f,
                    reactionTimer = 0f,
                    path = emptyList()
                )
            }
        }

        _state.value = s.copy(
            player = p.copy(gunLoadedDarts = nextLoaded, gunRecoilTimer = 0.28f),
            enemies = updatedEnemies,
            activeShoveEnemyId = nextShoveId,
            activeShoveEnemyNameAr = nextShoveName,
            shovePromptTimer = nextShoveTimer
        )
        if (feedbackMsg.isNotEmpty()) showToast(feedbackMsg)
        emitHudImmediate()
    }

    private fun findAimedEnemyForGun(
        p: PlayerState,
        enemies: List<EnemyEntity>,
        doors: List<DoorState>,
        puzzle: PuzzleProgress,
        maxRange: Float
    ): EnemyEntity? {
        val fx = -sin(p.yaw) * cos(p.pitch)
        val fy = sin(p.pitch)
        val fz = -cos(p.yaw) * cos(p.pitch)
        val eyeY = ManorMap.groundElevationAt(p.floor, p.x, p.z) + if (p.isCrouching) 1.06f else 1.62f

        var best: EnemyEntity? = null
        var bestScore = Float.MAX_VALUE
        for (e in enemies) {
            if (e.floor != p.floor || e.aiState == EnemyAiState.TRANQUILIZED) continue
            val eGround = ManorMap.groundElevationAt(e.floor, e.x, e.z)
            val aimY = eGround + if (e.type == EnemyType.MINE_GIANT) 1.55f else 1.18f
            val dx = e.x - p.x
            val dy = aimY - eyeY
            val dz = e.z - p.z
            val d = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            if (d > maxRange || d < 0.25f) continue
            val dot = (dx * fx + dy * fy + dz * fz) / d
            // Tight aim cone at medium distance, slightly forgiving at point-blank (<3.5m)
            val minDot = if (d < 3.5f) 0.905f else 0.948f
            if (dot < minDot) continue
            if (!ManorMap.hasLineOfSight(p.floor, p.x, p.z, e.x, e.z, doors, puzzle)) continue
            val score = d * (1.2f - dot)
            if (score < bestScore) {
                bestScore = score
                best = e
            }
        }
        return best
    }

    /**
     * Contextual center-aim interaction button handler.
     */
    fun interactWithAimTarget() {
        val s = _state.value
        if (s.mode != GameScreenMode.PLAYING) return

        // Exit hiding spot if currently inside one
        if (s.player.isHiding) {
            val spot = s.hidingSpots.firstOrNull { it.id == s.player.hidingSpotId }
            val exitX = spot?.exitX ?: s.player.x
            val exitZ = spot?.exitZ ?: s.player.z
            soundEngine.play(SoundEffect.DOOR_CREAK, 0.45f)
            _state.value = s.copy(
                player = s.player.copy(isHiding = false, hidingSpotId = null, x = exitX, z = exitZ)
            )
            emitHudImmediate()
            return
        }

        val target = s.aimTarget ?: return
        when (target.kind) {
            InteractionTargetKind.ITEM -> handlePickupItem(target.targetId)
            InteractionTargetKind.DOOR -> handleInteractDoor(target.targetId)
            InteractionTargetKind.FURNITURE -> handleInteractFurniture(target.targetId)
            InteractionTargetKind.HIDING_SPOT -> handleEnterHidingSpot(target.targetId)
            InteractionTargetKind.MOUNTAIN_MECHANISM -> handleMountainMechanism()
            InteractionTargetKind.MOUNTAIN_ROAD_LOCK -> handleMountainRoadLock()
            InteractionTargetKind.MINECART -> handleMinecart()
            InteractionTargetKind.MINE_STONE_WALL -> handleMineStoneWall()
            InteractionTargetKind.NONE -> {}
        }
    }

    private fun handlePickupItem(uid: String) {
        val s = _state.value
        val lang = s.settings.language
        val worldItem = s.items.firstOrNull { it.uid == uid && !it.collected && it.revealed } ?: return

        // Flashlight equips directly to player's left hand!
        if (worldItem.itemId == ItemId.FLASHLIGHT) {
            soundEngine.play(SoundEffect.PICKUP, 0.85f)
            val updatedItems = s.items.map { if (it.uid == uid) it.copy(collected = true) else it }
            _state.value = s.copy(
                items = updatedItems,
                player = s.player.copy(hasFlashlight = true, flashlightOn = true, batteryLevel = 100f)
            )
            showToastKey(ToastKey.FLASHLIGHT_PICKED)
            emitHudImmediate()
            return
        }

        // Battery recharges flashlight immediately without taking a hotbar slot
        if (worldItem.itemId == ItemId.BATTERY) {
            soundEngine.play(SoundEffect.PICKUP, 0.80f)
            val updatedItems = s.items.map { if (it.uid == uid) it.copy(collected = true) else it }
            _state.value = s.copy(
                items = updatedItems,
                player = s.player.copy(batteryLevel = (s.player.batteryLevel + 60f).coerceAtMost(100f))
            )
            showToastKey(ToastKey.BATTERY_CHARGED)
            emitHudImmediate()
            return
        }

        // Wooden Tranquilizer Darts go directly to reserve pouch without clogging the 5 hotbar slots!
        if (worldItem.itemId == ItemId.WOODEN_DART) {
            soundEngine.play(SoundEffect.PICKUP, 0.80f)
            val updatedItems = s.items.map { if (it.uid == uid) it.copy(collected = true) else it }
            val nextReserve = s.player.reserveWoodenDarts + 1
            _state.value = s.copy(
                items = updatedItems,
                player = s.player.copy(reserveWoodenDarts = nextReserve)
            )
            showToastKey(ToastKey.DART_PICKED, nextReserve.toString())
            emitHudImmediate()
            return
        }

        if (s.inventory.size >= 5) {
            showToastKey(ToastKey.BAG_FULL)
            return
        }

        soundEngine.play(SoundEffect.PICKUP, 0.85f)
        val updatedItems = s.items.map { if (it.uid == uid) it.copy(collected = true) else it }
        val updatedInv = s.inventory + worldItem.itemId
        val nextPlayer = if (worldItem.itemId == ItemId.WOODEN_TRANQ_GUN && worldItem.uid == "wooden_tranq_gun") {
            // Gun comes preloaded with 2 wooden tranquilizer darts inside the Red Safe!
            s.player.copy(gunLoadedDarts = 2)
        } else s.player
        _state.value = s.copy(
            items = updatedItems,
            player = nextPlayer,
            inventory = updatedInv,
            selectedSlot = updatedInv.lastIndex
        )
        if (worldItem.itemId == ItemId.WOODEN_TRANQ_GUN) {
            showToastKey(ToastKey.GUN_PICKED)
        } else {
            showToastKey(ToastKey.ITEM_PICKED, GameWorldLocalization.itemName(lang, worldItem.itemId))
        }
        emitHudImmediate()
    }

    private fun handleInteractDoor(doorIdName: String) {
        val s = _state.value
        val lang = s.settings.language
        val door = s.doors.firstOrNull { it.id.name == doorIdName } ?: return
        val held = s.activeHeldItem

        // Special Ending 1 Mountain Exit Gate checks ALL 3 mountain mechanisms!
        if (door.isMountainGate && door.isLocked) {
            if (!s.puzzle.mountainHandleInstalled) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                showToastKey(ToastKey.NEED_MECH_HANDLE_FIRST)
                return
            }
            if (!s.puzzle.mountainRoadUnlocked) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                showToastKey(ToastKey.NEED_ROAD_KEY_FIRST)
                return
            }
            if (held != ItemId.MOUNTAIN_GATE_KEY && ItemId.MOUNTAIN_GATE_KEY !in s.inventory) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                showToastKey(ToastKey.NEED_MOUNTAIN_GATE_KEY)
                return
            }
            soundEngine.play(SoundEffect.ESCAPE_CHIME, 0.90f)
            val nextInv = s.inventory.filterNot { it == ItemId.MOUNTAIN_GATE_KEY }
            val nextDoors = s.doors.map {
                if (it.id == door.id) it.copy(isLocked = false, isOpen = true) else it
            }
            _state.value = s.copy(
                doors = nextDoors,
                inventory = nextInv,
                selectedSlot = s.selectedSlot.coerceAtMost((nextInv.size - 1).coerceAtLeast(0)),
                puzzle = s.puzzle.copy(mountainGateUnlocked = true)
            )
            showToastKey(ToastKey.MOUNTAIN_GATE_OPENED)
            emitHudImmediate()
            return
        }

        // Metal-barred Garden Service Door requires PLIERS
        if (door.isMetalBarred) {
            if (held == ItemId.PLIERS || ItemId.PLIERS in s.inventory) {
                soundEngine.play(SoundEffect.WIRE_CUT, 0.90f)
                val (dx, dz) = ManorMap.tileCenter(door.gridX, door.gridZ)
                pendingNoises += NoiseEvent(door.floor, dx, dz, 14f, 0.78f)
                val nextDoors = s.doors.map {
                    if (it.id == door.id) it.copy(isMetalBarred = false, isLocked = false, isOpen = true) else it
                }
                _state.value = s.copy(
                    doors = nextDoors,
                    puzzle = s.puzzle.copy(gardenServiceCleared = true)
                )
                showToastKey(ToastKey.GARDEN_BARRIER_CUT)
                emitHudImmediate()
            } else {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.75f)
                showToastKey(ToastKey.NEED_PLIERS)
            }
            return
        }

        // Key-locked doors
        if (door.isLocked) {
            val req = door.requiredKey
            if (req != null && (held == req || req in s.inventory)) {
                soundEngine.play(SoundEffect.LEVER_CLUNK, 0.85f)
                soundEngine.play(SoundEffect.DOOR_CREAK, 0.70f)
                val (dx, dz) = ManorMap.tileCenter(door.gridX, door.gridZ)
                pendingNoises += NoiseEvent(door.floor, dx, dz, 11f, 0.55f)
                val consumeKey = req != ItemId.PLIERS
                val nextInv = if (consumeKey) s.inventory.filterNot { it == req } else s.inventory
                val nextDoors = s.doors.map {
                    if (it.id == door.id) it.copy(isLocked = false, isOpen = true) else it
                }
                var nextPuzzle = s.puzzle
                if (door.id == DoorId.CELL_1_DOOR) nextPuzzle = nextPuzzle.copy(cellUnlocked = true)
                if (door.id == DoorId.BASEMENT_IRON_STORAGE_DOOR) nextPuzzle = nextPuzzle.copy(ironStorageUnlocked = true)
                if (door.id == DoorId.MANAGER_OFFICE_DOOR) nextPuzzle = nextPuzzle.copy(managerOfficeUnlocked = true)
                if (door.id == DoorId.MINE_ENTRANCE_GATE) nextPuzzle = nextPuzzle.copy(mineGateUnlocked = true)
                if (door.id == DoorId.MINE_CONTROL_DOOR) nextPuzzle = nextPuzzle.copy(mineControlUnlocked = true)

                _state.value = s.copy(
                    doors = nextDoors,
                    inventory = nextInv,
                    selectedSlot = s.selectedSlot.coerceAtMost((nextInv.size - 1).coerceAtLeast(0)),
                    puzzle = nextPuzzle
                )
                showToastKey(ToastKey.DOOR_UNLOCKED, GameWorldLocalization.doorName(lang, door.id))
                emitHudImmediate()
            } else {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.75f)
                val reqName = if (req != null) GameWorldLocalization.itemName(lang, req) else "Key"
                showToastKey(ToastKey.DOOR_LOCKED_NEED, reqName)
            }
            return
        }

        // Normal unlocked door toggle
        val opening = !door.isOpen
        soundEngine.play(if (opening) SoundEffect.DOOR_CREAK else SoundEffect.DOOR_SLAM, 0.65f)
        val (dx, dz) = ManorMap.tileCenter(door.gridX, door.gridZ)
        pendingNoises += NoiseEvent(door.floor, dx, dz, 10.5f, 0.50f, ManorMap.isInLabZone(door.floor, dx, dz))
        _state.value = s.copy(
            doors = s.doors.map { if (it.id == door.id) it.copy(isOpen = opening) else it }
        )
        emitHudImmediate()
    }

    private fun handleInteractFurniture(furnId: String) {
        val s = _state.value
        val lang = s.settings.language
        val furn = s.furniture.firstOrNull { it.id == furnId } ?: return
        val furnLabel = GameWorldLocalization.furnitureKindName(lang, furn.kind)

        // Blocked Alpha 2 Sign
        if (furn.kind == FurnitureKind.ALPHA2_SIGN) {
            val (nTitle, nBody) = GameWorldLocalization.noteContent(lang, furn.id)
            _state.value = s.copy(
                activeNoteTitleAr = nTitle,
                activeNoteBodyAr = nBody
            )
            emitHudImmediate()
            return
        }

        // Provokes the Old Mad Scientist if player touches his lab experiments!
        if (furn.provokesScientist) {
            pendingProvokeScientist = true
            soundEngine.play(SoundEffect.SCIENTIST_SHRIEK, 0.85f)
            showToastKey(ToastKey.SCIENTIST_PROVOKED)
        }

        // Note stand / Lab apparatus lore
        if (furn.kind == FurnitureKind.NOTE_STAND || furn.kind == FurnitureKind.LAB_APPARATUS) {
            val (nTitle, nBody) = GameWorldLocalization.noteContent(lang, furn.id)
            _state.value = s.copy(
                activeNoteTitleAr = nTitle,
                activeNoteBodyAr = nBody
            )
            emitHudImmediate()
            return
        }

        // Safe & Red Defense Safe require their respective keys (SAFE_KEY / DEFENSE_KEY)
        if (!furn.isOpen && furn.requiredItem != null) {
            val req = furn.requiredItem
            if (s.activeHeldItem != req && req !in s.inventory) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.75f)
                showToastKey(ToastKey.SAFE_LOCKED_NEED, GameWorldLocalization.itemName(lang, req))
                return
            }
            soundEngine.play(SoundEffect.SAFE_UNLOCK, 0.90f)
            val nextInv = s.inventory.filterNot { it == req }
            val openedFurn = s.furniture.map { if (it.id == furn.id) it.copy(isOpen = true) else it }
            val revealedItems = revealContainerItems(s.items, furn)
            val nextPuzzle = if (furn.kind == FurnitureKind.RED_SAFE) {
                s.puzzle.copy(defenseSafeOpened = true)
            } else {
                s.puzzle.copy(safeOpened = true)
            }
            val (nTitle, nBody) = if (furn.noteTextAr.isNotEmpty()) {
                GameWorldLocalization.noteContent(lang, furn.id)
            } else {
                null to null
            }
            _state.value = s.copy(
                furniture = openedFurn,
                items = revealedItems,
                inventory = nextInv,
                selectedSlot = s.selectedSlot.coerceAtMost((nextInv.size - 1).coerceAtLeast(0)),
                puzzle = nextPuzzle,
                activeNoteTitleAr = nTitle,
                activeNoteBodyAr = nBody
            )
            if (furn.kind == FurnitureKind.RED_SAFE) {
                showToastKey(ToastKey.RED_SAFE_OPENED)
            } else {
                showToastKey(ToastKey.SAFE_OPENED)
            }
            emitHudImmediate()
            return
        }

        // Open/close Drawer, Cabinet, Chest, Secret Bookshelf
        val nextOpen = !furn.isOpen
        val sfx = when (furn.kind) {
            FurnitureKind.CHEST -> SoundEffect.CHEST_OPEN
            FurnitureKind.SAFE, FurnitureKind.RED_SAFE -> SoundEffect.SAFE_UNLOCK
            else -> SoundEffect.DRAWER_OPEN
        }
        soundEngine.play(sfx, 0.72f)
        pendingNoises += NoiseEvent(furn.floor, furn.worldX, furn.worldZ, 8.5f, 0.42f, ManorMap.isInLabZone(furn.floor, furn.worldX, furn.worldZ))

        val nextFurn = s.furniture.map { if (it.id == furn.id) it.copy(isOpen = nextOpen) else it }
        val nextItems = if (nextOpen) revealContainerItems(s.items, furn) else s.items
        val hasItemsInside = nextOpen && furn.containedItemUids.any { uid -> nextItems.any { it.uid == uid && !it.collected } }
        _state.value = s.copy(furniture = nextFurn, items = nextItems)
        if (hasItemsInside) {
            showToastKey(ToastKey.FOUND_ITEM_INSIDE, furnLabel)
        } else if (nextOpen && furn.containedItemUids.isEmpty()) {
            showToastKey(ToastKey.FURNITURE_EMPTY, furnLabel)
        }
        emitHudImmediate()
    }

    /**
     * Positions revealed items cleanly INSIDE the hollow drawer tray / cabinet shelf / safe shelf
     * so they never float or clip through walls!
     */
    private fun revealContainerItems(items: List<WorldItem>, furn: InteractiveFurniture): List<WorldItem> {
        if (furn.containedItemUids.isEmpty()) return items
        val baseY = ManorMap.floorBaseY(furn.floor)
        val fwdX = sin(furn.facingYaw)
        val fwdZ = cos(furn.facingYaw)
        val rightX = cos(furn.facingYaw)
        val rightZ = -sin(furn.facingYaw)

        return items.map { item ->
            val idx = furn.containedItemUids.indexOf(item.uid)
            if (idx >= 0) {
                val sideOff = if (furn.containedItemUids.size > 1) (idx - 0.5f) * 0.28f else 0f
                val forwardOff = when (furn.kind) {
                    FurnitureKind.DRAWER -> 0.36f
                    FurnitureKind.BOOKSHELF_SECRET -> 0.08f
                    FurnitureKind.CHEST -> 0.0f
                    else -> 0.04f
                }
                val restY = baseY + when (furn.kind) {
                    FurnitureKind.DRAWER -> 0.45f
                    FurnitureKind.CABINET -> 0.72f
                    FurnitureKind.CHEST -> 0.11f
                    FurnitureKind.SAFE, FurnitureKind.RED_SAFE -> 0.625f
                    FurnitureKind.BOOKSHELF_SECRET -> 0.82f
                    else -> 0.66f
                }
                item.copy(
                    revealed = true,
                    worldX = furn.worldX + fwdX * forwardOff + rightX * sideOff,
                    worldY = restY,
                    worldZ = furn.worldZ + fwdZ * forwardOff + rightZ * sideOff
                )
            } else item
        }
    }

    private fun handleEnterHidingSpot(spotId: String) {
        val s = _state.value
        val spot = s.hidingSpots.firstOrNull { it.id == spotId } ?: return
        soundEngine.play(SoundEffect.DOOR_CREAK, 0.50f)
        _state.value = s.copy(
            player = s.player.copy(
                isHiding = true,
                hidingSpotId = spot.id,
                x = spot.worldX,
                z = spot.worldZ,
                yaw = spot.lookYaw + PI.toFloat(),
                flashlightOn = false
            )
        )
        showToastKey(ToastKey.HID_INSIDE, GameWorldLocalization.wardrobeName(s.settings.language))
        emitHudImmediate()
    }

    private fun handleMountainMechanism() {
        val s = _state.value
        if (s.puzzle.mountainHandleInstalled) {
            showToastKey(ToastKey.MECH_ALREADY_INSTALLED)
            return
        }
        if (s.activeHeldItem != ItemId.MECHANICAL_HANDLE && ItemId.MECHANICAL_HANDLE !in s.inventory) {
            soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
            showToastKey(ToastKey.NEED_MECH_HANDLE)
            return
        }
        soundEngine.play(SoundEffect.LEVER_CLUNK, 0.90f)
        val nextInv = s.inventory.filterNot { it == ItemId.MECHANICAL_HANDLE }
        _state.value = s.copy(
            inventory = nextInv,
            selectedSlot = s.selectedSlot.coerceAtMost((nextInv.size - 1).coerceAtLeast(0)),
            puzzle = s.puzzle.copy(mountainHandleInstalled = true)
        )
        showToastKey(ToastKey.MECH_INSTALLED)
        emitHudImmediate()
    }

    private fun handleMountainRoadLock() {
        val s = _state.value
        if (s.puzzle.mountainRoadUnlocked) {
            showToastKey(ToastKey.ROAD_ALREADY_OPEN)
            return
        }
        if (s.activeHeldItem != ItemId.ROAD_KEY && ItemId.ROAD_KEY !in s.inventory) {
            soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
            showToastKey(ToastKey.NEED_ROAD_KEY)
            return
        }
        soundEngine.play(SoundEffect.SAFE_UNLOCK, 0.85f)
        val nextInv = s.inventory.filterNot { it == ItemId.ROAD_KEY }
        _state.value = s.copy(
            inventory = nextInv,
            selectedSlot = s.selectedSlot.coerceAtMost((nextInv.size - 1).coerceAtLeast(0)),
            puzzle = s.puzzle.copy(mountainRoadUnlocked = true)
        )
        showToastKey(ToastKey.ROAD_UNLOCKED)
        emitHudImmediate()
    }

    private fun handleMinecart() {
        val s = _state.value
        if (s.puzzle.minecartMoved) return
        if (s.activeHeldItem != ItemId.MINECART_HANDLE && ItemId.MINECART_HANDLE !in s.inventory) {
            soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
            showToastKey(ToastKey.NEED_MINECART_HANDLE)
            return
        }
        soundEngine.play(SoundEffect.MINECART_ROLL, 0.95f)
        val (mcx, mcz) = ManorMap.MINECART_POS
        // Loud minecart rumble attracts the Blind Mine Giant to the track!
        pendingNoises += NoiseEvent(0, mcx, mcz, 24f, 0.95f)
        val nextInv = s.inventory.filterNot { it == ItemId.MINECART_HANDLE }
        _state.value = s.copy(
            inventory = nextInv,
            selectedSlot = s.selectedSlot.coerceAtMost((nextInv.size - 1).coerceAtLeast(0)),
            puzzle = s.puzzle.copy(minecartMoved = true)
        )
        showToastKey(ToastKey.MINECART_MOVED)
        emitHudImmediate()
    }

    private fun handleMineStoneWall() {
        val s = _state.value
        if (s.puzzle.mineWallBreached) return
        val (wx, wz) = ManorMap.MINE_STONE_WALL_POS

        // Step 1: Place ready fictional Blast Charge on the outer Stone Wall
        if (!s.puzzle.blastChargePlaced) {
            if (s.activeHeldItem != ItemId.BLAST_CHARGE && ItemId.BLAST_CHARGE !in s.inventory) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                showToastKey(ToastKey.NEED_BLAST_CHARGE)
                return
            }
            soundEngine.play(SoundEffect.LEVER_CLUNK, 0.85f)
            val nextInv = s.inventory.filterNot { it == ItemId.BLAST_CHARGE }
            _state.value = s.copy(
                inventory = nextInv,
                selectedSlot = s.selectedSlot.coerceAtMost((nextInv.size - 1).coerceAtLeast(0)),
                puzzle = s.puzzle.copy(blastChargePlaced = true)
            )
            showToastKey(ToastKey.CHARGE_PLACED)
            emitHudImmediate()
            return
        }

        // Step 2: Activate fictional Detonator Trigger -> Breaches Stone Wall for Ending 2!
        if (s.activeHeldItem != ItemId.DETONATOR_TRIGGER && ItemId.DETONATOR_TRIGGER !in s.inventory) {
            soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
            showToastKey(ToastKey.NEED_DETONATOR)
            return
        }
        soundEngine.play(SoundEffect.BLAST_EXPLOSION, 1.0f)
        pendingNoises += NoiseEvent(0, wx, wz, 28f, 1.0f)
        val nextInv = s.inventory.filterNot { it == ItemId.DETONATOR_TRIGGER }
        _state.value = s.copy(
            inventory = nextInv,
            selectedSlot = s.selectedSlot.coerceAtMost((nextInv.size - 1).coerceAtLeast(0)),
            puzzle = s.puzzle.copy(mineWallBreached = true),
            jumpscareFlash = 0.65f
        )
        showToastKey(ToastKey.MINE_WALL_BREACHED)
        emitHudImmediate()
    }

    private fun showToast(msg: String) {
        _state.value = _state.value.copy(toastMessageAr = msg, toastTimer = 3.2f)
    }

    private fun startGameLoop() {
        viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive) {
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastNs = nowNs

                tickFrame(dt)
                delay(16L)
            }
        }
    }

    private fun tickFrame(dt: Float) {
        val s = _state.value
        val lang = s.settings.language

        // Title palace tour camera & Lobby 3D character inspection animation time
        if (s.mode == GameScreenMode.TITLE || s.mode == GameScreenMode.LOBBY) {
            _state.value = s.copy(elapsedTimeSec = s.elapsedTimeSec + dt)
            return
        }

        if (s.mode == GameScreenMode.LOADING) {
            return
        }

        // Brief awakening intro inside Cell #1
        if (s.mode == GameScreenMode.INTRO) {
            val nt = s.intro.timer + dt
            val subtitle = GameWorldLocalization.introSubtitle(lang, if (nt < 1.9f) 0 else 1)
            if (nt >= 3.8f) {
                _state.value = s.copy(mode = GameScreenMode.PLAYING, elapsedTimeSec = s.elapsedTimeSec + dt)
                emitHudImmediate()
            } else {
                _state.value = s.copy(
                    intro = s.intro.copy(timer = nt, promptAr = subtitle),
                    elapsedTimeSec = s.elapsedTimeSec + dt
                )
                hudEmitAccum += dt
                if (hudEmitAccum >= 0.12f) {
                    hudEmitAccum = 0f
                    _hudState.value = _state.value
                }
            }
            return
        }

        // Capture jumpscare cutscene -> GAME_OVER
        if (s.mode == GameScreenMode.CAPTURED && s.captureCutscene != null) {
            val nt = s.captureCutscene.timer + dt
            if (nt >= s.captureCutscene.duration) {
                _state.value = s.copy(mode = GameScreenMode.GAME_OVER, captureCutscene = null)
                emitHudImmediate()
            } else {
                _state.value = s.copy(
                    captureCutscene = s.captureCutscene.copy(timer = nt),
                    jumpscareFlash = (1f - nt / s.captureCutscene.duration).coerceIn(0f, 1f),
                    elapsedTimeSec = s.elapsedTimeSec + dt
                )
                hudEmitAccum += dt
                if (hudEmitAccum >= 0.10f) {
                    hudEmitAccum = 0f
                    _hudState.value = _state.value
                }
            }
            return
        }

        if (s.mode != GameScreenMode.PLAYING || s.showInventoryModal || s.showSettingsModal || s.activeNoteTitleAr != null) {
            return
        }

        val frameNoises = mutableListOf<NoiseEvent>()
        if (pendingNoises.isNotEmpty()) {
            frameNoises.addAll(pendingNoises)
            pendingNoises.clear()
        }

        // 1. Apply camera look deltas
        var dyaw: Float
        var dpitch: Float
        synchronized(lookLock) {
            dyaw = pendingLookYaw
            dpitch = pendingLookPitch
            pendingLookYaw = 0f
            pendingLookPitch = 0f
        }

        var p = s.player.copy(
            yaw = s.player.yaw + dyaw,
            pitch = (s.player.pitch + dpitch).coerceIn(-1.22f, 1.22f),
            spawnGraceTimer = (s.player.spawnGraceTimer - dt).coerceAtLeast(0f),
            gunRecoilTimer = (s.player.gunRecoilTimer - dt).coerceAtLeast(0f),
            gunReloadTimer = (s.player.gunReloadTimer - dt).coerceAtLeast(0f)
        )

        // 2. Player movement, stamina, crouching stealth, staircase floor transitions
        val mag = hypot(moveInputX, moveInputY).coerceAtMost(1f)
        val wantsSprint = sprintHeld && mag > 0.25f && !p.isCrouching && !p.isHiding && p.stamina > 8f
        val isSprinting = wantsSprint
        var nextStamina = p.stamina
        if (isSprinting) {
            nextStamina = (nextStamina - dt * 22f).coerceAtLeast(0f)
        } else {
            nextStamina = (nextStamina + dt * 16f * s.difficulty.staminaRegenMultiplier).coerceAtMost(100f)
        }

        val speed = when {
            p.isHiding -> 0f
            p.isCrouching -> 1.75f
            isSprinting -> 4.35f
            else -> 2.85f
        }

        var newFloor = p.floor
        var newX = p.x
        var newZ = p.z
        var bobPhase = p.walkBobPhase
        var currentNoise = (p.noiseLevel - dt * 1.4f).coerceAtLeast(0f)

        if (!p.isHiding && mag > 0.06f) {
            val sinY = sin(p.yaw)
            val cosY = cos(p.yaw)
            val forwardX = -sinY
            val forwardZ = -cosY
            val rightX = cosY
            val rightZ = -sinY
            val vx = (forwardX * moveInputY + rightX * moveInputX) * speed
            val vz = (forwardZ * moveInputY + rightZ * moveInputX) * speed
            val candX = newX + vx * dt
            val candZ = newZ + vz * dt

            val r = 0.30f
            val moved = when {
                ManorMap.isWalkable(newFloor, candX, candZ, r, s.doors, s.puzzle) -> {
                    newX = candX; newZ = candZ; true
                }
                ManorMap.isWalkable(newFloor, candX, newZ, r, s.doors, s.puzzle) -> {
                    newX = candX; true
                }
                ManorMap.isWalkable(newFloor, newX, candZ, r, s.doors, s.puzzle) -> {
                    newZ = candZ; true
                }
                else -> false
            }

            if (moved) {
                newFloor = ManorMap.resolveFloorTransition(newFloor, newX, newZ)
                val stepDist = hypot(newX - p.x, newZ - p.z)
                bobPhase += stepDist * (if (isSprinting) 3.4f else 2.5f)
                stepAccum += stepDist

                val stepStride = when {
                    p.isCrouching -> 1.45f
                    isSprinting -> 1.25f
                    else -> 1.38f
                }
                if (stepAccum >= stepStride) {
                    stepAccum = 0f
                    val (tx, tz) = ManorMap.worldToTile(newX, newZ)
                    val tileCh = ManorMap.tileAt(newFloor, tx, tz)
                    val stepSfx = when {
                        tileCh == 'g' -> SoundEffect.STEP_GRASS
                        tileCh == ',' -> SoundEffect.STEP_WOOD
                        else -> SoundEffect.STEP_PLAYER
                    }
                    val vol = when {
                        p.isCrouching -> 0.14f
                        isSprinting -> 0.56f
                        else -> 0.34f
                    }
                    soundEngine.play(stepSfx, vol, minIntervalMs = 180L)

                    // Differentiated noise rules!
                    // Crouch = 0.0 (silent even next to Blind Mine Giant!)
                    // Walk = 0.30 (heard by Blind Mine Giant [0.06], IGNORED by Fat Cook [0.68]!)
                    // Sprint = 0.80 (heard by everyone nearby!)
                    if (!p.isCrouching) {
                        val loudness = if (isSprinting) 0.80f else 0.30f
                        val radius = if (isSprinting) 17.5f else 9.0f
                        currentNoise = maxOf(currentNoise, loudness)
                        frameNoises += NoiseEvent(
                            floor = newFloor, x = newX, z = newZ,
                            radius = radius, loudness = loudness,
                            inLabZone = ManorMap.isInLabZone(newFloor, newX, newZ)
                        )
                    }
                }
            }
        }

        // Flashlight battery drain (gentle for fun exploration)
        var battery = p.batteryLevel
        var flashOn = p.flashlightOn
        if (p.hasFlashlight && flashOn) {
            battery = (battery - dt * 0.42f * s.difficulty.batteryDrainMultiplier).coerceAtLeast(0f)
            if (battery <= 0.1f) flashOn = false
        }

        p = p.copy(
            floor = newFloor, x = newX, z = newZ,
            stamina = nextStamina, batteryLevel = battery, flashlightOn = flashOn,
            isSprinting = isSprinting, walkBobPhase = bobPhase, noiseLevel = currentNoise
        )

        // 3. Floor Noise Traps (crouching safely avoids triggering traps; attracts ONLY hearing enemies!)
        var frameToastMsg = s.toastMessageAr
        var frameToastTimer = (s.toastTimer - dt).coerceAtLeast(0f)
        val updatedTraps = s.floorTraps.map { trap ->
            var cd = (trap.cooldownTimer - dt).coerceAtLeast(0f)
            if (cd <= 0f && !p.isCrouching && !p.isHiding && trap.floor == p.floor &&
                hypot(p.x - trap.x, p.z - trap.z) < trap.radius
            ) {
                cd = 4.5f
                val sfx = if (trap.kind == FloorTrapKind.BROKEN_GLASS) SoundEffect.GLASS_CRUNCH else SoundEffect.FLOOR_CREAK
                soundEngine.play(sfx, 0.85f)
                frameNoises += NoiseEvent(
                    floor = trap.floor, x = trap.x, z = trap.z,
                    radius = 19.0f, loudness = 0.92f,
                    inLabZone = ManorMap.isInLabZone(trap.floor, trap.x, trap.z)
                )
                p = p.copy(noiseLevel = 0.95f)
                frameToastMsg = GameWorldLocalization.toast(lang, ToastKey.NOISE_TRAP_TRIGGERED)
                frameToastTimer = 2.8f
            }
            trap.copy(cooldownTimer = cd)
        }

        // 4. Update Thrown Item Projectiles with multi-bounce wall/floor physics & distraction noise!
        var updatedItems = s.items
        val remainingProjectiles = mutableListOf<ThrownProjectile>()
        for (proj in s.projectiles) {
            val nextAge = proj.age + dt
            var vx = proj.vx * (1f - (dt * 0.35f).coerceAtMost(0.3f))
            var vz = proj.vz * (1f - (dt * 0.35f).coerceAtMost(0.3f))
            var vy = proj.vy - 14.5f * dt
            var nx = proj.x + vx * dt
            var nz = proj.z + vz * dt
            var ny = proj.y + vy * dt
            var angVelX = proj.angVelX
            var angVelY = proj.angVelY
            var bounces = proj.bounces
            var emittedNoise = proj.emittedNoise

            // Independent X/Z wall collision reflection so items ricochet cleanly instead of sticking
            val rProj = 0.14f
            if (!ManorMap.isWalkable(proj.floor, nx, proj.z, rProj, s.doors, s.puzzle)) {
                nx = proj.x
                vx = -vx * 0.45f
                angVelX *= 0.65f
                if (!emittedNoise) {
                    emittedNoise = true
                    soundEngine.play(SoundEffect.ITEM_LAND, 0.72f)
                    frameNoises += NoiseEvent(
                        floor = proj.floor, x = nx, z = proj.z,
                        radius = 17.5f, loudness = 0.88f, isDecoy = true,
                        inLabZone = ManorMap.isInLabZone(proj.floor, nx, proj.z)
                    )
                }
            }
            if (!ManorMap.isWalkable(proj.floor, nx, nz, rProj, s.doors, s.puzzle)) {
                nz = proj.z
                vz = -vz * 0.45f
                angVelY *= 0.65f
                if (!emittedNoise) {
                    emittedNoise = true
                    soundEngine.play(SoundEffect.ITEM_LAND, 0.72f)
                    frameNoises += NoiseEvent(
                        floor = proj.floor, x = nx, z = nz,
                        radius = 17.5f, loudness = 0.88f, isDecoy = true,
                        inLabZone = ManorMap.isInLabZone(proj.floor, nx, nz)
                    )
                }
            }

            val groundY = ManorMap.groundElevationAt(proj.floor, nx, nz) + 0.032f
            if (ny <= groundY || nextAge > 3.2f) {
                ny = groundY
                if (!emittedNoise) {
                    emittedNoise = true
                    soundEngine.play(SoundEffect.ITEM_LAND, 0.88f)
                    frameNoises += NoiseEvent(
                        floor = proj.floor, x = nx, z = nz,
                        radius = 19.5f, loudness = 0.95f, isDecoy = true,
                        inLabZone = ManorMap.isInLabZone(proj.floor, nx, nz)
                    )
                } else if (bounces == 1) {
                    soundEngine.play(SoundEffect.ITEM_LAND, 0.42f, minIntervalMs = 70L)
                }

                val shouldSettle = bounces >= 2 || abs(vy) < 1.15f || nextAge > 3.0f
                if (shouldSettle) {
                    updatedItems = updatedItems + WorldItem(
                        uid = proj.droppedItemUid,
                        itemId = proj.itemId,
                        floor = proj.floor,
                        worldX = nx,
                        worldY = groundY,
                        worldZ = nz,
                        roomNameAr = ManorMap.roomNameAt(proj.floor, nx, nz),
                        collected = false,
                        revealed = true,
                        restingYaw = proj.rotY
                    )
                } else {
                    bounces += 1
                    vy = abs(vy) * 0.40f
                    vx *= 0.58f
                    vz *= 0.58f
                    angVelX *= 0.50f
                    angVelY *= 0.55f
                    remainingProjectiles += proj.copy(
                        x = nx, y = ny + 0.01f, z = nz,
                        vx = vx, vy = vy, vz = vz,
                        rotX = proj.rotX + angVelX * dt * 45f,
                        rotY = proj.rotY + angVelY * dt * 0.4f,
                        angVelX = angVelX, angVelY = angVelY,
                        bounces = bounces, emittedNoise = emittedNoise, age = nextAge
                    )
                }
            } else {
                remainingProjectiles += proj.copy(
                    x = nx, y = ny, z = nz,
                    vx = vx, vy = vy, vz = vz,
                    rotX = proj.rotX + angVelX * dt * 48f,
                    rotY = proj.rotY + angVelY * dt * 0.35f,
                    angVelX = angVelX, angVelY = angVelY,
                    bounces = bounces, emittedNoise = emittedNoise, age = nextAge
                )
            }
        }

        // 5. Smooth door & furniture animations
        var updatedDoors = s.doors.map { d ->
            val target = if (d.isOpen) 1f else 0f
            val nextP = moveToward(d.openProgress, target, dt * 3.0f)
            if (nextP != d.openProgress) d.copy(openProgress = nextP) else d
        }
        val updatedFurniture = s.furniture.map { f ->
            val target = if (f.isOpen) 1f else 0f
            val nextP = moveToward(f.openProgress, target, dt * 3.5f)
            if (nextP != f.openProgress) f.copy(openProgress = nextP) else f
        }

        // 6. Run 9-Character Multi-Floor AI Engine
        val provokeFlag = pendingProvokeScientist
        pendingProvokeScientist = false
        val ai = EnemyAiEngine.update(
            dt = dt,
            enemies = s.enemies,
            batSwarms = s.bats,
            player = p,
            doors = updatedDoors,
            puzzle = s.puzzle,
            noises = frameNoises,
            difficulty = s.difficulty,
            provokeScientistSignal = provokeFlag
        )

        // Enemies smoothly open unlocked doors along their patrol/chase route
        if (ai.doorsOpenedByEnemies.isNotEmpty()) {
            updatedDoors = updatedDoors.map { d ->
                if (d.id in ai.doorsOpenedByEnemies && !d.isOpen && !d.isLocked && !d.isMetalBarred) {
                    if (d.floor == p.floor) soundEngine.play(SoundEffect.DOOR_CREAK, 0.55f)
                    d.copy(isOpen = true)
                } else d
            }
        }

        // Distinct per-character audio cues
        if (ai.batAmbushTriggered) {
            soundEngine.play(SoundEffect.BAT_SCREECH, 0.90f)
            frameToastMsg = GameWorldLocalization.toast(lang, ToastKey.BAT_AMBUSH)
            frameToastTimer = 3.0f
        }
        for (type in ai.alertSfxEnemies) {
            val sfx = when (type) {
                EnemyType.NOSFERATU -> SoundEffect.NOSFERATU_HISS
                EnemyType.MAD_SCIENTIST -> SoundEffect.SCIENTIST_SHRIEK
                EnemyType.FAT_COOK -> SoundEffect.COOK_GRUNT
                EnemyType.MINE_GIANT -> SoundEffect.GIANT_STOMP
                EnemyType.SKELETON_MAIN, EnemyType.SKELETON_SECOND, EnemyType.SKELETON_GARDEN -> SoundEffect.SKELETON_RATTLE
                EnemyType.OLD_ASSISTANT -> SoundEffect.SERVANT_ALERT
            }
            soundEngine.play(sfx, 0.85f, minIntervalMs = 1500L)
        }
        for ((type, vol) in ai.stepSfxEnemies) {
            val sfx = when (type) {
                EnemyType.MINE_GIANT -> SoundEffect.GIANT_STOMP
                EnemyType.SKELETON_MAIN, EnemyType.SKELETON_SECOND, EnemyType.SKELETON_GARDEN -> SoundEffect.SKELETON_RATTLE
                else -> SoundEffect.STEP_NOSFERATU
            }
            soundEngine.play(sfx, vol, minIntervalMs = 260L)
        }

        // Danger pulse & heartbeat
        val danger = ((14f - ai.nearestThreatDistance) / 11f).coerceIn(0f, 1f)
        heartbeatTimer -= dt
        if (danger > 0.35f && heartbeatTimer <= 0f) {
            soundEngine.play(SoundEffect.HEARTBEAT, (0.28f + danger * 0.52f).coerceAtMost(0.85f))
            heartbeatTimer = (1.15f - danger * 0.65f).coerceAtLeast(0.45f)
        }

        // 7. Quick-Shove Resist & Capture Check
        var nextMode = s.mode
        var nextShoveEnemyId = s.activeShoveEnemyId
        var nextShoveEnemyName = s.activeShoveEnemyNameAr
        var nextShoveTimer = (s.shovePromptTimer - dt).coerceAtLeast(0f)
        val nextShoveCd = (s.shoveCooldown - dt).coerceAtLeast(0f)
        var nextCapture: CaptureCutsceneState? = null
        var nextCaughtName = s.caughtByNameAr
        var nextFlash = (s.jumpscareFlash - dt * 1.4f).coerceAtLeast(0f)

        if (nextShoveEnemyId != null && nextShoveTimer <= 0f) {
            // Player failed to tap Shove in time!
            val attacker = ai.enemies.firstOrNull { it.id == nextShoveEnemyId }
            val captorType = attacker?.type ?: EnemyType.NOSFERATU
            val captorDisplay = GameWorldLocalization.enemyName(lang, captorType)
            nextMode = GameScreenMode.CAPTURED
            nextCapture = CaptureCutsceneState(captorId = attacker?.id ?: "", captorType = captorType, captorNameAr = captorDisplay)
            nextCaughtName = captorDisplay
            nextShoveEnemyId = null
            nextFlash = 1f
            soundEngine.play(SoundEffect.JUMPSCARE, 1.0f)
        } else if (ai.caughtByEnemy != null && nextShoveEnemyId == null) {
            val attacker = ai.enemies.firstOrNull { it.type == ai.caughtByEnemy && it.floor == p.floor }
            val captorDisplay = GameWorldLocalization.enemyName(lang, ai.caughtByEnemy)
            if (nextShoveCd <= 0f && attacker != null) {
                // Show Quick-Shove resist button!
                nextShoveEnemyId = attacker.id
                nextShoveEnemyName = captorDisplay
                nextShoveTimer = 1.45f
                soundEngine.play(SoundEffect.CAPTURE_GRAB, 0.90f)
            } else {
                nextMode = GameScreenMode.CAPTURED
                nextCapture = CaptureCutsceneState(captorId = attacker?.id ?: "", captorType = ai.caughtByEnemy, captorNameAr = captorDisplay)
                nextCaughtName = captorDisplay
                nextFlash = 1f
                soundEngine.play(SoundEffect.JUMPSCARE, 1.0f)
            }
        }

        // 8. Check BOTH Independent Escape Endings!
        var completedEnding = s.completedEnding
        var completedEndings = s.completedEndings
        if (nextMode == GameScreenMode.PLAYING) {
            val (ptx, ptz) = ManorMap.worldToTile(p.x, p.z)
            // ENDING 1: Mountain Escape (walk out through unlocked Mountain Exit Gate at Floor 1, row 0)
            val mountainGateOpen = updatedDoors.any { it.id == DoorId.MOUNTAIN_EXIT_GATE && it.isOpen }
            if (p.floor == 1 && mountainGateOpen && ptz <= 0 && ptx in 13..15) {
                nextMode = GameScreenMode.ESCAPED
                completedEnding = EscapeEndingKind.MOUNTAIN
                saveStore.recordCompletedEnding(EscapeEndingKind.MOUNTAIN)
                saveStore.clearSave()
                completedEndings = saveStore.loadCompletedEndingKinds()
                soundEngine.play(SoundEffect.ESCAPE_CHIME, 1.0f)
            }
            // ENDING 2: Mine Escape (walk out through breached Stone Wall at Floor 0, tile (2, 0))
            if (p.floor == 0 && s.puzzle.mineWallBreached && ptz <= 0 && ptx in 1..3) {
                nextMode = GameScreenMode.ESCAPED
                completedEnding = EscapeEndingKind.MINE
                saveStore.recordCompletedEnding(EscapeEndingKind.MINE)
                saveStore.clearSave()
                completedEndings = saveStore.loadCompletedEndingKinds()
                soundEngine.play(SoundEffect.ESCAPE_CHIME, 1.0f)
            }
        }

        // 9. Aim target raycast for contextual interact button + Wooden Tranquilizer Gun target lock
        val aim = if (p.isHiding) {
            AimTarget(InteractionTargetKind.HIDING_SPOT, p.hidingSpotId ?: "", GameStrings.of(lang).exitWardrobe, 0f)
        } else {
            findBestAimTarget(lang, p, updatedDoors, updatedItems, updatedFurniture, s.hidingSpots, s.puzzle)
        }
        val aimedEnemy = if (!p.isHiding && s.activeHeldItem == ItemId.WOODEN_TRANQ_GUN) {
            findAimedEnemyForGun(p, ai.enemies, updatedDoors, s.puzzle, maxRange = 12.5f)
        } else null

        val roomName = GameWorldLocalization.roomName(lang, ManorMap.roomKeyAt(p.floor, p.x, p.z))

        val nextState = s.copy(
            mode = nextMode,
            player = p,
            doors = updatedDoors,
            items = updatedItems,
            furniture = updatedFurniture,
            floorTraps = updatedTraps,
            projectiles = remainingProjectiles,
            enemies = ai.enemies,
            bats = ai.batSwarms,
            currentRoomAr = roomName,
            aimTarget = aim,
            aimEnemyInRange = aimedEnemy != null,
            aimEnemyNameAr = aimedEnemy?.let { GameWorldLocalization.enemyName(lang, it.type) } ?: "",
            dangerIntensity = danger,
            jumpscareFlash = nextFlash,
            activeShoveEnemyId = nextShoveEnemyId,
            activeShoveEnemyNameAr = nextShoveEnemyName,
            shovePromptTimer = nextShoveTimer,
            shoveCooldown = nextShoveCd,
            captureCutscene = nextCapture,
            caughtByNameAr = nextCaughtName,
            completedEnding = completedEnding,
            completedEndings = completedEndings,
            toastTimer = frameToastTimer,
            toastMessageAr = if (frameToastTimer <= 0f) "" else frameToastMsg,
            elapsedTimeSec = s.elapsedTimeSec + dt
        )
        _state.value = nextState

        // Autosave periodically while playing
        autosaveTimer += dt
        if (autosaveTimer >= 12f && nextMode == GameScreenMode.PLAYING) {
            autosaveTimer = 0f
            saveCurrentProgress()
        }

        // Emit HUD state immediately on discrete UI changes, or at ~8Hz for smooth bars
        val sig = computeHudSignature(nextState)
        hudEmitAccum += dt
        if (sig != lastHudSignature || hudEmitAccum >= 0.125f) {
            lastHudSignature = sig
            hudEmitAccum = 0f
            _hudState.value = nextState
        }
    }

    private fun emitHudImmediate() {
        val s = _state.value
        lastHudSignature = computeHudSignature(s)
        hudEmitAccum = 0f
        _hudState.value = s
    }

    private fun computeHudSignature(s: GameUiState): Int {
        var h = s.mode.ordinal
        h = 31 * h + s.settings.language.ordinal
        h = 31 * h + s.settings.shaderQuality
        h = 31 * h + s.settings.targetFps
        h = 31 * h + s.settings.graphicsQuality.ordinal
        h = 31 * h + s.difficulty.ordinal
        h = 31 * h + (s.loadingProgress * 25f).toInt()
        h = 31 * h + s.player.floor
        h = 31 * h + (if (s.player.isCrouching) 1 else 0)
        h = 31 * h + (if (s.player.isHiding) 2 else 0)
        h = 31 * h + (if (s.player.flashlightOn) 4 else 0)
        h = 31 * h + (if (s.player.hasFlashlight) 8 else 0)
        h = 31 * h + s.selectedSlot
        h = 31 * h + s.inventory.hashCode()
        h = 31 * h + s.player.gunLoadedDarts * 7 + s.player.reserveWoodenDarts * 13
        h = 31 * h + (if (s.aimEnemyInRange) 64 else 0)
        h = 31 * h + (s.aimTarget?.targetId?.hashCode() ?: 0)
        h = 31 * h + (s.aimTarget?.labelAr?.hashCode() ?: 0)
        h = 31 * h + (s.activeShoveEnemyId?.hashCode() ?: 0)
        h = 31 * h + s.currentRoomAr.hashCode()
        h = 31 * h + s.toastMessageAr.hashCode()
        h = 31 * h + (if (s.showInventoryModal) 16 else 0)
        h = 31 * h + (if (s.showSettingsModal) 32 else 0)
        h = 31 * h + (s.activeNoteTitleAr?.hashCode() ?: 0)
        return h
    }

    /**
     * Finds the best interactable object under the center crosshair dot within reach on the player's floor.
     */
    private fun findBestAimTarget(
        lang: GameLanguage,
        p: PlayerState,
        doors: List<DoorState>,
        items: List<WorldItem>,
        furniture: List<InteractiveFurniture>,
        hidingSpots: List<HidingSpot>,
        puzzle: PuzzleProgress
    ): AimTarget? {
        val ui = GameStrings.of(lang)
        val fx = -sin(p.yaw) * cos(p.pitch)
        val fy = sin(p.pitch)
        val fz = -cos(p.yaw) * cos(p.pitch)
        val eyeY = ManorMap.groundElevationAt(p.floor, p.x, p.z) + if (p.isCrouching) 1.06f else 1.62f

        var best: AimTarget? = null
        var bestScore = Float.MAX_VALUE

        fun consider(
            kind: InteractionTargetKind,
            id: String,
            label: String,
            tx: Float,
            ty: Float,
            tz: Float,
            maxDist: Float,
            minDot: Float,
            priorityWeight: Float = 1.0f
        ) {
            val dx = tx - p.x
            val dy = ty - eyeY
            val dz = tz - p.z
            val d = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            if (d > maxDist || d < 0.05f) return
            val dot = (dx * fx + dy * fy + dz * fz) / d
            if (dot < minDot) return
            val score = d * (1.6f - dot) * priorityWeight
            if (score < bestScore) {
                bestScore = score
                best = AimTarget(kind, id, label, d)
            }
        }

        // 1. World Items (highest priority so picking up items inside open drawers/cabinets is effortless!)
        for (item in items) {
            if (item.collected || !item.revealed || item.floor != p.floor) continue
            val itemLabel = "${ui.pickUpPrefix} ${GameWorldLocalization.itemName(lang, item.itemId)}"
            consider(InteractionTargetKind.ITEM, item.uid, itemLabel, item.worldX, item.worldY + 0.06f, item.worldZ, 2.60f, 0.80f, priorityWeight = 0.68f)
        }

        // 2. Doors
        val baseY = ManorMap.floorBaseY(p.floor)
        for (d in doors) {
            if (d.floor != p.floor) continue
            val (dcx, dcz) = ManorMap.tileCenter(d.gridX, d.gridZ)
            val dName = GameWorldLocalization.doorName(lang, d.id)
            val action = when {
                d.isMetalBarred -> "${ui.cutBarrierPrefix} $dName"
                d.isLocked -> "${ui.openPrefix} $dName"
                d.isOpen -> "${ui.closePrefix} $dName"
                else -> "${ui.openPrefix} $dName"
            }
            consider(InteractionTargetKind.DOOR, d.id.name, action, dcx, baseY + 1.25f, dcz, 2.75f, 0.78f)
        }

        // 3. Interactive Furniture (Safe, Red Safe, Drawers, Cabinets, Chests, Lab Apparatus, Notes, Alpha 2 Sign)
        for (f in furniture) {
            if (f.floor != p.floor) continue
            if ((f.kind == FurnitureKind.SAFE || f.kind == FurnitureKind.RED_SAFE) && f.isOpen) continue
            val fName = GameWorldLocalization.furnitureKindName(lang, f.kind)
            val label = when (f.kind) {
                FurnitureKind.ALPHA2_SIGN -> ui.alpha2Prompt
                FurnitureKind.NOTE_STAND -> "${ui.readPrefix} $fName"
                FurnitureKind.LAB_APPARATUS -> "${ui.inspectPrefix} $fName"
                FurnitureKind.SAFE, FurnitureKind.RED_SAFE -> "${ui.openPrefix} $fName"
                else -> if (f.isOpen) "${ui.closePrefix} $fName" else "${ui.openPrefix} $fName"
            }
            consider(InteractionTargetKind.FURNITURE, f.id, label, f.worldX, f.worldY, f.worldZ, 2.65f, 0.80f)
        }

        // 4. Hiding Wardrobes
        val wardrobeTitle = GameWorldLocalization.wardrobeName(lang)
        for (h in hidingSpots) {
            if (h.floor != p.floor) continue
            consider(InteractionTargetKind.HIDING_SPOT, h.id, "${ui.hideInPrefix} $wardrobeTitle", h.worldX, baseY + 1.15f, h.worldZ, 2.55f, 0.78f)
        }

        // 5. Mountain Gate Mechanisms (Floor 1 Garden)
        if (p.floor == 1) {
            val (mx, mz) = ManorMap.MOUNTAIN_MECHANISM_POS
            if (!puzzle.mountainHandleInstalled) {
                consider(InteractionTargetKind.MOUNTAIN_MECHANISM, "mountain_mech", ui.installHandlePrompt, mx, baseY + 1.05f, mz, 2.7f, 0.78f)
            }
            val (rx, rz) = ManorMap.MOUNTAIN_ROAD_LOCK_POS
            if (!puzzle.mountainRoadUnlocked) {
                consider(InteractionTargetKind.MOUNTAIN_ROAD_LOCK, "mountain_road", ui.unlockRoadPrompt, rx, baseY + 1.05f, rz, 2.7f, 0.78f)
            }
        }

        // 6. Mine Tunnel Mechanisms (Floor 0 Mine)
        if (p.floor == 0) {
            if (!puzzle.minecartMoved) {
                val (mcx, mcz) = ManorMap.MINECART_POS
                consider(InteractionTargetKind.MINECART, "minecart", ui.moveMinecartPrompt, mcx, baseY + 0.75f, mcz, 3.0f, 0.74f)
            }
            if (!puzzle.mineWallBreached) {
                val (wx, wz) = ManorMap.MINE_STONE_WALL_POS
                val label = if (!puzzle.blastChargePlaced) ui.placeChargePrompt else ui.activateDetonatorPrompt
                consider(InteractionTargetKind.MINE_STONE_WALL, "mine_wall", label, wx, baseY + 1.25f, wz + 0.9f, 3.2f, 0.74f)
            }
        }

        return best
    }

    private fun moveToward(current: Float, target: Float, maxDelta: Float): Float {
        return when {
            current < target -> (current + maxDelta).coerceAtMost(target)
            current > target -> (current - maxDelta).coerceAtLeast(target)
            else -> target
        }
    }
}
