package com.example.game.model

enum class GameScreenMode {
    TITLE,
    LOBBY,
    LOADING,
    INTRO,
    DAY_TRANSITION,
    PLAYING,
    CAPTURED,
    DEATH_CUTSCENE,
    PAUSED,
    INVENTORY,
    GAME_OVER,
    ESCAPED,
    PART2_INTRO,
    PART2_GAME_OVER
}

enum class GameLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val isRtl: Boolean = false
) {
    AR("ar", "العربية", "Arabic", isRtl = true),
    EN("en", "English", "English"),
    FR("fr", "Français", "French"),
    TR("tr", "Türkçe", "Turkish"),
    FA("fa", "فارسی", "Persian", isRtl = true),
    ES("es", "Español", "Spanish"),
    ZH("zh", "中文", "Chinese"),
    RU("ru", "Русский", "Russian"),
    KO("ko", "한국어", "Korean"),
    JA("ja", "日本語", "Japanese"),
    IT("it", "Italiano", "Italian"),
    HI("hi", "हिन्दी", "Hindi"),
    UR("ur", "اردو", "Urdu (Pakistan)", isRtl = true),
    DE("de", "Deutsch", "German"),
    PT("pt", "Português", "Portuguese"),
    ID("id", "Bahasa Indonesia", "Indonesian")
}

enum class FloorLevel(val index: Int, val titleAr: String, val baseY: Float) {
    BASEMENT(0, "الطابق السفلي", 0.0f),
    MAIN_FLOOR(1, "الطابق الرئيسي", 4.0f),
    KINGS_FLOOR(2, "الطابق الثاني — طابق الملوك", 8.0f),
    THIRD_FLOOR(3, "الطابق الثالث — قاعة الأسطوانات", 12.0f),
    YELLOW_MAZE(4, "متاهة المصابيح الصفراء", 16.0f),
    DARK_FOREST(5, "الجزء الثاني — الغابة المظلمة", 20.0f),
    SUB_BASEMENT(6, "الطابق تحت السفلي — السرداب", -4.0f);

    companion object {
        fun fromIndex(i: Int): FloorLevel = entries.firstOrNull { it.index == i } ?: BASEMENT
    }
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
    val musicVolume: Float = 0.80f,
    val sfxVolume: Float = 0.92f,
    val brightness: Float = 0.45f,
    val isMuted: Boolean = false,
    val musicEnabled: Boolean = true,
    val cuteSpiderMode: Boolean = false,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val shaderQuality: Int = 3, // 0 = Off (No Shader), 1 = Low, 2 = Medium, 3 = High
    val resolutionIndex: Int = 1, // 0 = 960x540, 1 = 1280x720, 2 = 1600x900, 3 = 1920x1080
    val targetFps: Int = 60,    // 30, 45, 60
    val cullDistanceMeters: Int = 0, // 0 = Off (no distance culling), otherwise max prop distance in meters
    val enemyNosferatuEnabled: Boolean = true,
    val enemySkeletonEnabled: Boolean = true,
    val enemyWorkerEnabled: Boolean = true,
    val language: GameLanguage = GameLanguage.EN,
    val showObjectiveHint: Boolean = true
)

/** Global ruleset toggle for NOSFERATO: LAST DELIVERY — Beta 0.10 («مع نوسفراتو في القصر»). */
const val BETA_010_ACTIVE = true
const val BETA_010_VERSION_LABEL = "Beta 0.10"

enum class DecorKind {
    ROYAL_BED,
    PRISON_COT,
    VELVET_SOFA,
    ARMCHAIR,
    SIDE_TABLE,
    GRANDFATHER_CLOCK,
    WALL_PAINTING,
    CRIMSON_RUG,
    WINE_BARREL,
    WOOD_CRATE,
    KITCHEN_STOVE,
    FLOOR_CANDELABRA,
    STUDY_DESK,
    BATHTUB,
    GOTHIC_PILLAR,
    NOSFERATU_STATUE_1,
    NOSFERATU_STATUE_2,
    NOSFERATU_STATUE_3,
    GARDEN_TREE,
    GARDEN_BUSH,
    FOREST_TREE,
    STAIR_RAILING,
    STAIR_DROP_MARKER,
    WALL_CLUE_SIGN,
    CROUCH_TUNNEL_ARCH,
    // Beta 1 New Furniture & Outdoor Props
    TOILET_PORCELAIN,
    SINK_VANITY,
    INTERROGATION_TABLE,
    BUNK_BED,
    STONE_FOUNTAIN,
    PARK_BENCH,
    GARGOYLE_STATUE,
    WEEPING_TREE,
    CONTROL_MONITOR_WALL,
    ARCHIVE_RACK,
    RECEPTION_COUNTER,
    CRYPT_SARCOPHAGUS,
    // Beta 0.10 Signature Setpieces (ZERO crosses!)
    NOSFERATU_COFFIN,
    GRAND_PIANO,
    GOTHIC_FIREPLACE,
    ELECTRIC_FENCE_CONDUIT,
    // Beta 1 Blueprint Garden & Horse Stable Props
    STONE_WELL,
    GARDEN_GAZEBO,
    SKELETAL_HORSE,
    STABLE_RAIL_DIVIDER
}

