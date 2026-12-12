package com.example.game.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.DifficultyLevel
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.ItemId
import com.example.game.model.MAX_INVENTORY_SIZE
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

@Composable
fun TitleScreen(
    hasContinue: Boolean,
    isMuted: Boolean,
    difficulty: DifficultyLevel = DifficultyLevel.NORMAL,
    onSelectDifficulty: (DifficultyLevel) -> Unit = {},
    onNewGame: () -> Unit,
    onContinue: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_manor_title_1796981845055),
            contentDescription = "قصر نوسفراتو في الليل",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            AbyssBlack.copy(alpha = 0.55f),
                            AbyssBlack.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Landscape Column: Gothic Title & Atmosphere
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "VER 0.1 • OFFLINE PS1 HORROR",
                        style = MaterialTheme.typography.labelMedium,
                        color = TarnishedSilver
                    )
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("title_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "تبديل الصوت",
                            tint = PaleBone
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("title_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "الإعدادات والخدمات",
                            tint = SicklyAmber
                        )
                    }
                }

                Column {
                    Text(
                        text = "NOSFERATU",
                        style = MaterialTheme.typography.displayLarge,
                        fontSize = 40.sp,
                        color = BloodPulse
                    )
                    Text(
                        text = "THE LAST DELIVERY",
                        style = MaterialTheme.typography.titleMedium,
                        color = PaleBone,
                        letterSpacing = 4.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "أوصلت طرداً إلى قصرٍ معزول ليلاً... افتح الخزائن والأدراج، قاوم الموتى، واهرب عبر البوابة أو القطار.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TarnishedSilver
                    )
                }

                Text(
                    text = "التحكم: عصا الحركة يساراً • اسحب يميناً للنظر • افتح الخزائن واختبئ",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 11.sp,
                    color = SicklyAmber
                )
            }

            Spacer(modifier = Modifier.width(24.dp))

            // Right Landscape Column: Difficulty Picker + Action Menu Card
            Column(
                modifier = Modifier
                    .weight(0.92f)
                    .widthIn(max = 360.dp)
                    .background(CryptSlate.copy(alpha = 0.88f), RoundedCornerShape(12.dp))
                    .border(1.dp, AshFog, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "مستوى الصعوبة",
                    style = MaterialTheme.typography.labelMedium,
                    color = SicklyAmber
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DifficultyLevel.entries.forEach { level ->
                        val selected = level == difficulty
                        val bg = if (selected) DriedCrimson else ManorStone.copy(alpha = 0.85f)
                        val brd = if (selected) SicklyAmber else AshFog
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .background(bg, RoundedCornerShape(8.dp))
                                .border(1.dp, brd, RoundedCornerShape(8.dp))
                                .clickable { onSelectDifficulty(level) }
                                .testTag("difficulty_${level.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = level.titleAr,
                                style = MaterialTheme.typography.labelMedium,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = PaleBone,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = difficulty.subtitleAr,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 10.sp,
                    color = TarnishedSilver,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onNewGame,
                    colors = ButtonDefaults.buttonColors(containerColor = DriedCrimson, contentColor = PaleBone),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("new_game_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("لعبة جديدة — New Game", style = MaterialTheme.typography.titleMedium)
                }

                if (hasContinue) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onContinue,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PaleBone),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("continue_game_button")
                    ) {
                        Text("متابعة — Continue", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun IntroOverlay(
    state: GameUiState,
    onInteractKnock: () -> Unit,
    onSkipIntro: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        if (state.intro.fadeBlack > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = state.intro.fadeBlack))
            )
        }

        OutlinedButton(
            onClick = onSkipIntro,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .testTag("skip_intro_button")
        ) {
            Text("تخطي المقدمة", color = PaleBone)
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .background(AbyssBlack.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                .border(1.dp, DriedCrimson, RoundedCornerShape(10.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "التوصيلة الأخيرة — قصر نوسفراتو",
                    style = MaterialTheme.typography.titleMedium,
                    color = SicklyAmber
                )
                Text(
                    text = state.intro.promptAr,
                    style = MaterialTheme.typography.bodyLarge,
                    color = PaleBone
                )
            }
            if (state.intro.stage == 0) {
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onInteractKnock,
                    colors = ButtonDefaults.buttonColors(containerColor = DriedCrimson),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("intro_knock_button")
                ) {
                    Text("طرق الباب الكبير", color = PaleBone)
                }
            }
        }
    }
}

