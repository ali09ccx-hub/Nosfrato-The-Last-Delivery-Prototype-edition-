package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import com.example.game.i18n.GameStrings
import com.example.game.i18n.GameWorldLocalization
import com.example.game.model.BETA_010_ACTIVE
import com.example.game.model.InteractionTargetKind
import com.example.game.model.ItemId
import com.example.game.state.GameUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure minimalist monochrome chalk-sketch Horror HUD for NOSFERATO: LAST DELIVERY — ALPHA 1.
 * Zero text, zero hints, zero toasts, zero day counter, zero sprint/flashlight clutter:
 * - Top-left (~16% in): Chalk-sketched rounded square Settings Gear button
 * - Upper-left edge: Unboxed chalk-sketched Human Silhouette (standing / crouching toggle)
 * - Bottom-left: Chalk-hatched circular Virtual Joystick (zero-latency raw pointer engine)
 * - Dead center: Crisp tiny white square aim dot (no cross)
 * - Middle-right edge: Chalk-sketched circular Hand interact button (HIDDEN until aiming at an interactable!)
 * - Conditional icon-only chalk controls when holding items/gun or escaping a grab
 */
@Composable
fun GameHudOverlay(
    state: GameUiState,
    onJoystick: (Float, Float) -> Unit,
    onSprintChanged: (Boolean) -> Unit,
    onToggleCrouch: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onInteract: () -> Unit,
    onThrowItem: () -> Unit,
    onFireGun: () -> Unit,
    onReloadGun: () -> Unit,
    onSelectSlot: (Int) -> Unit,
    onQuickShove: () -> Unit,
    onOpenInventory: () -> Unit,
    onPause: () -> Unit,
    onSlashKnife: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Keep unused callbacks referenced cleanly without altering callers
    @Suppress("UNUSED_EXPRESSION")
    onSprintChanged
    @Suppress("UNUSED_EXPRESSION")
    onToggleFlashlight
    @Suppress("UNUSED_EXPRESSION")
    onSelectSlot
    @Suppress("UNUSED_EXPRESSION")
    onOpenInventory

    val lang = state.settings.language
    val ui = GameStrings.of(lang)
    val holdingGun = !BETA_010_ACTIVE && state.activeHeldItem == ItemId.WOODEN_TRANQ_GUN && !state.player.isHiding
    val holdingKnife = !BETA_010_ACTIVE && state.activeHeldItem == ItemId.FOREST_KNIFE && !state.player.isHiding
    val hasTarget = (state.aimTarget != null && !state.player.isHiding) || state.player.isHiding
    val enemyLocked = (holdingGun || holdingKnife) && state.aimEnemyInRange

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = modifier.fillMaxSize()) {
            // --- PART 2 RED DAMAGE FLASH VIGNETTE (ONLY WHEN DAMAGED BY SPECTRAL GHOSTS) ---
            val dmgAlpha = (state.player.hurtFlashTimer * 1.4f).coerceIn(0f, 0.55f)
            if (dmgAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFF9C0A16).copy(alpha = dmgAlpha)
                                )
                            )
                        )
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
            // --- DEAD CENTER: TINY CRISP WHITE SQUARE AIM DOT (ZERO CROSS) ---
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(
                        when {
                            enemyLocked -> 10.dp
                            hasTarget -> 8.dp
                            else -> 6.dp
                        }
                    )
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(
                        when {
                            enemyLocked -> Color(0xFFFF3846)
                            hasTarget -> Color(0xFFFFFFFF)
                            else -> Color(0xF0F5F5F5)
                        }
                    )
            )

            // --- ONLY AIMED ITEM NAME OR LOCKED DOOR/SAFE REQUIRED-ITEM MESSAGE (ZERO OTHER TEXTS!) ---
            val aim = state.aimTarget
            val centerAimText = when {
                state.lockFeedbackMessage.isNotEmpty() -> state.lockFeedbackMessage
                aim != null && !state.player.isHiding && aim.requiredItemHint.isNotEmpty() -> aim.requiredItemHint
                aim != null && !state.player.isHiding && aim.kind == InteractionTargetKind.ITEM && aim.displayName.isNotEmpty() -> aim.displayName
                else -> ""
            }
            if (centerAimText.isNotEmpty()) {
                val isLockHint = state.lockFeedbackMessage.isNotEmpty() ||
                    (aim != null && !state.player.isHiding && aim.requiredItemHint.isNotEmpty())
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x9E07070A))
                            .border(
                                width = 1.dp,
                                color = if (isLockHint) Color(0xB8F0D2A2) else Color(0x88E8E8E8),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                            .testTag("aim_item_or_lock_label")
                    ) {
                        Text(
                            text = centerAimText,
                            color = if (isLockHint) Color(0xFFFBE7C6) else Color(0xFFF5F5F5),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Serif,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // --- TOP-LEFT OFFSET (~112dp from start): CHALK SETTINGS GEAR BUTTON ---
            ChalkSettingsGearButton(
                contentDesc = ui.pause,
                onClick = onPause,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 104.dp, top = 2.dp)
                    .testTag("pause_button")
            )

            // --- UPPER-LEFT EDGE: UNBOXED CHALK HUMAN SILHOUETTE CROUCH / STAND TOGGLE ---
            if (!state.player.isHiding) {
                ChalkPostureToggle(
                    isCrouching = state.player.isCrouching,
                    contentDesc = ui.crouch,
                    onClick = onToggleCrouch,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 6.dp, top = 36.dp)
                        .testTag("crouch_button")
                )
            }

            // --- TOP-CENTER CONDITIONAL ALPHA 2 HUD BARS (PART 2 HEALTH / YELLOW MAZE LAMPS / GENIE DIALOGUE) ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.player.inPart2Forest) {
                    val hpFrac = (state.player.health / state.player.maxHealth.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val barColor = when {
                        hpFrac > 0.55f -> Color(0xFF39D978)
                        hpFrac > 0.28f -> Color(0xFFF0B429)
                        else -> Color(0xFFFF3846)
                    }
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Column(
                            modifier = Modifier
                                .width(220.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xB808090C))
                                .border(1.2.dp, barColor.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("part2_health_bar"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = GameWorldLocalization.healthLabel(lang),
                                    color = Color(0xFFF3EEE6),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Serif
                                )
                                Text(
                                    text = "${state.player.health.toInt()} / ${state.player.maxHealth.toInt()}",
                                    color = barColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0x55FFFFFF))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(hpFrac)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }

                if (state.player.isInYellowMaze) {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xC41D1606))
                                .border(1.2.dp, Color(0xFFF6D258), RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                                .testTag("yellow_maze_lamp_counter")
                        ) {
                            Text(
                                text = GameWorldLocalization.lampsCounterLabel(lang, state.puzzle.lampsCollected),
                                color = Color(0xFFFFEC9E),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Serif
                            )
                        }
                    }
                }

                if (state.genieDialogueText.isNotEmpty()) {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 460.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xD8081C24))
                                .border(1.3.dp, Color(0xFF4BE3E8), RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("genie_dialogue_banner")
                        ) {
                            Text(
                                text = state.genieDialogueText,
                                color = Color(0xFFE6FCFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Serif,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Single-item carry only — no inventory bag or hotbar slots on HUD!

            // --- BOTTOM-LEFT: CHALK-HATCHED VIRTUAL JOYSTICK ---
            if (!state.player.isHiding) {
                ChalkVirtualJoystick(
                    onMove = onJoystick,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 4.dp, bottom = 6.dp)
                )
            }

            // --- MIDDLE-RIGHT EDGE: CHALK HAND INTERACT BUTTON (COMPLETELY HIDDEN UNLESS AIMING AT INTERACTABLE!) ---
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp, top = 28.dp)
            ) {
                AnimatedVisibility(
                    visible = hasTarget,
                    enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.85f),
                    exit = fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.85f)
                ) {
                    ChalkHandInteractButton(
                        contentDesc = state.aimTarget?.displayName?.ifEmpty { state.aimTarget?.labelAr ?: "" } ?: ui.exitWardrobe,
                        onClick = onInteract,
                        modifier = Modifier.testTag("interact_button")
                    )
                }
            }

            // --- BOTTOM-RIGHT: ICON-ONLY CHALK TRANQ GUN FIRE & RELOAD (ONLY WHEN HOLDING GUN, ZERO TEXT, ZERO CROSS) ---
            if (holdingGun) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Icon-only reload button with 2 minimal dart pips (no text)
                    ChalkReloadCircleButton(
                        loadedDarts = state.player.gunLoadedDarts,
                        hasReserve = state.player.reserveWoodenDarts > 0,
                        contentDesc = ui.reload,
                        onClick = onReloadGun,
                        modifier = Modifier.testTag("reload_gun_button")
                    )
                    // Icon-only chalk circular bullseye fire button (ring + dot, NO + cross)
                    ChalkFireCircleButton(
                        locked = enemyLocked,
                        contentDesc = ui.fire,
                        onClick = onFireGun,
                        modifier = Modifier.testTag("fire_gun_button")
                    )
                }
            } else if (holdingKnife) {
                // --- BOTTOM-RIGHT: CHALK FOREST KNIFE SLASH BUTTON (PART 2 DARK FOREST) ---
                ChalkKnifeSlashButton(
                    locked = enemyLocked,
                    contentDesc = GameWorldLocalization.slashLabel(lang),
                    onClick = onSlashKnife,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 14.dp)
                        .testTag("knife_slash_button")
                )
            }

            // --- BOTTOM-CENTER: CHALK-SKETCHED LOCALIZED DROP/THROW BUTTON (ONLY VISIBLE WHEN CARRYING AN ITEM) ---
            if (state.activeHeldItem != null && !state.player.isHiding) {
                ChalkDropButton(
                    label = ui.throwPrefix,
                    isRtl = lang.isRtl,
                    onClick = onThrowItem,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                        .testTag("throw_item_button")
                )
            }

            // --- CENTER-BOTTOM: ICON-ONLY PULSING CHALK PUSH-HAND WHEN GRABBED (ZERO TEXT) ---
            if (state.activeShoveEnemyId != null) {
                val pulseTransition = rememberInfiniteTransition(label = "shovePulse")
                val pulseScale by pulseTransition.animateFloat(
                    initialValue = 0.94f,
                    targetValue = 1.08f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(260, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "shoveScale"
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 120.dp)
                        .size((76f * pulseScale).dp)
                        .testTag("quick_shove_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onQuickShove
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ChalkHandInteractButton(
                        contentDesc = ui.pushPrefix,
                        onClick = onQuickShove,
                        accentColor = Color(0xFFFF5A64)
                    )
                }
            }
            }
        }
    }
}

