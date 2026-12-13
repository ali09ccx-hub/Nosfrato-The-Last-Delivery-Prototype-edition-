package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.South
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.i18n.GameStrings
import com.example.game.i18n.GameWorldLocalization
import com.example.game.model.FloorLevel
import com.example.game.model.ItemId
import com.example.game.state.GameUiState
import com.example.ui.theme.ArabicBodyFont
import kotlin.math.hypot

/**
 * Clean, responsive PS1 Horror HUD for NOSFERATO: LAST DELIVERY — ALPHA 1.
 * Strict LayoutDirection.Ltr guarantees fixed ergonomic control placement regardless of Arabic text:
 * - Bottom-left: Virtual Joystick
 * - Top-center: 5-Slot Item Hotbar
 * - Top-right: Pause & Bag + Sprint + Large Crouch button right underneath
 * - Bottom-center: Throw / Drop Item button
 * - Bottom-right: Slightly raised Flashlight button + Contextual Aim Interact button (ONLY when aiming!)
 * - Center-bottom urgent alert: Quick-Shove Resist button when grabbed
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
    modifier: Modifier = Modifier
) {
    val lang = state.settings.language
    val ui = GameStrings.of(lang)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // --- CENTER CROSSHAIR DOT / TRANQUILIZER TARGET RETICLE ---
            val holdingGun = state.activeHeldItem == ItemId.WOODEN_TRANQ_GUN && !state.player.isHiding
            val hasTarget = state.aimTarget != null && !state.player.isHiding
            val enemyLocked = holdingGun && state.aimEnemyInRange
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(
                            when {
                                enemyLocked -> 16.dp
                                holdingGun -> 12.dp
                                hasTarget -> 10.dp
                                else -> 6.dp
                            }
                        )
                        .clip(CircleShape)
                        .background(
                            when {
                                enemyLocked -> Color(0xFFFF3846)
                                holdingGun -> Color(0xCC48F596)
                                hasTarget -> Color(0xFFFFD56B)
                                else -> Color.White.copy(alpha = 0.72f)
                            }
                        )
                        .border(
                            width = if (enemyLocked) 2.dp else 1.dp,
                            color = if (enemyLocked) Color(0xFFFFE082) else Color.Black.copy(alpha = 0.7f),
                            shape = CircleShape
                        )
                )
                if (enemyLocked && state.aimEnemyNameAr.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.aimEnemyNameAr,
                        color = Color(0xFFFFB4B8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(Color(0xB016070B), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // --- TOP-LEFT: FLOOR, ROOM & COMPACT STEALTH METERS ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(Color(0xAA0C0D14), RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0x44C8B488), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val floorLabel = GameWorldLocalization.floorName(lang, FloorLevel.fromIndex(state.player.floor))
                Text(
                    text = floorLabel,
                    color = Color(0xFFE6C88B),
                    fontFamily = ArabicBodyFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = state.currentRoomAr,
                    color = Color(0xFFECEAE6),
                    fontFamily = ArabicBodyFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MiniHudBar(label = ui.stamina, value = state.player.stamina / 100f, color = Color(0xFF63D496))
                    if (state.player.hasFlashlight) {
                        MiniHudBar(label = ui.light, value = state.player.batteryLevel / 100f, color = Color(0xFFFFCA58))
                    }
                    MiniHudBar(
                        label = if (state.player.isCrouching) ui.silent else ui.sound,
                        value = if (state.player.isCrouching) 0.04f else state.player.noiseLevel.coerceIn(0.05f, 1f),
                        color = if (state.player.isCrouching) Color(0xFF53B8E8)
                        else if (state.player.noiseLevel > 0.6f) Color(0xFFFF4F4F)
                        else Color(0xFFD99E4E)
                    )
                }
            }

            // --- TOP-CENTER: 5-SLOT INVENTORY HOTBAR ---
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (slot in 0 until 5) {
                    val item = state.inventory.getOrNull(slot)
                    val selected = slot == state.selectedSlot && item != null
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("hotbar_slot_$slot")
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Color(0xCC2C2318) else Color(0x990D0E16))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Color(0xFFFFC960) else Color(0x44FFFFFF),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectSlot(slot) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (item != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(2.dp)
                            ) {
                                Icon(
                                    imageVector = itemIconFor(item),
                                    contentDescription = GameWorldLocalization.itemName(lang, item),
                                    tint = itemColorFor(item),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = GameWorldLocalization.itemShortLabel(lang, item),
                                    color = Color(0xFFF3EFE8),
                                    fontFamily = ArabicBodyFont,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        } else {
                            Text(
                                text = "${slot + 1}",
                                color = Color.White.copy(alpha = 0.24f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // --- TOP-RIGHT: PAUSE + BAG, THEN SPRINT + LARGE CROUCH RIGHT UNDERNEATH ---
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudCircleButton(
                        icon = Icons.Filled.Backpack,
                        contentDesc = ui.bag,
                        active = false,
                        sizeDp = 48,
                        testTag = "bag_button",
                        onClick = onOpenInventory
                    )
                    HudCircleButton(
                        icon = Icons.Filled.Pause,
                        contentDesc = ui.pause,
                        active = false,
                        sizeDp = 48,
                        testTag = "pause_button",
                        onClick = onPause
                    )
                }

                // Sprint (hold) + Large Crouch button directly under Bag/Pause
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Hold-to-sprint button
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("sprint_button")
                            .clip(CircleShape)
                            .background(if (state.player.isSprinting) Color(0xCC2E6F4E) else Color(0xAA12141E))
                            .border(
                                1.5.dp,
                                if (state.player.isSprinting) Color(0xFF7CF0B4) else Color(0x55FFFFFF),
                                CircleShape
                            )
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        onSprintChanged(true)
                                        tryAwaitRelease()
                                        onSprintChanged(false)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsRun,
                                contentDescription = ui.sprint,
                                tint = if (state.player.isSprinting) Color(0xFFAAFFD0) else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(ui.sprint, color = Color.White, fontFamily = ArabicBodyFont, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    // Larger Crouch toggle button (crucial for stealth & Blind Mine Giant!)
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("crouch_button")
                            .clip(CircleShape)
                            .background(if (state.player.isCrouching) Color(0xCC215175) else Color(0xAA12141E))
                            .border(
                                2.dp,
                                if (state.player.isCrouching) Color(0xFF77D4FF) else Color(0x66FFFFFF),
                                CircleShape
                            )
                            .clickable(onClick = onToggleCrouch),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.South,
                                contentDescription = ui.crouch,
                                tint = if (state.player.isCrouching) Color(0xFFA2E2FF) else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = if (state.player.isCrouching) ui.silent else ui.crouch,
                                color = Color.White,
                                fontFamily = ArabicBodyFont,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // --- TOAST FEEDBACK MESSAGE (only brief contextual feedback) ---
            if (state.toastMessageAr.isNotEmpty()) {
                Surface(
                    color = Color(0xCC120E14),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 60.dp)
                        .border(1.dp, Color(0x66E6C485), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = state.toastMessageAr,
                        color = Color(0xFFF6E9CE),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            // --- URGENT QUICK-SHOVE RESIST BUTTON WHEN GRABBED ---
            if (state.activeShoveEnemyId != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 115.dp)
                        .testTag("quick_shove_button")
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE6A81622))
                        .border(2.5.dp, Color(0xFFFFD166), RoundedCornerShape(16.dp))
                        .clickable(onClick = onQuickShove)
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FrontHand,
                            contentDescription = ui.pushPrefix,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "${ui.pushPrefix} ${state.activeShoveEnemyNameAr} ${ui.pushSuffix}",
                            color = Color.White,
                            fontFamily = ArabicBodyFont,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // --- BOTTOM-LEFT: VIRTUAL JOYSTICK ---
            if (!state.player.isHiding) {
                VirtualJoystick(
                    onMove = onJoystick,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp, bottom = 10.dp)
                )
            }

            // --- BOTTOM-CENTER: THROW / DROP ITEM BUTTON ---
            val heldItem = state.activeHeldItem
            if (heldItem != null && !state.player.isHiding) {
                Surface(
                    color = Color(0xBB1A151C),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                        .testTag("throw_item_button")
                        .border(1.2.dp, Color(0x88E5B567), RoundedCornerShape(12.dp))
                        .clickable(onClick = onThrowItem)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VolumeUp,
                            contentDescription = ui.throwPrefix,
                            tint = Color(0xFFFFD37C),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${ui.throwPrefix} ${GameWorldLocalization.itemShortLabel(lang, heldItem)}",
                            color = Color(0xFFF6EFE6),
                            fontFamily = ArabicBodyFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // --- BOTTOM-RIGHT: WEAPON FIRE/RELOAD + CONTEXTUAL AIM INTERACT + FLASHLIGHT ---
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 26.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Wooden Tranquilizer Gun Controls (ONLY visible when holding the gun!)
                if (holdingGun) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Compact ammo indicator + Reload button
                        Surface(
                            color = Color(0xCC161822),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .testTag("reload_gun_button")
                                .border(
                                    1.2.dp,
                                    if (state.player.gunLoadedDarts < 2 && state.player.reserveWoodenDarts > 0) Color(0xFF63F0A6)
                                    else Color(0x55FFFFFF),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable(onClick = onReloadGun)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = ui.reload,
                                    tint = Color(0xFF72F5B2),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${state.player.gunLoadedDarts}/2 | +${state.player.reserveWoodenDarts}",
                                    color = Color.White,
                                    fontFamily = ArabicBodyFont,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Primary Fire Button (glows vivid crimson when crosshair locks onto enemy in range!)
                        Surface(
                            color = if (enemyLocked) Color(0xEBAA1928) else Color(0xD82E2024),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .testTag("fire_gun_button")
                                .border(
                                    2.dp,
                                    if (enemyLocked) Color(0xFFFFD86E) else Color(0xAAFF7D7D),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable(onClick = onFireGun)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GpsFixed,
                                    contentDescription = ui.fire,
                                    tint = if (enemyLocked) Color(0xFFFFEC9E) else Color(0xFFFFA8AE),
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = ui.fire,
                                    color = Color.White,
                                    fontFamily = ArabicBodyFont,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                // Contextual Interact Button — ONLY visible when center aim dot hits an interactable object!
                val aim = state.aimTarget
                if (aim != null) {
                    Surface(
                        color = Color(0xDC2A1F14),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .testTag("interact_button")
                            .border(2.dp, Color(0xFFFFCF6E), RoundedCornerShape(14.dp))
                            .clickable(onClick = onInteract)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TouchApp,
                                contentDescription = aim.labelAr,
                                tint = Color(0xFFFFDF8A),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = aim.labelAr,
                                color = Color.White,
                                fontFamily = ArabicBodyFont,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Flashlight toggle button (slightly raised bottom-right)
                HudCircleButton(
                    icon = if (state.player.flashlightOn && state.player.hasFlashlight) {
                        Icons.Filled.FlashlightOn
                    } else {
                        Icons.Filled.FlashlightOff
                    },
                    contentDesc = ui.flashlight,
                    active = state.player.flashlightOn && state.player.hasFlashlight,
                    sizeDp = 58,
                    testTag = "flashlight_button",
                    onClick = onToggleFlashlight
                )
            }
        }
    }
}

@Composable
private fun MiniHudBar(label: String, value: Float, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = Color.White.copy(alpha = 0.72f), fontSize = 9.sp)
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .height(5.dp)
                    .background(color)
            )
        }
    }
}

@Composable
private fun HudCircleButton(
    icon: ImageVector,
    contentDesc: String,
    active: Boolean,
    sizeDp: Int,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .testTag(testTag)
            .clip(CircleShape)
            .background(if (active) Color(0xCC6E541F) else Color(0xAA12141E))
            .border(
                width = if (active) 2.dp else 1.2.dp,
                color = if (active) Color(0xFFFFDA78) else Color(0x55FFFFFF),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = if (active) Color(0xFFFFF0B8) else Color.White,
            modifier = Modifier.size((sizeDp * 0.45f).dp)
        )
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadiusPx = 110f

    Box(
        modifier = modifier
            .size(134.dp)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start ->
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val delta = start - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadiusPx) delta * (maxRadiusPx / dist) else delta
                        knobOffset = clamped
                        onMove(clamped.x / maxRadiusPx, -clamped.y / maxRadiusPx)
                    },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val next = knobOffset + dragAmount
                        val dist = hypot(next.x, next.y)
                        val clamped = if (dist > maxRadiusPx) next * (maxRadiusPx / dist) else next
                        knobOffset = clamped
                        onMove(clamped.x / maxRadiusPx, -clamped.y / maxRadiusPx)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val outerR = size.minDimension * 0.46f
            drawCircle(color = Color(0x550C0D15), radius = outerR, center = center)
            drawCircle(
                color = Color(0x77D7BE92),
                radius = outerR,
                center = center,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = Color(0xCCE0C89B),
                radius = outerR * 0.38f,
                center = center + knobOffset * 0.46f
            )
        }
    }
}

private fun itemIconFor(item: ItemId): ImageVector = when (item) {
    ItemId.FLASHLIGHT -> Icons.Filled.FlashlightOn
    ItemId.BATTERY -> Icons.Filled.BatteryChargingFull
    ItemId.WOODEN_TRANQ_GUN, ItemId.WOODEN_DART -> Icons.Filled.GpsFixed
    ItemId.PLIERS, ItemId.MECHANICAL_HANDLE, ItemId.MINECART_HANDLE -> Icons.Filled.Build
    ItemId.BLAST_CHARGE, ItemId.DETONATOR_TRIGGER -> Icons.Filled.Warning
    else -> Icons.Filled.Key
}

private fun itemColorFor(item: ItemId): Color = when (item) {
    ItemId.DEFENSE_KEY -> Color(0xFFFF4D5A)
    ItemId.WOODEN_TRANQ_GUN, ItemId.WOODEN_DART -> Color(0xFF6EF5A8)
    ItemId.MOUNTAIN_GATE_KEY, ItemId.SAFE_KEY -> Color(0xFFFFD866)
    ItemId.MINE_CONTROL_KEY, ItemId.BATTERY, ItemId.DETONATOR_TRIGGER -> Color(0xFF63E6FF)
    ItemId.BLAST_CHARGE, ItemId.PLIERS -> Color(0xFFFF6E63)
    ItemId.MINE_KEY, ItemId.RUSTY_KEY -> Color(0xFFE09F6B)
    else -> Color(0xFFF3E2B8)
}
