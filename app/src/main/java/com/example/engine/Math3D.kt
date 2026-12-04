package com.example.engine

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun lengthSq(): Float = x * x + y * y + z * z
    fun xzLength(): Float = sqrt(x * x + z * z)
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 0.0001f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, -1f)
    }
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
}

enum class CoverHeight {
    NONE,
    LOW,  // Waist-high barrier (~1.15m): pop-up over top to shoot
    HIGH  // Full wall/pillar (>2.0m): side-lean at corner to shoot
}

enum class BlockStyle {
    WALL,
    LOW_COVER,
    HIGH_COVER,
    PILLAR,
    RIFT_LAVA,
    EXPLOSIVE_BARREL,
    SUPPLY_CRATE,
    TERMINAL,
    AMMO_CACHE,
    MEDKIT_STATION,
    EXTRACTION_BEACON
}

data class WorldBlock(
    val id: String,
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val halfX: Float,
    val halfY: Float,
    val halfZ: Float,
    val style: BlockStyle,
    val coverHeight: CoverHeight = CoverHeight.NONE,
    val colorRgb: FloatArray = floatArrayOf(0.3f, 0.32f, 0.35f),
    val emissive: Float = 0f,
    val solid: Boolean = true,
    val destructible: Boolean = false,
    var hp: Float = 100f,
    var destroyed: Boolean = false,
    var interacted: Boolean = false
) {
    val minX get() = cx - halfX
    val maxX get() = cx + halfX
    val minY get() = cy - halfY
    val maxY get() = cy + halfY
    val minZ get() = cz - halfZ
    val maxZ get() = cz + halfZ
}

data class CoverCandidate(
    val block: WorldBlock,
    val snapX: Float,
    val snapZ: Float,
    val normalX: Float,
    val normalZ: Float,
    val tangentX: Float,
    val tangentZ: Float,
    val minSlide: Float,
    val maxSlide: Float,
    val distSq: Float
)

enum class HitRegion(val multiplier: Float, val labelPt: String) {
    HEAD(2.2f, "CRÍTICO"),
    TORSO(1.0f, ""),
    LIMB(0.75f, ""),
    WEAK_POINT(2.5f, "NÚCLEO!")
}

object Math3D {

    fun clamp(v: Float, minVal: Float, maxVal: Float): Float = max(minVal, min(maxVal, v))

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * clamp(t, 0f, 1f)

    fun lerpAngleDeg(from: Float, to: Float, t: Float): Float {
        var diff = (to - from) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return from + diff * clamp(t, 0f, 1f)
    }

    fun forwardFromYawPitch(yawDeg: Float, pitchDeg: Float): Vec3 {
        val yawRad = Math.toRadians(yawDeg.toDouble())
        val pitchRad = Math.toRadians(pitchDeg.toDouble())
        val cosP = cos(pitchRad).toFloat()
        return Vec3(
            x = (sin(yawRad) * cosP).toFloat(),
            y = sin(pitchRad).toFloat(),
            z = (-cos(yawRad) * cosP).toFloat()
        ).normalized()
    }

    fun yawDegFromDir(dx: Float, dz: Float): Float {
        return Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
    }

