package com.example.game.render

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.abs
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
    PARCEL_BOX
}

object Ps1Textures {
    fun loadAllTextures(): Map<TextureKind, Int> {
        val map = mutableMapOf<TextureKind, Int>()
        TextureKind.entries.forEach { kind ->
            val bmp = generateBitmap(kind)
            val texId = uploadTexture(bmp, cutoutAlpha = (kind == TextureKind.IRON_BARS))
            bmp.recycle()
            map[kind] = texId
        }
        return map
    }

    private fun uploadTexture(bitmap: Bitmap, cutoutAlpha: Boolean): Int {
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
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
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
                        val row = y / 40
                        val offset = if (row % 2 == 0) 0 else 44
                        val bx = (x + offset) % 88
                        val by = y % 40
                        val isMortar = by < 3 || bx < 3
                        val topHighlight = if (by in 3..5 || bx in 3..5) 14 else 0
                        val botShadow = if (by >= 36 || bx >= 84) -16 else 0
                        val blockTone = (((row * 7 + (x + offset) / 88 * 13) % 5) - 2) * 4
                        val wainscot = y > 202
                        val dadoRail = y in 196..202
                        val stoneGrain = smoothNoise + n / 2
                        when {
                            dadoRail -> rgb(58 + n, 44 + n, 34 + n)
                            wainscot -> {
                                val panel = ((x % 64) in 8..56) && (y in 210..246)
                                val pShade = if (panel) 10 else -6
                                rgb(64 + pShade + n / 2, 46 + pShade + n / 2, 34 + pShade + n / 2)
                            }
                            isMortar -> rgb(36 + n / 2, 38 + n / 2, 44 + n / 2)
                            else -> {
                                val base = 92 + blockTone + topHighlight + botShadow + stoneGrain
                                rgb(base - 2, base, base + 6)
                            }
                        }
                    }
                    TextureKind.BASEMENT_FLOOR -> {
                        val row = y / 64
                        val bx = (x + row * 32) % 64
                        val by = y % 64
                        val isCrack = bx < 3 || by < 3
                        val bevel = if (bx in 3..5 || by in 3..5) 8 else if (bx >= 60 || by >= 60) -10 else 0
                        val damp = if (((x - 128) * (x - 128) + (y - 128) * (y - 128)) < 2600) -10 else 0
                        if (isCrack) rgb(32, 35, 40)
                        else rgb(74 + smoothNoise + bevel + damp + n / 2, 78 + smoothNoise + bevel + damp + n / 2, 86 + smoothNoise + bevel + damp + n / 2)
                    }
                    TextureKind.WOOD_FLOOR -> {
                        val plank = y / 28
                        val seam = y % 28 < 2 || (x + plank * 67) % 128 < 2
                        val nail = ((x + plank * 67) % 128 in 5..7) && (y % 28 in 5..7 || y % 28 in 21..23)
                        val grain = (sin(x * 0.08 + plank * 1.9) * 10 + sin(y * 0.65) * 3).toInt()
                        when {
                            nail -> rgb(30, 26, 24)
                            seam -> rgb(26, 18, 14)
                            else -> rgb(96 + grain + n / 2, 66 + grain / 2 + n / 2, 44 + grain / 3 + n / 3)
                        }
                    }
                    TextureKind.KITCHEN_TILE -> {
                        val tx = x / 42
                        val ty = y / 42
                        val grout = x % 42 < 3 || y % 42 < 3
                        val light = (tx + ty) % 2 == 0
                        val marble = (sin(x * 0.07 + y * 0.09) * 9).toInt()
                        if (grout) rgb(34, 38, 42)
                        else if (light) rgb(148 + marble + n / 2, 150 + marble + n / 2, 142 + marble + n / 2)
                        else rgb(62 + marble / 2 + n / 2, 68 + marble / 2 + n / 2, 74 + marble / 2 + n / 2)
                    }
                    TextureKind.GARDEN_GRASS -> {
                        val path = abs(x - 128) < 42
                        val cobble = ((x / 24 + y / 24) % 2 == 0) && (x % 24 < 3 || y % 24 < 3)
                        val blade = (sin(x * 0.35 + y * 0.12) * 10 + cos(y * 0.4) * 6).toInt()
                        if (path) {
                            if (cobble) rgb(38, 42, 48)
                            else rgb(78 + smoothNoise + n / 2, 84 + smoothNoise + n / 2, 92 + smoothNoise + n / 2)
                        } else {
                            rgb(34 + n / 2, 68 + blade + n / 2, 44 + n / 2)
                        }
                    }
                    TextureKind.DARK_WOOD -> {
                        val grain = (sin(x * 0.14 + sin(y * 0.04) * 2.5) * 11).toInt()
                        val seam = x % 32 < 2
                        if (seam) rgb(36 + n / 2, 24 + n / 2, 16 + n / 2)
                        else rgb(92 + grain + n / 2, 60 + grain / 2 + n / 2, 38 + grain / 3 + n / 2)
                    }
                    TextureKind.ORNATE_DOOR -> {
                        val frame = x < 18 || x > 237 || y < 18 || y > 237
                        val midBar = abs(x - 128) < 7 || abs(y - 128) < 7
                        val panel = (x in 34..108 || x in 148..222) && (y in 34..108 || y in 148..222)
                        val bevel = (x in 30..34 || x in 108..112 || x in 144..148 || x in 222..226) && (y in 30..112 || y in 144..226)
                        val brassKnob = (x - 204) * (x - 204) + (y - 134) * (y - 134) < 140
                        val keyhole = (x in 199..209 && y in 148..164)
                        val grain = (sin(y * 0.08 + x * 0.02) * 7).toInt()
                        when {
                            brassKnob -> rgb(224 + n / 2, 184 + n / 2, 72)
                            keyhole -> rgb(20, 18, 20)
                            frame || midBar -> rgb(54 + n / 2, 36 + n / 2, 24 + n / 2)
                            bevel -> rgb(108 + n / 2, 74 + n / 2, 48 + n / 2)
                            panel -> rgb(88 + grain + n / 2, 58 + grain / 2 + n / 2, 38 + n / 2)
                            else -> rgb(72 + grain + n / 2, 48 + n / 2, 32 + n / 2)
                        }
                    }
                    TextureKind.IRON_BARS -> {
                        val barPeriod = x % 44
                        val bar = barPeriod in 17..26 || y in 14..28 || y in 122..132 || y in 228..244
                        val rivet = (y in 18..24 || y in 125..129 || y in 233..239) && barPeriod in 20..23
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
                        val beam = y % 84 < 14
                        val rib = x % 128 < 8
                        when {
                            beam -> rgb(48 + smoothNoise / 2, 34 + smoothNoise / 2, 26)
                            rib -> rgb(58 + n / 2, 60 + n / 2, 66 + n / 2)
                            else -> rgb(64 + smoothNoise + n / 2, 66 + smoothNoise + n / 2, 74 + smoothNoise + n / 2)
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
                        val border = x < 24 || x > 231
                        val goldTrim = x in 24..32 || x in 223..231
                        val dx = x - 128
                        val dy = (y % 128) - 64
                        val medallion = (dx * dx + dy * dy) < 1100
                        val medallionRing = (dx * dx + dy * dy) in 1100..1350
                        when {
                            goldTrim || medallionRing -> rgb(192 + n / 2, 152 + n / 2, 62)
                            border -> rgb(68 + n / 2, 16, 20)
                            medallion -> rgb(138 + n / 2, 26, 34)
                            else -> rgb(108 + smoothNoise / 2 + n / 2, 20, 26)
                        }
                    }
                    TextureKind.GOTHIC_PORTRAIT -> {
                        val frame = x < 22 || x > 233 || y < 22 || y > 233
                        val innerTrim = x in 22..28 || x in 227..233 || y in 22..28 || y in 227..233
                        val head = (x - 128) * (x - 128) * 2 + (y - 96) * (y - 96) < 1600
                        val cape = y > 130 && abs(x - 128) < (y - 95) * 0.72f
                        val eyes = (y in 88..94) && (x in 112..118 || x in 138..144)
                        when {
                            frame -> rgb(148 + n / 2, 114 + n / 2, 46)
                            innerTrim -> rgb(66, 48, 24)
                            eyes -> rgb(200, 32, 38)
                            head -> rgb(188 + n / 2, 184 + n / 2, 180 + n / 2)
                            cape -> rgb(28, 22, 30)
                            else -> rgb(68 + smoothNoise / 2, 46 + smoothNoise / 2, 44 + smoothNoise / 2)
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
                        val dist = sqrt(((x - 128) * (x - 128) + (y - 144) * (y - 144)).toFloat())
                        when {
                            dist < 44f -> rgb(255, 244, 175)
                            dist < 84f -> rgb(255, 166, 48)
                            else -> rgb(212, 68, 18)
                        }
                    }
                    TextureKind.BONE -> {
                        val seam = y % 64 == 0 && x % 32 > 8
                        val shade = (sin(x * 0.06) * 8).toInt()
                        if (seam) rgb(148, 140, 126) else rgb(218 + shade + n / 2, 210 + shade + n / 2, 188 + shade + n / 2)
                    }
                    TextureKind.VAMPIRE_COAT -> {
                        val fold = (sin(x * 0.16 + y * 0.04) * 8).toInt()
                        val weave = if ((x + y) % 4 == 0) 4 else 0
                        rgb(28 + fold + weave + n / 3, 24 + fold + weave + n / 3, 34 + fold + weave + n / 3)
                    }
                    TextureKind.VAMPIRE_SKIN -> {
                        val pore = if ((x * 7 + y * 13) % 23 == 0) -6 else 0
                        val vein = if (sin(x * 0.14 + y * 0.08) > 0.85) -10 else 0
                        rgb(208 + smoothNoise / 2 + pore + vein, 206 + smoothNoise / 2 + pore, 216 + smoothNoise / 2 + pore)
                    }
                    TextureKind.VAMPIRE_HAIR -> {
                        val strand = (sin(x * 0.45 + y * 0.03) * 10).toInt()
                        val silverStreak = if (x in 114..132) 22 else 0
                        rgb(22 + strand + silverStreak + n / 3, 22 + strand + silverStreak + n / 3, 28 + strand + silverStreak + n / 3)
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
                        rgb(208 + thread + stain + n / 2, 198 + thread + stain + n / 2, 180 + thread + stain + n / 2)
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
                        rgb(220 + sheen + n / 2, 178 + sheen + n / 2, 66 + sheen / 2)
                    }
                    TextureKind.RUSTED_IRON -> {
                        val rust = if (sin(x * 0.12 + y * 0.14) > 0.35) 26 else 0
                        val rivet = (x % 64 in 28..36) && (y % 64 in 28..36)
                        if (rivet) rgb(124, 128, 134)
                        else rgb(74 + rust + smoothNoise + n / 2, 70 + rust / 2 + smoothNoise + n / 2, 76 + smoothNoise + n / 2)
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
                }
                bmp.setPixel(x, y, color)
            }
        }
        return bmp
    }

    private fun rgb(r: Int, g: Int, b: Int): Int {
        return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }

    private fun rgba(r: Int, g: Int, b: Int, a: Int): Int {
        return Color.argb(a.coerceIn(0, 255), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }
}
