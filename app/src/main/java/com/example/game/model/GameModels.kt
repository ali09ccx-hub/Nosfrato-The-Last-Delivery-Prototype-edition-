package com.example.game.model

enum class GameScreenMode {
    TITLE,
    INTRO,
    DAY_TRANSITION,
    PLAYING,
    CAPTURED,
    PAUSED,
    INVENTORY,
    GAME_OVER,
    ESCAPED
}

enum class GraphicsQuality(
    val titleAr: String,
    val renderScale: Float,
    val drawMoonlightShafts: Boolean
) {
    PERFORMANCE("أداء 60", 0.68f, false),
    STANDARD("متوازن 60", 0.82f, true),
    HIGH("فائق", 1.0f, true)
}

data class GameSettings(
    val lookSensitivity: Float = 1.0f,
    val masterVolume: Float = 0.85f,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val showObjectiveHint: Boolean = true
)

data class CaptureCutsceneState(
    val captorId: String = "",
    val captorType: EnemyType = EnemyType.NOSFERATU,
    val captorNameAr: String = "",
    val timer: Float = 0f,
    val duration: Float = 1.85f,
    val startYaw: Float = 0f,
    val startPitch: Float = 0f
)

enum class DifficultyLevel(
    val titleAr: String,
    val subtitleAr: String,
    val speedMultiplier: Float,
    val sightMultiplier: Float,
    val hearingMultiplier: Float,
    val reactionDelaySec: Float,
    val spawnGraceSec: Float,
    val batteryDrainMultiplier: Float,
    val staminaRegenMultiplier: Float
) {
    EASY(
        titleAr = "سهل",
        subtitleAr = "أعداء أبطأ وإضاءة أطول",
        speedMultiplier = 0.78f,
        sightMultiplier = 0.75f,
        hearingMultiplier = 0.85f,
        reactionDelaySec = 0.65f,
        spawnGraceSec = 8.0f,
        batteryDrainMultiplier = 0.65f,
        staminaRegenMultiplier = 1.35f
    ),
    NORMAL(
        titleAr = "متوسط",
        subtitleAr = "بنفس سرعة اللاعب تماماً",
        speedMultiplier = 1.0f,
        sightMultiplier = 1.0f,
        hearingMultiplier = 1.0f,
        reactionDelaySec = 0.42f,
        spawnGraceSec = 6.0f,
        batteryDrainMultiplier = 1.0f,
        staminaRegenMultiplier = 1.0f
    ),
    HARD(
        titleAr = "صعب",
        subtitleAr = "مراقبة أدق واستجابة أسرع",
        speedMultiplier = 1.08f,
        sightMultiplier = 1.18f,
        hearingMultiplier = 1.15f,
        reactionDelaySec = 0.28f,
        spawnGraceSec = 4.5f,
        batteryDrainMultiplier = 1.2f,
        staminaRegenMultiplier = 0.88f
    ),
    IMPOSSIBLE(
        titleAr = "مستحيل",
        subtitleAr = "ذكاء أشرس وطاقة محدودة",
        speedMultiplier = 1.18f,
        sightMultiplier = 1.32f,
        hearingMultiplier = 1.30f,
        reactionDelaySec = 0.16f,
        spawnGraceSec = 3.0f,
        batteryDrainMultiplier = 1.4f,
        staminaRegenMultiplier = 0.75f
    )
}

const val MAX_INVENTORY_SIZE = 5