    /**
     * Resolves horizontal circle vs AABB collisions against all active solid blocks.
     */
    fun resolveCircleCollisions(
        posX: Float,
        posZ: Float,
        radius: Float,
        blocks: List<WorldBlock>
    ): Pair<Float, Float> {
        var x = posX
        var z = posZ
        for (i in blocks.indices) {
            val b = blocks[i]
            if (!b.solid || b.destroyed) continue
            val closestX = clamp(x, b.minX, b.maxX)
            val closestZ = clamp(z, b.minZ, b.maxZ)
            val dx = x - closestX
            val dz = z - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq < radius * radius) {
                if (distSq > 0.00001f) {
                    val dist = sqrt(distSq)
                    val push = radius - dist
                    x += (dx / dist) * push
                    z += (dz / dist) * push
                } else {
                    val overlapX = (b.halfX + radius) - abs(x - b.cx)
                    val overlapZ = (b.halfZ + radius) - abs(z - b.cz)
                    if (overlapX < overlapZ) {
                        x += if (x >= b.cx) overlapX else -overlapX
                    } else {
                        z += if (z >= b.cz) overlapZ else -overlapZ
                    }
                }
            }
        }
        return x to z
    }

    /**
     * Ray vs AABB intersection returning hit distance t >= 0, or null if missed.
     */
    fun rayIntersectBox(
        origin: Vec3,
        dir: Vec3,
        minX: Float,
        minY: Float,
        minZ: Float,
        maxX: Float,
        maxY: Float,
        maxZ: Float,
        maxDist: Float
    ): Float? {
        var tMin = 0.0f
        var tMax = maxDist

        fun slab(o: Float, d: Float, mn: Float, mx: Float): Boolean {
            if (abs(d) < 1e-6f) {
                return o >= mn && o <= mx
            }
            var t1 = (mn - o) / d
            var t2 = (mx - o) / d
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
            }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            return tMin <= tMax
        }

        if (!slab(origin.x, dir.x, minX, maxX)) return null
        if (!slab(origin.y, dir.y, minY, maxY)) return null
        if (!slab(origin.z, dir.z, minZ, maxZ)) return null
        return if (tMin >= 0f && tMin <= maxDist) tMin else null
    }

    /**
     * Raycast against solid world geometry. Returns closest hit distance & block.
     */
    fun raycastWorld(
        origin: Vec3,
        dir: Vec3,
        maxDist: Float,
        blocks: List<WorldBlock>,
        ignoreLowCover: Boolean = false
    ): Pair<Float, WorldBlock>? {
        var bestT = maxDist
        var bestBlock: WorldBlock? = null
        for (i in blocks.indices) {
            val b = blocks[i]
            if (!b.solid || b.destroyed) continue
            if (ignoreLowCover && b.coverHeight == CoverHeight.LOW) continue
            val t = rayIntersectBox(origin, dir, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, bestT)
            if (t != null && t < bestT) {
                bestT = t
                bestBlock = b
            }
        }
        return if (bestBlock != null) bestT to bestBlock else null
    }

    fun hasLineOfSight(from: Vec3, to: Vec3, blocks: List<WorldBlock>): Boolean {
        val diff = to - from
        val dist = diff.length()
        if (dist < 0.1f) return true
        val dir = diff * (1f / dist)
        val hit = raycastWorld(from, dir, dist - 0.15f, blocks)
        return hit == null
    }

    /**
     * Evaluates a ray against an enemy's regional hitboxes (Head/WeakPoint, Torso, Legs/Limbs).
     */
    fun raycastEnemyHitbox(
        origin: Vec3,
        dir: Vec3,
        enemyX: Float,
        enemyY: Float,
        enemyZ: Float,
        radius: Float,
        height: Float,
        isBoss: Boolean,
        maxDist: Float
    ): Pair<Float, HitRegion>? {
        var bestT = maxDist
        var bestRegion: HitRegion? = null

        // 1. Head or Boss glowing chest core weak point
        if (isBoss) {
            val coreY = enemyY + height * 0.62f
            val coreR = radius * 0.48f
            rayIntersectBox(
                origin, dir,
                enemyX - coreR, coreY - coreR, enemyZ - coreR,
                enemyX + coreR, coreY + coreR, enemyZ + coreR,
                bestT
            )?.let { t ->
                bestT = t
                bestRegion = HitRegion.WEAK_POINT
            }
        }

        val headMinY = enemyY + height * 0.74f
        val headR = radius * 0.52f
        rayIntersectBox(
            origin, dir,
            enemyX - headR, headMinY, enemyZ - headR,
            enemyX + headR, enemyY + height * 1.04f, enemyZ + headR,
            bestT
        )?.let { t ->
            bestT = t
            bestRegion = HitRegion.HEAD
        }

        // 2. Torso
        rayIntersectBox(
            origin, dir,
            enemyX - radius * 0.85f, enemyY + height * 0.34f, enemyZ - radius * 0.85f,
            enemyX + radius * 0.85f, headMinY, enemyZ + radius * 0.85f,
            bestT
        )?.let { t ->
            if (t < bestT) {
                bestT = t
                bestRegion = HitRegion.TORSO
            }
        }

        // 3. Lower limbs
        rayIntersectBox(
            origin, dir,
            enemyX - radius * 0.75f, enemyY, enemyZ - radius * 0.75f,
            enemyX + radius * 0.75f, enemyY + height * 0.36f, enemyZ + radius * 0.75f,
            bestT
        )?.let { t ->
            if (t < bestT) {
                bestT = t
                bestRegion = HitRegion.LIMB
            }
        }

        return bestRegion?.let { bestT to it }
    }

    /**
     * Scans nearby cover blocks to find the best snap face for the tactical Cover System.
     */
    fun findNearestCoverCandidate(
        posX: Float,
        posZ: Float,
        maxSearchDist: Float,
        blocks: List<WorldBlock>,
        excludeBlockId: String? = null
    ): CoverCandidate? {
        var best: CoverCandidate? = null
        val maxDistSq = maxSearchDist * maxSearchDist
        val standOffset = 0.62f

        for (i in blocks.indices) {
            val b = blocks[i]
            if (!b.solid || b.destroyed || b.coverHeight == CoverHeight.NONE) continue
            if (b.id == excludeBlockId) continue

            // Evaluate the 4 cardinal faces of the block
            val faces = arrayOf(
                // (normalX, normalZ, snapX, snapZ, tangentX, tangentZ, minSlide, maxSlide)
                floatArrayOf(0f, 1f, clamp(posX, b.minX + 0.3f, b.maxX - 0.3f), b.maxZ + standOffset, 1f, 0f, b.minX + 0.25f, b.maxX - 0.25f),
                floatArrayOf(0f, -1f, clamp(posX, b.minX + 0.3f, b.maxX - 0.3f), b.minZ - standOffset, 1f, 0f, b.minX + 0.25f, b.maxX - 0.25f),
                floatArrayOf(1f, 0f, b.maxX + standOffset, clamp(posZ, b.minZ + 0.3f, b.maxZ - 0.3f), 0f, 1f, b.minZ + 0.25f, b.maxZ - 0.25f),
                floatArrayOf(-1f, 0f, b.minX - standOffset, clamp(posZ, b.minZ + 0.3f, b.maxZ - 0.3f), 0f, 1f, b.minZ + 0.25f, b.maxZ - 0.25f)
            )

            for (f in faces) {
                val sx = f[2]
                val sz = f[3]
                val dx = posX - sx
                val dz = posZ - sz
                val dSq = dx * dx + dz * dz
                if (dSq <= maxDistSq && (best == null || dSq < best.distSq)) {
                    best = CoverCandidate(
                        block = b,
                        snapX = sx,
                        snapZ = sz,
                        normalX = f[0],
                        normalZ = f[1],
                        tangentX = f[4],
                        tangentZ = f[5],
                        minSlide = f[6],
                        maxSlide = f[7],
                        distSq = dSq
                    )
                }
            }
        }
        return best
    }
}
