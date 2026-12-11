package com.example.game.state

import android.content.Context
import com.example.game.model.ItemId
import com.example.game.model.PuzzleProgress

data class SavedGameData(
    val currentDay: Int,
    val inventory: List<ItemId>,
    val collectedUids: Set<String>,
    val openedFurnitureIds: Set<String> = emptySet(),
    val puzzle: PuzzleProgress,
    val batteryLevel: Float,
    val hasFlashlight: Boolean
)

class GameSaveStore(context: Context) {
    private val prefs = context.getSharedPreferences("nosferatu_save_v01", Context.MODE_PRIVATE)

    fun hasSave(): Boolean = prefs.getBoolean("has_save", false)

    fun saveProgress(data: SavedGameData) {
        prefs.edit()
            .putBoolean("has_save", true)
            .putInt("day", data.currentDay)
            .putString("inventory", data.inventory.joinToString(",") { it.name })
            .putString("collected_uids", data.collectedUids.joinToString(","))
            .putString("opened_furniture", data.openedFurnitureIds.joinToString(","))
            .putBoolean("p_cell", data.puzzle.cellUnlocked)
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

        return SavedGameData(
            currentDay = prefs.getInt("day", 1).coerceIn(1, 5),
            inventory = inv,
            collectedUids = uids,
            openedFurnitureIds = furnIds,
            puzzle = PuzzleProgress(
                cellUnlocked = prefs.getBoolean("p_cell", false),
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
            hasFlashlight = prefs.getBoolean("has_flashlight", false)
        )
    }

    fun clearSave() {
        prefs.edit().clear().apply()
    }
}
