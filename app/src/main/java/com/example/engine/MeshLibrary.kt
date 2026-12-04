package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(
    private val vboId: Int,
    private val vertexCount: Int
) {
    fun draw() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 24, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 24, 12)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    }

    fun release() {
        if (vboId != 0) {
            GLES30.glDeleteBuffers(1, intArrayOf(vboId), 0)
        }
    }
}

class MeshLibrary {

    lateinit var cube: GlMesh
        private set
    lateinit var cylinder: GlMesh
        private set
    lateinit var octaSphere: GlMesh
        private set
    lateinit var groundPlane: GlMesh
        private set

    private var initialized = false

    fun init() {
        if (initialized) return
        cube = uploadMesh(buildCubeVertices())
        cylinder = uploadMesh(buildCylinderVertices(10))
        octaSphere = uploadMesh(buildOctahedronSphere())
        groundPlane = uploadMesh(buildGroundPlane())
        initialized = true
    }

    fun release() {
        if (!initialized) return
        cube.release()
        cylinder.release()
        octaSphere.release()
        groundPlane.release()
        initialized = false
    }

    private fun uploadMesh(data: FloatArray): GlMesh {
        val buffers = IntArray(1)
        GLES30.glGenBuffers(1, buffers, 0)
        val vbo = buffers[0]
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        bb.put(data).position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, bb, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        return GlMesh(vbo, data.size / 6)
    }

    private fun buildGroundPlane(): FloatArray = floatArrayOf(
        -0.5f, 0f, -0.5f, 0f, 1f, 0f,
        -0.5f, 0f, 0.5f, 0f, 1f, 0f,
        0.5f, 0f, 0.5f, 0f, 1f, 0f,
        -0.5f, 0f, -0.5f, 0f, 1f, 0f,
        0.5f, 0f, 0.5f, 0f, 1f, 0f,
        0.5f, 0f, -0.5f, 0f, 1f, 0f
    )

    private fun buildCubeVertices(): FloatArray {
        val out = ArrayList<Float>(36 * 6)
        fun quad(
            p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray,
            n: FloatArray
        ) {
            fun push(p: FloatArray) {
                out.add(p[0]); out.add(p[1]); out.add(p[2])
                out.add(n[0]); out.add(n[1]); out.add(n[2])
            }
            push(p0); push(p1); push(p2)
            push(p0); push(p2); push(p3)
        }
        val h = 0.5f
        // Front (+Z)
        quad(floatArrayOf(-h, -h, h), floatArrayOf(h, -h, h), floatArrayOf(h, h, h), floatArrayOf(-h, h, h), floatArrayOf(0f, 0f, 1f))
        // Back (-Z)
        quad(floatArrayOf(h, -h, -h), floatArrayOf(-h, -h, -h), floatArrayOf(-h, h, -h), floatArrayOf(h, h, -h), floatArrayOf(0f, 0f, -1f))
        // Left (-X)
        quad(floatArrayOf(-h, -h, -h), floatArrayOf(-h, -h, h), floatArrayOf(-h, h, h), floatArrayOf(-h, h, -h), floatArrayOf(-1f, 0f, 0f))
        // Right (+X)
        quad(floatArrayOf(h, -h, h), floatArrayOf(h, -h, -h), floatArrayOf(h, h, -h), floatArrayOf(h, h, h), floatArrayOf(1f, 0f, 0f))
        // Top (+Y)
        quad(floatArrayOf(-h, h, h), floatArrayOf(h, h, h), floatArrayOf(h, h, -h), floatArrayOf(-h, h, -h), floatArrayOf(0f, 1f, 0f))
        // Bottom (-Y)
        quad(floatArrayOf(-h, -h, -h), floatArrayOf(h, -h, -h), floatArrayOf(h, -h, h), floatArrayOf(-h, -h, h), floatArrayOf(0f, -1f, 0f))
        return out.toFloatArray()
    }

    private fun buildCylinderVertices(segments: Int): FloatArray {
        val out = ArrayList<Float>(segments * 12 * 6)
        val r = 0.5f
        val h = 0.5f
        fun push(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
            out.add(x); out.add(y); out.add(z)
            out.add(nx); out.add(ny); out.add(nz)
        }
        for (i in 0 until segments) {
            val a0 = (2.0 * Math.PI * i / segments)
            val a1 = (2.0 * Math.PI * (i + 1) / segments)
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val x0 = c0 * r; val z0 = s0 * r
            val x1 = c1 * r; val z1 = s1 * r

            // Side quad
            push(x0, -h, z0, c0, 0f, s0)
            push(x1, -h, z1, c1, 0f, s1)
            push(x1, h, z1, c1, 0f, s1)
            push(x0, -h, z0, c0, 0f, s0)
            push(x1, h, z1, c1, 0f, s1)
            push(x0, h, z0, c0, 0f, s0)

            // Top cap
            push(0f, h, 0f, 0f, 1f, 0f)
            push(x0, h, z0, 0f, 1f, 0f)
            push(x1, h, z1, 0f, 1f, 0f)
        }
        return out.toFloatArray()
    }

    private fun buildOctahedronSphere(): FloatArray {
        val out = ArrayList<Float>()
        val verts = arrayOf(
            Vec3(0f, 0.5f, 0f),
            Vec3(0.5f, 0f, 0f),
            Vec3(0f, 0f, 0.5f),
            Vec3(-0.5f, 0f, 0f),
            Vec3(0f, 0f, -0.5f),
            Vec3(0f, -0.5f, 0f)
        )
        val faces = arrayOf(
            intArrayOf(0, 2, 1), intArrayOf(0, 3, 2), intArrayOf(0, 4, 3), intArrayOf(0, 1, 4),
            intArrayOf(5, 1, 2), intArrayOf(5, 2, 3), intArrayOf(5, 3, 4), intArrayOf(5, 4, 1)
        )
        fun pushTri(a: Vec3, b: Vec3, c: Vec3) {
            val ab = b - a
            val ac = c - a
            val n = Vec3(
                ab.y * ac.z - ab.z * ac.y,
                ab.z * ac.x - ab.x * ac.z,
                ab.x * ac.y - ab.y * ac.x
            ).normalized()
            listOf(a, b, c).forEach { v ->
                out.add(v.x); out.add(v.y); out.add(v.z)
                out.add(n.x); out.add(n.y); out.add(n.z)
            }
        }
        for (f in faces) {
            val a = verts[f[0]]
            val b = verts[f[1]]
            val c = verts[f[2]]
            // Subdivide once into 4 smoother facets
            val ab = ((a + b) * 0.5f).normalized() * 0.5f
            val bc = ((b + c) * 0.5f).normalized() * 0.5f
            val ca = ((c + a) * 0.5f).normalized() * 0.5f
            pushTri(a, ab, ca)
            pushTri(ab, b, bc)
            pushTri(ca, bc, c)
            pushTri(ab, bc, ca)
        }
        return out.toFloatArray()
    }
}
