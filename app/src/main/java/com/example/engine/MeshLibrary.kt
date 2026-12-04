package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * OpenGL ES 3.0 interleaved vertex buffer object:
 * Stride = 32 bytes = pos(3) + normal(3) + uv(2).
 */
class GlMesh(
    private val vboId: Int,
    private val vertexCount: Int
) {
    fun draw() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 32, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 32, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 32, 24)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    }

    fun release() {
        if (vboId != 0) {
            GLES30.glDeleteBuffers(1, intArrayOf(vboId), 0)
        }
    }
}

/**
 * High-subdivision UV-mapped 3D mesh library for realistic human soldiers,
 * smooth organic horror creatures, and detailed architectural map geometry.
 * Eliminates blocky flat-shaded robot shapes in favor of smooth anatomical & architectural meshes.
 */
class MeshLibrary {

    // Core textured architecture & prop primitives
    lateinit var cube: GlMesh
        private set
    lateinit var cylinder: GlMesh
        private set
    lateinit var octaSphere: GlMesh
        private set
    lateinit var groundPlane: GlMesh
        private set
    lateinit var skyDome: GlMesh
        private set
    lateinit var jerseyBarrier: GlMesh
        private set
    lateinit var sandbag: GlMesh
        private set
    lateinit var rubbleMound: GlMesh
        private set

    // High-poly smooth anatomical human & organic creature meshes
    lateinit var humanHead: GlMesh
        private set
    lateinit var humanTorso: GlMesh
        private set
    lateinit var tacticalVest: GlMesh
        private set
    lateinit var openCombatHelmet: GlMesh
        private set
    lateinit var hairCap: GlMesh
        private set
    lateinit var anatomicalLimb: GlMesh
        private set
    lateinit var combatBoot: GlMesh
        private set

    // Shared smooth organic & tactical gear meshes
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
        cylinder = uploadMesh(buildCylinderVertices(24))
        octaSphere = uploadMesh(buildSmoothSphereVertices(subdivisions = 2))
        groundPlane = uploadMesh(buildGroundPlane())
        skyDome = uploadMesh(buildSkyDomeVertices(slices = 32, stacks = 16))
        jerseyBarrier = uploadMesh(buildJerseyBarrierVertices())
        sandbag = uploadMesh(buildSandbagVertices(slices = 16, stacks = 8))
        rubbleMound = uploadMesh(buildRubbleMoundVertices(slices = 14, rings = 5))

        // High-poly smooth human anatomical meshes (NO blocky squares!)
        humanHead = uploadMesh(buildHumanHeadVertices(slices = 24, stacks = 18))
        humanTorso = uploadMesh(buildHumanTorsoVertices(slices = 24, stacks = 14))
        tacticalVest = uploadMesh(buildTacticalVestVertices(slices = 24, stacks = 10))
        openCombatHelmet = uploadMesh(buildOpenCombatHelmetVertices(slices = 24, stacks = 12))
        hairCap = uploadMesh(buildHairCapVertices(slices = 20, stacks = 10))
        anatomicalLimb = uploadMesh(buildAnatomicalLimbVertices(slices = 18, stacks = 10))
        combatBoot = uploadMesh(buildCombatBootVertices(slices = 16, stacks = 8))

