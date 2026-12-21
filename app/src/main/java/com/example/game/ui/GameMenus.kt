package com.example.game.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.i18n.GameStrings
import com.example.game.i18n.GameWorldLocalization
import com.example.game.model.BETA_010_ACTIVE
import com.example.game.model.BETA_010_VERSION_LABEL
import com.example.game.model.DeathCutsceneKind
import com.example.game.model.DeathCutsceneState
import com.example.game.model.DifficultyLevel
import com.example.game.model.GameLanguage
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.state.GameUiState
import com.example.game.world.EscapeEndingKind
import com.example.ui.theme.ArabicBodyFont
import com.example.ui.theme.GothicDisplayFont
import com.example.ui.theme.GothicTitleFont

private val CrimsonAccent = Color(0xFFA81D27)
private val CrimsonBright = Color(0xFFD62B38)
private val AntiqueGold = Color(0xFFE8C882)
private val PanelDark = Color(0xD80D0B12)
private val PanelTranslucent = Color(0xB80A0810)
private val BoneText = Color(0xFFF3EEE6)

/**
 * AAA Cinematic Title Menu:
 * - Unobstructed live 3D palace camera tour slowly gliding through real rooms & moonlit garden.
 * - Strictly English Gothic game title ("NOSFERATO: LAST DELIVERY") in Cinzel Decorative font.
 * - Clean two primary buttons: "Play" (enters Pre-Game Character Lobby) & "Get out".
 * - Top-right "The Language" pill button for instant 16-language switching.
 */
