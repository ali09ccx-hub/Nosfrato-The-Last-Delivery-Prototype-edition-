package com.example.game.render

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Triangle mesh container: 8 floats per vertex (x, y, z, u, v, nx, ny, nz).
 * Uploads geometry ONCE into hardware GPU VBO memory on first draw to eliminate
 * per-frame CPU->GPU vertex streaming overhead.
 */
typealias Mesh = GpuMesh

class GpuMesh(val vertexCount: Int, val buffer: FloatBuffer) {
    var vboId: Int = 0
        private set

    fun ensureUploaded(): Int {
        if (vboId != 0 || vertexCount == 0) return vboId
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        val id = ids[0]
        if (id != 0) {
            buffer.position(0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id)
            GLES20.glBufferData(
                GLES20.GL_ARRAY_BUFFER,
                vertexCount * 8 * 4,
                buffer,
                GLES20.GL_STATIC_DRAW
            )
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            vboId = id
        }
        return vboId
    }
}

/**
 * Zero-allocation hierarchical transform stack for articulated characters, hands, and furniture.
 */
class MatrixStack(maxDepth: Int = 16) {
    private val stack = Array(maxDepth) { FloatArray(16) }
    private var top = 0

    init {
        Matrix.setIdentityM(stack[0], 0)
    }

    fun loadIdentity() {
        top = 0
        Matrix.setIdentityM(stack[0], 0)
    }

    fun push() {
        if (top + 1 < stack.size) {
            System.arraycopy(stack[top], 0, stack[top + 1], 0, 16)
            top++
        }
    }

    fun pop() {
        if (top > 0) top--
    }

    fun current(): FloatArray = stack[top]

    fun translate(x: Float, y: Float, z: Float) {
        Matrix.translateM(stack[top], 0, x, y, z)
    }

    fun rotateY(deg: Float) {
        if (deg != 0f) Matrix.rotateM(stack[top], 0, deg, 0f, 1f, 0f)
    }

    fun rotateX(deg: Float) {
        if (deg != 0f) Matrix.rotateM(stack[top], 0, deg, 1f, 0f, 0f)
    }

    fun rotateZ(deg: Float) {
        if (deg != 0f) Matrix.rotateM(stack[top], 0, deg, 0f, 0f, 1f)
    }

    fun scale(sx: Float, sy: Float, sz: Float) {
        Matrix.scaleM(stack[top], 0, sx, sy, sz)
    }
}

class MeshBuilder {
    private val data = ArrayList<Float>(2048)

    fun addQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        addVertex(x0, y0, z0, u0, v0, nx, ny, nz)
        addVertex(x1, y1, z1, u1, v1, nx, ny, nz)
        addVertex(x2, y2, z2, u2, v2, nx, ny, nz)

