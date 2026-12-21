package com.example.game.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.R
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class TextureKind {
    STONE_WALL,
    BASEMENT_FLOOR,
    WOOD_FLOOR,
    KITCHEN_TILE,
    GARDEN_GRASS,
    DARK_WOOD,
    ORNATE_DOOR,
    IRON_BARS,
    CEILING_STONE,
    PANEL_METAL,
    HAZARD_WIRE,
    CARPET_CRIMSON,
    GOTHIC_PORTRAIT,
    BOOKSHELF,
    DEAD_BARK,
    TORCH_FLAME,
    BONE,
    VAMPIRE_COAT,
    VAMPIRE_SKIN,
    VAMPIRE_HAIR,
    SERVANT_GARB,
    SERVANT_SKIN,
    SERVANT_HAIR,
    EYE_SCLERA,
    EYE_CRIMSON,
    EYE_AMBER,
    FABRIC_LINEN,
    PLAYER_SKIN,
    PLAYER_SLEEVE,
    GOLD_BRASS,
    RUSTED_IRON,
    ITEM_GOLD,
    ITEM_RED,
    ITEM_CYAN,
    PARCEL_BOX,
    SKYBOX_NIGHT,
    SKY_CLOUDS,
    MOON_REALISTIC,
    STAINED_GLASS_WINDOW,
    MOONLIGHT_BEAM,
    BARREL_WOOD,
    MOUNTAIN_ROCK,
    LAB_TILE,
    MINE_ROCK,
    SAFE_METAL,
    ALPHA2_SIGN_TEX,
    COOK_APRON,
    SCIENTIST_COAT,
    GIANT_SKIN,
    PRISON_WALL,
    PALACE_WALLPAPER,
    ROYAL_WALL,
    KITCHEN_WALL,
    LIBRARY_WALL,
    CONTACT_SHADOW,
    YELLOW_MAZE_WALL,
    YELLOW_MAZE_FLOOR,
    FOREST_GROUND,
    STATUE_STONE,
    GENIE_AURA,
    GHOST_GREEN,
    SPIDER_DARK,
    SPIDER_CUTE,
    BETA_SIGN_TEX,
    PORCELAIN_TILE,
    GUESTHOUSE_WALL,
    CRT_MONITOR_SCREEN,
    GENERATOR_STEEL,
    ARCHIVE_WOOD,
    CRYPT_STONE
}

object Ps1Textures {
    fun isAlphaCutout(kind: TextureKind): Boolean = kind == TextureKind.IRON_BARS ||
        kind == TextureKind.SKY_CLOUDS ||
        kind == TextureKind.MOONLIGHT_BEAM ||
        kind == TextureKind.MOON_REALISTIC ||
        kind == TextureKind.TORCH_FLAME ||
        kind == TextureKind.CONTACT_SHADOW

    fun shouldClampEdges(kind: TextureKind): Boolean = kind == TextureKind.MOONLIGHT_BEAM ||
        kind == TextureKind.MOON_REALISTIC ||
        kind == TextureKind.STAINED_GLASS_WINDOW ||
        kind == TextureKind.SKYBOX_NIGHT ||
        kind == TextureKind.CONTACT_SHADOW

    fun loadAllTextures(context: Context? = null): Map<TextureKind, Int> {
        val map = mutableMapOf<TextureKind, Int>()
        TextureKind.entries.forEach { kind ->
            val bmp = loadOrGenerateBitmap(context, kind)
            val texId = uploadTexture(bmp, cutoutAlpha = isAlphaCutout(kind), clampToEdge = shouldClampEdges(kind))
            bmp.recycle()
            map[kind] = texId
        }
        return map
    }

    /**
     * Loads lightweight 64x64 / 32x32 procedural textures synchronously on GL creation (<18ms total)
     * so the very first frame appears instantly without an APK cold-start black screen.
     */
    fun loadFastInitialTextures(): Map<TextureKind, Int> {
        val map = mutableMapOf<TextureKind, Int>()
        TextureKind.entries.forEach { kind ->
            val bmp = generateBitmap(kind, fastPreview = true)
            val texId = uploadTexture(bmp, cutoutAlpha = isAlphaCutout(kind), clampToEdge = shouldClampEdges(kind))
            bmp.recycle()
            map[kind] = texId
        }
        return map
    }

    fun prioritizeUpgradeOrder(): List<TextureKind> {
        val priority = listOf(
            TextureKind.GARDEN_GRASS,
            TextureKind.STONE_WALL,
            TextureKind.WOOD_FLOOR,
            TextureKind.CARPET_CRIMSON,
            TextureKind.ORNATE_DOOR,
            TextureKind.DARK_WOOD,
            TextureKind.STATUE_STONE,
            TextureKind.GOLD_BRASS,
            TextureKind.VAMPIRE_COAT,
            TextureKind.VAMPIRE_SKIN,
            TextureKind.VAMPIRE_HAIR,
            TextureKind.SERVANT_GARB,
            TextureKind.SERVANT_SKIN,
            TextureKind.PALACE_WALLPAPER,
            TextureKind.ROYAL_WALL,
            TextureKind.GOTHIC_PORTRAIT,
            TextureKind.STAINED_GLASS_WINDOW,
            TextureKind.CEILING_STONE,
            TextureKind.MOUNTAIN_ROCK,
            TextureKind.DEAD_BARK,
            TextureKind.GUESTHOUSE_WALL,
            TextureKind.GENERATOR_STEEL,
            TextureKind.PORCELAIN_TILE,
            TextureKind.CRYPT_STONE
        )
        val prioritySet = priority.toSet()
        return priority + TextureKind.entries.filter { it !in prioritySet }
    }

    fun generateFullResBitmap(context: Context?, kind: TextureKind): Bitmap =
        loadOrGenerateBitmap(context, kind)

    fun upgradeTextureData(texId: Int, kind: TextureKind, bitmap: Bitmap) {
        val cutoutAlpha = isAlphaCutout(kind)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        if (!cutoutAlpha) {
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        }
        bitmap.recycle()
    }

    private fun loadOrGenerateBitmap(context: Context?, kind: TextureKind): Bitmap {
        if (kind == TextureKind.SKYBOX_NIGHT && context != null) {
            try {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = BitmapFactory.decodeResource(
                    context.resources,
                    R.drawable.img_skybox_night_1797168480533,
                    opts
                )
                if (decoded != null) {
                    val scaled = Bitmap.createScaledBitmap(decoded, 1024, 512, true)
                    if (scaled !== decoded) decoded.recycle()
                    val mutable = if (scaled.isMutable) scaled else {
                        val copy = scaled.copy(Bitmap.Config.ARGB_8888, true)
                        scaled.recycle()
                        copy
                    }
                    // Smoothly paint out the oversized baked-in moon so our properly scaled 3D moon disc shines cleanly
                    removeOversizedBakedMoon(mutable)
                    return mutable
                }
            } catch (_: Throwable) {
                // Fall back to procedural starry night skybox if resource decode fails
            }
        }
        return generateBitmap(kind, fastPreview = false)
    }