@Composable
fun TitleMenuOverlay(
    state: GameUiState,
    onPlay: () -> Unit,
    onExit: () -> Unit,
    onOpenLanguage: () -> Unit
) {
    val lang = state.settings.language
    val s = GameStrings.of(lang)
    val gothicPulse = rememberInfiniteTransition(label = "alpha2TitlePulse")
    val emberPhase by gothicPulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emberPhase"
    )
    val glowAlpha = 0.20f + emberPhase * 0.22f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0x7A050308),
                    0.34f to Color.Transparent,
                    0.66f to Color(0x5209040B),
                    1.0f to Color(0xDC060309)
                )
            )
    ) {
        // Subtle animated horror-gothic ember drift & crimson moon glow (unobtrusive over 3D palace tour)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CrimsonAccent.copy(alpha = glowAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.16f, size.height * 0.84f),
                    radius = size.maxDimension * 0.48f
                )
            )
            for (i in 0 until 12) {
                val seed = (i * 0.083f + 0.04f)
                val px = ((seed * 1.13f + emberPhase * (0.04f * if (i % 2 == 0) 1f else -1f)) % 1f) * size.width
                val py = ((1f - ((seed * 1.7f + emberPhase * 0.26f) % 1f))) * size.height
                val radius = if (i % 3 == 0) 3.2f else 2.0f
                val alpha = (0.18f + (i % 4) * 0.11f) * (0.6f + 0.4f * emberPhase)
                drawCircle(
                    color = if (i % 3 == 0) AntiqueGold.copy(alpha = alpha) else CrimsonBright.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(px.coerceIn(0f, size.width), py.coerceIn(0f, size.height))
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            // Top-right Language Switcher pill
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .heightIn(min = 48.dp)
                    .testTag("title_language_button")
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xCC130C17))
                    .border(1.2.dp, AntiqueGold.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenLanguage)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = s.theLanguage,
                    tint = AntiqueGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${s.theLanguage}: ${lang.nativeName}",
                    color = BoneText,
                    fontFamily = ArabicBodyFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Bottom Cinematic Title + Play / Get Out Buttons
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Left: Strictly English Gothic Game Title with ALPHA 2 crest badge
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xCC4B101A))
                            .border(1.dp, AntiqueGold.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (BETA_010_ACTIVE) BETA_010_VERSION_LABEL.uppercase() else "BETA 1",
                            color = AntiqueGold,
                            fontFamily = GothicDisplayFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 4.sp
                        )
                    }
                    Text(
                        text = "NOSFERATO",
                        style = TextStyle(
                            color = BoneText,
                            fontFamily = GothicTitleFont,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.8.sp,
                            shadow = Shadow(
                                color = CrimsonAccent.copy(alpha = 0.85f),
                                offset = Offset(0f, 3f),
                                blurRadius = 14f
                            )
                        )
                    )
                    Text(
                        text = "LAST DELIVERY",
                        style = TextStyle(
                            color = AntiqueGold,
                            fontFamily = GothicTitleFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 5.sp,
                            shadow = Shadow(
                                color = Color(0xEE000000),
                                offset = Offset(1f, 3f),
                                blurRadius = 8f
                            )
                        )
                    )
                    if (BETA_010_ACTIVE) {
                        Text(
                            text = GameWorldLocalization.beta010Subtitle(lang),
                            color = BoneText.copy(alpha = 0.90f),
                            fontFamily = ArabicBodyFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = Color(0xEE000000),
                                    offset = Offset(1f, 2f),
                                    blurRadius = 6f
                                )
                            )
                        )
                    }
                }

            // Right: Play & Get Out primary buttons
            CompositionLocalProvider(
                LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Column(
                    modifier = Modifier.width(210.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Button(
                        onClick = onPlay,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .border(1.5.dp, AntiqueGold.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            .testTag("play_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = s.play,
                            tint = BoneText,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = s.play,
                            color = BoneText,
                            fontFamily = if (lang == GameLanguage.EN) GothicDisplayFont else ArabicBodyFont,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    OutlinedButton(
                        onClick = onExit,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(Color(0x99100C15), RoundedCornerShape(12.dp))
                            .testTag("exit_game_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PowerSettingsNew,
                            contentDescription = s.getOut,
                            tint = Color(0xFFE0B4B4),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = s.getOut,
                            color = BoneText.copy(alpha = 0.92f),
                            fontFamily = if (lang == GameLanguage.EN) GothicDisplayFont else ArabicBodyFont,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        }
    }
}

/**
 * Settings / Lobby Overlay matching the exact layout & minimal crisp-white visual style
 * of the attached reference image — rendered over the LIVE animated 3D Manor aerial flyover
 * (subtle translucent vignette ONLY, never an opaque black screen!).
 */
@Composable
fun LobbySetupOverlay(
    state: GameUiState,
    onStartNew: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onContinue: () -> Unit,
    onSelectDifficulty: (DifficultyLevel) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenLanguage: () -> Unit,
    onBack: () -> Unit
) {
    val lang = state.settings.language
    val settings = state.settings
    val isGhost = state.difficulty == DifficultyLevel.GHOST
    val overlayAlpha by animateFloatAsState(
        targetValue = if (state.lobbyDoorRevealActive) 0f else 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "lobbyFadeOut"
    )
    val vignetteAlpha by animateFloatAsState(
        targetValue = if (state.lobbyDoorRevealActive) 0f else 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "lobbyVignetteFadeOut"
    )

    val textShadow = remember {
        Shadow(color = Color(0xDD000000), offset = Offset(0f, 1.5f), blurRadius = 6f)
    }
    val labelStyle = remember(textShadow) {
        TextStyle(
            color = Color.White,
            fontFamily = ArabicBodyFont,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            shadow = textShadow
        )
    }
    val smallLabelStyle = remember(textShadow) {
        TextStyle(
            color = Color.White,
            fontFamily = ArabicBodyFont,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            shadow = textShadow
        )
    }

    val resolutionOptions = remember {
        listOf(
            0 to "960 × 540",
            1 to "1280 × 720",
            2 to "1600 × 900",
            3 to "1920 × 1080"
        )
    }
    val fpsOptions = remember { listOf(30, 45, 60) }
    val cullOptions = remember { listOf(0, 12, 18, 24, 32, 42) }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Subtle dark translucent scrim so white controls pop over the LIVE animated 3D manor sky/roof
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(vignetteAlpha)
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0x78000000),
                        0.32f to Color(0x1E000000),
                        0.58f to Color(0x2A000000),
                        1.0f to Color(0x96000000)
                    )
                )
        )

        // Pin exact visual placement matching the reference image (Back top-left, dropdowns bottom-left, controls right)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(overlayAlpha)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // --- TOP-LEFT: Bold White Curved U-Turn Back Arrow ---
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .minimumInteractiveComponentSize()
                        .size(52.dp)
                        .testTag("lobby_back_button")
                        .clickable(enabled = !state.lobbyDoorRevealActive, onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(40.dp)) {
                        val w = size.width
                        val h = size.height
                        val stroke = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        val shaft = Path().apply {
                            moveTo(w * 0.44f, h * 0.80f)
                            lineTo(w * 0.68f, h * 0.80f)
                            cubicTo(w * 0.90f, h * 0.80f, w * 0.90f, h * 0.34f, w * 0.68f, h * 0.34f)
                            lineTo(w * 0.18f, h * 0.34f)
                        }
                        drawPath(shaft, color = Color.White, style = stroke)
                        val head = Path().apply {
                            moveTo(w * 0.38f, h * 0.14f)
                            lineTo(w * 0.14f, h * 0.34f)
                            lineTo(w * 0.38f, h * 0.54f)
                        }
                        drawPath(head, color = Color.White, style = stroke)
                    }
                }

                // --- BOTTOM-LEFT: 3 Crisp White-Outlined Dropdown Selectors ---
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .width(196.dp)
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ReferenceDropdown(
                        label = GameWorldLocalization.resolutionLabel(lang),
                        selectedText = resolutionOptions.firstOrNull { it.first == settings.resolutionIndex }?.second ?: "1280 × 720",
                        options = resolutionOptions.map { (idx, txt) -> txt to { onUpdateSettings { s -> s.copy(resolutionIndex = idx) } } },
                        testTag = "lobby_resolution_dropdown",
                        labelStyle = labelStyle,
                        enabled = !state.lobbyDoorRevealActive
                    )
                    ReferenceDropdown(
                        label = GameWorldLocalization.shaderLabel(lang),
                        selectedText = GameWorldLocalization.shaderOptionLabel(lang, settings.shaderQuality),
                        options = (0..3).map { lvl ->
                            GameWorldLocalization.shaderOptionLabel(lang, lvl) to {
                                onUpdateSettings { s -> s.copy(shaderQuality = lvl) }
                            }
                        },
                        testTag = "lobby_shader_dropdown",
                        labelStyle = labelStyle,
                        enabled = !state.lobbyDoorRevealActive
                    )
                    ReferenceDropdown(
                        label = GameWorldLocalization.fpsLabel(lang),
                        selectedText = "${settings.targetFps} FPS",
                        options = fpsOptions.map { fps ->
                            "$fps FPS" to { onUpdateSettings { s -> s.copy(targetFps = fps) } }
                        },
                        testTag = "lobby_fps_dropdown",
                        labelStyle = labelStyle,
                        enabled = !state.lobbyDoorRevealActive
                    )
                    ReferenceDropdown(
                        label = GameWorldLocalization.distanceCullingLabel(lang),
                        selectedText = GameWorldLocalization.distanceCullingOptionLabel(lang, settings.cullDistanceMeters),
                        options = cullOptions.map { meters ->
                            GameWorldLocalization.distanceCullingOptionLabel(lang, meters) to {
                                onUpdateSettings { s -> s.copy(cullDistanceMeters = meters) }
                            }
                        },
                        testTag = "lobby_cull_dropdown",
                        labelStyle = labelStyle,
                        enabled = !state.lobbyDoorRevealActive
                    )
                }

                // --- RIGHT COLUMN: Difficulty, Enemies, Music, Volume, Sensitivity, Brightness, Start Arrow ---
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .widthIn(min = 250.dp, max = 330.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 1. Difficulty row (5 checkboxes matching reference order left-to-right: Ghost, Easy, Normal, Hard, Impossible)
                        Text(
                            text = GameWorldLocalization.lobbyDifficultyLabel(lang),
                            style = labelStyle,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            val orderedLevels = remember {
                                listOf(
                                    DifficultyLevel.GHOST,
                                    DifficultyLevel.EASY,
                                    DifficultyLevel.NORMAL,
                                    DifficultyLevel.HARD,
                                    DifficultyLevel.IMPOSSIBLE
                                )
                            }
                            orderedLevels.forEach { level ->
                                ReferenceSquareCheckbox(
                                    label = GameWorldLocalization.difficultyName(lang, level),
                                    checked = state.difficulty == level,
                                    testTag = "difficulty_${level.name.lowercase()}",
                                    labelStyle = smallLabelStyle,
                                    enabled = !state.lobbyDoorRevealActive,
                                    onClick = { onSelectDifficulty(level) }
                                )
                            }
                        }

                        // 2. Enemies row (3 checkboxes matching reference: Nosferatu, Skeleton, Worker Guard)
                        Text(
                            text = GameWorldLocalization.enemiesLabel(lang),
                            style = labelStyle,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        )
                        Row(
                            modifier = Modifier.alpha(if (isGhost) 0.45f else 1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            ReferenceSquareCheckbox(
                                label = GameWorldLocalization.lobbyEnemyNosferatu(lang),
                                checked = settings.enemyNosferatuEnabled && !isGhost,
                                testTag = "enemy_toggle_nosferatu",
                                labelStyle = smallLabelStyle,
                                enabled = !state.lobbyDoorRevealActive && !isGhost,
                                onClick = {
                                    onUpdateSettings { s -> s.copy(enemyNosferatuEnabled = !s.enemyNosferatuEnabled) }
                                }
                            )
                            ReferenceSquareCheckbox(
                                label = GameWorldLocalization.lobbyEnemySkeleton(lang),
                                checked = settings.enemySkeletonEnabled && !isGhost,
                                testTag = "enemy_toggle_skeleton",
                                labelStyle = smallLabelStyle,
                                enabled = !state.lobbyDoorRevealActive && !isGhost,
                                onClick = {
                                    onUpdateSettings { s -> s.copy(enemySkeletonEnabled = !s.enemySkeletonEnabled) }
                                }
                            )
                            ReferenceSquareCheckbox(
                                label = GameWorldLocalization.lobbyEnemyWorker(lang),
                                checked = settings.enemyWorkerEnabled && !isGhost,
                                testTag = "enemy_toggle_worker",
                                labelStyle = smallLabelStyle,
                                enabled = !state.lobbyDoorRevealActive && !isGhost,
                                onClick = {
                                    onUpdateSettings { s -> s.copy(enemyWorkerEnabled = !s.enemyWorkerEnabled) }
                                }
                            )
                        }

                        // 3. Music Checkbox row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("lobby_music_checkbox")
                                .clickable(enabled = !state.lobbyDoorRevealActive) {
                                    onUpdateSettings { s -> s.copy(musicEnabled = !s.musicEnabled) }
                                }
                        ) {
                            Text(
                                text = GameWorldLocalization.musicLabel(lang),
                                style = labelStyle
                            )
                            WhiteCheckSquare(checked = settings.musicEnabled)
                        }

                        // 4. Volume slider + white speaker icon on left
                        ReferenceSliderRow(
                            label = GameWorldLocalization.lobbyVolumeLabel(lang),
                            value = if (settings.isMuted) 0f else settings.masterVolume,
                            valueRange = 0f..1f,
                            labelStyle = smallLabelStyle,
                            testTag = "lobby_volume_slider",
                            enabled = !state.lobbyDoorRevealActive,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (settings.isMuted || settings.masterVolume <= 0.01f) {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = GameWorldLocalization.lobbyVolumeLabel(lang),
                                    tint = Color.White,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(enabled = !state.lobbyDoorRevealActive) {
                                            onUpdateSettings { s -> s.copy(isMuted = !s.isMuted) }
                                        }
                                        .padding(10.dp)
                                        .size(22.dp)
                                )
                            },
                            onValueChange = { v ->
                                onUpdateSettings { s -> s.copy(masterVolume = v, isMuted = v <= 0.01f) }
                            }
                        )

                        // 5. Camera Sensitivity slider
                        ReferenceSliderRow(
                            label = GameWorldLocalization.lobbySensitivityLabel(lang),
                            value = settings.lookSensitivity,
                            valueRange = 0.45f..2.0f,
                            labelStyle = smallLabelStyle,
                            testTag = "lobby_sensitivity_slider",
                            enabled = !state.lobbyDoorRevealActive,
                            onValueChange = { v ->
                                onUpdateSettings { s -> s.copy(lookSensitivity = v) }
                            }
                        )

                        // 6. Brightness slider + white sun icon on left
                        ReferenceSliderRow(
                            label = GameWorldLocalization.lobbyBrightnessLabel(lang),
                            value = settings.brightness,
                            valueRange = 0.1f..1.0f,
                            labelStyle = smallLabelStyle,
                            testTag = "lobby_brightness_slider",
                            enabled = !state.lobbyDoorRevealActive,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.WbSunny,
                                    contentDescription = GameWorldLocalization.lobbyBrightnessLabel(lang),
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .padding(11.dp)
                                )
                            },
                            onValueChange = { v ->
                                onUpdateSettings { s -> s.copy(brightness = v) }
                            }
                        )
                    }

                    // --- BOTTOM-RIGHT: White-Outlined Rounded-Square Start Arrow Button (→) ---
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp, bottom = 4.dp)
                            .minimumInteractiveComponentSize()
                            .width(62.dp)
                            .height(50.dp)
                            .testTag("start_new_game_button")
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x33000000))
                            .border(2.2.dp, Color.White, RoundedCornerShape(8.dp))
                            .clickable(enabled = !state.lobbyDoorRevealActive, onClick = onStartNew),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(28.dp)) {
                            val w = size.width
                            val h = size.height
                            val stroke = Stroke(width = w * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            drawLine(Color.White, Offset(w * 0.16f, h * 0.5f), Offset(w * 0.80f, h * 0.5f), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
                            val head = Path().apply {
                                moveTo(w * 0.52f, h * 0.22f)
                                lineTo(w * 0.84f, h * 0.50f)
                                lineTo(w * 0.52f, h * 0.78f)
                            }
                            drawPath(head, color = Color.White, style = stroke)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WhiteCheckSquare(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(22.dp)
            .border(2.dp, Color.White, RoundedCornerShape(2.dp))
            .background(if (checked) Color.White else Color(0x30000000), RoundedCornerShape(2.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color(0xFF0A0A0C),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ReferenceSquareCheckbox(
    label: String,
    checked: Boolean,
    testTag: String,
    labelStyle: TextStyle,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = labelStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        WhiteCheckSquare(checked = checked)
    }
}

@Composable
private fun ReferenceSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    labelStyle: TextStyle,
    testTag: String,
    enabled: Boolean,
    leadingIcon: (@Composable () -> Unit)? = null,
    onValueChange: (Float) -> Unit
) {
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    var trackWidthPx by remember { mutableStateOf(1f) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag(testTag)
                .onSizeChanged { if (it.width > 0) trackWidthPx = it.width.toFloat() }
                .pointerInput(enabled, valueRange) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val f = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        onValueChange(valueRange.start + f * (valueRange.endInclusive - valueRange.start))
                    }
                }
                .pointerInput(enabled, valueRange) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val f = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        onValueChange(valueRange.start + f * (valueRange.endInclusive - valueRange.start))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                val trackH = 5.dp.toPx()
                val cy = size.height * 0.5f
                val knobW = 10.dp.toPx()
                val knobH = 18.dp.toPx()
                val usableW = (size.width - knobW).coerceAtLeast(1f)
                val knobCenterX = knobW * 0.5f + usableW * fraction
                // Inactive muted gray track
                drawRoundRect(
                    color = Color(0x888A8A90),
                    topLeft = Offset(0f, cy - trackH * 0.5f),
                    size = Size(size.width, trackH),
                    cornerRadius = CornerRadius(trackH * 0.5f)
                )
                // Active solid white track
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, cy - trackH * 0.5f),
                    size = Size(knobCenterX, trackH),
                    cornerRadius = CornerRadius(trackH * 0.5f)
                )
                // Crisp vertical rounded white thumb matching reference image
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(knobCenterX - knobW * 0.5f, cy - knobH * 0.5f),
                    size = Size(knobW, knobH),
                    cornerRadius = CornerRadius(2.5.dp.toPx())
                )
            }
        }
        Text(
            text = label,
            style = labelStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun ReferenceDropdown(
    label: String,
    selectedText: String,
    options: List<Pair<String, () -> Unit>>,
    testTag: String,
    labelStyle: TextStyle,
    enabled: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = labelStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
                    .border(2.dp, Color.White, RoundedCornerShape(2.dp))
                    .background(Color(0x45000000), RoundedCornerShape(2.dp))
                    .clickable(enabled = enabled) { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedText,
                    color = Color.White,
                    fontFamily = ArabicBodyFont,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Canvas(modifier = Modifier.size(12.dp)) {
                    val path = Path().apply {
                        moveTo(0f, size.height * 0.2f)
                        lineTo(size.width, size.height * 0.2f)
                        lineTo(size.width * 0.5f, size.height * 0.85f)
                        close()
                    }
                    drawPath(path, color = Color.White)
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .background(Color(0xEE101014))
                    .border(1.5.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(2.dp))
            ) {
                options.forEach { (optionText, onSelect) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = optionText,
                                color = if (optionText == selectedText) AntiqueGold else Color.White,
                                fontFamily = ArabicBodyFont,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect()
                        }
                    )
                }
            }
        }
    }
}