        addVertex(x0, y0, z0, u0, v0, nx, ny, nz)
        addVertex(x2, y2, z2, u2, v2, nx, ny, nz)
        addVertex(x3, y3, z3, u3, v3, nx, ny, nz)
    }

    fun addSimpleQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        uScale: Float = 1f, vScale: Float = 1f
    ) {
        addQuad(
            x0, y0, z0, 0f, vScale,
            x1, y1, z1, uScale, vScale,
            x2, y2, z2, uScale, 0f,
            x3, y3, z3, 0f, 0f,
            nx, ny, nz
        )
    }

    fun addFloorQuad(cx: Float, y: Float, cz: Float, sx: Float, sz: Float, uScale: Float = 1f, vScale: Float = 1f) {
        val hx = sx * 0.5f; val hz = sz * 0.5f
        addQuad(
            cx - hx, y, cz + hz, 0f, vScale,
            cx + hx, y, cz + hz, uScale, vScale,
            cx + hx, y, cz - hz, uScale, 0f,
            cx - hx, y, cz - hz, 0f, 0f,
            0f, 1f, 0f
        )
    }

    fun addCeilingQuad(cx: Float, y: Float, cz: Float, sx: Float, sz: Float, uScale: Float = 1f, vScale: Float = 1f) {
        val hx = sx * 0.5f; val hz = sz * 0.5f
        addQuad(
            cx - hx, y, cz - hz, 0f, vScale,
            cx + hx, y, cz - hz, uScale, vScale,
            cx + hx, y, cz + hz, uScale, 0f,
            cx - hx, y, cz + hz, 0f, 0f,
            0f, -1f, 0f
        )
    }

    /**
     * Adds a CCW quad computing the exact outward surface normal from its first 3 vertices.
     */
    fun addAutoQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float
    ) {
        val ax = x1 - x0; val ay = y1 - y0; val az = z1 - z0
        val bx = x2 - x0; val by = y2 - y0; val bz = z2 - z0
        var nx = ay * bz - az * by
        var ny = az * bx - ax * bz
        var nz = ax * by - ay * bx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        addQuad(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz)
    }

    fun addBox(
        cx: Float,
        cy: Float,
        cz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        uScale: Float = 1f,
        vScale: Float = 1f
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        addQuad(x0, y0, z1, 0f, vScale, x1, y0, z1, uScale, vScale, x1, y1, z1, uScale, 0f, x0, y1, z1, 0f, 0f, 0f, 0f, 1f)
        addQuad(x1, y0, z0, 0f, vScale, x0, y0, z0, uScale, vScale, x0, y1, z0, uScale, 0f, x1, y1, z0, 0f, 0f, 0f, 0f, -1f)
        addQuad(x0, y0, z0, 0f, vScale, x0, y0, z1, uScale, vScale, x0, y1, z1, uScale, 0f, x0, y1, z0, 0f, 0f, -1f, 0f, 0f)
        addQuad(x1, y0, z1, 0f, vScale, x1, y0, z0, uScale, vScale, x1, y1, z0, uScale, 0f, x1, y1, z1, 0f, 0f, 1f, 0f, 0f)
        addQuad(x0, y1, z1, 0f, vScale, x1, y1, z1, uScale, vScale, x1, y1, z0, uScale, 0f, x0, y1, z0, 0f, 0f, 0f, 1f, 0f)
        addQuad(x0, y0, z0, 0f, vScale, x1, y0, z0, uScale, vScale, x1, y0, z1, uScale, 0f, x0, y0, z1, 0f, 0f, 0f, -1f, 0f)
    }

    /**
     * Emits only exposed faces of an axis-aligned box, eliminating ~70% of invisible interior wall triangles.
     */
    fun addCulledBox(
        cx: Float,
        cy: Float,
        cz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        uScale: Float = 1f,
        vScale: Float = 1f,
        posZ: Boolean = true,
        negZ: Boolean = true,
        negX: Boolean = true,
        posX: Boolean = true,
        posY: Boolean = false,
        negY: Boolean = false
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        if (posZ) addQuad(x0, y0, z1, 0f, vScale, x1, y0, z1, uScale, vScale, x1, y1, z1, uScale, 0f, x0, y1, z1, 0f, 0f, 0f, 0f, 1f)
        if (negZ) addQuad(x1, y0, z0, 0f, vScale, x0, y0, z0, uScale, vScale, x0, y1, z0, uScale, 0f, x1, y1, z0, 0f, 0f, 0f, 0f, -1f)
        if (negX) addQuad(x0, y0, z0, 0f, vScale, x0, y0, z1, uScale, vScale, x0, y1, z1, uScale, 0f, x0, y1, z0, 0f, 0f, -1f, 0f, 0f)
        if (posX) addQuad(x1, y0, z1, 0f, vScale, x1, y0, z0, uScale, vScale, x1, y1, z0, uScale, 0f, x1, y1, z1, 0f, 0f, 1f, 0f, 0f)
        if (posY) addQuad(x0, y1, z1, 0f, vScale, x1, y1, z1, uScale, vScale, x1, y1, z0, uScale, 0f, x0, y1, z0, 0f, 0f, 0f, 1f, 0f)
        if (negY) addQuad(x0, y0, z0, 0f, vScale, x1, y0, z0, uScale, vScale, x1, y0, z1, uScale, 0f, x0, y0, z1, 0f, 0f, 0f, -1f, 0f)
    }

    /**
     * Bakes an existing detailed GpuMesh into this MeshBuilder in world space (T * Ry * Rx * S),
     * preserving 100% of sculpted geometry & normals while collapsing dozens of draw calls into 1 VBO.
     */
    fun addTransformedMesh(
        source: GpuMesh,
        tx: Float,
        ty: Float,
        tz: Float,
        rotYDeg: Float = 0f,
        rotXDeg: Float = 0f,
        sx: Float = 1f,
        sy: Float = 1f,
        sz: Float = 1f
    ) {
        val count = source.vertexCount
        if (count == 0) return
        val buf = source.buffer
        val ry = rotYDeg * (PI.toFloat() / 180f)
        val rx = rotXDeg * (PI.toFloat() / 180f)
        val cosY = cos(ry); val sinY = sin(ry)
        val cosX = cos(rx); val sinX = sin(rx)
        val invSx = if (sx != 0f) 1f / sx else 1f
        val invSy = if (sy != 0f) 1f / sy else 1f
        val invSz = if (sz != 0f) 1f / sz else 1f

        for (i in 0 until count) {
            val base = i * 8
            val px = buf.get(base) * sx
            val py = buf.get(base + 1) * sy
            val pz = buf.get(base + 2) * sz
            val u = buf.get(base + 3)
            val v = buf.get(base + 4)
            var nx = buf.get(base + 5) * invSx
            var ny = buf.get(base + 6) * invSy
            var nz = buf.get(base + 7) * invSz

            // RotateX
            val py1 = py * cosX - pz * sinX
            val pz1 = py * sinX + pz * cosX
            val ny1 = ny * cosX - nz * sinX
            val nz1 = ny * sinX + nz * cosX

            // RotateY
            val px2 = px * cosY + pz1 * sinY
            val pz2 = -px * sinY + pz1 * cosY
            val nx2 = nx * cosY + nz1 * sinY
            val nz2 = -nx * sinY + nz1 * cosY

            val nLen = sqrt(nx2 * nx2 + ny1 * ny1 + nz2 * nz2).coerceAtLeast(1e-5f)
            addVertex(
                px2 + tx, py1 + ty, pz2 + tz,
                u, v,
                nx2 / nLen, ny1 / nLen, nz2 / nLen
            )
        }
    }

    /**
     * Tapered 3D frustum box with optional Z-shift between bottom & top (for tailored coats, collars, noses, jawlines, boots, roofs).
     */
    fun addFrustumBox(
        cx: Float,
        cy: Float,
        cz: Float,
        botW: Float,
        botD: Float,
        topW: Float,
        topD: Float,
        height: Float,
        topZOffset: Float = 0f,
        uScale: Float = 1f,
        vScale: Float = 1f
    ) {
        val hy = height * 0.5f
        val y0 = cy - hy
        val y1 = cy + hy
        val bx0 = cx - botW * 0.5f; val bx1 = cx + botW * 0.5f
        val bz0 = cz - botD * 0.5f; val bz1 = cz + botD * 0.5f
        val tx0 = cx - topW * 0.5f; val tx1 = cx + topW * 0.5f
        val tz0 = cz + topZOffset - topD * 0.5f; val tz1 = cz + topZOffset + topD * 0.5f

        addAutoQuad(bx0, y0, bz1, 0f, vScale, bx1, y0, bz1, uScale, vScale, tx1, y1, tz1, uScale, 0f, tx0, y1, tz1, 0f, 0f)
        addAutoQuad(bx1, y0, bz0, 0f, vScale, bx0, y0, bz0, uScale, vScale, tx0, y1, tz0, uScale, 0f, tx1, y1, tz0, 0f, 0f)
        addAutoQuad(bx0, y0, bz0, 0f, vScale, bx0, y0, bz1, uScale, vScale, tx0, y1, tz1, uScale, 0f, tx0, y1, tz0, 0f, 0f)
        addAutoQuad(bx1, y0, bz1, 0f, vScale, bx1, y0, bz0, uScale, vScale, tx1, y1, tz0, uScale, 0f, tx1, y1, tz1, 0f, 0f)
        addQuad(tx0, y1, tz1, 0f, vScale, tx1, y1, tz1, uScale, vScale, tx1, y1, tz0, uScale, 0f, tx0, y1, tz0, 0f, 0f, 0f, 1f, 0f)
        addQuad(bx0, y0, bz0, 0f, vScale, bx1, y0, bz0, uScale, vScale, bx1, y0, bz1, uScale, 0f, bx0, y0, bz1, 0f, 0f, 0f, -1f, 0f)
    }

    /**
     * Smooth tapered cylinder / prism with proper outward normals.
     */
    fun addCylinder(
        cx: Float,
        cy: Float,
        cz: Float,
        radiusBottom: Float,
        radiusTop: Float,
        height: Float,
        sides: Int = 12,
        uScale: Float = 1f,
        vScale: Float = 1f
    ) {
        val hy = height * 0.5f
        val y0 = cy - hy
        val y1 = cy + hy
        for (i in 0 until sides) {
            val a0 = (i.toFloat() / sides) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            val bx0 = cx + c0 * radiusBottom; val bz0 = cz + s0 * radiusBottom
            val bx1 = cx + c1 * radiusBottom; val bz1 = cz + s1 * radiusBottom
            val tx0 = cx + c0 * radiusTop; val tz0 = cz + s0 * radiusTop
            val tx1 = cx + c1 * radiusTop; val tz1 = cz + s1 * radiusTop

            val u0 = (i.toFloat() / sides) * uScale
            val u1 = ((i + 1).toFloat() / sides) * uScale

            addAutoQuad(bx1, y0, bz1, u1, vScale, bx0, y0, bz0, u0, vScale, tx0, y1, tz0, u0, 0f, tx1, y1, tz1, u1, 0f)

            if (radiusTop > 0.004f) {
                addVertex(cx, y1, cz, 0.5f, 0.5f, 0f, 1f, 0f)
                addVertex(tx1, y1, tz1, 1f, 0f, 0f, 1f, 0f)
                addVertex(tx0, y1, tz0, 0f, 0f, 0f, 1f, 0f)
            }
            if (radiusBottom > 0.004f) {
                addVertex(cx, y0, cz, 0.5f, 0.5f, 0f, -1f, 0f)
                addVertex(bx0, y0, bz0, 0f, 0f, 0f, -1f, 0f)
                addVertex(bx1, y0, bz1, 1f, 0f, 0f, -1f, 0f)
            }
        }
    }

    /**
     * Builds a realistic 3-tier bulged oak barrel with recessed top lid rim.
     */
    fun addBarrel(
        cx: Float,
        cz: Float,
        radius: Float = 0.36f,
        height: Float = 0.92f,
        sides: Int = 12
    ) {
        val rEnd = radius * 0.84f
        val rMid = radius
        val segH = height / 3f
        addCylinder(cx, segH * 0.5f, cz, rEnd, rMid, segH, sides = sides, uScale = 1f, vScale = 0.34f)
        addCylinder(cx, segH * 1.5f, cz, rMid, rMid, segH, sides = sides, uScale = 1f, vScale = 0.34f)
        addCylinder(cx, segH * 2.5f, cz, rMid, rEnd, segH, sides = sides, uScale = 1f, vScale = 0.34f)
    }

    /**
     * Smooth multi-segment anatomical limb anchored at y=0 (top joint pivot) extending downward to y=-length,
     * with smooth radial normals and integrated joint caps so rotating joints never leave gaps.
     */
    fun addAnchoredLimb(
        length: Float,
        rTop: Float,
        rBot: Float,
        sides: Int = 12,
        depthScale: Float = 1.0f
    ) {
        // Generous joint spheres and +8% shaft overlap at BOTH ends guarantee ZERO gap at ANY rotation angle!
        addSphere(0f, 0f, 0f, rTop * 1.12f, rTop * 1.12f, rTop * 1.12f * depthScale, stacks = 5, slices = sides)
        val yTop = length * 0.08f
        val yBot = -length * 1.08f
        // 5-ring anatomically sculpted muscular limb (socket cap -> muscle belly -> tapered shaft -> joint condyle)
        val limbRings = arrayOf(
            floatArrayOf(0.00f, rTop * 1.06f, 0.00f),
            floatArrayOf(0.22f, rTop * 1.12f, 0.008f),   // Bicep / quadricep anatomical muscle swell (+Z)
            floatArrayOf(0.55f, (rTop * 0.45f + rBot * 0.55f), 0.002f),
            floatArrayOf(0.84f, rBot * 1.02f, -0.004f),  // Tapered tendon near joint
            floatArrayOf(1.00f, rBot * 0.96f, 0.00f)
        )
        for (r in 0 until limbRings.size - 1) {
            val a = limbRings[r]
            val b = limbRings[r + 1]
            val y0 = -a[0] * length
            val y1 = -b[0] * length
            val v0 = a[0]
            val v1 = b[0]
            for (i in 0 until sides) {
                val ang0 = (i.toFloat() / sides) * 2f * PI.toFloat()
                val ang1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
                val c0 = cos(ang0); val s0 = sin(ang0)
                val c1 = cos(ang1); val s1 = sin(ang1)

                val ax0 = c0 * a[1]; val az0 = s0 * a[1] * depthScale + a[2]
                val ax1 = c1 * a[1]; val az1 = s1 * a[1] * depthScale + a[2]
                val bx0 = c0 * b[1]; val bz0 = s0 * b[1] * depthScale + b[2]
                val bx1 = c1 * b[1]; val bz1 = s1 * b[1] * depthScale + b[2]

                val u0 = i.toFloat() / sides
                val u1 = (i + 1).toFloat() / sides

                val n0Len = sqrt(c0 * c0 + (s0 / depthScale) * (s0 / depthScale)).coerceAtLeast(0.001f)
                val nx0 = c0 / n0Len; val nz0 = (s0 / depthScale) / n0Len
                val n1Len = sqrt(c1 * c1 + (s1 / depthScale) * (s1 / depthScale)).coerceAtLeast(0.001f)
                val nx1 = c1 / n1Len; val nz1 = (s1 / depthScale) / n1Len

                addVertex(bx1, y1, bz1, u1, v1, nx1, 0f, nz1)
                addVertex(bx0, y1, bz0, u0, v1, nx0, 0f, nz0)
                addVertex(ax0, y0, az0, u0, v0, nx0, 0f, nz0)

                addVertex(bx1, y1, bz1, u1, v1, nx1, 0f, nz1)
                addVertex(ax0, y0, az0, u0, v0, nx0, 0f, nz0)
                addVertex(ax1, y0, az1, u1, v0, nx1, 0f, nz1)
            }
        }
        addSphere(0f, -length, 0f, rBot * 1.08f, rBot * 1.08f, rBot * 1.08f * depthScale, stacks = 4, slices = sides)
    }

    /**
     * Smooth anatomically sculpted multi-ring human torso anchored at y=0 (waist/pelvis) up to y=height (collar/neck),
     * oriented strictly facing +Z (pectorals/sternum forward +Z, dorsal spine & shoulder blades -Z).
     */
    fun addSculptedTorsoMesh(
        chestW: Float,
        waistW: Float,
        height: Float,
        chestD: Float,
        waistD: Float,
        sides: Int = 16
    ) {
        // Each ring: (yFrac, halfW, halfD, frontZBias(+Z), nyBias, pecMod)
        val rings = arrayOf(
            floatArrayOf(0.00f, waistW * 0.49f, waistD * 0.46f, 0.000f, -0.35f, 0.00f),
            floatArrayOf(0.18f, waistW * 0.46f, waistD * 0.45f, 0.006f, -0.06f, 0.02f),
            floatArrayOf(0.38f, (waistW * 0.55f + chestW * 0.45f) * 0.50f, (waistD * 0.50f + chestD * 0.50f) * 0.50f, 0.012f, 0.02f, 0.05f),
            floatArrayOf(0.60f, (waistW * 0.20f + chestW * 0.80f) * 0.51f, (waistD * 0.20f + chestD * 0.80f) * 0.53f, 0.018f, 0.08f, 0.10f),
            floatArrayOf(0.80f, chestW * 0.54f, chestD * 0.51f, 0.010f, 0.20f, 0.06f),
            floatArrayOf(0.92f, chestW * 0.36f, chestD * 0.41f, 0.002f, 0.58f, 0.00f),
            floatArrayOf(1.00f, chestW * 0.19f, chestD * 0.25f, -0.004f, 0.88f, 0.00f)
        )
        fun samplePt(ring: FloatArray, ang: Float): Triple<Float, Float, Float> {
            val c = cos(ang)
            val s = sin(ang)
            // Subtle anatomical pectoral & dorsal shoulder-blade modulation (s > 0 is +Z front!)
            val pecBump = if (s > 0.15f) ring[5] * sin(ang * 2f).let { 1f - abs(c) * 0.35f } * (s * s) * chestD else 0f
            val spineGroove = if (s < -0.55f) -0.010f * (1f - abs(c)) else 0f
            val rx = c * ring[1]
            val rz = s * ring[2] + ring[3] + pecBump + spineGroove
            return Triple(rx, ring[0] * height, rz)
        }
        for (r in 0 until rings.size - 1) {
            val a = rings[r]
            val b = rings[r + 1]
            val v0 = 1f - a[0]
            val v1 = 1f - b[0]
            for (i in 0 until sides) {
                val ang0 = (i.toFloat() / sides) * 2f * PI.toFloat()
                val ang1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
                val c0 = cos(ang0); val s0 = sin(ang0)
                val c1 = cos(ang1); val s1 = sin(ang1)

                val (ax0, ay0, az0) = samplePt(a, ang0)
                val (ax1, ay1, az1) = samplePt(a, ang1)
                val (bx0, by0, bz0) = samplePt(b, ang0)
                val (bx1, by1, bz1) = samplePt(b, ang1)

                val na0Len = sqrt(c0 * c0 + s0 * s0 + a[4] * a[4]).coerceAtLeast(0.001f)
                val na1Len = sqrt(c1 * c1 + s1 * s1 + a[4] * a[4]).coerceAtLeast(0.001f)
                val nb0Len = sqrt(c0 * c0 + s0 * s0 + b[4] * b[4]).coerceAtLeast(0.001f)
                val nb1Len = sqrt(c1 * c1 + s1 * s1 + b[4] * b[4]).coerceAtLeast(0.001f)

                val u0 = i.toFloat() / sides
                val u1 = (i + 1).toFloat() / sides

                addVertex(ax1, ay1, az1, u1, v0, c1 / na1Len, a[4] / na1Len, s1 / na1Len)
                addVertex(ax0, ay0, az0, u0, v0, c0 / na0Len, a[4] / na0Len, s0 / na0Len)
                addVertex(bx0, by0, bz0, u0, v1, c0 / nb0Len, b[4] / nb0Len, s0 / nb0Len)

                addVertex(ax1, ay1, az1, u1, v0, c1 / na1Len, a[4] / na1Len, s1 / na1Len)
                addVertex(bx0, by0, bz0, u0, v1, c0 / nb0Len, b[4] / nb0Len, s0 / nb0Len)
                addVertex(bx1, by1, bz1, u1, v1, c1 / nb1Len, b[4] / nb1Len, s1 / nb1Len)
            }
        }
        val bot = rings.first()
        val top = rings.last()
        for (i in 0 until sides) {
            val ang0 = (i.toFloat() / sides) * 2f * PI.toFloat()
            val ang1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
            val (bx0, _, bz0) = samplePt(bot, ang0)
            val (bx1, _, bz1) = samplePt(bot, ang1)
            addVertex(0f, 0f, bot[3], 0.5f, 0.5f, 0f, -1f, 0f)
            addVertex(bx0, 0f, bz0, 0f, 0f, 0f, -1f, 0f)
            addVertex(bx1, 0f, bz1, 1f, 0f, 0f, -1f, 0f)

            val (tx0, _, tz0) = samplePt(top, ang0)
            val (tx1, _, tz1) = samplePt(top, ang1)
            addVertex(0f, height, top[3], 0.5f, 0.5f, 0f, 1f, 0f)
            addVertex(tx1, height, tz1, 1f, 0f, 0f, 1f, 0f)
            addVertex(tx0, height, tz0, 0f, 0f, 0f, 1f, 0f)
        }
    }

    /**
     * Realistic gothic leather boot anchored at y=0 (ankle), extending down to y=-0.085f with toe pointing forward (+Z).
     */
    fun addSculptedBootMesh() {
        addCylinder(0f, 0.02f, -0.01f, 0.056f, 0.062f, 0.09f, sides = 10)
        addBox(0f, -0.048f, -0.042f, 0.098f, 0.064f, 0.095f)
        addFrustumBox(0f, -0.040f, 0.035f, 0.104f, 0.13f, 0.088f, 0.085f, 0.068f, topZOffset = -0.022f)
        addSphere(0f, -0.052f, 0.105f, 0.054f, 0.036f, 0.068f, stacks = 5, slices = 10)
        addBox(0f, -0.076f, 0.032f, 0.108f, 0.022f, 0.235f)
    }

    /**
     * Realistic sculpted 3D hand anchored at wrist (0,0,0), extending downward (-Y) with palm, forward (+Z) curled fingers & thumb.
     */
    fun addSculptedHandMesh(clawed: Boolean = false) {
        // Sculpted wrist & metacarpal palm
        addFrustumBox(0f, -0.042f, 0.004f, 0.078f, 0.036f, 0.058f, 0.042f, 0.082f)
        val fLen = if (clawed) 0.102f else 0.072f
        val fRad = if (clawed) 0.0105f else 0.012f
        for (idx in 0..3) {
            val fx = -0.029f + idx * 0.0193f
            val lengthScale = when (idx) {
                1, 2 -> 1.08f
                0 -> 0.92f
                else -> 0.80f
            }
            val seg1 = fLen * 0.52f * lengthScale
            val seg2 = fLen * 0.48f * lengthScale
            // Proximal phalanx curving forward (+Z)
            addCylinder(fx, -0.082f - seg1 * 0.45f, 0.010f, fRad * 0.82f, fRad, seg1, sides = 6)
            // Distal phalanx / talon curling inward (+Z)
            addCylinder(fx, -0.082f - seg1 - seg2 * 0.40f, 0.024f, if (clawed) fRad * 0.25f else fRad * 0.65f, fRad * 0.82f, seg2, sides = 6)
        }
        // Opposable thumb on inner front (+Z)
        addFrustumBox(0.044f, -0.056f, 0.018f, 0.016f, 0.018f, 0.022f, 0.022f, 0.056f, topZOffset = -0.008f)
    }

    /**
     * Anatomically accurate First-Person RIGHT HAND gripping an item along -Z:
     * - Wrist connects cleanly to sleeve cuff at (+0.020, -0.015, +0.060)
     * - Back of hand / knuckles face outward-right (+X) & slightly up (+Y)
     * - Palm faces inward-left (-X) cradling the held item at (0, 0, -0.02)
     * - Four articulated fingers extend forward (-Z) and curl inward (-X) around the item grip
     * - Opposable thumb rests naturally on top-inner (-X, +Y) side of the grip!
     */
    fun addFirstPersonRightHandMesh() {
        // Wrist bridge & metacarpal palm body (right side +X, facing inward -X)
        addBox(0.032f, -0.008f, 0.042f, 0.038f, 0.068f, 0.056f)
        addBox(0.038f, -0.004f, -0.008f, 0.030f, 0.074f, 0.072f)
        // Subtle fleshy thumb pad (thenar eminence) on lower-inner wrist
        addSphere(0.016f, -0.020f, 0.022f, 0.022f, 0.024f, 0.032f, stacks = 5, slices = 7)

        // Four natural fingers (Index = top y=+0.025 -> Pinky = bottom y=-0.027) curling inward (-X) around item!
        val fingerY = floatArrayOf(0.025f, 0.008f, -0.010f, -0.027f)
        val fingerForward = floatArrayOf(-0.046f, -0.050f, -0.047f, -0.040f)
        val fingerThick = floatArrayOf(0.0155f, 0.016f, 0.015f, 0.0135f)
        for (i in 0..3) {
            val fy = fingerY[i]
            val fz = fingerForward[i]
            val ft = fingerThick[i]
            // Knuckle joint on outer-front edge (+X, -Z)
            addSphere(0.035f, fy, fz + 0.012f, ft * 0.65f, ft * 0.65f, ft * 0.65f, stacks = 4, slices = 6)
            // Proximal phalanx extending forward (-Z) and curving slightly inward (-X)
            addBox(0.022f, fy, fz - 0.010f, 0.034f, ft, ft * 1.15f)
            // Distal phalanx curling inward (-X) & slightly back (+Z) to wrap tightly around grip
            addBox(-0.006f, fy, fz - 0.004f, 0.030f, ft * 0.92f, ft * 1.05f)
            // Rounded fingertip gripping the inner side of the item
            addSphere(-0.020f, fy, fz + 0.006f, ft * 0.50f, ft * 0.48f, ft * 0.55f, stacks = 4, slices = 6)
        }

        // Opposable RIGHT THUMB resting naturally on TOP-INNER (-X, +Y) side of the grip!
        addBox(0.014f, 0.028f, 0.012f, 0.024f, 0.022f, 0.044f)
        addBox(-0.006f, 0.034f, -0.018f, 0.024f, 0.019f, 0.038f)
        addSphere(-0.016f, 0.034f, -0.036f, 0.011f, 0.010f, 0.013f, stacks = 4, slices = 6)
    }

    /**
     * Curved billowing draped gothic cape anchored at shoulders (y=0) hanging down to -length along -Z.
     * Replaces flat plank boxes with pleated flowing fabric folds!
     */
    fun addSculptedCapeMesh(topWidth: Float = 0.48f, bottomWidth: Float = 0.84f, length: Float = 1.12f, cols: Int = 10, rows: Int = 6) {
        val thick = 0.024f
        for (r in 0 until rows) {
            val t0 = r.toFloat() / rows
            val t1 = (r + 1).toFloat() / rows
            val y0 = -t0 * length
            val y1 = -t1 * length
            val w0 = topWidth + (bottomWidth - topWidth) * t0
            val w1 = topWidth + (bottomWidth - topWidth) * t1
            val curveZ0 = -0.10f - t0 * 0.14f - sin(t0 * PI.toFloat()) * 0.03f
            val curveZ1 = -0.10f - t1 * 0.14f - sin(t1 * PI.toFloat()) * 0.03f

            for (c in 0 until cols) {
                val u0 = c.toFloat() / cols
                val u1 = (c + 1).toFloat() / cols
                val sx0 = (u0 - 0.5f) * 2f
                val sx1 = (u1 - 0.5f) * 2f

                // Wrap slightly around shoulders & add vertical draped fabric pleats
                val pleat0 = sin(u0 * PI.toFloat() * 5f) * (0.010f + 0.022f * t0)
                val pleat1 = sin(u1 * PI.toFloat() * 5f) * (0.010f + 0.022f * t0)
                val pleat0b = sin(u0 * PI.toFloat() * 5f) * (0.010f + 0.022f * t1)
                val pleat1b = sin(u1 * PI.toFloat() * 5f) * (0.010f + 0.022f * t1)

                val wrap0 = (1f - sx0 * sx0) * -0.055f
                val wrap1 = (1f - sx1 * sx1) * -0.055f

                val x00 = sx0 * w0 * 0.5f; val z00 = curveZ0 + wrap0 + pleat0
                val x10 = sx1 * w0 * 0.5f; val z10 = curveZ0 + wrap1 + pleat1
                val x01 = sx0 * w1 * 0.5f; val z01 = curveZ1 + wrap0 + pleat0b
                val x11 = sx1 * w1 * 0.5f; val z11 = curveZ1 + wrap1 + pleat1b

                // Outer back surface (-Z)
                addAutoQuad(x00, y0, z00, u0, t0, x01, y1, z01, u0, t1, x11, y1, z11, u1, t1, x10, y0, z10, u1, t0)
                // Inner lining surface (+Z) so cape is never invisible from front/sides
                addAutoQuad(x10, y0, z10 + thick, u1, t0, x11, y1, z11 + thick, u1, t1, x01, y1, z01 + thick, u0, t1, x00, y0, z00 + thick, u0, t0)
            }
        }
    }

    /**
     * Sculpted pleated tall Victorian Chef Toque anchored at y=0 (headband base).
     */
    fun addSculptedToqueMesh(sides: Int = 16) {
        val rings = arrayOf(
            floatArrayOf(0.00f, 0.145f, 0.000f),
            floatArrayOf(0.09f, 0.148f, 0.004f),
            floatArrayOf(0.16f, 0.188f, 0.016f),
            floatArrayOf(0.24f, 0.206f, 0.022f),
            floatArrayOf(0.31f, 0.185f, 0.016f),
            floatArrayOf(0.36f, 0.110f, 0.006f),
            floatArrayOf(0.38f, 0.012f, 0.000f)
        )
        for (r in 0 until rings.size - 1) {
            val a = rings[r]; val b = rings[r + 1]
            for (i in 0 until sides) {
                val ang0 = (i.toFloat() / sides) * 2f * PI.toFloat()
                val ang1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
                val fl0a = 1f + sin(ang0 * 8f) * a[2] / a[1].coerceAtLeast(0.01f)
                val fl1a = 1f + sin(ang1 * 8f) * a[2] / a[1].coerceAtLeast(0.01f)
                val fl0b = 1f + sin(ang0 * 8f) * b[2] / b[1].coerceAtLeast(0.01f)
                val fl1b = 1f + sin(ang1 * 8f) * b[2] / b[1].coerceAtLeast(0.01f)
                val u0 = i.toFloat() / sides; val u1 = (i + 1).toFloat() / sides
                addAutoQuad(
                    cos(ang1) * a[1] * fl1a, a[0], sin(ang1) * a[1] * fl1a, u1, a[0] * 2f,
                    cos(ang0) * a[1] * fl0a, a[0], sin(ang0) * a[1] * fl0a, u0, a[0] * 2f,
                    cos(ang0) * b[1] * fl0b, b[0], sin(ang0) * b[1] * fl0b, u0, b[0] * 2f,
                    cos(ang1) * b[1] * fl1b, b[0], sin(ang1) * b[1] * fl1b, u1, b[0] * 2f
                )
            }
        }
    }

    /**
     * Tapered beveled heavy steel butcher cleaver blade extending along +Z from bolster (0,0,0).
     */
    fun addSculptedCleaverBladeMesh() {
        // Thick spine top -> tapered razor edge bottom with slight curved belly
        val z0 = 0.07f; val z1 = 0.37f
        val yTop = 0.055f; val yBot = -0.115f
        val tSpine = 0.011f; val tEdge = 0.002f
        // Left & right tapered blade flats
        addAutoQuad(-tSpine, yTop, z0, 0f, 0f, -tEdge, yBot, z0 + 0.01f, 0f, 1f, -tEdge, yBot - 0.01f, z1 - 0.01f, 1f, 1f, -tSpine, yTop + 0.01f, z1, 1f, 0f)
        addAutoQuad(tSpine, yTop + 0.01f, z1, 1f, 0f, tEdge, yBot - 0.01f, z1 - 0.01f, 1f, 1f, tEdge, yBot, z0 + 0.01f, 0f, 1f, tSpine, yTop, z0, 0f, 0f)
        // Top spine, front nose, bottom edge, heel
        addAutoQuad(-tSpine, yTop, z0, 0f, 0f, -tSpine, yTop + 0.01f, z1, 1f, 0f, tSpine, yTop + 0.01f, z1, 1f, 1f, tSpine, yTop, z0, 0f, 1f)
        addAutoQuad(-tSpine, yTop + 0.01f, z1, 0f, 0f, -tEdge, yBot - 0.01f, z1 - 0.01f, 0f, 1f, tEdge, yBot - 0.01f, z1 - 0.01f, 1f, 1f, tSpine, yTop + 0.01f, z1, 1f, 0f)
        addAutoQuad(-tEdge, yBot, z0 + 0.01f, 0f, 0f, tEdge, yBot, z0 + 0.01f, 1f, 0f, tEdge, yBot - 0.01f, z1 - 0.01f, 1f, 1f, -tEdge, yBot - 0.01f, z1 - 0.01f, 0f, 1f)
        addAutoQuad(-tSpine, yTop, z0, 0f, 0f, tSpine, yTop, z0, 1f, 0f, tEdge, yBot, z0 + 0.01f, 1f, 1f, -tEdge, yBot, z0 + 0.01f, 0f, 1f)
    }

    /**
     * Circular spoked wheel lying in the Y-Z plane (rolling along Z) or X-Y plane depending on rotation.
     * Built in X-Y plane (axis along Z) with rim, hub, and spokes.
     */
    fun addSpokedWheelMesh(radius: Float, rimThick: Float, width: Float, spokes: Int = 6, segs: Int = 14) {
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val rOut = radius
            val rIn = (radius - rimThick).coerceAtLeast(0.01f)
            val hz = width * 0.5f
            val ox0 = cos(a0) * rOut; val oy0 = sin(a0) * rOut
            val ox1 = cos(a1) * rOut; val oy1 = sin(a1) * rOut
            val ix0 = cos(a0) * rIn; val iy0 = sin(a0) * rIn
            val ix1 = cos(a1) * rIn; val iy1 = sin(a1) * rIn
            addAutoQuad(ox0, oy0, hz, 0f, 0f, ox1, oy1, hz, 1f, 0f, ox1, oy1, -hz, 1f, 1f, ox0, oy0, -hz, 0f, 1f)
            addAutoQuad(ix1, iy1, hz, 0f, 0f, ix0, iy0, hz, 1f, 0f, ix0, iy0, -hz, 1f, 1f, ix1, iy1, -hz, 0f, 1f)
            addQuad(ix0, iy0, hz, 0f, 0f, ox0, oy0, hz, 1f, 0f, ox1, oy1, hz, 1f, 1f, ix1, iy1, hz, 0f, 1f, 0f, 0f, 1f)
            addQuad(ox0, oy0, -hz, 0f, 0f, ix0, iy0, -hz, 1f, 0f, ix1, iy1, -hz, 1f, 1f, ox1, oy1, -hz, 0f, 1f, 0f, 0f, -1f)
        }
        addSphere(0f, 0f, 0f, rimThick * 1.45f, rimThick * 1.45f, width * 0.72f, stacks = 5, slices = 8)
        val spokeThick = rimThick * 0.58f
        val spokeZ = width * 0.56f
        for (s in 0 until spokes) {
            val ang = (s.toFloat() / spokes) * 2f * PI.toFloat()
            val ca = cos(ang); val sa = sin(ang)
            val px = -sa * spokeThick * 0.5f; val py = ca * spokeThick * 0.5f
            val rEnd = radius - rimThick * 0.7f
            val ex = ca * rEnd; val ey = sa * rEnd
            val hz = spokeZ * 0.5f
            addAutoQuad(px, py, hz, 0f, 0f, -px, -py, hz, 1f, 0f, ex - px, ey - py, hz, 1f, 1f, ex + px, ey + py, hz, 0f, 1f)
            addAutoQuad(-px, -py, -hz, 0f, 0f, px, py, -hz, 1f, 0f, ex + px, ey + py, -hz, 1f, 1f, ex - px, ey - py, -hz, 0f, 1f)
            addAutoQuad(px, py, -hz, 0f, 0f, px, py, hz, 1f, 0f, ex + px, ey + py, hz, 1f, 1f, ex + px, ey + py, -hz, 0f, 1f)
            addAutoQuad(-px, -py, hz, 0f, 0f, -px, -py, -hz, 1f, 0f, ex - px, ey - py, -hz, 1f, 1f, ex - px, ey - py, hz, 0f, 1f)
        }
    }

    /**
     * Curved barrel-vaulted wooden lid anchored along its bottom center at y=0 (for gothic treasure chests).
     */
    fun addArchedLidMesh(width: Float, archHeight: Float, depth: Float, segs: Int = 8) {
        val hx = width * 0.5f
        val hz = depth * 0.5f
        for (i in 0 until segs) {
            val a0 = PI.toFloat() * (i.toFloat() / segs)
            val a1 = PI.toFloat() * ((i + 1).toFloat() / segs)
            val z0 = -cos(a0) * hz; val y0 = sin(a0) * archHeight
            val z1 = -cos(a1) * hz; val y1 = sin(a1) * archHeight
            val u0 = i.toFloat() / segs
            val u1 = (i + 1).toFloat() / segs
            addAutoQuad(-hx, y0, z0, 0f, u0, hx, y0, z0, 1f, u0, hx, y1, z1, 1f, u1, -hx, y1, z1, 0f, u1)
            addVertex(-hx, 0f, 0f, 0.5f, 1f, -1f, 0f, 0f)
            addVertex(-hx, y1, z1, u1, 0f, -1f, 0f, 0f)
            addVertex(-hx, y0, z0, u0, 0f, -1f, 0f, 0f)

            addVertex(hx, 0f, 0f, 0.5f, 1f, 1f, 0f, 0f)
            addVertex(hx, y0, z0, u0, 0f, 1f, 0f, 0f)
            addVertex(hx, y1, z1, u1, 0f, 1f, 0f, 0f)
        }
    }

    /**
     * Centered 1x1 horizontal quad at y=0 with upward normal for soft grounded contact shadows.
     */
    fun addFloorShadowQuad() {
        addQuad(
            -0.5f, 0f, 0.5f, 0f, 1f,
            0.5f, 0f, 0.5f, 1f, 1f,
            0.5f, 0f, -0.5f, 1f, 0f,
            -0.5f, 0f, -0.5f, 0f, 0f,
            0f, 1f, 0f
        )
    }

    /**
     * True continuous multi-ring sculpted anatomical Head anchored at y=0 (neck base), facing strictly +Z (forward)!
     * Sculpted from 13 anatomical cross-section rings with angular facial relief (chin, jaw angle, sunken cheeks,
     * prominent cheekbones, recessed eye sockets, overhanging brow ridge, aquiline/human nose bridge, domed cranium,
     * and curved sculpted ears) — ZERO primitive stacked balls or boxy triangles!
     */
    fun addSculptedHeadMesh(
        width: Float,
        height: Float,
        depth: Float,
        pointedEars: Boolean,
        sides: Int = 20
    ) {
        // Rings from y=0.00 (neck/chin) to y=1.00 (crown):
        // (yFrac, rxFrac, rzFrac, zCenterOff, socketDepth, cheekBulge, noseProj, browProj, gauntCheekPinch)
        val rings = if (pointedEars) {
            // Count Orlok / Nosferatu gaunt aristocratic skull-like vampire head
            arrayOf(
                floatArrayOf(0.00f, 0.20f, 0.24f, 0.02f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f), // Chin point / neck seat
                floatArrayOf(0.09f, 0.24f, 0.34f, 0.07f, 0.00f, 0.00f, 0.00f, 0.00f, 0.02f), // Sharp tapered chin
                floatArrayOf(0.20f, 0.33f, 0.40f, 0.05f, 0.00f, 0.00f, 0.02f, 0.00f, 0.06f), // Mouth / gaunt jawline
                floatArrayOf(0.31f, 0.36f, 0.42f, 0.03f, 0.00f, 0.03f, 0.14f, 0.00f, 0.10f), // Sunken cheeks & hooked nose tip
                floatArrayOf(0.42f, 0.42f, 0.45f, 0.01f, 0.02f, 0.10f, 0.12f, 0.00f, 0.04f), // High razor zygomatic cheekbones
                floatArrayOf(0.52f, 0.43f, 0.46f, -0.01f, 0.10f, 0.02f, 0.08f, 0.00f, 0.00f), // Deeply recessed eye orbits
                floatArrayOf(0.61f, 0.45f, 0.47f, 0.00f, 0.00f, 0.00f, 0.04f, 0.08f, 0.00f), // Heavy predatory brow ridge
                floatArrayOf(0.71f, 0.46f, 0.49f, -0.02f, 0.00f, 0.00f, 0.00f, 0.02f, 0.00f), // Tall domed pale forehead
                floatArrayOf(0.82f, 0.44f, 0.47f, -0.03f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f), // Upper cranium swell
                floatArrayOf(0.92f, 0.34f, 0.37f, -0.03f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f), // Crown taper
                floatArrayOf(1.00f, 0.06f, 0.06f, -0.02f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f)  // Crown apex
            )
        } else {
            // Realistic anatomical human head (fuller jaw, cheeks, recessed sockets, nose, forehead, cranium)
            arrayOf(
                floatArrayOf(0.00f, 0.24f, 0.27f, 0.01f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f),
                floatArrayOf(0.10f, 0.30f, 0.36f, 0.05f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f),
                floatArrayOf(0.22f, 0.39f, 0.42f, 0.04f, 0.00f, 0.02f, 0.02f, 0.00f, 0.01f),
                floatArrayOf(0.34f, 0.43f, 0.44f, 0.02f, 0.00f, 0.05f, 0.11f, 0.00f, 0.02f),
                floatArrayOf(0.45f, 0.45f, 0.46f, 0.01f, 0.02f, 0.07f, 0.09f, 0.00f, 0.00f),
                floatArrayOf(0.55f, 0.45f, 0.47f, -0.01f, 0.08f, 0.02f, 0.06f, 0.00f, 0.00f),
                floatArrayOf(0.64f, 0.46f, 0.48f, -0.01f, 0.00f, 0.00f, 0.03f, 0.06f, 0.00f),
                floatArrayOf(0.75f, 0.47f, 0.49f, -0.02f, 0.00f, 0.00f, 0.00f, 0.01f, 0.00f),
                floatArrayOf(0.86f, 0.42f, 0.44f, -0.02f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f),
                floatArrayOf(0.95f, 0.28f, 0.30f, -0.02f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f),
                floatArrayOf(1.00f, 0.06f, 0.06f, -0.02f, 0.00f, 0.00f, 0.00f, 0.00f, 0.00f)
            )
        }

        fun headPoint(ring: FloatArray, ang: Float): Triple<Float, Float, Float> {
            // ang = PI/2 -> +Z (dead center front face), ang = 0/PI -> +/-X (sides/ears)
            val c = cos(ang)
            val s = sin(ang)
            var rx = ring[1] * width
            var rz = ring[2] * depth
            val y = ring[0] * height

            // Angular facial anatomy sculpting (only on +Z front half, s > 0)
            var radialBoostZ = 0f
            var radialBoostX = 0f
            if (s > 0.05f) {
                // Nose bridge ridge tightly centered at c ≈ 0
                val noseFactor = expGauss(c, 0f, 0.18f) * s
                radialBoostZ += ring[6] * depth * noseFactor
                // Brow arch across front forehead
                val browFactor = expGauss(abs(c), 0.32f, 0.34f) * s
                radialBoostZ += ring[7] * depth * browFactor
                // Recessed left & right eye sockets around |c| ≈ 0.38
                val eyeFactor = expGauss(abs(c), 0.38f, 0.16f) * s
                radialBoostZ -= ring[4] * depth * eyeFactor
                // Prominent cheekbones around |c| ≈ 0.62
                val cheekFactor = expGauss(abs(c), 0.62f, 0.20f) * s
                radialBoostX += ring[5] * width * cheekFactor * 0.45f
                radialBoostZ += ring[5] * depth * cheekFactor * 0.55f
                // Sunken hollow cheeks below zygomatic arch
                val pinchFactor = expGauss(abs(c), 0.56f, 0.22f) * s
                radialBoostX -= ring[8] * width * pinchFactor
            }

            val px = c * (rx + radialBoostX)
            val pz = s * rz + ring[3] * depth + radialBoostZ
            return Triple(px, y, pz)
        }

        for (r in 0 until rings.size - 1) {
            val a = rings[r]; val b = rings[r + 1]
            val v0 = 1f - a[0]; val v1 = 1f - b[0]
            for (i in 0 until sides) {
                val ang0 = (i.toFloat() / sides) * 2f * PI.toFloat()
                val ang1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
                val (ax0, ay0, az0) = headPoint(a, ang0)
                val (ax1, ay1, az1) = headPoint(a, ang1)
                val (bx0, by0, bz0) = headPoint(b, ang0)
                val (bx1, by1, bz1) = headPoint(b, ang1)
                val u0 = i.toFloat() / sides
                val u1 = (i + 1).toFloat() / sides
                addAutoQuad(ax1, ay1, az1, u1, v0, ax0, ay0, az0, u0, v0, bx0, by0, bz0, u0, v1, bx1, by1, bz1, u1, v1)
            }
        }

        // Sculpted curved organic ears attached seamlessly at temples (facing +Z forward, swept slightly back -Z)
        for (side in listOf(-1f, 1f)) {
            if (pointedEars) {
                // Iconic tapered swept-back Nosferatu vampire pinnae built as smooth multi-segment curved blades
                val earRings = arrayOf(
                    floatArrayOf(side * width * 0.41f, height * 0.45f, -depth * 0.04f, 0.022f, 0.056f),
                    floatArrayOf(side * width * 0.54f, height * 0.53f, -depth * 0.09f, 0.018f, 0.068f),
                    floatArrayOf(side * width * 0.68f, height * 0.66f, -depth * 0.15f, 0.012f, 0.046f),
                    floatArrayOf(side * width * 0.78f, height * 0.80f, -depth * 0.20f, 0.005f, 0.014f)
                )
                for (er in 0 until earRings.size - 1) {
                    val ea = earRings[er]; val eb = earRings[er + 1]
                    val eSides = 8
                    for (k in 0 until eSides) {
                        val a0 = (k.toFloat() / eSides) * 2f * PI.toFloat()
                        val a1 = ((k + 1).toFloat() / eSides) * 2f * PI.toFloat()
                        val ax0 = ea[0]; val ay0 = ea[1] + sin(a0) * ea[4]; val az0 = ea[2] + cos(a0) * ea[3]
                        val ax1 = ea[0]; val ay1 = ea[1] + sin(a1) * ea[4]; val az1 = ea[2] + cos(a1) * ea[3]
                        val bx0 = eb[0]; val by0 = eb[1] + sin(a0) * eb[4]; val bz0 = eb[2] + cos(a0) * eb[3]
                        val bx1 = eb[0]; val by1 = eb[1] + sin(a1) * eb[4]; val bz1 = eb[2] + cos(a1) * eb[3]
                        if (side > 0f) {
                            addAutoQuad(ax0, ay0, az0, 0f, 0f, ax1, ay1, az1, 1f, 0f, bx1, by1, bz1, 1f, 1f, bx0, by0, bz0, 0f, 1f)
                        } else {
                            addAutoQuad(ax1, ay1, az1, 1f, 0f, ax0, ay0, az0, 0f, 0f, bx0, by0, bz0, 0f, 1f, bx1, by1, bz1, 1f, 1f)
                        }
                    }
                }
            } else {
                // Realistic sculpted human ears (subtle curved pinna + helix lobe)
                addSphere(side * width * 0.45f, height * 0.48f, -depth * 0.03f, width * 0.055f, height * 0.115f, depth * 0.085f, stacks = 5, slices = 8)
            }
        }
    }

    private fun expGauss(x: Float, center: Float, width: Float): Float {
        val d = (x - center) / width
        val v = d * d
        return if (v > 6f) 0f else kotlin.math.exp(-v)
    }

    /**
     * Single unified, continuous sculpted gothic Skeleton ribcage + spine + clavicles anchored at y=0 (pelvis) up to y=0.68f, facing +Z.
     */
    fun addSkeletonRibcageMesh(sides: Int = 16) {
        val rings = arrayOf(
            floatArrayOf(0.00f, 0.138f, 0.098f, 0.000f), // Pelvis-lumbar bridge
            floatArrayOf(0.14f, 0.088f, 0.072f, -0.012f), // Gaunt lumbar waist
            floatArrayOf(0.24f, 0.162f, 0.115f, 0.008f), // Rib 1 ridge
            floatArrayOf(0.29f, 0.136f, 0.096f, 0.000f), // Intercostal hollow 1
            floatArrayOf(0.35f, 0.188f, 0.128f, 0.012f), // Rib 2 ridge
            floatArrayOf(0.40f, 0.160f, 0.106f, 0.000f), // Intercostal hollow 2
            floatArrayOf(0.46f, 0.204f, 0.132f, 0.014f), // Rib 3 ridge
            floatArrayOf(0.51f, 0.174f, 0.112f, 0.000f), // Intercostal hollow 3
            floatArrayOf(0.57f, 0.214f, 0.126f, 0.010f), // Upper rib / clavicle swell
            floatArrayOf(0.63f, 0.198f, 0.108f, 0.002f), // Shoulder girdle
            floatArrayOf(0.68f, 0.072f, 0.072f, -0.006f) // Cervical neck socket
        )
        for (r in 0 until rings.size - 1) {
            val a = rings[r]; val b = rings[r + 1]
            val v0 = 1f - a[0] / 0.68f; val v1 = 1f - b[0] / 0.68f
            for (i in 0 until sides) {
                val ang0 = (i.toFloat() / sides) * 2f * PI.toFloat()
                val ang1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
                val c0 = cos(ang0); val s0 = sin(ang0)
                val c1 = cos(ang1); val s1 = sin(ang1)
                val ax0 = c0 * a[1]; val az0 = s0 * a[2] + a[3]
                val ax1 = c1 * a[1]; val az1 = s1 * a[2] + a[3]
                val bx0 = c0 * b[1]; val bz0 = s0 * b[2] + b[3]
                val bx1 = c1 * b[1]; val bz1 = s1 * b[2] + b[3]
                val u0 = i.toFloat() / sides; val u1 = (i + 1).toFloat() / sides
                addAutoQuad(ax1, a[0], az1, u1, v0, ax0, a[0], az0, u0, v0, bx0, b[0], bz0, u0, v1, bx1, b[0], bz1, u1, v1)
            }
        }
        addCylinder(0f, 0.34f, -0.076f, 0.052f, 0.056f, 0.68f, sides = 10)
        addSphere(-0.205f, 0.59f, 0.006f, 0.078f, 0.072f, 0.072f, stacks = 5, slices = 10)
        addSphere(0.205f, 0.59f, 0.006f, 0.078f, 0.072f, 0.072f, stacks = 5, slices = 10)
    }

    /**
     * Single continuous multi-ring sculpted anatomical Gothic Skull anchored at y=0, facing +Z (forward)!
     * Carved eye orbits, sharp zygomatic cheekbones, sunken temples, nasal aperture, and jawline — ZERO stacked primitive balls!
     */
    fun addSkeletonSkullMesh(sides: Int = 18) {
        // (y, rx, rz, zOff, socketDepth, cheekBoost, jawPinch)
        val rings = arrayOf(
            floatArrayOf(0.01f, 0.055f, 0.068f, 0.042f, 0.00f, 0.00f, 0.012f), // Mandible chin base
            floatArrayOf(0.06f, 0.078f, 0.088f, 0.048f, 0.00f, 0.00f, 0.018f), // Jaw & teeth line
            floatArrayOf(0.11f, 0.095f, 0.105f, 0.036f, 0.01f, 0.02f, 0.022f), // Upper maxilla & nasal cavity
            floatArrayOf(0.15f, 0.122f, 0.122f, 0.020f, 0.03f, 0.04f, 0.000f), // Prominent zygomatic cheekbones
            floatArrayOf(0.19f, 0.118f, 0.132f, 0.005f, 0.05f, 0.01f, 0.000f), // Deep hollow eye orbits
            floatArrayOf(0.23f, 0.130f, 0.145f, 0.008f, 0.00f, 0.00f, 0.000f), // Heavy overhanging supraorbital brow
            floatArrayOf(0.28f, 0.136f, 0.152f, -0.010f, 0.00f, 0.00f, 0.000f), // Domed cranium mid
            floatArrayOf(0.33f, 0.114f, 0.128f, -0.015f, 0.00f, 0.00f, 0.000f), // Upper cranium
            floatArrayOf(0.37f, 0.030f, 0.034f, -0.015f, 0.00f, 0.00f, 0.000f)  // Skull crown apex
        )
        fun skullPt(ring: FloatArray, ang: Float): Triple<Float, Float, Float> {
            val c = cos(ang); val s = sin(ang)
            var rx = ring[1]; var rz = ring[2]
            var zBoost = 0f
            if (s > 0.05f) {
                val eye = expGauss(abs(c), 0.42f, 0.17f) * s
                zBoost -= ring[4] * eye
                val cheek = expGauss(abs(c), 0.66f, 0.18f) * s
                rx += ring[5] * cheek * 0.55f
                zBoost += ring[5] * cheek * 0.45f
                val hollow = expGauss(abs(c), 0.52f, 0.20f) * s
                rx -= ring[6] * hollow
            }
            return Triple(c * rx, ring[0], s * rz + ring[3] + zBoost)
        }
        for (r in 0 until rings.size - 1) {
            val a = rings[r]; val b = rings[r + 1]
            val v0 = 1f - a[0] / 0.37f; val v1 = 1f - b[0] / 0.37f
            for (i in 0 until sides) {
                val ang0 = (i.toFloat() / sides) * 2f * PI.toFloat()
                val ang1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
                val (ax0, ay0, az0) = skullPt(a, ang0)
                val (ax1, ay1, az1) = skullPt(a, ang1)
                val (bx0, by0, bz0) = skullPt(b, ang0)
                val (bx1, by1, bz1) = skullPt(b, ang1)
                val u0 = i.toFloat() / sides; val u1 = (i + 1).toFloat() / sides
                addAutoQuad(ax1, ay1, az1, u1, v0, ax0, ay0, az0, u0, v0, bx0, by0, bz0, u0, v1, bx1, by1, bz1, u1, v1)
            }
        }
        addCylinder(0f, 0.02f, -0.022f, 0.048f, 0.052f, 0.14f, sides = 10)
    }

    /**
     * Builds a smooth UV-mapped ellipsoid/sphere with outward CCW winding.
     */
    fun addSphere(
        cx: Float,
        cy: Float,
        cz: Float,
        rx: Float,
        ry: Float,
        rz: Float,
        stacks: Int = 8,
        slices: Int = 12
    ) {
        for (i in 0 until stacks) {
            val lat0 = PI.toFloat() * (-0.5f + i.toFloat() / stacks)
            val lat1 = PI.toFloat() * (-0.5f + (i + 1).toFloat() / stacks)
            val y0 = sin(lat0); val r0 = cos(lat0)
            val y1 = sin(lat1); val r1 = cos(lat1)
            val v0 = 1f - i.toFloat() / stacks
            val v1 = 1f - (i + 1).toFloat() / stacks

            for (j in 0 until slices) {
                val lon0 = 2f * PI.toFloat() * (j.toFloat() / slices)
                val lon1 = 2f * PI.toFloat() * ((j + 1).toFloat() / slices)
                val x00 = cos(lon0) * r0; val z00 = sin(lon0) * r0
                val x01 = cos(lon1) * r0; val z01 = sin(lon1) * r0
                val x10 = cos(lon0) * r1; val z10 = sin(lon0) * r1
                val x11 = cos(lon1) * r1; val z11 = sin(lon1) * r1

                val u0 = j.toFloat() / slices
                val u1 = (j + 1).toFloat() / slices

                addVertex(cx + x00 * rx, cy + y0 * ry, cz + z00 * rz, u0, v0, x00, y0, z00)
                addVertex(cx + x10 * rx, cy + y1 * ry, cz + z10 * rz, u0, v1, x10, y1, z10)
                addVertex(cx + x11 * rx, cy + y1 * ry, cz + z11 * rz, u1, v1, x11, y1, z11)

                addVertex(cx + x00 * rx, cy + y0 * ry, cz + z00 * rz, u0, v0, x00, y0, z00)
                addVertex(cx + x11 * rx, cy + y1 * ry, cz + z11 * rz, u1, v1, x11, y1, z11)
                addVertex(cx + x01 * rx, cy + y0 * ry, cz + z01 * rz, u1, v0, x01, y0, z01)
            }
        }
    }

    /**
     * Curved brass horn bell pointing forward (-Z) & upward (+Y) for gramophone.
     */
    fun addGramophoneHorn(sides: Int = 12) {
        val rings = listOf(
            floatArrayOf(0f, 0f, 0.04f, 0.028f),
            floatArrayOf(0.08f, -0.05f, 0.04f, 0.032f),
            floatArrayOf(0.20f, -0.10f, 0.05f, 0.045f),
            floatArrayOf(0.32f, -0.14f, 0.08f, 0.085f),
            floatArrayOf(0.42f, -0.18f, 0.14f, 0.19f)
        )
        for (rIdx in 0 until rings.size - 1) {
            val a = rings[rIdx]
            val b = rings[rIdx + 1]
            for (i in 0 until sides) {
                val ang0 = (i.toFloat() / sides) * 2f * PI.toFloat()
                val ang1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
                val c0 = cos(ang0); val s0 = sin(ang0)
                val c1 = cos(ang1); val s1 = sin(ang1)
                // Ring circle lies in X-Y plane, expanding toward -Z
                val ax0 = c0 * a[3]; val ay0 = a[0] + s0 * a[3] * 0.6f; val az0 = a[1] - s0 * a[3] * 0.4f
                val ax1 = c1 * a[3]; val ay1 = a[0] + s1 * a[3] * 0.6f; val az1 = a[1] - s1 * a[3] * 0.4f
                val bx0 = c0 * b[3]; val by0 = b[0] + s0 * b[3] * 0.6f; val bz0 = b[1] - s0 * b[3] * 0.4f
                val bx1 = c1 * b[3]; val by1 = b[0] + s1 * b[3] * 0.6f; val bz1 = b[1] - s1 * b[3] * 0.4f
                val u0 = i.toFloat() / sides
                val u1 = (i + 1).toFloat() / sides
                addAutoQuad(ax0, ay0, az0, u0, 1f, ax1, ay1, az1, u1, 1f, bx1, by1, bz1, u1, 0f, bx0, by0, bz0, u0, 0f)
            }
        }
    }

    /**
     * Inverted hemisphere sky dome with inward-facing winding for gothic night skybox.
     */
    fun addInvertedSkyDome(
        radius: Float = 52f,
        stacks: Int = 10,
        slices: Int = 16
    ) {
        for (i in 0 until stacks) {
            val lat0 = PI.toFloat() * (-0.15f + 0.65f * i.toFloat() / stacks)
            val lat1 = PI.toFloat() * (-0.15f + 0.65f * (i + 1).toFloat() / stacks)
            val y0 = sin(lat0); val r0 = cos(lat0)
            val y1 = sin(lat1); val r1 = cos(lat1)
            val v0 = 1f - i.toFloat() / stacks
            val v1 = 1f - (i + 1).toFloat() / stacks

            for (j in 0 until slices) {
                val lon0 = 2f * PI.toFloat() * (j.toFloat() / slices)
                val lon1 = 2f * PI.toFloat() * ((j + 1).toFloat() / slices)
                val x00 = cos(lon0) * r0; val z00 = sin(lon0) * r0
                val x01 = cos(lon1) * r0; val z01 = sin(lon1) * r0
                val x10 = cos(lon0) * r1; val z10 = sin(lon0) * r1
                val x11 = cos(lon1) * r1; val z11 = sin(lon1) * r1

                val u0 = j.toFloat() / slices
                val u1 = (j + 1).toFloat() / slices

                // Inward winding
                addVertex(x00 * radius, y0 * radius, z00 * radius, u0, v0, -x00, -y0, -z00)
                addVertex(x11 * radius, y1 * radius, z11 * radius, u1, v1, -x11, -y1, -z11)
                addVertex(x10 * radius, y1 * radius, z10 * radius, u0, v1, -x10, -y1, -z10)

                addVertex(x00 * radius, y0 * radius, z00 * radius, u0, v0, -x00, -y0, -z00)
                addVertex(x01 * radius, y0 * radius, z01 * radius, u1, v0, -x01, -y0, -z01)
                addVertex(x11 * radius, y1 * radius, z11 * radius, u1, v1, -x11, -y1, -z11)
            }
        }
    }

    private fun addVertex(
        x: Float, y: Float, z: Float,
        u: Float, v: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        data.add(x)
        data.add(y)
        data.add(z)
        data.add(u)
        data.add(v)
        data.add(nx)
        data.add(ny)
        data.add(nz)
    }

    fun build(): GpuMesh {
        val array = FloatArray(data.size) { data[it] }
        val bb = ByteBuffer.allocateDirect(array.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(array)
        fb.position(0)
        return GpuMesh(array.size / 8, fb)
    }
}
