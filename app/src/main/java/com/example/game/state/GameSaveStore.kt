package com.example.game.state

import android.content.Context
import com.example.game.model.DifficultyLevel
import com.example.game.model.DoorId
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.ItemId
import com.example.game.model.PuzzleProgress

import com.example.game.world.EscapeEndingKind

data class SavedGameData(
    val currentDay: Int = 1,
    val playerFloor: Int = 0,
    val playerX: Float = 6.0f,
    val playerZ: Float = 49.2f,
    val playerYaw: Float = -1.57f,
    val inventory: List<ItemId>,
    val collectedUids: Set<String>,
    val openedFurnitureIds: Set<String> = emptySet(),
    val unlockedDoorIds: Set<DoorId> = emptySet(),
    val puzzle: PuzzleProgress,
    val batteryLevel: Float = 100f,
    val hasFlashlight: Boolean = false,
    val flashlightOn: Boolean = false,
    val difficulty: DifficultyLevel = DifficultyLevel.NORMAL,
    val shovesRemaining: Int = 2,
    val gunLoadedDarts: Int = 0,
    val reserveWoodenDarts: Int = 0,
    val elapsedTimeSec: Float = 0f,
    val completedEndings: Set<String> = emptySet(),
    val itemPresetIndex: Int = 0,
    val inPart2Forest: Boolean = false,
    val health: Float = 100f,
    val hasKnife: Boolean = false
)

class GameSaveStore(context: Context) {
    private val prefs = context.getSharedPreferences("nosferato_beta010_save_v1", Context.MODE_PRIVATE)
    private val settingsPrefs = context.getSharedPreferences("nosferato_alpha1_settings_v1", Context.MODE_PRIVATE)

    fun hasSave(): Boolean = prefs.getBoolean("has_save", false)

    fun loadCompletedEndings(): Set<String> {
        val raw = settingsPrefs.getString("completed_endings", "").orEmpty()
        return raw.split(",").filter { it.isNotBlank() }.toSet()
    }

    fun loadCompletedEndingKinds(): Set<EscapeEndingKind> {
        val keys = loadCompletedEndings()
        return EscapeEndingKind.entries.filter { it.key in keys }.toSet()
    }

    fun markEndingCompleted(endingKey: String) {
        val updated = loadCompletedEndings() + endingKey
        settingsPrefs.edit().putString("completed_endings", updated.joinToString(",")).apply()
    }

    fun recordCompletedEnding(kind: EscapeEndingKind) {
        markEndingCompleted(kind.key)
    }

    /**
     * Picks a fresh randomized item layout preset guaranteed to differ from the previous run.
     */
    fun nextRandomizedPresetIndex(presetCount: Int): Int {
        if (presetCount <= 1) return 0
        val last = settingsPrefs.getInt("last_item_preset", -1)
        val candidates = (0 until presetCount).filter { it != last }
        val chosen = candidates.random()
        settingsPrefs.edit().putInt("last_item_preset", chosen).apply()
        return chosen
    }

    fun saveSettings(settings: GameSettings) {
        settingsPrefs.edit()
            .putFloat("look_sensitivity", settings.lookSensitivity)
            .putFloat("master_volume", settings.masterVolume)
            .putFloat("music_volume", settings.musicVolume)
            .putFloat("sfx_volume", settings.sfxVolume)
            .putFloat("brightness", settings.brightness)
            .putBoolean("is_muted", settings.isMuted)
            .putBoolean("music_enabled", settings.musicEnabled)
            .putBoolean("cute_spider_mode", settings.cuteSpiderMode)
            .putString("graphics_quality", settings.graphicsQuality.name)
            .putInt("shader_quality", settings.shaderQuality.coerceIn(0, 3))
            .putInt("resolution_index", settings.resolutionIndex.coerceIn(0, 3))
            .putInt("target_fps", settings.targetFps)
            .putInt("cull_distance_meters", settings.cullDistanceMeters.coerceIn(0, 60))
            .putBoolean("enemy_nosferatu_enabled", settings.enemyNosferatuEnabled)
            .putBoolean("enemy_skeleton_enabled", settings.enemySkeletonEnabled)
            .putBoolean("enemy_worker_enabled", settings.enemyWorkerEnabled)
            .putString("language", settings.language.name)
            .putBoolean("show_objective_hint", settings.showObjectiveHint)
            .apply()
    }