@Composable
private fun CompactSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = BoneText,
            fontFamily = ArabicBodyFont,
            fontSize = 10.sp,
            modifier = Modifier.width(126.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier
                .weight(1f)
                .height(24.dp),
            colors = SliderDefaults.colors(
                thumbColor = AntiqueGold,
                activeTrackColor = CrimsonAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.18f)
            )
        )
    }
}

@Composable
private fun CompactOptionChip(
    text: String,
    active: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) Color(0xFF561B24) else Color(0xFF1A1723))
            .border(1.dp, if (active) AntiqueGold else Color.White.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp, horizontal = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) AntiqueGold else BoneText.copy(alpha = 0.85f),
            fontFamily = ArabicBodyFont,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pure-Black Gothic Loading Screen shown when launching into the palace.
 */
@Composable
fun LoadingScreenOverlay(
    lang: GameLanguage,
    progress: Float
) {
    val s = GameStrings.of(lang)
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp)
            .testTag("loading_screen")
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "NOSFERATO: LAST DELIVERY",
                color = AntiqueGold.copy(alpha = 0.55f),
                fontFamily = GothicDisplayFont,
                fontSize = 13.sp,
                letterSpacing = 4.sp,
                textAlign = TextAlign.Center
            )

            Text(
                text = s.loading,
                color = BoneText,
                fontFamily = if (lang == GameLanguage.EN) GothicTitleFont else ArabicBodyFont,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = if (lang == GameLanguage.EN) 3.sp else 0.5.sp,
                textAlign = TextAlign.Center
            )

            // Gothic Crimson-Gold Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF1A161E))
                    .border(1.dp, AntiqueGold.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clamped.coerceAtLeast(0.03f))
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(CrimsonAccent, CrimsonBright, AntiqueGold)
                            )
                        )
                )
            }

            Text(
                text = "${(clamped * 100).toInt()}%",
                color = AntiqueGold,
                fontFamily = GothicDisplayFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Bottom Localized Survival Tip
        CompositionLocalProvider(
            LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Text(
                text = s.loadingTip,
                color = BoneText.copy(alpha = 0.68f),
                fontFamily = ArabicBodyFont,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 560.dp)
                    .padding(bottom = 8.dp)
            )
        }
    }
}

