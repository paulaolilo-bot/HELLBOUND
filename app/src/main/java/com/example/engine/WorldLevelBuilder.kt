package com.example.engine

import com.example.data.ChapterSpec
import com.example.data.EnemyClass
import com.example.data.GameCatalog

enum class ObjectiveType {
    ELIMINATE_WAVE,
    INTERACT_OBJECT,
    DEFEAT_BOSS
}

data class MissionObjective(
    val id: String,
    val titlePt: String,
    val type: ObjectiveType,
    val targetBlockId: String? = null,
    val waypointX: Float = 0f,
    val waypointZ: Float = 0f,
    val waveIndex: Int = 0
)

data class EnemySpawnDef(
    val archetype: EnemyClass,
    val x: Float,
    val z: Float,
    val patrolOffsetX: Float = 4f,
    val patrolOffsetZ: Float = 0f
)

data class CheckpointDef(
    val index: Int,
    val spawnX: Float,
    val spawnZ: Float,
    val yawDeg: Float
)

data class LevelBlueprint(
    val chapter: ChapterSpec,
    val arenaHalfX: Float,
    val arenaHalfZ: Float,
    val blocks: List<WorldBlock>,
    val checkpoints: List<CheckpointDef>,
    val objectives: List<MissionObjective>,
    val waves: List<List<EnemySpawnDef>>
)

object WorldLevelBuilder {

