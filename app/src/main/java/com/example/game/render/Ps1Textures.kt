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
    DEAD_BARK,
    TORCH_FLAME,
    BONE,
    VAMPIRE_COAT,
    VAMPIRE_SKIN,
    SERVANT_GARB,
    SERVANT_SKIN,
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
            val texId = uploadNearestTexture(bmp)
            bmp.recycle()
            map[kind] = texId
        }
        return map
    }

    private fun uploadNearestTexture(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        // PS1 crisp nearest-neighbor filtering
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        return id
    }

    private fun generateBitmap(kind: TextureKind): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val rng = Random(kind.ordinal * 997 + 13)

        for (y in 0 until size) {
            for (x in 0 until size) {
                val n = rng.nextInt(-10, 11)
                val color = when (kind) {
                    TextureKind.STONE_WALL -> {
                        val row = y / 24
                        val offset = if (row % 2 == 0) 0 else 24
                        val bx = (x + offset) % 48
                        val by = y % 24
                        val isMortar = by < 2 || bx < 2
                        val bevel = if (by in 2..3 || bx in 2..3) 16 else if (by >= 22 || bx >= 46) -14 else 0
                        val wainscot = if (y > 98) -18 else 0
                        val trimLine = y in 95..97
                        val moss = if (y > 88 && ((x * 7 + y * 3) % 19 == 0)) -12 else 0
                        when {
                            trimLine -> rgb(56 + n / 2, 52 + n / 2, 48 + n / 2)
                            isMortar -> rgb(52 + n / 2, 56 + n / 2, 66 + n / 2)
                            else -> rgb(104 + n + bevel + wainscot + moss, 110 + n + bevel + wainscot, 124 + n + bevel + wainscot - moss)
                        }
                    }
                    TextureKind.BASEMENT_FLOOR -> {
                        val bx = (x + (y / 32) * 16) % 32
                        val by = y % 32
                        val isCrack = bx < 2 || by < 2
                        val puddle = ((x - 64) * (x - 64) + (y - 64) * (y - 64)) < 750
                        val shade = if (puddle) -12 else 0
                        if (isCrack) rgb(44, 48, 56)
                        else rgb(84 + n + shade, 90 + n + shade, 102 + n + shade)
                    }
                    TextureKind.WOOD_FLOOR -> {
                        val plank = y / 16
                        val seam = y % 16 < 2 || (x + plank * 37) % 64 < 2
                        val grain = (sin((x * 0.14f + plank * 1.3f).toDouble()) * 8).toInt()
                        if (seam) rgb(38, 28, 22)
                        else rgb(106 + grain + n / 2, 78 + grain / 2 + n / 2, 58 + n / 3)
                    }
                    TextureKind.KITCHEN_TILE -> {
                        val tx = x / 24
                        val ty = y / 24
                        val grout = x % 24 < 2 || y % 24 < 2
                        val light = (tx + ty) % 2 == 0
                        if (grout) rgb(46, 50, 56)
                        else if (light) rgb(156 + n / 2, 160 + n / 2, 152 + n / 2)
                        else rgb(78 + n / 2, 86 + n / 2, 92 + n / 2)
                    }
                    TextureKind.GARDEN_GRASS -> {
                        val path = abs(x - 64) < 22
                        val cobble = ((x / 16 + y / 16) % 2 == 0) && (x % 16 < 2 || y % 16 < 2)
                        val tuft = if ((x * 13 + y * 17) % 17 == 0) 18 else 0
                        if (path) {
                            if (cobble) rgb(52, 58, 64) else rgb(88 + n, 94 + n, 102 + n)
                        } else {
                            rgb(42 + n / 2, 78 + n + tuft, 56 + n / 2)
                        }
                    }
                    TextureKind.DARK_WOOD -> {
                        val verticalGrain = (x % 14 < 2) || ((y + x * 2) % 31 == 0)
                        if (verticalGrain) rgb(56 + n / 2, 38 + n / 2, 28 + n / 2)
                        else rgb(112 + n, 78 + n / 2, 54 + n / 2)
                    }
                    TextureKind.ORNATE_DOOR -> {
                        val frame = x < 10 || x > 117 || y < 10 || y > 117
                        val midBar = abs(x - 64) < 4 || abs(y - 64) < 4
                        val panel = (x in 18..54 || x in 74..110) && (y in 18..54 || y in 74..110)
                        val brassKnob = (x - 102) * (x - 102) + (y - 68) * (y - 68) < 48
                        when {
                            brassKnob -> rgb(225 + n / 2, 185 + n / 2, 72)
                            frame || midBar -> rgb(64 + n / 2, 42 + n / 2, 30 + n / 2)
                            panel -> rgb(96 + n, 66 + n / 2, 46 + n / 2)
                            else -> rgb(80 + n / 2, 54 + n / 2, 38 + n / 2)
                        }
                    }
                    TextureKind.IRON_BARS -> {
                        // True alpha-cutout vertical iron bars & horizontal crossbeams!
                        val bar = (x % 24) in 9..14 || y in 8..16 || y in 60..66 || y in 112..120
                        val rust = if ((x * 5 + y * 9) % 11 == 0) 24 else 0
                        if (bar) {
                            val highlight = if ((x % 24) == 10) 28 else 0
                            rgba(88 + rust + highlight + n / 2, 88 + rust / 2 + highlight + n / 2, 98 + highlight + n / 2, 255)
                        } else {
                            rgba(0, 0, 0, 0)
                        }
                    }
                    TextureKind.CEILING_STONE -> {
                        val beam = y % 42 < 7
                        if (beam) rgb(56 + n / 2, 44 + n / 2, 36 + n / 2)
                        else rgb(68 + n, 72 + n, 82 + n)
                    }
                    TextureKind.PANEL_METAL -> {
                        val border = x < 8 || x > 119 || y < 8 || y > 119
                        val gauge = (x - 42) * (x - 42) + (y - 42) * (y - 42) < 190
                        val switches = x in 70..104 && y in 30..92 && (y % 18 < 10)
                        when {
                            border -> rgb(54, 58, 64)
                            gauge -> rgb(180, 210, 195)
                            switches -> rgb(42, 46, 52)
                            else -> rgb(106 + n / 2, 114 + n / 2, 120 + n / 2)
                        }
                    }
                    TextureKind.HAZARD_WIRE -> {
                        val stripe = ((x + y) / 10) % 2 == 0
                        if (stripe) rgb(225 + n / 2, 165 + n / 2, 36) else rgb(48, 36, 36)
                    }
                    TextureKind.CARPET_CRIMSON -> {
                        val border = x < 14 || x > 113
                        val goldTrim = x in 14..18 || x in 109..113
                        val motif = ((x - 64) * (x - 64) + ((y % 64) - 32) * ((y % 64) - 32)) < 260
                        when {
                            goldTrim -> rgb(188 + n / 2, 146 + n / 2, 58)
                            border -> rgb(78 + n / 2, 18, 22)
                            motif -> rgb(146 + n, 32, 38)
                            else -> rgb(116 + n, 24, 30)
                        }
                    }
                    TextureKind.GOTHIC_PORTRAIT -> {
                        val frame = x < 12 || x > 115 || y < 12 || y > 115
                        val silhouette = (x - 64) * (x - 64) / 2 + (y - 52) * (y - 52) < 420 ||
                            (y > 68 && abs(x - 64) < 28)
                        when {
                            frame -> rgb(145 + n / 2, 112 + n / 2, 48)
                            silhouette -> rgb(32, 28, 36)
                            else -> rgb(76 + n / 2, 62 + n / 2, 56 + n / 2)
                        }
                    }
                    TextureKind.DEAD_BARK -> {
                        val ridge = sin((x * 0.25f + y * 0.05f).toDouble()) * 14
                        rgb((74 + ridge + n).toInt(), (62 + ridge + n).toInt(), (54 + ridge + n).toInt())
                    }
                    TextureKind.TORCH_FLAME -> {
                        val dist = sqrt(((x - 64) * (x - 64) + (y - 72) * (y - 72)).toFloat())
                        when {
                            dist < 22f -> rgb(255, 242, 160)
                            dist < 42f -> rgb(255, 168, 48)
                            else -> rgb(210, 72, 22)
                        }
                    }
                    TextureKind.BONE -> {
                        val seam = y % 32 == 0 && x % 16 > 4
                        if (seam) rgb(156, 148, 132) else rgb(218 + n, 212 + n, 194 + n)
                    }
                    TextureKind.VAMPIRE_COAT -> {
                        val fold = if (x % 18 < 3) 14 else 0
                        val lapel = (y < 42 && abs(x - 64) in 14..26)
                        if (lapel) rgb(88, 16, 24)
                        else rgb(28 + fold + n / 3, 24 + fold + n / 3, 34 + fold + n / 3)
                    }
                    TextureKind.VAMPIRE_SKIN -> {
                        val eyeL = (x - 42) * (x - 42) + (y - 52) * (y - 52) < 64
                        val eyeR = (x - 86) * (x - 86) + (y - 52) * (y - 52) < 64
                        val pupilL = (x - 42) * (x - 42) + (y - 52) * (y - 52) < 16
                        val pupilR = (x - 86) * (x - 86) + (y - 52) * (y - 52) < 16
                        val brow = y in 38..42 && (x in 28..54 || x in 74..100)
                        val mouth = y in 86..96 && x in 42..86
                        val fang = mouth && (x in 48..52 || x in 76..80) && y < 93
                        when {
                            pupilL || pupilR -> rgb(220, 32, 40)
                            eyeL || eyeR || brow -> rgb(22, 16, 24)
                            fang -> rgb(240, 240, 232)
                            mouth -> rgb(84, 14, 22)
                            else -> rgb(214 + n / 2, 218 + n / 2, 224 + n / 2)
                        }
                    }
                    TextureKind.SERVANT_GARB -> {
                        val patch = if ((x / 28 + y / 28) % 2 == 0) 12 else 0
                        rgb(68 + patch + n, 60 + patch + n, 52 + patch + n)
                    }
                    TextureKind.SERVANT_SKIN -> {
                        val eye = (y in 46..56) && (x in 36..52 || x in 76..92)
                        val pupil = (y in 49..53) && (x in 42..46 || x in 82..86)
                        val mouth = y in 84..92 && x in 46..82
                        when {
                            pupil -> rgb(210, 200, 120)
                            eye -> rgb(28, 22, 20)
                            mouth -> rgb(64, 28, 24)
                            else -> rgb(164 + n, 152 + n, 138 + n)
                        }
                    }
                    TextureKind.ITEM_GOLD -> rgb(232 + n / 2, 192 + n / 2, 74 + n / 2)
                    TextureKind.ITEM_RED -> rgb(212 + n / 2, 48 + n / 2, 52 + n / 2)
                    TextureKind.ITEM_CYAN -> rgb(88 + n / 2, 194 + n / 2, 214 + n / 2)
                    TextureKind.PARCEL_BOX -> {
                        val tape = x in 56..72
                        val stamp = x in 20..44 && y in 22..40
                        when {
                            stamp -> rgb(165, 42, 42)
                            tape -> rgb(186 + n / 2, 152 + n / 2, 102 + n / 2)
                            else -> rgb(152 + n, 118 + n, 82 + n)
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
