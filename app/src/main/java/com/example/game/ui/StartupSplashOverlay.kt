package com.example.game.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R

// Exact corner pixel color sampled from logo_ali09ccx.jpg (srgb(10,45,101)) for a seamless full-bleed backdrop
private val AliLogoNavy = Color(0xFF0A2D65)

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Sequential cold-start splash overlay:
 * 1. Google AI Studio logo fades in on pure black, holds, and fades out.
 * 2. Ali09ccx logo fades in on seamless deep navy (#0A2D65), holds, and fades out.
 * 3. Overlay dissolves smoothly into the live 3D Title Menu underneath.
 * Tapping anywhere skips cleanly to the Title Menu.
 */
@Composable
fun StartupSplashOverlay(
    onFinished: () -> Unit
) {
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    val totalDurationSec = 5.75f

    LaunchedEffect(Unit) {
        val startNs = withFrameNanos { it }
        while (true) {
            val nowNs = withFrameNanos { it }
            val sec = ((nowNs - startNs) / 1_000_000_000f).coerceAtLeast(0f)
            elapsedSec = sec
            if (sec >= totalDurationSec) {
                onFinished()
                break
            }
        }
    }

    // Stage 0: Google AI Studio (0.00s -> 2.55s)
    val aiIn = smoothstep(0.05f, 0.65f, elapsedSec)
    val aiOut = 1f - smoothstep(1.90f, 2.50f, elapsedSec)
    val aiAlpha = (aiIn * aiOut).coerceIn(0f, 1f)
    val aiScale = 0.96f + 0.04f * aiIn

    // Stage 1: Ali09ccx (2.55s -> 5.25s)
    val aliBgIn = smoothstep(2.40f, 2.85f, elapsedSec)
    val aliBgOut = 1f - smoothstep(4.65f, 5.20f, elapsedSec)
    val aliBgMix = (aliBgIn * aliBgOut).coerceIn(0f, 1f)

    val aliIn = smoothstep(2.60f, 3.20f, elapsedSec)
    val aliOut = 1f - smoothstep(4.55f, 5.15f, elapsedSec)
    val aliAlpha = (aliIn * aliOut).coerceIn(0f, 1f)
    val aliScale = 0.95f + 0.05f * aliIn

    // Stage 2: Smooth dissolve into live 3D Title Menu (5.20s -> 5.75s)
    val overlayAlpha = 1f - smoothstep(5.20f, totalDurationSec, elapsedSec)

    val backdropColor = lerp(Color.Black, AliLogoNavy, aliBgMix)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha }
            .background(backdropColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .testTag("startup_splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        if (aiAlpha > 0.005f) {
            Image(
                painter = painterResource(id = R.drawable.logo_ai_studio),
                contentDescription = stringResource(id = R.string.splash_ai_studio_cd),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        alpha = aiAlpha
                        scaleX = aiScale
                        scaleY = aiScale
                    }
            )
        }

        if (aliAlpha > 0.005f) {
            Image(
                painter = painterResource(id = R.drawable.logo_ali09ccx),
                contentDescription = stringResource(id = R.string.splash_ali09ccx_cd),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .widthIn(max = 420.dp)
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        alpha = aliAlpha
                        scaleX = aliScale
                        scaleY = aliScale
                    }
            )
        }
    }
}