data class DecorProp(
    val id: String,
    val floor: Int,
    val kind: DecorKind,
    val x: Float,
    val z: Float,
    val yaw: Float = 0f,
    val colliderRadius: Float = 0f // 0f for rugs & wall paintings so they don't block walking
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
    val staminaRegenMultiplier: Float,
    val tranquilizeDurationSec: Float
) {
    GHOST(
        titleAr = "الشبح",
        subtitleAr = "استكشاف حر بدون أعداء أو خطر",
        speedMultiplier = 0.0f,
        sightMultiplier = 0.0f,
        hearingMultiplier = 0.0f,
        reactionDelaySec = 999f,
        spawnGraceSec = 999f,
        batteryDrainMultiplier = 0.50f,
        staminaRegenMultiplier = 1.60f,
        tranquilizeDurationSec = 180f
    ),
    EASY(
        titleAr = "سهل",
        subtitleAr = "اللاعب أسرع من الجميع — تخدير دقيقتان",
        speedMultiplier = 0.80f,
        sightMultiplier = 0.78f,
        hearingMultiplier = 0.85f,
        reactionDelaySec = 0.62f,
        spawnGraceSec = 7.5f,
        batteryDrainMultiplier = 0.65f,
        staminaRegenMultiplier = 1.30f,
        tranquilizeDurationSec = 120f
    ),
    NORMAL(
        titleAr = "متوسط",
        subtitleAr = "توازن رعب كلاسيكي — تخدير دقيقة ونصف",
        speedMultiplier = 1.0f,
        sightMultiplier = 1.0f,
        hearingMultiplier = 1.0f,
        reactionDelaySec = 0.40f,
        spawnGraceSec = 5.5f,
        batteryDrainMultiplier = 1.0f,
        staminaRegenMultiplier = 1.0f,
        tranquilizeDurationSec = 90f
    ),
    HARD(
        titleAr = "صعب",
        subtitleAr = "أعداء أسرع قليلاً — تخدير 45 ثانية",
        speedMultiplier = 1.09f,
        sightMultiplier = 1.16f,
        hearingMultiplier = 1.15f,
        reactionDelaySec = 0.25f,
        spawnGraceSec = 4.0f,
        batteryDrainMultiplier = 1.2f,
        staminaRegenMultiplier = 0.88f,
        tranquilizeDurationSec = 45f
    ),
    IMPOSSIBLE(
        titleAr = "مستحيل",
        subtitleAr = "أقصى سرعة ورعب — تخدير 20 ثانية فقط",
        speedMultiplier = 1.17f,
        sightMultiplier = 1.28f,
        hearingMultiplier = 1.28f,
        reactionDelaySec = 0.14f,
        spawnGraceSec = 2.5f,
        batteryDrainMultiplier = 1.38f,
        staminaRegenMultiplier = 0.76f,
        tranquilizeDurationSec = 20f
    )
}

const val MAX_INVENTORY_SIZE = 1