/**
 * Pre-bakes a complex chalk-hatched vector graphic ONCE into a GPU-friendly ImageBitmap
 * so every HUD frame & joystick touch event only performs a single fast drawImage blit (60 FPS!).
 */
@Composable
private fun rememberCachedChalkBitmap(
    vararg keys: Any?,
    widthPx: Int,
    heightPx: Int,
    drawBlock: DrawScope.() -> Unit
): ImageBitmap {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    return remember(*keys, widthPx, heightPx, density, layoutDirection) {
        val w = widthPx.coerceAtLeast(1)
        val h = heightPx.coerceAtLeast(1)
        val bitmap = ImageBitmap(w, h)
        val canvas = androidx.compose.ui.graphics.Canvas(bitmap)
        CanvasDrawScope().draw(
            density = density,
            layoutDirection = layoutDirection,
            canvas = canvas,
            size = Size(w.toFloat(), h.toFloat()),
            block = drawBlock
        )
        bitmap
    }
}

/**
 * Draws crisp diagonal chalk/pencil hatching strokes inside the currently clipped path.
 */
private fun DrawScope.drawChalkHatch(
    bounds: Rect,
    color: Color = Color(0xDDE8E8E8),
    spacing: Float = 5.4f,
    strokeWidth: Float = 1.45f,
    angleRad: Float = -0.68f,
    crossShade: Boolean = true
) {
    val cx = bounds.center.x
    val cy = bounds.center.y
    val diag = hypot(bounds.width, bounds.height) * 0.85f
    val cosA = cos(angleRad)
    val sinA = sin(angleRad)
    val perpX = -sinA
    val perpY = cosA

    var t = -diag
    var idx = 0
    while (t <= diag) {
        val jitter = ((idx * 37) % 7 - 3) * 0.35f
        val px = cx + perpX * (t + jitter)
        val py = cy + perpY * (t + jitter)
        val alphaMod = 0.72f + ((idx * 19) % 5) * 0.07f
        drawLine(
            color = color.copy(alpha = (color.alpha * alphaMod).coerceIn(0f, 1f)),
            start = Offset(px - cosA * diag, py - sinA * diag),
            end = Offset(px + cosA * diag, py + sinA * diag),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        t += spacing
        idx++
    }

    if (crossShade) {
        val secondaryA = angleRad + 0.14f
        val c2 = cos(secondaryA)
        val s2 = sin(secondaryA)
        val p2x = -s2
        val p2y = c2
        var t2 = -diag
        var j = 0
        while (t2 <= diag) {
            val px = cx + p2x * t2
            val py = cy + p2y * t2
            drawLine(
                color = color.copy(alpha = (color.alpha * 0.38f).coerceIn(0f, 1f)),
                start = Offset(px - c2 * diag, py - s2 * diag),
                end = Offset(px + c2 * diag, py + s2 * diag),
                strokeWidth = strokeWidth * 0.85f
            )
            t2 += spacing * 1.9f
            j++
        }
    }
}

/**
 * Top-left chalk-sketched rounded square Settings Gear button matching the reference screenshots.
 */
@Composable
private fun ChalkSettingsGearButton(
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sizePx = with(LocalDensity.current) { 56.dp.roundToPx() }
    val cachedBitmap = rememberCachedChalkBitmap("chalk_gear", widthPx = sizePx, heightPx = sizePx) {
        val inset = size.minDimension * 0.08f
        val boxRect = Rect(inset, inset, size.width - inset, size.height - inset)
        val corner = CornerRadius(size.minDimension * 0.14f)

        drawRoundRect(
            color = Color(0x8A08080B),
            topLeft = boxRect.topLeft,
            size = boxRect.size,
            cornerRadius = corner
        )

        val framePath = Path().apply {
            addRoundRect(RoundRect(boxRect, corner))
        }
        drawPath(
            path = framePath,
            color = Color(0xEEEAEAEA),
            style = Stroke(width = 2.6f, join = StrokeJoin.Round)
        )
        drawRoundRect(
            color = Color(0x80FFFFFF),
            topLeft = Offset(inset + 2.5f, inset + 2.5f),
            size = Size(boxRect.width - 5f, boxRect.height - 5f),
            cornerRadius = CornerRadius(corner.x * 0.85f),
            style = Stroke(width = 1.2f)
        )

        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val outerR = size.minDimension * 0.30f
        val rootR = size.minDimension * 0.215f
        val holeR = size.minDimension * 0.095f
        val teeth = 8
        val gearPath = Path()
        for (i in 0 until teeth) {
            val baseAngle = (i.toFloat() / teeth) * (2f * PI.toFloat()) - PI.toFloat() * 0.5f
            val step = (2f * PI.toFloat()) / teeth
            val a0 = baseAngle - step * 0.22f
            val a1 = baseAngle - step * 0.14f
            val a2 = baseAngle + step * 0.14f
            val a3 = baseAngle + step * 0.22f
            val nextA0 = baseAngle + step - step * 0.22f

            val p0 = Offset(center.x + cos(a0) * rootR, center.y + sin(a0) * rootR)
            val p1 = Offset(center.x + cos(a1) * outerR, center.y + sin(a1) * outerR)
            val p2 = Offset(center.x + cos(a2) * outerR, center.y + sin(a2) * outerR)
            val p3 = Offset(center.x + cos(a3) * rootR, center.y + sin(a3) * rootR)
            val p4 = Offset(center.x + cos(nextA0) * rootR, center.y + sin(nextA0) * rootR)

            if (i == 0) gearPath.moveTo(p0.x, p0.y) else gearPath.lineTo(p0.x, p0.y)
            gearPath.lineTo(p1.x, p1.y)
            gearPath.lineTo(p2.x, p2.y)
            gearPath.lineTo(p3.x, p3.y)
            gearPath.lineTo(p4.x, p4.y)
        }
        gearPath.close()

        drawPath(path = gearPath, color = Color(0xF0EFEFEF))
        clipPath(gearPath) {
            drawChalkHatch(
                bounds = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR),
                color = Color(0x55B8B8B8),
                spacing = 4.2f,
                strokeWidth = 1.1f,
                crossShade = false
            )
        }
        drawCircle(color = Color(0xFF0A0A0D), radius = holeR, center = center)
        drawCircle(color = Color(0xFFE0E0E0), radius = holeR, center = center, style = Stroke(width = 1.4f))
    }

    Box(
        modifier = modifier
            .size(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(cachedBitmap)
        }
    }
}