    fun loadSettings(): GameSettings {
        val qualName = settingsPrefs.getString("graphics_quality", GraphicsQuality.HIGH.name)
        val qual = runCatching { GraphicsQuality.valueOf(qualName ?: GraphicsQuality.HIGH.name) }
            .getOrDefault(GraphicsQuality.HIGH)
        val langName = settingsPrefs.getString("language", com.example.game.model.GameLanguage.EN.name)
        val lang = runCatching { com.example.game.model.GameLanguage.valueOf(langName ?: "EN") }
            .getOrDefault(com.example.game.model.GameLanguage.EN)
        val fps = settingsPrefs.getInt("target_fps", 60).let { if (it in listOf(30, 45, 60)) it else 60 }
        return GameSettings(
            lookSensitivity = settingsPrefs.getFloat("look_sensitivity", 1.0f).coerceIn(0.45f, 2.0f),
            masterVolume = settingsPrefs.getFloat("master_volume", 0.85f).coerceIn(0f, 1f),
            musicVolume = settingsPrefs.getFloat("music_volume", 0.80f).coerceIn(0f, 1f),
            sfxVolume = settingsPrefs.getFloat("sfx_volume", 0.92f).coerceIn(0f, 1f),
            brightness = settingsPrefs.getFloat("brightness", 0.45f).coerceIn(0.1f, 1.0f),
            isMuted = settingsPrefs.getBoolean("is_muted", false),
            musicEnabled = settingsPrefs.getBoolean("music_enabled", true),
            cuteSpiderMode = settingsPrefs.getBoolean("cute_spider_mode", false),
            graphicsQuality = qual,
            shaderQuality = settingsPrefs.getInt("shader_quality", 3).coerceIn(0, 3),
            resolutionIndex = settingsPrefs.getInt("resolution_index", 1).coerceIn(0, 3),
            targetFps = fps,
            cullDistanceMeters = settingsPrefs.getInt("cull_distance_meters", 0).let {
                if (it in listOf(0, 12, 18, 24, 32, 42)) it else 0
            },
            enemyNosferatuEnabled = settingsPrefs.getBoolean("enemy_nosferatu_enabled", true),
            enemySkeletonEnabled = settingsPrefs.getBoolean("enemy_skeleton_enabled", true),
            enemyWorkerEnabled = settingsPrefs.getBoolean("enemy_worker_enabled", true),
            language = lang,
            showObjectiveHint = settingsPrefs.getBoolean("show_objective_hint", true)
        )
    }

