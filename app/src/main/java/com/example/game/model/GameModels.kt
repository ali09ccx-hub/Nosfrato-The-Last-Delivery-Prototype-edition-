package com.example.game.model

enum class GameScreenMode {
    TITLE,
    INTRO,
    DAY_TRANSITION,
    PLAYING,
    PAUSED,
    INVENTORY,
    GAME_OVER,
    ESCAPED
}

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
        descriptionAr = "تزود المصباح اليدوي بالطاقة عند استخدامها من الحقيبة (+50%).",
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
        descriptionAr = "مفتاح حديدي صدئ يفتح باب زنزانة البداية في القبو."
    ),
    STORAGE_KEY(
        titleAr = "مفتاح المخزن",
        titleEn = "Storage Key",
        descriptionAr = "مفتاح نحاسي قديم يفتح باب غرفة التخزين في ممر القبو."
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
    STORAGE_DOOR,
    STUDY_DOOR,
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
    val revealed: Boolean = true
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
    val stuckTimer: Float = 0f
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
    val currentRoomAr: String = "زنزانة البداية"
)