/**
 * Unboxed chalk-sketched Human Silhouette toggle (Standing vs. Crouching) matching the reference screenshots.
 */
@Composable
private fun ChalkPostureToggle(
    isCrouching: Boolean,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val wPx = with(density) { 62.dp.roundToPx() }
    val hPx = with(density) { 96.dp.roundToPx() }
    val cachedBitmap = rememberCachedChalkBitmap("chalk_posture", isCrouching, widthPx = wPx, heightPx = hPx) {
        val w = size.width
        val h = size.height
        val figurePath = if (isCrouching) {
            buildCrouchingSilhouettePath(w, h)
        } else {
            buildStandingSilhouettePath(w, h)
        }
        val bounds = Rect(0f, 0f, w, h)

        drawPath(path = figurePath, color = Color(0x96141418))
        clipPath(figurePath) {
            drawChalkHatch(
                bounds = bounds,
                color = Color(0xDCE6E6E6),
                spacing = 4.6f,
                strokeWidth = 1.35f,
                angleRad = -0.74f,
                crossShade = true
            )
        }
        drawPath(
            path = figurePath,
            color = Color(0xF0EDEDED),
            style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    Box(
        modifier = modifier
            .size(width = 62.dp, height = 96.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(cachedBitmap)
        }
    }
}

private fun buildStandingSilhouettePath(w: Float, h: Float): Path {
    // Classic standing human figure matching Screenshot 2 (head, neck, shoulders, arms down, legs apart)
    return Path().apply {
        // Head oval (top center)
        addOval(Rect(w * 0.37f, h * 0.04f, w * 0.63f, h * 0.21f))

        // Continuous torso, arms, and legs silhouette
        moveTo(w * 0.44f, h * 0.20f)
        lineTo(w * 0.30f, h * 0.24f) // left shoulder
        lineTo(w * 0.20f, h * 0.30f) // left upper arm outer
        lineTo(w * 0.16f, h * 0.48f) // left elbow
        lineTo(w * 0.18f, h * 0.60f) // left hand outer
        lineTo(w * 0.25f, h * 0.60f) // left hand inner
        lineTo(w * 0.27f, h * 0.48f) // left forearm inner
        lineTo(w * 0.31f, h * 0.36f) // left armpit
        lineTo(w * 0.32f, h * 0.54f) // left waist/hip
        lineTo(w * 0.29f, h * 0.74f) // left outer leg
        lineTo(w * 0.26f, h * 0.90f) // left ankle
        lineTo(w * 0.20f, h * 0.95f) // left toe
        lineTo(w * 0.36f, h * 0.95f) // left heel
        lineTo(w * 0.39f, h * 0.89f) // left inner calf
        lineTo(w * 0.45f, h * 0.68f) // left inner thigh
        lineTo(w * 0.50f, h * 0.61f) // crotch apex
        lineTo(w * 0.55f, h * 0.68f) // right inner thigh
        lineTo(w * 0.61f, h * 0.89f) // right inner calf
        lineTo(w * 0.64f, h * 0.95f) // right heel
        lineTo(w * 0.80f, h * 0.95f) // right toe
        lineTo(w * 0.74f, h * 0.90f) // right ankle
        lineTo(w * 0.71f, h * 0.74f) // right outer leg
        lineTo(w * 0.68f, h * 0.54f) // right waist/hip
        lineTo(w * 0.69f, h * 0.36f) // right armpit
        lineTo(w * 0.73f, h * 0.48f) // right forearm inner
        lineTo(w * 0.75f, h * 0.60f) // right hand inner
        lineTo(w * 0.82f, h * 0.60f) // right hand outer
        lineTo(w * 0.84f, h * 0.48f) // right elbow
        lineTo(w * 0.80f, h * 0.30f) // right upper arm outer
        lineTo(w * 0.70f, h * 0.24f) // right shoulder
        lineTo(w * 0.56f, h * 0.20f) // right neck
        close()
    }
}

private fun buildCrouchingSilhouettePath(w: Float, h: Float): Path {
    // Side-profile crouched/squatting figure matching Screenshot 1 (head forward-right, hunched back, tucked knees, feet down)
    return Path().apply {
        // Head leaning forward-right
        addOval(Rect(w * 0.54f, h * 0.22f, w * 0.82f, h * 0.41f))

        // Hunched torso + tucked knees + planted crouched boots
        moveTo(w * 0.57f, h * 0.37f) // back of neck
        cubicTo(
            w * 0.34f, h * 0.40f,
            w * 0.16f, h * 0.53f,
            w * 0.17f, h * 0.68f
        ) // curved hunched back down to hip
        cubicTo(
            w * 0.18f, h * 0.78f,
            w * 0.28f, h * 0.83f,
            w * 0.37f, h * 0.84f
        ) // back thigh tucked
        lineTo(w * 0.26f, h * 0.90f) // back heel
        lineTo(w * 0.42f, h * 0.94f) // back foot sole
        lineTo(w * 0.52f, h * 0.90f) // front ankle
        lineTo(w * 0.65f, h * 0.94f) // front boot toe
        lineTo(w * 0.76f, h * 0.91f) // front toe tip
        lineTo(w * 0.67f, h * 0.82f) // front shin lower
        cubicTo(
            w * 0.79f, h * 0.72f,
            w * 0.83f, h * 0.61f,
            w * 0.72f, h * 0.53f
        ) // tucked forward knee
        lineTo(w * 0.69f, h * 0.42f) // chest & shoulder tuck
        close()
    }
}

/**
 * Circular chalk-sketched Hand interact button matching Screenshot 1 & 2 (5 fingers + hatched palm + hatched outer circle).
 */
@Composable
private fun ChalkHandInteractButton(
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFEEEEEE)
) {
    val sizePx = with(LocalDensity.current) { 84.dp.roundToPx() }
    val cachedBitmap = rememberCachedChalkBitmap("chalk_hand", accentColor.value, widthPx = sizePx, heightPx = sizePx) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val outerR = size.minDimension * 0.46f
        val innerR = size.minDimension * 0.39f

        drawCircle(color = Color(0x8808080C), radius = outerR, center = center)

        val ringPath = Path().apply {
            addOval(Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR))
            addOval(Rect(center.x - innerR, center.y - innerR, center.x + innerR, center.y + innerR))
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
        }
        clipPath(ringPath) {
            drawChalkHatch(
                bounds = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR),
                color = accentColor.copy(alpha = 0.88f),
                spacing = 4.2f,
                strokeWidth = 1.6f,
                angleRad = -0.72f,
                crossShade = true
            )
        }
        drawCircle(color = accentColor, radius = outerR, center = center, style = Stroke(width = 2.0f))
        drawCircle(color = accentColor.copy(alpha = 0.72f), radius = innerR, center = center, style = Stroke(width = 1.2f))

        val handPath = buildChalkHandPath(size.width, size.height)
        drawPath(path = handPath, color = Color(0x6616161B))
        clipPath(handPath) {
            drawChalkHatch(
                bounds = Rect(center.x - innerR, center.y - innerR, center.x + innerR, center.y + innerR),
                color = accentColor.copy(alpha = 0.86f),
                spacing = 4.0f,
                strokeWidth = 1.35f,
                angleRad = -0.66f,
                crossShade = true
            )
        }
        drawPath(
            path = handPath,
            color = accentColor,
            style = Stroke(width = 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    Box(
        modifier = modifier
            .size(84.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(cachedBitmap)
        }
    }
}

private fun buildChalkHandPath(w: Float, h: Float): Path {
    // Expressive open 5-finger horror hand matching the right-side circle in the reference screenshots
    return Path().apply {
        // Wrist base bottom-left to bottom-right
        moveTo(w * 0.42f, h * 0.76f)
        // Left palm edge out to thumb
        lineTo(w * 0.36f, h * 0.66f)
        // Thumb (left, splayed upward)
        lineTo(w * 0.25f, h * 0.55f)
        cubicTo(w * 0.22f, h * 0.51f, w * 0.26f, h * 0.46f, w * 0.31f, h * 0.49f)
        lineTo(w * 0.39f, h * 0.55f)
        // Index finger
        lineTo(w * 0.36f, h * 0.30f)
        cubicTo(w * 0.36f, h * 0.25f, w * 0.43f, h * 0.25f, w * 0.44f, h * 0.30f)
        lineTo(w * 0.47f, h * 0.47f)
        // Middle finger (tallest)
        lineTo(w * 0.48f, h * 0.24f)
        cubicTo(w * 0.48f, h * 0.19f, w * 0.55f, h * 0.19f, w * 0.56f, h * 0.24f)
        lineTo(w * 0.56f, h * 0.46f)
        // Ring finger
        lineTo(w * 0.60f, h * 0.27f)
        cubicTo(w * 0.61f, h * 0.22f, w * 0.68f, h * 0.23f, w * 0.67f, h * 0.28f)
        lineTo(w * 0.63f, h * 0.49f)
        // Pinky finger
        lineTo(w * 0.71f, h * 0.37f)
        cubicTo(w * 0.74f, h * 0.33f, w * 0.79f, h * 0.36f, w * 0.77f, h * 0.41f)
        lineTo(w * 0.68f, h * 0.59f)
        // Right palm contour down to wrist
        cubicTo(w * 0.68f, h * 0.68f, w * 0.64f, h * 0.75f, w * 0.58f, h * 0.76f)
        close()
    }
}

/**
 * Icon-only chalk Fire circle (circular bullseye ring + center dot — ZERO '+' cross lines, ZERO text).
 */
@Composable
private fun ChalkFireCircleButton(
    locked: Boolean,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (locked) Color(0xFFFF4F5C) else Color(0xFFEBEBEB)
    Box(
        modifier = modifier
            .size(66.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val r = size.minDimension * 0.45f
            drawCircle(color = if (locked) Color(0x99350910) else Color(0x8809090D), radius = r, center = c)
            drawCircle(color = accent, radius = r, center = c, style = Stroke(width = 2.4f))
            drawCircle(color = accent.copy(alpha = 0.85f), radius = r * 0.52f, center = c, style = Stroke(width = 2.0f))
            drawCircle(color = accent, radius = r * 0.18f, center = c)
        }
    }
}

/**
 * Icon-only chalk Forest Knife Slash circle button for Part 2: The Dark Forest (diagonal steel dagger blade).
 */
@Composable
private fun ChalkKnifeSlashButton(
    locked: Boolean,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (locked) Color(0xFF6AFFA0) else Color(0xFFEBEBEB)
    Box(
        modifier = modifier
            .size(72.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val r = size.minDimension * 0.45f
            drawCircle(color = if (locked) Color(0xA60A2B18) else Color(0x8809090D), radius = r, center = c)
            drawCircle(color = accent, radius = r, center = c, style = Stroke(width = 2.4f))

            // Diagonal slash blade silhouette (strictly diagonal, zero cross)
            val bladePath = Path().apply {
                moveTo(size.width * 0.72f, size.height * 0.24f)
                lineTo(size.width * 0.40f, size.height * 0.56f)
                lineTo(size.width * 0.48f, size.height * 0.64f)
                lineTo(size.width * 0.74f, size.height * 0.34f)
                close()
            }
            drawPath(path = bladePath, color = accent.copy(alpha = 0.92f))
            // Handle grip along same diagonal
            drawLine(
                color = Color(0xFFC8A064),
                start = Offset(size.width * 0.42f, size.height * 0.60f),
                end = Offset(size.width * 0.26f, size.height * 0.76f),
                strokeWidth = 6.5f,
                cap = StrokeCap.Round
            )
            // Crescent slash arc
            drawArc(
                color = accent.copy(alpha = 0.65f),
                startAngle = -65f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(size.width * 0.18f, size.height * 0.18f),
                size = Size(size.width * 0.64f, size.height * 0.64f),
                style = Stroke(width = 2.0f, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Icon-only chalk Reload circle with 2 tiny dart pips (ZERO text).
 */
@Composable
private fun ChalkReloadCircleButton(
    loadedDarts: Int,
    hasReserve: Boolean,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (loadedDarts < 2 && hasReserve) Color(0xFFEFF8F0) else Color(0x99CFCFCF)
    Box(
        modifier = modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(Color(0x8009090D))
            .border(1.8.dp, accent, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = contentDesc,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0 until 2) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (i < loadedDarts) Color(0xFFF5F5F5) else Color(0x44FFFFFF))
                    )
                }
            }
        }
    }
}

/**
 * Zero-latency raw-pointer Virtual Thumbstick styled with the exact monochrome chalk/pencil-hatched aesthetic
 * from the reference screenshots (hatched outer ring + clean dark gap + hatched circular thumb puck).
 */
@Composable
private fun ChalkVirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isPressed by remember { mutableStateOf(false) }
    val latestOnMove by rememberUpdatedState(onMove)

    DisposableEffect(Unit) {
        onDispose {
            latestOnMove(0f, 0f)
        }
    }

    val sizePx = with(LocalDensity.current) { 164.dp.roundToPx() }
    val ringBitmap = rememberCachedChalkBitmap("chalk_joy_ring", widthPx = sizePx, heightPx = sizePx) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val outerR = size.minDimension * 0.46f
        val innerRingR = outerR * 0.85f

        drawCircle(color = Color(0x52060609), radius = outerR, center = center)
        val ringPath = Path().apply {
            addOval(Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR))
            addOval(Rect(center.x - innerRingR, center.y - innerRingR, center.x + innerRingR, center.y + innerRingR))
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
        }
        clipPath(ringPath) {
            drawChalkHatch(
                bounds = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR),
                color = Color(0xFFE6E6E6),
                spacing = 4.8f,
                strokeWidth = 1.75f,
                angleRad = -0.74f,
                crossShade = true
            )
        }
        drawCircle(color = Color(0xFFF0F0F0), radius = outerR, center = center, style = Stroke(width = 2.0f))
        drawCircle(color = Color(0xFFDCDCDC), radius = innerRingR, center = center, style = Stroke(width = 1.4f))
    }

    val knobBitmapSizePx = (sizePx * 0.50f).toInt().coerceAtLeast(8)
    val knobBitmap = rememberCachedChalkBitmap("chalk_joy_knob", widthPx = knobBitmapSizePx, heightPx = knobBitmapSizePx) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val knobR = size.minDimension * 0.46f
        val knobRect = Rect(center.x - knobR, center.y - knobR, center.x + knobR, center.y + knobR)
        val knobPath = Path().apply { addOval(knobRect) }

        drawCircle(color = Color(0x8A121216), radius = knobR, center = center)
        clipPath(knobPath) {
            drawChalkHatch(
                bounds = knobRect,
                color = Color(0xFFDFDFDF),
                spacing = 4.6f,
                strokeWidth = 1.55f,
                angleRad = -0.68f,
                crossShade = true
            )
        }
        drawCircle(color = Color(0xFFF2F2F2), radius = knobR, center = center, style = Stroke(width = 1.8f))
    }

    Box(
        modifier = modifier
            .size(164.dp)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val pointerId = down.id
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val maxRadius = minOf(size.width, size.height) * 0.34f
                    val deadzone = 0.08f

                    fun updateFromPosition(pos: Offset) {
                        val raw = pos - center
                        val dist = hypot(raw.x, raw.y)
                        val clamped = if (dist > maxRadius && dist > 0.001f) {
                            raw * (maxRadius / dist)
                        } else {
                            raw
                        }
                        knobOffset = clamped
                        val normDist = (dist / maxRadius).coerceIn(0f, 1f)
                        if (normDist <= deadzone || dist < 0.001f) {
                            latestOnMove(0f, 0f)
                        } else {
                            val scaled = ((normDist - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
                            val dirX = raw.x / dist
                            val dirY = raw.y / dist
                            latestOnMove(dirX * scaled, -dirY * scaled)
                        }
                    }

                    isPressed = true
                    updateFromPosition(down.position)

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            updateFromPosition(change.position)
                        }
                    } finally {
                        isPressed = false
                        knobOffset = Offset.Zero
                        latestOnMove(0f, 0f)
                    }
                }
            }
    ) {
        // Only 2 cached GPU texture blits per touch frame (zero Path allocation or clipPath hatching!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val alpha = if (isPressed) 0.96f else 0.80f
            drawImage(ringBitmap, alpha = alpha)
            val knobLeft = (size.width - knobBitmap.width) * 0.5f + knobOffset.x
            val knobTop = (size.height - knobBitmap.height) * 0.5f + knobOffset.y
            drawImage(knobBitmap, topLeft = Offset(knobLeft, knobTop), alpha = alpha)
        }
    }
}

