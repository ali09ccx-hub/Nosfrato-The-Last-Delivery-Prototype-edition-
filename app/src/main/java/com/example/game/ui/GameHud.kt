package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.South
import androidx.compose.material.icons.filled.TouchApp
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
import androidx.compose.ui.draw.scale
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.InteractionTargetKind
import com.example.game.model.ItemId
import com.example.game.model.MAX_INVENTORY_SIZE
import com.example.game.model.ShovePromptState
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
    onThrowHeldTool: () -> Unit = {},
    onSelectHotbarItem: (ItemId) -> Unit = {},
    onQuickShove: () -> Unit = {},
    onOpenInventory: () -> Unit,
    onPause: () -> Unit,
    onDismissNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeHeldItem = state.selectedItem
        ?: state.inventory.lastOrNull { it != ItemId.FLASHLIGHT && !it.isConsumableBattery }
    val hasInteractTarget = state.prompt.targetKind != InteractionTargetKind.NONE
    val isShoveActive = state.shovePrompt != null

    // Lock HUD control layout to LTR so Joystick is ALWAYS on the LEFT and Right controls are ALWAYS on the RIGHT,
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
            val interactBtnSize = if (compactHeight) 66.dp else 74.dp
            val rightBtnSize = if (compactHeight) 50.dp else 56.dp
            val crouchBtnSize = if (compactHeight) 64.dp else 70.dp
            val slotSize = if (compactHeight) 48.dp else 52.dp

            // TOP-LEFT: Minimal Day Counter Pill only (clean screen — no objective or cell hints)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(CryptSlate.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                    .border(1.dp, AshFog.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "اليوم ${state.currentDay}/${state.maxDays}",
                    style = MaterialTheme.typography.labelMedium,
                    color = BloodPulse,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("hud_day_counter")
                )
            }

            // TOP-CENTER: 5-Slot Visual Inventory Hotbar showing carried tools directly on screen
            InventoryHotbar(
                inventory = state.inventory,
                selectedItem = activeHeldItem,
                slotSize = slotSize,
                onSelectItem = onSelectHotbarItem,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .testTag("inventory_hotbar")
            )

            // TOP-RIGHT: Minimal Battery + Bag + Pause, with Sprint & larger Crouch cleanly tucked right underneath the Bag!
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.player.hasFlashlight) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .background(CryptSlate.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                                .border(1.dp, AshFog.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp)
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
                                fontSize = 11.sp,
                                color = PaleBone
                            )
                        }
                    }

                    MinimalIconButton(
                        icon = Icons.Default.Backpack,
                        contentDesc = "الحقيبة",
                        testTag = "inventory_button",
                        onClick = onOpenInventory
                    )
                    MinimalIconButton(
                        icon = Icons.Default.Pause,
                        contentDesc = "إيقاف مؤقت",
                        testTag = "pause_button",
                        onClick = onPause
                    )
                }

                // Directly underneath the Bag: Sprint + noticeably larger Crouch button
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    ActionControlButton(
                        icon = Icons.AutoMirrored.Filled.DirectionsRun,
                        label = "جري",
                        active = state.player.isSprinting,
                        highlightColor = DriedCrimson,
                        size = rightBtnSize,
                        progressBar = (state.player.stamina / 100f).coerceIn(0f, 1f),
                        progressBarColor = if (state.player.stamina < 25f) BloodPulse else OxidizedCopper,
                        testTag = "sprint_button",
                        onClick = onToggleSprint
                    )
                    ActionControlButton(
                        icon = Icons.Default.South,
                        label = "انحناء",
                        active = state.player.isCrouching,
                        highlightColor = OxidizedCopper,
                        size = crouchBtnSize,
                        testTag = "crouch_button",
                        onClick = onToggleCrouch
                    )
                }
            }

            // CENTER RETICLE: Subtle aim dot that glows amber only when pointing at an interactable object
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isShoveActive) {
                    Box(
                        modifier = Modifier
                            .size(if (hasInteractTarget) 11.dp else 6.dp)
                            .background(
                                if (hasInteractTarget) SicklyAmber else PaleBone.copy(alpha = 0.72f),
                                CircleShape
                            )
                            .then(
                                if (hasInteractTarget) {
                                    Modifier.border(1.5.dp, PaleBone.copy(alpha = 0.9f), CircleShape)
                                } else Modifier
                            )
                    )
                }

                AnimatedVisibility(
                    visible = hasInteractTarget && !isShoveActive,
                    enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.92f),
                    exit = fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.92f)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .background(AbyssBlack.copy(alpha = 0.84f), RoundedCornerShape(8.dp))
                                .border(1.2.dp, SicklyAmber.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                                .clickable(onClick = onInteract)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                .testTag("interaction_prompt")
                        ) {
                            Text(
                                text = state.prompt.labelAr,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 12.sp,
                                color = PaleBone,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // QUICK-TIME SHOVE BUTTON OVERLAY (when Old Servant or Skeleton tries to grab the player)
            val shovePrompt = state.shovePrompt
            if (shovePrompt != null) {
                QuickShoveOverlay(
                    shovePrompt = shovePrompt,
                    onShove = onQuickShove,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 56.dp)
                )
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
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إغلاق المذكرة", color = PaleBone)
                        }
                    }
                }
            }

            // Toast Feedback Banner (cleanly tucked below the 5-slot hotbar)
            if (state.toastMessageAr.isNotBlank() && !isShoveActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = slotSize + 8.dp)
                        .widthIn(max = 360.dp)
                        .background(DriedCrimson.copy(alpha = 0.90f), RoundedCornerShape(8.dp))
                        .border(1.dp, PaleBone.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                        .testTag("hud_toast")
                ) {
                    Text(
                        text = state.toastMessageAr,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 12.sp,
                        color = PaleBone,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (state.player.batDisruptionTimer > 0f && !isShoveActive) {
                Text(
                    text = "خفافيش! الرؤية مشوشة",
                    style = MaterialTheme.typography.labelMedium,
                    color = BloodPulse,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = slotSize + 40.dp)
                        .background(AbyssBlack.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            // BOTTOM-LEFT (UNTOUCHED): Virtual Analog Joystick — exact same position, size & touch behavior
            Box(modifier = Modifier.align(Alignment.BottomStart)) {
                VirtualJoystick(
                    size = joystickSize,
                    onMove = onMoveInput,
                    modifier = Modifier.testTag("virtual_joystick")
                )
            }

            // BOTTOM-CENTER (EXACT BOTTOM CENTER): Throw Tool Button
            AnimatedVisibility(
                visible = state.inventory.isNotEmpty() && !state.player.isHiding && !isShoveActive,
                enter = fadeIn(tween(140)) + scaleIn(tween(140), initialScale = 0.9f),
                exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.9f),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Surface(
                    color = CryptSlate.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .widthIn(min = 112.dp)
                        .border(1.4.dp, SicklyAmber.copy(alpha = 0.85f), RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = onThrowHeldTool)
                        .testTag("throw_tool_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NorthEast,
                            contentDescription = "رمي الأداة",
                            tint = SicklyAmber,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "رمي",
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = PaleBone
                        )
                    }
                }
            }

            // CONTEXTUAL INTERACT BUTTON: Appears ONLY when aiming at an interactable item/door/object
            AnimatedVisibility(
                visible = hasInteractTarget && !isShoveActive,
                enter = fadeIn(tween(130)) + scaleIn(tween(130), initialScale = 0.82f),
                exit = fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.82f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = rightBtnSize + 14.dp, bottom = 18.dp)
            ) {
                ActionControlButton(
                    icon = Icons.Default.TouchApp,
                    label = "تفاعل",
                    active = true,
                    highlightColor = SicklyAmber,
                    size = interactBtnSize,
                    isRound = true,
                    testTag = "interact_button",
                    onClick = onInteract
                )
            }

            // BOTTOM-RIGHT: Flashlight button raised just slightly for comfortable thumb reach
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 26.dp)
            ) {
                ActionControlButton(
                    icon = Icons.Default.FlashlightOn,
                    label = if (state.player.flashlightOn) "مضاء" else "مصباح",
                    active = state.player.flashlightOn,
                    highlightColor = SicklyAmber.copy(alpha = 0.88f),
                    size = rightBtnSize,
                    testTag = "flashlight_button",
                    onClick = onToggleFlashlight
                )
            }
        }
    }
}