    fun buildLevel(chapterNumber: Int): LevelBlueprint {
        val chapter = GameCatalog.chapterByNumber(chapterNumber)
        val b = chapter.biome
        val blocks = mutableListOf<WorldBlock>()
        var idx = 0

        fun addPerimeter(halfX: Float, halfZ: Float, wallH: Float = 5.5f) {
            val thick = 1.2f
            blocks += WorldBlock("perim_n", 0f, wallH / 2f, -halfZ, halfX, wallH / 2f, thick / 2f, BlockStyle.WALL, CoverHeight.HIGH, b.wallRgb)
            blocks += WorldBlock("perim_s", 0f, wallH / 2f, halfZ, halfX, wallH / 2f, thick / 2f, BlockStyle.WALL, CoverHeight.HIGH, b.wallRgb)
            blocks += WorldBlock("perim_w", -halfX, wallH / 2f, 0f, thick / 2f, wallH / 2f, halfZ, BlockStyle.WALL, CoverHeight.HIGH, b.wallRgb)
            blocks += WorldBlock("perim_e", halfX, wallH / 2f, 0f, thick / 2f, wallH / 2f, halfZ, BlockStyle.WALL, CoverHeight.HIGH, b.wallRgb)
        }

        fun lowCover(x: Float, z: Float, halfX: Float, halfZ: Float, id: String = "lc_${idx++}") {
            blocks += WorldBlock(id, x, 0.58f, z, halfX, 0.58f, halfZ, BlockStyle.LOW_COVER, CoverHeight.LOW, b.coverRgb)
        }

        fun highCover(x: Float, z: Float, halfX: Float, halfZ: Float, height: Float = 3.0f, id: String = "hc_${idx++}") {
            blocks += WorldBlock(id, x, height / 2f, z, halfX, height / 2f, halfZ, BlockStyle.HIGH_COVER, CoverHeight.HIGH, b.wallRgb)
        }

        fun pillar(x: Float, z: Float, r: Float = 1.15f, h: Float = 4.6f) {
            blocks += WorldBlock("pil_${idx++}", x, h / 2f, z, r, h / 2f, r, BlockStyle.PILLAR, CoverHeight.HIGH, b.wallRgb)
        }

        fun lavaRift(x: Float, z: Float, halfX: Float, halfZ: Float) {
            blocks += WorldBlock("rift_${idx++}", x, 0.04f, z, halfX, 0.04f, halfZ, BlockStyle.RIFT_LAVA, CoverHeight.NONE, b.accentGlowRgb, emissive = 0.92f, solid = false)
        }

        fun barrel(x: Float, z: Float) {
            blocks += WorldBlock("brl_${idx++}", x, 0.65f, z, 0.45f, 0.65f, 0.45f, BlockStyle.EXPLOSIVE_BARREL, CoverHeight.NONE, floatArrayOf(0.86f, 0.18f, 0.14f), emissive = 0.25f, solid = true, destructible = true, hp = 35f)
        }

        fun crate(x: Float, z: Float) {
            blocks += WorldBlock("crt_${idx++}", x, 0.55f, z, 0.65f, 0.55f, 0.65f, BlockStyle.SUPPLY_CRATE, CoverHeight.LOW, floatArrayOf(0.48f, 0.38f, 0.24f), solid = true, destructible = true, hp = 60f)
        }

        fun ammoStation(x: Float, z: Float, id: String) {
            blocks += WorldBlock(id, x, 0.55f, z, 0.7f, 0.55f, 0.55f, BlockStyle.AMMO_CACHE, CoverHeight.NONE, floatArrayOf(0.88f, 0.64f, 0.18f), emissive = 0.45f, solid = true)
        }

        fun medStation(x: Float, z: Float, id: String) {
            blocks += WorldBlock(id, x, 0.6f, z, 0.6f, 0.6f, 0.55f, BlockStyle.MEDKIT_STATION, CoverHeight.NONE, floatArrayOf(0.18f, 0.85f, 0.42f), emissive = 0.5f, solid = true)
        }

        fun terminal(x: Float, z: Float, id: String) {
            blocks += WorldBlock(id, x, 0.9f, z, 0.75f, 0.9f, 0.6f, BlockStyle.TERMINAL, CoverHeight.NONE, floatArrayOf(0.20f, 0.78f, 0.98f), emissive = 0.78f, solid = true)
        }

        fun beacon(x: Float, z: Float, id: String) {
            blocks += WorldBlock(id, x, 1.1f, z, 0.85f, 1.1f, 0.85f, BlockStyle.EXTRACTION_BEACON, CoverHeight.NONE, floatArrayOf(0.95f, 0.65f, 0.18f), emissive = 0.85f, solid = true)
        }

        return when (chapterNumber) {
            // MISSION 01: A QUEDA — Ruined City Avenue & Human Evacuation Outpost
            1 -> {
                addPerimeter(24f, 34f)
                // Ruined side buildings forming flank lanes
                highCover(-13f, 8f, 4.5f, 5f, 5.2f)
                highCover(13f, 8f, 4.5f, 5f, 4.8f)
                highCover(-12f, -12f, 5f, 4f, 5.5f)
                highCover(12f, -12f, 5f, 4f, 5.0f)

                // Tactical Gears-style low concrete roadblocks for cover-to-cover advances
                lowCover(0f, 22f, 3.2f, 0.65f)
                lowCover(-6.5f, 16f, 2.8f, 0.65f)
                lowCover(6.5f, 16f, 2.8f, 0.65f)
                lowCover(0f, 7f, 3.8f, 0.7f)
                lowCover(-6f, -1f, 2.8f, 0.65f)
                lowCover(6f, -1f, 2.8f, 0.65f)
                lowCover(0f, -10f, 3.6f, 0.7f)
                lowCover(-5f, -20f, 3.0f, 0.65f)
                lowCover(5f, -20f, 3.0f, 0.65f)

                // Seismic cracks glowing down the ruined boulevard
                lavaRift(-2f, 11f, 1.2f, 4.5f)
                lavaRift(3.5f, -6f, 1.0f, 5.0f)

                // Destructible explosive barrels & crates
                barrel(-3.5f, 4f); barrel(4.2f, -8f); barrel(-1.5f, -17f)
                crate(4.5f, 19f); crate(-8f, -5f)

                // Interactive stations
                ammoStation(-9f, 24f, "ammo_1_1")
                medStation(9f, 12f, "med_1_1")
                ammoStation(9f, -4f, "ammo_1_2")
                terminal(0f, -26f, "term_evac_1")

                LevelBlueprint(
                    chapter = chapter,
                    arenaHalfX = 24f,
                    arenaHalfZ = 34f,
                    blocks = blocks,
                    checkpoints = listOf(
                        CheckpointDef(0, 0f, 27f, 0f),
                        CheckpointDef(1, 0f, 1f, 0f)
                    ),
                    objectives = listOf(
                        MissionObjective("obj_1_1", "Elimine a vanguarda Abissal na Avenida Central", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = 6f, waveIndex = 0),
                        MissionObjective("obj_1_2", "Ative o Terminal de Evacuação no Posto Humano", ObjectiveType.INTERACT_OBJECT, targetBlockId = "term_evac_1", waypointX = 0f, waypointZ = -26f),
                        MissionObjective("obj_1_3", "Resista ao contra-ataque e limpe a zona de extração", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = -16f, waveIndex = 1)
                    ),
                    waves = listOf(
                        listOf(
                            EnemySpawnDef(EnemyClass.SKITTERER, -5f, 10f),
                            EnemySpawnDef(EnemyClass.SKITTERER, 5f, 9f),
                            EnemySpawnDef(EnemyClass.SPITTER, -4f, -3f),
                            EnemySpawnDef(EnemyClass.SPITTER, 4f, -4f)
                        ),
                        listOf(
                            EnemySpawnDef(EnemyClass.SKITTERER, -7f, -12f),
                            EnemySpawnDef(EnemyClass.SPITTER, 0f, -18f),
                            EnemySpawnDef(EnemyClass.SPITTER, 7f, -16f),
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, 0f, -22f)
                        )
                    )
                )
            }

            // MISSION 02: SETOR MILITAR — Abandoned Military Base & Industrial Yard
            2 -> {
                addPerimeter(26f, 36f)
                // Industrial shipping containers & bunker walls
                highCover(-11f, 14f, 4.5f, 2.2f, 3.6f)
                highCover(11f, 14f, 4.5f, 2.2f, 3.6f)
                highCover(0f, 2f, 4.8f, 2.2f, 3.8f)
                highCover(-13f, -10f, 3.2f, 6.0f, 4.2f)
                highCover(13f, -10f, 3.2f, 6.0f, 4.2f)
                pillar(-6f, -22f); pillar(6f, -22f)

                lowCover(0f, 23f, 3.4f, 0.65f)
                lowCover(-7f, 8f, 2.8f, 0.65f)
                lowCover(7f, 8f, 2.8f, 0.65f)
                lowCover(-8f, -3f, 2.8f, 0.65f)
                lowCover(8f, -3f, 2.8f, 0.65f)
                lowCover(0f, -12f, 3.6f, 0.65f)
                lowCover(-5f, -18f, 2.6f, 0.65f)
                lowCover(5f, -18f, 2.6f, 0.65f)

                barrel(-3f, 9f); barrel(3.5f, 9f); barrel(0f, -7f); barrel(-7f, -16f); barrel(7f, -16f)
                crate(-10f, 20f); crate(10f, -2f)

                ammoStation(-10f, 26f, "ammo_2_1")
                medStation(10f, 20f, "med_2_1")
                ammoStation(0f, -1f, "ammo_2_2")
                medStation(-10f, -15f, "med_2_2")
                terminal(0f, -28f, "term_codes_2")

                LevelBlueprint(
                    chapter = chapter,
                    arenaHalfX = 26f,
                    arenaHalfZ = 36f,
                    blocks = blocks,
                    checkpoints = listOf(
                        CheckpointDef(0, 0f, 29f, 0f),
                        CheckpointDef(1, 0f, 6f, 0f)
                    ),
                    objectives = listOf(
                        MissionObjective("obj_2_1", "Rompa a linha de defesa Abissal no Pátio Militar", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = 6f, waveIndex = 0),
                        MissionObjective("obj_2_2", "Derrote o esquadrão pesado no Complexo Industrial", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = -14f, waveIndex = 1),
                        MissionObjective("obj_2_3", "Recupere os Códigos de Defesa no Terminal Blindado", ObjectiveType.INTERACT_OBJECT, targetBlockId = "term_codes_2", waypointX = 0f, waypointZ = -28f)
                    ),
                    waves = listOf(
                        listOf(
                            EnemySpawnDef(EnemyClass.SPITTER, -7f, 11f),
                            EnemySpawnDef(EnemyClass.SPITTER, 7f, 11f),
                            EnemySpawnDef(EnemyClass.SKITTERER, -4f, 5f),
                            EnemySpawnDef(EnemyClass.SKITTERER, 4f, 5f),
                            EnemySpawnDef(EnemyClass.ARTIFICER, 0f, -5f)
                        ),
                        listOf(
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, -4f, -14f),
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, 4f, -18f),
                            EnemySpawnDef(EnemyClass.SPITTER, -8f, -21f),
                            EnemySpawnDef(EnemyClass.ARTIFICER, 8f, -22f),
                            EnemySpawnDef(EnemyClass.STALKER, 0f, -11f)
                        )
                    )
                )
            }

            // MISSION 03: SOB O SOLO — Subterranean Tunnels
            3 -> {
                addPerimeter(22f, 38f, 6.0f)
                // Narrow cavern choke pillars & dark flanking alcoves
                highCover(-9f, 18f, 3.8f, 3.8f, 5.5f)
                highCover(9f, 18f, 3.8f, 3.8f, 5.5f)
                highCover(-10f, 0f, 4.2f, 4.2f, 5.5f)
                highCover(10f, 0f, 4.2f, 4.2f, 5.5f)
                highCover(-9f, -18f, 3.8f, 3.8f, 5.5f)
                highCover(9f, -18f, 3.8f, 3.8f, 5.5f)

                lowCover(0f, 24f, 3.0f, 0.65f)
                lowCover(-4f, 11f, 2.5f, 0.65f)
                lowCover(4f, 11f, 2.5f, 0.65f)
                lowCover(0f, 2f, 3.2f, 0.65f)
                lowCover(-4.5f, -9f, 2.6f, 0.65f)
                lowCover(4.5f, -9f, 2.6f, 0.65f)
                lowCover(0f, -20f, 3.4f, 0.65f)

                // Bioluminescent subterranean conduits
                lavaRift(-15f, 9f, 1.0f, 8f)
                lavaRift(15f, -9f, 1.0f, 8f)
                lavaRift(0f, -14f, 6f, 1.0f)

                barrel(-3f, 7f); barrel(3f, -6f); barrel(0f, -24f)
                ammoStation(-7f, 29f, "ammo_3_1")
                medStation(7f, 28f, "med_3_1")
                ammoStation(-6f, -3f, "ammo_3_2")
                medStation(6f, -3f, "med_3_2")
                beacon(0f, -31f, "beacon_tunnel_3")

                LevelBlueprint(
                    chapter = chapter,
                    arenaHalfX = 22f,
                    arenaHalfZ = 38f,
                    blocks = blocks,
                    checkpoints = listOf(
                        CheckpointDef(0, 0f, 31f, 0f),
                        CheckpointDef(1, 0f, 4f, 0f)
                    ),
                    objectives = listOf(
                        MissionObjective("obj_3_1", "Sobreviva à emboscada dos Espectros nos Túneis", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = 8f, waveIndex = 0),
                        MissionObjective("obj_3_2", "Neutralize o ninho subterrâneo na Câmara Central", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = -18f, waveIndex = 1),
                        MissionObjective("obj_3_3", "Abra a comporta blindada para o Laboratório Setor Zero", ObjectiveType.INTERACT_OBJECT, targetBlockId = "beacon_tunnel_3", waypointX = 0f, waypointZ = -31f)
                    ),
                    waves = listOf(
                        listOf(
                            EnemySpawnDef(EnemyClass.STALKER, -6f, 12f),
                            EnemySpawnDef(EnemyClass.STALKER, 6f, 12f),
                            EnemySpawnDef(EnemyClass.SKITTERER, 0f, 8f),
                            EnemySpawnDef(EnemyClass.SPITTER, -4f, -2f),
                            EnemySpawnDef(EnemyClass.SPITTER, 4f, -2f)
                        ),
                        listOf(
                            EnemySpawnDef(EnemyClass.STALKER, -8f, -14f),
                            EnemySpawnDef(EnemyClass.STALKER, 8f, -14f),
                            EnemySpawnDef(EnemyClass.ARTIFICER, 0f, -25f),
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, -3f, -23f),
                            EnemySpawnDef(EnemyClass.SPITTER, 5f, -26f)
                        )
                    )
                )
            }

            // MISSION 04: A ORIGEM — Secret Laboratory & Contaminated Zone
            4 -> {
                addPerimeter(26f, 36f)
                // Bio-containment laboratory chambers & central reactor columns
                pillar(-8f, 12f, 1.5f, 5.2f); pillar(8f, 12f, 1.5f, 5.2f)
                pillar(-8f, -4f, 1.5f, 5.2f); pillar(8f, -4f, 1.5f, 5.2f)
                pillar(-8f, -20f, 1.5f, 5.2f); pillar(8f, -20f, 1.5f, 5.2f)
                highCover(0f, 4f, 3.6f, 2.0f, 3.8f)

                lowCover(0f, 22f, 3.4f, 0.65f)
                lowCover(-6f, 16f, 2.8f, 0.65f)
                lowCover(6f, 16f, 2.8f, 0.65f)
                lowCover(-12f, 4f, 2.8f, 0.65f)
                lowCover(12f, 4f, 2.8f, 0.65f)
                lowCover(0f, -10f, 4.0f, 0.65f)
                lowCover(-6f, -16f, 2.8f, 0.65f)
                lowCover(6f, -16f, 2.8f, 0.65f)

                // Toxic bio-spores glowing strips
                lavaRift(-16f, 0f, 1.5f, 12f)
                lavaRift(16f, 0f, 1.5f, 12f)

                barrel(-4f, 10f); barrel(4f, 10f); barrel(-5f, -12f); barrel(5f, -12f)
                ammoStation(-11f, 26f, "ammo_4_1")
                medStation(11f, 26f, "med_4_1")
                ammoStation(-14f, -6f, "ammo_4_2")
                medStation(14f, -6f, "med_4_2")
                terminal(0f, -27f, "term_origin_4")

                LevelBlueprint(
                    chapter = chapter,
                    arenaHalfX = 26f,
                    arenaHalfZ = 36f,
                    blocks = blocks,
                    checkpoints = listOf(
                        CheckpointDef(0, 0f, 29f, 0f),
                        CheckpointDef(1, 0f, 1f, 0f)
                    ),
                    objectives = listOf(
                        MissionObjective("obj_4_1", "Limpe o Laboratório Contaminado de bio-ameaças", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = 8f, waveIndex = 0),
                        MissionObjective("obj_4_2", "Baixe os arquivos confidenciais do Projeto Fronteira", ObjectiveType.INTERACT_OBJECT, targetBlockId = "term_origin_4", waypointX = 0f, waypointZ = -27f),
                        MissionObjective("obj_4_3", "Derrote a guarda de elite que protege o Aegis-X", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = -14f, waveIndex = 1)
                    ),
                    waves = listOf(
                        listOf(
                            EnemySpawnDef(EnemyClass.ARTIFICER, -7f, 7f),
                            EnemySpawnDef(EnemyClass.ARTIFICER, 7f, 7f),
                            EnemySpawnDef(EnemyClass.STALKER, -5f, 13f),
                            EnemySpawnDef(EnemyClass.SPITTER, 0f, -4f),
                            EnemySpawnDef(EnemyClass.SKITTERER, 5f, 11f)
                        ),
                        listOf(
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, -6f, -14f),
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, 6f, -14f),
                            EnemySpawnDef(EnemyClass.STALKER, 0f, -18f),
                            EnemySpawnDef(EnemyClass.ARTIFICER, -9f, -22f),
                            EnemySpawnDef(EnemyClass.SPITTER, 9f, -22f),
                            EnemySpawnDef(EnemyClass.SKITTERER, 0f, -10f)
                        )
                    )
                )
            }

            // MISSION 05: ÚLTIMA FRONTEIRA — Volcanic Rift Boss Arena (Colosso do Abismo)
            5 -> {
                addPerimeter(28f, 30f, 6.2f)
                pillar(-13f, 10f, 1.6f, 5.2f); pillar(13f, 10f, 1.6f, 5.2f)
                pillar(-13f, -10f, 1.6f, 5.2f); pillar(13f, -10f, 1.6f, 5.2f)

                lowCover(0f, 17f, 4.0f, 0.7f)
                lowCover(-9f, 13f, 3.0f, 0.7f)
                lowCover(9f, 13f, 3.0f, 0.7f)
                lowCover(-16f, 0f, 0.7f, 3.8f)
                lowCover(16f, 0f, 0.7f, 3.8f)
                lowCover(-9f, -14f, 3.0f, 0.7f)
                lowCover(9f, -14f, 3.0f, 0.7f)
                lowCover(0f, -18f, 4.0f, 0.7f)

                lavaRift(0f, -2f, 5.5f, 1.1f)
                lavaRift(-18f, -18f, 3.0f, 3.0f)
                lavaRift(18f, -18f, 3.0f, 3.0f)

                barrel(-7f, 4f); barrel(7f, 4f); barrel(-7f, -6f); barrel(7f, -6f)

                ammoStation(-15f, 20f, "ammo_5_1")
                medStation(15f, 20f, "med_5_1")
                ammoStation(-18f, -8f, "ammo_5_2")
                medStation(18f, -8f, "med_5_2")

                LevelBlueprint(
                    chapter = chapter,
                    arenaHalfX = 28f,
                    arenaHalfZ = 30f,
                    blocks = blocks,
                    checkpoints = listOf(
                        CheckpointDef(0, 0f, 23f, 0f),
                        CheckpointDef(1, 0f, 21f, 0f)
                    ),
                    objectives = listOf(
                        MissionObjective("obj_5_1", "Elimine a escolta Abissal na borda da Fenda Central", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = 2f, waveIndex = 0),
                        MissionObjective("obj_5_2", "DERROTE O COLOSSO DO ABISMO (3 FASES)", ObjectiveType.DEFEAT_BOSS, waypointX = 0f, waypointZ = -6f, waveIndex = 1)
                    ),
                    waves = listOf(
                        listOf(
                            EnemySpawnDef(EnemyClass.SKITTERER, -8f, 4f),
                            EnemySpawnDef(EnemyClass.SKITTERER, 8f, 4f),
                            EnemySpawnDef(EnemyClass.SPITTER, -6f, -6f),
                            EnemySpawnDef(EnemyClass.SPITTER, 6f, -6f),
                            EnemySpawnDef(EnemyClass.STALKER, 0f, -10f)
                        ),
                        listOf(
                            EnemySpawnDef(EnemyClass.COLOSSUS_BOSS, 0f, -10f),
                            EnemySpawnDef(EnemyClass.SPITTER, -11f, -12f),
                            EnemySpawnDef(EnemyClass.SPITTER, 11f, -12f)
                        )
                    )
                )
            }

            // MISSION 06: FORJA ÔMEGA — Heavy Industrial Foundry Complex
            6 -> {
                addPerimeter(27f, 36f, 6.2f)
                // Giant smelter pillars & industrial press frames
                highCover(-14f, 16f, 4.2f, 3.2f, 5.6f)
                highCover(14f, 16f, 4.2f, 3.2f, 5.6f)
                highCover(-14f, -4f, 4.2f, 4.5f, 5.8f)
                highCover(14f, -4f, 4.2f, 4.5f, 5.8f)
                pillar(-6f, 6f, 1.4f, 5.8f); pillar(6f, 6f, 1.4f, 5.8f)
                pillar(-6f, -18f, 1.5f, 5.8f); pillar(6f, -18f, 1.5f, 5.8f)

                lowCover(0f, 23f, 3.6f, 0.65f)
                lowCover(-8f, 13f, 3.0f, 0.65f)
                lowCover(8f, 13f, 3.0f, 0.65f)
                lowCover(0f, 3f, 4.0f, 0.7f)
                lowCover(-8f, -9f, 3.0f, 0.65f)
                lowCover(8f, -9f, 3.0f, 0.65f)
                lowCover(0f, -17f, 3.6f, 0.7f)
                lowCover(-9f, -24f, 2.8f, 0.65f)
                lowCover(9f, -24f, 2.8f, 0.65f)

                // Molten slag foundry channels
                lavaRift(-19f, 4f, 1.4f, 16f)
                lavaRift(19f, 4f, 1.4f, 16f)
                lavaRift(0f, -11f, 5.0f, 1.0f)

                barrel(-4f, 11f); barrel(4f, 11f); barrel(-4f, -4f); barrel(4f, -4f); barrel(0f, -21f)
                crate(-10f, 22f); crate(10f, -14f)

                ammoStation(-12f, 27f, "ammo_6_1")
                medStation(12f, 27f, "med_6_1")
                ammoStation(-13f, -12f, "ammo_6_2")
                medStation(13f, -12f, "med_6_2")
                terminal(0f, -29f, "term_forge_6")

                LevelBlueprint(
                    chapter = chapter,
                    arenaHalfX = 27f,
                    arenaHalfZ = 36f,
                    blocks = blocks,
                    checkpoints = listOf(
                        CheckpointDef(0, 0f, 29f, 0f),
                        CheckpointDef(1, 0f, 5f, 0f)
                    ),
                    objectives = listOf(
                        MissionObjective("obj_6_1", "Limpe a linha de fundição da Forja Ômega", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = 6f, waveIndex = 0),
                        MissionObjective("obj_6_2", "Sabote o Terminal do Reator Térmico", ObjectiveType.INTERACT_OBJECT, targetBlockId = "term_forge_6", waypointX = 0f, waypointZ = -29f),
                        MissionObjective("obj_6_3", "Derrote a Guarda Blindada da Fundição", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = -16f, waveIndex = 1)
                    ),
                    waves = listOf(
                        listOf(
                            EnemySpawnDef(EnemyClass.STALKER, -8f, 10f),
                            EnemySpawnDef(EnemyClass.STALKER, 8f, 10f),
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, 0f, 0f),
                            EnemySpawnDef(EnemyClass.SPITTER, -7f, -6f),
                            EnemySpawnDef(EnemyClass.ARTIFICER, 7f, -8f)
                        ),
                        listOf(
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, -6f, -16f),
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, 6f, -16f),
                            EnemySpawnDef(EnemyClass.ARTIFICER, 0f, -25f),
                            EnemySpawnDef(EnemyClass.STALKER, -10f, -10f),
                            EnemySpawnDef(EnemyClass.STALKER, 10f, -10f),
                            EnemySpawnDef(EnemyClass.SKITTERER, 0f, -12f)
                        )
                    )
                )
            }

            // MISSION 07: CIDADELA ATLAS — Human Fortress Final Defense (Matriarca Leviatã Boss)
            else -> {
                addPerimeter(30f, 34f, 6.8f)
                // Citadel fortified bastions & command pillars
                highCover(-18f, 12f, 3.6f, 5.2f, 5.4f)
                highCover(18f, 12f, 3.6f, 5.2f, 5.4f)
                pillar(-12f, 8f, 1.5f, 5.6f); pillar(12f, 8f, 1.5f, 5.6f)
                pillar(-12f, -10f, 1.5f, 5.6f); pillar(12f, -10f, 1.5f, 5.6f)

                lowCover(0f, 20f, 4.2f, 0.7f)
                lowCover(-9f, 15f, 3.2f, 0.7f)
                lowCover(9f, 15f, 3.2f, 0.7f)
                lowCover(0f, 6f, 3.8f, 0.7f)
                lowCover(-16f, -2f, 0.7f, 4.0f)
                lowCover(16f, -2f, 0.7f, 4.0f)
                lowCover(-9f, -14f, 3.2f, 0.7f)
                lowCover(9f, -14f, 3.2f, 0.7f)
                lowCover(0f, -20f, 4.2f, 0.7f)

                // Psionic purple-energy breaches across the citadel plaza
                lavaRift(0f, -4f, 4.8f, 1.2f)
                lavaRift(-19f, -19f, 2.8f, 2.8f)
                lavaRift(19f, -19f, 2.8f, 2.8f)

                barrel(-6f, 8f); barrel(6f, 8f); barrel(-8f, -6f); barrel(8f, -6f)

                ammoStation(-15f, 23f, "ammo_7_1")
                medStation(15f, 23f, "med_7_1")
                ammoStation(-20f, -10f, "ammo_7_2")
                medStation(20f, -10f, "med_7_2")

                LevelBlueprint(
                    chapter = chapter,
                    arenaHalfX = 30f,
                    arenaHalfZ = 34f,
                    blocks = blocks,
                    checkpoints = listOf(
                        CheckpointDef(0, 0f, 26f, 0f),
                        CheckpointDef(1, 0f, 23f, 0f)
                    ),
                    objectives = listOf(
                        MissionObjective("obj_7_1", "Contenha o assalto inicial na Muralha da Cidadela", ObjectiveType.ELIMINATE_WAVE, waypointX = 0f, waypointZ = 2f, waveIndex = 0),
                        MissionObjective("obj_7_2", "DERROTE A MATRIARCA LEVIATÃ (3 FASES)", ObjectiveType.DEFEAT_BOSS, waypointX = 0f, waypointZ = -10f, waveIndex = 1)
                    ),
                    waves = listOf(
                        listOf(
                            EnemySpawnDef(EnemyClass.STALKER, -9f, 6f),
                            EnemySpawnDef(EnemyClass.STALKER, 9f, 6f),
                            EnemySpawnDef(EnemyClass.ARTIFICER, -7f, -8f),
                            EnemySpawnDef(EnemyClass.ARTIFICER, 7f, -8f),
                            EnemySpawnDef(EnemyClass.JUGGERNAUT, 0f, -12f)
                        ),
                        listOf(
                            EnemySpawnDef(EnemyClass.LEVIATHAN_BOSS, 0f, -12f),
                            EnemySpawnDef(EnemyClass.STALKER, -12f, -10f),
                            EnemySpawnDef(EnemyClass.STALKER, 12f, -10f)
                        )
                    )
                )
            }
        }
    }

    fun generateHordeWave(waveNumber: Int, arenaHalfX: Float, arenaHalfZ: Float): List<EnemySpawnDef> {
        val list = mutableListOf<EnemySpawnDef>()
        val spawnZ = -arenaHalfZ + 7.5f
        val maxX = (arenaHalfX - 5.5f).coerceAtLeast(8f)

        // Boss Wave every 5 waves! Alternating Colossus & Leviathan
        if (waveNumber % 5 == 0) {
            val bossType = if ((waveNumber / 5) % 2 == 1) EnemyClass.COLOSSUS_BOSS else EnemyClass.LEVIATHAN_BOSS
            list += EnemySpawnDef(bossType, 0f, spawnZ + 3f)
            val escortCount = (2 + waveNumber / 5).coerceAtMost(5)
            for (i in 0 until escortCount) {
                val x = -maxX * 0.7f + (maxX * 1.4f) * (i.toFloat() / maxOf(1, escortCount - 1))
                val escort = if (i % 2 == 0) EnemyClass.SPITTER else EnemyClass.STALKER
                list += EnemySpawnDef(escort, x, spawnZ + 6f)
            }
            return list
        }

        val count = (4 + waveNumber * 2).coerceAtMost(14)
        for (i in 0 until count) {
            val frac = if (count <= 1) 0.5f else i.toFloat() / (count - 1).toFloat()
            val x = -maxX * 0.8f + frac * (maxX * 1.6f)
            val z = spawnZ + (i % 3) * 4.2f
            val archetype = when {
                waveNumber >= 4 && i == 0 -> EnemyClass.JUGGERNAUT
                waveNumber >= 3 && i % 4 == 1 -> EnemyClass.ARTIFICER
                waveNumber >= 2 && i % 3 == 2 -> EnemyClass.STALKER
                i % 2 == 0 -> EnemyClass.SKITTERER
                else -> EnemyClass.SPITTER
            }
            list += EnemySpawnDef(archetype, x, z)
        }
        return list
    }
}

