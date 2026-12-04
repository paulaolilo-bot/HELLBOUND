package com.example.engine

import android.opengl.GLES30
import com.example.data.ChapterBiomePalette
import com.example.data.WeatherType
import kotlin.math.abs
import kotlin.math.sin

/**
 * Renders detailed AAA-style architectural maps with 4K world-space triplanar textures,
 * a 360-degree panoramic ruined-city skybox dome, sidewalks, road markings, multi-story
 * ruined building facades with windows/cornices/rubble, sloped concrete Jersey barriers
 * crowned with sandbags, fluted pillars, streetlamps, and detailed military props.
 */
class WorldArchitectureRenderer(
    private val shader: ShaderProgram,
    private val meshes: MeshLibrary,
    private val textures: TextureManager
) {
    private val xf = MatrixTransformStack()

    fun drawSkyboxDome(
        vpMatrix: FloatArray,
        camEye: Vec3,
        biome: ChapterBiomePalette
    ) {
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        val tint = when (biome.weather) {
            WeatherType.ASH_EMBERS -> floatArrayOf(1.18f, 0.72f, 0.56f)
            WeatherType.STORM_RAIN -> floatArrayOf(0.76f, 0.88f, 1.15f)
            WeatherType.SPORES -> floatArrayOf(0.62f, 0.96f, 0.90f)
            WeatherType.RAIN -> floatArrayOf(0.95f, 0.98f, 1.06f)
        }

        xf.resetIdentity()
        xf.translate(camEye.x, camEye.y - 4f, camEye.z)
        xf.drawPart(
            shader = shader,
            vpMatrix = vpMatrix,
            mesh = meshes.skyDome,
            sx = 135f, sy = 95f, sz = 135f,
            r = tint[0], g = tint[1], b = tint[2], a = 1f,
            emissive = 1f, patternMode = 0,
            textures = textures,
            texSlot = TextureManager.TEX_SKYBOX,
            texMode = ShaderProgram.TEX_MODE_SKYBOX,
            uvScaleX = 1f, uvScaleY = 1f, texBlend = 1f
        )

        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
    }

    fun drawEnvironmentAndStreets(
        vpMatrix: FloatArray,
        level: LevelBlueprint,
        elapsedSec: Float,
        enableExtraProps: Boolean
    ) {
        val biome = level.chapter.biome
        val halfX = level.arenaHalfX
        val halfZ = level.arenaHalfZ

        // 1. Main 4K Wet Cracked Asphalt Roadway (World-Space Triplanar at 0.16 tiles/meter)
        xf.resetIdentity()
        xf.drawPart(
            shader = shader,
            vpMatrix = vpMatrix,
            mesh = meshes.groundPlane,
            sx = halfX * 2.25f, sy = 1f, sz = halfZ * 2.25f,
            r = (biome.floorRgb[0] * 1.45f + 0.35f).coerceIn(0.42f, 0.92f),
            g = (biome.floorRgb[1] * 1.45f + 0.35f).coerceIn(0.42f, 0.92f),
            b = (biome.floorRgb[2] * 1.45f + 0.35f).coerceIn(0.42f, 0.94f),
            a = 1f, emissive = 0f,
            patternMode = 1, metallic = 0.14f, roughness = 0.56f, aoStrength = 0.94f,
            clearcoat = biome.wetness * 0.68f,
            textures = textures,
            texSlot = TextureManager.TEX_ASPHALT,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD,
            uvScaleX = 0.16f, uvScaleY = 0.16f, texBlend = 0.92f
        )

        // 2. Raised Weathered Concrete Sidewalks / Curbs framing both edges of the combat boulevard
        val curbX = halfX - 3.0f
        for (side in listOf(-1f, 1f)) {
            xf.resetIdentity()
            xf.translate(side * curbX, 0.08f, 0f)
            xf.drawPart(
                shader, vpMatrix, meshes.cube, 5.2f, 0.16f, halfZ * 1.96f,
                0.76f, 0.76f, 0.74f, 1f, 0f, 2, 0.08f, 0.76f,
                textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
                texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.24f, uvScaleY = 0.24f, texBlend = 0.90f
            )
            // Concrete curb lip chamfer edge
            xf.resetIdentity()
            xf.translate(side * (curbX - 2.65f), 0.09f, 0f)
            xf.drawPart(
                shader, vpMatrix, meshes.cube, 0.28f, 0.18f, halfZ * 1.96f,
                0.62f, 0.62f, 0.60f, 1f, 0f, 2, 0.12f, 0.68f,
                textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
                texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.35f, uvScaleY = 0.35f, texBlend = 0.88f
            )
        }

        // 3. Faded Tactical Boulevard Centerline Dashes & Crosswalk Strips
        var zMark = -halfZ + 4f
        while (zMark < halfZ - 4f) {
            xf.resetIdentity()
            xf.translate(0f, 0.015f, zMark)
            xf.drawPart(
                shader, vpMatrix, meshes.cube, 0.24f, 0.02f, 2.3f,
                0.72f, 0.60f, 0.22f, 0.72f, 0f, 1, 0.04f, 0.78f,
                textures = textures, texSlot = TextureManager.TEX_ASPHALT,
                texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.25f, uvScaleY = 0.25f, texBlend = 0.55f
            )
            zMark += 5.4f
        }

        if (!enableExtraProps) return

        // 4. Tactical Boulevard Streetlamps & Overhead Floodlight Poles
        val lampColor = when (biome.weather) {
            WeatherType.ASH_EMBERS -> floatArrayOf(1.0f, 0.56f, 0.20f)
            WeatherType.SPORES -> floatArrayOf(0.28f, 0.94f, 0.74f)
            else -> floatArrayOf(0.95f, 0.86f, 0.64f)
        }
        val lampPositionsZ = floatArrayOf(-halfZ * 0.55f, 0f, halfZ * 0.55f)
        for (lz in lampPositionsZ) {
            for (side in listOf(-1f, 1f)) {
                val lx = side * (halfX - 4.2f)
                // Steel lamppost column
                xf.resetIdentity()
                xf.translate(lx, 3.1f, lz)
                xf.drawPart(
                    shader, vpMatrix, meshes.cylinder, 0.16f, 6.2f, 0.16f,
                    0.30f, 0.32f, 0.34f, 1f, 0f, 4, 0.80f, 0.38f,
                    textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
                    texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1f, uvScaleY = 4f
                )
                // Concrete bollard base
                xf.resetIdentity()
                xf.translate(lx, 0.32f, lz)
                xf.drawPart(
                    shader, vpMatrix, meshes.cylinder, 0.42f, 0.64f, 0.42f,
                    0.64f, 0.64f, 0.62f, 1f, 0f, 2, 0.10f, 0.78f,
                    textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
                    texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.4f, uvScaleY = 0.4f
                )
                // Angled cantilever arm reaching over the street
                xf.resetIdentity()
                xf.translate(lx - side * 1.05f, 6.1f, lz)
                xf.rotateZ(side * 82f)
                xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.10f, 2.2f, 0.10f, 0.28f, 0.30f, 0.32f, 1f, 0f, 4, 0.82f, 0.36f, textures = textures)
                // Glowing floodlight fixture
                val flicker = if (lz == 0f && side < 0f) (0.72f + 0.28f * sin(elapsedSec * 14f)) else 1.0f
                xf.resetIdentity()
                xf.translate(lx - side * 2.05f, 6.02f, lz)
                xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.56f, 0.16f, 0.34f, 0.20f, 0.22f, 0.24f, 1f, 0f, 4, 0.78f, 0.38f, textures = textures)
                xf.translate(0f, -0.09f, 0f)
                xf.drawPart(
                    shader, vpMatrix, meshes.beveledArmor, 0.44f, 0.05f, 0.24f,
                    lampColor[0], lampColor[1], lampColor[2], 1f, 0.95f * flicker, 6, 0.2f, 0.12f,
                    textures = textures
                )
            }
        }

        // 5. Distant Ruined City Towers Beyond Perimeter Walls (Architectural Horizon Depth!)
        val skylineOffsets = arrayOf(
            floatArrayOf(-halfX - 11f, -halfZ - 8f, 9f, 22f, 9f),
            floatArrayOf(-halfX * 0.4f, -halfZ - 14f, 11f, 28f, 10f),
            floatArrayOf(halfX * 0.45f, -halfZ - 13f, 10f, 24f, 9f),
            floatArrayOf(halfX + 11f, -halfZ - 9f, 9f, 20f, 10f),
            floatArrayOf(-halfX - 13f, 2f, 10f, 19f, 12f),
            floatArrayOf(halfX + 13f, -4f, 10f, 23f, 12f),
            floatArrayOf(-halfX - 12f, halfZ + 10f, 10f, 18f, 10f),
            floatArrayOf(halfX + 12f, halfZ + 10f, 11f, 21f, 10f)
        )
        for (t in skylineOffsets) {
            xf.resetIdentity()
            xf.translate(t[0], t[3] * 0.5f, t[1])
            xf.drawPart(
                shader, vpMatrix, meshes.cube, t[2], t[3], t[4],
                0.44f, 0.46f, 0.50f, 1f, 0f, 2, 0.10f, 0.84f,
                textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
                texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.12f, uvScaleY = 0.12f, texBlend = 0.88f
            )
            // Rooftop communication mast + red aviation warning beacon
            xf.translate(0f, t[3] * 0.5f + 2.8f, 0f)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.22f, 5.6f, 0.22f, 0.22f, 0.24f, 0.26f, 1f, 0f, 4, 0.78f, 0.4f, textures = textures)
            xf.translate(0f, 2.9f, 0f)
            val blink = if (sin(elapsedSec * 3.2f + t[0]) > 0.25f) 1.0f else 0.2f
            xf.drawPart(shader, vpMatrix, meshes.smoothSphere, 0.42f, 0.42f, 0.42f, 1.0f, 0.22f, 0.12f, 1f, blink, 6, 0.2f, 0.1f, textures = textures)
        }
    }

    fun drawWorldBlocks(
        vpMatrix: FloatArray,
        level: LevelBlueprint,
        elapsedSec: Float,
        gameMode: GameMode
    ) {
        val biome = level.chapter.biome
        val pulse = 0.72f + 0.28f * sin(elapsedSec * 4.5f)

        for (blk in level.blocks) {
            if (blk.destroyed) continue
            when (blk.style) {
                BlockStyle.WALL -> drawFortifiedWall(vpMatrix, blk, biome)
                BlockStyle.HIGH_COVER -> drawRuinedBuildingBlock(vpMatrix, blk, biome)
                BlockStyle.LOW_COVER -> drawTacticalJerseyCover(vpMatrix, blk, biome)
                BlockStyle.PILLAR -> drawArchitecturalPillar(vpMatrix, blk, biome)
                BlockStyle.RIFT_LAVA -> drawVolcanicRift(vpMatrix, blk)
                BlockStyle.EXPLOSIVE_BARREL -> drawExplosiveBarrel(vpMatrix, blk)
                BlockStyle.SUPPLY_CRATE -> drawMilitaryCrate(vpMatrix, blk)
                BlockStyle.AMMO_CACHE -> drawAmmoLocker(vpMatrix, blk, pulse)
                BlockStyle.MEDKIT_STATION -> drawMedStation(vpMatrix, blk, pulse)
                BlockStyle.TERMINAL, BlockStyle.EXTRACTION_BEACON -> drawFieldTerminal(vpMatrix, blk, pulse, gameMode)
            }
        }
    }

    private fun drawFortifiedWall(vpMatrix: FloatArray, blk: WorldBlock, biome: ChapterBiomePalette) {
        val w = blk.halfX * 2f
        val h = blk.halfY * 2f
        val d = blk.halfZ * 2f
        val wallTintR = (0.58f + blk.colorRgb[0] * 0.45f).coerceIn(0.48f, 0.90f)
        val wallTintG = (0.58f + blk.colorRgb[1] * 0.45f).coerceIn(0.48f, 0.90f)
        val wallTintB = (0.58f + blk.colorRgb[2] * 0.45f).coerceIn(0.48f, 0.92f)

        // Main reinforced textured bunker wall
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cube, w, h, d,
            wallTintR, wallTintG, wallTintB, 1f, 0f, 2, 0.12f, 0.76f,
            clearcoat = biome.wetness * 0.22f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.22f, uvScaleY = 0.22f, texBlend = 0.92f
        )

        // Top concrete parapet coping ledge
        xf.resetIdentity()
        xf.translate(blk.cx, blk.maxY + 0.18f, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cube, w + 0.35f, 0.36f, d + 0.35f,
            wallTintR * 0.85f, wallTintG * 0.85f, wallTintB * 0.85f, 1f, 0f, 2, 0.16f, 0.72f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.26f, uvScaleY = 0.26f, texBlend = 0.90f
        )

        // Periodic heavy concrete buttresses along the wall face (eliminates flat boring walls!)
        val alongX = w > d
        val span = if (alongX) w else d
        val steps = (span / 9.5f).toInt().coerceIn(2, 7)
        for (i in 0..steps) {
            val frac = -0.45f + 0.90f * (i.toFloat() / steps)
            val bx = if (alongX) blk.cx + frac * w else blk.cx
            val bz = if (alongX) blk.cz else blk.cz + frac * d
            xf.resetIdentity()
            xf.translate(bx, blk.cy, bz)
            xf.drawPart(
                shader, vpMatrix, meshes.cube,
                if (alongX) 0.95f else d + 0.65f,
                h + 0.45f,
                if (alongX) d + 0.65f else 0.95f,
                0.42f, 0.44f, 0.46f, 1f, 0f, 4, 0.48f, 0.56f,
                textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
                texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.35f, uvScaleY = 0.35f, texBlend = 0.86f
            )
        }
    }

    /**
     * Multi-part architectural ruined building / bunker block with foundation plinth,
     * 4K cracked masonry facade, recessed window bays, steel corner I-beams, roof cornice, and base rubble.
     */
    private fun drawRuinedBuildingBlock(vpMatrix: FloatArray, blk: WorldBlock, biome: ChapterBiomePalette) {
        val w = blk.halfX * 2f
        val h = blk.halfY * 2f
        val d = blk.halfZ * 2f
        val r = (0.58f + blk.colorRgb[0] * 0.50f).coerceIn(0.46f, 0.92f)
        val g = (0.58f + blk.colorRgb[1] * 0.50f).coerceIn(0.46f, 0.92f)
        val b = (0.58f + blk.colorRgb[2] * 0.50f).coerceIn(0.46f, 0.94f)

        // 1. Concrete Foundation Plinth
        xf.resetIdentity()
        xf.translate(blk.cx, 0.28f, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cube, w + 0.24f, 0.56f, d + 0.24f,
            r * 0.72f, g * 0.72f, b * 0.72f, 1f, 0f, 2, 0.10f, 0.80f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.26f, uvScaleY = 0.26f, texBlend = 0.92f
        )

        // 2. Main Textured Masonry Building Core
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cube, w, h, d,
            r, g, b, 1f, 0f, 2, 0.10f, 0.76f, clearcoat = biome.wetness * 0.24f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.24f, uvScaleY = 0.24f, texBlend = 0.94f
        )

        // 3. Projecting Architectural Roof Cornice & Parapet Rim
        xf.resetIdentity()
        xf.translate(blk.cx, blk.maxY + 0.14f, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cube, w + 0.34f, 0.32f, d + 0.34f,
            r * 0.82f, g * 0.82f, b * 0.82f, 1f, 0f, 2, 0.14f, 0.72f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.28f, uvScaleY = 0.28f, texBlend = 0.90f
        )

        // 4. Vertical Weathered Steel Corner Pilasters / I-Beams
        for (sx in listOf(-1f, 1f)) {
            for (sz in listOf(-1f, 1f)) {
                xf.resetIdentity()
                xf.translate(blk.cx + sx * (blk.halfX + 0.04f), blk.cy, blk.cz + sz * (blk.halfZ + 0.04f))
                xf.drawPart(
                    shader, vpMatrix, meshes.cube, 0.34f, h + 0.22f, 0.34f,
                    0.34f, 0.35f, 0.36f, 1f, 0f, 4, 0.72f, 0.44f,
                    textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
                    texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.45f, uvScaleY = 0.45f, texBlend = 0.85f
                )
            }
        }

        // 5. Recessed Shattered Architectural Window Bays + Window Sills (Front/Back & Sides)
        if (h >= 3.2f) {
            val winY = blk.maxY - 1.35f
            val winCols = (w / 3.4f).toInt().coerceIn(1, 3)
            for (c in 0 until winCols) {
                val wx = if (winCols == 1) blk.cx else blk.cx + (-0.32f + 0.64f * c / (winCols - 1)) * w
                for (faceZ in listOf(-1f, 1f)) {
                    xf.resetIdentity()
                    xf.translate(wx, winY, blk.cz + faceZ * (blk.halfZ + 0.025f))
                    // Dark shattered interior opening
                    xf.drawPart(shader, vpMatrix, meshes.cube, 1.35f, 1.45f, 0.08f, 0.05f, 0.06f, 0.08f, 1f, 0f, 0, 0.05f, 0.90f, textures = textures)
                    // Concrete window sill ledge
                    xf.translate(0f, -0.78f, faceZ * 0.08f)
                    xf.drawPart(
                        shader, vpMatrix, meshes.cube, 1.56f, 0.16f, 0.26f,
                        r * 0.78f, g * 0.78f, b * 0.78f, 1f, 0f, 2, 0.10f, 0.78f,
                        textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
                        texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.35f, uvScaleY = 0.35f
                    )
                }
            }
        }

        // 6. Rooftop Industrial HVAC / Comms Box + Base Crumbled Rubble Mounds
        xf.resetIdentity()
        xf.translate(blk.cx - blk.halfX * 0.35f, blk.maxY + 0.62f, blk.cz + blk.halfZ * 0.20f)
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, 1.35f, 0.78f, 1.15f,
            0.36f, 0.38f, 0.39f, 1f, 0f, 4, 0.68f, 0.44f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.5f, uvScaleY = 1.5f
        )

        // Crumbled rubble pile resting against corner
        xf.resetIdentity()
        xf.translate(blk.cx + blk.halfX * 0.65f, 0.02f, blk.cz + blk.halfZ + 0.35f)
        xf.drawPart(
            shader, vpMatrix, meshes.rubbleMound, 1.85f, 0.72f, 1.35f,
            r * 0.76f, g * 0.76f, b * 0.74f, 1f, 0f, 2, 0.08f, 0.85f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.36f, uvScaleY = 0.36f, texBlend = 0.94f
        )
    }

    /**
     * Sloped Military Concrete Jersey Roadblock Barrier crowned with plump rounded Sandbags!
     */
    private fun drawTacticalJerseyCover(vpMatrix: FloatArray, blk: WorldBlock, biome: ChapterBiomePalette) {
        val w = blk.halfX * 2f
        val h = blk.halfY * 2f
        val d = blk.halfZ * 2f
        val alongX = w >= d
        val len = if (alongX) w else d
        val thick = if (alongX) d else w

        val r = (0.64f + blk.colorRgb[0] * 0.40f).coerceIn(0.54f, 0.92f)
        val g = (0.64f + blk.colorRgb[1] * 0.40f).coerceIn(0.54f, 0.92f)
        val b = (0.62f + blk.colorRgb[2] * 0.40f).coerceIn(0.52f, 0.92f)

        // 1. Sloped Concrete Jersey Barrier Body (4K Concrete Ruin Triplanar Texture!)
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        if (!alongX) xf.rotateY(90f)
        xf.drawPart(
            shader, vpMatrix, meshes.jerseyBarrier, len, h, thick,
            r, g, b, 1f, 0f, 2, 0.14f, 0.74f, clearcoat = biome.wetness * 0.32f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.36f, uvScaleY = 0.36f, texBlend = 0.92f
        )

        // 2. Heavy Steel End Bumper Clamps + Faded Amber Hazard Reflector Strips
        for (end in listOf(-1f, 1f)) {
            xf.push()
            xf.translate(end * (len * 0.44f), -h * 0.14f, 0f)
            xf.drawPart(
                shader, vpMatrix, meshes.beveledArmor, 0.24f, h * 0.62f, thick * 0.68f,
                0.32f, 0.33f, 0.34f, 1f, 0f, 4, 0.76f, 0.40f,
                textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
                texMode = ShaderProgram.TEX_MODE_MESH_UV
            )
            xf.pop()
            xf.push()
            xf.translate(end * (len * 0.36f), h * 0.22f, -thick * 0.22f)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.32f, 0.11f, 0.05f, 0.84f, 0.56f, 0.12f, 1f, 0.08f, 4, 0.35f, 0.42f, textures = textures)
            xf.pop()
        }

        // 3. Plump Burlap Military Sandbags stacked on top corners for organic military authenticity!
        val bagCount = (len / 1.4f).toInt().coerceIn(2, 4)
        for (i in 0 until bagCount) {
            val offset = (-0.34f + 0.68f * i / maxOf(1, bagCount - 1)) * len
            xf.push()
            xf.translate(offset, h * 0.54f, 0f)
            xf.rotateY(if (i % 2 == 0) 6f else -5f)
            xf.drawPart(
                shader, vpMatrix, meshes.sandbag, 0.82f, 0.24f, 0.44f,
                0.56f, 0.52f, 0.42f, 1f, 0f, 8, 0.02f, 0.90f,
                textures = textures, texSlot = TextureManager.TEX_FABRIC_CAMO,
                texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.6f, uvScaleY = 1.2f, texBlend = 0.72f
            )
            xf.pop()
        }
    }

    private fun drawArchitecturalPillar(vpMatrix: FloatArray, blk: WorldBlock, biome: ChapterBiomePalette) {
        val diam = blk.halfX * 2f
        val h = blk.halfY * 2f
        val r = (0.60f + blk.colorRgb[0] * 0.45f).coerceIn(0.48f, 0.90f)
        val g = (0.60f + blk.colorRgb[1] * 0.45f).coerceIn(0.48f, 0.90f)
        val b = (0.60f + blk.colorRgb[2] * 0.45f).coerceIn(0.48f, 0.92f)

        // Stepped Square Concrete Plinth Base
        xf.resetIdentity()
        xf.translate(blk.cx, 0.35f, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cube, diam * 1.18f, 0.70f, diam * 1.18f,
            r * 0.78f, g * 0.78f, b * 0.78f, 1f, 0f, 2, 0.12f, 0.78f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.30f, uvScaleY = 0.30f
        )

        // Smooth Cylindrical Reinforced Concrete Column
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cylinder, diam * 0.96f, h, diam * 0.96f,
            r, g, b, 1f, 0f, 2, 0.12f, 0.74f, clearcoat = biome.wetness * 0.25f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.28f, uvScaleY = 0.28f, texBlend = 0.92f
        )

        // Mid-height Steel Reinforcement Collar Band
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cylinder, diam * 1.04f, 0.32f, diam * 1.04f,
            0.34f, 0.36f, 0.38f, 1f, 0f, 4, 0.78f, 0.38f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2.5f, uvScaleY = 0.5f
        )

        // Architectural Stepped Capital Crown
        xf.resetIdentity()
        xf.translate(blk.cx, blk.maxY - 0.22f, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cube, diam * 1.24f, 0.44f, diam * 1.24f,
            r * 0.84f, g * 0.84f, b * 0.84f, 1f, 0f, 2, 0.14f, 0.74f,
            textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.32f, uvScaleY = 0.32f
        )
    }

    private fun drawVolcanicRift(vpMatrix: FloatArray, blk: WorldBlock) {
        // Molten glowing breach surface
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.cube, blk.halfX * 2f, blk.halfY * 2f, blk.halfZ * 2f,
            blk.colorRgb[0], blk.colorRgb[1], blk.colorRgb[2], 1f, blk.emissive, 3,
            0.10f, 0.20f, subsurface = 0.65f, textures = textures
        )
        // Rocky basalt rim mounds framing the fracture
        for (side in listOf(-1f, 1f)) {
            xf.resetIdentity()
            xf.translate(blk.cx + side * (blk.halfX + 0.32f), 0.01f, blk.cz)
            xf.drawPart(
                shader, vpMatrix, meshes.rubbleMound, 1.05f, 0.42f, blk.halfZ * 1.85f,
                0.24f, 0.22f, 0.22f, 1f, 0f, 2, 0.12f, 0.85f,
                textures = textures, texSlot = TextureManager.TEX_CONCRETE_RUIN,
                texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.4f, uvScaleY = 0.4f
            )
        }
    }

    private fun drawExplosiveBarrel(vpMatrix: FloatArray, blk: WorldBlock) {
        val diam = blk.halfX * 2f
        val h = blk.halfY * 2f
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        // Corrugated red military steel fuel drum
        xf.drawPart(
            shader, vpMatrix, meshes.cylinder, diam, h, diam,
            0.84f, 0.18f, 0.14f, 1f, 0.08f, 4, 0.72f, 0.36f, clearcoat = 0.30f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 2f, uvScaleY = 1.6f, texBlend = 0.62f
        )
        // Raised steel rolling ribs + yellow flammable hazard band
        for (ry in listOf(-0.26f, 0.26f)) {
            xf.push(); xf.translate(0f, ry * h, 0f)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, diam * 1.07f, 0.07f, diam * 1.07f, 0.24f, 0.24f, 0.24f, 1f, 0f, 4, 0.85f, 0.30f, textures = textures)
            xf.pop()
        }
        xf.push()
        xf.drawPart(shader, vpMatrix, meshes.cylinder, diam * 1.02f, 0.18f, diam * 1.02f, 0.94f, 0.72f, 0.12f, 1f, 0.12f, 4, 0.55f, 0.40f, textures = textures)
        xf.pop()
    }

    private fun drawMilitaryCrate(vpMatrix: FloatArray, blk: WorldBlock) {
        val w = blk.halfX * 2f
        val h = blk.halfY * 2f
        val d = blk.halfZ * 2f
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, w, h, d,
            0.46f, 0.44f, 0.32f, 1f, 0f, 4, 0.42f, 0.56f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.6f, uvScaleY = 1.6f, texBlend = 0.86f
        )
        // Reinforced steel lid rim
        xf.push(); xf.translate(0f, h * 0.42f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, w * 1.04f, 0.14f, d * 1.04f, 0.28f, 0.30f, 0.24f, 1f, 0f, 4, 0.72f, 0.40f, textures = textures)
        xf.pop()
    }

    private fun drawAmmoLocker(vpMatrix: FloatArray, blk: WorldBlock, pulse: Float) {
        val w = blk.halfX * 2f
        val h = blk.halfY * 2f
        val d = blk.halfZ * 2f
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, w, h, d,
            0.38f, 0.40f, 0.28f, 1f, 0f, 4, 0.65f, 0.42f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.5f, uvScaleY = 1.5f, texBlend = 0.85f
        )
        // Glowing amber tactical supply stencil strip
        xf.push(); xf.translate(0f, h * 0.32f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, w * 0.84f, 0.14f, d * 1.04f, 0.96f, 0.68f, 0.14f, 1f, 0.55f * pulse, 6, 0.6f, 0.2f, textures = textures)
        xf.pop()
    }

    private fun drawMedStation(vpMatrix: FloatArray, blk: WorldBlock, pulse: Float) {
        val w = blk.halfX * 2f
        val h = blk.halfY * 2f
        val d = blk.halfZ * 2f
        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, w, h, d,
            0.78f, 0.82f, 0.82f, 1f, 0f, 4, 0.35f, 0.42f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.4f, uvScaleY = 1.4f, texBlend = 0.45f
        )
        // Illuminated emerald medical cross on front & back
        for (face in listOf(-1f, 1f)) {
            xf.push(); xf.translate(0f, 0.05f, face * (d * 0.52f))
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.42f, 0.14f, 0.04f, 0.16f, 0.92f, 0.44f, 1f, 0.72f * pulse, 6, 0.2f, 0.15f, textures = textures)
            xf.drawPart(shader, vpMatrix, meshes.beveledArmor, 0.14f, 0.42f, 0.04f, 0.16f, 0.92f, 0.44f, 1f, 0.72f * pulse, 6, 0.2f, 0.15f, textures = textures)
            xf.pop()
        }
    }

    private fun drawFieldTerminal(vpMatrix: FloatArray, blk: WorldBlock, pulse: Float, gameMode: GameMode) {
        val w = blk.halfX * 2f
        val h = blk.halfY * 2f
        val d = blk.halfZ * 2f
        val em = if (blk.interacted) 0.08f else blk.emissive * pulse

        xf.resetIdentity()
        xf.translate(blk.cx, blk.cy, blk.cz)
        // Armored military field server chassis
        xf.drawPart(
            shader, vpMatrix, meshes.beveledArmor, w * 0.92f, h, d * 0.92f,
            0.26f, 0.29f, 0.33f, 1f, 0f, 4, 0.76f, 0.36f,
            textures = textures, texSlot = TextureManager.TEX_TACTICAL_GEAR,
            texMode = ShaderProgram.TEX_MODE_MESH_UV, uvScaleX = 1.5f, uvScaleY = 2.0f
        )
        // Slanted illuminated tactical screen panel
        xf.push(); xf.translate(0f, h * 0.24f, d * 0.48f); xf.rotateX(-18f)
        xf.drawPart(shader, vpMatrix, meshes.beveledArmor, w * 0.72f, h * 0.38f, 0.08f, blk.colorRgb[0], blk.colorRgb[1], blk.colorRgb[2], 1f, em, 6, 0.4f, 0.12f, textures = textures)
        xf.pop()
        // Twin comms antenna masts
        for (side in listOf(-0.36f, 0.36f)) {
            xf.push(); xf.translate(side * w, h * 0.5f + 0.55f, -d * 0.22f)
            xf.drawPart(shader, vpMatrix, meshes.cylinder, 0.045f, 1.15f, 0.045f, 0.22f, 0.24f, 0.26f, 1f, 0f, 4, 0.85f, 0.30f, textures = textures)
            xf.pop()
        }
        // Objective vertical holographic guidance beam (campaign only, before interaction)
        if (!blk.interacted && gameMode == GameMode.CAMPAIGN) {
            xf.resetIdentity()
            xf.translate(blk.cx, 3.8f, blk.cz)
            xf.drawPart(
                shader, vpMatrix, meshes.cylinder, 0.18f, 5.6f, 0.18f,
                blk.colorRgb[0], blk.colorRgb[1], blk.colorRgb[2], 0.30f, 0.95f, 6, 0.2f, 0.1f,
                textures = textures
            )
        }
    }
}
