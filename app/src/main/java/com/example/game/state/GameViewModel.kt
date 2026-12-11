package com.example.game.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.ai.EnemyAiEngine
import com.example.game.audio.SoundEffect
import com.example.game.audio.SoundEngine
import com.example.game.model.BatSwarm
import com.example.game.model.CaptureCutsceneState
import com.example.game.model.DifficultyLevel
import com.example.game.model.DoorId
import com.example.game.model.DoorState
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import com.example.game.model.FloorTrapKind
import com.example.game.model.FurnitureKind
import com.example.game.model.GameScreenMode
import com.example.game.model.GameSettings
import com.example.game.model.HidingSpot
import com.example.game.model.InteractionPrompt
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
import com.example.game.world.EscapeRouteRegistry
import com.example.game.world.ManorMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class GameUiState(
    val mode: GameScreenMode = GameScreenMode.TITLE,
    val difficulty: DifficultyLevel = DifficultyLevel.NORMAL,
    val hasContinueSave: Boolean = false,
    val currentDay: Int = 1,
    val maxDays: Int = 5,
    val elapsedSeconds: Float = 0f,
    val player: PlayerState = defaultPlayerSpawn(),
    val inventory: List<ItemId> = emptyList(),
    val selectedItem: ItemId? = null,
    val worldItems: List<WorldItem> = ManorMap.initialWorldItems(),
    val doors: List<DoorState> = ManorMap.initialDoors(),
    val furniture: List<InteractiveFurniture> = ManorMap.initialFurniture(),
    val puzzle: PuzzleProgress = PuzzleProgress(),
    val enemies: List<EnemyEntity> = ManorMap.initialEnemies(),
    val bats: List<BatSwarm> = ManorMap.initialBatSwarms(),
    val floorTraps: List<NoiseFloorTrap> = ManorMap.initialFloorTraps(),
    val projectiles: List<ThrownProjectile> = emptyList(),
    val hidingSpots: List<HidingSpot> = ManorMap.initialHidingSpots(),
    val intro: IntroState = IntroState(),
    val prompt: InteractionPrompt = InteractionPrompt("", "", false),
    val toastMessageAr: String = "",
    val toastTimer: Float = 0f,
    val activeNoteTextAr: String = "",
    val escapeEndingTitleAr: String = "البوابة الخلفية",
    val caughtBannerTimer: Float = 0f,
    val caughtByNameAr: String = "",
    val isMuted: Boolean = false,
    val showObjectiveHint: Boolean = true,
    val settings: GameSettings = GameSettings(),
    val showSettingsModal: Boolean = false,
    val captureCutscene: CaptureCutsceneState? = null
)

