package com.example.game.world

import com.example.game.model.PuzzleProgress

enum class EscapeEndingKind(val key: String, val titleAr: String) {
    MOUNTAIN("mountain_ending", "نهاية الجبل"),
    MINE("mine_ending", "نهاية المنجم"),
    GENIE("genie_ending", "نهاية مارد الفانوس")
}

interface EscapeRoute {
    val kind: EscapeEndingKind
    val titleAr: String
    fun isReadyToEscape(progress: PuzzleProgress): Boolean
    fun nextHintAr(progress: PuzzleProgress): String
    fun milestones(progress: PuzzleProgress): List<Pair<String, Boolean>>
}

object MountainEscapeRoute : EscapeRoute {
    override val kind: EscapeEndingKind = EscapeEndingKind.MOUNTAIN
    override val titleAr: String = "نهاية البوابة (Beta 0.10): مع نوسفراتو في القصر"

    override fun isReadyToEscape(progress: PuzzleProgress): Boolean =
        progress.fencePowered &&
            progress.fenceOpened &&
            (progress.gateUnlocked || progress.mountainGateUnlocked)

    override fun milestones(progress: PuzzleProgress): List<Pair<String, Boolean>> = listOf(
        "فتح المكتبة (مفتاح المكتبة) والمخزن الصغير B" to (progress.libraryUnlocked && progress.storageBUnlocked),
        "فتح غرف العمال أو قاعة الطعام الثانية بالعتلة" to (progress.diningBUnlocked || progress.annexWorkersUnlocked),
        "فتح الخزائن الثلاث (الزرقاء والحمراء والخضراء)" to (progress.blueSafeOpened && progress.redSafeOpened && progress.greenSafeOpened),
        "وضع الفيوز في محرك المولد لكهربة السياج" to progress.fencePowered,
        "استخدام المقبض الميكانيكي لفتح السياج الكهربائي" to progress.fenceOpened,
        "فتح البوابة الرئيسية بمفتاح البوابة والهروب" to (progress.gateUnlocked || progress.mountainGateUnlocked)
    )

    override fun nextHintAr(progress: PuzzleProgress): String = when {
        !progress.libraryUnlocked && !progress.storageBUnlocked ->
            "ابحث عن مفتاح المكتبة ومفتاح المخزن B وتجنّب نوسفراتو عبر فتحات الانحناء"
        !progress.fencePowered ->
            "اعثر على الفيوز داخل إحدى الخزائن وضعه في محرك المولد الخارجي لكهربة السياج"
        !progress.fenceOpened ->
            "السياج مفعّل! استخدم المقبض الميكانيكي عند بوابة السياج في الحديقة الأمامية"
        !progress.gateUnlocked && !progress.mountainGateUnlocked ->
            "افتح البوابة الرئيسية باستخدام مفتاح البوابة واهرب!"
        else -> "السياج والبوابة مفتوحان! اهرب الآن!"
    }
}

object MineEscapeRoute : EscapeRoute {
    override val kind: EscapeEndingKind = EscapeEndingKind.MINE
    override val titleAr: String = "النهاية ٢: نفق المنجم (الطابق السفلي)"

    override fun isReadyToEscape(progress: PuzzleProgress): Boolean =
        progress.mineGateUnlocked &&
            progress.minecartMoved &&
            progress.blastChargePlaced &&
            progress.mineWallBreached

    override fun milestones(progress: PuzzleProgress): List<Pair<String, Boolean>> = listOf(
        "فتح مخزن القبو الحديدي (المفتاح الصدئ)" to progress.ironStorageUnlocked,
        "فتح بوابة مدخل المنجم (مفتاح المنجم)" to progress.mineGateUnlocked,
        "تحريك عربة المنجم داخل النفق (بهدوء!)" to progress.minecartMoved,
        "فتح غرفة تحكم المنجم (مفتاح الخزنة)" to progress.mineControlUnlocked,
        "وضع عبوة التفجير الجاهزة على الجدار الحجري" to progress.blastChargePlaced,
        "تفعيل العبوة وفتح مخرج المنجم" to progress.mineWallBreached
    )

