package com.example.game.world

import com.example.game.model.PuzzleProgress

enum class EscapeRouteType(val titleAr: String, val isImplementedInCurrentVersion: Boolean) {
    BACK_GATE("البوابة الخلفية", true),
    UNDERGROUND_TRAIN("القطار تحت الأرض", true)
}

interface EscapeRouteHandler {
    val routeType: EscapeRouteType
    fun isReadyToEscape(progress: PuzzleProgress): Boolean
    fun statusSummaryAr(progress: PuzzleProgress): String
}

class BackGateEscapeHandler : EscapeRouteHandler {
    override val routeType: EscapeRouteType = EscapeRouteType.BACK_GATE

    override fun isReadyToEscape(progress: PuzzleProgress): Boolean {
        return progress.powerRestored &&
            progress.wiresCut &&
            progress.leverInstalled &&
            progress.backGateUnlocked
    }

    override fun statusSummaryAr(progress: PuzzleProgress): String {
        val steps = mutableListOf<String>()
        if (!progress.panelCoverRemoved) steps.add("فك غطاء لوحة الكهرباء")
        if (!progress.powerRestored) steps.add("تركيب المصهر الكهربائي")
        if (!progress.wiresCut) steps.add("قطع أسلاك البوابة")
        if (!progress.leverInstalled) steps.add("تركيب الذراع المعدني")
        if (!progress.backGateUnlocked) steps.add("فتح البوابة الخلفية بمفتاحها")
        return if (steps.isEmpty()) "البوابة مفتوحة! اخرج الآن!" else "طريق البوابة: ${steps.first()}"
    }
}

class UndergroundTrainEscapeHandler : EscapeRouteHandler {
    override val routeType: EscapeRouteType = EscapeRouteType.UNDERGROUND_TRAIN

    override fun isReadyToEscape(progress: PuzzleProgress): Boolean {
        return progress.powerRestored &&
            progress.tunnelUnlocked &&
            progress.trainActivated
    }

    override fun statusSummaryAr(progress: PuzzleProgress): String {
        val steps = mutableListOf<String>()
        if (!progress.panelCoverRemoved) steps.add("فك غطاء لوحة الكهرباء")
        if (!progress.powerRestored) steps.add("تشغيل كهرباء القصر بالمصهر")
        if (!progress.tunnelUnlocked) steps.add("فتح بوابة النفق بمفتاح النفق")
        if (!progress.trainActivated) steps.add("تشغيل القطار بمفتاح القطار")
        return if (steps.isEmpty()) "القطار ينطلق! لقد هربت!" else "طريق القطار: ${steps.first()}"
    }
}

object EscapeRouteRegistry {
    val handlers: Map<EscapeRouteType, EscapeRouteHandler> = mapOf(
        EscapeRouteType.BACK_GATE to BackGateEscapeHandler(),
        EscapeRouteType.UNDERGROUND_TRAIN to UndergroundTrainEscapeHandler()
    )

    fun activeEscapeRoute(): EscapeRouteHandler = handlers.getValue(EscapeRouteType.BACK_GATE)
    fun trainEscapeRoute(): EscapeRouteHandler = handlers.getValue(EscapeRouteType.UNDERGROUND_TRAIN)
}