    fun saveProgress(data: SavedGameData) {
        prefs.edit()
            .putBoolean("has_save", true)
            .putInt("day", data.currentDay)
            .putInt("p_floor", data.playerFloor)
            .putFloat("p_x", data.playerX)
            .putFloat("p_z", data.playerZ)
            .putFloat("p_yaw", data.playerYaw)
            .putString("inventory", data.inventory.joinToString(",") { it.name })
            .putString("collected_uids", data.collectedUids.joinToString(","))
            .putString("opened_furniture", data.openedFurnitureIds.joinToString(","))
            .putString("unlocked_doors", data.unlockedDoorIds.joinToString(",") { it.name })
            .putBoolean("p_cell", data.puzzle.cellUnlocked)
            .putBoolean("p_records", data.puzzle.recordsUnlocked)
            .putBoolean("p_surv", data.puzzle.surveillanceUnlocked)
            .putBoolean("p_surv_chk", data.puzzle.surveillanceChecked)
            .putBoolean("p_interrog", data.puzzle.interrogationUnlocked)
            .putBoolean("p_guesthouse", data.puzzle.guestHouseUnlocked)
            .putBoolean("p_gen_door", data.puzzle.generatorUnlocked)
            .putBoolean("p_breaker_wire", data.puzzle.breakerWired)
            .putBoolean("p_gen_fuel", data.puzzle.generatorFueled)
            .putBoolean("p_gen_fuse", data.puzzle.generatorFuseInserted)
            .putBoolean("p_b010_lib", data.puzzle.libraryUnlocked)
            .putBoolean("p_b010_storb", data.puzzle.storageBUnlocked)
            .putBoolean("p_b010_dinb", data.puzzle.diningBUnlocked)
            .putBoolean("p_b010_work", data.puzzle.annexWorkersUnlocked)
            .putBoolean("p_b010_fpow", data.puzzle.fencePowered)
            .putBoolean("p_b010_fopen", data.puzzle.fenceOpened)
            .putBoolean("p_b010_gate", data.puzzle.gateUnlocked)
            .putBoolean("p_b010_bsafe", data.puzzle.blueSafeOpened)
            .putBoolean("p_b010_rsafe", data.puzzle.redSafeOpened)
            .putBoolean("p_b010_gsafe", data.puzzle.greenSafeOpened)
            .putBoolean("p_iron_storage", data.puzzle.ironStorageUnlocked)
            .putBoolean("p_manager", data.puzzle.managerOfficeUnlocked)
            .putBoolean("p_safe", data.puzzle.safeOpened)
            .putBoolean("p_garden_srv", data.puzzle.gardenServiceCleared)
            .putBoolean("p_mtn_handle", data.puzzle.mountainHandleInstalled)
            .putBoolean("p_mtn_road", data.puzzle.mountainRoadUnlocked)
            .putBoolean("p_mtn_gate", data.puzzle.mountainGateUnlocked)
            .putBoolean("p_mine_gate", data.puzzle.mineGateUnlocked)
            .putBoolean("p_mine_ctrl", data.puzzle.mineControlUnlocked)
            .putBoolean("p_minecart", data.puzzle.minecartMoved)
            .putBoolean("p_charge", data.puzzle.blastChargePlaced)
            .putBoolean("p_breached", data.puzzle.mineWallBreached)
            .putBoolean("p_defense_safe", data.puzzle.defenseSafeOpened)
            .putBoolean("p_disc_1", data.puzzle.disc1Placed)
            .putBoolean("p_disc_2", data.puzzle.disc2Placed)
            .putBoolean("p_disc_3", data.puzzle.disc3Placed)
            .putBoolean("p_disc_4", data.puzzle.disc4Placed)
            .putBoolean("p_record_solved", data.puzzle.recordPlayerSolved)
            .putBoolean("p_lab_safe", data.puzzle.labSafeOpened)
            .putBoolean("p_lower_corridor", data.puzzle.lowerCorridorUnlocked)
            .putBoolean("p_lantern_placed", data.puzzle.lanternPlaced)
            .putBoolean("p_genie_summoned", data.puzzle.genieSummoned)
            .putInt("p_lamps_collected", data.puzzle.lampsCollected)
            .putBoolean("p_genie_reward", data.puzzle.genieRewardClaimed)
            .putBoolean("p_genie_door", data.puzzle.genieDoorUnlocked)
            .putFloat("battery", data.batteryLevel)
            .putBoolean("has_flashlight", data.hasFlashlight)
            .putBoolean("flashlight_on", data.flashlightOn)
            .putString("difficulty", data.difficulty.name)
            .putInt("shoves_remaining", data.shovesRemaining.coerceIn(0, 2))
            .putInt("gun_loaded_darts", data.gunLoadedDarts.coerceIn(0, 2))
            .putInt("reserve_wooden_darts", data.reserveWoodenDarts.coerceAtLeast(0))
            .putFloat("elapsed_sec", data.elapsedTimeSec)
            .putInt("item_preset_index", data.itemPresetIndex)
            .putBoolean("part2_forest", data.inPart2Forest)
            .putFloat("player_health", data.health.coerceIn(0f, 100f))
            .putBoolean("has_knife", data.hasKnife)
            .apply()
    }