private fun defaultPlayerSpawn(difficulty: DifficultyLevel = DifficultyLevel.NORMAL): PlayerState {
    val (sx, sz) = ManorMap.tileCenter(3, 20)
    return PlayerState(
        x = sx,
        y = 1.62f,
        z = sz,
        yaw = 0f,
        pitch = 0f,
        spawnGraceTimer = difficulty.spawnGraceSec,
        currentRoomAr = "زنزانة البداية"
    )
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val saveStore = GameSaveStore(application.applicationContext)
    val soundEngine = SoundEngine()

    private val initialSettings = saveStore.loadSettings().also {
        soundEngine.masterVolume = it.masterVolume
    }

    private val _uiState = MutableStateFlow(
        GameUiState(
            hasContinueSave = saveStore.hasSave(),
            settings = initialSettings,
            showObjectiveHint = initialSettings.showObjectiveHint
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    @Volatile var moveInputX: Float = 0f
    @Volatile var moveInputY: Float = 0f
    @Volatile var sprintHeld: Boolean = false

    private val pendingNoises = mutableListOf<NoiseEvent>()
    private var stepAccumulator = 0f
    private var windCooldown = 14f
    private var heartbeatCooldown = 0f
    private var dayTransitionTimer = 0f

    init {
        viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (true) {
                delay(16L)
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = now
                tickSimulation(dt)
            }
        }
    }

    fun getRenderSnapshot(): RenderSceneSnapshot {
        val s = _uiState.value
        val held = s.selectedItem ?: s.inventory.lastOrNull { it != ItemId.FLASHLIGHT && !it.isConsumableBattery }
        return RenderSceneSnapshot(
            mode = s.mode,
            player = s.player,
            doors = s.doors,
            items = s.worldItems,
            furniture = s.furniture,
            hidingSpots = s.hidingSpots,
            enemies = s.enemies,
            bats = s.bats,
            floorTraps = s.floorTraps,
            projectiles = s.projectiles,
            puzzle = s.puzzle,
            intro = s.intro,
            heldItem = held,
            timeSec = s.elapsedSeconds,
            settings = s.settings,
            captureCutscene = s.captureCutscene
        )
    }

    fun openSettingsModal() {
        _uiState.update { it.copy(showSettingsModal = true) }
    }

    fun closeSettingsModal() {
        _uiState.update { it.copy(showSettingsModal = false) }
    }

    fun updateSettings(updated: GameSettings) {
        val sanitized = updated.copy(
            lookSensitivity = updated.lookSensitivity.coerceIn(0.45f, 2.0f),
            masterVolume = updated.masterVolume.coerceIn(0f, 1f)
        )
        soundEngine.masterVolume = sanitized.masterVolume
        saveStore.saveSettings(sanitized)
        _uiState.update {
            it.copy(
                settings = sanitized,
                showObjectiveHint = sanitized.showObjectiveHint
            )
        }
    }

    fun setDifficulty(level: DifficultyLevel) {
        _uiState.update { it.copy(difficulty = level) }
    }

    fun startNewGame(skipIntro: Boolean = false) {
        val cur = _uiState.value
        val diff = cur.difficulty
        saveStore.clearSave()
        _uiState.value = GameUiState(
            mode = if (skipIntro) GameScreenMode.DAY_TRANSITION else GameScreenMode.INTRO,
            difficulty = diff,
            hasContinueSave = false,
            currentDay = 1,
            player = defaultPlayerSpawn(diff),
            worldItems = ManorMap.initialWorldItems(),
            doors = ManorMap.initialDoors(),
            furniture = ManorMap.initialFurniture(),
            hidingSpots = ManorMap.initialHidingSpots(),
            enemies = ManorMap.initialEnemies(),
            bats = ManorMap.initialBatSwarms(),
            floorTraps = ManorMap.initialFloorTraps(),
            projectiles = emptyList(),
            intro = IntroState(),
            isMuted = cur.isMuted,
            settings = cur.settings,
            showObjectiveHint = cur.settings.showObjectiveHint,
            showSettingsModal = false,
            captureCutscene = null
        )
        dayTransitionTimer = 2.6f
    }

    fun continueSavedGame() {
        val saved = saveStore.loadProgress() ?: return startNewGame()
        val restoredFurniture = ManorMap.initialFurniture().map { f ->
            if (f.id in saved.openedFurnitureIds) f.copy(isOpen = true, openProgress = 1f) else f
        }
        val revealedByFurniture = restoredFurniture
            .filter { it.isOpen && it.containedItemUid != null }
            .mapNotNull { it.containedItemUid }
            .toSet()

        val restoredItems = ManorMap.initialWorldItems().map { item ->
            item.copy(
                collected = item.uid in saved.collectedUids,
                revealed = item.revealed || (item.uid in revealedByFurniture)
            )
        }
        val restoredDoors = ManorMap.initialDoors().map { door ->
            when {
                door.id == DoorId.CELL_DOOR && saved.puzzle.cellUnlocked -> door.copy(isLocked = false)
                door.id == DoorId.STORAGE_DOOR && saved.puzzle.storageUnlocked -> door.copy(isLocked = false)
                door.id == DoorId.TUNNEL_GATE && saved.puzzle.tunnelUnlocked -> door.copy(isLocked = false)
                door.id == DoorId.BACK_ESCAPE_GATE && saved.puzzle.backGateUnlocked -> door.copy(isLocked = false, isOpen = true, openProgress = 1f)
                else -> door
            }
        }
        val spawn = defaultPlayerSpawn(saved.difficulty).copy(
            hasFlashlight = saved.hasFlashlight,
            flashlightOn = saved.hasFlashlight && saved.batteryLevel > 0f,
            batteryLevel = saved.batteryLevel
        )
        val cur = _uiState.value
        _uiState.value = GameUiState(
            mode = GameScreenMode.DAY_TRANSITION,
            difficulty = saved.difficulty,
            hasContinueSave = true,
            currentDay = saved.currentDay,
            player = spawn,
            inventory = saved.inventory,
            worldItems = restoredItems,
            doors = restoredDoors,
            furniture = restoredFurniture,
            hidingSpots = ManorMap.initialHidingSpots(),
            puzzle = saved.puzzle,
            enemies = ManorMap.initialEnemies(),
            bats = ManorMap.initialBatSwarms(),
            floorTraps = ManorMap.initialFloorTraps(),
            projectiles = emptyList(),
            isMuted = cur.isMuted,
            settings = cur.settings,
            showObjectiveHint = cur.settings.showObjectiveHint,
            showSettingsModal = false,
            captureCutscene = null
        )
        dayTransitionTimer = 2.4f
    }

    fun skipIntroToDayOne() {
        dayTransitionTimer = 2.5f
        soundEngine.play(SoundEffect.DOOR_SLAM, 0.7f)
        _uiState.update {
            it.copy(
                mode = GameScreenMode.DAY_TRANSITION,
                currentDay = 1
            )
        }
    }

    fun togglePause() {
        _uiState.update { s ->
            when (s.mode) {
                GameScreenMode.PLAYING -> s.copy(mode = GameScreenMode.PAUSED)
                GameScreenMode.PAUSED, GameScreenMode.INVENTORY -> s.copy(mode = GameScreenMode.PLAYING)
                else -> s
            }
        }
    }

    fun toggleInventory() {
        _uiState.update { s ->
            when (s.mode) {
                GameScreenMode.PLAYING -> s.copy(mode = GameScreenMode.INVENTORY)
                GameScreenMode.INVENTORY -> s.copy(mode = GameScreenMode.PLAYING)
                else -> s
            }
        }
    }

    fun dismissNote() {
        _uiState.update { it.copy(activeNoteTextAr = "") }
    }

    fun returnToTitle() {
        persistCurrentCheckpoint()
        _uiState.update {
            it.copy(
                mode = GameScreenMode.TITLE,
                hasContinueSave = saveStore.hasSave()
            )
        }
    }

    fun toggleMute() {
        val next = !soundEngine.isMuted
        soundEngine.isMuted = next
        _uiState.update { it.copy(isMuted = next) }
    }

    fun addLookDelta(deltaYaw: Float, deltaPitch: Float) {
        _uiState.update { s ->
            if (s.mode != GameScreenMode.PLAYING) return@update s
            val p = s.player
            val newYaw = p.yaw + deltaYaw
            val newPitch = (p.pitch + deltaPitch).coerceIn(-0.78f, 0.78f)
            s.copy(player = p.copy(yaw = newYaw, pitch = newPitch))
        }
    }

    fun toggleCrouch() {
        _uiState.update { s ->
            if (s.mode != GameScreenMode.PLAYING || s.player.isHiding) return@update s
            s.copy(player = s.player.copy(isCrouching = !s.player.isCrouching))
        }
    }

    fun toggleSprintButton() {
        _uiState.update { s ->
            if (s.mode != GameScreenMode.PLAYING || s.player.isHiding) return@update s
            val next = !s.player.isSprinting
            s.copy(player = s.player.copy(isSprinting = next, isCrouching = if (next) false else s.player.isCrouching))
        }
    }

    fun toggleFlashlight() {
        _uiState.update { s ->
            if (s.mode != GameScreenMode.PLAYING) return@update s
            if (!s.player.hasFlashlight) {
                return@update showToast(s, "لم تعثر على المصباح اليدوي بعد")
            }
            if (s.player.batteryLevel <= 0.1f) {
                return@update showToast(s, "البطارية فارغة! استخدم بطارية احتياطية من الحقيبة")
            }
            soundEngine.play(SoundEffect.LOCK_RATTLE, 0.4f)
            s.copy(player = s.player.copy(flashlightOn = !s.player.flashlightOn))
        }
    }

    fun tossDistractionPebble() {
        _uiState.update { s ->
            if (s.mode != GameScreenMode.PLAYING || s.player.isHiding) return@update s
            if (s.player.decoyCooldown > 0f) {
                return@update showToast(s, "انتظر قليلاً قبل رمي حجر آخر")
            }
            val p = s.player
            val (tx, tz) = computeThrowLanding(p.x, p.z, p.yaw, s.doors, maxRange = 5.4f)
            val proj = ThrownProjectile(
                id = "pebble_${System.nanoTime()}",
                itemId = null,
                droppedItemUid = null,
                startX = p.x,
                startY = p.y - 0.25f,
                startZ = p.z,
                targetX = tx,
                targetY = 0.15f,
                targetZ = tz
            )
            soundEngine.play(SoundEffect.SHOVE_RESIST, 0.35f)
            showToast(
                s.copy(
                    projectiles = s.projectiles + proj,
                    player = p.copy(decoyCooldown = 2.8f, handSwingTimer = 0.30f)
                ),
                "رميت حجراً — يتجه الأعداء إلى مكان السقوط!"
            )
        }
    }

    fun throwHeldTool() {
        _uiState.update { s ->
            if (s.mode != GameScreenMode.PLAYING || s.player.isHiding) return@update s
            val targetItem = s.selectedItem
                ?: s.inventory.lastOrNull { it != ItemId.FLASHLIGHT && !it.isConsumableBattery }
                ?: s.inventory.lastOrNull()
                ?: return@update showToast(s, "لا توجد أداة في الحقيبة لرميها — استخدم زر الحجر")

            val newInv = s.inventory.toMutableList()
            val removed = newInv.remove(targetItem)
            if (!removed) return@update s

            val stillHasFlash = ItemId.FLASHLIGHT in newInv
            val p = s.player
            val (tx, tz) = computeThrowLanding(p.x, p.z, p.yaw, s.doors, maxRange = 5.0f)

            val reusableUid = s.worldItems.firstOrNull { it.itemId == targetItem && it.collected }?.uid
                ?: "dropped_${targetItem.name}_${System.nanoTime()}"

            val proj = ThrownProjectile(
                id = "throw_${System.nanoTime()}",
                itemId = targetItem,
                droppedItemUid = reusableUid,
                startX = p.x + sin(p.yaw) * 0.25f,
                startY = p.y - 0.22f,
                startZ = p.z - cos(p.yaw) * 0.25f,
                targetX = tx,
                targetY = 0.25f,
                targetZ = tz
            )

            soundEngine.play(SoundEffect.SHOVE_RESIST, 0.42f)
            val ns = s.copy(
                inventory = newInv,
                selectedItem = null,
                projectiles = s.projectiles + proj,
                player = p.copy(
                    hasFlashlight = stillHasFlash,
                    flashlightOn = stillHasFlash && p.flashlightOn,
                    handSwingTimer = 0.30f
                )
            )
            persistState(ns)
            showToast(ns, "رميت ${targetItem.titleAr}! سيُصدر صوتاً ويجذب الأعداء")
        }
    }

    fun cycleHeldItem() {
        _uiState.update { s ->
            val tools = s.inventory.filter { !it.isConsumableBattery }
            if (tools.isEmpty()) return@update s
            val cur = s.selectedItem ?: tools.last()
            val idx = tools.indexOf(cur)
            val next = tools[(idx + 1) % tools.size]
            soundEngine.play(SoundEffect.EQUIP_TOOL, 0.55f, 120L)
            s.copy(selectedItem = next, player = s.player.copy(handSwingTimer = 0.22f))
        }
    }

    private fun computeThrowLanding(
        startX: Float,
        startZ: Float,
        yaw: Float,
        doors: List<DoorState>,
        maxRange: Float
    ): Pair<Float, Float> {
        val dx = sin(yaw)
        val dz = -cos(yaw)
        var lastSafeX = startX + dx * 0.45f
        var lastSafeZ = startZ + dz * 0.45f
        if (!ManorMap.isWalkable(lastSafeX, lastSafeZ, 0.26f, doors)) {
            lastSafeX = startX
            lastSafeZ = startZ
        }
        val steps = (maxRange / 0.25f).toInt().coerceAtLeast(1)
        for (i in 2..steps) {
            val dist = i * 0.25f
            val cx = startX + dx * dist
            val cz = startZ + dz * dist
            if (ManorMap.isWalkable(cx, cz, 0.28f, doors)) {
                lastSafeX = cx
                lastSafeZ = cz
            } else {
                break
            }
        }
        return lastSafeX to lastSafeZ
    }

    fun selectInventoryItem(itemId: ItemId) {
        _uiState.update { s ->
            if (itemId.isConsumableBattery) {
                if (!s.player.hasFlashlight) {
                    return@update showToast(s, "تحتاج إلى المصباح اليدوي أولاً")
                }
                val newBat = (s.player.batteryLevel + 50f).coerceAtMost(100f)
                val newInv = s.inventory.toMutableList()
                newInv.remove(itemId)
                soundEngine.play(SoundEffect.PICKUP, 0.7f)
                return@update showToast(
                    s.copy(
                        inventory = newInv,
                        selectedItem = null,
                        player = s.player.copy(batteryLevel = newBat, flashlightOn = true)
                    ),
                    "تم شحن المصباح اليدوي (${newBat.toInt()}%)"
                )
            }
            val nextSelected = if (s.selectedItem == itemId) null else itemId
            soundEngine.play(SoundEffect.EQUIP_TOOL, 0.55f, 120L)
            s.copy(selectedItem = nextSelected)
        }
    }

    fun interact() {
        val s = _uiState.value
        if (s.mode == GameScreenMode.INTRO) {
            advanceIntroInteraction()
            return
        }
        if (s.mode != GameScreenMode.PLAYING) return

        if (s.activeNoteTextAr.isNotEmpty()) {
            dismissNote()
            return
        }

        if (s.player.isHiding) {
            val spot = s.hidingSpots.firstOrNull { it.id == s.player.hidingSpotId }
            _uiState.update { cur ->
                soundEngine.play(SoundEffect.DOOR_CREAK, 0.45f)
                cur.copy(
                    player = cur.player.copy(
                        isHiding = false,
                        hidingSpotId = null,
                        x = spot?.exitX ?: cur.player.x,
                        z = spot?.exitZ ?: cur.player.z,
                        handSwingTimer = 0.30f
                    )
                )
            }
            return
        }

        val prompt = s.prompt
        if (prompt.targetKind == InteractionTargetKind.NONE) return

        _uiState.update { it.copy(player = it.player.copy(handSwingTimer = 0.30f)) }

        when (prompt.targetKind) {
            InteractionTargetKind.ITEM -> handlePickupItem(prompt.targetId)
            InteractionTargetKind.DOOR -> handleDoorInteract(prompt.targetId)
            InteractionTargetKind.FURNITURE -> handleFurnitureInteract(prompt.targetId)
            InteractionTargetKind.ELECTRICAL_PANEL -> handleElectricalPanel()
            InteractionTargetKind.GATE_WIRES -> handleGateWires()
            InteractionTargetKind.GATE_MECHANISM -> handleGateMechanism()
            InteractionTargetKind.HIDING_SPOT -> handleEnterHidingSpot(prompt.targetId)
            InteractionTargetKind.TRAIN_CONSOLE -> handleTrainConsole()
            InteractionTargetKind.NONE -> Unit
        }
    }

    private fun advanceIntroInteraction() {
        _uiState.update { s ->
            if (s.intro.stage == 0) {
                soundEngine.play(SoundEffect.KNOCK_DOOR, 0.9f)
                s.copy(
                    intro = s.intro.copy(
                        stage = 1,
                        timer = 0f,
                        promptAr = "الباب الكبير يفتح ببطء..."
                    )
                )
            } else s
        }
    }

    private fun handlePickupItem(uid: String) {
        _uiState.update { s ->
            val target = s.worldItems.firstOrNull { it.uid == uid && !it.collected && it.revealed } ?: return@update s
            if (!target.itemId.isConsumableBattery && target.itemId in s.inventory) {
                return@update showToast(s, "تم جمع ${target.itemId.titleAr} مسبقاً")
            }

            val updatedItems = s.worldItems.map { if (it.uid == uid) it.copy(collected = true) else it }
            soundEngine.play(SoundEffect.PICKUP, 0.85f)

            val updatedState = when (target.itemId) {
                ItemId.FLASHLIGHT -> {
                    s.copy(
                        worldItems = updatedItems,
                        inventory = s.inventory + target.itemId,
                        player = s.player.copy(hasFlashlight = true, flashlightOn = true)
                    )
                }
                ItemId.BATTERY -> {
                    if (s.player.hasFlashlight && s.player.batteryLevel < 95f) {
                        val boosted = (s.player.batteryLevel + 45f).coerceAtMost(100f)
                        s.copy(
                            worldItems = updatedItems,
                            player = s.player.copy(batteryLevel = boosted)
                        )
                    } else {
                        s.copy(worldItems = updatedItems, inventory = s.inventory + target.itemId)
                    }
                }
                else -> {
                    s.copy(
                        worldItems = updatedItems,
                        inventory = s.inventory + target.itemId,
                        selectedItem = target.itemId
                    )
                }
            }
            persistState(updatedState)
            showToast(updatedState, "تم جمع: ${target.itemId.titleAr}")
        }
    }

    private fun handleFurnitureInteract(furnId: String) {
        _uiState.update { s ->
            val idx = s.furniture.indexOfFirst { it.id == furnId }
            if (idx < 0) return@update s
            val furn = s.furniture[idx]

            when (furn.kind) {
                FurnitureKind.NOTE -> {
                    soundEngine.play(SoundEffect.PICKUP, 0.55f)
                    return@update s.copy(activeNoteTextAr = furn.noteTextAr)
                }
                FurnitureKind.GRAMOPHONE -> {
                    val updated = s.furniture.toMutableList()
                    updated[idx] = furn.copy(isOpen = true)
                    soundEngine.play(SoundEffect.GRAMOPHONE_PLAY, 0.9f)
                    pendingNoises.add(NoiseEvent(furn.worldX, furn.worldZ, radius = 19.0f, isDecoy = true))
                    return@update showToast(
                        s.copy(furniture = updated),
                        "شغّلت حاكي القصر — يتجه الأعداء نحو الصوت!"
                    )
                }
                FurnitureKind.CABINET, FurnitureKind.DRAWER, FurnitureKind.CHEST -> {
                    if (furn.isOpen) {
                        return@update showToast(s, "${furn.nameAr} مفتوحة بالفعل")
                    }
                    val updatedFurn = s.furniture.toMutableList()
                    updatedFurn[idx] = furn.copy(isOpen = true)

                    val sound = when (furn.kind) {
                        FurnitureKind.DRAWER -> SoundEffect.DRAWER_OPEN
                        FurnitureKind.CHEST -> SoundEffect.CHEST_OPEN
                        else -> SoundEffect.DOOR_CREAK
                    }
                    soundEngine.play(sound, 0.85f)
                    pendingNoises.add(NoiseEvent(furn.worldX, furn.worldZ, radius = 4.5f))

                    var revealedItemName = ""
                    val updatedItems = s.worldItems.map { item ->
                        if (item.uid == furn.containedItemUid) {
                            revealedItemName = item.itemId.titleAr
                            item.copy(revealed = true)
                        } else item
                    }
                    val ns = s.copy(furniture = updatedFurn, worldItems = updatedItems)
                    persistState(ns)
                    val msg = if (revealedItemName.isNotEmpty()) {
                        "فتحت ${furn.nameAr} ووجدت: $revealedItemName!"
                    } else {
                        "فتحت ${furn.nameAr} — فارغة"
                    }
                    return@update showToast(ns, msg)
                }
            }
        }
    }

    private fun handleDoorInteract(doorName: String) {
        _uiState.update { s ->
            val idx = s.doors.indexOfFirst { it.id.name == doorName }
            if (idx < 0) return@update s
            val door = s.doors[idx]

            if (door.isEscapeGate) {
                if (door.isLocked) {
                    val p = s.puzzle
                    if (!p.powerRestored) {
                        soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                        return@update showToast(s, "البوابة بلا كهرباء! شغّل لوحة الكهرباء في الممر الرئيسي")
                    }
                    if (!p.wiresCut) {
                        soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                        return@update showToast(s, "الأسلاك الكهربائية تعيق البوابة — اقطعها بقاطع الأسلاك")
                    }
                    if (!p.leverInstalled) {
                        soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                        return@update showToast(s, "آلية البوابة ينقصها الذراع المعدني")
                    }
                    if (s.selectedItem != null && s.selectedItem != ItemId.GATE_KEY) {
                        soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                        return@update showToast(s, "لا يمكن استخدام ${s.selectedItem.titleAr} هنا")
                    }
                    if (ItemId.GATE_KEY !in s.inventory) {
                        soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                        return@update showToast(s, "تحتاج إلى مفتاح البوابة لفتحها")
                    }
                    val updatedDoors = s.doors.toMutableList()
                    updatedDoors[idx] = door.copy(isLocked = false, isOpen = true)
                    soundEngine.play(SoundEffect.DOOR_CREAK, 0.9f)
                    soundEngine.play(SoundEffect.ESCAPE_CHIME, 0.85f)
                    val newPuzzle = p.copy(backGateUnlocked = true)
                    val ns = s.copy(doors = updatedDoors, puzzle = newPuzzle, selectedItem = null)
                    persistState(ns)
                    return@update showToast(ns, "تم فتح بوابة الهروب الخلفية! اخرج الآن!")
                } else {
                    val updatedDoors = s.doors.toMutableList()
                    updatedDoors[idx] = door.copy(isOpen = !door.isOpen)
                    soundEngine.play(SoundEffect.DOOR_CREAK, 0.8f)
                    return@update s.copy(doors = updatedDoors)
                }
            }

            if (door.isLocked) {
                val req = door.requiredKey
                if (s.selectedItem != null && s.selectedItem != req) {
                    soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                    return@update showToast(s, "لا يمكن استخدام ${s.selectedItem.titleAr} هنا")
                }
                if (req == null || req !in s.inventory) {
                    soundEngine.play(SoundEffect.LOCK_RATTLE, 0.75f)
                    return@update showToast(s, "مغلق — تحتاج إلى: ${req?.titleAr ?: "مفتاح"}")
                }
                val updatedDoors = s.doors.toMutableList()
                updatedDoors[idx] = door.copy(isLocked = false, isOpen = true)
                val newPuzzle = when (door.id) {
                    DoorId.CELL_DOOR -> s.puzzle.copy(cellUnlocked = true)
                    DoorId.STORAGE_DOOR -> s.puzzle.copy(storageUnlocked = true)
                    DoorId.TUNNEL_GATE -> s.puzzle.copy(tunnelUnlocked = true)
                    else -> s.puzzle
                }
                soundEngine.play(SoundEffect.DOOR_CREAK, 0.85f)
                pendingNoises.add(NoiseEvent(s.player.x, s.player.z, radius = 6.5f))
                val ns = s.copy(doors = updatedDoors, puzzle = newPuzzle, selectedItem = null)
                persistState(ns)
                return@update showToast(ns, "تم فتح ${door.nameAr} باستخدام ${req.titleAr}")
            }

            val updatedDoors = s.doors.toMutableList()
            updatedDoors[idx] = door.copy(isOpen = !door.isOpen)
            soundEngine.play(SoundEffect.DOOR_CREAK, 0.7f)
            pendingNoises.add(NoiseEvent(s.player.x, s.player.z, radius = 5.5f))
            s.copy(doors = updatedDoors)
        }
    }

    private fun handleElectricalPanel() {
        _uiState.update { s ->
            val p = s.puzzle
            if (!p.panelCoverRemoved) {
                if (s.selectedItem != null && s.selectedItem != ItemId.SCREWDRIVER) {
                    soundEngine.play(SoundEffect.LOCK_RATTLE, 0.6f)
                    return@update showToast(s, "لا يمكن استخدام ${s.selectedItem.titleAr} هنا")
                }
                if (ItemId.SCREWDRIVER !in s.inventory) {
                    soundEngine.play(SoundEffect.LOCK_RATTLE, 0.6f)
                    return@update showToast(s, "غطاء اللوحة مثبت ببراغي — تحتاج إلى مفك براغي (ابحث في درج المطبخ)")
                }
                soundEngine.play(SoundEffect.LEVER_CLUNK, 0.75f)
                val ns = s.copy(puzzle = p.copy(panelCoverRemoved = true), selectedItem = null)
                persistState(ns)
                return@update showToast(ns, "أزلت غطاء لوحة الكهرباء بمفك البراغي")
            }

            if (!p.powerRestored) {
                if (s.selectedItem != null && s.selectedItem != ItemId.ELECTRICAL_FUSE) {
                    soundEngine.play(SoundEffect.LOCK_RATTLE, 0.6f)
                    return@update showToast(s, "لا يمكن استخدام ${s.selectedItem.titleAr} هنا")
                }
                if (ItemId.ELECTRICAL_FUSE !in s.inventory) {
                    return@update showToast(s, "ينقص اللوحة مصهر كهربائي لإعادة الطاقة")
                }
                soundEngine.play(SoundEffect.SPARK_FUSE, 0.85f)
                pendingNoises.add(NoiseEvent(s.player.x, s.player.z, radius = 9.0f))
                val ns = s.copy(puzzle = p.copy(powerRestored = true), selectedItem = null)
                persistState(ns)
                return@update showToast(ns, "تم تركيب المصهر! عادت الكهرباء للبوابة الخلفية ومحطة القطار!")
            }

            showToast(s, "لوحة الكهرباء تعمل بالفعل")
        }
    }

    private fun handleGateWires() {
        _uiState.update { s ->
            val p = s.puzzle
            if (p.wiresCut) return@update s
            if (s.selectedItem != null && s.selectedItem != ItemId.WIRE_CUTTERS) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.6f)
                return@update showToast(s, "لا يمكن استخدام ${s.selectedItem.titleAr} هنا")
            }
            if (ItemId.WIRE_CUTTERS !in s.inventory) {
                soundEngine.play(SoundEffect.SPARK_FUSE, 0.45f)
                return@update showToast(s, "أسلاك متشابكة تعيق البوابة — تحتاج إلى قاطع أسلاك")
            }
            soundEngine.play(SoundEffect.WIRE_CUT, 0.85f)
            pendingNoises.add(NoiseEvent(s.player.x, s.player.z, radius = 8.0f))
            val ns = s.copy(puzzle = p.copy(wiresCut = true), selectedItem = null)
            persistState(ns)
            showToast(ns, "قطعت الأسلاك المعيقة عن بوابة الهروب!")
        }
    }

    private fun handleGateMechanism() {
        _uiState.update { s ->
            val p = s.puzzle
            if (p.leverInstalled) {
                return@update showToast(s, "الذراع المعدني مثبت في الآلية. استخدم مفتاح البوابة على البوابة!")
            }
            if (s.selectedItem != null && s.selectedItem != ItemId.METAL_LEVER) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.6f)
                return@update showToast(s, "لا يمكن استخدام ${s.selectedItem.titleAr} هنا")
            }
            if (ItemId.METAL_LEVER !in s.inventory) {
                return@update showToast(s, "آلية البوابة تحتاج إلى ذراع معدني")
            }
            soundEngine.play(SoundEffect.LEVER_CLUNK, 0.9f)
            pendingNoises.add(NoiseEvent(s.player.x, s.player.z, radius = 7.5f))
            val ns = s.copy(puzzle = p.copy(leverInstalled = true), selectedItem = null)
            persistState(ns)
            showToast(ns, "تم تثبيت الذراع المعدني في آلية البوابة!")
        }
    }

    private fun handleTrainConsole() {
        _uiState.update { s ->
            val p = s.puzzle
            if (!p.powerRestored) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                return@update showToast(s, "القطار بلا كهرباء! شغّل لوحة الكهرباء في الممر الرئيسي أولاً")
            }
            if (s.selectedItem != null && s.selectedItem != ItemId.TRAIN_KEY) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                return@update showToast(s, "لا يمكن استخدام ${s.selectedItem.titleAr} هنا")
            }
            if (ItemId.TRAIN_KEY !in s.inventory) {
                soundEngine.play(SoundEffect.LOCK_RATTLE, 0.7f)
                return@update showToast(s, "لوحة القطار تحتاج إلى مفتاح القطار (داخل صندوق غرفة التخزين)")
            }
            soundEngine.play(SoundEffect.TRAIN_ESCAPE, 0.95f)
            soundEngine.play(SoundEffect.ESCAPE_CHIME, 0.85f)
            saveStore.clearSave()
            s.copy(
                mode = GameScreenMode.ESCAPED,
                puzzle = p.copy(trainActivated = true),
                selectedItem = null,
                escapeEndingTitleAr = "القطار تحت الأرض",
                hasContinueSave = false
            )
        }
    }

    private fun handleEnterHidingSpot(spotId: String) {
        _uiState.update { s ->
            val spot = s.hidingSpots.firstOrNull { it.id == spotId } ?: return@update s
            soundEngine.play(SoundEffect.DOOR_CREAK, 0.55f)
            showToast(
                s.copy(
                    player = s.player.copy(
                        isHiding = true,
                        hidingSpotId = spot.id,
                        x = spot.worldX,
                        z = spot.worldZ,
                        yaw = spot.lookYaw,
                        flashlightOn = false,
                        noiseLevel = 0f
                    )
                ),
                "أنت مختبئ داخل ${spot.nameAr} — التزم الهدوء"
            )
        }
    }

    private fun tickSimulation(dt: Float) {
        val current = _uiState.value
        if (current.showSettingsModal) return
        when (current.mode) {
            GameScreenMode.INTRO -> tickIntro(dt)
            GameScreenMode.DAY_TRANSITION -> {
                dayTransitionTimer -= dt
                if (dayTransitionTimer <= 0f) {
                    _uiState.update { it.copy(mode = GameScreenMode.PLAYING) }
                }
            }
            GameScreenMode.CAPTURED -> tickCaptured(dt)
            GameScreenMode.PLAYING -> tickPlaying(dt)
            else -> Unit
        }
    }

    private fun tickCaptured(dt: Float) {
        val s = _uiState.value
        val cap = s.captureCutscene ?: run {
            finalizeCaptureCutscene(s)
            return
        }
        val nextTimer = cap.timer + dt
        if (nextTimer >= cap.duration) {
            finalizeCaptureCutscene(s)
        } else {
            _uiState.update {
                it.copy(
                    elapsedSeconds = it.elapsedSeconds + dt,
                    captureCutscene = cap.copy(timer = nextTimer)
                )
            }
        }
    }

    private fun tickIntro(dt: Float) {
        _uiState.update { s ->
            val intro = s.intro
            val nextTime = s.elapsedSeconds + dt
            when (intro.stage) {
                0 -> s.copy(elapsedSeconds = nextTime)
                1 -> {
                    val t = intro.timer + dt
                    val open = (t / 1.4f).coerceIn(0f, 1f)
                    if (t == dt) soundEngine.play(SoundEffect.DOOR_CREAK, 0.85f)
                    if (t >= 1.5f) {
                        s.copy(
                            elapsedSeconds = nextTime,
                            intro = intro.copy(stage = 2, timer = 0f, outerDoorOpen = 1f, promptAr = "دخلت القصر حاملاً الطرد...")
                        )
                    } else {
                        s.copy(elapsedSeconds = nextTime, intro = intro.copy(timer = t, outerDoorOpen = open))
                    }
                }
                2 -> {
                    val t = intro.timer + dt
                    if (t >= 2.1f) {
                        soundEngine.play(SoundEffect.DOOR_SLAM, 0.95f)
                        soundEngine.play(SoundEffect.JUMPSCARE, 0.9f)
                        s.copy(
                            elapsedSeconds = nextTime,
                            intro = intro.copy(
                                stage = 3,
                                timer = 0f,
                                innerDoorSlam = 0f,
                                skeletonReveal = 1f,
                                promptAr = "أُغلق الباب خلفك! ظهر هيكل عظمي أمامك!"
                            )
                        )
                    } else {
                        s.copy(elapsedSeconds = nextTime, intro = intro.copy(timer = t))
                    }
                }
                3 -> {
                    val t = intro.timer + dt
                    val fade = ((t - 0.6f) / 1.1f).coerceIn(0f, 1f)
                    if (t >= 1.85f) {
                        dayTransitionTimer = 2.6f
                        s.copy(
                            elapsedSeconds = nextTime,
                            mode = GameScreenMode.DAY_TRANSITION,
                            currentDay = 1,
                            intro = intro.copy(stage = 4, fadeBlack = 1f)
                        )
                    } else {
                        s.copy(elapsedSeconds = nextTime, intro = intro.copy(timer = t, fadeBlack = fade))
                    }
                }
                else -> s
            }
        }
    }

    private fun tickPlaying(dt: Float) {
        val s = _uiState.value
        var player = s.player
        var doors = s.doors

        // Animate door swings smoothly
        doors = doors.map { door ->
            val target = if (door.isOpen) 1f else 0f
            val next = if (door.openProgress < target) {
                (door.openProgress + dt * 2.4f).coerceAtMost(1f)
            } else if (door.openProgress > target) {
                (door.openProgress - dt * 2.4f).coerceAtLeast(0f)
            } else door.openProgress
            door.copy(openProgress = next)
        }

        // Animate furniture openings (cabinets, drawers, chests)
        val furniture = s.furniture.map { furn ->
            val target = if (furn.isOpen) 1f else 0f
            val next = if (furn.openProgress < target) {
                (furn.openProgress + dt * 2.8f).coerceAtMost(1f)
            } else if (furn.openProgress > target) {
                (furn.openProgress - dt * 2.8f).coerceAtLeast(0f)
            } else furn.openProgress
            furn.copy(openProgress = next)
        }

        // Animate wardrobe doors opening slightly as player approaches to enter
        val hidingSpots = s.hidingSpots.map { spot ->
            val nearDoor = !player.isHiding && hypot(player.x - spot.worldX, player.z - spot.worldZ) < 2.25f
            val target = if (nearDoor) 0.85f else 0f
            val next = if (spot.doorOpenProgress < target) {
                (spot.doorOpenProgress + dt * 3.0f).coerceAtMost(1f)
            } else if (spot.doorOpenProgress > target) {
                (spot.doorOpenProgress - dt * 3.0f).coerceAtLeast(0f)
            } else spot.doorOpenProgress
            spot.copy(doorOpenProgress = next)
        }

        // Rebalanced Stamina & Resistance (`المقاومة`)
        val batDisruption = (player.batDisruptionTimer - dt).coerceAtLeast(0f)
        val decoyCd = (player.decoyCooldown - dt).coerceAtLeast(0f)
        val swingTimer = (player.handSwingTimer - dt).coerceAtLeast(0f)
        val nextSpawnGrace = (player.spawnGraceTimer - dt).coerceAtLeast(0f)
        val mag = hypot(moveInputX, moveInputY)
        val wantsSprint = (sprintHeld || player.isSprinting) && !player.isCrouching && !player.isHiding && mag > 0.1f

        var nextStamina = player.stamina
        val isSprinting = wantsSprint && nextStamina > 2f
        val regenScale = s.difficulty.staminaRegenMultiplier
        nextStamina = when {
            isSprinting -> (nextStamina - dt * 13f).coerceAtLeast(0f)
            player.isHiding -> (nextStamina + dt * 30f * regenScale).coerceAtMost(100f)
            player.isCrouching -> (nextStamina + dt * 27f * regenScale).coerceAtMost(100f)
            else -> (nextStamina + dt * 21f * regenScale).coerceAtMost(100f)
        }
        val keepSprintFlag = if (nextStamina <= 0.5f) false else player.isSprinting

        val targetEyeY = if (player.isCrouching) 0.96f else 1.62f
        val newEyeY = player.y + (targetEyeY - player.y) * (dt * 10f).coerceAtMost(1f)

        var newBattery = player.batteryLevel
        var flashOn = player.flashlightOn
        if (player.hasFlashlight && flashOn && !player.isHiding) {
            newBattery = (newBattery - dt * 0.48f * s.difficulty.batteryDrainMultiplier).coerceAtLeast(0f)
            if (newBattery <= 0f) {
                flashOn = false
            }
        }

        var nextX = player.x
        var nextZ = player.z
        var bobPhase = player.walkBobPhase
        var noiseLvl = 0f

        if (!player.isHiding) {
            if (mag > 0.08f) {
                val normX = moveInputX / maxOf(1f, mag)
                val normY = moveInputY / maxOf(1f, mag)
                val baseSpeed = when {
                    player.isCrouching -> 2.20f
                    isSprinting -> 5.00f
                    else -> 3.45f
                }
                val batSlow = if (batDisruption > 0f) 0.65f else 1f
                val speed = baseSpeed * batSlow

                val sinY = sin(player.yaw)
                val cosY = cos(player.yaw)
                val worldMoveX = (normY * sinY + normX * cosY) * speed * dt
                val worldMoveZ = (normY * -cosY + normX * sinY) * speed * dt

                val rad = 0.40f
                if (ManorMap.isWalkable(nextX + worldMoveX, nextZ, rad, doors)) {
                    nextX += worldMoveX
                }
                if (ManorMap.isWalkable(nextX, nextZ + worldMoveZ, rad, doors)) {
                    nextZ += worldMoveZ
                }

                bobPhase += dt * speed * 3.0f
                // Normal walking & running do NOT trigger enemy hearing!
                noiseLvl = if (player.isCrouching) 0.0f else 0.12f

                stepAccumulator += dt * speed
                if (stepAccumulator >= 1.25f) {
                    stepAccumulator = 0f
                    if (!player.isCrouching) {
                        val (tx, tz) = ManorMap.worldToTile(nextX, nextZ)
                        val stepSound = when (ManorMap.tileAt(tx, tz)) {
                            ',' -> SoundEffect.STEP_WOOD
                            'g', 'G' -> SoundEffect.STEP_GRASS
                            else -> SoundEffect.STEP_PLAYER
                        }
                        soundEngine.play(stepSound, if (isSprinting) 0.56f else 0.36f, 180L)
                    }
                }
            }
        }

        // Update Creaky Floor Traps (audible only when walking/running without crouching!)
        var trapAlertMsg: String? = null
        val updatedFloorTraps = s.floorTraps.map { trap ->
            val remCool = (trap.cooldownTimer - dt).coerceAtLeast(0f)
            if (!player.isHiding && !player.isCrouching && mag > 0.08f && remCool <= 0f) {
                val distTrap = hypot(nextX - trap.x, nextZ - trap.z)
                if (distTrap <= trap.radius) {
                    val sound = if (trap.kind == FloorTrapKind.BROKEN_GLASS) SoundEffect.GLASS_CRUNCH else SoundEffect.FLOOR_CREAK
                    soundEngine.play(sound, 0.92f, 250L)
                    pendingNoises.add(NoiseEvent(trap.x, trap.z, radius = 22.0f, isDecoy = false))
                    noiseLvl = 1.0f
                    trapAlertMsg = when (trap.kind) {
                        FloorTrapKind.BROKEN_GLASS -> "صوت عالٍ! دعست على زجاج مكسور (${trap.roomNameAr})!"
                        FloorTrapKind.METAL_GRATE -> "صوت معدني عالٍ! دعست على شبكة حديدية!"
                        FloorTrapKind.CREAKY_PLANKS -> "صرير عالٍ! دعست على ألواح متهالكة!"
                    }
                    trap.copy(cooldownTimer = 3.2f)
                } else {
                    trap.copy(cooldownTimer = remCool)
                }
            } else {
                trap.copy(cooldownTimer = remCool)
            }
        }

        // Advance flying ThrownProjectiles & land them with loud decoy sound + collectible recovery
        var updatedWorldItems = s.worldItems
        val activeProjectiles = mutableListOf<ThrownProjectile>()
        for (proj in s.projectiles) {
            val nextProg = proj.progress + dt * 3.1f
            if (nextProg >= 1f) {
                if (proj.itemId != null) {
                    soundEngine.play(SoundEffect.ITEM_LAND, 0.92f, 80L)
                    pendingNoises.add(NoiseEvent(proj.targetX, proj.targetZ, radius = 24.0f, isDecoy = true))
                    noiseLvl = 0.95f
                    val uid = proj.droppedItemUid ?: "dropped_${proj.itemId.name}"
                    val roomName = ManorMap.roomNameAt(proj.targetX, proj.targetZ)
                    val idx = updatedWorldItems.indexOfFirst { it.uid == uid }
                    updatedWorldItems = if (idx >= 0) {
                        updatedWorldItems.toMutableList().apply {
                            this[idx] = this[idx].copy(
                                worldX = proj.targetX,
                                worldY = 0.25f,
                                worldZ = proj.targetZ,
                                roomNameAr = roomName,
                                collected = false,
                                revealed = true
                            )
                        }
                    } else {
                        updatedWorldItems + WorldItem(
                            uid = uid,
                            itemId = proj.itemId,
                            worldX = proj.targetX,
                            worldY = 0.25f,
                            worldZ = proj.targetZ,
                            roomNameAr = roomName,
                            collected = false,
                            revealed = true
                        )
                    }
                } else {
                    soundEngine.play(SoundEffect.PEBBLE_TOSS, 0.92f, 80L)
                    pendingNoises.add(NoiseEvent(proj.targetX, proj.targetZ, radius = 22.0f, isDecoy = true))
                    noiseLvl = 0.90f
                }
            } else {
                activeProjectiles += proj.copy(progress = nextProg)
            }
        }

        player = player.copy(
            x = nextX,
            y = newEyeY,
            z = nextZ,
            isSprinting = keepSprintFlag,
            stamina = nextStamina,
            batteryLevel = newBattery,
            flashlightOn = flashOn,
            batDisruptionTimer = batDisruption,
            decoyCooldown = decoyCd,
            handSwingTimer = swingTimer,
            walkBobPhase = bobPhase,
            spawnGraceTimer = nextSpawnGrace,
            noiseLevel = noiseLvl,
            currentRoomAr = ManorMap.roomNameAt(nextX, nextZ)
        )

        // Ending 1: Back Escape Gate
        if (s.puzzle.backGateUnlocked &&
            EscapeRouteRegistry.activeEscapeRoute().isReadyToEscape(s.puzzle) &&
            nextZ <= 2.15f &&
            nextX in 9.0f * ManorMap.TILE_SIZE..11.0f * ManorMap.TILE_SIZE
        ) {
            soundEngine.play(SoundEffect.ESCAPE_CHIME, 0.95f)
            saveStore.clearSave()
            _uiState.update {
                it.copy(
                    mode = GameScreenMode.ESCAPED,
                    player = player,
                    doors = doors,
                    furniture = furniture,
                    hidingSpots = hidingSpots,
                    worldItems = updatedWorldItems,
                    floorTraps = updatedFloorTraps,
                    projectiles = activeProjectiles,
                    escapeEndingTitleAr = "البوابة الخلفية",
                    hasContinueSave = false
                )
            }
            return
        }

        val noisesSnapshot = pendingNoises.toList()
        pendingNoises.clear()
        val aiRes = EnemyAiEngine.stepEnemies(
            dt = dt,
            enemies = s.enemies,
            bats = s.bats,
            player = player,
            doors = doors,
            noises = noisesSnapshot,
            hidingSpots = hidingSpots,
            cellUnlocked = s.puzzle.cellUnlocked,
            difficulty = s.difficulty
        )
        doors = aiRes.updatedDoors
        player = player.copy(dangerLevel = aiRes.dangerLevel)

        if (aiRes.shovedEnemyId != null) {
            soundEngine.play(SoundEffect.SHOVE_RESIST, 0.9f, 400L)
            player = player.copy(
                stamina = (player.stamina - 45f).coerceAtLeast(0f),
                handSwingTimer = 0.30f
            )
        }
        if (aiRes.nosferatuStepVolume > 0.04f) {
            soundEngine.play(SoundEffect.STEP_NOSFERATU, aiRes.nosferatuStepVolume, 350L)
        }
        if (aiRes.skeletonRattleVolume > 0.04f) {
            soundEngine.play(SoundEffect.SKELETON_RATTLE, aiRes.skeletonRattleVolume, 700L)
        }
        if (aiRes.chaseAlertTriggered) {
            soundEngine.play(SoundEffect.CHASE_STING, 0.8f, 3500L)
            when (aiRes.detectedByType) {
                EnemyType.NOSFERATU -> soundEngine.play(SoundEffect.NOSFERATU_HISS, 0.90f, 3200L)
                EnemyType.OLD_SERVANT -> soundEngine.play(SoundEffect.SERVANT_ALERT, 0.86f, 3200L)
                EnemyType.SKELETON -> soundEngine.play(SoundEffect.SKELETON_RATTLE, 0.86f, 2200L)
                null -> Unit
            }
        }
        if (aiRes.triggeredBatScreech) {
            soundEngine.play(SoundEffect.BAT_SCREECH, 0.85f, 1500L)
            player = player.copy(batDisruptionTimer = 2.6f)
        }

        heartbeatCooldown -= dt
        if (player.dangerLevel > 0.55f && heartbeatCooldown <= 0f) {
            heartbeatCooldown = (1.15f - player.dangerLevel * 0.45f).coerceAtLeast(0.55f)
            soundEngine.play(SoundEffect.HEARTBEAT, (player.dangerLevel * 0.85f).coerceIn(0.3f, 0.9f), 450L)
        }

        windCooldown -= dt
        if (windCooldown <= 0f) {
            windCooldown = 16f + Random.nextFloat() * 10f
            val inGarden = ManorMap.worldToTile(player.x, player.z).second <= 6
            soundEngine.play(SoundEffect.WIND_GUST, if (inGarden) 0.52f else 0.25f, 8000L)
        }

        val captor = aiRes.caughtBy
        if (captor != null) {
            handlePlayerCaught(
                captor = captor,
                player = player,
                doors = doors,
                furniture = furniture,
                hidingSpots = hidingSpots,
                s = s.copy(
                    worldItems = updatedWorldItems,
                    enemies = aiRes.enemies,
                    bats = aiRes.bats,
                    floorTraps = updatedFloorTraps,
                    projectiles = activeProjectiles
                )
            )
            return
        }

        val prompt = computeInteractionPrompt(player, updatedWorldItems, doors, furniture, s.puzzle, hidingSpots)

        val nextToastTimer = (s.toastTimer - dt).coerceAtLeast(0f)
        val priorityAlert = trapAlertMsg ?: aiRes.statusAlertAr
        val toastText = if (priorityAlert != null) priorityAlert else if (nextToastTimer > 0f) s.toastMessageAr else ""
        val toastTimer = if (priorityAlert != null) 2.8f else nextToastTimer

        _uiState.update {
            it.copy(
                elapsedSeconds = it.elapsedSeconds + dt,
                player = player,
                doors = doors,
                furniture = furniture,
                hidingSpots = hidingSpots,
                worldItems = updatedWorldItems,
                enemies = aiRes.enemies,
                bats = aiRes.bats,
                floorTraps = updatedFloorTraps,
                projectiles = activeProjectiles,
                prompt = prompt,
                toastMessageAr = toastText,
                toastTimer = toastTimer,
                caughtBannerTimer = (it.caughtBannerTimer - dt).coerceAtLeast(0f)
            )
        }
    }

    private fun handlePlayerCaught(
        captor: EnemyEntity,
        player: PlayerState,
        doors: List<DoorState>,
        furniture: List<InteractiveFurniture>,
        hidingSpots: List<HidingSpot>,
        s: GameUiState
    ) {
        soundEngine.play(SoundEffect.CAPTURE_GRAB, 0.95f, 300L)
        soundEngine.play(SoundEffect.JUMPSCARE, 0.95f, 400L)
        moveInputX = 0f
        moveInputY = 0f
        sprintHeld = false

        _uiState.value = s.copy(
            mode = GameScreenMode.CAPTURED,
            player = player.copy(isSprinting = false, noiseLevel = 0f),
            doors = doors,
            furniture = furniture,
            hidingSpots = hidingSpots,
            caughtByNameAr = captor.type.nameAr,
            captureCutscene = CaptureCutsceneState(
                captorId = captor.id,
                captorType = captor.type,
                captorNameAr = captor.type.nameAr,
                timer = 0f,
                duration = 1.85f,
                startYaw = player.yaw,
                startPitch = player.pitch
            )
        )
    }

    private fun finalizeCaptureCutscene(s: GameUiState) {
        if (s.currentDay >= s.maxDays) {
            saveStore.clearSave()
            _uiState.update {
                it.copy(
                    mode = GameScreenMode.GAME_OVER,
                    captureCutscene = null,
                    hasContinueSave = false
                )
            }
            return
        }

        val nextDay = s.currentDay + 1
        val spawn = defaultPlayerSpawn(s.difficulty).copy(
            hasFlashlight = s.player.hasFlashlight,
            flashlightOn = s.player.hasFlashlight && s.player.batteryLevel > 5f,
            batteryLevel = maxOf(s.player.batteryLevel, 35f),
            stamina = 100f
        )
        val resetDoors = s.doors.map { door ->
            if (door.id == DoorId.CELL_DOOR) door.copy(isOpen = false, openProgress = 0f) else door
        }
        dayTransitionTimer = 2.8f
        val nextState = s.copy(
            mode = GameScreenMode.DAY_TRANSITION,
            currentDay = nextDay,
            player = spawn,
            doors = resetDoors,
            hidingSpots = s.hidingSpots.map { it.copy(doorOpenProgress = 0f) },
            enemies = ManorMap.initialEnemies(),
            bats = ManorMap.initialBatSwarms(),
            floorTraps = ManorMap.initialFloorTraps(),
            projectiles = emptyList(),
            captureCutscene = null,
            caughtBannerTimer = 1.8f
        )
        persistState(nextState)
        _uiState.value = nextState
    }

    private fun computeInteractionPrompt(
        player: PlayerState,
        items: List<WorldItem>,
        doors: List<DoorState>,
        furniture: List<InteractiveFurniture>,
        puzzle: PuzzleProgress,
        hidingSpots: List<HidingSpot>
    ): InteractionPrompt {
        if (player.isHiding) {
            return InteractionPrompt("اضغط للخروج من المخبأ", "", true, InteractionTargetKind.HIDING_SPOT, player.hidingSpotId ?: "")
        }

        val lookX = sin(player.yaw)
        val lookZ = -cos(player.yaw)
        val reach = 2.75f

        var bestScore = Float.MAX_VALUE
        var bestPrompt = InteractionPrompt("", "", false, InteractionTargetKind.NONE, "")

        fun consider(wx: Float, wz: Float, maxDist: Float, prompt: InteractionPrompt) {
            val dx = wx - player.x
            val dz = wz - player.z
            val dist = hypot(dx, dz)
            if (dist > maxDist) return
            val dot = if (dist > 0.05f) (dx / dist) * lookX + (dz / dist) * lookZ else 1f
            if (dot < 0.42f) return
            val score = dist - dot * 0.5f
            if (score < bestScore) {
                bestScore = score
                bestPrompt = prompt
            }
        }

        // 1. Revealed Collectible Items
        for (item in items) {
            if (!item.collected && item.revealed) {
                consider(
                    item.worldX, item.worldZ, reach,
                    InteractionPrompt("التقاط: ${item.itemId.titleAr}", item.itemId.descriptionAr, true, InteractionTargetKind.ITEM, item.uid)
                )
            }
        }

        // 2. Doors
        for (door in doors) {
            val (dcx, dcz) = ManorMap.tileCenter(door.gridX, door.gridZ)
            val label = when {
                door.isEscapeGate && door.isLocked -> "بوابة الهروب الخلفية (مقفلة)"
                door.isLocked -> "${door.nameAr} (مقفل - ${door.requiredKey?.titleAr})"
                door.isOpen -> "إغلاق ${door.nameAr}"
                else -> "فتح ${door.nameAr}"
            }
            consider(dcx, dcz, reach + 0.3f, InteractionPrompt(label, "", true, InteractionTargetKind.DOOR, door.id.name))
        }

        // 3. Interactive Furniture (Cabinets, Drawers, Chests, Gramophone, Guard Note)
        for (furn in furniture) {
            val label = when (furn.kind) {
                FurnitureKind.NOTE -> "قراءة: ${furn.nameAr}"
                FurnitureKind.GRAMOPHONE -> "تشغيل: ${furn.nameAr}"
                else -> if (furn.isOpen) "${furn.nameAr} (مفتوحة)" else "فتح: ${furn.nameAr}"
            }
            if (furn.kind == FurnitureKind.NOTE || furn.kind == FurnitureKind.GRAMOPHONE || !furn.isOpen) {
                consider(furn.worldX, furn.worldZ, reach, InteractionPrompt(label, "", true, InteractionTargetKind.FURNITURE, furn.id))
            }
        }

        // 4. Electrical Panel
        val (epx, epz) = ManorMap.ELECTRICAL_PANEL_POS
        val epLabel = when {
            !puzzle.panelCoverRemoved -> "لوحة الكهرباء (فك الغطاء بالمفك)"
            !puzzle.powerRestored -> "لوحة الكهرباء (ركّب المصهر الكهربائي)"
            else -> "لوحة الكهرباء (تعمل)"
        }
        consider(epx, epz, reach + 0.25f, InteractionPrompt(epLabel, "", true, InteractionTargetKind.ELECTRICAL_PANEL, "panel"))

        // 5. Gate Wires
        if (!puzzle.wiresCut) {
            val (wx, wz) = ManorMap.GATE_WIRES_POS
            consider(wx, wz, reach + 0.35f, InteractionPrompt("أسلاك كهربائية معيقة (اقطعها بقاطع الأسلاك)", "", true, InteractionTargetKind.GATE_WIRES, "wires"))
        }

        // 6. Gate Lever Mechanism
        val (mx, mz) = ManorMap.GATE_MECHANISM_POS
        val mechLabel = if (puzzle.leverInstalled) "آلية البوابة (الذراع مثبت)" else "آلية البوابة (ركّب الذراع المعدني)"
        consider(mx, mz, reach + 0.25f, InteractionPrompt(mechLabel, "", true, InteractionTargetKind.GATE_MECHANISM, "mech"))

        // 7. Hiding Spots
        for (spot in hidingSpots) {
            consider(spot.worldX, spot.worldZ, reach, InteractionPrompt("اختباء في ${spot.nameAr}", "", true, InteractionTargetKind.HIDING_SPOT, spot.id))
        }

        // 8. Underground Train Control Console
        val (tcx, tcz) = ManorMap.TRAIN_CONSOLE_POS
        val tcLabel = if (!puzzle.powerRestored) {
            "لوحة قيادة القطار (بلا كهرباء)"
        } else {
            "تشغيل القطار للهروب (مفتاح القطار)"
        }
        consider(tcx, tcz, reach + 0.35f, InteractionPrompt(tcLabel, "", true, InteractionTargetKind.TRAIN_CONSOLE, "train_console"))

        return bestPrompt
    }

    private fun showToast(state: GameUiState, msg: String): GameUiState {
        return state.copy(toastMessageAr = msg, toastTimer = 2.6f)
    }

    private fun persistCurrentCheckpoint() {
        val s = _uiState.value
        if (s.mode == GameScreenMode.PLAYING || s.mode == GameScreenMode.PAUSED || s.mode == GameScreenMode.INVENTORY) {
            persistState(s)
        }
    }

    private fun persistState(s: GameUiState) {
        saveStore.saveProgress(
            SavedGameData(
                currentDay = s.currentDay,
                inventory = s.inventory,
                collectedUids = s.worldItems.filter { it.collected }.map { it.uid }.toSet(),
                openedFurnitureIds = s.furniture.filter { it.isOpen }.map { it.id }.toSet(),
                puzzle = s.puzzle,
                batteryLevel = s.player.batteryLevel,
                hasFlashlight = s.player.hasFlashlight,
                difficulty = s.difficulty
            )
        )
    }
}