enum class ItemId(
    val titleAr: String,
    val descriptionAr: String,
    val isConsumableBattery: Boolean = false
) {
    // Core exploration & basement
    CELL_KEY("مفتاح الزنزانة", "يفتح باب السجن الحديدي في الطابق السفلي."),
    FLASHLIGHT("مصباح يدوي", "ينير الممرات المظلمة والمنجم. يمكنك تشغيله أو إطفاؤه."),
    BATTERY("بطارية", "تشحن المصباح اليدوي (+50%) وتختفي بعد الاستخدام.", isConsumableBattery = true),
    RUSTY_KEY("المفتاح الصدئ", "يفتح باب المخزن الحديدي في الطابق السفلي."),

    // Main floor & safe progression
    OFFICE_KEY("مفتاح المكتب", "يفتح مكتب الإدارة في الطابق الرئيسي."),
    SAFE_KEY("مفتاح الخزنة", "مخفي بين الكتب — يفتح الخزنة الحديدية في مكتب الإدارة."),
    PLIERS("الكماشة", "تُزيل العائق المعدني عن باب الخدمة المؤدي للحديقة الخلفية."),

    // Ending 1: Mountain Escape Route
    MOUNTAIN_GATE_KEY("مفتاح بوابة الجبل", "من داخل الخزنة — يفتح البوابة الحديدية لطريق الجبل."),
    MECHANICAL_HANDLE("المقبض الميكانيكي", "يُركّب في آلية فتح بوابة الجبل في الحديقة الخلفية."),
    ROAD_KEY("مفتاح الطريق", "من غرفة الضيوف الشرقية — يفتح سلسلة بوابة طريق الجبل الخارجي."),

    // Ending 2: Mine Escape Route
    MINE_KEY("مفتاح المنجم", "من مخزن الطابق السفلي — يفتح بوابة مدخل المنجم."),
    MINECART_HANDLE("مقبض عربة المنجم", "يحرك عربة المنجم العالقة لفتح النفق نحو الجدار الحجري."),
    MINE_CONTROL_KEY("مفتاح غرفة التحكم", "من داخل الخزنة — يفتح غرفة تحكم المنجم في الطابق السفلي."),
    BLAST_CHARGE("عبوة تفجير جاهزة", "عبوة جاهزة تُوضع على الجدار الحجري في نهاية المنجم."),
    DETONATOR_TRIGGER("جهاز التفعيل", "جهاز تحكم عن بُعد لتفعيل العبوة وفتح الجدار الحجري."),

    // Floor 2 (Third Floor) Defense Room — Red Safe & Wooden Tranquilizer Weapon
    DEFENSE_KEY("مفتاح الدفاع", "يفتح الخزنة الحمراء داخل غرفة الدفاع الصغيرة في الطابق الثالث."),
    WOODEN_TRANQ_GUN("مسدس التخدير الخشبي", "يتسع لطقتين من إبر الخشب المخدرة لإسقاط الأعداء من مسافة قريبة أو متوسطة."),
    WOODEN_DART("إبرة تخدير خشبية", "ذخيرة لمسدس التخدير الخشبي — تُضاف تلقائياً لاحتياطي الطلقات."),

    // Alpha 2 — Ending 3: Genie of the Lantern Quest (4 Discs, Lab Safe, Lantern, Lower Corridor, Lamps, Genie Key)
    MUSIC_DISC_1("الأسطوانة الحمراء #1", "أسطوانة موسيقية حمراء مخفية خلف لوحة — تُشغّل في جهاز الطابق الثالث."),
    MUSIC_DISC_2("الأسطوانة الزرقاء #2", "أسطوانة موسيقية زرقاء مخفية خلف لوحة — تُشغّل في جهاز الطابق الثالث."),
    MUSIC_DISC_3("الأسطوانة الخضراء #3", "أسطوانة موسيقية خضراء مخفية خلف لوحة — تُشغّل في جهاز الطابق الثالث."),
    MUSIC_DISC_4("الأسطوانة الذهبية #4", "أسطوانة موسيقية ذهبية مخفية خلف لوحة — تُشغّل في جهاز الطابق الثالث."),
    LAB_SAFE_KEY("مفتاح خزنة المعمل", "مكافأة جهاز الأغاني — يفتح خزنة معمل العالم المجنون للحصول على الفانوس."),
    ANCIENT_LANTERN("الفانوس القديم", "فانوس غامض يُوضع على الطاولة في الممر السفلي لاستدعاء مارد الفانوس."),
    LOWER_CORRIDOR_KEY("مفتاح الممر السفلي", "يفتح الباب المقفل للممر السفلي الجديد في الطابق السفلي."),
    SMALL_LAMP("مصباح صغير", "أحد المصابيح الثمانية المطلوبة لمارد الفانوس داخل المتاهة الصفراء."),
    GENIE_ESCAPE_KEY("مفتاح هروب المارد", "هدية مارد الفانوس بعد جمع المصابيح الثمانية — يفتح باب الهروب الثالث."),

    // Beta 1 — Overhauled Escape Tools & Puzzle Chain
    RECORDS_KEY("مفتاح السجلات", "يفتح باب غرفة السجلات المفتوحة في القصر الجديد."),
    SURVEILLANCE_KEYCARD("بطاقة المراقبة", "تفتح باب غرفة المراقبة لمراجعة الشاشات وكشف الأدلة."),
    INTERROGATION_KEY("مفتاح التحقيق", "يفتح غرفة التحقيق السرية داخل القصر."),
    EVIDENCE_SAFE_KEY("مفتاح خزنة الأدلة", "مخبأ في القصر — يفتح خزنة الأدلة المقفلة داخل غرفة التحقيق."),
    RUSTED_CROWBAR("العتلة الحديدية", "تخلع الألواح والحواجز المعدنية عن باب الخدمة المؤدي للحديقة الخلفية."),
    GUESTHOUSE_PASS("مفتاح بيت الضيوف", "يفتح البوابة الرئيسية لمبنى بيت الضيوف المنفصل في الحديقة."),
    GENERATOR_ROOM_KEY("مفتاح غرفة المولد", "يفتح غرفة المولد الضخم في الحديقة الثانية."),
    INSULATED_SCREWDRIVER("مفك كهربائي معزول", "يصلح لوحة قواطع الكهرباء داخل غرفة المولد الضخم."),
    GENERATOR_FUEL("جالون وقود", "يزوّد المولد الضخم بالوقود اللازم لتشغيله."),
    HIGH_VOLTAGE_FUSE("صمام الجهد العالي", "يكمل دائرة المولد الضخم لإيصال الطاقة لبوابة الخروج."),
    GATE_CRANK_WHEEL("عجلة تدوير البوابة", "تُركّب في آلية رفع بوابة الجبل في الحديقة الخلفية."),

    // Beta 0.10 — Exact 9-Tool Active Set (reuses MOUNTAIN_GATE_KEY, RUSTED_CROWBAR, MECHANICAL_HANDLE, HIGH_VOLTAGE_FUSE)
    LIBRARY_KEY("مفتاح المكتبة", "يفتح باب المكتبة في الطابق الرئيسي."),
    STORAGE_B_KEY("مفتاح المخزن B", "يفتح باب المخزن الصغير B في الطابق الرئيسي."),
    BLUE_KEY("المفتاح الأزرق", "يفتح الخزنة الزرقاء داخل المكتبة."),
    RED_KEY("المفتاح الأحمر", "يفتح الخزنة الحمراء داخل القصر."),
    GREEN_KEY("المفتاح الأخضر", "يفتح الخزنة الخضراء داخل المبنى الخارجي."),

    // Alpha 2 — Part 2: The Dark Forest Weapon (Dormant in Beta 0.10)
    FOREST_KNIFE("السكين", "سكين حادة على أرض الغابة للدفاع عن نفسك ضد أشباح نوسفراتو الطائرة.");

    val shortLabelAr: String
        get() = when (this) {
            CELL_KEY -> "الزنزانة"
            FLASHLIGHT -> "مصباح"
            BATTERY -> "بطارية"
            RUSTY_KEY -> "صدئ"
            OFFICE_KEY -> "المكتب"
            SAFE_KEY -> "الخزنة"
            PLIERS -> "كماشة"
            MOUNTAIN_GATE_KEY -> "البوابة"
            MECHANICAL_HANDLE -> "مقبض"
            ROAD_KEY -> "الطريق"
            MINE_KEY -> "المنجم"
            MINECART_HANDLE -> "العربة"
            MINE_CONTROL_KEY -> "التحكم"
            BLAST_CHARGE -> "العبوة"
            DETONATOR_TRIGGER -> "التفعيل"
            DEFENSE_KEY -> "الدفاع"
            WOODEN_TRANQ_GUN -> "المسدس"
            WOODEN_DART -> "إبرة"
            MUSIC_DISC_1 -> "قرص #1"
            MUSIC_DISC_2 -> "قرص #2"
            MUSIC_DISC_3 -> "قرص #3"
            MUSIC_DISC_4 -> "قرص #4"
            LAB_SAFE_KEY -> "المعمل"
            ANCIENT_LANTERN -> "الفانوس"
            LOWER_CORRIDOR_KEY -> "الممر"
            SMALL_LAMP -> "مصباح"
            GENIE_ESCAPE_KEY -> "المارد"
            RECORDS_KEY -> "السجلات"
            SURVEILLANCE_KEYCARD -> "المراقبة"
            INTERROGATION_KEY -> "التحقيق"
            EVIDENCE_SAFE_KEY -> "الأدلة"
            RUSTED_CROWBAR -> "العتلة"
            GUESTHOUSE_PASS -> "الضيوف"
            GENERATOR_ROOM_KEY -> "المولد"
            INSULATED_SCREWDRIVER -> "المفك"
            GENERATOR_FUEL -> "الوقود"
            HIGH_VOLTAGE_FUSE -> "الفيوز"
            GATE_CRANK_WHEEL -> "العجلة"
            LIBRARY_KEY -> "المكتبة"
            STORAGE_B_KEY -> "المخزن B"
            BLUE_KEY -> "أزرق"
            RED_KEY -> "أحمر"
            GREEN_KEY -> "أخضر"
            FOREST_KNIFE -> "السكين"
        }
}

