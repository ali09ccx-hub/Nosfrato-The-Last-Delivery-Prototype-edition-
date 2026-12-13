package com.example.game.world

import com.example.game.model.PuzzleProgress

enum class EscapeEndingKind(val key: String, val titleAr: String) {
    MOUNTAIN("mountain_ending", "نهاية الجبل"),
    MINE("mine_ending", "نهاية المنجم")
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
    override val titleAr: String = "النهاية ١: طريق الجبل (الحديقة الخلفية)"

    override fun isReadyToEscape(progress: PuzzleProgress): Boolean =
        progress.mountainHandleInstalled &&
            progress.mountainRoadUnlocked &&
            progress.mountainGateUnlocked

    override fun milestones(progress: PuzzleProgress): List<Pair<String, Boolean>> = listOf(
        "الخروج من الزنزانة الأولى" to progress.cellUnlocked,
        "قص حاجز باب الخدمة للحديقة بالكماشة" to progress.gardenServiceCleared,
        "فتح الخزنة الحديدية في مكتب الإدارة" to progress.safeOpened,
        "تركيب المقبض الميكانيكي على بوابة الجبل" to progress.mountainHandleInstalled,
        "فك قفل السلسلة بمفتاح الطريق" to progress.mountainRoadUnlocked,
        "فتح بوابة طريق الجبل والخروج" to progress.mountainGateUnlocked
    )

    override fun nextHintAr(progress: PuzzleProgress): String = when {
        !progress.cellUnlocked -> "ابحث عن مفتاح الزنزانة للخروج من السجن"
        !progress.gardenServiceCleared -> "اعثر على الكماشة في مخزن الطابق الرئيسي لفتح باب الحديقة"
        !progress.safeOpened -> "ابحث عن مفتاح الخزنة بين كتب المكتبة وافتح الخزنة في مكتب الإدارة"
        !progress.mountainHandleInstalled -> "ركّب المقبض الميكانيكي في آلية بوابة الجبل بالحديقة الخلفية"
        !progress.mountainRoadUnlocked -> "استخدم مفتاح الطريق لفك سلسلة طريق الجبل"
        !progress.mountainGateUnlocked -> "افتح بوابة الجبل باستخدام مفتاح بوابة الجبل"
        else -> "طريق الجبل مفتوح! اخرج عبر البوابة للهروب!"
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

object EscapeRouteRegistry {
    val allRoutes: List<EscapeRoute> = listOf(MountainEscapeRoute, MineEscapeRoute)
}
