package com.example.game.ui

import android.opengl.GLSurfaceView
import android.os.Build
import android.view.MotionEvent
import android.view.PointerIcon as AndroidPointerIcon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.model.GraphicsQuality
import com.example.game.render.ManorGlRenderer
import com.example.game.render.RenderSceneSnapshot
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameViewport(
    snapshotProvider: () -> RenderSceneSnapshot,
    onLookDrag: (deltaYaw: Float, deltaPitch: Float) -> Unit,
    batDisruptionTimer: Float,
    dangerLevel: Float,
    timeSec: Float,
    isHiding: Boolean,
    lookSensitivity: Float = 1.0f,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    resolutionIndex: Int = 1,
    captureProgress: Float? = null,
    onPrimaryMouseClick: () -> Unit = {},
    onSecondaryMouseClick: () -> Unit = {},
    mouseHoverLookEnabled: Boolean = false,
    onToggleMouseHoverLook: () -> Unit = {},
    pointerCaptureEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val appContext = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { ManorGlRenderer(appContext, snapshotProvider) }
    val latestSensitivity by rememberUpdatedState(lookSensitivity)
    val latestOnLookDrag by rememberUpdatedState(onLookDrag)
    val latestOnPrimaryClick by rememberUpdatedState(onPrimaryMouseClick)
    val latestOnSecondaryClick by rememberUpdatedState(onSecondaryMouseClick)
    val latestHoverLook by rememberUpdatedState(mouseHoverLookEnabled)
    val latestToggleHover by rememberUpdatedState(onToggleMouseHoverLook)
    val latestPointerCapture by rememberUpdatedState(pointerCaptureEnabled)
    var surfaceW by remember { mutableIntStateOf(0) }
    var surfaceH by remember { mutableIntStateOf(0) }
    var glSurfaceViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    val activeComposePointerIcon = remember(appContext, pointerCaptureEnabled) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val iconType = if (pointerCaptureEnabled) {
                AndroidPointerIcon.TYPE_NULL
            } else {
                AndroidPointerIcon.TYPE_ARROW
            }
            PointerIcon(AndroidPointerIcon.getSystemIcon(appContext, iconType))
        } else {
            PointerIcon.Default
        }
    }

    DisposableEffect(lifecycleOwner, glSurfaceViewRef, renderer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glSurfaceViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        glSurfaceViewRef?.let { view ->
                            if (view.hasPointerCapture()) view.releasePointerCapture()
                        }
                    }
                    glSurfaceViewRef?.onPause()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                glSurfaceViewRef?.let { view ->
                    if (view.hasPointerCapture()) view.releasePointerCapture()
                }
            }
            lifecycleOwner.lifecycle.removeObserver(observer)
            renderer.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { sz ->
                if (sz.width > 0 && sz.height > 0) {
                    surfaceW = sz.width
                    surfaceH = sz.height
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    isFocusable = true
                    isFocusableInTouchMode = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        setOnCapturedPointerListener { _, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_HOVER_MOVE -> {
                                    val dx = event.x
                                    val dy = event.y
                                    if (abs(dx) <= 260f && abs(dy) <= 260f && (dx != 0f || dy != 0f)) {
                                        val sens = latestSensitivity
                                        latestOnLookDrag(dx * 0.0044f * sens, -dy * 0.0030f * sens)
                                    }
                                    true
                                }
                                MotionEvent.ACTION_BUTTON_PRESS -> {
                                    when (event.actionButton) {
                                        MotionEvent.BUTTON_PRIMARY -> latestOnPrimaryClick()
                                        MotionEvent.BUTTON_SECONDARY -> latestOnSecondaryClick()
                                        MotionEvent.BUTTON_TERTIARY -> latestToggleHover()
                                    }
                                    true
                                }
                                MotionEvent.ACTION_DOWN -> {
                                    if (event.buttonState == 0) {
                                        latestOnPrimaryClick()
                                    }
                                    true
                                }
                                else -> false
                            }
                        }
                    }
                    glSurfaceViewRef = this
                }
            },
            update = { glView ->
                // Apply user-selected resolution (960x540, 1280x720, 1600x900, 1920x1080), capped cleanly to native view size
                if (surfaceW > 0 && surfaceH > 0) {
                    val requestedLongEdge = when (resolutionIndex.coerceIn(0, 3)) {
                        0 -> 960
                        1 -> 1280
                        2 -> 1600
                        else -> 1920
                    }
                    val qualLongEdge = when (graphicsQuality) {
                        GraphicsQuality.HIGH -> 1920
                        GraphicsQuality.STANDARD -> 1440
                        GraphicsQuality.PERFORMANCE -> 1120
                    }
                    val maxLongEdge = minOf(requestedLongEdge, qualLongEdge)
                    val longEdge = maxOf(surfaceW, surfaceH)
                    if (longEdge <= maxLongEdge) {
                        if (glView.tag != -1) {
                            glView.tag = -1
                            glView.holder.setSizeFromLayout()
                        }
                    } else {
                        val scale = maxLongEdge.toFloat() / longEdge.toFloat()
                        val targetW = (surfaceW * scale).roundToInt().coerceAtLeast(640)
                        val targetH = (surfaceH * scale).roundToInt().coerceAtLeast(360)
                        val key = targetW * 10000 + targetH
                        if (glView.tag != key) {
                            glView.tag = key
                            glView.holder.setFixedSize(targetW, targetH)
                        }
                    }
                }

                // Toggle mouse cursor visibility & hardware Pointer Capture cleanly between Gameplay and Menus
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    val iconType = if (pointerCaptureEnabled) {
                        AndroidPointerIcon.TYPE_NULL
                    } else {
                        AndroidPointerIcon.TYPE_ARROW
                    }
                    glView.pointerIcon = AndroidPointerIcon.getSystemIcon(glView.context, iconType)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (pointerCaptureEnabled) {
                        if (!glView.hasFocus()) glView.requestFocus()
                        if (glView.hasWindowFocus() && !glView.hasPointerCapture()) {
                            runCatching { glView.requestPointerCapture() }
                        }
                    } else {
                        if (glView.hasPointerCapture()) {
                            runCatching { glView.releasePointerCapture() }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Unified multi-touch & PC mouse look/action surface (supports touch drag, mouse drag, hover-look fallback & right-click)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerHoverIcon(activeComposePointerIcon)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var activeLookPointerId: PointerId? = null
                        var lastPos = Offset.Zero
                        var downPos = Offset.Zero
                        var movedDist = 0f
                        var wasMousePointer = false
                        var lastHoverPos: Offset? = null
                        var prevSecondaryDown = false
                        var prevTertiaryDown = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val firstChange = event.changes.firstOrNull()

                            // Handle mouse secondary (right-click interact/attack) & tertiary (middle-click hover toggle)
                            if (firstChange?.type == PointerType.Mouse) {
                                val secDown = event.buttons.isSecondaryPressed
                                if (secDown && !prevSecondaryDown) {
                                    latestOnSecondaryClick()
                                }
                                prevSecondaryDown = secDown

                                val tertDown = event.buttons.isTertiaryPressed
                                if (tertDown && !prevTertiaryDown) {
                                    latestToggleHover()
                                }
                                prevTertiaryDown = tertDown

                                // During gameplay, look follows mouse automatically even if host stream lacks hardware pointer capture
                                if (event.type == PointerEventType.Move && activeLookPointerId == null) {
                                    val pos = firstChange.position
                                    val prevH = lastHoverPos
                                    lastHoverPos = pos
                                    val viewCaptured = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        glSurfaceViewRef?.hasPointerCapture() == true
                                    } else {
                                        false
                                    }
                                    if (!viewCaptured && (latestPointerCapture || latestHoverLook) && prevH != null && !firstChange.isConsumed) {
                                        val delta = pos - prevH
                                        if (abs(delta.x) <= 95f && abs(delta.y) <= 95f) {
                                            val sens = latestSensitivity
                                            latestOnLookDrag(delta.x * 0.0048f * sens, -delta.y * 0.0032f * sens)
                                        }
                                    }
                                    continue
                                } else if (event.type == PointerEventType.Exit) {
                                    lastHoverPos = null
                                }
                            }

                            val active = activeLookPointerId?.let { id ->
                                event.changes.firstOrNull { it.id == id }
                            }
                            if (active != null && active.pressed) {
                                if (!active.isConsumed) {
                                    val delta = active.position - lastPos
                                    lastPos = active.position
                                    lastHoverPos = active.position
                                    movedDist += hypot(delta.x, delta.y)
                                    active.consume()
                                    if (abs(delta.x) <= 130f && abs(delta.y) <= 130f) {
                                        val dx = delta.x.coerceIn(-85f, 85f)
                                        val dy = delta.y.coerceIn(-85f, 85f)
                                        if (dx != 0f || dy != 0f) {
                                            val sens = latestSensitivity
                                            latestOnLookDrag(dx * 0.0046f * sens, -dy * 0.0030f * sens)
                                        }
                                    }
                                } else {
                                    activeLookPointerId = null
                                }
                            } else {
                                if (active != null && active.changedToUpIgnoreConsumed()) {
                                    val totalShift = hypot(active.position.x - downPos.x, active.position.y - downPos.y)
                                    if (wasMousePointer && totalShift < 12f && movedDist < 14f) {
                                        latestOnPrimaryClick()
                                    }
                                }
                                activeLookPointerId = null
                                val nextDown = event.changes.firstOrNull {
                                    it.pressed && !it.isConsumed && it.changedToDownIgnoreConsumed()
                                }
                                if (nextDown != null) {
                                    // Clicking into gameplay re-acquires hardware pointer capture if available
                                    if (latestPointerCapture && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        glSurfaceViewRef?.let { view ->
                                            if (!view.hasFocus()) view.requestFocus()
                                            if (view.hasWindowFocus() && !view.hasPointerCapture()) {
                                                runCatching { view.requestPointerCapture() }
                                            }
                                        }
                                    }
                                    activeLookPointerId = nextDown.id
                                    lastPos = nextDown.position
                                    downPos = nextDown.position
                                    lastHoverPos = nextDown.position
                                    movedDist = 0f
                                    wasMousePointer = nextDown.type == PointerType.Mouse
                                    nextDown.consume()
                                }
                            }
                        }
                    }
                }
        )

        // Cached lightweight atmospheric vignette & conditional horror overlays (zero scanline loop, zero per-frame brush allocations!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val maxDim = maxOf(size.width, size.height)
                    val normalVignette = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.34f)),
                        center = center,
                        radius = maxDim * 0.76f
                    )
                    val hidingVignette = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                        center = center,
                        radius = maxDim * 0.76f
                    )
                    val dangerBrush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0xFF9E111B)),
                        center = center,
                        radius = maxDim * 0.68f
                    )

                    onDrawBehind {
                        drawRect(brush = if (isHiding) hidingVignette else normalVignette)

                        if (dangerLevel > 0.05f || captureProgress != null) {
                            val pulse = if (captureProgress != null) 1.0f else (sin(timeSec * 8f) * 0.3f + 0.7f) * dangerLevel
                            drawRect(
                                brush = dangerBrush,
                                alpha = (0.52f * pulse).coerceIn(0f, 0.68f)
                            )
                        }

                        if (captureProgress != null) {
                            val blackout = ((captureProgress - 0.68f) / 0.32f).coerceIn(0f, 1f)
                            if (blackout > 0f) {
                                drawRect(Color.Black.copy(alpha = blackout))
                            }
                        }

                        if (isHiding) {
                            drawRect(Color.Black.copy(alpha = 0.68f), Offset.Zero, Size(size.width * 0.32f, size.height))
                            drawRect(Color.Black.copy(alpha = 0.68f), Offset(size.width * 0.68f, 0f), Size(size.width * 0.32f, size.height))
                        }

                        if (batDisruptionTimer > 0f) {
                            val intensity = (batDisruptionTimer / 2.6f).coerceIn(0.2f, 1f)
                            drawRect(Color(0xFF280812).copy(alpha = 0.28f * intensity))
                            for (i in 0..8) {
                                val bx = ((sin(timeSec * 9f + i * 1.7f) * 0.5f + 0.5f) * size.width)
                                val by = ((sin(timeSec * 13f + i * 2.3f) * 0.5f + 0.5f) * size.height)
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.62f * intensity),
                                    topLeft = Offset(bx - 34f, by - 9f),
                                    size = Size(68f, 16f)
                                )
                            }
                        }
                    }
                }
        )
    }
}
