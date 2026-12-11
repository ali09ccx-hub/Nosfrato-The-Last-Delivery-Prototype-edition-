package com.example.game.ui

import android.opengl.GLSurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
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
    modifier: Modifier = Modifier
) {
    val renderer = remember { ManorGlRenderer(snapshotProvider) }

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

        // Responsive touch-look surface across the viewport
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onLookDrag(dragAmount.x * 0.0052f, -dragAmount.y * 0.0042f)
                    }
                }
        )

        // Subtle PS1 CRT scanlines, readable vignette, proximity danger pulse, & bat distortion
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 6f
            var y = 0f
            while (y < size.height) {
                drawRect(
                    color = Color.Black.copy(alpha = 0.08f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width, 1.5f)
                )
                y += step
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

            // Danger heartbeat crimson pulse when Nosferatu / Servant is chasing nearby
            if (dangerLevel > 0.05f) {
                val pulse = (sin(timeSec * 8f) * 0.3f + 0.7f) * dangerLevel
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF9E111B).copy(alpha = (0.48f * pulse).coerceIn(0f, 0.55f))
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = maxOf(size.width, size.height) * 0.70f
                    )
                )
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
