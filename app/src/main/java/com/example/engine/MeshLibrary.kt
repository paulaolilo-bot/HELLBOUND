package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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

    // Core world primitives
    lateinit var cube: GlMesh
        private set
    lateinit var cylinder: GlMesh
        private set
    lateinit var octaSphere: GlMesh
        private set
    lateinit var groundPlane: GlMesh
        private set

    // High-detail sculpted character, armor & creature primitives
    lateinit var beveledArmor: GlMesh
        private set
    lateinit var taperedChest: GlMesh
        private set
    lateinit var pauldron: GlMesh
        private set
    lateinit var helmetDome: GlMesh
        private set
    lateinit var capsule: GlMesh
        private set
    lateinit var smoothSphere: GlMesh
        private set
    lateinit var hornSpike: GlMesh
        private set
    lateinit var octagonalPlate: GlMesh
        private set

    private var initialized = false

    fun init() {
        if (initialized) return
        cube = uploadMesh(buildCubeVertices())
        cylinder = uploadMesh(buildCylinderVertices(14))
        octaSphere = uploadMesh(buildSmoothSphereVertices(subdivisions = 1))
        groundPlane = uploadMesh(buildGroundPlane())

        beveledArmor = uploadMesh(buildBeveledBoxVertices(chamfer = 0.13f))
        taperedChest = uploadMesh(buildTaperedCuirassVertices())
        pauldron = uploadMesh(buildPauldronDomeVertices())
        helmetDome = uploadMesh(buildHelmetDomeVertices())
        capsule = uploadMesh(buildCapsuleVertices(segments = 12, rings = 4))
        smoothSphere = uploadMesh(buildSmoothSphereVertices(subdivisions = 2))
        hornSpike = uploadMesh(buildHornSpikeVertices(segments = 8))
        octagonalPlate = uploadMesh(buildOctagonalPlateVertices())
        initialized = true
    }

    fun release() {
        if (!initialized) return
        cube.release()
        cylinder.release()
        octaSphere.release()
        groundPlane.release()
        beveledArmor.release()
        taperedChest.release()
        pauldron.release()
        helmetDome.release()
        capsule.release()
        smoothSphere.release()
        hornSpike.release()
        octagonalPlate.release()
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

    private fun pushVert(out: MutableList<Float>, p: Vec3, n: Vec3) {
        out.add(p.x); out.add(p.y); out.add(p.z)
        out.add(n.x); out.add(n.y); out.add(n.z)
    }

    private fun pushFlatTri(out: MutableList<Float>, a: Vec3, b: Vec3, c: Vec3) {
        val ab = b - a
        val ac = c - a
        val n = Vec3(
            ab.y * ac.z - ab.z * ac.y,
            ab.z * ac.x - ab.x * ac.z,
            ab.x * ac.y - ab.y * ac.x
        ).normalized()
        pushVert(out, a, n)
        pushVert(out, b, n)
        pushVert(out, c, n)
    }

    private fun pushFlatQuad(out: MutableList<Float>, p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3) {
        pushFlatTri(out, p0, p1, p2)
        pushFlatTri(out, p0, p2, p3)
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
        val h = 0.5f
        pushFlatQuad(out, Vec3(-h, -h, h), Vec3(h, -h, h), Vec3(h, h, h), Vec3(-h, h, h))
        pushFlatQuad(out, Vec3(h, -h, -h), Vec3(-h, -h, -h), Vec3(-h, h, -h), Vec3(h, h, -h))
        pushFlatQuad(out, Vec3(-h, -h, -h), Vec3(-h, -h, h), Vec3(-h, h, h), Vec3(-h, h, -h))
        pushFlatQuad(out, Vec3(h, -h, h), Vec3(h, -h, -h), Vec3(h, h, -h), Vec3(h, h, h))
        pushFlatQuad(out, Vec3(-h, h, h), Vec3(h, h, h), Vec3(h, h, -h), Vec3(-h, h, -h))
        pushFlatQuad(out, Vec3(-h, -h, -h), Vec3(h, -h, -h), Vec3(h, -h, h), Vec3(-h, -h, h))
        return out.toFloatArray()
    }

    /**
     * Chamfered 26-face milled military armor block.
     * Every edge has a crisp 45-degree metallic bevel that catches specular PBR glints.
     */
    private fun buildBeveledBoxVertices(chamfer: Float): FloatArray {
        val out = ArrayList<Float>()
        val h = 0.5f
        val i = h - chamfer

        // 6 main flat faces
        pushFlatQuad(out, Vec3(-i, -i, h), Vec3(i, -i, h), Vec3(i, i, h), Vec3(-i, i, h))       // +Z
        pushFlatQuad(out, Vec3(i, -i, -h), Vec3(-i, -i, -h), Vec3(-i, i, -h), Vec3(i, i, -h))   // -Z
        pushFlatQuad(out, Vec3(-h, -i, -i), Vec3(-h, -i, i), Vec3(-h, i, i), Vec3(-h, i, -i))   // -X
        pushFlatQuad(out, Vec3(h, -i, i), Vec3(h, -i, -i), Vec3(h, i, -i), Vec3(h, i, i))       // +X
        pushFlatQuad(out, Vec3(-i, h, i), Vec3(i, h, i), Vec3(i, h, -i), Vec3(-i, h, -i))       // +Y
        pushFlatQuad(out, Vec3(-i, -h, -i), Vec3(i, -h, -i), Vec3(i, -h, i), Vec3(-i, -h, i))   // -Y

        // 12 chamfer edge strips
        pushFlatQuad(out, Vec3(-i, i, h), Vec3(i, i, h), Vec3(i, h, i), Vec3(-i, h, i))         // +Z +Y
        pushFlatQuad(out, Vec3(-i, -h, i), Vec3(i, -h, i), Vec3(i, -i, h), Vec3(-i, -i, h))     // +Z -Y
        pushFlatQuad(out, Vec3(i, i, -h), Vec3(-i, i, -h), Vec3(-i, h, -i), Vec3(i, h, -i))     // -Z +Y
        pushFlatQuad(out, Vec3(i, -h, -i), Vec3(-i, -h, -i), Vec3(-i, -i, -h), Vec3(i, -i, -h)) // -Z -Y

        pushFlatQuad(out, Vec3(-h, i, -i), Vec3(-h, i, i), Vec3(-i, h, i), Vec3(-i, h, -i))     // -X +Y
        pushFlatQuad(out, Vec3(h, i, i), Vec3(h, i, -i), Vec3(i, h, -i), Vec3(i, h, i))         // +X +Y
        pushFlatQuad(out, Vec3(-i, -h, -i), Vec3(-i, -h, i), Vec3(-h, -i, i), Vec3(-h, -i, -i)) // -X -Y
        pushFlatQuad(out, Vec3(i, -h, i), Vec3(i, -h, -i), Vec3(h, -i, -i), Vec3(h, -i, i))     // +X -Y

        pushFlatQuad(out, Vec3(i, -i, h), Vec3(h, -i, i), Vec3(h, i, i), Vec3(i, i, h))         // +Z +X
        pushFlatQuad(out, Vec3(-h, -i, i), Vec3(-i, -i, h), Vec3(-i, i, h), Vec3(-h, i, i))     // +Z -X
        pushFlatQuad(out, Vec3(-i, -i, -h), Vec3(-h, -i, -i), Vec3(-h, i, -i), Vec3(-i, i, -h)) // -Z -X
        pushFlatQuad(out, Vec3(h, -i, -i), Vec3(i, -i, -h), Vec3(i, i, -h), Vec3(h, i, -i))     // -Z +X

        // 8 triangular beveled corners
        pushFlatTri(out, Vec3(i, i, h), Vec3(h, i, i), Vec3(i, h, i))
        pushFlatTri(out, Vec3(-h, i, i), Vec3(-i, i, h), Vec3(-i, h, i))
        pushFlatTri(out, Vec3(h, i, -i), Vec3(i, i, -h), Vec3(i, h, -i))
        pushFlatTri(out, Vec3(-i, i, -h), Vec3(-h, i, -i), Vec3(-i, h, -i))

        pushFlatTri(out, Vec3(h, -i, i), Vec3(i, -i, h), Vec3(i, -h, i))
        pushFlatTri(out, Vec3(-i, -i, h), Vec3(-h, -i, i), Vec3(-i, -h, i))
        pushFlatTri(out, Vec3(i, -i, -h), Vec3(h, -i, -i), Vec3(i, -h, -i))
        pushFlatTri(out, Vec3(-h, -i, -i), Vec3(-i, -i, -h), Vec3(-i, -h, -i))

        return out.toFloatArray()
    }

    /**
     * Heavy V-taper Gears-style ballistic chest cuirass:
     * Broad armored upper torso tapering cleanly down to a tight tactical waist,
     * with an angled pectoral ridge on the front (-Z forward in local space) and sloped dorsal backplate.
     */
    private fun buildTaperedCuirassVertices(): FloatArray {
        val out = ArrayList<Float>()
        // 3 cross-section rings from bottom (waist) -> mid-chest -> collar top
        data class Ring(val y: Float, val rx: Float, val frontZ: Float, val backZ: Float, val ridgeFront: Float)
        val rings = listOf(
            Ring(-0.50f, 0.34f, -0.34f, 0.32f, -0.39f),
            Ring(0.08f, 0.52f, -0.44f, 0.42f, -0.54f),
            Ring(0.50f, 0.48f, -0.34f, 0.36f, -0.40f)
        )

        fun ringPts(r: Ring): List<Vec3> = listOf(
            Vec3(0f, r.y, r.ridgeFront),             // 0: Front sternum ridge
            Vec3(r.rx * 0.78f, r.y, r.frontZ),       // 1: Front-right pectoral bevel
            Vec3(r.rx, r.y, 0.02f),                  // 2: Right flank
            Vec3(r.rx * 0.72f, r.y, r.backZ),        // 3: Back-right shoulder blade
            Vec3(0f, r.y, r.backZ * 1.12f),          // 4: Back spine ridge
            Vec3(-r.rx * 0.72f, r.y, r.backZ),       // 5: Back-left shoulder blade
            Vec3(-r.rx, r.y, 0.02f),                 // 6: Left flank
            Vec3(-r.rx * 0.78f, r.y, r.frontZ)       // 7: Front-left pectoral bevel
        )

        val ptRings = rings.map { ringPts(it) }
        for (ri in 0 until ptRings.lastIndex) {
            val bot = ptRings[ri]
            val top = ptRings[ri + 1]
            val count = bot.size
            for (k in 0 until count) {
                val next = (k + 1) % count
                pushFlatQuad(out, bot[k], bot[next], top[next], top[k])
            }
        }
        // Top & bottom caps
        val topRing = ptRings.last()
        val topCenter = Vec3(0f, 0.50f, 0f)
        for (k in topRing.indices) {
            pushFlatTri(out, topCenter, topRing[k], topRing[(k + 1) % topRing.size])
        }
        val botRing = ptRings.first()
        val botCenter = Vec3(0f, -0.50f, 0f)
        for (k in botRing.indices) {
            pushFlatTri(out, botCenter, botRing[(k + 1) % botRing.size], botRing[k])
        }
        return out.toFloatArray()
    }

    /**
     * Curved domed multi-facet Gears-of-War shoulder pauldron shell.
     * Oriented like an arching armor dome covering top and outer shoulder.
     */
    private fun buildPauldronDomeVertices(): FloatArray {
        val out = ArrayList<Float>()
        val stacks = 5
        val slices = 10
        val rx = 0.52f
        val ry = 0.48f
        val rz = 0.54f

        fun domePoint(lat: Float, lon: Float): Pair<Vec3, Vec3> {
            val cl = cos(lat); val sl = sin(lat)
            val cn = cos(lon); val sn = sin(lon)
            // Flatten bottom half slightly into a flared armor skirt
            val y = sl * ry
            val flare = if (sl < 0f) 1.0f - sl * 0.18f else 1.0f
            val x = cl * cn * rx * flare
            val z = cl * sn * rz * flare
            val n = Vec3(cl * cn / rx, sl / ry, cl * sn / rz).normalized()
            return Vec3(x, y, z) to n
        }

        val minLat = -0.35f * (PI.toFloat() * 0.5f)
        val maxLat = PI.toFloat() * 0.49f
        for (s in 0 until stacks) {
            val lat0 = minLat + (maxLat - minLat) * (s.toFloat() / stacks)
            val lat1 = minLat + (maxLat - minLat) * ((s + 1).toFloat() / stacks)
            for (k in 0 until slices) {
                val lon0 = (2.0 * PI * k / slices).toFloat()
                val lon1 = (2.0 * PI * (k + 1) / slices).toFloat()
                val (p00, n00) = domePoint(lat0, lon0)
                val (p10, n10) = domePoint(lat0, lon1)
                val (p11, n11) = domePoint(lat1, lon1)
                val (p01, n01) = domePoint(lat1, lon0)
                pushVert(out, p00, n00); pushVert(out, p10, n10); pushVert(out, p11, n11)
                pushVert(out, p00, n00); pushVert(out, p11, n11); pushVert(out, p01, n01)
            }
        }
        // Bottom cap close
        val centerBot = Vec3(0f, sin(minLat) * ry, 0f)
        val nDown = Vec3(0f, -1f, 0f)
        for (k in 0 until slices) {
            val lon0 = (2.0 * PI * k / slices).toFloat()
            val lon1 = (2.0 * PI * (k + 1) / slices).toFloat()
            val (p0, _) = domePoint(minLat, lon0)
            val (p1, _) = domePoint(minLat, lon1)
            pushVert(out, centerBot, nDown); pushVert(out, p1, nDown); pushVert(out, p0, nDown)
        }
        return out.toFloatArray()
    }

    /**
     * Sculpted heavy tactical combat helmet with rounded upper dome,
     * angled brow ridge, armored cheek flares, and reinforced chin/jaw guard.
     */
    private fun buildHelmetDomeVertices(): FloatArray {
        val out = ArrayList<Float>()
        val stacks = 6
        val slices = 14

        fun helmPoint(tY: Float, lon: Float): Pair<Vec3, Vec3> {
            // tY from -1 (chin/neck) to +1 (crown)
            val lat = tY * (PI.toFloat() * 0.48f)
            val cl = cos(lat); val sl = sin(lat)
            val cn = cos(lon); val sn = sin(lon)
            // Taper jaw narrower in front (-Z), flare cheeks slightly, reinforce brow ridge
            val frontFactor = (-sn).coerceAtLeast(0f)
            val jawTaper = if (tY < 0f) 1.0f + tY * 0.22f * frontFactor else 1.0f
            val browBulge = if (tY in 0.05f..0.40f) 1.0f + frontFactor * 0.14f else 1.0f
            val rx = 0.46f * jawTaper
            val ry = 0.50f
            val rz = 0.52f * browBulge
            val x = cl * cn * rx
            val y = sl * ry
            val z = cl * sn * rz
            val n = Vec3(cl * cn / rx, sl / ry, cl * sn / rz).normalized()
            return Vec3(x, y, z) to n
        }

        for (s in 0 until stacks) {
            val y0 = -0.92f + 1.92f * (s.toFloat() / stacks)
            val y1 = -0.92f + 1.92f * ((s + 1).toFloat() / stacks)
            for (k in 0 until slices) {
                val lon0 = (2.0 * PI * k / slices).toFloat()
                val lon1 = (2.0 * PI * (k + 1) / slices).toFloat()
                val (p00, n00) = helmPoint(y0, lon0)
                val (p10, n10) = helmPoint(y0, lon1)
                val (p11, n11) = helmPoint(y1, lon1)
                val (p01, n01) = helmPoint(y1, lon0)
                pushVert(out, p00, n00); pushVert(out, p10, n10); pushVert(out, p11, n11)
                pushVert(out, p00, n00); pushVert(out, p11, n11); pushVert(out, p01, n01)
            }
        }
        return out.toFloatArray()
    }

    /**
     * Smooth anatomical capsule (length 1.0 along Y from -0.5 to +0.5, diameter 1.0 across X/Z).
     * Gives arms, thighs, calves, and creature limbs rounded muscular silhouettes.
     */
    private fun buildCapsuleVertices(segments: Int, rings: Int): FloatArray {
        val out = ArrayList<Float>()
        val r = 0.5f
        val halfShaft = 0.24f

        fun ringYAndRadius(idx: Int, totalRings: Int): Triple<Float, Float, Float> {
            // Lower hemisphere: 0..rings, Upper hemisphere: rings+1..2*rings+1
            return if (idx <= rings) {
                val t = idx.toFloat() / rings
                val angle = -PI.toFloat() * 0.5f + t * (PI.toFloat() * 0.5f)
                Triple(-halfShaft + sin(angle) * (0.5f - halfShaft), cos(angle) * r, sin(angle))
            } else {
                val t = (idx - rings - 1).toFloat() / rings
                val angle = t * (PI.toFloat() * 0.5f)
                Triple(halfShaft + sin(angle) * (0.5f - halfShaft), cos(angle) * r, sin(angle))
            }
        }

        val total = rings * 2 + 1
        for (ri in 0 until total) {
            val (y0, rad0, ny0) = ringYAndRadius(ri, total)
            val (y1, rad1, ny1) = ringYAndRadius(ri + 1, total)
            val c0Rad = sqrt((1f - ny0 * ny0).coerceAtLeast(0f))
            val c1Rad = sqrt((1f - ny1 * ny1).coerceAtLeast(0f))
            for (k in 0 until segments) {
                val a0 = (2.0 * PI * k / segments).toFloat()
                val a1 = (2.0 * PI * (k + 1) / segments).toFloat()
                val ca0 = cos(a0); val sa0 = sin(a0)
                val ca1 = cos(a1); val sa1 = sin(a1)

                val p00 = Vec3(ca0 * rad0, y0, sa0 * rad0)
                val n00 = Vec3(ca0 * c0Rad, ny0, sa0 * c0Rad).normalized()
                val p10 = Vec3(ca1 * rad0, y0, sa1 * rad0)
                val n10 = Vec3(ca1 * c0Rad, ny0, sa1 * c0Rad).normalized()
                val p11 = Vec3(ca1 * rad1, y1, sa1 * rad1)
                val n11 = Vec3(ca1 * c1Rad, ny1, sa1 * c1Rad).normalized()
                val p01 = Vec3(ca0 * rad1, y1, sa0 * rad1)
                val n01 = Vec3(ca0 * c1Rad, ny1, sa0 * c1Rad).normalized()

                pushVert(out, p00, n00); pushVert(out, p10, n10); pushVert(out, p11, n11)
                pushVert(out, p00, n00); pushVert(out, p11, n11); pushVert(out, p01, n01)
            }
        }
        return out.toFloatArray()
    }

    /**
     * Tapered 8-sided armor spike / creature horn / claw blade along +Y (-0.5 base to +0.5 sharp tip).
     */
    private fun buildHornSpikeVertices(segments: Int): FloatArray {
        val out = ArrayList<Float>()
        val r = 0.5f
        val tip = Vec3(0f, 0.5f, 0f)
        val botCenter = Vec3(0f, -0.5f, 0f)
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val p0 = Vec3(cos(a0) * r, -0.5f, sin(a0) * r)
            val p1 = Vec3(cos(a1) * r, -0.5f, sin(a1) * r)
            // Smooth side normals tilted upward
            val n0 = Vec3(cos(a0), 0.45f, sin(a0)).normalized()
            val n1 = Vec3(cos(a1), 0.45f, sin(a1)).normalized()
            val nTip = Vec3((cos(a0) + cos(a1)) * 0.5f, 0.5f, (sin(a0) + sin(a1)) * 0.5f).normalized()
            pushVert(out, p0, n0); pushVert(out, p1, n1); pushVert(out, tip, nTip)
            pushVert(out, botCenter, Vec3(0f, -1f, 0f))
            pushVert(out, p1, Vec3(0f, -1f, 0f))
            pushVert(out, p0, Vec3(0f, -1f, 0f))
        }
        return out.toFloatArray()
    }

    /**
     * Heavy beveled octagonal tactical shield / kneepad / gauntlet armor plate.
     */
    private fun buildOctagonalPlateVertices(): FloatArray {
        val out = ArrayList<Float>()
        val rOuter = 0.50f
        val rInner = 0.36f
        val hMid = 0.28f
        val hTop = 0.50f
        val segs = 8
        val outerTop = Array(segs) { i ->
            val a = (2.0 * PI * (i + 0.5) / segs).toFloat()
            Vec3(cos(a) * rOuter, hMid, sin(a) * rOuter)
        }
        val outerBot = Array(segs) { i ->
            val a = (2.0 * PI * (i + 0.5) / segs).toFloat()
            Vec3(cos(a) * rOuter, -hMid, sin(a) * rOuter)
        }
        val capTop = Array(segs) { i ->
            val a = (2.0 * PI * (i + 0.5) / segs).toFloat()
            Vec3(cos(a) * rInner, hTop, sin(a) * rInner)
        }
        val capBot = Array(segs) { i ->
            val a = (2.0 * PI * (i + 0.5) / segs).toFloat()
            Vec3(cos(a) * rInner, -hTop, sin(a) * rInner)
        }
        val cTop = Vec3(0f, hTop, 0f)
        val cBot = Vec3(0f, -hTop, 0f)
        for (i in 0 until segs) {
            val n = (i + 1) % segs
            pushFlatQuad(out, outerBot[i], outerBot[n], outerTop[n], outerTop[i])
            pushFlatQuad(out, outerTop[i], outerTop[n], capTop[n], capTop[i])
            pushFlatQuad(out, capBot[i], capBot[n], outerBot[n], outerBot[i])
            pushFlatTri(out, cTop, capTop[i], capTop[n])
            pushFlatTri(out, cBot, capBot[n], capBot[i])
        }
        return out.toFloatArray()
    }

    private fun buildCylinderVertices(segments: Int): FloatArray {
        val out = ArrayList<Float>(segments * 18 * 6)
        val r = 0.5f
        val h = 0.5f
        fun push(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
            out.add(x); out.add(y); out.add(z)
            out.add(nx); out.add(ny); out.add(nz)
        }
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments)
            val a1 = (2.0 * PI * (i + 1) / segments)
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val x0 = c0 * r; val z0 = s0 * r
            val x1 = c1 * r; val z1 = s1 * r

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

            // Bottom cap
            push(0f, -h, 0f, 0f, -1f, 0f)
            push(x1, -h, z1, 0f, -1f, 0f)
            push(x0, -h, z0, 0f, -1f, 0f)
        }
        return out.toFloatArray()
    }

    private fun buildSmoothSphereVertices(subdivisions: Int): FloatArray {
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
        fun subdivide(a: Vec3, b: Vec3, c: Vec3, depth: Int) {
            if (depth == 0) {
                pushVert(out, a, a.normalized())
                pushVert(out, b, b.normalized())
                pushVert(out, c, c.normalized())
                return
            }
            val ab = ((a + b) * 0.5f).normalized() * 0.5f
            val bc = ((b + c) * 0.5f).normalized() * 0.5f
            val ca = ((c + a) * 0.5f).normalized() * 0.5f
            subdivide(a, ab, ca, depth - 1)
            subdivide(ab, b, bc, depth - 1)
            subdivide(ca, bc, c, depth - 1)
            subdivide(ab, bc, ca, depth - 1)
        }
        for (f in faces) {
            subdivide(verts[f[0]], verts[f[1]], verts[f[2]], subdivisions)
        }
        return out.toFloatArray()
    }
}