enum class DoorId {
    // Floor 0 — Basement
    CELL_1_DOOR,
    CELL_2_DOOR,
    WORKERS_DOOR,
    LAB_DOOR,
    BASEMENT_IRON_STORAGE_DOOR,
    MINE_CONTROL_DOOR,
    MINE_ENTRANCE_GATE,

    // Floor 1 — Main Floor & Backyard Garden
    GUEST_WEST_DOOR,
    GUEST_EAST_DOOR,
    BATHROOM_DOOR,
    MAIN_STORAGE_DOOR,
    EAST_OFFICE_DOOR,
    MANAGER_OFFICE_DOOR,
    WEST_LIBRARY_DOOR,
    EAST_LIBRARY_DOOR,
    GARDEN_SERVICE_DOOR,
    MOUNTAIN_EXIT_GATE,

    // Floor 2 — Kings' Floor
    NOSFERATU_CHAMBER_DOOR,
    ASSISTANT_CHAMBER_DOOR,
    KITCHEN_DOOR,
    DINING_WEST_DOOR,
    DINING_CENTER_DOOR,
    DINING_EAST_DOOR,
    DEFENSE_ROOM_DOOR,

    // Alpha 2 — New Doors (Basement Lower Corridor, Genie Maze Portal, Ending 3, Beta Sealed Doors, Part 2 Forest Exit)
    LOWER_CORRIDOR_DOOR,
    GENIE_MAZE_PORTAL_DOOR,
    GENIE_ESCAPE_DOOR,
    BETA_DOOR_1,
    BETA_DOOR_2,
    FOREST_EXIT_GATE,