enum class ItemId(
    val titleAr: String,
    val titleEn: String,
    val descriptionAr: String,
    val isConsumableBattery: Boolean = false
) {
    FLASHLIGHT(
        titleAr = "مصباح يدوي",
        titleEn = "Flashlight",
        descriptionAr = "ينير الممرات المظلمة في القصر. يمكنك تشغيله أو إطفاؤه من الشاشة."
    ),
    BATTERY(
        titleAr = "بطارية",
        titleEn = "Battery",
        descriptionAr = "تزود المصباح اليدوي بالطاقة عند استخدامها (+50%) وتختفي بعد الاستعمال.",
        isConsumableBattery = true
    ),
    SPARE_BATTERY(
        titleAr = "بطارية احتياطية",
        titleEn = "Spare Battery",
        descriptionAr = "بطارية إضافية تشحن المصباح اليدوي في اللحظات الحرجة (+50%).",
        isConsumableBattery = true
    ),
    CELL_KEY(
        titleAr = "مفتاح الزنزانة",
        titleEn = "Cell Key",
        descriptionAr = "مفتاح حديدي صدئ يفتح باب زنزانة البداية في القبو ويُستهلك فور فتحه."
    ),
    GUARD_KEY(
        titleAr = "مفتاح غرفة الحارس",
        titleEn = "Guard Key",
        descriptionAr = "مفتاح ثقيل يفتح باب غرفة الحارس والمخزن العسكري شرق القبو."
    ),
    CROWBAR(
        titleAr = "عتلة حديدية",
        titleEn = "Crowbar",
        descriptionAr = "عتلة صلبة تُستخدم لفتح الصندوق الخشبي المسمّر في قاعة الطعام وتُستهلك بعدها."
    ),
    CRYPT_KEY(
        titleAr = "مفتاح القبو الغربي",
        titleEn = "Crypt Key",
        descriptionAr = "مفتاح قديم يفتح باب دهليز التحنيط والقبو الغربي."
    ),
    LIBRARY_KEY(
        titleAr = "مفتاح المكتبة",
        titleEn = "Library Key",
        descriptionAr = "مفتاح نحاسي مزخرف يفتح باب المكتبة الأثرية شمال القصر."
    ),
    STORAGE_KEY(
        titleAr = "مفتاح المخزن",
        titleEn = "Storage Key",
        descriptionAr = "مفتاح نحاسي قديم يفتح باب غرفة التخزين في القبو."
    ),
    SCREWDRIVER(
        titleAr = "مفك براغي",
        titleEn = "Screwdriver",
        descriptionAr = "يُستخدم لفك غطاء لوحة الكهرباء المعدنية في الممر الرئيسي."
    ),
    ELECTRICAL_FUSE(
        titleAr = "مصهر كهربائي",
        titleEn = "Electrical Fuse",
        descriptionAr = "يعيد توصيل الطاقة الكهربائية إلى البوابة الخلفية ومحطة القطار."
    ),
    WIRE_CUTTERS(
        titleAr = "قاطع أسلاك",
        titleEn = "Wire Cutters",
        descriptionAr = "يقطع الأسلاك المكهربة التي تعيق فتح البوابة الخلفية."
    ),
    METAL_LEVER(
        titleAr = "ذراع معدني",
        titleEn = "Metal Lever",
        descriptionAr = "يُثبت في صندوق آلية البوابة الخلفية لتفعيل ذراع الفتح."
    ),
    GATE_KEY(
        titleAr = "مفتاح البوابة",
        titleEn = "Gate Key",
        descriptionAr = "المفتاح الأخير لتشغيل بوابة الهروب الخلفية والخروج من القصر."
    ),
    TUNNEL_KEY(
        titleAr = "مفتاح النفق",
        titleEn = "Tunnel Key",
        descriptionAr = "يفتح البوابة الحديدية المؤدية إلى محطة القطار تحت الأرض."
    ),
    TRAIN_KEY(
        titleAr = "مفتاح القطار",
        titleEn = "Train Key",
        descriptionAr = "يُستخدم لتشغيل لوحة قيادة القطار تحت الأرض للهروب عبر السكة."
    )
}

enum class DoorId {
    CELL_DOOR,
    BASEMENT_NORTH_DOOR,
    SERVICE_DOOR,
    KITCHEN_DOOR,
    DINING_WEST_DOOR,
    DINING_DOOR,
    DINING_EAST_DOOR,
    DINING_WC_DOOR,
    DINING_CE_DOOR,
    LIBRARY_DOOR,
    GUARD_DOOR,
    CRYPT_DOOR,
    STORAGE_DOOR,
    GARDEN_DOOR,
    BACK_ESCAPE_GATE,
    TUNNEL_GATE
}

data class DoorState(
    val id: DoorId,
    val gridX: Int,
    val gridZ: Int,
    val nameAr: String,
    val isVerticalAxis: Boolean,
    val requiredKey: ItemId? = null,
    val isLocked: Boolean = requiredKey != null,
    val isOpen: Boolean = false,
    val openProgress: Float = 0f,
    val isEscapeGate: Boolean = false
)

enum class FurnitureKind {
    CABINET,
    DRAWER,
    CHEST,
    SEALED_CRATE,
    GRAMOPHONE,
    NOTE
}

data class InteractiveFurniture(
    val id: String,
    val nameAr: String,
    val kind: FurnitureKind,
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float,
    val facingYaw: Float,
    val isOpen: Boolean = false,
    val openProgress: Float = 0f,
    val containedItemUid: String? = null,
    val noteTextAr: String = ""
)

data class PuzzleProgress(
    val cellUnlocked: Boolean = false,
    val guardUnlocked: Boolean = false,
    val cryptUnlocked: Boolean = false,
    val libraryUnlocked: Boolean = false,
    val storageUnlocked: Boolean = false,
    val panelCoverRemoved: Boolean = false,
    val powerRestored: Boolean = false,
    val wiresCut: Boolean = false,
    val leverInstalled: Boolean = false,
    val backGateUnlocked: Boolean = false,
    val tunnelUnlocked: Boolean = false,
    val trainActivated: Boolean = false
) {
    val backGateStepsCount: Int
        get() = listOf(
            cellUnlocked,
            storageUnlocked,
            panelCoverRemoved,
            powerRestored,
            wiresCut,
            leverInstalled,
            backGateUnlocked
        ).count { it }

    val trainStepsCount: Int
        get() = listOf(
            cellUnlocked,
            storageUnlocked,
            panelCoverRemoved,
            powerRestored,
            tunnelUnlocked,
            trainActivated
        ).count { it }
}