/**
 * Dramatic Pure-Black 5-Day Survival Transition Overlay shown when the player wakes up on Days 2..5.
 */
@Composable
fun DayTransitionOverlay(
    lang: GameLanguage,
    day: Int,
    caughtByName: String,
    onContinue: () -> Unit
) {
    val clampedDay = day.coerceIn(1, 5)
    val isFinalDay = clampedDay >= 5
    val heading = GameWorldLocalization.dayHeading(lang, clampedDay)
    val subtitle = GameWorldLocalization.dayTransitionSubtitle(lang, clampedDay, caughtByName)
    val tapHint = GameWorldLocalization.dayContinueHint(lang)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onContinue)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp)
            .testTag("day_transition_screen")
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "NOSFERATO: LAST DELIVERY",
                color = AntiqueGold.copy(alpha = 0.55f),
                fontFamily = GothicDisplayFont,
                fontSize = 12.sp,
                letterSpacing = 4.sp,
                textAlign = TextAlign.Center
            )

            // 5-Day Survival Progress Pips
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (d in 1..5) {
                    val past = d < clampedDay
                    val current = d == clampedDay
                    Box(
                        modifier = Modifier
                            .size(if (current) 16.dp else 11.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    current && isFinalDay -> CrimsonBright
                                    current -> AntiqueGold
                                    past -> CrimsonAccent.copy(alpha = 0.7f)
                                    else -> Color.White.copy(alpha = 0.16f)
                                }
                            )
                            .border(
                                width = if (current) 2.dp else 1.dp,
                                color = if (current) BoneText else Color.White.copy(alpha = 0.28f),
                                shape = CircleShape
                            )
                    )
                }
            }

            Text(
                text = heading,
                color = if (isFinalDay) Color(0xFFFF5263) else AntiqueGold,
                fontFamily = if (lang == GameLanguage.EN) GothicTitleFont else ArabicBodyFont,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = if (lang == GameLanguage.EN) 3.sp else 0.5.sp,
                textAlign = TextAlign.Center
            )

            CompositionLocalProvider(
                LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Text(
                    text = subtitle,
                    color = BoneText.copy(alpha = 0.88f),
                    fontFamily = ArabicBodyFont,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = tapHint,
                color = AntiqueGold.copy(alpha = 0.78f),
                fontFamily = ArabicBodyFont,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Full 16-Language Picker Modal accessible from Title Screen, Lobby Top Bar, and Settings.
 */
@Composable
fun LanguagePickerModal(
    currentLanguage: GameLanguage,
    onSelect: (GameLanguage) -> Unit,
    onClose: () -> Unit
) {
    val s = GameStrings.of(currentLanguage)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (currentLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xDD050409))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelDark)
                    .border(1.5.dp, AntiqueGold.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = s.chooseLanguage,
                            tint = AntiqueGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = s.chooseLanguage,
                            color = AntiqueGold,
                            fontFamily = ArabicBodyFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "${GameLanguage.entries.size}",
                        color = BoneText.copy(alpha = 0.55f),
                        fontFamily = GothicDisplayFont,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // 2-Column Scrollable Grid of all 16 Languages
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val pairs = GameLanguage.entries.chunked(2)
                    pairs.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { item ->
                                val active = item == currentLanguage
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("lang_option_${item.code}")
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) Color(0xFF4E1B24) else Color(0xFF171420))
                                        .border(
                                            width = if (active) 1.6.dp else 1.dp,
                                            color = if (active) AntiqueGold else Color.White.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            onSelect(item)
                                            onClose()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.nativeName,
                                            color = if (active) AntiqueGold else BoneText,
                                            fontFamily = ArabicBodyFont,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.englishName,
                                            color = BoneText.copy(alpha = 0.58f),
                                            fontFamily = ArabicBodyFont,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (active) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = AntiqueGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("close_language_button")
                ) {
                    Text(s.close, fontFamily = ArabicBodyFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EndingBadge(title: String, unlocked: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (unlocked) Color(0xCC214A34) else Color(0xBB16131E))
            .border(1.dp, if (unlocked) Color(0xFF7BE8A6) else Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = if (unlocked) "✓ $title" else "🔒 $title",
            color = if (unlocked) Color(0xFFA7FFCA) else Color.White.copy(alpha = 0.65f),
            fontFamily = ArabicBodyFont,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun IntroOverlay(
    lang: GameLanguage,
    subtitle: String,
    fadeBlack: Float = 0f,
    onSkip: () -> Unit
) {
    val s = GameStrings.of(lang)
    val clampedFade = fadeBlack.coerceIn(0f, 1f)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // PS1 widescreen cinematic letterbox bars
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(Color.Black)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(Color.Black)
            )

            // Bottom localized narration subtitle
            if (subtitle.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 34.dp)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xD808070D))
                        .border(1.dp, AntiqueGold.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = subtitle,
                        color = BoneText,
                        fontFamily = ArabicBodyFont,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Smooth fade-to-black during ambush blackout
            if (clampedFade > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = clampedFade))
                )
            }

            // Skip button always reachable in top corner
            OutlinedButton(
                onClick = onSkip,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 32.dp)
                    .height(48.dp)
                    .background(Color(0x9908060C), RoundedCornerShape(24.dp))
                    .testTag("skip_intro_button")
            ) {
                Text(s.skipIntro, color = AntiqueGold, fontFamily = ArabicBodyFont, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Enemy-Specific Final Death Cutscene Overlay (PS1 cinematic bars, impact flash, horror subtitle & blackout).
 */
@Composable
fun DeathCutsceneOverlay(
    lang: GameLanguage,
    cutscene: DeathCutsceneState
) {
    val flashAlpha = cutscene.flashAlpha.coerceIn(0f, 1f)
    val fadeBlack = cutscene.fadeBlack.coerceIn(0f, 1f)
    val flashColor = when (cutscene.kind) {
        DeathCutsceneKind.BOMB_EXECUTION -> Color(0xFFFFD8A8)
        DeathCutsceneKind.COOK_FEAST -> Color(0xFF9C0B16)
        DeathCutsceneKind.GIANT_SWALLOW -> Color(0xFF3A040A)
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("death_cutscene_overlay")
        ) {
            // PS1 widescreen cinematic letterbox bars
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color.Black)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color.Black)
            )

            // Bottom horror subtitle
            if (cutscene.subtitle.isNotBlank() && fadeBlack < 0.88f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 36.dp)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xDD110408))
                        .border(1.dp, CrimsonBright.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = cutscene.subtitle,
                        color = BoneText,
                        fontFamily = ArabicBodyFont,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Explosion / Cleaver impact flash
            if (flashAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(flashColor.copy(alpha = flashAlpha * 0.88f))
                )
            }

            // Final blackout fade before Game Over screen
            if (fadeBlack > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = fadeBlack))
                )
            }
        }
    }
}