    // Beta 1 — Newly Opened Manor Rooms, Separate Guest House, Generator Room & Sub-Basement Sealed Tomb
    RECORDS_ROOM_DOOR,
    SURVEILLANCE_DOOR,
    INTERROGATION_DOOR,
    MANOR_EAST_GARDEN_DOOR,
    GUESTHOUSE_FRONT_DOOR,
    GUESTHOUSE_ROOM_1_DOOR,
    GUESTHOUSE_ROOM_2_DOOR,
    GUESTHOUSE_WORKERS_DOOR,
    GUESTHOUSE_BATHROOM_DOOR,
    GENERATOR_ROOM_DOOR,
    BETA_SUB_BASEMENT_DOOR,
    BETA_GUEST_SUITE_DOOR,

    // Beta 0.10 — Compact 2-Floor Manor + Front Garden Electric Fence + Outdoor Annex Doors
    START_BEDROOM_DOOR,
    PIANO_ROOM_DOOR,
    FIREPLACE_ROOM_DOOR,
    DINING_A_DOOR,
    DINING_B_DOOR,
    STORAGE_B_DOOR,
    F2_BEDROOM_WEST_DOOR,
    F2_BEDROOM_EAST_DOOR,
    ANNEX_FRONT_DOOR,
    ANNEX_WORKER_1_DOOR,
    ANNEX_WORKER_2_DOOR,
    ANNEX_GUEST_1_DOOR,
    ANNEX_GUEST_2_DOOR,
    ANNEX_LOCKED_DOOR,
    ELECTRIC_FENCE_GATE,
    // Beta 1 Blueprint Doors (Manor + Detached Horse Stable)
    MAIN_ENTRANCE_DOOR,
    BIG_CLOSET_DOOR,
    LIVING_ROOM_DOOR,
    STABLE_FRONT_DOOR,
    F2_STUDY_DOOR,
    F2_BATHROOM_DOOR,
    F2_HOBBIES_DOOR,
    F2_LARGE_STORAGE_DOOR
}

data class DoorState(
    val id: DoorId,
    val floor: Int,
    val gridX: Int,
    val gridZ: Int,
    val nameAr: String,
    val isVerticalAxis: Boolean,
    val requiredKey: ItemId? = null,
    val isLocked: Boolean = false,
    val isOpen: Boolean = false,
    val openProgress: Float = 0f,
    val isIronBars: Boolean = false,
    val isMetalBarred: Boolean = false,
    val isMountainGate: Boolean = false,
    val isBetaLocked: Boolean = false,
    val isMazePortal: Boolean = false,
    val isGenieEscapeDoor: Boolean = false,
    val isForestExitGate: Boolean = false,
    val isElectricFence: Boolean = false
)

enum class FurnitureKind {
    DRAWER,
    CABINET,
    CHEST,
    SAFE,
    RED_SAFE,
    BOOKSHELF_SECRET,
    LAB_APPARATUS,
    NOTE_STAND,
    ALPHA2_SIGN,
    RECORD_PLAYER,
    CLUE_PAINTING,
    LAB_SAFE,
    LANTERN_TABLE,
    GENIE_NPC,
    BETA_DOOR_SIGN,
    // Beta 1 Interactables
    SECURITY_CONSOLE,
    ELECTRIC_BREAKER_BOX,
    GIANT_GENERATOR,
    FILING_CABINET,
    // Beta 0.10 Color-Coded Safes
    BLUE_SAFE,
    GREEN_SAFE
}