    override fun nextHintAr(progress: PuzzleProgress): String = when {
        !progress.cellUnlocked -> "ابحث عن مفتاح الزنزانة للخروج من السجن"
        !progress.ironStorageUnlocked -> "اعثر على المفتاح الصدئ في غرفة العمال لفتح مخزن القبو"
        !progress.mineGateUnlocked -> "خذ مفتاح المنجم من مخزن القبو وافتح بوابة المنجم"
        !progress.minecartMoved -> "ابحث عن مقبض عربة المنجم لتحريك العربة داخل النفق (انحنِ عن مارد المنجم!)"
        !progress.blastChargePlaced -> "ضع عبوة التفجير الجاهزة على الجدار الحجري في نهاية المنجم"
        !progress.mineWallBreached -> "افتح غرفة التحكم بمفتاح الخزنة وفعّل العبوة بجهاز التفعيل"
        else -> "الجدار الحجري مفتوح! اهرب عبر مخرج المنجم!"
    }
}

object GenieEscapeRoute : EscapeRoute {
    override val kind: EscapeEndingKind = EscapeEndingKind.GENIE
    override val titleAr: String = "النهاية ٣: مارد الفانوس (الطابق الثالث والمتاهة)"

    override fun isReadyToEscape(progress: PuzzleProgress): Boolean =
        progress.recordPlayerSolved &&
            progress.labSafeOpened &&
            progress.genieSummoned &&
            progress.lampsCollected >= 8 &&
            progress.genieDoorUnlocked

    override fun milestones(progress: PuzzleProgress): List<Pair<String, Boolean>> = listOf(
        "جمع الأسطوانات الـ4 خلف اللوحات وتشغيلها بالترتيب (الطابق الثالث)" to progress.recordPlayerSolved,
        "فتح خزنة معمل العالم المجنون وأخذ الفانوس القديم" to progress.labSafeOpened,
        "فتح الممر السفلي الجديد في الطابق السفلي" to progress.lowerCorridorUnlocked,
        "وضع الفانوس على الطاولة وفركه لاستدعاء مارد الفانوس" to progress.genieSummoned,
        "جمع المصابيح الثمانية في المتاهة الصفراء (${progress.lampsCollected}/8)" to (progress.lampsCollected >= 8),
        "أخذ مفتاح المارد وفتح باب الهروب الثالث" to progress.genieDoorUnlocked
    )

    override fun nextHintAr(progress: PuzzleProgress): String = when {
        !progress.recordPlayerSolved -> "ابحث خلف اللوحات عن الأسطوانات الـ4 وضعها بالترتيب في جهاز الطابق الثالث"
        !progress.labSafeOpened -> "افتح خزنة معمل العالم المجنون بمفتاح المعمل للحصول على الفانوس القديم"
        !progress.lowerCorridorUnlocked -> "اعثر على مفتاح الممر السفلي وافتح الممر الجديد في الطابق السفلي"
        !progress.genieSummoned -> "ضع الفانوس القديم على طاولة الممر السفلي وافركه لاستدعاء المارد"
        progress.lampsCollected < 8 -> "ادخل المتاهة الصفراء واجمع 8 مصابيح صغيرة مع تجنب العنكبوت (${progress.lampsCollected}/8)"
        !progress.genieRewardClaimed -> "عُد إلى مارد الفانوس لتسلّم مفتاح باب الهروب الثالث"
        !progress.genieDoorUnlocked -> "افتح باب الهروب الثالث بجوار مارد الفانوس!"
        else -> "باب الهروب الثالث مفتوح! اهرب إلى الغابة!"
    }
}

object EscapeRouteRegistry {
    val allRoutes: List<EscapeRoute> = listOf(MountainEscapeRoute, MineEscapeRoute, GenieEscapeRoute)
}
