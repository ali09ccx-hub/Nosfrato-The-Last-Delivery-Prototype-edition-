package com.example.game.state

import android.content.Context
import com.example.game.model.DifficultyLevel
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.ItemId
import com.example.game.model.PuzzleProgress

data class SavedGameData(
    val currentDay: Int,
    val inventory: List<ItemId>,
    val collectedUids: Set<String>,
    val openedFurnitureIds: Set<String> = emptySet(),
    val puzzle: PuzzleProgress,
    val batteryLevel: Float,
    val hasFlashlight: Boolean,
    val difficulty: DifficultyLevel = DifficultyLevel.NORMAL,
    val shovesRemaining: Int = 2
)

class GameSaveStore(context: Context) {
    private val prefs = context.getSharedPreferences("nosferatu_save_v01", Context.MODE_PRIVATE)
    private val settingsPrefs = context.getSharedPreferences("nosferatu_settings_v01", Context.MODE_PRIVATE)

    fun hasSave(): Boolean = prefs.getBoolean("has_save", false)

    fun saveSettings(settings: GameSettings) {
        settingsPrefs.edit()
            .putFloat("look_sensitivity", settings.lookSensitivity)
            .putFloat("master_volume", settings.masterVolume)
            .putString("graphics_quality", settings.graphicsQuality.name)
            .putBoolean("show_objective_hint", settings.showObjectiveHint)
            .apply()
    }

    fun loadSettings(): GameSettings {
        val qualName = settingsPrefs.getString("graphics_quality", GraphicsQuality.HIGH.name)
        val qual = runCatching { GraphicsQuality.valueOf(qualName ?: GraphicsQuality.HIGH.name) }
            .getOrDefault(GraphicsQuality.HIGH)
        return GameSettings(
            lookSensitivity = settingsPrefs.getFloat("look_sensitivity", 1.0f).coerceIn(0.45f, 2.0f),
            masterVolume = settingsPrefs.getFloat("master_volume", 0.85f).coerceIn(0f, 1f),
            graphicsQuality = qual,
            showObjectiveHint = settingsPrefs.getBoolean("show_objective_hint", true)
        )
    }

    fun saveProgress(data: SavedGameData) {
        prefs.edit()
            .putBoolean("has_save", true)
            .putInt("day", data.currentDay)
            .putString("inventory", data.inventory.joinToString(",") { it.name })
            .putString("collected_uids", data.collectedUids.joinToString(","))
            .putString("opened_furniture", data.openedFurnitureIds.joinToString(","))
            .putBoolean("p_cell", data.puzzle.cellUnlocked)
            .putBoolean("p_guard", data.puzzle.guardUnlocked)
            .putBoolean("p_crypt", data.puzzle.cryptUnlocked)
            .putBoolean("p_library", data.puzzle.libraryUnlocked)
            .putBoolean("p_storage", data.puzzle.storageUnlocked)
            .putBoolean("p_panel_cover", data.puzzle.panelCoverRemoved)
            .putBoolean("p_power", data.puzzle.powerRestored)
            .putBoolean("p_wires", data.puzzle.wiresCut)
            .putBoolean("p_lever", data.puzzle.leverInstalled)
            .putBoolean("p_gate", data.puzzle.backGateUnlocked)
            .putBoolean("p_tunnel", data.puzzle.tunnelUnlocked)
            .putBoolean("p_train", data.puzzle.trainActivated)
            .putFloat("battery", data.batteryLevel)
            .putBoolean("has_flashlight", data.hasFlashlight)
            .putString("difficulty", data.difficulty.name)
            .putInt("shoves_remaining", data.shovesRemaining.coerceIn(0, 2))
            .apply()
    }

    fun loadProgress(): SavedGameData? {
        if (!hasSave()) return null
        val invRaw = prefs.getString("inventory", "").orEmpty()
        val inv = invRaw.split(",")
            .filter { it.isNotBlank() }
            .mapNotNull { runCatching { ItemId.valueOf(it) }.getOrNull() }
        val uidsRaw = prefs.getString("collected_uids", "").orEmpty()
        val uids = uidsRaw.split(",").filter { it.isNotBlank() }.toSet()
        val furnRaw = prefs.getString("opened_furniture", "").orEmpty()
        val furnIds = furnRaw.split(",").filter { it.isNotBlank() }.toSet()
        val diffRaw = prefs.getString("difficulty", DifficultyLevel.NORMAL.name)
        val diff = runCatching { DifficultyLevel.valueOf(diffRaw ?: DifficultyLevel.NORMAL.name) }
            .getOrDefault(DifficultyLevel.NORMAL)

        return SavedGameData(
            currentDay = prefs.getInt("day", 1).coerceIn(1, 5),
            inventory = inv,
            collectedUids = uids,
            openedFurnitureIds = furnIds,
            puzzle = PuzzleProgress(
                cellUnlocked = prefs.getBoolean("p_cell", false),
                guardUnlocked = prefs.getBoolean("p_guard", false),
                cryptUnlocked = prefs.getBoolean("p_crypt", false),
                libraryUnlocked = prefs.getBoolean("p_library", false),
                storageUnlocked = prefs.getBoolean("p_storage", false),
                panelCoverRemoved = prefs.getBoolean("p_panel_cover", false),
                powerRestored = prefs.getBoolean("p_power", false),
                wiresCut = prefs.getBoolean("p_wires", false),
                leverInstalled = prefs.getBoolean("p_lever", false),
                backGateUnlocked = prefs.getBoolean("p_gate", false),
                tunnelUnlocked = prefs.getBoolean("p_tunnel", false),
                trainActivated = prefs.getBoolean("p_train", false)
            ),
            batteryLevel = prefs.getFloat("battery", 100f),
            hasFlashlight = prefs.getBoolean("has_flashlight", false),
            difficulty = diff,
            shovesRemaining = prefs.getInt("shoves_remaining", 2).coerceIn(0, 2)
        )
    }

    fun clearSave() {
        prefs.edit().clear().apply()
    }
}