data class InteractiveFurniture(
    val id: String,
    val floor: Int,
    val kind: FurnitureKind,
    val nameAr: String,
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float,
    val facingYaw: Float,
    val isOpen: Boolean = false,
    val openProgress: Float = 0f,
    val requiredItem: ItemId? = null,
    val containedItemUids: List<String> = emptyList(),
    val noteTextAr: String = "",
    val provokesScientist: Boolean = false
)

data class HidingSpot(
    val id: String,
    val floor: Int,
    val nameAr: String,
    val worldX: Float,
    val worldZ: Float,
    val exitX: Float,
    val exitZ: Float,
    val lookYaw: Float,
    val doorOpenProgress: Float = 0f
)

enum class FloorTrapKind {
    CREAKY_PLANKS,
    BROKEN_GLASS,
    LOOSE_GRAVEL
}

data class NoiseFloorTrap(
    val id: String,
    val floor: Int,
    val kind: FloorTrapKind,
    val x: Float,
    val z: Float,
    val radius: Float = 1.05f,
    val cooldownTimer: Float = 0f,
    val roomNameAr: String = ""
)

data class WorldItem(
    val uid: String,
    val itemId: ItemId,
    val floor: Int,
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float,
    val roomNameAr: String,
    val collected: Boolean = false,
    val revealed: Boolean = true,
    val restingYaw: Float = 0.35f,
    val containerFurnitureId: String? = null
)

data class ThrownProjectile(
    val id: String,
    val itemId: ItemId,
    val droppedItemUid: String,
    val floor: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val angVelX: Float = 7.5f,
    val angVelY: Float = 3.5f,
    val bounces: Int = 0,
    val emittedNoise: Boolean = false,
    val age: Float = 0f
)

data class PuzzleProgress(
    // Progression milestones
    val cellUnlocked: Boolean = false,
    val ironStorageUnlocked: Boolean = false,
    val managerOfficeUnlocked: Boolean = false,
    val safeOpened: Boolean = false,
    val gardenServiceCleared: Boolean = false,

    // Ending 1: Mountain Escape Route
    val mountainHandleInstalled: Boolean = false,
    val mountainRoadUnlocked: Boolean = false,
    val mountainGateUnlocked: Boolean = false,

    // Ending 2: Mine Escape Route
    val mineGateUnlocked: Boolean = false,
    val mineControlUnlocked: Boolean = false,
    val minecartMoved: Boolean = false,
    val blastChargePlaced: Boolean = false,
    val mineWallBreached: Boolean = false,
    val defenseSafeOpened: Boolean = false,

    // Ending 3 (Alpha 2): Genie of the Lantern Escape Route
    val disc1Placed: Boolean = false,
    val disc2Placed: Boolean = false,
    val disc3Placed: Boolean = false,
    val disc4Placed: Boolean = false,
    val recordPlayerSolved: Boolean = false,
    val labSafeOpened: Boolean = false,
    val lowerCorridorUnlocked: Boolean = false,
    val lanternPlaced: Boolean = false,
    val genieSummoned: Boolean = false,
    val lampsCollected: Int = 0,
    val genieRewardClaimed: Boolean = false,
    val genieDoorUnlocked: Boolean = false,

    // Beta 1 — Redesigned Manor, Guest House, Generator & Backyard Mountain Gate Progression
    val recordsUnlocked: Boolean = false,
    val surveillanceUnlocked: Boolean = false,
    val surveillanceChecked: Boolean = false,
    val interrogationUnlocked: Boolean = false,
    val guestHouseUnlocked: Boolean = false,
    val generatorUnlocked: Boolean = false,
    val breakerWired: Boolean = false,
    val generatorFueled: Boolean = false,
    val generatorFuseInserted: Boolean = false,

    // Beta 0.10 — «مع نوسفراتو في القصر» Gate & Safe Flags
    val libraryUnlocked: Boolean = false,
    val storageBUnlocked: Boolean = false,
    val diningBUnlocked: Boolean = false,
    val annexWorkersUnlocked: Boolean = false,
    val fencePowered: Boolean = false,
    val fenceOpened: Boolean = false,
    val gateUnlocked: Boolean = false,
    val blueSafeOpened: Boolean = false,
    val redSafeOpened: Boolean = false,
    val greenSafeOpened: Boolean = false
) {
    val discsPlacedCount: Int
        get() = listOf(disc1Placed, disc2Placed, disc3Placed, disc4Placed).count { it }

    val generatorPowered: Boolean
        get() = fencePowered || (breakerWired && generatorFueled && generatorFuseInserted)

    val beta010StepsDone: Int
        get() = listOf(
            libraryUnlocked,
            storageBUnlocked,
            diningBUnlocked,
            blueSafeOpened,
            redSafeOpened,
            greenSafeOpened,
            fencePowered,
            fenceOpened,
            gateUnlocked
        ).count { it }

    val mountainStepsDone: Int
        get() = if (BETA_010_ACTIVE) beta010StepsDone else listOf(
            recordsUnlocked,
            surveillanceUnlocked,
            interrogationUnlocked,
            guestHouseUnlocked,
            generatorPowered,
            gardenServiceCleared,
            mountainHandleInstalled,
            mountainGateUnlocked
        ).count { it }

    val mineStepsDone: Int
        get() = listOf(
            ironStorageUnlocked,
            mineGateUnlocked,
            minecartMoved,
            mineControlUnlocked,
            blastChargePlaced,
            mineWallBreached
        ).count { it }

    val genieStepsDone: Int
        get() = listOf(
            recordPlayerSolved,
            labSafeOpened,
            lowerCorridorUnlocked,
            genieSummoned,
            lampsCollected >= 8,
            genieDoorUnlocked
        ).count { it }
}