/**
 * Monochrome chalk-sketched Drop/Throw button matching the sketched horror HUD controls.
 */
@Composable
private fun ChalkDropButton(
    label: String,
    isRtl: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val wPx = with(density) { 112.dp.roundToPx() }
    val hPx = with(density) { 50.dp.roundToPx() }
    val cachedBitmap = rememberCachedChalkBitmap("chalk_drop", widthPx = wPx, heightPx = hPx) {
        val inset = 3.5f
        val rect = Rect(inset, inset, size.width - inset, size.height - inset)
        val corner = CornerRadius(12.dp.toPx())
        val framePath = Path().apply {
            addRoundRect(RoundRect(rect, corner))
        }
        drawRoundRect(color = Color(0x9008080C), topLeft = rect.topLeft, size = rect.size, cornerRadius = corner)
        clipPath(framePath) {
            drawChalkHatch(
                bounds = rect,
                color = Color(0x4ADCDCDC),
                spacing = 5.2f,
                strokeWidth = 1.25f,
                angleRad = -0.70f,
                crossShade = false
            )
        }
        drawPath(path = framePath, color = Color(0xF0EDEDED), style = Stroke(width = 2.4f, join = StrokeJoin.Round))
        drawRoundRect(
            color = Color(0x78FFFFFF),
            topLeft = Offset(inset + 2.6f, inset + 2.6f),
            size = Size(rect.width - 5.2f, rect.height - 5.2f),
            cornerRadius = CornerRadius((12.dp.toPx() - 2.4f).coerceAtLeast(4f)),
            style = Stroke(width = 1.15f)
        )
    }

    Box(
        modifier = modifier
            .size(width = 112.dp, height = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(cachedBitmap)
        }
        CompositionLocalProvider(LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            Text(
                text = label,
                color = Color(0xFFF3F3F3),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                letterSpacing = if (isRtl) 0.sp else 0.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

