package com.example.game.render

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Triangle mesh container: 8 floats per vertex (x, y, z, u, v, nx, ny, nz).
 */
class GpuMesh(val vertexCount: Int, val buffer: FloatBuffer)

class MeshBuilder {
    private val data = ArrayList<Float>(1024)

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
     * Builds a smooth tapered prism / cylinder (columns, trees, limbs, flashlight body, coat).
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

            val nx = cos((a0 + a1) * 0.5f)
            val nz = sin((a0 + a1) * 0.5f)
            val u0 = (i.toFloat() / sides) * uScale
            val u1 = ((i + 1).toFloat() / sides) * uScale

            addQuad(bx1, y0, bz1, u1, vScale, bx0, y0, bz0, u0, vScale, tx0, y1, tz0, u0, 0f, tx1, y1, tz1, u1, 0f, nx, 0.1f, nz)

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
     * Builds a smooth UV-mapped ellipsoid/sphere (skulls, shoulder joints, knuckles, lamp globes).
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

                // Counter-clockwise outward winding
                addVertex(cx + x00 * rx, cy + y0 * ry, cz + z00 * rz, u0, v0, x00, y0, z00)
                addVertex(cx + x10 * rx, cy + y1 * ry, cz + z10 * rz, u0, v1, x10, y1, z10)
                addVertex(cx + x11 * rx, cy + y1 * ry, cz + z11 * rz, u1, v1, x11, y1, z11)

                addVertex(cx + x00 * rx, cy + y0 * ry, cz + z00 * rz, u0, v0, x00, y0, z00)
                addVertex(cx + x11 * rx, cy + y1 * ry, cz + z11 * rz, u1, v1, x11, y1, z11)
                addVertex(cx + x01 * rx, cy + y0 * ry, cz + z01 * rz, u1, v0, x01, y0, z01)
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