@Composable
private fun InventoryHotbar(
    inventory: List<ItemId>,
    selectedItem: ItemId?,
    slotSize: Dp,
    onSelectItem: (ItemId) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(AbyssBlack.copy(alpha = 0.52f), RoundedCornerShape(12.dp))
            .border(1.dp, AshFog.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (slotIndex in 0 until MAX_INVENTORY_SIZE) {
            val item = inventory.getOrNull(slotIndex)
            val isSelected = item != null && selectedItem == item
            val borderColor = when {
                isSelected -> SicklyAmber
                item != null -> TarnishedSilver.copy(alpha = 0.65f)
                else -> AshFog.copy(alpha = 0.35f)
            }
            val bgColor = when {
                isSelected -> DriedCrimson.copy(alpha = 0.55f)
                item != null -> CryptSlate.copy(alpha = 0.86f)
                else -> CryptSlate.copy(alpha = 0.42f)
            }

            Box(
                modifier = Modifier
                    .size(width = slotSize + 6.dp, height = slotSize)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bgColor)
                    .border(if (isSelected) 1.8.dp else 1.dp, borderColor, RoundedCornerShape(9.dp))
                    .then(
                        if (item != null) {
                            Modifier.clickable { onSelectItem(item) }
                        } else Modifier
                    )
                    .testTag("hotbar_slot_$slotIndex"),
                contentAlignment = Alignment.Center
            ) {
                if (item != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 2.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = iconForItem(item),
                            contentDescription = item.titleAr,
                            tint = tintForItem(item, isSelected),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = shortLabelForItem(item),
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 8.sp,
                            color = if (isSelected) SicklyAmber else PaleBone,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Text(
                        text = "${slotIndex + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 10.sp,
                        color = AshFog.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickShoveOverlay(
    shovePrompt: ShovePromptState,
    onShove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "shove_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 220),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shove_scale"
    )
    val fraction = (shovePrompt.timeRemaining / shovePrompt.duration).coerceIn(0f, 1f)

    Column(
        modifier = modifier.scale(pulseScale),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = DriedCrimson.copy(alpha = 0.94f),
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(min = 216.dp, max = 280.dp)
                .border(2.5.dp, SicklyAmber, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onShove)
                .testTag("quick_shove_button")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FrontHand,
                        contentDescription = "ادفع الآن",
                        tint = SicklyAmber,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "ادفع الآن!",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = PaleBone
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${shovePrompt.enemyNameAr} يحاول إمساكك!",
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 11.sp,
                    color = PaleBone.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(AbyssBlack.copy(alpha = 0.85f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction)
                            .background(if (fraction < 0.38f) BloodPulse else SicklyAmber)
                    )
                }
            }
        }
    }
}

private fun iconForItem(item: ItemId): ImageVector = when (item) {
    ItemId.CELL_KEY,
    ItemId.GUARD_KEY,
    ItemId.CRYPT_KEY,
    ItemId.LIBRARY_KEY,
    ItemId.STORAGE_KEY,
    ItemId.GATE_KEY,
    ItemId.TUNNEL_KEY,
    ItemId.TRAIN_KEY -> Icons.Default.Key
    ItemId.FLASHLIGHT -> Icons.Default.FlashlightOn
    ItemId.BATTERY,
    ItemId.SPARE_BATTERY,
    ItemId.ELECTRICAL_FUSE -> Icons.Default.ElectricBolt
    ItemId.WIRE_CUTTERS -> Icons.Default.ContentCut
    ItemId.CROWBAR,
    ItemId.METAL_LEVER -> Icons.Default.Handyman
    ItemId.SCREWDRIVER -> Icons.Default.Build
}

private fun tintForItem(item: ItemId, isSelected: Boolean): Color {
    if (isSelected) return SicklyAmber
    return when (item) {
        ItemId.FLASHLIGHT, ItemId.BATTERY, ItemId.SPARE_BATTERY, ItemId.ELECTRICAL_FUSE -> SpectralCyan
        ItemId.GATE_KEY, ItemId.TRAIN_KEY -> SicklyAmber
        else -> PaleBone
    }
}

private fun shortLabelForItem(item: ItemId): String = when (item) {
    ItemId.CELL_KEY -> "الزنزانة"
    ItemId.GUARD_KEY -> "الحارس"
    ItemId.CRYPT_KEY -> "القبو"
    ItemId.LIBRARY_KEY -> "المكتبة"
    ItemId.STORAGE_KEY -> "التخزين"
    ItemId.GATE_KEY -> "البوابة"
    ItemId.TUNNEL_KEY -> "النفق"
    ItemId.TRAIN_KEY -> "القطار"
    ItemId.FLASHLIGHT -> "مصباح"
    ItemId.BATTERY, ItemId.SPARE_BATTERY -> "بطارية"
    ItemId.SCREWDRIVER -> "مفك"
    ItemId.ELECTRICAL_FUSE -> "مصهر"
    ItemId.WIRE_CUTTERS -> "قاطع"
    ItemId.METAL_LEVER -> "ذراع"
    ItemId.CROWBAR -> "عتلة"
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
    progressBar: Float? = null,
    progressBarColor: Color = OxidizedCopper,
    onClick: () -> Unit
) {
    val bg = if (active) highlightColor.copy(alpha = 0.88f) else CryptSlate.copy(alpha = 0.74f)
    val border = if (active) PaleBone.copy(alpha = 0.9f) else AshFog.copy(alpha = 0.8f)
    val shape = if (isRound) CircleShape else RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .border(1.5.dp, border, shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = PaleBone,
                modifier = Modifier.size(if (isRound) 26.dp else 20.dp)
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

        if (progressBar != null && !isRound) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AbyssBlack.copy(alpha = 0.75f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressBar)
                        .background(progressBarColor)
                )
            }
        }
    }
}

@Composable
private fun MinimalIconButton(
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(CryptSlate.copy(alpha = 0.74f))
            .border(1.dp, AshFog.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = PaleBone,
            modifier = Modifier.size(22.dp)
        )
    }
}