    private fun removeOversizedBakedMoon(bmp: Bitmap) {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        // Oversized baked moon center in img_skybox_night_1797168480533 is around (0.633, 0.295)
        val cx = w * 0.633f
        val cy = h * 0.295f
        val rx = w * 0.135f
        val ry = h * 0.225f
        val xStart = (cx - rx).toInt().coerceAtLeast(0)
        val xEnd = (cx + rx).toInt().coerceAtMost(w - 1)
        val yStart = (cy - ry).toInt().coerceAtLeast(0)
        val yEnd = (cy + ry).toInt().coerceAtMost(h - 1)
        val srcShiftX = (w * 0.36f).toInt()
        for (py in yStart..yEnd) {
            val ny = (py - cy) / ry
            for (px in xStart..xEnd) {
                val nx = (px - cx) / rx
                val dist = sqrt(nx * nx + ny * ny)
                if (dist >= 1.0f) continue
                // Smoothstep weight: 1.0 inside core (dist <= 0.58), smoothly fading to 0.0 at dist == 1.0
                val t = ((1.0f - dist) / 0.42f).coerceIn(0f, 1f)
                val blend = t * t * (3f - 2f * t)
                val sx = (px - srcShiftX + w) % w
                val dstIdx = py * w + px
                val srcPx = pixels[py * w + sx]
                val dstPx = pixels[dstIdx]
                val sr = (srcPx shr 16) and 0xFF
                val sg = (srcPx shr 8) and 0xFF
                val sb = srcPx and 0xFF
                val dr = (dstPx shr 16) and 0xFF
                val dg = (dstPx shr 8) and 0xFF
                val db = dstPx and 0xFF
                val r = (dr + (sr - dr) * blend).toInt().coerceIn(0, 255)
                val g = (dg + (sg - dg) * blend).toInt().coerceIn(0, 255)
                val b = (db + (sb - db) * blend).toInt().coerceIn(0, 255)
                pixels[dstIdx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun uploadTexture(bitmap: Bitmap, cutoutAlpha: Boolean, clampToEdge: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        if (cutoutAlpha) {
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        } else {
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        }
        val wrap = if (clampToEdge) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        if (!cutoutAlpha) {
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        }
        return id
    }

    private fun generateBitmap(kind: TextureKind, fastPreview: Boolean = false): Bitmap {
        val isHiRes = when (kind) {
            TextureKind.CONTACT_SHADOW,
            TextureKind.TORCH_FLAME,
            TextureKind.MOONLIGHT_BEAM,
            TextureKind.ALPHA2_SIGN_TEX,
            TextureKind.BETA_SIGN_TEX,
            TextureKind.ITEM_GOLD,
            TextureKind.ITEM_RED,
            TextureKind.ITEM_CYAN -> false
            else -> true
        }
        val size = if (isHiRes) 512 else 256
        val targetSize = if (fastPreview) {
            if (isHiRes) 64 else 32
        } else {
            size
        }
        val stepScale = size / targetSize
        val bmp = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(targetSize * targetSize)
        var rngState = kind.ordinal * 104729 + 7919

        for (py in 0 until targetSize) {
            val y = py * stepScale
            val sy = if (isHiRes) y shr 1 else y
            val rowOff = py * targetSize
            for (px in 0 until targetSize) {
                val x = px * stepScale
                val sx = if (isHiRes) x shr 1 else x
                rngState = rngState * 1664525 + 1013904223
                val n = ((rngState ushr 16) and 15) - 7
                val fineN = ((rngState ushr 24) and 7) - 3
                val smoothNoise = (sin(x * 0.058 + y * 0.038) * 6 + cos(x * 0.026 - y * 0.068) * 5).toInt()
                val microNoise = (sin(x * 0.17 + y * 0.13) * 4 + cos(x * 0.23 - y * 0.19) * 3).toInt()
                val color = when (kind) {
                    TextureKind.STONE_WALL -> {
                        // Crisp 512x512 gothic manor ashlar masonry + carved bevels + oak dado wainscoting
                        val row = y / 72
                        val offset = if (row % 2 == 0) 0 else 84
                        val bx = (x + offset) % 168
                        val by = y % 72
                        val isMortar = by < 5 || bx < 5
                        val topHighlight = if (by in 5..11 || bx in 5..11) 24 else 0
                        val botShadow = if (by >= 64 || bx >= 160) -24 else 0
                        val blockTone = (((row * 7 + (x + offset) / 168 * 13) % 9) - 4) * 6
                        val wainscot = y > 388
                        val dadoRail = y in 372..388
                        val crownTrim = y < 28
                        val goldTrimLine = y in 27..30 || y in 370..373
                        val stonePitting = if (((x * 19 + y * 31) and 127) < 3) -18 else 0
                        val chisel = ((sin(x * 0.14 + row * 1.9) * cos(y * 0.24)) * 5).toInt()
                        val stoneGrain = smoothNoise + microNoise + stonePitting + chisel + fineN
                        val dampStain = if (y in 230..370 && ((x + row * 37) % 256) in 36..108) -14 else 0
                        val mossLip = by in 5..9 && ((x + row * 23) % 97) < 11 && !wainscot
                        when {
                            goldTrimLine -> rgb(186 + fineN, 146 + fineN, 68 + fineN)
                            crownTrim -> {
                                val bevel = if (y in 8..16) 18 else -6
                                rgb(70 + bevel + fineN, 54 + bevel / 2 + fineN, 44 + fineN)
                            }
                            dadoRail -> {
                                val molding = if (y in 376..382) 22 else -8
                                rgb(90 + molding + fineN, 62 + molding / 2 + fineN, 40 + fineN)
                            }
                            wainscot -> {
                                val px = x % 128
                                val panel = px in 18..110 && y in 404..492
                                val outerBevel = (px in 12..17 || px in 111..116 || y in 398..403 || y in 493..498)
                                val innerGroove = (px in 20..22 || px in 106..108 || y in 406..408 || y in 488..490)
                                val woodGrain = (sin(y * 0.08 + px * 0.03 + sin(x * 0.04) * 1.4) * 8).toInt()
                                val pShade = when {
                                    outerBevel -> 22
                                    innerGroove -> -16
                                    panel -> 11
                                    else -> -12
                                }
                                rgb(72 + pShade + woodGrain + fineN, 48 + pShade / 2 + woodGrain / 2 + fineN, 32 + pShade / 3 + fineN)
                            }
                            isMortar -> rgb(20 + fineN, 23 + fineN, 30 + fineN)
                            mossLip -> rgb(44 + fineN, 64 + fineN, 46 + fineN)
                            else -> {
                                val base = 104 + blockTone + topHighlight + botShadow + stoneGrain + dampStain
                                rgb(base - 4, base + 1, base + 12)
                            }
                        }
                    }
                    TextureKind.BASEMENT_FLOOR -> {
                        val row = y / 128
                        val bx = (x + row * 64) % 128
                        val by = y % 128
                        val isCrack = bx < 5 || by < 5
                        val bevel = if (bx in 5..10 || by in 5..10) 14 else if (bx >= 121 || by >= 121) -14 else 0
                        val puddle = ((x - 256) * (x - 256) + (y - 256) * (y - 256))
                        val damp = if (puddle < 10500) -14 else 0
                        val grit = microNoise + fineN
                        if (isCrack) rgb(24, 28, 35)
                        else rgb(80 + smoothNoise + grit + bevel + damp, 85 + smoothNoise + grit + bevel + damp, 95 + smoothNoise + grit + bevel + damp)
                    }
                    TextureKind.WOOD_FLOOR -> {
                        val plank = y / 56
                        val pyLocal = y % 56
                        val pxLocal = (x + plank * 134) % 256
                        val seam = pyLocal < 3 || pxLocal < 3
                        val bevel = if (pyLocal in 3..6) 13 else if (pyLocal >= 51) -13 else 0
                        val endBevel = if (pxLocal in 3..6) 9 else if (pxLocal >= 251) -9 else 0
                        val nail = (pxLocal in 10..15 || pxLocal in 241..246) && (pyLocal in 10..15 || pyLocal in 41..46)
                        val knotDx = ((x + plank * 91) % 256) - 118
                        val knotDy = pyLocal - 28
                        val knotD = sqrt((knotDx * knotDx * 0.35f + knotDy * knotDy).toFloat())
                        val knotRing = if (knotD < 16f) (sin(knotD * 1.45f) * 16f).toInt() else 0
                        val grain = (sin(x * 0.045 + plank * 2.1 + sin(y * 0.075) * 0.85) * 16 + sin(y * 0.36) * 5).toInt() + knotRing
                        val polish = (cos(x * 0.015 + y * 0.01) * 9).toInt()
                        val plankTint = ((plank * 11) % 5 - 2) * 6
                        when {
                            nail -> rgb(28, 22, 18)
                            seam -> rgb(16, 10, 7)
                            else -> rgb(
                                118 + grain + polish + bevel + endBevel + plankTint + fineN,
                                78 + grain / 2 + polish + (bevel + endBevel) / 2 + plankTint / 2 + fineN,
                                49 + grain / 3 + fineN
                            )
                        }
                    }
                    TextureKind.KITCHEN_TILE -> {
                        val tx = x / 84
                        val ty = y / 84
                        val gx = x % 84; val gy = y % 84
                        val grout = gx < 5 || gy < 5
                        val bevel = if (gx in 5..8 || gy in 5..8) 12 else if (gx >= 80 || gy >= 80) -10 else 0
                        val light = (tx + ty) % 2 == 0
                        val marble = (sin(x * 0.04 + sin(y * 0.05) * 2.2) * 11).toInt() + microNoise
                        if (grout) rgb(32, 36, 42)
                        else if (light) rgb(164 + marble + bevel + fineN, 166 + marble + bevel + fineN, 160 + marble + bevel + fineN)
                        else rgb(58 + marble / 2 + bevel + fineN, 64 + marble / 2 + bevel + fineN, 74 + marble / 2 + bevel + fineN)
                    }
                    TextureKind.GARDEN_GRASS -> {
                        val path = abs(x - 256) < 84
                        val borderStone = abs(x - 256) in 84..96
                        val cobbleRow = y / 48
                        val cobbleX = (x + (cobbleRow % 2) * 24) % 48
                        val cobbleY = y % 48
                        val cobble = cobbleX < 4 || cobbleY < 4
                        val cBevel = if (!cobble && (cobbleX in 4..7 || cobbleY in 4..7)) 14 else if (cobbleX >= 43 || cobbleY >= 43) -12 else 0
                        val cTint = (((cobbleRow * 5 + (x / 48) * 11) % 5) - 2) * 5
                        val blade = (sin(x * 0.24 + y * 0.08) * 14 + cos(y * 0.28 - x * 0.09) * 9).toInt() + fineN
                        val moss = (sin(x * 0.032 + y * 0.028) * 10).toInt()
                        when {
                            borderStone -> {
                                val curbBevel = if (abs(x - 256) in 84..87) 16 else -6
                                rgb(82 + smoothNoise + curbBevel + fineN, 86 + smoothNoise + curbBevel + fineN, 98 + smoothNoise + curbBevel + fineN)
                            }
                            path -> if (cobble) rgb(26, 30, 38) else rgb(88 + cBevel + cTint + smoothNoise + microNoise + fineN, 94 + cBevel + cTint + smoothNoise + microNoise + fineN, 106 + cBevel + cTint + smoothNoise + microNoise + fineN)
                            else -> rgb(30 + moss / 3 + fineN, 78 + blade + moss, 46 + moss / 2 + fineN)
                        }
                    }
                    TextureKind.DARK_WOOD -> {
                        val grain = (sin(x * 0.08 + sin(y * 0.025) * 2.8) * 15 + sin(x * 0.24) * 5).toInt()
                        val seam = x % 64 < 3
                        val bevel = if (x % 64 in 3..5) 10 else if (x % 64 >= 61) -8 else 0
                        if (seam) rgb(26 + fineN, 16 + fineN, 11 + fineN)
                        else rgb(104 + grain + bevel + fineN, 66 + grain / 2 + bevel / 2 + fineN, 40 + grain / 3 + fineN)
                    }
                    TextureKind.ORNATE_DOOR -> {
                        // Clean seamless vertical walnut-oak wood grain (ZERO painted keyholes/arches — all relief is real 3D geometry!)
                        val plankIdx = x / 128
                        val pxL = x % 128
                        val plankEdge = if (pxL < 3) -22 else if (pxL in 3..5) 10 else 0
                        val fineGrain = (sin(x * 0.14 + plankIdx * 1.4 + sin(y * 0.028) * 2.4) * 10.0 + sin(x * 0.44 + y * 0.012) * 4.0).toInt()
                        val subtleWash = (sin(y * 0.018 + plankIdx * 0.8) * 7.0).toInt()
                        val pore = if (((x * 13 + y * 29) and 63) == 0) -9 else 0
                        val v = (212 + fineGrain + subtleWash + plankEdge + pore + fineN / 2).coerceIn(145, 244)
                        rgb(v, (v * 0.94f).toInt(), (v * 0.87f).toInt())
                    }
                    TextureKind.IRON_BARS -> {
                        val barPeriod = sx % 44
                        val bar = barPeriod in 17..26 || sy in 10..24 || sy in 232..246
                        val rivet = (sy in 15..20 || sy in 236..242) && barPeriod in 20..23
                        val rust = if (sin(x * 0.10 + y * 0.05) > 0.62) 20 else 0
                        if (bar) {
                            val cylShade = if (barPeriod in 19..21) 38 else if (barPeriod in 24..26) -18 else 0
                            val base = if (rivet) 140 else 74 + cylShade
                            rgba(base + rust + fineN, base + rust / 2 + fineN, base + 12 + fineN, 255)
                        } else rgba(0, 0, 0, 0)
                    }
                    TextureKind.CEILING_STONE -> {
                        val beam = sy % 84 < 14
                        val beamEdge = sy % 84 in 14..18
                        val grain = (sin(x * 0.08 + y * 0.02) * 8).toInt()
                        when {
                            beam -> rgb(52 + grain / 2 + fineN, 35 + grain / 3 + fineN, 26 + fineN)
                            beamEdge -> rgb(34 + fineN, 26 + fineN, 24 + fineN)
                            else -> rgb(68 + smoothNoise + microNoise + fineN, 71 + smoothNoise + microNoise + fineN, 82 + smoothNoise + microNoise + fineN)
                        }
                    }
                    TextureKind.PANEL_METAL -> {
                        val border = sx < 12 || sx > 243 || sy < 12 || sy > 243
                        val rivet = (sx in 16..22 || sx in 234..240) && (sy % 48 in 16..22)
                        val gauge = (sx - 76) * (sx - 76) + (sy - 76) * (sy - 76) < 780
                        val gaugeInner = (sx - 76) * (sx - 76) + (sy - 76) * (sy - 76) < 580
                        val breaker = sx in 136..218 && sy in 52..204 && (sy % 32 in 4..24)
                        val warnStripe = sy > 218 && ((sx + sy) / 14) % 2 == 0
                        when {
                            warnStripe -> rgb(216, 158, 34)
                            border || rivet -> rgb(48, 52, 58)
                            gaugeInner -> rgb(208, 216, 198)
                            gauge -> rgb(36, 40, 46)
                            breaker -> rgb(32, 36, 42)
                            else -> rgb(104 + smoothNoise / 2 + fineN, 112 + smoothNoise / 2 + fineN, 120 + smoothNoise / 2 + fineN)
                        }
                    }
                    TextureKind.HAZARD_WIRE -> {
                        val stripe = ((sx + sy) / 16) % 2 == 0
                        if (stripe) rgb(228 + fineN, 168 + fineN, 32) else rgb(34, 26, 26)
                    }
                    TextureKind.CARPET_CRIMSON -> {
                        val outerBorder = sx < 18 || sx > 237
                        val goldOuter = sx in 18..26 || sx in 229..237
                        val goldInner = sx in 32..36 || sx in 219..223
                        val dx = x - 256
                        val dy = (y % 256) - 128
                        val diamond = abs(dx) + abs(dy)
                        val medallion = diamond < 84
                        val medallionGold = diamond in 84..96 || diamond in 54..60
                        val innerFleur = (dx * dx + dy * dy) < 880
                        val pile = ((x * 3 + y * 5) and 3) * 3 - 4
                        when {
                            goldOuter || goldInner || medallionGold || innerFleur -> rgb(218 + fineN, 174 + fineN, 70 + fineN)
                            outerBorder -> rgb(62 + pile, 13, 21)
                            medallion -> rgb(154 + pile, 24, 36)
                            else -> rgb(118 + smoothNoise / 2 + pile, 18, 28)
                        }
                    }
                    TextureKind.GOTHIC_PORTRAIT -> {
                        // 512x512 2x2 Gallery Atlas of 4 distinct Gothic Oil Paintings (ZERO crosses!)
                        val quadCol = x shr 8
                        val quadRow = y shr 8
                        val qx = x and 255
                        val qy = y and 255
                        val canvasBorder = qx < 6 || qx > 249 || qy < 6 || qy > 249
                        val innerEdge = qx in 6..10 || qx in 245..249 || qy in 6..10 || qy in 245..249
                        val oilBrush = (sin(qx * 0.14 + sin(qy * 0.09) * 2.0) * 6 + fineN).toInt()
                        when {
                            canvasBorder -> rgb(138 + fineN, 102 + fineN, 42 + fineN)
                            innerEdge -> rgb(42, 30, 18)
                            quadCol == 0 && quadRow == 0 -> {
                                // Variant 0: Sinister Portrait of Count Nosferatu
                                val dx = qx - 128f; val dy = qy - 102f
                                val headD = (dx * dx) / (38f * 38f) + (dy * dy) / (49f * 49f)
                                val earL = qx in 78..94 && qy in 88..112 && abs(qy - 104 + (94 - qx) * 0.8f) < 6f
                                val earR = qx in 162..178 && qy in 88..112 && abs(qy - 104 + (qx - 162) * 0.8f) < 6f
                                val eyeL = (qx - 113f) * (qx - 113f) + (qy - 96f) * (qy - 96f) < 28f
                                val eyeR = (qx - 143f) * (qx - 143f) + (qy - 96f) * (qy - 96f) < 28f
                                val brow = qy in 86..91 && (qx in 104..122 || qx in 134..152)
                                val collarL = qy in 126..185 && qx in 72..106 && qx > 72 + (185 - qy) * 0.35f
                                val collarR = qy in 126..185 && qx in 150..184 && qx < 184 - (185 - qy) * 0.35f
                                val cloak = qy > 144 && abs(dx) < (qy - 92) * 0.78f
                                val moonHalo = (dx * dx + (qy - 106) * (qy - 106)) < 8200
                                when {
                                    eyeL || eyeR -> rgb(235, 34, 42)
                                    brow -> rgb(42, 34, 38)
                                    collarL || collarR -> rgb(96 + oilBrush, 18, 28)
                                    headD < 1.0f || earL || earR -> {
                                        val hollow = if (qy in 106..126 && abs(dx) in 16f..28f) -26 else 0
                                        rgb(198 + oilBrush + hollow, 194 + oilBrush + hollow, 186 + oilBrush + hollow)
                                    }
                                    cloak -> rgb(26 + oilBrush / 2, 22, 32)
                                    moonHalo -> rgb(74 + oilBrush, 42, 46)
                                    else -> rgb(38 + oilBrush, 24, 30)
                                }
                            }
                            quadCol == 1 && quadRow == 0 -> {
                                // Variant 1: Moonlit Castle Manor Under Stormy Sky
                                val skyT = qy / 256f
                                val moonD = sqrt((qx - 178f) * (qx - 178f) + (qy - 64f) * (qy - 64f))
                                val roofMain = qy in 118..168 && abs(qx - 128) < (qy - 116) * 0.85f
                                val spireL = qy in 72..140 && abs(qx - 74) < (qy - 70) * 0.28f
                                val spireR = qy in 84..145 && abs(qx - 182) < (qy - 82) * 0.26f
                                val keep = qy in 140..226 && qx in 62..194
                                val winGlow = (qy in 168..194 && (qx in 94..106 || qx in 150..162)) || (qy in 142..156 && qx in 123..133)
                                val cloud = sin(qx * 0.05 + qy * 0.04) > 0.42 && qy < 130
                                when {
                                    winGlow -> rgb(246, 188, 76)
                                    roofMain || spireL || spireR || keep -> rgb(24 + oilBrush / 2, 26, 38)
                                    moonD < 22f -> {
                                        val crater = if (sin(qx * 0.35 + qy * 0.28) > 0.4) -24 else 0
                                        rgb(232 + crater, 236 + crater, 246 + crater)
                                    }
                                    moonD < 44f -> rgb(96 + oilBrush, 108 + oilBrush, 152 + oilBrush)
                                    cloud -> rgb(64 + oilBrush, 72 + oilBrush, 104 + oilBrush)
                                    else -> rgb((24 + skyT * 36).toInt() + oilBrush, (28 + skyT * 34).toInt() + oilBrush, (58 + skyT * 46).toInt())
                                }
                            }
                            quadCol == 0 && quadRow == 1 -> {
                                // Variant 2: Candlelit Skull & Forbidden Tome Vanity Still Life
                                val table = qy > 184
                                val candle = qx in 162..176 && qy in 118..184
                                val flameD = ((qx - 169f) * (qx - 169f)) / 36f + ((qy - 98f) * (qy - 98f)) / 120f
                                val glowD = sqrt((qx - 169f) * (qx - 169f) + (qy - 98f) * (qy - 98f))
                                val skullD = ((qx - 102f) * (qx - 102f)) / (26f * 26f) + ((qy - 142f) * (qy - 142f)) / (30f * 30f)
                                val skEyeL = (qx - 92f) * (qx - 92f) + (qy - 142f) * (qy - 142f) < 32f
                                val skEyeR = (qx - 112f) * (qx - 112f) + (qy - 142f) * (qy - 142f) < 32f
                                val tome = qx in 64..148 && qy in 172..190
                                val haloBoost = (1f - (glowD / 115f).coerceIn(0f, 1f)) * 78f
                                when {
                                    flameD < 1.0f -> rgb(255, 232, 132)
                                    candle -> rgb(224 + oilBrush, 212 + oilBrush, 184 + oilBrush)
                                    skEyeL || skEyeR -> rgb(24, 16, 16)
                                    skullD < 1.0f -> rgb((196 + haloBoost * 0.45f).toInt() + oilBrush, (186 + haloBoost * 0.35f).toInt() + oilBrush, 162 + oilBrush)
                                    tome -> rgb(98 + oilBrush, 28, 32)
                                    table -> rgb((56 + haloBoost * 0.4f).toInt() + oilBrush, (36 + haloBoost * 0.25f).toInt(), 24)
                                    else -> rgb((34 + haloBoost * 0.85f).toInt() + oilBrush, (24 + haloBoost * 0.55f).toInt() + oilBrush / 2, (28 + haloBoost * 0.2f).toInt())
                                }
                            }
                            else -> {
                                // Variant 3: Royal Crimson & Gold Bat-Crest Tapestry (ZERO crosses!)
                                val dx = qx - 128; val dy = qy - 128
                                val shield = abs(dx) < 62 && qy in 56..196 && (qy < 146 || abs(dx) < (196 - qy) * 1.24f)
                                val shieldGold = abs(dx) < 70 && qy in 48..204 && !shield && (qy < 146 || abs(dx) < (204 - qy) * 1.24f)
                                val wing = qy in 96..138 && abs(dx) in 12..46 && (qy < 122 + sin(abs(dx) * 0.22f) * 12f)
                                val wingBody = abs(dx) <= 12 && qy in 88..146
                                val crown = qy in 64..82 && abs(dx) < 34 && ((qx % 14 < 7) || qy > 74)
                                when {
                                    crown || shieldGold -> rgb(216 + oilBrush, 174 + oilBrush, 68 + oilBrush)
                                    wing || wingBody -> rgb(22, 18, 26)
                                    shield -> rgb(146 + oilBrush, 22, 34)
                                    else -> rgb(42 + oilBrush, 18, 26)
                                }
                            }
                        }
                    }
                    TextureKind.BOOKSHELF -> {
                        val shelf = sy % 64 < 8 || sx < 12 || sx > 243
                        val bookIdx = (sx / 18 + (sy / 64) * 7)
                        val bookGap = sx % 18 < 2 || sy % 64 in 8..13
                        val spineGold = (sy % 64) in 22..25 || (sy % 64) in 46..48
                        when {
                            shelf -> rgb(78 + fineN, 51 + fineN, 32 + fineN)
                            bookGap -> rgb(22, 16, 14)
                            spineGold -> rgb(206 + fineN, 168 + fineN, 70 + fineN)
                            else -> when (bookIdx % 5) {
                                0 -> rgb(124 + fineN, 28, 32)
                                1 -> rgb(34, 72 + fineN, 48)
                                2 -> rgb(42, 56, 98 + fineN)
                                3 -> rgb(102 + fineN, 68, 36)
                                else -> rgb(78, 42, 72 + fineN)
                            }
                        }
                    }
                    TextureKind.DEAD_BARK -> {
                        val ridge = (sin(x * 0.13 + sin(y * 0.04) * 2.2) * 16 + sin(x * 0.28) * 6).toInt()
                        rgb(68 + ridge + fineN, 56 + ridge + fineN, 48 + ridge + fineN)
                    }
                    TextureKind.TORCH_FLAME -> {
                        val dx = (x - 128) / 128f
                        val dy = (y - 138) / 128f
                        val dist = sqrt(dx * dx + dy * dy)
                        val alpha = ((1.0f - dist * 1.05f).coerceIn(0f, 1f) * 255f).toInt()
                        when {
                            dist < 0.34f -> rgba(255, 248, 192, alpha)
                            dist < 0.66f -> rgba(255, 174, 52, alpha)
                            else -> rgba(224, 72, 18, alpha)
                        }
                    }
                    TextureKind.BONE -> {
                        val seam = y % 128 == 0 && x % 64 > 16
                        val pore = if (((x * 13 + y * 29) and 63) == 0) -10 else 0
                        val shade = (sin(x * 0.04 + y * 0.02) * 9).toInt() + pore
                        if (seam) rgb(146, 138, 124) else rgb(220 + shade + fineN, 212 + shade + fineN, 190 + shade + fineN)
                    }
                    TextureKind.VAMPIRE_COAT -> {
                        // Authentic Count Orlok tailored wool twill herringbone + vertical pleated folds
                        val fold = (sin(x * 0.075 + y * 0.015) * 11 + cos(x * 0.16) * 5).toInt()
                        val herring = if (((x / 2 + (if ((y and 2) == 0) 0 else 1)) and 1) == 0) 4 else -3
                        val seam = if (x % 128 < 3) -11 else 0
                        val base = 35 + fold + herring + seam + fineN / 2
                        rgb(base, base - 1, base + 8)
                    }
                    TextureKind.VAMPIRE_SKIN -> {
                        val pore = if ((x * 7 + y * 13) % 29 == 0) -8 else 0
                        val vein = if (sin(x * 0.08 + y * 0.05) > 0.82) -15 else 0
                        val hollow = (sin(x * 0.03) * 7 + cos(y * 0.04) * 6).toInt()
                        rgb(195 + smoothNoise / 2 + hollow + pore + vein, 199 + smoothNoise / 2 + hollow + pore + vein / 2, 185 + smoothNoise / 2 + hollow + pore)
                    }
                    TextureKind.VAMPIRE_HAIR -> {
                        val strand = (sin(x * 0.25 + y * 0.02) * 8).toInt()
                        rgb(24 + strand + fineN / 2, 22 + strand + fineN / 2, 29 + strand + fineN / 2)
                    }
                    TextureKind.SERVANT_GARB -> {
                        val fold = (sin(x * 0.08 + y * 0.02) * 10).toInt()
                        val weave = if ((x * 3 + y) % 5 == 0) 5 else -2
                        rgb(60 + fold + weave + fineN, 52 + fold + weave + fineN, 46 + fold + weave + fineN)
                    }
                    TextureKind.SERVANT_SKIN -> {
                        val ageSpot = if (sin(x * 0.10 + y * 0.12) > 0.84) -14 else 0
                        val wrinkle = if (y % 52 < 3 && y in 100..360) -11 else 0
                        rgb(186 + wrinkle + ageSpot + smoothNoise / 2 + fineN, 154 + wrinkle + ageSpot + smoothNoise / 2 + fineN, 134 + wrinkle + ageSpot + fineN)
                    }
                    TextureKind.SERVANT_HAIR -> {
                        val strand = (sin(x * 0.28 + y * 0.03) * 14).toInt()
                        rgb(184 + strand + fineN, 184 + strand + fineN, 190 + strand + fineN)
                    }
                    TextureKind.EYE_SCLERA -> {
                        val vein = if (abs(sy - 128) < 18 && (sx < 70 || sx > 186) && (sx + sy) % 9 == 0) -26 else 0
                        rgb(244, 232 + vein, 232 + vein)
                    }
                    TextureKind.EYE_CRIMSON -> {
                        val dx = sx - 128
                        val dy = sy - 128
                        val slit = abs(dx) < 18 && abs(dy) < 78
                        val d = sqrt((dx * dx + dy * dy).toFloat())
                        when {
                            slit -> rgb(14, 2, 4)
                            d < 88f -> rgb(235, 28 + (d * 0.45f).toInt(), 30)
                            else -> rgb(246, 222, 222)
                        }
                    }
                    TextureKind.EYE_AMBER -> {
                        val dx = sx - 128
                        val dy = sy - 128
                        val d = sqrt((dx * dx + dy * dy).toFloat())
                        when {
                            d < 34f -> rgb(12, 10, 8)
                            d < 86f -> rgb(218, 152, 38)
                            else -> rgb(234, 226, 214)
                        }
                    }
                    TextureKind.FABRIC_LINEN -> {
                        val thread = if (sx % 4 == 0 || sy % 4 == 0) -9 else 6
                        val stain = if ((sx - 140) * (sx - 140) + (sy - 160) * (sy - 160) < 1800) -24 else 0
                        rgb(214 + thread + stain + fineN, 204 + thread + stain + fineN, 186 + thread + stain + fineN)
                    }
                    TextureKind.PLAYER_SKIN -> {
                        val knuckle = if (sy in 88..110 && (sx % 52 in 16..34)) -10 else 0
                        val palmShade = (sin(x * 0.03) * 6 + cos(y * 0.025) * 5).toInt()
                        rgb(214 + knuckle + palmShade + fineN, 168 + knuckle + palmShade + fineN, 138 + knuckle + palmShade + fineN)
                    }
                    TextureKind.PLAYER_SLEEVE -> {
                        val weave = if ((x + y) % 8 == 0) 8 else 0
                        val cuff = sy > 218
                        if (cuff) rgb(44 + fineN, 34 + fineN, 28 + fineN)
                        else rgb(54 + weave + fineN, 60 + weave + fineN, 70 + weave + fineN)
                    }
                    TextureKind.GOLD_BRASS -> {
                        val sheen = (sin(x * 0.045 + y * 0.03) * 20 + cos(x * 0.11) * 6).toInt()
                        rgb(230 + sheen + fineN, 186 + sheen + fineN, 72 + sheen / 2)
                    }
                    TextureKind.RUSTED_IRON -> {
                        val rust = if (sin(x * 0.07 + y * 0.08) > 0.35) 24 else 0
                        val rivet = (sx % 64 in 28..36) && (sy % 64 in 28..36)
                        if (rivet) rgb(128, 132, 138)
                        else rgb(74 + rust + smoothNoise + fineN, 70 + rust / 2 + smoothNoise + fineN, 78 + smoothNoise + fineN)
                    }
                    TextureKind.ITEM_GOLD -> rgb(234 + fineN, 194 + fineN, 74 + fineN)
                    TextureKind.ITEM_RED -> rgb(214 + fineN, 48 + fineN, 52 + fineN)
                    TextureKind.ITEM_CYAN -> rgb(88 + fineN, 196 + fineN, 216 + fineN)
                    TextureKind.PARCEL_BOX -> {
                        val edgeFrame = sx < 10 || sx > 245 || sy < 10 || sy > 245
                        val tapeV = sx in 110..146
                        val tapeH = sy in 114..142
                        val twine = (sx in 62..66 || sx in 190..194 || sy in 62..66 || sy in 190..194)
                        val labelRect = sx in 154..228 && sy in 28..88
                        val labelBorder = labelRect && (sx in 154..157 || sx in 225..228 || sy in 28..31 || sy in 85..88)
                        val labelLines = labelRect && !labelBorder && (sy % 12 in 3..5) && sx in 164..216
                        val sealDx = sx - 128
                        val sealDy = sy - 128
                        val sealD = sqrt((sealDx * sealDx + sealDy * sealDy).toFloat())
                        val waxSeal = sealD < 18f
                        val waxRim = sealD in 15f..18f
                        val rib = if (sy % 6 == 0) -6 else 4
                        val fiber = (sin(x * 0.22 + y * 0.04) * 5).toInt() + microNoise
                        when {
                            waxRim -> rgb(118, 22, 26)
                            waxSeal -> rgb(174 + fineN, 34 + fineN, 38 + fineN)
                            twine -> rgb(124 + fineN, 96 + fineN, 62 + fineN)
                            labelBorder -> rgb(54, 42, 34)
                            labelLines -> rgb(48, 42, 38)
                            labelRect -> rgb(232 + fineN, 224 + fineN, 206 + fineN)
                            tapeV || tapeH -> rgb(198 + smoothNoise / 2 + fineN, 162 + smoothNoise / 2 + fineN, 108 + fineN)
                            edgeFrame -> rgb(116 + fineN, 86 + fineN, 58 + fineN)
                            else -> rgb(162 + rib + fiber + fineN, 126 + rib + fiber + fineN, 88 + rib + fiber + fineN)
                        }
                    }
                    TextureKind.SKYBOX_NIGHT -> {
                        val horizonT = (y.toFloat() / size).coerceIn(0f, 1f)
                        val milkyWay = (sin(x * 0.014 + y * 0.018) * 14 + cos(x * 0.03 - y * 0.02) * 8).toInt().coerceAtLeast(0)
                        val starHash = ((x * 73856093) xor (y * 19349663)) and 0x7FF
                        val isStar = sy < 190 && (starHash == 7 || starHash == 513 || starHash == 1021)
                        val isBrightStar = sy < 160 && starHash == 31
                        val isVioletStar = sy < 170 && starHash == 127
                        when {
                            isBrightStar -> rgb(242, 246, 255)
                            isVioletStar -> rgb(214, 198, 255)
                            isStar -> rgb(172, 182, 220)
                            else -> rgb(
                                (10 + horizonT * 26 + milkyWay / 2).toInt(),
                                (10 + horizonT * 20 + milkyWay / 3).toInt(),
                                (28 + horizonT * 48 + milkyWay).toInt()
                            )
                        }
                    }
                    TextureKind.SKY_CLOUDS -> {
                        val nx = sx * 0.048
                        val ny = sy * 0.055
                        val fbm = sin(nx + cos(ny * 0.8)) * 0.45 + cos(nx * 2.1 - ny * 1.4) * 0.30 + sin(nx * 4.2 + ny * 3.1) * 0.15 + cos(nx * 7.5 - ny * 6.0) * 0.10
                        val fadeTop = ((sy - 16f) / 48f).coerceIn(0f, 1f)
                        val fadeBot = ((240f - sy) / 56f).coerceIn(0f, 1f)
                        val density = ((fbm - 0.08) * 1.65).toFloat().coerceIn(0f, 1f) * fadeTop * fadeBot
                        val alpha = (density * 155f).toInt()
                        val silver = (152 + density * 68).toInt()
                        rgba(silver - 8, silver - 2, silver + 28, alpha)
                    }
                    TextureKind.MOON_REALISTIC -> {
                        val u = (x + 0.5f) / size - 0.5f
                        val v = (y + 0.5f) / size - 0.5f
                        val rad = sqrt(u * u + v * v)
                        val discR = 0.255f
                        if (rad > 0.495f) rgba(0, 0, 0, 0)
                        else if (rad <= discR + 0.012f) {
                            val nr = (rad / discR).coerceIn(0f, 1f)
                            val limb = (1f - nr * nr * 0.34f).coerceIn(0.62f, 1f)
                            val edgeAlpha = ((discR + 0.010f - rad) / 0.014f).coerceIn(0f, 1f)
                            val mu = u / discR; val mv = v / discR
                            val maria = sin(mu * 4.4 + cos(mv * 3.6) * 1.1) * 0.52 + cos(mu * 2.8 - mv * 3.2) * 0.48
                            var shade = if (maria > 0.14) 152f else 214f
                            shade += (sin(mu * 11.0 + mv * 8.5) * 12.0 + cos(mu * 18.0 - mv * 15.0) * 7.0).toFloat()
                            val lum = ((shade + fineN * 0.4f) * limb).toInt().coerceIn(98, 248)
                            val a = ((edgeAlpha + (1f - edgeAlpha) * 0.42f) * 255f).toInt().coerceIn(0, 255)
                            rgba((lum * 0.94f).toInt(), (lum * 0.96f).toInt(), (lum + 10).coerceAtMost(255), a)
                        } else {
                            val haloT = ((0.495f - rad) / (0.495f - discR)).coerceIn(0f, 1f)
                            rgba(168, 184, 224, (haloT * haloT * haloT * 108f).toInt().coerceIn(0, 255))
                        }
                    }
                    TextureKind.STAINED_GLASS_WINDOW -> {
                        val outerFrame = sx < 10 || sx > 245 || sy < 10 || sy > 245
                        val innerTrim = (sx in 10..16 || sx in 239..245 || sy in 10..16 || sy in 239..245)
                        val dx = sx - 128
                        val archCenterY = 78
                        val inArch = sy < archCenterY && (dx * dx + (sy - archCenterY) * (sy - archCenterY)) > 118 * 118
                        val verticalLancet = (abs(sx - 84) < 3 || abs(sx - 172) < 3) && sy > 44
                        val leadDiamond = ((sx + sy) % 32 < 2) || ((sx - sy + 512) % 32 < 2)
                        val roseD = sqrt((dx * dx + (sy - 54) * (sy - 54)).toFloat())
                        val moonRing = roseD in 28f..32f || roseD in 14f..17f
                        val cellId = ((sx + sy) / 32) + ((sx - sy + 512) / 32)
                        val vertGlow = (1f - (sy / 256f) * 0.25f)
                        val isVioletPane = (cellId % 2 == 0) || (roseD in 17f..28f)
                        when {
                            outerFrame || inArch -> rgb(20, 20, 26)
                            innerTrim -> rgb(48, 42, 38)
                            moonRing || verticalLancet -> rgb(32, 34, 46)
                            leadDiamond -> rgb(46, 48, 62)
                            isVioletPane -> {
                                val glow = (sin(x * 0.03 + y * 0.025) * 14).toInt()
                                rgb(((92 + glow + fineN) * vertGlow).toInt().coerceIn(0, 255), ((112 + glow + fineN) * vertGlow).toInt().coerceIn(0, 255), ((156 + glow) * vertGlow).toInt().coerceIn(0, 255))
                            }
                            else -> {
                                val glow = (cos(x * 0.035 - y * 0.03) * 12).toInt()
                                rgb(((158 + glow) * vertGlow).toInt().coerceIn(0, 255), ((182 + glow) * vertGlow).toInt().coerceIn(0, 255), ((214 + glow) * vertGlow).toInt().coerceIn(0, 255))
                            }
                        }
                    }
                    TextureKind.MOONLIGHT_BEAM -> {
                        val fx = (x - 128f) / 128f
                        val fy = y / 256f
                        val edgeX = (1f - fx * fx).coerceIn(0f, 1f)
                        val fadeY = (1f - fy).coerceIn(0f, 1f) * ((fy * 5f).coerceIn(0f, 1f))
                        rgba(220, 206, 255, (edgeX * edgeX * fadeY * 140f).toInt())
                    }
                    TextureKind.BARREL_WOOD -> {
                        val ironHoop = sy in 26..44 || sy in 118..134 || sy in 210..228
                        val rivet = ironHoop && (sx % 32 in 13..18) && (sy % 92 in 32..38 || sy in 123..129)
                        val staveSeam = sx % 24 < 2
                        val grain = (sin(y * 0.08 + (sx / 24) * 2.1) * 13).toInt()
                        when {
                            rivet -> rgb(152, 150, 156)
                            ironHoop -> rgb(54 + smoothNoise / 2, 52 + smoothNoise / 2, 60 + smoothNoise / 2)
                            staveSeam -> rgb(34, 22, 14)
                            else -> rgb(120 + grain + fineN, 80 + grain / 2 + fineN, 47 + grain / 3 + fineN)
                        }
                    }
                    TextureKind.MOUNTAIN_ROCK -> {
                        val ridge = (sin(x * 0.045 + y * 0.03) * 18 + cos(x * 0.09 - y * 0.05) * 11).toInt()
                        val snowLine = 148 + (sin(x * 0.038) * 48 + cos(x * 0.08) * 24).toInt()
                        if (y < snowLine) {
                            val sBase = (168 + ridge / 2 + fineN).coerceIn(120, 228)
                            rgb(sBase - 8, sBase - 2, sBase + 22)
                        } else {
                            val rBase = (56 + ridge + fineN).coerceIn(28, 110)
                            rgb(rBase - 4, rBase, rBase + 16)
                        }
                    }
                    TextureKind.LAB_TILE -> {
                        val gx = x % 96; val gy = y % 96
                        val grout = gx < 5 || gy < 5
                        val stain = (sin(x * 0.03 + y * 0.05) * 12 + cos(x * 0.08) * 6).toInt()
                        if (grout) rgb(32, 40, 36) else rgb(78 + stain + fineN, 104 + stain + fineN, 92 + stain + fineN)
                    }
                    TextureKind.MINE_ROCK -> {
                        val strata = (sin(y * 0.08 + sin(x * 0.03) * 3.0) * 17).toInt()
                        val crack = ((x * 7 + y * 13) % 149 < 3) || ((x * 11 - y * 5 + 1024) % 163 < 3)
                        val oreGlint = ((x * 17 + y * 29) % 389 == 0)
                        when {
                            oreGlint -> rgb(156, 142, 98)
                            crack -> rgb(24, 21, 22)
                            else -> rgb(66 + strata + microNoise + fineN, 60 + strata + microNoise + fineN, 56 + strata + microNoise + fineN)
                        }
                    }
                    TextureKind.SAFE_METAL -> {
                        val border = sx < 18 || sx > 238 || sy < 18 || sy > 238
                        val rivet = border && (sx % 28 in 8..13) && (sy % 28 in 8..13)
                        val dx = sx - 128f; val dy = sy - 124f
                        val dist = sqrt(dx * dx + dy * dy)
                        val dialRing = dist in 24f..34f
                        val dialCore = dist < 16f
                        val brush = (sin(y * 0.22) * 6).toInt()
                        when {
                            rivet -> rgb(146, 150, 156)
                            dialRing -> rgb(198, 166, 76)
                            dialCore -> rgb(42, 44, 50)
                            border -> rgb(46 + brush, 50 + brush, 56 + brush)
                            else -> rgb(74 + brush + fineN, 80 + brush + fineN, 88 + brush + fineN)
                        }
                    }
                    TextureKind.ALPHA2_SIGN_TEX -> {
                        val border = x < 14 || x > 242 || y < 14 || y > 242
                        val stripe = ((x + y) / 20) % 2 == 0
                        val grain = (sin(y * 0.20 + sin(x * 0.04) * 2.0) * 8).toInt()
                        when {
                            border && stripe -> rgb(196, 146, 36)
                            border -> rgb(34, 24, 20)
                            else -> rgb(56 + grain + n / 2, 36 + grain / 2, 26 + grain / 3)
                        }
                    }
                    TextureKind.COOK_APRON -> {
                        val weave = ((x / 6 + y / 6) % 2) * 5
                        val smudge = (sin(x * 0.035 + y * 0.04) * cos(x * 0.025 - y * 0.055))
                        if (smudge > 0.62) rgb(128 + fineN, 46 + fineN, 44 + fineN)
                        else rgb(216 - weave + fineN, 206 - weave + fineN, 190 - weave + fineN)
                    }
                    TextureKind.SCIENTIST_COAT -> {
                        val seam = sx in 124..132
                        val weave = (sin(y * 0.14) * 4).toInt()
                        if (seam) rgb(90, 100, 92) else rgb(188 + weave + fineN, 200 + weave + fineN, 186 + weave + fineN)
                    }
                    TextureKind.GIANT_SKIN -> {
                        val band = sy in 62..82 || sy in 164..186
                        val bump = (sin(x * 0.055 + y * 0.065) * 14 + cos(x * 0.11 - y * 0.045) * 8).toInt()
                        if (band) rgb(126 + fineN, 118 + fineN, 102 + fineN)
                        else rgb(118 + bump + fineN, 114 + bump + fineN, 108 + bump + fineN)
                    }
                    TextureKind.PRISON_WALL -> {
                        val row = y / 84
                        val off = if (row % 2 == 0) 0 else 112
                        val bx = (x + off) % 224
                        val by = y % 84
                        val mortar = bx < 8 || by < 8
                        val topEdge = by in 8..15 && !mortar
                        val botShadow = by >= 77 && !mortar
                        val damp = (sin(x * 0.035 + y * 0.025) * 13 + cos(x * 0.065 - y * 0.05) * 8).toInt() + microNoise
                        val rustStreak = (sx % 73 in 12..15) && sy > 90 && (sin(y * 0.03) > -0.3)
                        when {
                            mortar -> rgb(22 + fineN, 24 + fineN, 28 + fineN)
                            rustStreak -> rgb(68 + fineN, 46 + fineN, 38 + fineN)
                            topEdge -> rgb(86 + damp + fineN, 90 + damp + fineN, 96 + damp + fineN)
                            botShadow -> rgb(40 + damp / 2, 43 + damp / 2, 48 + damp / 2)
                            else -> rgb(62 + damp + fineN, 66 + damp + fineN, 72 + damp + fineN)
                        }
                    }
                    TextureKind.PALACE_WALLPAPER -> {
                        when {
                            sy < 14 -> rgb(54 + (if (sy in 4..7) 20 else 0) + fineN, 35 + fineN, 26 + fineN)
                            sy in 156..166 -> if (sy in 160..162) rgb(184 + fineN, 148 + fineN, 72 + fineN) else rgb(56 + fineN, 36 + fineN, 24 + fineN)
                            sy > 166 -> {
                                val px = x % 128
                                val py = y - 332
                                val frame = px in 12..18 || px in 108..114 || py in 16..22 || py in 152..158
                                val bevel = px in 19..23 || py in 23..27
                                val grain = (sin(x * 0.09 + y * 0.02) * 8).toInt()
                                when {
                                    frame -> rgb(32 + fineN, 20 + fineN, 14 + fineN)
                                    bevel -> rgb(74 + grain + fineN, 48 + grain / 2 + fineN, 34 + fineN)
                                    else -> rgb(60 + grain + fineN, 39 + grain / 2 + fineN, 28 + fineN)
                                }
                            }
                            else -> {
                                val stripe = ((x / 32) % 2) * 14
                                val dx = ((x % 64) - 32)
                                val dy = ((y % 64) - 32)
                                val motif = (abs(dx) + abs(dy) in 14..22) || (dx * dx + dy * dy < 62)
                                val age = (sin(x * 0.03 + y * 0.04) * 9).toInt()
                                if (motif) rgb(104 + stripe + age + fineN, 32 + age / 2, 38 + age / 2)
                                else rgb(60 + stripe + age + fineN, 22 + age / 3, 28 + age / 3)
                            }
                        }
                    }
                    TextureKind.ROYAL_WALL -> {
                        val px = sx % 85
                        val goldTrim = sy in 12..16 || sy in 168..172 || sy in 236..240 ||
                            (sy in 24..160 && (px in 8..10 || px in 74..76))
                        val archCenter = abs(px - 42)
                        val gothicArch = sy in 28..74 && abs((archCenter * archCenter) / 14 + (sy - 28) - 44) < 3
                        val velvet = (sin(x * 0.045) * 8 + cos(y * 0.05) * 8).toInt()
                        when {
                            goldTrim || gothicArch -> rgb(206 + fineN, 166 + fineN, 78 + fineN)
                            sy > 172 -> {
                                val vein = if ((x * 3 + y * 5) % 79 < 3) 26 else 0
                                rgb(40 + vein + fineN, 36 + vein + fineN, 46 + vein + fineN)
                            }
                            px in 11..73 && sy in 24..160 -> rgb(84 + velvet + fineN, 24 + velvet / 3, 30 + velvet / 3)
                            else -> rgb(38 + fineN, 24 + fineN, 30 + fineN)
                        }
                    }
                    TextureKind.KITCHEN_WALL -> {
                        if (sy > 192) {
                            val grain = (sin(y * 0.08) * 6).toInt()
                            val trim = if (sy in 192..197) 18 else 0
                            rgb(64 + grain + trim + fineN, 58 + grain + trim + fineN, 52 + grain + trim + fineN)
                        } else {
                            val row = y / 48
                            val tx = (x + (row % 2) * 48) % 96
                            val ty = y % 48
                            val grout = tx < 5 || ty < 5
                            val gloss = if (ty in 6..13 && !grout) 20 else if (ty >= 42) -10 else 0
                            val patina = (sin(x * 0.025 + y * 0.03) * 10).toInt()
                            if (grout) rgb(44 + fineN, 42 + fineN, 39 + fineN)
                            else rgb(156 + gloss + patina + fineN, 150 + gloss + patina + fineN, 136 + gloss + patina + fineN)
                        }
                    }
                    TextureKind.LIBRARY_WALL -> {
                        val px = sx % 64
                        val pilaster = px < 10 || px > 54
                        val molding = sy < 16 || sy > 224 || sy in 176..184
                        val goldLine = sy == 16 || sy == 178 || sy == 224
                        val grain = (sin(y * 0.07 + x * 0.025) * 8).toInt()
                        when {
                            goldLine -> rgb(186 + fineN, 152 + fineN, 72 + fineN)
                            pilaster || molding -> rgb(60 + grain + fineN, 36 + grain / 2, 24 + grain / 3)
                            sy > 184 -> rgb(48 + grain + fineN, 30 + grain / 2, 20 + grain / 3)
                            else -> rgb(34 + grain / 2 + fineN, 62 + grain / 2 + fineN, 46 + grain / 2 + fineN)
                        }
                    }
                    TextureKind.CONTACT_SHADOW -> {
                        val dx = (x - 128f) / 118f
                        val dy = (y - 128f) / 118f
                        val f = (1f - (dx * dx + dy * dy)).coerceIn(0f, 1f)
                        rgba(5, 4, 10, (f * f * 220f).toInt())
                    }
                    TextureKind.YELLOW_MAZE_WALL -> {
                        val stripe = if ((x / 32) % 2 == 0) 10 else -8
                        val damp = if (sy > 195) -((sy - 195) / 2) else 0
                        val stain = (sin(x * 0.025 + y * 0.018) * 14).toInt()
                        val trim = if (sy < 14 || sy > 238) -32 else 0
                        rgb(184 + stripe + damp + stain + trim + fineN, 152 + stripe + damp + stain + trim + fineN, 56 + damp / 2 + fineN)
                    }
                    TextureKind.YELLOW_MAZE_FLOOR -> {
                        val weave = if (((x / 6) + (y / 6)) % 2 == 0) 8 else -7
                        val blot = (sin(x * 0.035) * cos(y * 0.035) * 14).toInt()
                        rgb(122 + weave + blot + fineN, 102 + weave + blot + fineN, 44 + blot / 2 + fineN)
                    }
                    TextureKind.FOREST_GROUND -> {
                        val moss = (sin(x * 0.04 + y * 0.03) * 13).toInt()
                        val twig = if ((x * 5 + y * 9) % 73 < 3) -10 else 0
                        rgb(22 + twig + fineN, 37 + moss + twig + fineN, 26 + moss / 2 + fineN)
                    }
                    TextureKind.STATUE_STONE -> {
                        val vein = (sin(x * 0.03 + sin(y * 0.04) * 2.1) * 15).toInt() + microNoise
                        val moss = if (sy > 175 && ((x + y) % 11 < 3)) 13 else 0
                        rgb(106 + vein + fineN, 110 + vein + moss + fineN, 116 + vein + fineN)
                    }
                    TextureKind.GENIE_AURA -> {
                        val swirl = (sin(x * 0.035 + sin(y * 0.03) * 3.0) * 26).toInt()
                        val goldRim = if (sy % 48 < 5) 45 else 0
                        rgb(46 + goldRim + fineN, 184 + swirl + fineN, 214 + swirl / 2 + fineN)
                    }
                    TextureKind.GHOST_GREEN -> {
                        val wisp = (sin(x * 0.05 + y * 0.04) * 32).toInt()
                        rgb(42 + wisp / 2 + fineN, 224 + wisp / 2 + fineN, 108 + wisp / 2 + fineN)
                    }
                    TextureKind.SPIDER_DARK -> {
                        val bristle = if ((x + y * 3) % 11 == 0) 14 else -6
                        val sheen = (sin(x * 0.045) * 10).toInt()
                        rgb(26 + bristle + sheen + fineN, 22 + bristle + fineN, 30 + bristle + sheen + fineN)
                    }
                    TextureKind.SPIDER_CUTE -> {
                        val knit = if (((x / 10) + (y / 10)) % 2 == 0) 10 else -8
                        val sparkle = if ((x * 13 + y * 7) % 173 == 0) 35 else 0
                        rgb(232 + knit + sparkle + fineN, 162 + knit + sparkle + fineN, 218 + knit + sparkle + fineN)
                    }
                    TextureKind.BETA_SIGN_TEX -> {
                        val border = x < 14 || x > 241 || y < 14 || y > 241
                        if (border) rgb(146 + n, 108 + n, 46 + n)
                        else rgb(36 + n / 2, 26 + n / 2, 32 + n / 2)
                    }
                    TextureKind.PORCELAIN_TILE -> {
                        val tx = sx % 32
                        val ty = sy % 32
                        val grout = tx < 3 || ty < 3
                        val checker = ((sx / 32) + (sy / 32)) % 2 == 0
                        val vein = if ((x * 2 + y * 3) % 97 < 2) -14 else 0
                        val gloss = if (!grout && ty in 4..9) 22 else if (!grout && ty >= 28) -10 else 0
                        when {
                            grout -> rgb(56 + fineN, 66 + fineN, 76 + fineN)
                            checker -> rgb(206 + gloss + vein + fineN, 220 + gloss + vein + fineN, 228 + gloss + vein + fineN)
                            else -> rgb(156 + gloss + vein + fineN, 184 + gloss + vein + fineN, 200 + gloss + vein + fineN)
                        }
                    }
                    TextureKind.GUESTHOUSE_WALL -> {
                        val molding = sy in 176..184 || sy < 14 || sy > 240
                        val wainscot = sy > 184
                        val panel = wainscot && ((sx % 64) < 6 || (sx % 64) > 58)
                        val pBevel = wainscot && ((sx % 64) in 6..9)
                        val motif = !wainscot && (((sx % 48) - 24) * ((sx % 48) - 24) + ((sy % 48) - 24) * ((sy % 48) - 24) < 76)
                        val stripe = if (!wainscot && (sx / 16) % 2 == 0) 9 else -6
                        when {
                            molding -> rgb(78 + fineN, 54 + fineN, 36 + fineN)
                            panel -> rgb(52 + fineN, 36 + fineN, 24 + fineN)
                            pBevel -> rgb(104 + fineN, 74 + fineN, 48 + fineN)
                            wainscot -> rgb(92 + smoothNoise / 2 + fineN, 65 + smoothNoise / 3 + fineN, 42 + fineN)
                            motif -> rgb(120 + stripe + fineN, 140 + stripe + fineN, 114 + stripe + fineN)
                            else -> rgb(162 + stripe + smoothNoise / 2 + fineN, 156 + stripe + smoothNoise / 2 + fineN, 134 + stripe + fineN)
                        }
                    }
                    TextureKind.CRT_MONITOR_SCREEN -> {
                        val bezel = sx < 12 || sx > 243 || sy < 12 || sy > 243
                        val splitV = sx in 126..130
                        val splitH = sy in 126..130
                        val scanline = if (sy % 4 == 0) -18 else 6
                        val pulseWave = abs(((sy % 128) - 64) - (sin(sx * 0.08) * 18).toInt()) < 3
                        val grid = (sx % 32 == 0) || (sy % 32 == 0)
                        when {
                            bezel || splitV || splitH -> rgb(24 + fineN, 28 + fineN, 32 + fineN)
                            pulseWave -> rgb(110 + fineN, 245 + fineN, 185 + fineN)
                            grid -> rgb(28 + fineN, 96 + scanline + fineN, 74 + fineN)
                            else -> rgb(16 + fineN, 68 + scanline + smoothNoise / 2 + fineN, 52 + scanline + fineN)
                        }
                    }
                    TextureKind.GENERATOR_STEEL -> {
                        val border = sx < 10 || sx > 245 || sy < 10 || sy > 245
                        val seam = sx in 126..130 || sy in 126..130
                        val rivet = ((sx % 64 in 14..18) && (sy % 64 in 14..18))
                        val hazard = sy > 214 && ((sx + sy) / 14) % 2 == 0
                        val louver = sx in 44..210 && sy in 48..108 && (sy % 16 in 3..9)
                        val louverLip = sx in 44..210 && sy in 48..108 && (sy % 16 in 10..11)
                        val brush = (sin(x * 0.25) * 4).toInt()
                        when {
                            hazard -> rgb(236 + fineN, 178 + fineN, 28 + fineN)
                            sy > 214 -> rgb(26 + fineN, 26 + fineN, 30 + fineN)
                            border || seam -> rgb(38 + fineN, 44 + fineN, 52 + fineN)
                            rivet -> rgb(156 + fineN, 162 + fineN, 172 + fineN)
                            louver -> rgb(28 + fineN, 32 + fineN, 38 + fineN)
                            louverLip -> rgb(118 + fineN, 126 + fineN, 136 + fineN)
                            else -> rgb(86 + brush + smoothNoise / 2 + fineN, 94 + brush + smoothNoise / 2 + fineN, 104 + brush + smoothNoise / 2 + fineN)
                        }
                    }
                    TextureKind.ARCHIVE_WOOD -> {
                        val seam = sx % 48 < 3 || sy % 64 < 3
                        val brassTag = (sx % 48 in 14..34) && (sy % 64 in 26..36)
                        val grain = (sin(x * 0.06 + y * 0.03) * 10).toInt()
                        when {
                            brassTag -> rgb(196 + fineN, 162 + fineN, 76 + fineN)
                            seam -> rgb(32 + fineN, 20 + fineN, 14 + fineN)
                            else -> rgb(84 + grain + fineN, 54 + grain / 2 + fineN, 34 + fineN)
                        }
                    }
                    TextureKind.CRYPT_STONE -> {
                        val row = sy / 42
                        val tx = (sx + (row % 2) * 32) % 64
                        val ty = sy % 42
                        val mortar = tx < 4 || ty < 4
                        val moss = if ((sx * 5 + sy * 7) % 53 < 6) 14 else 0
                        when {
                            mortar -> rgb(24 + fineN, 28 + fineN, 36 + fineN)
                            else -> rgb(64 + smoothNoise + microNoise + fineN, 72 + smoothNoise + moss + fineN, 84 + smoothNoise + fineN)
                        }
                    }
                }
                pixels[rowOff + px] = color
            }
        }
        bmp.setPixels(pixels, 0, targetSize, 0, 0, targetSize, targetSize)

        if (kind == TextureKind.ALPHA2_SIGN_TEX || kind == TextureKind.BETA_SIGN_TEX) {
            val canvas = Canvas(bmp)
            val canvasScale = targetSize / 256f
            canvas.scale(canvasScale, canvasScale)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(245, 212, 128)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.SERIF
            }
            paint.textSize = 24f
            canvas.drawText("COMING IN", 128f, 92f, paint)
            paint.textSize = 42f
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.color = Color.rgb(255, 118, 86)
            canvas.drawText("BETA", 128f, 154f, paint)
            paint.textSize = 20f
            paint.color = Color.rgb(218, 206, 186)
            canvas.drawText("SEALED WING", 128f, 206f, paint)
        }
        return bmp
    }

    private fun rgb(r: Int, g: Int, b: Int): Int {
        return (0xFF shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)
    }

    private fun rgba(r: Int, g: Int, b: Int, a: Int): Int {
        return (a.coerceIn(0, 255) shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)
    }
}
