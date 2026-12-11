package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.South
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.InteractionTargetKind
import com.example.game.model.ItemId
import com.example.game.state.GameUiState
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AshFog
import com.example.ui.theme.BloodPulse
import com.example.ui.theme.CryptSlate
import com.example.ui.theme.DriedCrimson
import com.example.ui.theme.ManorStone
import com.example.ui.theme.OxidizedCopper
import com.example.ui.theme.PaleBone
import com.example.ui.theme.SicklyAmber
import com.example.ui.theme.SpectralCyan
import com.example.ui.theme.TarnishedSilver
import kotlin.math.hypot

@Composable
fun GameHud(
    state: GameUiState,
    onMoveInput: (Float, Float) -> Unit,
    onInteract: () -> Unit,
    onToggleSprint: () -> Unit,
    onToggleCrouch: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onTossDecoy: () -> Unit,
    onThrowHeldTool: () -> Unit = {},
    onCycleHeldItem: () -> Unit = {},
    onOpenInventory: () -> Unit,
    onPause: () -> Unit,
    onDismissNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val heldItem = state.selectedItem ?: state.inventory.lastOrNull { it != ItemId.FLASHLIGHT && !it.isConsumableBattery }

    // Lock HUD control layout to LTR so Joystick is ALWAYS on the LEFT and Action Buttons are ALWAYS on the RIGHT,
    // regardless of whether the device system language is Arabic (RTL) or English (LTR).
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            val compactHeight = maxHeight < 390.dp
            val joystickSize = if (compactHeight) 118.dp else 138.dp
            val primaryBtnSize = if (compactHeight) 64.dp else 72.dp
            val secondaryBtnSize = if (compactHeight) 50.dp else 56.dp

            // Top Bar: Day + Room + Objectives (Left) | Held Item + Resistance + Battery + Inventory + Pause (Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 330.dp)
                            .background(CryptSlate.copy(alpha = 0.80f), RoundedCornerShape(8.dp))
                            .border(1.dp, AshFog, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "اليوم ${state.currentDay}/${state.maxDays}",
                                style = MaterialTheme.typography.labelMedium,
                                color = BloodPulse,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("hud_day_counter")
                            )
                            Text(
                                text = state.difficulty.titleAr,
                                style = MaterialTheme.typography.labelMedium,
                                fontSize = 10.sp,
                                color = SpectralCyan
                            )
                            Text(
                                text = state.player.currentRoomAr,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PaleBone,
                                maxLines = 1
                            )
                        }
                        if (state.showObjectiveHint) {
                            val objText = if (!state.puzzle.cellUnlocked) {
                                "التقط مفتاح الزنزانة وافتح الباب للبدء"
                            } else {
                                "البوابة (${state.puzzle.backGateStepsCount}/7) • القطار (${state.puzzle.trainStepsCount}/6)"
                            }
                            Text(
                                text = objText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 11.sp,
                                color = SicklyAmber,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (heldItem != null) {
                        Surface(
                            color = CryptSlate.copy(alpha = 0.82f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .border(1.dp, SicklyAmber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                .clickable(onClick = onCycleHeldItem)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Handyman,
                                    contentDescription = "تبديل الأداة المحمولة",
                                    tint = SicklyAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = heldItem.titleAr,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontSize = 10.sp,
                                    color = PaleBone,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Resistance / Stamina & Flashlight Battery Status Pill
                    Surface(
                        color = CryptSlate.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, AshFog, RoundedCornerShape(8.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                val canShove = state.player.stamina >= 40f
                                Text(
                                    text = if (canShove) "مقاومة (جاهز للدفع)" else "مقاومة ضعيفة",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontSize = 9.sp,
                                    color = if (canShove) OxidizedCopper else BloodPulse
                                )
                                Box(
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(AbyssBlack)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth((state.player.stamina / 100f).coerceIn(0f, 1f))
                                            .background(if (!canShove) BloodPulse else OxidizedCopper)
                                    )
                                }
                            }

                            if (state.player.hasFlashlight) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.BatteryChargingFull,
                                        contentDescription = "شحن المصباح",
                                        tint = if (state.player.batteryLevel < 20f) BloodPulse else SpectralCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${state.player.batteryLevel.toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PaleBone
                                    )
                                }
                            }
                        }
                    }

                    HudSquareIconButton(
                        icon = Icons.Default.Backpack,
                        label = "الحقيبة",
                        badge = if (state.inventory.isNotEmpty()) "${state.inventory.size}" else null,
                        contentDesc = "الحقيبة",
                        testTag = "inventory_button",
                        onClick = onOpenInventory
                    )
                    HudSquareIconButton(
                        icon = Icons.Default.Pause,
                        label = "إيقاف",
                        badge = null,
                        contentDesc = "إيقاف مؤقت",
                        testTag = "pause_button",
                        onClick = onPause
                    )
                }
            }

            // Center Reticle & Contextual Touch Prompt
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val hasTarget = state.prompt.targetKind != InteractionTargetKind.NONE
                Box(
                    modifier = Modifier
                        .size(if (hasTarget) 11.dp else 6.dp)
                        .background(
                            if (hasTarget) SicklyAmber else PaleBone.copy(alpha = 0.72f),
                            CircleShape
                        )
                )
                if (hasTarget) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .widthIn(max = 330.dp)
                            .background(AbyssBlack.copy(alpha = 0.86f), RoundedCornerShape(8.dp))
                            .border(1.2.dp, SicklyAmber.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                            .clickable { onInteract() }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("interaction_prompt")
                    ) {
                        Text(
                            text = state.prompt.labelAr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PaleBone,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Guard Note Modal when reading note
            if (state.activeNoteTextAr.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 460.dp)
                        .background(ManorStone.copy(alpha = 0.96f), RoundedCornerShape(12.dp))
                        .border(1.5.dp, SicklyAmber, RoundedCornerShape(12.dp))
                        .padding(18.dp)
                        .testTag("note_overlay")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "مذكرة الحارس المفقودة",
                            style = MaterialTheme.typography.titleMedium,
                            color = SicklyAmber
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = state.activeNoteTextAr,
                            style = MaterialTheme.typography.bodyLarge,
                            color = PaleBone,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onDismissNote,
                            colors = ButtonDefaults.buttonColors(containerColor = DriedCrimson),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إغلاق المذكرة", color = PaleBone)
                        }
                    }
                }
            }

            // Toast Feedback Banner
            if (state.toastMessageAr.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
                        .widthIn(max = 380.dp)
                        .background(DriedCrimson.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
                        .border(1.dp, PaleBone.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("hud_toast")
                ) {
                    Text(
                        text = state.toastMessageAr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PaleBone,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (state.player.batDisruptionTimer > 0f) {
                Text(
                    text = "خفافيش! الرؤية والحركة مشوشة",
                    style = MaterialTheme.typography.labelMedium,
                    color = BloodPulse,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 92.dp)
                        .background(AbyssBlack.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            // Bottom Left (FIXED LEFT): Virtual Analog Joystick + Noise Badge
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .background(CryptSlate.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Waves,
                        contentDescription = "مستوى الصوت",
                        tint = if (state.player.noiseLevel > 0.6f) BloodPulse else TarnishedSilver,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = when {
                            state.player.isHiding -> "مختبئ"
                            state.player.noiseLevel > 0.6f -> "ضجيج عالٍ!"
                            state.player.isCrouching -> "انحناء صامت"
                            state.player.isSprinting -> "ركض (بلا صوت)"
                            else -> "مشي آمن"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 10.sp,
                        color = if (state.player.noiseLevel > 0.6f) BloodPulse else PaleBone
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                VirtualJoystick(
                    size = joystickSize,
                    onMove = onMoveInput,
                    modifier = Modifier.testTag("virtual_joystick")
                )
            }

            // Bottom Right (FIXED RIGHT): Ergonomic Landscape Touch Action Cluster
            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionControlButton(
                            icon = Icons.Default.FlashlightOn,
                            label = if (state.player.flashlightOn) "مضاء" else "مصباح",
                            active = state.player.flashlightOn,
                            size = secondaryBtnSize,
                            testTag = "flashlight_button",
                            onClick = onToggleFlashlight
                        )
                        ActionControlButton(
                            icon = Icons.Default.Waves,
                            label = if (state.player.decoyCooldown > 0f) "${state.player.decoyCooldown.toInt() + 1}ث" else "رمي حجر",
                            active = state.player.decoyCooldown <= 0f,
                            size = secondaryBtnSize,
                            testTag = "distract_button",
                            onClick = onTossDecoy
                        )
                        ActionControlButton(
                            icon = Icons.Default.NorthEast,
                            label = "رمي أداة",
                            active = state.inventory.isNotEmpty(),
                            highlightColor = SicklyAmber.copy(alpha = 0.78f),
                            size = secondaryBtnSize,
                            testTag = "throw_tool_button",
                            onClick = onThrowHeldTool
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionControlButton(
                            icon = Icons.Default.South,
                            label = "انحناء",
                            active = state.player.isCrouching,
                            size = secondaryBtnSize,
                            testTag = "crouch_button",
                            onClick = onToggleCrouch
                        )
                        ActionControlButton(
                            icon = Icons.AutoMirrored.Filled.DirectionsRun,
                            label = "جري",
                            active = state.player.isSprinting,
                            size = secondaryBtnSize,
                            testTag = "sprint_button",
                            onClick = onToggleSprint
                        )
                    }
                }

                // Large Primary Thumb Interact Button
                ActionControlButton(
                    icon = Icons.Default.TouchApp,
                    label = "تفاعل",
                    active = state.prompt.targetKind != InteractionTargetKind.NONE,
                    highlightColor = SicklyAmber,
                    size = primaryBtnSize,
                    isRound = true,
                    testTag = "interact_button",
                    onClick = onInteract
                )
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    size: Dp,
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val latestOnMove by rememberUpdatedState(onMove)

    Box(
        modifier = modifier
            .size(size + 16.dp)
            .pointerInput(Unit) {
                val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
                val maxRadius = (this.size.width * 0.34f).coerceAtLeast(1f)
                val deadzone = maxRadius * 0.12f

                fun updateFromPosition(pos: Offset) {
                    val dx = pos.x - center.x
                    val dy = pos.y - center.y
                    val dist = hypot(dx, dy)
                    val clamped = if (dist > maxRadius) {
                        Offset(dx / dist * maxRadius, dy / dist * maxRadius)
                    } else {
                        Offset(dx, dy)
                    }
                    knobOffset = clamped

                    if (dist <= deadzone) {
                        latestOnMove(0f, 0f)
                    } else {
                        val mag = ((dist - deadzone) / (maxRadius - deadzone)).coerceIn(0f, 1f)
                        val outX = (dx / dist) * mag
                        val outY = (-dy / dist) * mag
                        latestOnMove(outX.coerceIn(-1f, 1f), outY.coerceIn(-1f, 1f))
                    }
                }

                awaitPointerEventScope {
                    var activePointerId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val cur = activePointerId?.let { id -> event.changes.firstOrNull { it.id == id } }
                        if (cur != null) {
                            if (cur.pressed) {
                                cur.consume()
                                updateFromPosition(cur.position)
                            } else {
                                cur.consume()
                                activePointerId = null
                                knobOffset = Offset.Zero
                                latestOnMove(0f, 0f)
                            }
                        } else {
                            val down = event.changes.firstOrNull {
                                it.pressed && (it.changedToDownIgnoreConsumed() || !it.isConsumed)
                            }
                            if (down != null) {
                                down.consume()
                                activePointerId = down.id
                                updateFromPosition(down.position)
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val outerR = this.size.width * 0.46f
            drawCircle(
                color = CryptSlate.copy(alpha = 0.64f),
                radius = outerR,
                center = center
            )
            drawCircle(
                color = AshFog.copy(alpha = 0.95f),
                radius = outerR,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
            )
            // Subtle directional notches (Up / Down / Left / Right)
            val notchR = outerR * 0.78f
            val notchColor = TarnishedSilver.copy(alpha = 0.55f)
            drawCircle(color = notchColor, radius = 3.5f, center = Offset(center.x, center.y - notchR))
            drawCircle(color = notchColor, radius = 3.5f, center = Offset(center.x, center.y + notchR))
            drawCircle(color = notchColor, radius = 3.5f, center = Offset(center.x - notchR, center.y))
            drawCircle(color = notchColor, radius = 3.5f, center = Offset(center.x + notchR, center.y))

            drawCircle(
                color = PaleBone.copy(alpha = 0.84f),
                radius = outerR * 0.38f,
                center = center + knobOffset
            )
        }
    }
}

@Composable
private fun ActionControlButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    size: Dp,
    testTag: String,
    isRound: Boolean = false,
    highlightColor: Color = DriedCrimson,
    onClick: () -> Unit
) {
    val bg = if (active) highlightColor.copy(alpha = 0.88f) else CryptSlate.copy(alpha = 0.78f)
    val border = if (active) PaleBone.copy(alpha = 0.9f) else AshFog
    val shape = if (isRound) CircleShape else RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .border(1.5.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = PaleBone,
            modifier = Modifier.size(if (isRound) 24.dp else 20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = if (isRound) 11.sp else 10.sp,
            fontWeight = FontWeight.Bold,
            color = PaleBone,
            maxLines = 1
        )
    }
}

@Composable
private fun HudSquareIconButton(
    icon: ImageVector,
    label: String,
    badge: String?,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CryptSlate.copy(alpha = 0.82f))
            .border(1.dp, AshFog, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = PaleBone,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = badge ?: label,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 8.sp,
            color = if (badge != null) SicklyAmber else TarnishedSilver,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
        )
    }
}
