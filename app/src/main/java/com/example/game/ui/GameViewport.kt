package com.example.game.ui

import android.opengl.GLSurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.model.GraphicsQuality
import com.example.game.render.ManorGlRenderer
import com.example.game.render.RenderSceneSnapshot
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
    captureProgress: Float? = null,
    modifier: Modifier = Modifier
) {
    val renderer = remember { ManorGlRenderer(snapshotProvider) }
    val latestSensitivity by rememberUpdatedState(lookSensitivity)
    val latestOnLookDrag by rememberUpdatedState(onLookDrag)

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // True multi-touch look surface: tracks any free unconsumed finger cleanly without colliding with left joystick
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var activeLookPointerId: PointerId? = null
                        var lastPos = Offset.Zero
                        while (true) {
                            val event = awaitPointerEvent()
                            val active = activeLookPointerId?.let { id ->
                                event.changes.firstOrNull { it.id == id }
                            }
                            if (active != null && active.pressed) {
                                if (!active.isConsumed) {
                                    val delta = active.position - lastPos
                                    lastPos = active.position
                                    active.consume()
                                    val dx = delta.x.coerceIn(-85f, 85f)
                                    val dy = delta.y.coerceIn(-85f, 85f)
                                    if (dx != 0f || dy != 0f) {
                                        val sens = latestSensitivity
                                        latestOnLookDrag(dx * 0.0046f * sens, -dy * 0.0030f * sens)
                                    }
                                } else {
                                    activeLookPointerId = null
                                }
                            } else {
                                activeLookPointerId = null
                                val nextDown = event.changes.firstOrNull {
                                    it.pressed && !it.isConsumed && it.changedToDownIgnoreConsumed()
                                } ?: event.changes.firstOrNull { it.pressed && !it.isConsumed }
                                if (nextDown != null) {
                                    activeLookPointerId = nextDown.id
                                    lastPos = nextDown.position
                                    nextDown.consume()
                                }
                            }
                        }
                    }
                }
        )

        // Subtle PS1 CRT scanlines, readable vignette, proximity danger pulse, capture blood vignette, & bat distortion
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (graphicsQuality == GraphicsQuality.HIGH) {
                val step = 6f
                var y = 0f
                while (y < size.height) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.04f),
                        topLeft = Offset(0f, y),
                        size = Size(size.width, 1.2f)
                    )
                    y += step
                }
            }

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = if (isHiding) 0.78f else 0.34f)
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = maxOf(size.width, size.height) * 0.76f
                )
            )

            if (dangerLevel > 0.05f || captureProgress != null) {
                val pulse = if (captureProgress != null) 1.0f else (sin(timeSec * 8f) * 0.3f + 0.7f) * dangerLevel
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF9E111B).copy(alpha = (0.52f * pulse).coerceIn(0f, 0.68f))
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = maxOf(size.width, size.height) * 0.68f
                    )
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
                for (i in 0..12) {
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
}