enum class EnemyType(val nameAr: String) {
    NOSFERATU("نوسفراتو"),
    OLD_ASSISTANT("مساعد نوسفراتو العجوز"),
    SKELETON_MAIN("الهيكل العظمي (الطابق الرئيسي)"),
    SKELETON_SECOND("هيكل السرداب العظمي"),
    SKELETON_GARDEN("الهيكل العظمي (الحديقة الخلفية)"),
    FAT_COOK("الطباخ السمين"),
    MAD_SCIENTIST("العالم المجنون العجوز"),
    MINE_GIANT("مارد المنجم"),
    MAZE_SPIDER("العنكبوت الضخم"),
    NOSFERATU_GHOST("شبح نوسفراتو"),
    GUEST_WORKER("عامل بيت الضيوف"),
    DEAF_DWARF("القزم الأصم")
}

enum class EnemyAiState {
    PASSIVE_WORK, // Mad Scientist chemical experiments / Fat Cook chopping food
    PATROL,
    SUSPICIOUS,
    INVESTIGATE,
    DETECTED,
    CHASE,
    SEARCH,
    INSPECTING,   // Stopping at dead-end / sound check to look right, left, behind!
    STUNNED,
    TRANQUILIZED  // Knocked flat on floor by wooden tranquilizer dart(s)
}

data class FloorWaypoint(val floor: Int, val tx: Int, val tz: Int)

data class EnemyEntity(
    val id: String,
    val type: EnemyType,
    val floor: Int,
    val x: Float,
    val z: Float,
    val yaw: Float,
    val velX: Float = 0f,
    val velZ: Float = 0f,
    val speedPatrol: Float,
    val speedChase: Float,
    val sightRange: Float, // 0f for Mine Giant (100% blind!)
    val hearingRange: Float,
    val minNoiseThreshold: Float = 0.25f, // High for Fat Cook, tiny for Mine Giant
    val catchRadius: Float,
    val canChangeFloors: Boolean = false,
    val isBlind: Boolean = false,
    val requiresProvocation: Boolean = false,
    val isProvoked: Boolean = false,
    val provokedTimer: Float = 0f,
    val homeFloor: Int = floor,
    val waypoints: List<FloorWaypoint> = emptyList(),
    val waypointIndex: Int = 0,
    val aiState: EnemyAiState = EnemyAiState.PATROL,
    val targetFloor: Int = floor,
    val targetX: Float = x,
    val targetZ: Float = z,
    val stateTimer: Float = 0f,
    val reactionTimer: Float = 0f,
    val chaseMemoryTimer: Float = 0f,
    val searchSweepPhase: Float = 0f,
    val stunnedTimer: Float = 0f,
    val animPhase: Float = 0f,
    val headYaw: Float = 0f,
    val alertLevel: Float = 0f,
    val stepTimer: Float = 0f,
    val rattleTimer: Float = 0f,
    val lastHeardNoiseX: Float = x,
    val lastHeardNoiseZ: Float = z,
    val lastHeardNoiseFloor: Int = floor,
    val path: List<FloorWaypoint> = emptyList(),
    val pathRecalcTimer: Float = 0f,
    val stuckTimer: Float = 0f,
    val alertCooldown: Float = 0f,
    val tranquilizedTimer: Float = 0f,
    val nosferatuDartHits: Int = 0,
    val dodgeFlashTimer: Float = 0f,
    val inspectionVariant: Int = 0,
    val inspectionTimer: Float = 0f,
    val workActivityTimer: Float = 0f,
    val isFlying: Boolean = false,
    val hoverY: Float = 0f,
    val witnessFadeTimer: Float = 0f,
    val witnessedHidingSpotId: String? = null,
    val checkWardrobeTimer: Float = 0f,
    val ghostBanishTimer: Float = 0f,
    val hasSpottedScreamPlayed: Boolean = false,
    val isDeaf: Boolean = false,
    val outdoorZoneOnly: Boolean = false,
    val guestHouseOnly: Boolean = false,
    val frontGardenOnly: Boolean = false,
    val manorOnly: Boolean = false
)