@Composable
fun DayTransitionOverlay(day: Int, caughtBy: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(24.dp)
                .testTag("day_transition_screen")
        ) {
            if (caughtBy.isNotBlank() && day > 1) {
                Text(
                    text = "أمسك بك: $caughtBy",
                    style = MaterialTheme.typography.titleMedium,
                    color = BloodPulse
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            Text(
                text = "DAY $day",
                style = MaterialTheme.typography.displayLarge,
                color = PaleBone
            )
            Text(
                text = "اليوم $day من 5",
                style = MaterialTheme.typography.headlineMedium,
                color = SicklyAmber
            )
        }
    }
}

@Composable
fun InventoryModal(
    state: GameUiState,
    onSelectItem: (ItemId) -> Unit,
    onDropItem: (ItemId) -> Unit = {},
    onClose: () -> Unit
) {
    val activeHeld = state.selectedItem ?: state.inventory.lastOrNull { it != ItemId.FLASHLIGHT && !it.isConsumableBattery }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack.copy(alpha = 0.88f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = CryptSlate,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .border(1.dp, AshFog, RoundedCornerShape(12.dp))
                .testTag("inventory_modal")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الحقيبة (${state.inventory.size}/$MAX_INVENTORY_SIZE) • البوابة ${state.puzzle.backGateStepsCount}/7 • القطار ${state.puzzle.trainStepsCount}/6",
                        style = MaterialTheme.typography.titleMedium,
                        color = PaleBone
                    )
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_inventory_button")) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = PaleBone)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left Pane: Both Ending Checklists
                    val gateSteps = listOf(
                        "فتح باب الزنزانة" to state.puzzle.cellUnlocked,
                        "فتح غرفة التخزين" to state.puzzle.storageUnlocked,
                        "فك غطاء لوحة الكهرباء" to state.puzzle.panelCoverRemoved,
                        "تركيب المصهر الكهربائي" to state.puzzle.powerRestored,
                        "قطع أسلاك البوابة" to state.puzzle.wiresCut,
                        "تركيب الذراع المعدني" to state.puzzle.leverInstalled,
                        "فتح بوابة الهروب الخلفية" to state.puzzle.backGateUnlocked
                    )
                    val trainSteps = listOf(
                        "فتح بوابة نفق القطار" to state.puzzle.tunnelUnlocked,
                        "تشغيل الكهرباء بالمصهر" to state.puzzle.powerRestored,
                        "تشغيل القطار بمفتاح القطار" to state.puzzle.trainActivated
                    )
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                            .background(ManorStone.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        item {
                            Text("النهاية ١: البوابة الخلفية", style = MaterialTheme.typography.labelMedium, color = SicklyAmber)
                        }
                        items(gateSteps) { (title, done) ->
                            ChecklistRow(title, done)
                        }
                        item {
                            Spacer(Modifier.height(6.dp))
                            Text("النهاية ٢: القطار تحت الأرض", style = MaterialTheme.typography.labelMedium, color = SpectralCyan)
                        }
                        items(trainSteps) { (title, done) ->
                            ChecklistRow(title, done)
                        }
                    }

                    // Right Pane: Collected Tools (Tap to equip in right hand!)
                    if (state.inventory.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(0.54f).fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "الحقيبة فارغة — افتح الخزائن والأدراج وابحث في الغرف لجمع الأدوات والمفاتيح.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TarnishedSilver,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(0.54f).fillMaxHeight()
                        ) {
                            items(state.inventory) { item ->
                                val isHeld = activeHeld == item
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isHeld) DriedCrimson.copy(alpha = 0.35f) else ManorStone,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            1.dp,
                                            if (isHeld) SicklyAmber else AshFog,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable { onSelectItem(item) }
                                        .padding(10.dp)
                                        .testTag("inventory_item_${item.name}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when (item) {
                                            ItemId.CELL_KEY, ItemId.GUARD_KEY, ItemId.CRYPT_KEY, ItemId.LIBRARY_KEY, ItemId.STORAGE_KEY, ItemId.GATE_KEY, ItemId.TUNNEL_KEY, ItemId.TRAIN_KEY -> Icons.Default.Key
                                            ItemId.FLASHLIGHT -> Icons.Default.FlashlightOn
                                            ItemId.BATTERY, ItemId.SPARE_BATTERY, ItemId.ELECTRICAL_FUSE -> Icons.Default.ElectricBolt
                                            else -> Icons.Default.Build
                                        },
                                        contentDescription = item.titleAr,
                                        tint = SicklyAmber,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = item.titleAr,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = PaleBone
                                            )
                                            if (isHeld) {
                                                Text(
                                                    text = "(في اليد)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontSize = 10.sp,
                                                    color = SicklyAmber
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.descriptionAr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontSize = 11.sp,
                                            color = TarnishedSilver
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { onDropItem(item) },
                                        modifier = Modifier.height(48.dp).testTag("drop_item_${item.name}")
                                    ) {
                                        Text("إلقاء", color = PaleBone, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistRow(title: String, done: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) OxidizedCopper else TarnishedSilver,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 11.sp,
            color = if (done) PaleBone else TarnishedSilver
        )
    }
}

@Composable
fun PauseModal(
    isMuted: Boolean,
    difficulty: DifficultyLevel = DifficultyLevel.NORMAL,
    onResume: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onRestart: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack.copy(alpha = 0.86f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = CryptSlate,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(16.dp)
                .border(1.dp, AshFog, RoundedCornerShape(12.dp))
                .testTag("pause_modal")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("إيقاف مؤقت — PAUSED", style = MaterialTheme.typography.titleLarge, color = PaleBone)
                Text("الصعوبة: ${difficulty.titleAr}", style = MaterialTheme.typography.labelMedium, color = SicklyAmber)

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = DriedCrimson),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button")
                ) {
                    Text("استئناف اللعب", color = PaleBone)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onToggleMute,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(if (isMuted) "تشغيل الصوت" else "كتم الصوت", color = PaleBone, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pause_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = SicklyAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("الإعدادات", color = PaleBone, maxLines = 1)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onRestart,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("إعادة البدء", color = PaleBone, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onMainMenu,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("القائمة الرئيسية", color = TarnishedSilver, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun CapturedOverlay(captorNameAr: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(18.dp)
            .testTag("captured_cutscene_overlay")
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 440.dp)
                .background(AbyssBlack.copy(alpha = 0.84f), RoundedCornerShape(10.dp))
                .border(1.5.dp, BloodPulse, RoundedCornerShape(10.dp))
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(
                text = "أمسك بك $captorNameAr!",
                style = MaterialTheme.typography.titleLarge,
                color = BloodPulse,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun SettingsServicesModal(
    settings: GameSettings,
    onUpdateSettings: (GameSettings) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = CryptSlate,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .border(1.dp, AshFog, RoundedCornerShape(12.dp))
                .testTag("settings_services_modal")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الإعدادات وخدمات اللاعب",
                        style = MaterialTheme.typography.titleLarge,
                        color = SicklyAmber
                    )
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_settings_button")) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق الإعدادات", tint = PaleBone)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left: Settings Sliders & Quality Toggles
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight()
                            .background(ManorStone.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                text = "حساسية النظر (${(settings.lookSensitivity * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = PaleBone
                            )
                            Slider(
                                value = settings.lookSensitivity,
                                onValueChange = { onUpdateSettings(settings.copy(lookSensitivity = it)) },
                                valueRange = 0.45f..2.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SicklyAmber,
                                    activeTrackColor = DriedCrimson
                                )
                            )
                        }
                        item {
                            Text(
                                text = "مستوى الصوت الرئيسي (${(settings.masterVolume * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = PaleBone
                            )
                            Slider(
                                value = settings.masterVolume,
                                onValueChange = { onUpdateSettings(settings.copy(masterVolume = it)) },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SpectralCyan,
                                    activeTrackColor = OxidizedCopper
                                )
                            )
                        }
                        item {
                            Text("جودة الرسومات والإضاءة", style = MaterialTheme.typography.labelMedium, color = PaleBone)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                GraphicsQuality.entries.forEach { q ->
                                    val selected = settings.graphicsQuality == q
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .background(if (selected) DriedCrimson else AbyssBlack.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                            .border(1.dp, if (selected) SicklyAmber else AshFog, RoundedCornerShape(8.dp))
                                            .clickable { onUpdateSettings(settings.copy(graphicsQuality = q)) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(q.titleAr, color = PaleBone, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("إظهار تلميحات الأهداف", style = MaterialTheme.typography.bodyMedium, color = PaleBone)
                                Switch(
                                    checked = settings.showObjectiveHint,
                                    onCheckedChange = { onUpdateSettings(settings.copy(showObjectiveHint = it)) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = SicklyAmber, checkedTrackColor = DriedCrimson)
                                )
                            }
                        }
                    }

                    // Right: Player Survival Services & Guide
                    val guides = listOf(
                        "خانات الحقيبة" to "تظهر الأدوات التي تحملها في ٥ خانات أعلى الشاشة. المس أي خانة لإمساك الأداة بيدك، وكل أداة أو مفتاح تستعمله يختفي للأبد.",
                        "التخفي والمشي" to "المشي والجري آمنان ولا يجذبان الأعداء، لكن انحنِ فوق الزجاج المكسور والألواح المتهالكة.",
                        "الدفع السريع" to "عندما يحاول العجوز أو الهيكل العظمي إمساكك سيظهر زر «ادفع الآن!» — اضغط عليه بسرعة لدفعه أرضاً والهرب.",
                        "تشتيت الأعداء" to "استخدم زر «رمي» أسفل الشاشة لرمي أي أداة وإصدار صوت يجذب الأعداء بعيداً، أو شغّل الحاكي.",
                        "طرق الهروب" to "اهرب عبر البوابة الخلفية أو القطار تحت الأرض بعد استكشاف القاعات والمخازن وإعادة الكهرباء."
                    )
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                            .background(ManorStone.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text("دليل البقاء والتحكم", style = MaterialTheme.typography.titleMedium, color = SicklyAmber)
                        }
                        items(guides) { (title, desc) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AbyssBlack.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Text(title, style = MaterialTheme.typography.labelMedium, color = SpectralCyan)
                                Text(desc, style = MaterialTheme.typography.bodyMedium, fontSize = 11.sp, color = TarnishedSilver)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EndingScreen(
    escaped: Boolean,
    escapeEndingTitleAr: String = "البوابة الخلفية",
    daysUsed: Int,
    caughtBy: String,
    elapsedSeconds: Float,
    onPlayAgain: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .background(CryptSlate, RoundedCornerShape(12.dp))
                .border(1.5.dp, if (escaped) OxidizedCopper else DriedCrimson, RoundedCornerShape(12.dp))
                .padding(20.dp)
                .testTag(if (escaped) "escaped_screen" else "gameover_screen"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (escaped) "YOU ESCAPED" else "GAME OVER",
                style = MaterialTheme.typography.displayLarge,
                color = if (escaped) SpectralCyan else BloodPulse,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (escaped) {
                    "نجحت في الهروب من قصر نوسفراتو عبر: $escapeEndingTitleAr!"
                } else {
                    "انتهت الأيام الخمسة... أمسك بك $caughtBy داخل القصر."
                },
                style = MaterialTheme.typography.titleMedium,
                color = PaleBone,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            val mins = (elapsedSeconds / 60f).toInt()
            val secs = (elapsedSeconds % 60f).toInt()
            Text(
                text = "الأيام المستغرقة: $daysUsed / 5  •  الوقت: ${mins}:${secs.toString().padStart(2, '0')}",
                style = MaterialTheme.typography.labelMedium,
                color = TarnishedSilver
            )
            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = DriedCrimson),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("play_again_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("العب مجدداً", color = PaleBone)
                }
                OutlinedButton(
                    onClick = onMainMenu,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("القائمة الرئيسية", color = PaleBone)
                }
            }
        }
    }
}