data class WorldItem(
    val uid: String,
    val itemId: ItemId,
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float,
    val roomNameAr: String,
    val collected: Boolean = false,
    val revealed: Boolean = true,
    val restingYaw: Float = 0f,
    val containerFurnitureId: String? = null
)

data class HidingSpot(
    val id: String,
    val nameAr: String,
    val gridX: Int,
    val gridZ: Int,
    val worldX: Float,
    val worldZ: Float,
    val exitX: Float,
    val exitZ: Float,
    val lookYaw: Float,
    val doorOpenProgress: Float = 0f
)

enum class EnemyType(val nameAr: String) {
    NOSFERATU("نوسفراتو"),
    OLD_SERVANT("المساعد العجوز"),
    SKELETON("هيكل عظمي")
}

enum class EnemyAiState {
    PATROL,
    HEARD_SOUND,
    INVESTIGATE,
    DETECTED,
    CHASE,
    SEARCHING,
    RETURNING,
    STUNNED
}

data class EnemyEntity(
    val id: String,
    val type: EnemyType,
    val x: Float,
    val z: Float,
    val yaw: Float,
    val speedPatrol: Float,
    val speedChase: Float,
    val sightRange: Float,
    val hearingRange: Float,
    val catchRadius: Float,
    val waypoints: List<Pair<Float, Float>>,
    val currentWaypointIndex: Int = 0,
    val aiState: EnemyAiState = EnemyAiState.PATROL,
    val targetX: Float = x,
    val targetZ: Float = z,
    val stateTimer: Float = 0f,
    val animPhase: Float = 0f,
    val distractedTimer: Float = 0f,
    val stunTimer: Float = 0f,
    val stepAudioAccumulator: Float = 0f,
    val stuckTimer: Float = 0f,
    val headYaw: Float = 0f,
    val alertLevel: Float = 0f,
    val lastKnownDirX: Float = 0f,
    val lastKnownDirZ: Float = 0f,
    val chaseMemoryTimer: Float = 0f,
    val investigatingHideSpotId: String? = null,
    val velX: Float = 0f,
    val velZ: Float = 0f
)

data class BatSwarm(
    val id: String,
    val homeX: Float,
    val homeZ: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val phase: Float,
    val cooldownTimer: Float = 0f
)

data class NoiseEvent(
    val x: Float,
    val z: Float,
    val radius: Float,
    val isDecoy: Boolean = false
)

enum class InteractionTargetKind {
    NONE,
    ITEM,
    DOOR,
    FURNITURE,
    ELECTRICAL_PANEL,
    GATE_WIRES,
    GATE_MECHANISM,
    HIDING_SPOT,
    TRAIN_CONSOLE
}

data class InteractionPrompt(
    val labelAr: String,
    val subHintAr: String = "",
    val canInteract: Boolean = true,
    val targetKind: InteractionTargetKind = InteractionTargetKind.NONE,
    val targetId: String = ""
)

data class IntroState(
    val stage: Int = 0,
    val timer: Float = 0f,
    val outerDoorOpen: Float = 0f,
    val innerDoorSlam: Float = 1f,
    val skeletonReveal: Float = 0f,
    val fadeBlack: Float = 0f,
    val promptAr: String = "اقترب من الباب الكبير واطرق"
)

data class PlayerState(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val pitch: Float,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val isHiding: Boolean = false,
    val hidingSpotId: String? = null,
    val flashlightOn: Boolean = false,
    val hasFlashlight: Boolean = false,
    val batteryLevel: Float = 100f,
    val stamina: Float = 100f,
    val dangerLevel: Float = 0f,
    val noiseLevel: Float = 0f,
    val batDisruptionTimer: Float = 0f,
    val decoyCooldown: Float = 0f,
    val handSwingTimer: Float = 0f,
    val walkBobPhase: Float = 0f,
    val spawnGraceTimer: Float = 0f,
    val shovesRemaining: Int = 2,
    val currentRoomAr: String = "زنزانة البداية"
)

enum class FloorTrapKind {
    CREAKY_PLANKS,
    BROKEN_GLASS,
    METAL_GRATE
}

data class NoiseFloorTrap(
    val id: String,
    val x: Float,
    val z: Float,
    val radius: Float,
    val kind: FloorTrapKind,
    val roomNameAr: String,
    val cooldownTimer: Float = 0f
)

data class ThrownProjectile(
    val id: String,
    val itemId: ItemId?,
    val droppedItemUid: String?,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val angVelX: Float = 5.5f,
    val angVelY: Float = 3.2f,
    val bounces: Int = 0,
    val emittedNoise: Boolean = false,
    val age: Float = 0f
)

data class ShovePromptState(
    val enemyId: String,
    val enemyType: EnemyType,
    val enemyNameAr: String,
    val timeRemaining: Float,
    val duration: Float = 1.55f
)

