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
    BETA_SIGN_TEX
}

object Ps1Textures {
    fun loadAllTextures(context: Context? = null): Map<TextureKind, Int> {
        val map = mutableMapOf<TextureKind, Int>()
        TextureKind.entries.forEach { kind ->
            val bmp = loadOrGenerateBitmap(context, kind)
            val isAlphaTex = kind == TextureKind.IRON_BARS ||
                kind == TextureKind.SKY_CLOUDS ||
                kind == TextureKind.MOONLIGHT_BEAM ||
                kind == TextureKind.MOON_REALISTIC ||
                kind == TextureKind.TORCH_FLAME ||
                kind == TextureKind.CONTACT_SHADOW
            val clampEdges = kind == TextureKind.MOONLIGHT_BEAM ||
                kind == TextureKind.MOON_REALISTIC ||
                kind == TextureKind.STAINED_GLASS_WINDOW ||
                kind == TextureKind.SKYBOX_NIGHT ||
                kind == TextureKind.CONTACT_SHADOW
            val texId = uploadTexture(bmp, cutoutAlpha = isAlphaTex, clampToEdge = clampEdges)
            bmp.recycle()
            map[kind] = texId
        }
        return map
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
        return generateBitmap(kind)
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

    private fun generateBitmap(kind: TextureKind): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val rng = Random(kind.ordinal * 997 + 17)

        for (y in 0 until size) {
            for (x in 0 until size) {
                val n = rng.nextInt(-5, 6)
                val smoothNoise = (sin(x * 0.11 + y * 0.07) * 5 + cos(x * 0.05 - y * 0.13) * 4).toInt()
                val color = when (kind) {
                    TextureKind.STONE_WALL -> {
                        val row = y / 36
                        val offset = if (row % 2 == 0) 0 else 42
                        val bx = (x + offset) % 84
                        val by = y % 36
                        val isMortar = by < 3 || bx < 3
                        val topHighlight = if (by in 3..5 || bx in 3..5) 18 else 0
                        val botShadow = if (by >= 32 || bx >= 80) -18 else 0
                        val blockTone = (((row * 7 + (x + offset) / 84 * 13) % 7) - 3) * 5
                        val wainscot = y > 194
                        val dadoRail = y in 186..194
                        val crownTrim = y < 14
                        val goldTrimLine = y == 14 || y == 186
                        val stoneGrain = smoothNoise + (sin(x * 0.27 + y * 0.19) * 3).toInt() + n / 2
                        val dampStain = if (y in 120..185 && ((x + row * 19) % 128) in 20..52) -10 else 0
                        when {
                            goldTrimLine -> rgb(142 + n / 2, 112 + n / 2, 54 + n / 2)
                            crownTrim -> rgb(64 + n / 2, 52 + n / 2, 46 + n / 2)
                            dadoRail -> rgb(78 + n / 2, 56 + n / 2, 38 + n / 2)
                            wainscot -> {
                                val panel = ((x % 64) in 8..56) && (y in 202..246)
                                val panelBevel = ((x % 64) in 6..8 || (x % 64) in 56..58) && (y in 200..248)
                                val pShade = if (panelBevel) 20 else if (panel) 12 else -10
                                rgb(68 + pShade + n / 2, 46 + pShade + n / 2, 32 + pShade + n / 2)
                            }
                            isMortar -> rgb(28 + n / 2, 30 + n / 2, 38 + n / 2)
                            else -> {
                                val base = 98 + blockTone + topHighlight + botShadow + stoneGrain + dampStain
                                rgb(base - 2, base, base + 9)
                            }
                        }
                    }
                    TextureKind.BASEMENT_FLOOR -> {
                        val row = y / 64
                        val bx = (x + row * 32) % 64
                        val by = y % 64
                        val isCrack = bx < 3 || by < 3
                        val bevel = if (bx in 3..5 || by in 3..5) 12 else if (bx >= 60 || by >= 60) -12 else 0
                        val damp = if (((x - 128) * (x - 128) + (y - 128) * (y - 128)) < 2800) -12 else 0
                        if (isCrack) rgb(26, 29, 36)
                        else rgb(78 + smoothNoise + bevel + damp + n / 2, 82 + smoothNoise + bevel + damp + n / 2, 92 + smoothNoise + bevel + damp + n / 2)
                    }
                    TextureKind.WOOD_FLOOR -> {
                        val plank = y / 28
                        val seam = y % 28 < 2 || (x + plank * 67) % 128 < 2
                        val nail = ((x + plank * 67) % 128 in 5..7) && (y % 28 in 5..7 || y % 28 in 21..23)
                        val grain = (sin(x * 0.08 + plank * 1.9 + sin(y * 0.12) * 0.6) * 13 + sin(y * 0.65) * 3).toInt()
                        val polish = (cos(x * 0.03 + y * 0.02) * 7).toInt()
                        val plankTint = ((plank * 11) % 3 - 1) * 5
                        when {
                            nail -> rgb(26, 22, 20)
                            seam -> rgb(22, 14, 10)
                            else -> rgb(106 + grain + polish + plankTint + n / 2, 70 + grain / 2 + polish + plankTint / 2 + n / 2, 45 + grain / 3 + n / 3)
                        }
                    }
                    TextureKind.KITCHEN_TILE -> {
                        val tx = x / 42
                        val ty = y / 42
                        val grout = x % 42 < 3 || y % 42 < 3
                        val light = (tx + ty) % 2 == 0
                        val marble = (sin(x * 0.07 + y * 0.09) * 9).toInt()
                        if (grout) rgb(34, 38, 44)
                        else if (light) rgb(156 + marble + n / 2, 158 + marble + n / 2, 152 + marble + n / 2)
                        else rgb(60 + marble / 2 + n / 2, 66 + marble / 2 + n / 2, 76 + marble / 2 + n / 2)
                    }
                    TextureKind.GARDEN_GRASS -> {
                        val path = abs(x - 128) < 42
                        val cobble = ((x / 24 + y / 24) % 2 == 0) && (x % 24 < 3 || y % 24 < 3)
                        val blade = (sin(x * 0.35 + y * 0.12) * 10 + cos(y * 0.4) * 6).toInt()
                        if (path) {
                            if (cobble) rgb(38, 42, 50)
                            else rgb(82 + smoothNoise + n / 2, 88 + smoothNoise + n / 2, 98 + smoothNoise + n / 2)
                        } else {
                            rgb(34 + n / 2, 72 + blade + n / 2, 46 + n / 2)
                        }
                    }
                    TextureKind.DARK_WOOD -> {
                        val grain = (sin(x * 0.14 + sin(y * 0.04) * 2.5) * 12).toInt()
                        val seam = x % 32 < 2
                        if (seam) rgb(34 + n / 2, 22 + n / 2, 15 + n / 2)
                        else rgb(96 + grain + n / 2, 62 + grain / 2 + n / 2, 38 + grain / 3 + n / 2)
                    }
                    TextureKind.ORNATE_DOOR -> {
                        // Tall royal gothic palace door with vertical oak planks, single arched brass-trimmed panel & outer studs (ZERO cross lines!)
                        val border = x < 16 || x > 239 || y < 14 || y > 241
                        val plankSeam = (x in 44..211) && (x % 42 < 2)
                        val archDx = (x - 128) / 82f
                        val archDy = (y - 76) / 50f
                        val inArchPanel = y in 30..222 && x in 32..223 && (y >= 76 || (archDx * archDx + archDy * archDy) <= 1.0f)
                        val inArchTrim = y in 24..228 && x in 26..229 && !inArchPanel && (y >= 76 || (archDx * archDx + archDy * archDy) <= 1.16f)
                        val stud = (x in 19..23 || x in 232..236) && (y % 42 in 18..22)
                        val grain = (sin(y * 0.07 + x * 0.025) * 8).toInt()
                        when {
                            stud -> rgb(212, 174, 72)
                            border -> rgb(50 + n / 2, 30 + n / 2, 20 + n / 2)
                            inArchTrim -> rgb(150 + n / 2, 112 + n / 2, 54 + n / 2)
                            inArchPanel && plankSeam -> rgb(58 + n / 2, 36 + n / 2, 22 + n / 2)
                            inArchPanel -> rgb(96 + grain + n / 2, 58 + grain / 2 + n / 2, 36 + n / 2)
                            else -> rgb(74 + grain + n / 2, 46 + n / 2, 28 + n / 2)
                        }
                    }
                    TextureKind.IRON_BARS -> {
                        // Vertical forged dungeon bars anchored only at top & bottom rails (ZERO middle crossbar!)
                        val barPeriod = x % 44
                        val bar = barPeriod in 17..26 || y in 10..24 || y in 232..246
                        val rivet = (y in 15..20 || y in 236..242) && barPeriod in 20..23
                        val rust = if (sin(x * 0.18 + y * 0.09) > 0.65) 18 else 0
                        if (bar) {
                            val cylShade = if (barPeriod in 19..21) 34 else if (barPeriod in 24..26) -16 else 0
                            val base = if (rivet) 132 else 74 + cylShade
                            rgba(base + rust + n / 2, base + rust / 2 + n / 2, base + 10 + n / 2, 255)
                        } else {
                            rgba(0, 0, 0, 0)
                        }
                    }
                    TextureKind.CEILING_STONE -> {
                        // Parallel gothic timber ceiling beams over rough stone vaulting (ZERO crossing ribs!)
                        val beam = y % 84 < 14
                        val beamEdge = y % 84 in 14..17
                        when {
                            beam -> rgb(50 + smoothNoise / 2, 34 + smoothNoise / 2, 26)
                            beamEdge -> rgb(36 + n / 2, 28 + n / 2, 26 + n / 2)
                            else -> rgb(68 + smoothNoise + n / 2, 70 + smoothNoise + n / 2, 80 + smoothNoise + n / 2)
                        }
                    }
                    TextureKind.PANEL_METAL -> {
                        val border = x < 12 || x > 243 || y < 12 || y > 243
                        val rivet = (x in 16..22 || x in 234..240) && (y % 48 in 16..22)
                        val gauge = (x - 76) * (x - 76) + (y - 76) * (y - 76) < 780
                        val gaugeInner = (x - 76) * (x - 76) + (y - 76) * (y - 76) < 580
                        val breaker = x in 136..218 && y in 52..204 && (y % 32 in 4..24)
                        val warnStripe = y > 218 && ((x + y) / 14) % 2 == 0
                        when {
                            warnStripe -> rgb(210, 154, 34)
                            border || rivet -> rgb(48, 52, 58)
                            gaugeInner -> rgb(206, 214, 198)
                            gauge -> rgb(38, 42, 46)
                            breaker -> rgb(34, 38, 44)
                            else -> rgb(104 + smoothNoise / 2 + n / 2, 112 + smoothNoise / 2 + n / 2, 120 + smoothNoise / 2 + n / 2)
                        }
                    }
                    TextureKind.HAZARD_WIRE -> {
                        val stripe = ((x + y) / 16) % 2 == 0
                        if (stripe) rgb(225 + n / 2, 165 + n / 2, 32) else rgb(36, 28, 28)
                    }
                    TextureKind.CARPET_CRIMSON -> {
                        // Royal plush crimson velvet runner with double gold filigree borders & woven diamond medallions
                        val outerBorder = x < 18 || x > 237
                        val goldOuter = x in 18..26 || x in 229..237
                        val goldInner = x in 32..36 || x in 219..223
                        val dx = x - 128
                        val dy = (y % 128) - 64
                        val diamond = abs(dx) + abs(dy)
                        val medallion = diamond < 42
                        val medallionGold = diamond in 42..49
                        val innerFleur = (dx * dx + dy * dy) < 220
                        when {
                            goldOuter || goldInner || medallionGold || innerFleur -> rgb(214 + n / 2, 170 + n / 2, 68)
                            outerBorder -> rgb(66 + n / 2, 14, 22)
                            medallion -> rgb(148 + n / 2, 24, 36)
                            else -> rgb(116 + smoothNoise / 2 + n / 2, 18, 28)
                        }
                    }
                    TextureKind.GOTHIC_PORTRAIT -> {
                        val frame = x < 22 || x > 233 || y < 22 || y > 233
                        val innerTrim = x in 22..28 || x in 227..233 || y in 22..28 || y in 227..233
                        val head = (x - 128) * (x - 128) * 2 + (y - 96) * (y - 96) < 1600
                        val cape = y > 130 && abs(x - 128) < (y - 95) * 0.72f
                        val eyes = (y in 88..94) && (x in 112..118 || x in 138..144)
                        when {
                            frame -> rgb(164 + n / 2, 126 + n / 2, 48)
                            innerTrim -> rgb(66, 48, 24)
                            eyes -> rgb(208, 32, 38)
                            head -> rgb(192 + n / 2, 188 + n / 2, 186 + n / 2)
                            cape -> rgb(28, 22, 32)
                            else -> rgb(68 + smoothNoise / 2, 46 + smoothNoise / 2, 46 + smoothNoise / 2)
                        }
                    }
                    TextureKind.BOOKSHELF -> {
                        val shelf = y % 64 < 8 || x < 12 || x > 243
                        val bookIdx = (x / 18 + (y / 64) * 7)
                        val bookGap = x % 18 < 2 || y % 64 in 8..13
                        val spineGold = (y % 64) in 22..25
                        when {
                            shelf -> rgb(76 + n / 2, 50 + n / 2, 32 + n / 2)
                            bookGap -> rgb(24, 18, 16)
                            spineGold -> rgb(198, 162, 68)
                            else -> when (bookIdx % 5) {
                                0 -> rgb(118 + n / 2, 28, 32)
                                1 -> rgb(34, 68 + n / 2, 46)
                                2 -> rgb(42, 54, 92 + n / 2)
                                3 -> rgb(96 + n / 2, 66, 36)
                                else -> rgb(74, 42, 68 + n / 2)
                            }
                        }
                    }
                    TextureKind.DEAD_BARK -> {
                        val ridge = (sin(x * 0.22 + sin(y * 0.06) * 2.0) * 14).toInt()
                        rgb(68 + ridge + n / 2, 56 + ridge + n / 2, 48 + ridge + n / 2)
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
                        val seam = y % 64 == 0 && x % 32 > 8
                        val shade = (sin(x * 0.06) * 8).toInt()
                        if (seam) rgb(148, 140, 126) else rgb(218 + shade + n / 2, 210 + shade + n / 2, 188 + shade + n / 2)
                    }
                    TextureKind.VAMPIRE_COAT -> {
                        // Authentic Count Orlok heavy charcoal-obsidian Victorian wool frock coat with crisp weave & vertical seams
                        val fold = (sin(x * 0.14 + y * 0.03) * 10 + cos(x * 0.28) * 4).toInt()
                        val weave = if ((x + y) % 3 == 0) 5 else -2
                        val seam = if (x % 64 < 2) -10 else 0
                        val base = 34 + fold + weave + seam + n / 3
                        rgb(base, base - 1, base + 7)
                    }
                    TextureKind.VAMPIRE_SKIN -> {
                        // Authentic Nosferatu corpse-ash greenish-pale parchment pallor with gaunt veins & age creases
                        val pore = if ((x * 7 + y * 13) % 23 == 0) -7 else 0
                        val vein = if (sin(x * 0.14 + y * 0.09) > 0.80) -14 else 0
                        val hollow = (sin(x * 0.05) * 6 + cos(y * 0.07) * 5).toInt()
                        rgb(
                            194 + smoothNoise / 2 + hollow + pore + vein,
                            198 + smoothNoise / 2 + hollow + pore + vein / 2,
                            184 + smoothNoise / 2 + hollow + pore
                        )
                    }
                    TextureKind.VAMPIRE_HAIR -> {
                        // Dark charcoal brow/socket shadow & velvet lining tone
                        val strand = (sin(x * 0.45 + y * 0.03) * 8).toInt()
                        rgb(24 + strand + n / 3, 22 + strand + n / 3, 28 + strand + n / 3)
                    }
                    TextureKind.SERVANT_GARB -> {
                        val fold = (sin(x * 0.14 + y * 0.04) * 9).toInt()
                        val weave = if ((x * 3 + y) % 5 == 0) 5 else 0
                        rgb(60 + fold + weave + n / 2, 52 + fold + weave + n / 2, 46 + fold + weave + n / 2)
                    }
                    TextureKind.SERVANT_SKIN -> {
                        val ageSpot = if (sin(x * 0.18 + y * 0.22) > 0.82) -14 else 0
                        val wrinkle = if (y % 26 < 2 && y in 50..180) -10 else 0
                        rgb(186 + wrinkle + ageSpot + smoothNoise / 2 + n / 2, 154 + wrinkle + ageSpot + smoothNoise / 2 + n / 2, 134 + wrinkle + ageSpot + n / 2)
                    }
                    TextureKind.SERVANT_HAIR -> {
                        val strand = (sin(x * 0.48 + y * 0.05) * 14).toInt()
                        rgb(182 + strand + n / 2, 182 + strand + n / 2, 188 + strand + n / 2)
                    }
                    TextureKind.EYE_SCLERA -> {
                        val vein = if (abs(y - 128) < 18 && (x < 70 || x > 186) && (x + y) % 9 == 0) -26 else 0
                        rgb(242, 232 + vein, 232 + vein)
                    }
                    TextureKind.EYE_CRIMSON -> {
                        val dx = x - 128
                        val dy = y - 128
                        val slit = abs(dx) < 22 && abs(dy) < 76
                        val d = sqrt((dx * dx + dy * dy).toFloat())
                        when {
                            slit -> rgb(18, 4, 6)
                            d < 88f -> rgb(225, 32 + (d * 0.4f).toInt(), 32)
                            else -> rgb(245, 220, 220)
                        }
                    }
                    TextureKind.EYE_AMBER -> {
                        val dx = x - 128
                        val dy = y - 128
                        val d = sqrt((dx * dx + dy * dy).toFloat())
                        when {
                            d < 36f -> rgb(14, 12, 10)
                            d < 86f -> rgb(212, 148, 38)
                            else -> rgb(232, 224, 212)
                        }
                    }
                    TextureKind.FABRIC_LINEN -> {
                        val thread = if (x % 6 == 0 || y % 6 == 0) -10 else 6
                        val stain = if ((x - 140) * (x - 140) + (y - 160) * (y - 160) < 1800) -24 else 0
                        rgb(212 + thread + stain + n / 2, 202 + thread + stain + n / 2, 184 + thread + stain + n / 2)
                    }
                    TextureKind.PLAYER_SKIN -> {
                        val knuckle = if (y in 88..110 && (x % 52 in 16..34)) -10 else 0
                        val palmShade = (sin(x * 0.05) * 6 + cos(y * 0.04) * 5).toInt()
                        rgb(214 + knuckle + palmShade + n / 3, 168 + knuckle + palmShade + n / 3, 138 + knuckle + palmShade + n / 3)
                    }
                    TextureKind.PLAYER_SLEEVE -> {
                        val weave = if ((x + y) % 6 == 0) 8 else 0
                        val cuff = y > 218
                        if (cuff) rgb(44 + n / 2, 34 + n / 2, 28 + n / 2)
                        else rgb(54 + weave + n / 2, 60 + weave + n / 2, 70 + weave + n / 2)
                    }
                    TextureKind.GOLD_BRASS -> {
                        val sheen = (sin(x * 0.08 + y * 0.05) * 18).toInt()
                        rgb(228 + sheen + n / 2, 184 + sheen + n / 2, 70 + sheen / 2)
                    }
                    TextureKind.RUSTED_IRON -> {
                        val rust = if (sin(x * 0.12 + y * 0.14) > 0.35) 24 else 0
                        val rivet = (x % 64 in 28..36) && (y % 64 in 28..36)
                        if (rivet) rgb(124, 128, 134)
                        else rgb(74 + rust + smoothNoise + n / 2, 70 + rust / 2 + smoothNoise + n / 2, 78 + smoothNoise + n / 2)
                    }
                    TextureKind.ITEM_GOLD -> rgb(232 + n / 2, 192 + n / 2, 74 + n / 2)
                    TextureKind.ITEM_RED -> rgb(212 + n / 2, 48 + n / 2, 52 + n / 2)
                    TextureKind.ITEM_CYAN -> rgb(88 + n / 2, 194 + n / 2, 214 + n / 2)
                    TextureKind.PARCEL_BOX -> {
                        val tape = x in 112..144
                        val stamp = x in 36..88 && y in 42..78
                        when {
                            stamp -> rgb(165, 42, 42)
                            tape -> rgb(186 + n / 2, 152 + n / 2, 102 + n / 2)
                            else -> rgb(152 + smoothNoise + n / 2, 118 + smoothNoise + n / 2, 82 + smoothNoise + n / 2)
                        }
                    }
                    TextureKind.SKYBOX_NIGHT -> {
                        // Deep gothic twilight-to-midnight indigo-violet sky with Milky Way band & crisp stars (Moon is a separate realistic 3D sphere!)
                        val horizonT = (y.toFloat() / size).coerceIn(0f, 1f)
                        val milkyWay = (sin(x * 0.025 + y * 0.032) * 12 + cos(x * 0.05 - y * 0.04) * 8).toInt().coerceAtLeast(0)
                        val starHash = ((x * 73856093) xor (y * 19349663)) and 0x3FF
                        val isStar = y < 190 && (starHash == 7 || starHash == 513)
                        val isBrightStar = y < 160 && starHash == 31
                        val isVioletStar = y < 170 && starHash == 127
                        when {
                            isBrightStar -> rgb(238, 244, 255)
                            isVioletStar -> rgb(212, 196, 255)
                            isStar -> rgb(168, 178, 216)
                            else -> {
                                val r = (10 + horizonT * 26 + milkyWay / 2).toInt()
                                val g = (10 + horizonT * 20 + milkyWay / 3).toInt()
                                val b = (28 + horizonT * 48 + milkyWay).toInt()
                                rgb(r, g, b)
                            }
                        }
                    }
                    TextureKind.SKY_CLOUDS -> {
                        // Soft translucent moonlit cloud layer that drifts across the skybox
                        val nx = x * 0.048
                        val ny = y * 0.055
                        val fbm = sin(nx + cos(ny * 0.8)) * 0.45 +
                            cos(nx * 2.1 - ny * 1.4) * 0.30 +
                            sin(nx * 4.2 + ny * 3.1) * 0.15 +
                            cos(nx * 7.5 - ny * 6.0) * 0.10
                        val fadeTop = ((y - 16f) / 48f).coerceIn(0f, 1f)
                        val fadeBot = ((240f - y) / 56f).coerceIn(0f, 1f)
                        val density = ((fbm - 0.08) * 1.65).toFloat().coerceIn(0f, 1f) * fadeTop * fadeBot
                        val alpha = (density * 155f).toInt()
                        val silver = (152 + density * 68).toInt()
                        rgba(silver - 8, silver - 2, silver + 28, alpha)
                    }
                    TextureKind.MOON_REALISTIC -> {
                        // Crisp circular gothic full moon (lunar maria, craters & limb darkening) + soft nocturnal silver-blue halo
                        val u = (x + 0.5f) / size - 0.5f
                        val v = (y + 0.5f) / size - 0.5f
                        val rad = sqrt(u * u + v * v)
                        val discR = 0.255f
                        if (rad > 0.495f) {
                            rgba(0, 0, 0, 0)
                        } else if (rad <= discR + 0.012f) {
                            // Inside lunar sphere: spherical normal projection + maria seas + craters + soft limb darkening
                            val nr = (rad / discR).coerceIn(0f, 1f)
                            val limb = (1f - nr * nr * 0.34f).coerceIn(0.62f, 1f)
                            val edgeAlpha = ((discR + 0.010f - rad) / 0.014f).coerceIn(0f, 1f)
                            val mu = u / discR
                            val mv = v / discR
                            val maria = sin(mu * 4.4 + cos(mv * 3.6) * 1.1) * 0.52 +
                                cos(mu * 2.8 - mv * 3.2) * 0.48
                            var shade = if (maria > 0.14) 152f else 212f
                            shade += (sin(mu * 11.0 + mv * 8.5) * 12.0 + cos(mu * 18.0 - mv * 15.0) * 7.0).toFloat()
                            val craters = arrayOf(
                                floatArrayOf(-0.34f, -0.22f, 0.22f),
                                floatArrayOf(0.24f, -0.10f, 0.26f),
                                floatArrayOf(-0.08f, 0.32f, 0.18f),
                                floatArrayOf(0.42f, -0.36f, 0.15f),
                                floatArrayOf(-0.46f, 0.24f, 0.16f),
                                floatArrayOf(0.10f, -0.46f, 0.13f),
                                floatArrayOf(0.32f, 0.36f, 0.19f),
                                floatArrayOf(-0.18f, 0.04f, 0.12f)
                            )
                            for (c in craters) {
                                val cd = sqrt((mu - c[0]) * (mu - c[0]) + (mv - c[1]) * (mv - c[1]))
                                val cr = c[2]
                                if (cd < cr * 0.80f) shade -= 26f
                                else if (cd < cr * 1.06f) shade += 16f
                            }
                            val lum = ((shade + n * 0.4f) * limb).toInt().coerceIn(98, 246)
                            val haloFill = 0.42f
                            val a = ((edgeAlpha + (1f - edgeAlpha) * haloFill) * 255f).toInt().coerceIn(0, 255)
                            rgba((lum * 0.94f).toInt(), (lum * 0.96f).toInt(), (lum + 10).coerceAtMost(255), a)
                        } else {
                            // Soft atmospheric silver-indigo moonlight corona outside lunar disc
                            val haloT = ((0.495f - rad) / (0.495f - discR)).coerceIn(0f, 1f)
                            val glow = haloT * haloT * haloT
                            val a = (glow * 108f).toInt().coerceIn(0, 255)
                            rgba(168, 184, 224, a)
                        }
                    }
                    TextureKind.STAINED_GLASS_WINDOW -> {
                        // Tall Gothic palace stained-glass window: luminous White & Violet diamond lattice + concentric moon rings (ZERO crosses!)
                        val frame = x < 14 || x > 241 || y < 14 || y > 241
                        val dx = x - 128
                        val archCenterY = 74
                        val inArch = y < archCenterY && (dx * dx + (y - archCenterY) * (y - archCenterY)) > 114 * 114
                        val leadDiamond = ((x + y) % 34 < 3) || ((x - y + 512) % 34 < 3)
                        // Concentric moon rings in upper arch (ZERO cross spokes!)
                        val roseD = sqrt((dx * dx + (y - 62) * (y - 62)).toFloat())
                        val moonRing = roseD in 32f..37f || roseD in 16f..20f
                        val cellId = ((x + y) / 34) + ((x - y + 512) / 34)
                        val isVioletPane = (cellId % 2 == 0) || (roseD in 20f..32f)
                        when {
                            frame || inArch -> rgb(34, 30, 40)
                            moonRing -> rgb(44, 38, 54)
                            leadDiamond -> rgb(62, 54, 74)
                            isVioletPane -> {
                                // Luminous royal lavender-violet stained glass!
                                val glow = (sin(x * 0.05 + y * 0.04) * 16).toInt()
                                rgb(188 + glow + n / 2, 134 + glow + n / 2, 245 + n / 3)
                            }
                            else -> {
                                // Luminous frosty moonlit white-silver glass!
                                val glow = (cos(x * 0.06 - y * 0.05) * 10).toInt()
                                rgb(238 + glow, 236 + glow, 252)
                            }
                        }
                    }
                    TextureKind.MOONLIGHT_BEAM -> {
                        // Soft translucent pale white-violet moonlight shaft/pool with smooth radial & edge feathering
                        val fx = (x - 128f) / 128f
                        val fy = y / 256f
                        val edgeX = (1f - fx * fx).coerceIn(0f, 1f)
                        val fadeY = (1f - fy).coerceIn(0f, 1f) * ((fy * 5f).coerceIn(0f, 1f))
                        val alpha = (edgeX * edgeX * fadeY * 140f).toInt()
                        rgba(220, 206, 255, alpha)
                    }
                    TextureKind.BARREL_WOOD -> {
                        // Curved oak barrel staves with dark iron hoops & brass rivets
                        val ironHoop = y in 26..44 || y in 118..134 || y in 210..228
                        val rivet = ironHoop && (x % 32 in 13..18) && (y % 92 in 32..38 || y in 123..129)
                        val staveSeam = x % 24 < 2
                        val grain = (sin(y * 0.14 + (x / 24) * 2.1) * 12).toInt()
                        when {
                            rivet -> rgb(148, 146, 152)
                            ironHoop -> rgb(54 + smoothNoise / 2, 52 + smoothNoise / 2, 60 + smoothNoise / 2)
                            staveSeam -> rgb(38, 24, 15)
                            else -> rgb(118 + grain + n / 2, 78 + grain / 2 + n / 2, 46 + grain / 3 + n / 2)
                        }
                    }
                    TextureKind.MOUNTAIN_ROCK -> {
                        // Dramatic moonlit gothic alpine cliffs with pale silver-blue snow on upper peaks
                        val ridge = (sin(x * 0.08 + y * 0.05) * 18 + cos(x * 0.16 - y * 0.09) * 10).toInt()
                        val snowLine = 74 + (sin(x * 0.07) * 24 + cos(x * 0.15) * 12).toInt()
                        if (y < snowLine) {
                            val sBase = (164 + ridge / 2 + n / 2).coerceIn(120, 224)
                            rgb(sBase - 8, sBase - 2, sBase + 22)
                        } else {
                            val rBase = (56 + ridge + n / 2).coerceIn(28, 108)
                            rgb(rBase - 4, rBase, rBase + 16)
                        }
                    }
                    TextureKind.LAB_TILE -> {
                        // Clinical aged Victorian asylum/mad-scientist greenish-slate laboratory tiles
                        val gx = x % 48; val gy = y % 48
                        val grout = gx < 3 || gy < 3
                        val stain = (sin(x * 0.05 + y * 0.09) * 12 + cos(x * 0.13) * 6).toInt()
                        if (grout) rgb(34, 42, 38)
                        else rgb(78 + stain + n / 2, 102 + stain + n / 2, 90 + stain + n / 2)
                    }
                    TextureKind.MINE_ROCK -> {
                        // Jagged dark iron-veined cavern rock for the Mine Tunnel & Stone Sealing Wall
                        val strata = (sin(y * 0.14 + sin(x * 0.05) * 3.0) * 16).toInt()
                        val crack = ((x * 7 + y * 13) % 89 < 2) || ((x * 11 - y * 5 + 512) % 97 < 2)
                        val oreGlint = ((x * 17 + y * 29) % 211 == 0)
                        when {
                            oreGlint -> rgb(148, 134, 96)
                            crack -> rgb(26, 23, 24)
                            else -> rgb(66 + strata + n, 60 + strata + n, 56 + strata + n)
                        }
                    }
                    TextureKind.SAFE_METAL -> {
                        // Heavy brushed steel safe door with brass combination dial & riveted frame
                        val border = x < 18 || x > 238 || y < 18 || y > 238
                        val rivet = border && (x % 28 in 8..13) && (y % 28 in 8..13)
                        val dx = x - 128f; val dy = y - 124f
                        val dist = sqrt(dx * dx + dy * dy)
                        val dialRing = dist in 24f..34f
                        val dialCore = dist < 16f
                        val brush = (sin(y * 0.35) * 6).toInt()
                        when {
                            rivet -> rgb(142, 146, 152)
                            dialRing -> rgb(192, 162, 74)
                            dialCore -> rgb(44, 46, 52)
                            border -> rgb(48 + brush, 52 + brush, 58 + brush)
                            else -> rgb(74 + brush + n / 2, 80 + brush + n / 2, 88 + brush + n / 2)
                        }
                    }
                    TextureKind.ALPHA2_SIGN_TEX -> {
                        // Dark weathered gothic oak signboard base (text drawn cleanly via Canvas below!)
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
                        // Stained ivory butcher/chef linen apron with faint dark crimson smudges
                        val weave = ((x / 4 + y / 4) % 2) * 5
                        val smudge = (sin(x * 0.06 + y * 0.07) * cos(x * 0.04 - y * 0.09))
                        if (smudge > 0.62) rgb(128 + n, 48 + n / 2, 46 + n / 2)
                        else rgb(214 - weave + n / 2, 204 - weave + n / 2, 188 - weave + n / 2)
                    }
                    TextureKind.SCIENTIST_COAT -> {
                        // Aged pale-sage Victorian laboratory coat with buttoned lapel seam
                        val seam = x in 124..132
                        val weave = (sin(y * 0.25) * 4).toInt()
                        if (seam) rgb(92, 102, 94)
                        else rgb(186 + weave + n / 2, 198 + weave + n / 2, 184 + weave + n / 2)
                    }
                    TextureKind.GIANT_SKIN -> {
                        // Pale rocky subterranean flesh with dark bandage strips & scarred veins
                        val band = y in 62..82 || y in 164..186
                        val bump = (sin(x * 0.10 + y * 0.12) * 14 + cos(x * 0.19 - y * 0.08) * 8).toInt()
                        if (band) rgb(126 + n, 118 + n, 102 + n)
                        else rgb(118 + bump + n, 114 + bump + n, 108 + bump + n)
                    }
                    TextureKind.PRISON_WALL -> {
                        // Cold damp basement dungeon blocks with deep soot mortar & iron rust drips
                        val row = y / 42
                        val off = if (row % 2 == 0) 0 else 56
                        val bx = (x + off) % 112
                        val by = y % 42
                        val mortar = bx < 5 || by < 5
                        val topEdge = by in 5..8 && !mortar
                        val botShadow = by >= 38 && !mortar
                        val damp = (sin(x * 0.06 + y * 0.04) * 12 + cos(x * 0.11 - y * 0.09) * 8).toInt()
                        val rustStreak = (x % 73 in 12..15) && y > 90 && (sin(y * 0.05) > -0.3)
                        when {
                            mortar -> rgb(24 + n / 2, 26 + n / 2, 30 + n / 2)
                            rustStreak -> rgb(66 + n, 46 + n / 2, 38 + n / 2)
                            topEdge -> rgb(84 + damp + n, 88 + damp + n, 94 + damp + n)
                            botShadow -> rgb(42 + damp / 2, 45 + damp / 2, 50 + damp / 2)
                            else -> rgb(62 + damp + n, 66 + damp + n, 72 + damp + n)
                        }
                    }
                    TextureKind.PALACE_WALLPAPER -> {
                        // Main Floor Gothic Victorian: dark carved wood wainscoting below + burgundy damask wallpaper above
                        when {
                            y < 14 -> {
                                // Crown cornice dark oak molding
                                val bevel = if (y in 4..7) 16 else 0
                                rgb(48 + bevel + n / 2, 32 + bevel / 2 + n / 2, 24 + n / 2)
                            }
                            y in 156..166 -> {
                                // Carved chair rail with antique brass trim line
                                if (y in 160..162) rgb(146 + n, 116 + n, 58 + n)
                                else rgb(52 + n / 2, 34 + n / 2, 24 + n / 2)
                            }
                            y > 166 -> {
                                // Lower dark oak wainscoting panels
                                val px = x % 64
                                val py = y - 166
                                val frame = px in 6..9 || px in 54..57 || py in 8..11 || py in 76..79
                                val grain = (sin(x * 0.16 + y * 0.03) * 6).toInt()
                                if (frame) rgb(34 + n / 2, 22 + n / 2, 16 + n / 2)
                                else rgb(58 + grain + n / 2, 38 + grain / 2 + n / 2, 27 + grain / 3 + n / 2)
                            }
                            else -> {
                                // Upper burgundy-obsidian gothic damask brocade wallpaper
                                val stripe = ((x / 16) % 2) * 10
                                val dx = ((x % 32) - 16)
                                val dy = ((y % 32) - 16)
                                val motif = (abs(dx) + abs(dy) in 7..10) || (dx * dx + dy * dy < 14)
                                val age = (sin(x * 0.05 + y * 0.07) * 8).toInt()
                                if (motif) rgb(88 + stripe + age + n / 2, 30 + age / 2, 36 + age / 2)
                                else rgb(58 + stripe + age + n / 2, 22 + age / 3, 28 + age / 3)
                            }
                        }
                    }
                    TextureKind.ROYAL_WALL -> {
                        // Kings' Floor opulent ebony-crimson paneled walls with ornate gold-leaf moldings
                        val px = x % 85
                        val goldTrim = y in 12..16 || y in 168..172 || y in 236..240 ||
                            (y in 24..160 && (px in 8..10 || px in 74..76))
                        val archCenter = abs(px - 42)
                        val gothicArch = y in 28..74 && abs((archCenter * archCenter) / 14 + (y - 28) - 44) < 3
                        val velvet = (sin(x * 0.08) * 6 + cos(y * 0.09) * 6).toInt()
                        when {
                            goldTrim || gothicArch -> rgb(182 + n, 146 + n, 68 + n)
                            y > 172 -> {
                                // Dark veined marble royal dado baseboard
                                val vein = if ((x * 3 + y * 5) % 41 < 2) 22 else 0
                                rgb(38 + vein + n / 2, 34 + vein + n / 2, 42 + vein + n / 2)
                            }
                            px in 11..73 && y in 24..160 -> rgb(74 + velvet + n / 2, 22 + velvet / 3, 28 + velvet / 3)
                            else -> rgb(36 + n / 2, 24 + n / 2, 28 + n / 2)
                        }
                    }
                    TextureKind.KITCHEN_WALL -> {
                        // Vintage glazed ceramic kitchen & bathroom subway tiles with aged grout & warm dado
                        if (y > 192) {
                            val grain = (sin(y * 0.14) * 5).toInt()
                            rgb(62 + grain + n / 2, 56 + grain + n / 2, 50 + grain + n / 2)
                        } else {
                            val row = y / 24
                            val tx = (x + (row % 2) * 24) % 48
                            val ty = y % 24
                            val grout = tx < 3 || ty < 3
                            val gloss = if (ty in 4..7 && !grout) 14 else 0
                            val patina = (sin(x * 0.04 + y * 0.05) * 9).toInt()
                            if (grout) rgb(52 + n / 2, 50 + n / 2, 46 + n / 2)
                            else rgb(148 + gloss + patina + n / 2, 142 + gloss + patina + n / 2, 128 + gloss + patina + n / 2)
                        }
                    }
                    TextureKind.LIBRARY_WALL -> {
                        // Mahogany recessed library study wall with dark carved pilasters & antique green felt inlay
                        val px = x % 64
                        val pilaster = px < 10 || px > 54
                        val molding = y < 16 || y > 224 || y in 176..184
                        val goldLine = y == 16 || y == 178 || y == 224
                        val grain = (sin(y * 0.12 + x * 0.04) * 7).toInt()
                        when {
                            goldLine -> rgb(164 + n, 132 + n, 62 + n)
                            pilaster || molding -> rgb(56 + grain + n / 2, 34 + grain / 2, 22 + grain / 3)
                            y > 184 -> rgb(44 + grain + n / 2, 28 + grain / 2, 18 + grain / 3)
                            else -> rgb(32 + grain / 2 + n / 2, 54 + grain / 2 + n / 2, 42 + grain / 2 + n / 2)
                        }
                    }
                    TextureKind.CONTACT_SHADOW -> {
                        val dx = (x - 128f) / 118f
                        val dy = (y - 128f) / 118f
                        val r2 = dx * dx + dy * dy
                        val f = (1f - r2).coerceIn(0f, 1f)
                        val alpha = (f * f * 220f).toInt()
                        rgba(5, 4, 10, alpha)
                    }
                    TextureKind.YELLOW_MAZE_WALL -> {
                        // Eerie aged damp mustard-yellow wallpaper with subtle vertical damask stripes & water stains
                        val stripe = if ((x / 16) % 2 == 0) 10 else -8
                        val damp = if (y > 195) -((y - 195) / 2) else 0
                        val stain = (sin(x * 0.045 + y * 0.032) * 14).toInt()
                        val trim = if (y < 14 || y > 238) -32 else 0
                        rgb(184 + stripe + damp + stain + trim + n, 152 + stripe + damp + stain + trim + n, 56 + damp / 2 + n / 2)
                    }
                    TextureKind.YELLOW_MAZE_FLOOR -> {
                        // Damp worn ochre-amber carpeted maze floor with woven flecks
                        val weave = if (((x / 4) + (y / 4)) % 2 == 0) 8 else -7
                        val blot = (sin(x * 0.06) * cos(y * 0.06) * 14).toInt()
                        rgb(122 + weave + blot + n, 102 + weave + blot + n, 44 + blot / 2 + n / 2)
                    }
                    TextureKind.FOREST_GROUND -> {
                        // Moonlit dark pine needles, damp moss & nocturnal forest loam
                        val moss = (sin(x * 0.07 + y * 0.05) * 12).toInt()
                        val twig = if ((x * 5 + y * 9) % 43 < 2) -10 else 0
                        rgb(22 + twig + n / 2, 36 + moss + twig + n / 2, 26 + moss / 2 + n / 2)
                    }
                    TextureKind.STATUE_STONE -> {
                        // Weathered gothic cathedral marble & lichen-streaked dark granite for Nosferatu statues
                        val vein = (sin(x * 0.05 + y * 0.08) * 14).toInt()
                        val moss = if (y > 175 && ((x + y) % 7 < 2)) 12 else 0
                        rgb(104 + vein + n, 108 + vein + moss + n, 114 + vein + n)
                    }
                    TextureKind.GENIE_AURA -> {
                        // Luminous mystical turquoise-gold genie silk & celestial glow
                        val swirl = (sin(x * 0.06 + sin(y * 0.05) * 3.0) * 26).toInt()
                        val goldRim = if (y % 48 < 5) 45 else 0
                        rgb(46 + goldRim + n, 182 + swirl + n, 212 + swirl / 2 + n)
                    }
                    TextureKind.GHOST_GREEN -> {
                        // Spectral ectoplasmic neon-emerald shroud for Flying Nosferatu Ghosts
                        val wisp = (sin(x * 0.09 + y * 0.07) * 32).toInt()
                        rgb(42 + wisp / 2 + n, 224 + wisp / 2 + n, 108 + wisp / 2 + n)
                    }
                    TextureKind.SPIDER_DARK -> {
                        // Bristled obsidian chitin & dusty dark arachnid fur
                        val bristle = if ((x + y * 3) % 7 == 0) 14 else -6
                        val sheen = (sin(x * 0.08) * 10).toInt()
                        rgb(26 + bristle + sheen + n / 2, 22 + bristle + n / 2, 30 + bristle + sheen + n / 2)
                    }
                    TextureKind.SPIDER_CUTE -> {
                        // Soft pastel lavender-pink plush knit for Cute Spider Mode!
                        val knit = if (((x / 6) + (y / 6)) % 2 == 0) 10 else -8
                        val sparkle = if ((x * 13 + y * 7) % 97 == 0) 35 else 0
                        rgb(232 + knit + sparkle + n / 2, 162 + knit + sparkle + n / 2, 218 + knit + sparkle + n / 2)
                    }
                    TextureKind.BETA_SIGN_TEX -> {
                        val border = x < 14 || x > 241 || y < 14 || y > 241
                        if (border) rgb(146 + n, 108 + n, 46 + n)
                        else rgb(36 + n / 2, 26 + n / 2, 32 + n / 2)
                    }
                }
                bmp.setPixel(x, y, color)
            }
        }

        if (kind == TextureKind.ALPHA2_SIGN_TEX || kind == TextureKind.BETA_SIGN_TEX) {
            val canvas = Canvas(bmp)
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

    private fun inUpperPanelOrLower(a: Boolean, b: Boolean): Boolean = a || b

    private fun rgb(r: Int, g: Int, b: Int): Int {
        return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }

    private fun rgba(r: Int, g: Int, b: Int, a: Int): Int {
        return Color.argb(a.coerceIn(0, 255), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }
}