@Composable
fun PauseMenuOverlay(
    lang: GameLanguage,
    onResume: () -> Unit,
    onSettings: () -> Unit,
    onReturnTitle: () -> Unit
) {
    val s = GameStrings.of(lang)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xBA06060A)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelDark)
                    .border(1.5.dp, AntiqueGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = s.pauseTitle,
                    color = AntiqueGold,
                    fontFamily = if (lang == GameLanguage.EN) GothicTitleFont else ArabicBodyFont,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button")
                ) {
                    Text(s.resume, fontFamily = ArabicBodyFont, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onSettings,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_settings_button")
                ) {
                    Text(s.settingsTitle, color = AntiqueGold, fontFamily = ArabicBodyFont, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onReturnTitle,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("return_title_button")
                ) {
                    Text(s.returnTitle, color = BoneText, fontFamily = ArabicBodyFont)
                }
            }
        }
    }
}

@Composable
fun InventoryAndRoutesModal(
    state: GameUiState,
    onClose: () -> Unit
) {
    val lang = state.settings.language
    val s = GameStrings.of(lang)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC06060B))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelDark)
                    .border(1.5.dp, AntiqueGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = s.inventoryTitle,
                    color = AntiqueGold,
                    fontFamily = ArabicBodyFont,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Text(
                    text = if (state.inventory.isEmpty()) {
                        s.emptyBag
                    } else {
                        "${s.bagItemsHeader}: " + state.inventory.joinToString(" • ") {
                            GameWorldLocalization.itemName(lang, it)
                        }
                    },
                    color = BoneText,
                    fontFamily = ArabicBodyFont,
                    fontSize = 13.sp
                )

                Text(
                    text = s.escapeRoutesHeader,
                    color = AntiqueGold.copy(alpha = 0.85f),
                    fontFamily = ArabicBodyFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                listOf(
                    EscapeEndingKind.MOUNTAIN,
                    EscapeEndingKind.MINE,
                    EscapeEndingKind.GENIE
                ).forEach { kind ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF17141F))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = GameWorldLocalization.escapeEndingTitle(lang, kind),
                            color = AntiqueGold,
                            fontFamily = ArabicBodyFont,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        GameWorldLocalization.escapeRouteMilestones(lang, kind, state.puzzle).forEach { (label, done) ->
                            Text(
                                text = (if (done) "✓ " else "○ ") + label,
                                color = if (done) Color(0xFF83F2B0) else BoneText.copy(alpha = 0.78f),
                                fontFamily = ArabicBodyFont,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("close_inventory_button")
                ) {
                    Text(s.close, fontFamily = ArabicBodyFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun NoteReaderModal(
    lang: GameLanguage,
    title: String,
    body: String,
    onClose: () -> Unit
) {
    val s = GameStrings.of(lang)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xCC06060A))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xF2221B14))
                    .border(2.dp, AntiqueGold, RoundedCornerShape(16.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, color = AntiqueGold, fontFamily = ArabicBodyFont, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(body, color = Color(0xFFF6EAD3), fontFamily = ArabicBodyFont, fontSize = 14.sp, lineHeight = 22.sp)
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("close_note_button")
                ) {
                    Text(s.close, fontFamily = ArabicBodyFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SettingsModal(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onOpenLanguage: () -> Unit,
    onClose: () -> Unit
) {
    val lang = settings.language
    val s = GameStrings.of(lang)

    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD006060B))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelDark)
                    .border(1.5.dp, AntiqueGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.settingsTitle,
                        color = AntiqueGold,
                        fontFamily = ArabicBodyFont,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_language_button")
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF28191E))
                            .border(1.dp, AntiqueGold.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenLanguage)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = s.theLanguage,
                            tint = AntiqueGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${s.theLanguage}: ${lang.nativeName}",
                            color = AntiqueGold,
                            fontFamily = ArabicBodyFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Graphics Quality
                Text(s.graphics, color = BoneText, fontFamily = ArabicBodyFont, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GraphicsQuality.entries.forEach { q ->
                        CompactOptionChip(
                            text = GameWorldLocalization.graphicsName(lang, q),
                            active = settings.graphicsQuality == q,
                            testTag = "modal_gfx_${q.name.lowercase()}",
                            modifier = Modifier.weight(1f),
                            onClick = { onUpdate { it.copy(graphicsQuality = q) } }
                        )
                    }
                }

                // Shaders + Frames (FPS)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.shaders, color = BoneText, fontFamily = ArabicBodyFont, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            (0..3).forEach { lvl ->
                                CompactOptionChip(
                                    text = GameWorldLocalization.shaderOptionLabel(lang, lvl),
                                    active = settings.shaderQuality == lvl,
                                    testTag = "modal_shader_$lvl",
                                    modifier = Modifier.weight(1f),
                                    onClick = { onUpdate { it.copy(shaderQuality = lvl) } }
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.framesFps, color = BoneText, fontFamily = ArabicBodyFont, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(30, 45, 60).forEach { fps ->
                                CompactOptionChip(
                                    text = "$fps",
                                    active = settings.targetFps == fps,
                                    testTag = "modal_fps_$fps",
                                    modifier = Modifier.weight(1f),
                                    onClick = { onUpdate { it.copy(targetFps = fps) } }
                                )
                            }
                        }
                    }
                }

                // Distance Culling (Off = disabled / zero disappearing objects)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = GameWorldLocalization.distanceCullingLabel(lang),
                        color = BoneText,
                        fontFamily = ArabicBodyFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0, 12, 18, 24, 32, 42).forEach { meters ->
                            CompactOptionChip(
                                text = GameWorldLocalization.distanceCullingOptionLabel(lang, meters),
                                active = settings.cullDistanceMeters == meters,
                                testTag = "modal_cull_$meters",
                                modifier = Modifier.weight(1f),
                                onClick = { onUpdate { it.copy(cullDistanceMeters = meters) } }
                            )
                        }
                    }
                }

                Text("${s.brightness}: ${(settings.brightness * 100).toInt()}%", color = BoneText, fontFamily = ArabicBodyFont, fontSize = 13.sp)
                Slider(
                    value = settings.brightness,
                    onValueChange = { v -> onUpdate { it.copy(brightness = v) } },
                    valueRange = 0.1f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = AntiqueGold, activeTrackColor = CrimsonAccent)
                )

                Text("${s.sensitivity}: ${(settings.lookSensitivity * 100).toInt()}%", color = BoneText, fontFamily = ArabicBodyFont, fontSize = 13.sp)
                Slider(
                    value = settings.lookSensitivity,
                    onValueChange = { v -> onUpdate { it.copy(lookSensitivity = v) } },
                    valueRange = 0.4f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = AntiqueGold, activeTrackColor = CrimsonAccent)
                )

                Text("${s.volume}: ${(settings.masterVolume * 100).toInt()}%", color = BoneText, fontFamily = ArabicBodyFont, fontSize = 13.sp)
                Slider(
                    value = settings.masterVolume,
                    onValueChange = { v -> onUpdate { it.copy(masterVolume = v, isMuted = false) } },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = AntiqueGold, activeTrackColor = CrimsonAccent)
                )

                Text(
                    "${GameWorldLocalization.musicVolumeLabel(lang)}: ${(settings.musicVolume * 100).toInt()}%",
                    color = BoneText,
                    fontFamily = ArabicBodyFont,
                    fontSize = 13.sp
                )
                Slider(
                    value = settings.musicVolume,
                    onValueChange = { v -> onUpdate { it.copy(musicVolume = v) } },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = AntiqueGold, activeTrackColor = CrimsonAccent)
                )

                Text(
                    "${GameWorldLocalization.sfxVolumeLabel(lang)}: ${(settings.sfxVolume * 100).toInt()}%",
                    color = BoneText,
                    fontFamily = ArabicBodyFont,
                    fontSize = 13.sp
                )
                Slider(
                    value = settings.sfxVolume,
                    onValueChange = { v -> onUpdate { it.copy(sfxVolume = v) } },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = AntiqueGold, activeTrackColor = CrimsonAccent)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = GameWorldLocalization.musicSettingLabel(lang),
                            color = BoneText,
                            fontFamily = ArabicBodyFont,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = GameWorldLocalization.musicSfxPreservedHint(lang),
                            color = BoneText.copy(alpha = 0.62f),
                            fontFamily = ArabicBodyFont,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = settings.musicEnabled,
                        onCheckedChange = { enabled -> onUpdate { it.copy(musicEnabled = enabled) } },
                        modifier = Modifier.testTag("settings_music_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = GameWorldLocalization.cuteSpiderLabel(lang),
                            color = Color(0xFFFFD6F0),
                            fontFamily = ArabicBodyFont,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = GameWorldLocalization.cuteSpiderHint(lang),
                            color = BoneText.copy(alpha = 0.65f),
                            fontFamily = ArabicBodyFont,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = settings.cuteSpiderMode,
                        onCheckedChange = { enabled -> onUpdate { it.copy(cuteSpiderMode = enabled) } },
                        modifier = Modifier.testTag("settings_cute_spider_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (settings.isMuted) s.muted else s.soundOn, color = BoneText, fontFamily = ArabicBodyFont, fontSize = 14.sp)
                    Switch(
                        checked = settings.isMuted,
                        onCheckedChange = { m -> onUpdate { it.copy(isMuted = m) } }
                    )
                }

                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("close_settings_button")
                ) {
                    Text(s.close, fontFamily = ArabicBodyFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun GameOverOverlay(
    lang: GameLanguage,
    caughtByName: String,
    onRetry: () -> Unit,
    onTitle: () -> Unit
) {
    val s = GameStrings.of(lang)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xE8160407)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelDark)
                    .border(2.dp, CrimsonAccent, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = s.gameOverTitle,
                    color = Color(0xFFFF4D58),
                    fontFamily = if (lang == GameLanguage.EN) GothicTitleFont else ArabicBodyFont,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${s.caughtByPrefix} $caughtByName",
                    color = BoneText,
                    fontFamily = ArabicBodyFont,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("retry_button")
                ) {
                    Text(s.tryAgain, fontFamily = ArabicBodyFont, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onTitle,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(s.returnTitle, color = AntiqueGold, fontFamily = ArabicBodyFont)
                }
            }
        }
    }
}