data class BatSwarm(
    val id: String,
    val floor: Int,
    val homeX: Float,
    val homeZ: Float,
    val x: Float = homeX,
    val y: Float = 2.85f,
    val z: Float = homeZ,
    val active: Boolean = false,
    val cooldown: Float = 0f,
    val flightTimer: Float = 0f
)

data class NoiseEvent(
    val floor: Int,
    val x: Float,
    val z: Float,
    val radius: Float,
    val loudness: Float = 1.0f, // 0..1 scale for Cook vs Mine Giant filtering
    val isDecoy: Boolean = false,
    val inLabZone: Boolean = false
)

enum class InteractionTargetKind {
    NONE,
    ITEM,
    DOOR,
    FURNITURE,
    HIDING_SPOT,
    MOUNTAIN_MECHANISM,
    MOUNTAIN_ROAD_LOCK,
    MINECART,
    MINE_STONE_WALL,
    RECORD_PLAYER,
    LANTERN_TABLE,
    GENIE_NPC,
    BETA_DOOR,
    FOREST_EXIT,
    SECURITY_CONSOLE,
    BREAKER_BOX,
    GIANT_GENERATOR
}

data class InteractionPrompt(
    val titleAr: String,
    val subtitleAr: String = "",
    val canInteract: Boolean = false,
    val targetKind: InteractionTargetKind = InteractionTargetKind.NONE,
    val targetId: String = ""
)

data class AimTarget(
    val kind: InteractionTargetKind,
    val targetId: String,
    val labelAr: String,
    val distance: Float,
    val displayName: String = "",
    val requiredItemHint: String = ""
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

data class ShovePromptState(
    val enemyId: String,
    val enemyType: EnemyType,
    val enemyNameAr: String,
    val timeRemaining: Float,
    val duration: Float = 1.55f
)

data class PlayerState(
    val floor: Int = 0,
    val x: Float = 0f,
    val y: Float = 1.62f,
    val z: Float = 0f,
    val yaw: Float = 0f,
    val pitch: Float = 0f,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val isHiding: Boolean = false,
    val hidingSpotId: String? = null,
    val stamina: Float = 100f,
    val hasFlashlight: Boolean = false,
    val flashlightOn: Boolean = false,
    val batteryLevel: Float = 100f,
    val noiseLevel: Float = 0f,
    val dangerLevel: Float = 0f,
    val walkBobPhase: Float = 0f,
    val handSwingTimer: Float = 0f,
    val batDisruptionTimer: Float = 0f,
    val spawnGraceTimer: Float = 0f,
    val shovesRemaining: Int = 2,
    val gunLoadedDarts: Int = 0,
    val reserveWoodenDarts: Int = 0,
    val gunRecoilTimer: Float = 0f,
    val gunReloadTimer: Float = 0f,
    val currentRoomAr: String = "الزنزانة الأولى",
    val inPart2Forest: Boolean = false,
    val isInYellowMaze: Boolean = false,
    val health: Float = 100f,
    val maxHealth: Float = 100f,
    val hasKnife: Boolean = false,
    val knifeSwingTimer: Float = 0f,
    val hurtFlashTimer: Float = 0f,
    val isFallingDrop: Boolean = false,
    val dropVelocityY: Float = 0f
)

data class Part2IntroState(
    val escapeTitle: String = "",
    val timer: Float = 0f,
    val duration: Float = 4.6f,
    val subtitle: String = ""
)

enum class DeathCutsceneKind {
    BOMB_EXECUTION,
    GIANT_SWALLOW,
    COOK_FEAST;

    companion object {
        fun forEnemy(enemyType: EnemyType): DeathCutsceneKind = when (enemyType) {
            EnemyType.MINE_GIANT -> GIANT_SWALLOW
            EnemyType.FAT_COOK -> COOK_FEAST
            else -> BOMB_EXECUTION
        }
    }
}

data class DeathCutsceneState(
    val kind: DeathCutsceneKind,
    val killerType: EnemyType,
    val killerName: String = "",
    val timer: Float = 0f,
    val duration: Float = 4.8f,
    val stage: Int = 0,
    val subtitle: String = "",
    val flashAlpha: Float = 0f,
    val fadeBlack: Float = 0f
)

data class IntroState(
    val stage: Int = 0,
    val timer: Float = 0f,
    val duration: Float = 14.8f,
    val outerDoorOpen: Float = 0f,
    val innerDoorSlam: Float = 1f,
    val skeletonReveal: Float = 0f,
    val fadeBlack: Float = 0f,
    val promptAr: String = ""
)