    fun loadProgress(): SavedGameData? {
        if (!hasSave()) return null
        val inv = prefs.getString("inventory", "").orEmpty()
            .split(",").filter { it.isNotBlank() }
            .mapNotNull { runCatching { ItemId.valueOf(it) }.getOrNull() }
        val uids = prefs.getString("collected_uids", "").orEmpty()
            .split(",").filter { it.isNotBlank() }.toSet()
        val furnIds = prefs.getString("opened_furniture", "").orEmpty()
            .split(",").filter { it.isNotBlank() }.toSet()
        val doorIds = prefs.getString("unlocked_doors", "").orEmpty()
            .split(",").filter { it.isNotBlank() }
            .mapNotNull { runCatching { DoorId.valueOf(it) }.getOrNull() }.toSet()
        val diffRaw = prefs.getString("difficulty", DifficultyLevel.NORMAL.name)
        val diff = runCatching { DifficultyLevel.valueOf(diffRaw ?: DifficultyLevel.NORMAL.name) }
            .getOrDefault(DifficultyLevel.NORMAL)

        return SavedGameData(
            currentDay = prefs.getInt("day", 1).coerceIn(1, 5),
            playerFloor = prefs.getInt("p_floor", 0),
            playerX = prefs.getFloat("p_x", 6.0f),
            playerZ = prefs.getFloat("p_z", 49.2f),
            playerYaw = prefs.getFloat("p_yaw", -1.57f),
            inventory = inv,
            collectedUids = uids,
            openedFurnitureIds = furnIds,
            unlockedDoorIds = doorIds,
            puzzle = PuzzleProgress(
                cellUnlocked = prefs.getBoolean("p_cell", false),
                recordsUnlocked = prefs.getBoolean("p_records", false),
                surveillanceUnlocked = prefs.getBoolean("p_surv", false),
                surveillanceChecked = prefs.getBoolean("p_surv_chk", false),
                interrogationUnlocked = prefs.getBoolean("p_interrog", false),
                guestHouseUnlocked = prefs.getBoolean("p_guesthouse", false),
                generatorUnlocked = prefs.getBoolean("p_gen_door", false),
                breakerWired = prefs.getBoolean("p_breaker_wire", false),
                generatorFueled = prefs.getBoolean("p_gen_fuel", false),
                generatorFuseInserted = prefs.getBoolean("p_gen_fuse", false),
                libraryUnlocked = prefs.getBoolean("p_b010_lib", false),
                storageBUnlocked = prefs.getBoolean("p_b010_storb", false),
                diningBUnlocked = prefs.getBoolean("p_b010_dinb", false),
                annexWorkersUnlocked = prefs.getBoolean("p_b010_work", false),
                fencePowered = prefs.getBoolean("p_b010_fpow", false),
                fenceOpened = prefs.getBoolean("p_b010_fopen", false),
                gateUnlocked = prefs.getBoolean("p_b010_gate", false),
                blueSafeOpened = prefs.getBoolean("p_b010_bsafe", false),
                redSafeOpened = prefs.getBoolean("p_b010_rsafe", false),
                greenSafeOpened = prefs.getBoolean("p_b010_gsafe", false),
                ironStorageUnlocked = prefs.getBoolean("p_iron_storage", false),
                managerOfficeUnlocked = prefs.getBoolean("p_manager", false),
                safeOpened = prefs.getBoolean("p_safe", false),
                gardenServiceCleared = prefs.getBoolean("p_garden_srv", false),
                mountainHandleInstalled = prefs.getBoolean("p_mtn_handle", false),
                mountainRoadUnlocked = prefs.getBoolean("p_mtn_road", false),
                mountainGateUnlocked = prefs.getBoolean("p_mtn_gate", false),
                mineGateUnlocked = prefs.getBoolean("p_mine_gate", false),
                mineControlUnlocked = prefs.getBoolean("p_mine_ctrl", false),
                minecartMoved = prefs.getBoolean("p_minecart", false),
                blastChargePlaced = prefs.getBoolean("p_charge", false),
                mineWallBreached = prefs.getBoolean("p_breached", false),
                defenseSafeOpened = prefs.getBoolean("p_defense_safe", false),
                disc1Placed = prefs.getBoolean("p_disc_1", false),
                disc2Placed = prefs.getBoolean("p_disc_2", false),
                disc3Placed = prefs.getBoolean("p_disc_3", false),
                disc4Placed = prefs.getBoolean("p_disc_4", false),
                recordPlayerSolved = prefs.getBoolean("p_record_solved", false),
                labSafeOpened = prefs.getBoolean("p_lab_safe", false),
                lowerCorridorUnlocked = prefs.getBoolean("p_lower_corridor", false),
                lanternPlaced = prefs.getBoolean("p_lantern_placed", false),
                genieSummoned = prefs.getBoolean("p_genie_summoned", false),
                lampsCollected = prefs.getInt("p_lamps_collected", 0).coerceIn(0, 8),
                genieRewardClaimed = prefs.getBoolean("p_genie_reward", false),
                genieDoorUnlocked = prefs.getBoolean("p_genie_door", false)
            ),
            batteryLevel = prefs.getFloat("battery", 100f),
            hasFlashlight = prefs.getBoolean("has_flashlight", false),
            flashlightOn = prefs.getBoolean("flashlight_on", false),
            difficulty = diff,
            shovesRemaining = prefs.getInt("shoves_remaining", 2).coerceIn(0, 2),
            gunLoadedDarts = prefs.getInt("gun_loaded_darts", 0).coerceIn(0, 2),
            reserveWoodenDarts = prefs.getInt("reserve_wooden_darts", 0).coerceAtLeast(0),
            elapsedTimeSec = prefs.getFloat("elapsed_sec", 0f),
            completedEndings = loadCompletedEndings(),
            itemPresetIndex = prefs.getInt("item_preset_index", 0).coerceAtLeast(0),
            inPart2Forest = prefs.getBoolean("part2_forest", false),
            health = prefs.getFloat("player_health", 100f).coerceIn(1f, 100f),
            hasKnife = prefs.getBoolean("has_knife", false)
        )
    }

    fun clearSave() {
        prefs.edit().clear().apply()
    }
}