@Composable
fun EndingVictoryOverlay(
    lang: GameLanguage,
    ending: EscapeEndingKind,
    completedEndings: Set<EscapeEndingKind>,
    onPlayAgain: () -> Unit,
    onTitle: () -> Unit
) {
    val s = GameStrings.of(lang)
    val endingDesc = when (ending) {
        EscapeEndingKind.MOUNTAIN -> s.mountainEscapeDesc
        EscapeEndingKind.MINE -> s.mineEscapeDesc
        EscapeEndingKind.GENIE -> GameWorldLocalization.genieEscapeDesc(lang)
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xF0040B0C),
                        0.5f to Color(0xEB071115),
                        1.0f to Color(0xF504060A)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(18.dp))
                    .background(PanelDark)
                    .border(2.dp, AntiqueGold, RoundedCornerShape(18.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (BETA_010_ACTIVE) {
                        "${BETA_010_VERSION_LABEL.uppercase()} • ${GameWorldLocalization.beta010Subtitle(lang)}"
                    } else {
                        "BETA 1 • ${GameWorldLocalization.part2Title(lang)}"
                    },
                    color = Color(0xFF7BE8B4),
                    fontFamily = ArabicBodyFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${GameWorldLocalization.escapeEndingTitle(lang, ending)} — ${s.victoryTitle}",
                    color = Color(0xFF83F2B0),
                    fontFamily = ArabicBodyFont,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = endingDesc,
                    color = BoneText,
                    fontFamily = ArabicBodyFont,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = GameWorldLocalization.part2VictoryDesc(lang),
                    color = Color(0xFFBDF5DB),
                    fontFamily = ArabicBodyFont,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${s.endingsUnlocked}: ${completedEndings.size}/3",
                    color = AntiqueGold,
                    fontFamily = ArabicBodyFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF285943)),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("replay_other_ending_button")
                ) {
                    Text(
                        text = s.playAgain,
                        fontFamily = ArabicBodyFont,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onTitle,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(s.returnTitle, color = AntiqueGold, fontFamily = ArabicBodyFont)
                }
            }
        }
    }
}