        // Upgraded smooth secondary meshes
        beveledArmor = uploadMesh(buildRoundedPlateVertices(slices = 16, stacks = 8))
        taperedChest = uploadMesh(buildSmoothOrganicThoraxVertices(slices = 22, stacks = 12))
        pauldron = uploadMesh(buildPauldronDomeVertices(slices = 18, stacks = 8))
        helmetDome = uploadMesh(buildCreatureSkullVertices(slices = 20, stacks = 12))
        capsule = uploadMesh(buildCapsuleVertices(segments = 20, rings = 6))
        smoothSphere = uploadMesh(buildSmoothSphereVertices(subdivisions = 3))
        hornSpike = uploadMesh(buildCurvedHornVertices(segments = 14, stacks = 6))
        octagonalPlate = uploadMesh(buildRoundedPlateVertices(slices = 14, stacks = 6))
        initialized = true
    }

    fun release() {
        if (!initialized) return
        listOf(
            cube, cylinder, octaSphere, groundPlane, skyDome,
            jerseyBarrier, sandbag, rubbleMound,
            humanHead, humanTorso, tacticalVest, openCombatHelmet, hairCap, anatomicalLimb, combatBoot,
            beveledArmor, taperedChest, pauldron, helmetDome, capsule, smoothSphere, hornSpike, octagonalPlate
        ).forEach { it.release() }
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
        return GlMesh(vbo, data.size / 8)
    }

    private fun pushVert(out: MutableList<Float>, p: Vec3, n: Vec3, u: Float, v: Float) {
        out.add(p.x); out.add(p.y); out.add(p.z)
        out.add(n.x); out.add(n.y); out.add(n.z)
        out.add(u); out.add(v)
    }

    private fun pushFlatTriUv(
        out: MutableList<Float>,
        a: Vec3, ua: Float, va: Float,
        b: Vec3, ub: Float, vb: Float,
        c: Vec3, uc: Float, vc: Float
    ) {
        val ab = b - a
        val ac = c - a
        val n = Vec3(
            ab.y * ac.z - ab.z * ac.y,
            ab.z * ac.x - ab.x * ac.z,
            ab.x * ac.y - ab.y * ac.x
        ).normalized()
        pushVert(out, a, n, ua, va)
        pushVert(out, b, n, ub, vb)
        pushVert(out, c, n, uc, vc)
    }

    private fun pushFlatQuadUv(
        out: MutableList<Float>,
        p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3,
        uMax: Float = 1f, vMax: Float = 1f
    ) {
        pushFlatTriUv(out, p0, 0f, vMax, p1, uMax, vMax, p2, uMax, 0f)
        pushFlatTriUv(out, p0, 0f, vMax, p2, uMax, 0f, p3, 0f, 0f)
    }

    private fun buildGroundPlane(): FloatArray = floatArrayOf(
        -0.5f, 0f, -0.5f, 0f, 1f, 0f, 0f, 0f,
        -0.5f, 0f, 0.5f, 0f, 1f, 0f, 0f, 1f,
        0.5f, 0f, 0.5f, 0f, 1f, 0f, 1f, 1f,
        -0.5f, 0f, -0.5f, 0f, 1f, 0f, 0f, 0f,
        0.5f, 0f, 0.5f, 0f, 1f, 0f, 1f, 1f,
        0.5f, 0f, -0.5f, 0f, 1f, 0f, 1f, 0f
    )

    private fun buildCubeVertices(): FloatArray {
        val out = ArrayList<Float>(36 * 8)
        val h = 0.5f
        pushFlatQuadUv(out, Vec3(-h, -h, h), Vec3(h, -h, h), Vec3(h, h, h), Vec3(-h, h, h))
        pushFlatQuadUv(out, Vec3(h, -h, -h), Vec3(-h, -h, -h), Vec3(-h, h, -h), Vec3(h, h, -h))
        pushFlatQuadUv(out, Vec3(-h, -h, -h), Vec3(-h, -h, h), Vec3(-h, h, h), Vec3(-h, h, -h))
        pushFlatQuadUv(out, Vec3(h, -h, h), Vec3(h, -h, -h), Vec3(h, h, -h), Vec3(h, h, h))
        pushFlatQuadUv(out, Vec3(-h, h, h), Vec3(h, h, h), Vec3(h, h, -h), Vec3(-h, h, -h))
        pushFlatQuadUv(out, Vec3(-h, -h, -h), Vec3(h, -h, -h), Vec3(h, -h, h), Vec3(-h, -h, h))
        return out.toFloatArray()
    }

    /**
     * Inward-facing 360-degree equirectangular skybox sphere enclosing the entire map.
     * Maps the panoramic ruined city storm skyline cleanly around the horizon.
     */
    private fun buildSkyDomeVertices(slices: Int, stacks: Int): FloatArray {
        val out = ArrayList<Float>()
        for (s in 0 until stacks) {
            val v0 = s.toFloat() / stacks
            val v1 = (s + 1).toFloat() / stacks
            // From slightly below horizon (-0.15) up to zenith (+0.50*PI)
            val lat0 = -0.18f * PI.toFloat() + v0 * (0.68f * PI.toFloat())
            val lat1 = -0.18f * PI.toFloat() + v1 * (0.68f * PI.toFloat())
            val cl0 = cos(lat0); val sl0 = sin(lat0)
            val cl1 = cos(lat1); val sl1 = sin(lat1)

            // Map panorama so skyline sits right at the horizon (vTex ~ 0.62) and clouds fill sky (vTex ~ 0.05..0.55)
            val tv0 = (0.92f - v0 * 0.90f).coerceIn(0.01f, 0.99f)
            val tv1 = (0.92f - v1 * 0.90f).coerceIn(0.01f, 0.99f)

            for (k in 0 until slices) {
                val u0 = k.toFloat() / slices
                val u1 = (k + 1).toFloat() / slices
                val lon0 = (2.0 * PI * u0).toFloat()
                val lon1 = (2.0 * PI * u1).toFloat()

                val p00 = Vec3(cl0 * cos(lon0), sl0, cl0 * sin(lon0))
                val p10 = Vec3(cl0 * cos(lon1), sl0, cl0 * sin(lon1))
                val p11 = Vec3(cl1 * cos(lon1), sl1, cl1 * sin(lon1))
                val p01 = Vec3(cl1 * cos(lon0), sl1, cl1 * sin(lon0))

                // Inward winding so front faces are visible from inside the dome
                pushVert(out, p00, p00 * -1f, u0, tv0)
                pushVert(out, p11, p11 * -1f, u1, tv1)
                pushVert(out, p10, p10 * -1f, u1, tv0)

                pushVert(out, p00, p00 * -1f, u0, tv0)
                pushVert(out, p01, p01 * -1f, u0, tv1)
                pushVert(out, p11, p11 * -1f, u1, tv1)
            }
        }
        return out.toFloatArray()
    }

    /**
     * Authentic sloped military Concrete Jersey Roadblock Barrier (unit bounds -0.5..+0.5).
     * Wide sloped concrete base foot, angled vehicle deflector slope, narrow top crest.
     */
    private fun buildJerseyBarrierVertices(): FloatArray {
        val out = ArrayList<Float>()
        // Cross-section in YZ plane extruded along X (-0.5..+0.5)
        val profile = listOf(
            -0.50f to -0.50f, // 0: Front bottom foot
            -0.50f to -0.34f, // 1: Front vertical curb toe
            -0.28f to -0.14f, // 2: Front lower steep slope
            -0.19f to 0.44f,  // 3: Front upper sloped face
            -0.14f to 0.50f,  // 4: Front top bevel
            0.14f to 0.50f,   // 5: Back top bevel
            0.19f to 0.44f,   // 6: Back upper sloped face
            0.28f to -0.14f,  // 7: Back lower steep slope
            0.50f to -0.34f,  // 8: Back vertical curb toe
            0.50f to -0.50f   // 9: Back bottom foot
        )
        val xL = -0.5f
        val xR = 0.5f
        for (i in 0 until profile.size) {
            val (z0, y0) = profile[i]
            val (z1, y1) = profile[(i + 1) % profile.size]
            pushFlatQuadUv(
                out,
                Vec3(xL, y0, z0), Vec3(xR, y0, z0),
                Vec3(xR, y1, z1), Vec3(xL, y1, z1)
            )
        }
        // End caps (-X and +X)
        val centerL = Vec3(xL, -0.08f, 0f)
        val centerR = Vec3(xR, -0.08f, 0f)
        for (i in 0 until profile.size) {
            val (z0, y0) = profile[i]
            val (z1, y1) = profile[(i + 1) % profile.size]
            pushFlatTriUv(
                out,
                centerL, 0.5f, 0.5f,
                Vec3(xL, y1, z1), z1 + 0.5f, 0.5f - y1,
                Vec3(xL, y0, z0), z0 + 0.5f, 0.5f - y0
            )
            pushFlatTriUv(
                out,
                centerR, 0.5f, 0.5f,
                Vec3(xR, y0, z0), z0 + 0.5f, 0.5f - y0,
                Vec3(xR, y1, z1), z1 + 0.5f, 0.5f - y1
            )
        }
        return out.toFloatArray()
    }

    /**
     * Plump pillowed burlap military sandbag mesh with cinched ends and soft curves.
     */
    private fun buildSandbagVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val lat = (v - 0.5f) * PI.toFloat()
            val lon = u * 2f * PI.toFloat()
            val cl = cos(lat); val sl = sin(lat)
            val cn = cos(lon); val sn = sin(lon)
            // Flatten bottom so it rests flush, pinch slightly at +/-X ends
            val x = cl * cn * 0.50f
            val pinch = 1.0f - (x * x) * 0.45f
            val y = (if (sl < 0f) sl * 0.36f else sl * 0.50f) * pinch
            val z = cl * sn * 0.48f * (1f + 0.08f * cos(x * 8f))
            Vec3(x, y, z)
        }
    }

    /**
     * Organic irregular crumbled rubble/debris mound for war-torn streets and wall bases.
     */
    private fun buildRubbleMoundVertices(slices: Int, rings: Int): FloatArray {
        return buildParametricSurface(slices, rings) { u, v ->
            val r = v * 0.52f
            val a = u * 2f * PI.toFloat()
            val lump = 1.0f + 0.18f * sin(a * 3f + v * 5f) + 0.11f * cos(a * 5f - v * 4f)
            val h = (1f - v * v).coerceAtLeast(0f) * 0.52f * lump
            Vec3(cos(a) * r * lump, h - 0.02f, sin(a) * r * lump)
        }
    }

    /**
     * High-Poly Sculpted Human Head (-Z is face forward, +Y is crown).
     * Features anatomically realistic cranium, tapered jawline, defined chin, brow ridge,
     * recessed eye sockets, protruding nasal bridge, and sculpted cheekbones.
     */
    private fun buildHumanHeadVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            // v = 0 (neck/chin base) to 1 (top of cranium)
            val lat = (v - 0.48f) * PI.toFloat() * 0.96f
            val lon = u * 2f * PI.toFloat()
            val cl = cos(lat); val sl = sin(lat)
            val cn = cos(lon); val sn = sin(lon)

            // Face points toward -Z (sn < 0)
            val front = (-sn).coerceAtLeast(0f)
            val centerFace = exp(-((cn * cn) / 0.12f)) * front

            // Taper lower jaw & chin organically
            val jawMask = ((-sl - 0.10f).coerceAtLeast(0f) / 0.90f)
            val rxBase = 0.41f * (1.0f - jawMask * 0.28f)
            val rzBase = 0.47f * (1.0f - jawMask * 0.14f)

            // Cranium fullness at back-top (+Z, +Y)
            val backCranium = sn.coerceAtLeast(0f) * (sl.coerceAtLeast(0f)) * 0.07f

            // Brow ridge (sl around +0.18..+0.34, front)
            val browRidge = exp(-((sl - 0.24f) * (sl - 0.24f)) / 0.016f) * front * 0.055f

            // Subtle eye sockets (sl around +0.06, |cn| around 0.34)
            val eyeLeft = exp(-(((cn + 0.34f) * (cn + 0.34f)) / 0.028f + ((sl - 0.06f) * (sl - 0.06f)) / 0.016f)) * front
            val eyeRight = exp(-(((cn - 0.34f) * (cn - 0.34f)) / 0.028f + ((sl - 0.06f) * (sl - 0.06f)) / 0.016f)) * front
            val eyeSocket = -(eyeLeft + eyeRight) * 0.052f

            // Sculpted nose bridge & tip (center face, sl around -0.10..+0.12)
            val nose = exp(-((sl + 0.03f) * (sl + 0.03f)) / 0.018f) * exp(-(cn * cn) / 0.022f) * front * 0.088f

            // Cheekbones (slightly below eyes, outer face)
            val cheekL = exp(-(((cn + 0.56f) * (cn + 0.56f)) / 0.05f + ((sl + 0.08f) * (sl + 0.08f)) / 0.03f)) * front
            val cheekR = exp(-(((cn - 0.56f) * (cn - 0.56f)) / 0.05f + ((sl + 0.08f) * (sl + 0.08f)) / 0.03f)) * front
            val cheeks = (cheekL + cheekR) * 0.036f

            // Defined chin forward protrusion
            val chin = exp(-((sl + 0.62f) * (sl + 0.62f)) / 0.045f) * centerFace * 0.065f

            val x = cl * cn * rxBase + cheeks * (if (cn >= 0f) 0.5f else -0.5f)
            val y = sl * 0.52f
            val z = cl * sn * rzBase - (browRidge + eyeSocket + nose + chin) + backCranium
            Vec3(x, y, z)
        }
    }

    /**
     * Sculpted Athletic Human Male Torso (trapezius, broad chest/pectorals,
     * latissimus V-taper, natural lumbar spine curve, waist taper).
     */
    private fun buildHumanTorsoVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val y = (v - 0.5f) // -0.5 waist to +0.5 shoulders
            val lon = u * 2f * PI.toFloat()
            val cn = cos(lon); val sn = sin(lon)
            val front = (-sn).coerceAtLeast(0f)
            val back = sn.coerceAtLeast(0f)

            // Smooth anatomical V-taper width (waist narrow -> ribcage -> broad athletic shoulders)
            val cap = sin(v * PI.toFloat()).coerceAtLeast(0.08f)
            val widthCurve = (0.34f + 0.21f * smoothstep(0.12f, 0.80f, v) - 0.08f * smoothstep(0.86f, 1.0f, v)) * (0.45f + 0.55f * cap)
            val depthCurve = (0.26f + 0.10f * smoothstep(0.25f, 0.72f, v) - 0.08f * smoothstep(0.85f, 1.0f, v)) * (0.45f + 0.55f * cap)

            // Pectoral chest swell in front (-Z)
            val pec = exp(-((v - 0.68f) * (v - 0.68f)) / 0.025f) * front * (0.65f + 0.35f * cos(cn * 3.14f)) * 0.065f
            // Back shoulder blade fullness (+Z)
            val lats = exp(-((v - 0.72f) * (v - 0.72f)) / 0.04f) * back * 0.045f
            // Subtle natural lumbar S-curve along Z
            val spineCurve = sin((v - 0.35f) * 3.14f) * 0.03f

            val x = cn * widthCurve
            val z = sn * depthCurve - pec + lats + spineCurve
            Vec3(x, y, z)
        }
    }

    /**
     * Contoured Body-Hugging Military Plate Carrier / Kevlar Ballistic Vest.
     * Curves organically around the human ribcage with beveled chest/back armor plate contour.
     */
    private fun buildTacticalVestVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val y = (v - 0.5f)
            val lon = u * 2f * PI.toFloat()
            val cn = cos(lon); val sn = sin(lon)
            val cap = sin(v * PI.toFloat()).coerceAtLeast(0.14f)
            val taper = 0.44f + 0.11f * smoothstep(0.10f, 0.82f, v)
            val depth = 0.36f + 0.07f * smoothstep(0.18f, 0.75f, v)

            // Flat-ish ballistic plate insert contour front & back
            val plateBulge = exp(-(cn * cn) / 0.30f) * (0.04f * sin(v * PI.toFloat()))
            val x = cn * taper * (0.55f + 0.45f * cap)
            val z = sn * depth * (0.55f + 0.45f * cap) + (if (sn < 0f) -plateBulge else plateBulge)
            Vec3(x, y, z)
        }
    }

    /**
     * Modern Special-Forces Open-Face FAST / Ops-Core Tactical Combat Helmet Shell.
     * Covers crown, temples, and rear skull while leaving the entire human face exposed & readable!
     */
    private fun buildOpenCombatHelmetVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            // Shell wraps from lower rear/sides up over the crown
            val lon = u * 2f * PI.toFloat()
            val cn = cos(lon); val sn = sin(lon)
            // Front (-Z, sn < 0) has a high forehead cutout above eyes; back (+Z, sn > 0) drops down to protect nape
            val frontFactor = (-sn).coerceAtLeast(0f)
            val earCut = exp(-((absVal(cn) - 0.92f) * (absVal(cn) - 0.92f)) / 0.05f) * 0.16f
            val minLat = (-0.28f + frontFactor * 0.44f + earCut) * (PI.toFloat() * 0.5f)
            val maxLat = 0.495f * PI.toFloat()
            val lat = minLat + v * (maxLat - minLat)

            val cl = cos(lat); val sl = sin(lat)
            // Slight brow lip visor flare in front
            val browFlare = if (v < 0.18f) frontFactor * 0.045f else 0f
            val x = cl * cn * 0.47f
            val y = sl * 0.51f
            val z = cl * sn * 0.53f - browFlare
            Vec3(x, y, z)
        }
    }

    /**
     * Rugged Cropped Military Hair Cap (sits cleanly on top & back of human head).
     */
    private fun buildHairCapVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val lon = u * 2f * PI.toFloat()
            val cn = cos(lon); val sn = sin(lon)
            val frontFactor = (-sn).coerceAtLeast(0f)
            val minLat = (-0.18f + frontFactor * 0.44f) * (PI.toFloat() * 0.5f)
            val maxLat = 0.495f * PI.toFloat()
            val lat = minLat + v * (maxLat - minLat)
            val cl = cos(lat); val sl = sin(lat)
            val wave = 1.0f + 0.025f * sin(lon * 9f + v * 6f)
            Vec3(cl * cn * 0.435f * wave, sl * 0.535f * wave, cl * sn * 0.495f * wave)
        }
    }

    /**
     * Organically Tapered Muscular Human Limb (upper bicep/quad swell tapering smoothly to joint).
     * Completely replaces boxy/stiff cylinder limbs!
     */
    private fun buildAnatomicalLimbVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val y = v - 0.5f
            val lon = u * 2f * PI.toFloat()
            val cn = cos(lon); val sn = sin(lon)
            val endCap = sin(v * PI.toFloat()).coerceAtLeast(0.06f)
            // Muscle belly peak at v ~ 0.62, smoothly tapering down toward wrist/ankle (v ~ 0.15)
            val muscle = 0.34f + 0.16f * exp(-((v - 0.64f) * (v - 0.64f)) / 0.11f) - 0.06f * (1f - v)
            val rX = muscle * (0.35f + 0.65f * sqrt(endCap))
            val rZ = muscle * 1.08f * (0.35f + 0.65f * sqrt(endCap))
            Vec3(cn * rX, y, sn * rZ)
        }
    }

    /**
     * Sculpted Rounded Tactical Combat Boot (ankle shaft -> instep -> rounded toe box).
     */
    private fun buildCombatBootVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val lat = (v - 0.5f) * PI.toFloat()
            val lon = u * 2f * PI.toFloat()
            val cl = cos(lat); val sl = sin(lat)
            val cn = cos(lon); val sn = sin(lon)
            val front = (-sn).coerceAtLeast(0f)
            // Elongate forward toward toe (-Z) and flatten sole (-Y)
            val x = cl * cn * (0.44f - front * 0.06f)
            val y = if (sl < 0f) sl * 0.38f else sl * (0.50f - front * 0.18f)
            val z = cl * sn * (0.52f + front * 0.14f)
            Vec3(x, y, z)
        }
    }

    /**
     * Smooth Rounded Tactical Plate / Pouch / Gear Housing (superellipsoid — NO harsh cube corners!).
     */
    private fun buildRoundedPlateVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val lat = (v - 0.5f) * PI.toFloat()
            val lon = u * 2f * PI.toFloat()
            val cl = cos(lat); val sl = sin(lat)
            val cn = cos(lon); val sn = sin(lon)
            fun signedPow(x: Float, p: Float): Float {
                val a = absVal(x)
                val r = Math.pow(a.toDouble(), p.toDouble()).toFloat()
                return if (x < 0f) -r else r
            }
            // Superellipsoid exponent 0.55 produces sleek milled rounded contours with smooth normals
            val x = signedPow(cl * cn, 0.58f) * 0.50f
            val y = signedPow(sl, 0.58f) * 0.50f
            val z = signedPow(cl * sn, 0.58f) * 0.50f
            Vec3(x, y, z)
        }
    }

    /**
     * Smooth Sculpted Organic Creature Thorax / Ribcage (high-poly curved anatomy).
     */
    private fun buildSmoothOrganicThoraxVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val y = v - 0.5f
            val lon = u * 2f * PI.toFloat()
            val cn = cos(lon); val sn = sin(lon)
            val cap = sin(v * PI.toFloat()).coerceAtLeast(0.08f)
            val rib = 1.0f + 0.055f * sin(v * 24f) * (1f - absVal(sn) * 0.5f)
            val rx = (0.34f + 0.22f * smoothstep(0.10f, 0.78f, v)) * (0.42f + 0.58f * cap) * rib
            val rz = (0.32f + 0.14f * smoothstep(0.20f, 0.72f, v)) * (0.42f + 0.58f * cap) * rib
            val hunch = sn.coerceAtLeast(0f) * smoothstep(0.45f, 0.90f, v) * 0.10f
            Vec3(cn * rx, y, sn * rz + hunch)
        }
    }

    /**
     * Organic Alien Predator Skull / Snouted Head (curved brow, protruding jaw/snout, smooth normals).
     */
    private fun buildCreatureSkullVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val lat = (v - 0.5f) * PI.toFloat() * 0.95f
            val lon = u * 2f * PI.toFloat()
            val cl = cos(lat); val sl = sin(lat)
            val cn = cos(lon); val sn = sin(lon)
            val front = (-sn).coerceAtLeast(0f)
            val snout = front * exp(-((sl + 0.15f) * (sl + 0.15f)) / 0.12f) * 0.18f
            val crest = exp(-(cn * cn) / 0.08f) * (sl.coerceAtLeast(0f)) * 0.09f
            val rx = 0.44f * (1f - front * 0.18f)
            val ry = 0.48f + crest
            val rz = 0.50f + snout
            Vec3(cl * cn * rx, sl * ry, cl * sn * rz)
        }
    }

    /**
     * Smooth Curved Shoulder Cap / Carapace Dome.
     */
    private fun buildPauldronDomeVertices(slices: Int, stacks: Int): FloatArray {
        return buildParametricSurface(slices, stacks) { u, v ->
            val minLat = -0.35f * (PI.toFloat() * 0.5f)
            val maxLat = 0.49f * PI.toFloat()
            val lat = minLat + v * (maxLat - minLat)
            val lon = u * 2f * PI.toFloat()
            val cl = cos(lat); val sl = sin(lat)
            val cn = cos(lon); val sn = sin(lon)
            val flare = if (sl < 0f) 1.0f - sl * 0.16f else 1.0f
            Vec3(cl * cn * 0.50f * flare, sl * 0.46f, cl * sn * 0.52f * flare)
        }
    }

    /**
     * Smooth High-Poly Capsule (20 segments x 6 rings).
     */
    private fun buildCapsuleVertices(segments: Int, rings: Int): FloatArray {
        return buildParametricSurface(segments, rings * 2) { u, v ->
            val lon = u * 2f * PI.toFloat()
            val cn = cos(lon); val sn = sin(lon)
            val halfShaft = 0.24f
            val rCap = 0.26f
            val (y, rad) = when {
                v < 0.35f -> {
                    val t = v / 0.35f
                    val a = -PI.toFloat() * 0.5f + t * (PI.toFloat() * 0.5f)
                    (-halfShaft + sin(a) * rCap) to (cos(a) * 0.48f)
                }
                v > 0.65f -> {
                    val t = (v - 0.65f) / 0.35f
                    val a = t * (PI.toFloat() * 0.5f)
                    (halfShaft + sin(a) * rCap) to (cos(a) * 0.48f)
                }
                else -> {
                    val t = (v - 0.35f) / 0.30f
                    (-halfShaft + t * (halfShaft * 2f)) to 0.48f
                }
            }
            Vec3(cn * rad, y, sn * rad)
        }
    }

    /**
     * Smooth Organic Curved Horn / Talon / Bone Spike.
     */
    private fun buildCurvedHornVertices(segments: Int, stacks: Int): FloatArray {
        return buildParametricSurface(segments, stacks) { u, v ->
            val lon = u * 2f * PI.toFloat()
            val r = (1f - v).coerceAtLeast(0.01f) * 0.48f
            val y = v - 0.5f
            val curveZ = -v * v * 0.22f
            Vec3(cos(lon) * r, y, sin(lon) * r + curveZ)
        }
    }

    private fun buildCylinderVertices(segments: Int): FloatArray {
        val out = ArrayList<Float>(segments * 18 * 8)
        val r = 0.5f
        val h = 0.5f
        for (i in 0 until segments) {
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments
            val a0 = (2.0 * PI * u0)
            val a1 = (2.0 * PI * u1)
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val x0 = c0 * r; val z0 = s0 * r
            val x1 = c1 * r; val z1 = s1 * r

            val n0 = Vec3(c0, 0f, s0)
            val n1 = Vec3(c1, 0f, s1)
            pushVert(out, Vec3(x0, -h, z0), n0, u0, 1f)
            pushVert(out, Vec3(x1, -h, z1), n1, u1, 1f)
            pushVert(out, Vec3(x1, h, z1), n1, u1, 0f)
            pushVert(out, Vec3(x0, -h, z0), n0, u0, 1f)
            pushVert(out, Vec3(x1, h, z1), n1, u1, 0f)
            pushVert(out, Vec3(x0, h, z0), n0, u0, 0f)

            val nUp = Vec3(0f, 1f, 0f)
            pushVert(out, Vec3(0f, h, 0f), nUp, 0.5f, 0.5f)
            pushVert(out, Vec3(x0, h, z0), nUp, c0 * 0.5f + 0.5f, s0 * 0.5f + 0.5f)
            pushVert(out, Vec3(x1, h, z1), nUp, c1 * 0.5f + 0.5f, s1 * 0.5f + 0.5f)

            val nDown = Vec3(0f, -1f, 0f)
            pushVert(out, Vec3(0f, -h, 0f), nDown, 0.5f, 0.5f)
            pushVert(out, Vec3(x1, -h, z1), nDown, c1 * 0.5f + 0.5f, s1 * 0.5f + 0.5f)
            pushVert(out, Vec3(x0, -h, z0), nDown, c0 * 0.5f + 0.5f, s0 * 0.5f + 0.5f)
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
        fun sphereUv(n: Vec3): Pair<Float, Float> {
            val u = (atan2(n.z.toDouble(), n.x.toDouble()) / (2.0 * PI) + 0.5).toFloat()
            val v = (0.5 - Math.asin(n.y.coerceIn(-1f, 1f).toDouble()) / PI).toFloat()
            return u to v
        }
        fun subdivide(a: Vec3, b: Vec3, c: Vec3, depth: Int) {
            if (depth == 0) {
                val na = a.normalized(); val (ua, va) = sphereUv(na)
                val nb = b.normalized(); val (ub, vb) = sphereUv(nb)
                val nc = c.normalized(); val (uc, vc) = sphereUv(nc)
                pushVert(out, a, na, ua, va)
                pushVert(out, b, nb, ub, vb)
                pushVert(out, c, nc, uc, vc)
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

    /**
     * Generic smooth parametric surface builder with finite-difference smooth vertex normals
     * and clean spherical/cylindrical UV coordinates — guarantees zero blocky flat-shading!
     */
    private fun buildParametricSurface(
        slices: Int,
        stacks: Int,
        eval: (u: Float, v: Float) -> Vec3
    ): FloatArray {
        val pts = Array(stacks + 1) { s ->
            val v = s.toFloat() / stacks
            Array(slices + 1) { k ->
                val u = k.toFloat() / slices
                eval(u, v)
            }
        }
        val norms = Array(stacks + 1) { s ->
            Array(slices + 1) { k ->
                val sPrev = (s - 1).coerceAtLeast(0)
                val sNext = (s + 1).coerceAtMost(stacks)
                val kPrev = if (k == 0) slices - 1 else k - 1
                val kNext = if (k == slices) 1 else k + 1

                val du = pts[s][kNext] - pts[s][kPrev]
                val dv = pts[sNext][k] - pts[sPrev][k]
                // Cross dv x du gives outward-facing normals for counter-clockwise lon + upward v
                val c = Vec3(
                    dv.y * du.z - dv.z * du.y,
                    dv.z * du.x - dv.x * du.z,
                    dv.x * du.y - dv.y * du.x
                )
                if (c.lengthSq() > 1e-8f) c.normalized() else pts[s][k].normalized()
            }
        }

        val out = ArrayList<Float>(slices * stacks * 6 * 8)
        for (s in 0 until stacks) {
            val v0 = s.toFloat() / stacks
            val v1 = (s + 1).toFloat() / stacks
            for (k in 0 until slices) {
                val u0 = k.toFloat() / slices
                val u1 = (k + 1).toFloat() / slices

                val p00 = pts[s][k]; val n00 = norms[s][k]
                val p10 = pts[s][k + 1]; val n10 = norms[s][k + 1]
                val p11 = pts[s + 1][k + 1]; val n11 = norms[s + 1][k + 1]
                val p01 = pts[s + 1][k]; val n01 = norms[s + 1][k]

                // Verify outward winding via triangle normal dot average smooth normal
                val e1 = p10 - p00
                val e2 = p11 - p00
                val faceN = Vec3(
                    e1.y * e2.z - e1.z * e2.y,
                    e1.z * e2.x - e1.x * e2.z,
                    e1.x * e2.y - e1.y * e2.x
                )
                val avgN = (n00 + n10 + n11 + n01)
                if (faceN.dot(avgN) >= 0f) {
                    pushVert(out, p00, n00, u0, 1f - v0)
                    pushVert(out, p10, n10, u1, 1f - v0)
                    pushVert(out, p11, n11, u1, 1f - v1)

                    pushVert(out, p00, n00, u0, 1f - v0)
                    pushVert(out, p11, n11, u1, 1f - v1)
                    pushVert(out, p01, n01, u0, 1f - v1)
                } else {
                    pushVert(out, p00, n00, u0, 1f - v0)
                    pushVert(out, p11, n11, u1, 1f - v1)
                    pushVert(out, p10, n10, u1, 1f - v0)

                    pushVert(out, p00, n00, u0, 1f - v0)
                    pushVert(out, p01, n01, u0, 1f - v1)
                    pushVert(out, p11, n11, u1, 1f - v1)
                }
            }
        }
        return out.toFloatArray()
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun absVal(x: Float): Float = if (x < 0f) -x else x
}
