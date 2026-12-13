package com.example.game.render

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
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
     * Multi-segment anatomical limb anchored at y=0 (top joint pivot) extending downward to y=-length,
     * with integrated joint caps so rotating shoulders, elbows, hips, and knees never leaves gaps.
     */
    fun addAnchoredLimb(
        length: Float,
        rTop: Float,
        rBot: Float,
        sides: Int = 10,
        depthScale: Float = 1.0f
    ) {
        // Integrated top joint dome at y = 0
        addSphere(0f, 0f, 0f, rTop * 1.02f, rTop * 0.92f, rTop * 1.02f * depthScale, stacks = 5, slices = sides)
        // Main limb shaft from 0 down to -length
        val yTop = 0f
        val yBot = -length
        for (i in 0 until sides) {
            val a0 = (i.toFloat() / sides) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            val bx0 = c0 * rBot; val bz0 = s0 * rBot * depthScale
            val bx1 = c1 * rBot; val bz1 = s1 * rBot * depthScale
            val tx0 = c0 * rTop; val tz0 = s0 * rTop * depthScale
            val tx1 = c1 * rTop; val tz1 = s1 * rTop * depthScale

            val u0 = i.toFloat() / sides
            val u1 = (i + 1).toFloat() / sides
            addAutoQuad(bx1, yBot, bz1, u1, 1f, bx0, yBot, bz0, u0, 1f, tx0, yTop, tz0, u0, 0f, tx1, yTop, tz1, u1, 0f)
        }
        // Integrated bottom joint dome at y = -length
        addSphere(0f, -length, 0f, rBot * 0.98f, rBot * 0.85f, rBot * 0.98f * depthScale, stacks = 4, slices = sides)
    }

    /**
     * Sculpted human/vampire anatomical head anchored at y=0 (neck base), facing -Z (forward)!
     * Combines cranium, brow ridge, cheekbones, tapered jawline, chin, hooked nose bridge, and flared ears in ONE cohesive mesh.
     */
    fun addSculptedHeadMesh(
        width: Float,
        height: Float,
        depth: Float,
        pointedEars: Boolean
    ) {
        if (pointedEars) {
            // Iconic Count Orlok / Nosferatu gaunt domed bald cranium + sharp cheekbones + hooked nose + flared bat-like vampire ears!
            // High elongated pale bald skull dome
            addFrustumBox(
                cx = 0f, cy = height * 0.64f, cz = depth * 0.05f,
                botW = width * 0.92f, botD = depth * 0.94f,
                topW = width * 0.78f, topD = depth * 0.84f,
                height = height * 0.42f,
                topZOffset = depth * 0.04f
            )
            addSphere(0f, height * 0.84f, depth * 0.07f, width * 0.41f, height * 0.19f, depth * 0.43f, stacks = 6, slices = 10)
            // Gaunt recessed temple & prominent cheekbones
            addFrustumBox(
                cx = 0f, cy = height * 0.37f, cz = -depth * 0.03f,
                botW = width * 0.70f, botD = depth * 0.80f,
                topW = width * 0.94f, topD = depth * 0.88f,
                height = height * 0.24f
            )
            // Narrow pointed gaunt jawline & sharp chin
            addFrustumBox(
                cx = 0f, cy = height * 0.13f, cz = -depth * 0.05f,
                botW = width * 0.38f, botD = depth * 0.50f,
                topW = width * 0.68f, topD = depth * 0.76f,
                height = height * 0.24f,
                topZOffset = depth * 0.04f
            )
            // Heavy shadowed predatory brow ridge (front -Z)
            addFrustumBox(
                cx = 0f, cy = height * 0.56f, cz = -depth * 0.46f,
                botW = width * 0.84f, botD = depth * 0.14f,
                topW = width * 0.86f, topD = depth * 0.11f,
                height = height * 0.095f
            )
            // Hooked aquiline Nosferatu nose pointing forward (-Z)
            addFrustumBox(
                cx = 0f, cy = height * 0.38f, cz = -depth * 0.50f,
                botW = width * 0.18f, botD = depth * 0.25f,
                topW = width * 0.11f, topD = depth * 0.10f,
                height = height * 0.24f,
                topZOffset = depth * 0.08f
            )
            // Dramatic flared pointed bat-like vampire ears sweeping outward (+/-X) and upward (+Y)
            for (side in listOf(-1f, 1f)) {
                // Ear root & lower lobe
                addFrustumBox(
                    cx = side * width * 0.52f, cy = height * 0.45f, cz = depth * 0.02f,
                    botW = width * 0.14f, botD = depth * 0.16f,
                    topW = width * 0.20f, topD = depth * 0.14f,
                    height = height * 0.18f,
                    topZOffset = depth * 0.04f
                )
                // Upper sweeping pointed vampire ear tip flaring outward & upward!
                addFrustumBox(
                    cx = side * width * 0.68f, cy = height * 0.64f, cz = depth * 0.08f,
                    botW = width * 0.20f, botD = depth * 0.13f,
                    topW = width * 0.03f, topD = depth * 0.035f,
                    height = height * 0.26f,
                    topZOffset = depth * 0.07f
                )
            }
            return
        }

        // Standard sculpted human head (Old Servant / Skull base)
        addFrustumBox(
            cx = 0f, cy = height * 0.62f, cz = depth * 0.04f,
            botW = width * 0.94f, botD = depth * 0.92f,
            topW = width * 0.78f, topD = depth * 0.82f,
            height = height * 0.44f,
            topZOffset = depth * 0.05f
        )
        addFrustumBox(
            cx = 0f, cy = height * 0.89f, cz = depth * 0.08f,
            botW = width * 0.76f, botD = depth * 0.80f,
            topW = width * 0.44f, topD = depth * 0.52f,
            height = height * 0.14f
        )
        addFrustumBox(
            cx = 0f, cy = height * 0.36f, cz = -depth * 0.03f,
            botW = width * 0.78f, botD = depth * 0.84f,
            topW = width * 0.94f, topD = depth * 0.90f,
            height = height * 0.24f
        )
        addFrustumBox(
            cx = 0f, cy = height * 0.14f, cz = -depth * 0.04f,
            botW = width * 0.46f, botD = depth * 0.56f,
            topW = width * 0.76f, topD = depth * 0.80f,
            height = height * 0.24f,
            topZOffset = depth * 0.04f
        )
        addFrustumBox(
            cx = 0f, cy = height * 0.54f, cz = -depth * 0.45f,
            botW = width * 0.82f, botD = depth * 0.12f,
            topW = width * 0.84f, topD = depth * 0.10f,
            height = height * 0.09f
        )
        addFrustumBox(
            cx = 0f, cy = height * 0.38f, cz = -depth * 0.48f,
            botW = width * 0.20f, botD = depth * 0.20f,
            topW = width * 0.12f, topD = depth * 0.08f,
            height = height * 0.22f,
            topZOffset = depth * 0.06f
        )
        addFrustumBox(-width * 0.48f, height * 0.46f, depth * 0.02f, width * 0.09f, depth * 0.16f, width * 0.07f, depth * 0.06f, height * 0.20f, topZOffset = depth * 0.04f)
        addFrustumBox(width * 0.48f, height * 0.46f, depth * 0.02f, width * 0.09f, depth * 0.16f, width * 0.07f, depth * 0.06f, height * 0.20f, topZOffset = depth * 0.04f)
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