/**
 * ALPHA 2 — PART 2: THE DARK FOREST cinematic intro overlay.
 * Triggered universally after escaping through ANY of the 3 Manor Endings (Mountain, Mine, or Genie).
 */
@Composable
fun Part2IntroOverlay(
    lang: GameLanguage,
    subtitle: String,
    fadeBlack: Float = 0f,
    onSkip: () -> Unit
) {
    val s = GameStrings.of(lang)
    val clampedFade = fadeBlack.coerceIn(0f, 1f)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("part2_intro_overlay")
        ) {
            // Widescreen horror letterbox bars
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color.Black)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(Color.Black)
            )

            // Top Part 2 Dark Forest title banner
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xC805110B))
                    .border(1.2.dp, Color(0xFF42F584).copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 18.dp, vertical = 7.dp)
            ) {
                Text(
                    text = GameWorldLocalization.part2Title(lang),
                    color = Color(0xFF8CFFAF),
                    fontFamily = ArabicBodyFont,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }

            // Bottom localized Part 2 forest narration subtitle
            if (subtitle.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 34.dp)
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xDD06100A))
                        .border(1.2.dp, Color(0xFF42F584).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = subtitle,
                        color = BoneText,
                        fontFamily = ArabicBodyFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (clampedFade > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = clampedFade))
                )
            }

            OutlinedButton(
                onClick = onSkip,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 32.dp)
                    .height(48.dp)
                    .background(Color(0xAA050F0A), RoundedCornerShape(24.dp))
                    .testTag("skip_part2_intro_button")
            ) {
                Text(s.skipIntro, color = Color(0xFF8CFFAF), fontFamily = ArabicBodyFont, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * ALPHA 2 — PART 2: THE DARK FOREST Defeat Overlay (when spectral Nosferatu ghosts deplete player HP to 0).
 * Allows instant retry directly in the Dark Forest without replaying the entire manor!
 */
@Composable
fun Part2GameOverOverlay(
    lang: GameLanguage,
    onRetryForest: () -> Unit,
    onTitle: () -> Unit
) {
    val s = GameStrings.of(lang)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xEE06140A),
                        0.5f to Color(0xF00B0509),
                        1.0f to Color(0xF6040307)
                    )
                )
                .testTag("part2_game_over_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 430.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(PanelDark)
                    .border(2.dp, Color(0xFF42F584).copy(alpha = 0.72f), RoundedCornerShape(18.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = GameWorldLocalization.part2Title(lang),
                    color = Color(0xFF7BE8B4),
                    fontFamily = ArabicBodyFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = GameWorldLocalization.part2GameOverTitle(lang),
                    color = Color(0xFFFF5263),
                    fontFamily = ArabicBodyFont,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = GameWorldLocalization.part2IntroSubtitle(lang),
                    color = BoneText.copy(alpha = 0.85f),
                    fontFamily = ArabicBodyFont,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRetryForest,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .border(1.2.dp, AntiqueGold.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .testTag("retry_part2_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = s.tryAgain,
                        tint = BoneText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(s.tryAgain, fontFamily = ArabicBodyFont, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onTitle,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(s.returnTitle, color = AntiqueGold, fontFamily = ArabicBodyFont)
                }
            }
        }
    }
}
