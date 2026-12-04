package com.example.data

enum class WeaponCategory(val labelPt: String) {
    PISTOL("Pistola"),
    ASSAULT_RIFLE("Rifle de Assalto"),
    SHOTGUN("Escopeta"),
    SNIPER("Rifle de Precisão"),
    HEAVY_MG("Metralhadora Pesada"),
    EXPLOSIVE("Arma Explosiva"),
    EXPERIMENTAL("Experimental Sci-Fi")
}

data class WeaponSpec(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val description: String,
    val baseDamage: Float,
    val fireRateRpm: Float,
    val baseMagSize: Int,
    val maxReserveAmmo: Int,
    val baseReloadSec: Float,
    val recoilKick: Float,
    val spreadDeg: Float,
    val pellets: Int = 1,
    val rangeMeters: Float = 55f,
    val explosiveRadius: Float = 0f,
    val armorPiercing: Float = 1.0f,
    val adsZoomFov: Float = 48f,
    val unlockChapter: Int = 1,
    val unlockCost: Int = 0,
    val accentColorHex: Long = 0xFFE89B2D
)

enum class EnemyClass(
    val displayNamePt: String,
    val maxHp: Float,
    val moveSpeed: Float,
    val attackDamage: Float,
    val attackRange: Float,
    val fireCooldown: Float,
    val usesCover: Boolean,
    val armorMultiplier: Float,
    val xpReward: Int,
    val creditReward: Int
) {
    SKITTERER("Rastejador", 65f, 5.4f, 12f, 2.2f, 0.85f, false, 1.0f, 35, 18),
    SPITTER("Atirador Abissal", 95f, 3.2f, 11f, 26f, 1.35f, true, 1.0f, 55, 28),
    JUGGERNAUT("Brutamontes Blindado", 240f, 2.3f, 24f, 14f, 1.85f, false, 0.55f, 120, 65),
    STALKER("Espectro Sombrio", 85f, 5.9f, 18f, 3.0f, 0.95f, false, 1.0f, 80, 42),
    ARTIFICER("Artífice Ácido", 130f, 2.6f, 22f, 32f, 2.6f, true, 0.85f, 95, 50),
    COLOSSUS_BOSS("Colosso do Abismo", 1400f, 2.4f, 28f, 34f, 1.4f, false, 0.65f, 600, 350)
}

enum class DifficultyLevel(
    val labelPt: String,
    val enemyHpMult: Float,
    val enemyDamageMult: Float,
    val rewardMult: Float
) {
    RECRUIT("Recruta", 0.80f, 0.72f, 0.9f),
    VETERAN("Veterano", 1.0f, 1.0f, 1.0f),
    FRONTIER("Fronteira", 1.35f, 1.35f, 1.35f);

    companion object {
        fun fromRaw(raw: String): DifficultyLevel =
            entries.firstOrNull { it.name == raw } ?: VETERAN
    }
}

enum class CosmeticSlot(val labelPt: String) {
    ARMOR("Armadura"),
    VISOR("Visor Tático"),
    WEAPON_CAMO("Camuflagem")
}

data class CosmeticItem(
    val id: String,
    val name: String,
    val slot: CosmeticSlot,
    val description: String,
    val costCredits: Int,
    val primaryRgb: FloatArray,
    val accentRgb: FloatArray
)

data class AchievementSpec(
    val id: String,
    val title: String,
    val description: String,
    val rewardCredits: Int
)

data class RadioDialogue(
    val speaker: String,
    val role: String,
    val text: String,
    val durationSec: Float = 5.5f
)

data class ChapterBiomePalette(
    val skyRgb: FloatArray,
    val fogRgb: FloatArray,
    val floorRgb: FloatArray,
    val wallRgb: FloatArray,
    val coverRgb: FloatArray,
    val accentGlowRgb: FloatArray,
    val fogDensity: Float
)

data class ChapterSpec(
    val chapterNumber: Int,
    val code: String,
    val title: String,
    val locationLabel: String,
    val synopsis: String,
    val briefingQuote: String,
    val unlockWeaponId: String?,
    val completionXp: Int,
    val completionCredits: Int,
    val biome: ChapterBiomePalette,
    val introDialogues: List<RadioDialogue>,
    val midDialogues: List<RadioDialogue>,
    val outroDialogue: RadioDialogue
)

object GameCatalog {

    val weapons: List<WeaponSpec> = listOf(
        WeaponSpec(
            id = "vx9_pistol",
            name = "VX-9 Sentinela",
            category = WeaponCategory.PISTOL,
            description = "Pistola tática semiautomática de alta confiabilidade e recarga relâmpago.",
            baseDamage = 28f,
            fireRateRpm = 330f,
            baseMagSize = 14,
            maxReserveAmmo = 140,
            baseReloadSec = 1.25f,
            recoilKick = 0.55f,
            spreadDeg = 1.2f,
            rangeMeters = 45f,
            adsZoomFov = 50f,
            unlockChapter = 1,
            unlockCost = 0,
            accentColorHex = 0xFF94A3B8
        ),
        WeaponSpec(
            id = "m47_rifle",
            name = "M47 Vanguarda",
            category = WeaponCategory.ASSAULT_RIFLE,
            description = "Rifle padrão da Vanguarda 7. Equilíbrio perfeito entre precisão em cobertura e fogo contínuo.",
            baseDamage = 24f,
            fireRateRpm = 600f,
            baseMagSize = 32,
            maxReserveAmmo = 224,
            baseReloadSec = 1.85f,
            recoilKick = 0.65f,
            spreadDeg = 1.6f,
            rangeMeters = 62f,
            adsZoomFov = 46f,
            unlockChapter = 1,
            unlockCost = 0,
            accentColorHex = 0xFFE89B2D
        ),
        WeaponSpec(
            id = "krag12_shotgun",
            name = "Krag-12 Quebra-Ossos",
            category = WeaponCategory.SHOTGUN,
            description = "Escopeta tática de 6 projéteis por disparo. Devastadora contra Rastejadores e flanqueadores.",
            baseDamage = 19f,
            fireRateRpm = 105f,
            baseMagSize = 8,
            maxReserveAmmo = 64,
            baseReloadSec = 2.15f,
            recoilKick = 1.95f,
            spreadDeg = 6.2f,
            pellets = 6,
            rangeMeters = 24f,
            adsZoomFov = 52f,
            unlockChapter = 1,
            unlockCost = 180,
            accentColorHex = 0xFFF97316
        ),
        WeaponSpec(
            id = "longshot_sr4",
            name = "Longshot SR-4",
            category = WeaponCategory.SNIPER,
            description = "Rifle de precisão antimaterial com mira telescópica e multiplicador crítico brutal na cabeça.",
            baseDamage = 115f,
            fireRateRpm = 65f,
            baseMagSize = 5,
            maxReserveAmmo = 35,
            baseReloadSec = 2.4f,
            recoilKick = 2.4f,
            spreadDeg = 0.25f,
            rangeMeters = 95f,
            armorPiercing = 1.35f,
            adsZoomFov = 28f,
            unlockChapter = 2,
            unlockCost = 320,
            accentColorHex = 0xFF38BDF8
        ),
        WeaponSpec(
            id = "vulcan_m80",
            name = "Vulcan M-80",
            category = WeaponCategory.HEAVY_MG,
            description = "Metralhadora pesada rotativa de supressão. Pente massivo para conter ondas abissais.",
            baseDamage = 21f,
            fireRateRpm = 820f,
            baseMagSize = 80,
            maxReserveAmmo = 320,
            baseReloadSec = 3.1f,
            recoilKick = 0.92f,
            spreadDeg = 2.8f,
            rangeMeters = 58f,
            armorPiercing = 1.1f,
            adsZoomFov = 50f,
            unlockChapter = 2,
            unlockCost = 420,
            accentColorHex = 0xFFEAB308
        ),
        WeaponSpec(
            id = "mgl6_launcher",
            name = "Lança-Granadas MGL-6",
            category = WeaponCategory.EXPLOSIVE,
            description = "Tambor rotativo de granadas de fragmentação 40mm. Destrói grupos protegidos e barreiras.",
            baseDamage = 135f,
            fireRateRpm = 80f,
            baseMagSize = 6,
            maxReserveAmmo = 30,
            baseReloadSec = 2.85f,
            recoilKick = 2.2f,
            spreadDeg = 1.8f,
            rangeMeters = 52f,
            explosiveRadius = 5.5f,
            armorPiercing = 1.4f,
            adsZoomFov = 50f,
            unlockChapter = 3,
            unlockCost = 540,
            accentColorHex = 0xFFE13D3D
        ),
        WeaponSpec(
            id = "aegis_plasma",
            name = "Canhão de Plasma Aegis-X",
            category = WeaponCategory.EXPERIMENTAL,
            description = "Protótipo do Laboratório Setor Zero. Feixes de plasma superaquecido perfuram blindagem do Colosso.",
            baseDamage = 64f,
            fireRateRpm = 240f,
            baseMagSize = 20,
            maxReserveAmmo = 120,
            baseReloadSec = 2.2f,
            recoilKick = 1.15f,
            spreadDeg = 0.7f,
            rangeMeters = 75f,
            explosiveRadius = 2.0f,
            armorPiercing = 1.65f,
            adsZoomFov = 42f,
            unlockChapter = 4,
            unlockCost = 700,
            accentColorHex = 0xFF22D3EE
        )
    )

    fun weaponById(id: String): WeaponSpec = weapons.firstOrNull { it.id == id } ?: weapons[1]

    fun effectiveDamage(spec: WeaponSpec, level: Int): Float = spec.baseDamage * (1f + level.coerceIn(0, 5) * 0.12f)
    fun effectiveMagSize(spec: WeaponSpec, level: Int): Int =
        (spec.baseMagSize * (1f + level.coerceIn(0, 5) * 0.14f)).toInt().coerceAtLeast(spec.baseMagSize + level)
    fun effectiveReloadSec(spec: WeaponSpec, level: Int): Float =
        (spec.baseReloadSec * (1f - level.coerceIn(0, 5) * 0.08f)).coerceAtLeast(0.65f)
    fun effectiveRecoil(spec: WeaponSpec, level: Int): Float =
        (spec.recoilKick * (1f - level.coerceIn(0, 5) * 0.10f)).coerceAtLeast(0.2f)
    fun upgradeCost(currentLevel: Int): Int = 120 + currentLevel * 110

    val cosmetics: List<CosmeticItem> = listOf(
        // Armor Skins
        CosmeticItem(
            id = "armor_vanguard",
            name = "Aço Vanguarda",
            slot = CosmeticSlot.ARMOR,
            description = "Armadura cinza grafite padrão da Unidade Especial 7.",
            costCredits = 0,
            primaryRgb = floatArrayOf(0.24f, 0.28f, 0.33f),
            accentRgb = floatArrayOf(0.85f, 0.58f, 0.18f)
        ),
        CosmeticItem(
            id = "armor_obsidian",
            name = "Obsidiana Furtiva",
            slot = CosmeticSlot.ARMOR,
            description = "Revestimento de carbono negro para infiltração em túneis abissais.",
            costCredits = 220,
            primaryRgb = floatArrayOf(0.11f, 0.12f, 0.15f),
            accentRgb = floatArrayOf(0.32f, 0.36f, 0.42f)
        ),
        CosmeticItem(
            id = "armor_crimson",
            name = "Guarda Carmesim",
            slot = CosmeticSlot.ARMOR,
            description = "Pintura tática da divisão de assalto pesado da Última Fronteira.",
            costCredits = 340,
            primaryRgb = floatArrayOf(0.45f, 0.13f, 0.14f),
            accentRgb = floatArrayOf(0.92f, 0.64f, 0.20f)
        ),
        CosmeticItem(
            id = "armor_arctic",
            name = "Titânio Polar",
            slot = CosmeticSlot.ARMOR,
            description = "Blindagem cerâmica clara de alta visibilidade térmica.",
            costCredits = 380,
            primaryRgb = floatArrayOf(0.70f, 0.74f, 0.78f),
            accentRgb = floatArrayOf(0.22f, 0.68f, 0.92f)
        ),
        CosmeticItem(
            id = "armor_hazard",
            name = "Contenção Bio-Zero",
            slot = CosmeticSlot.ARMOR,
            description = "Traje reforçado contra esporos e ácido das zonas contaminadas.",
            costCredits = 480,
            primaryRgb = floatArrayOf(0.22f, 0.33f, 0.20f),
            accentRgb = floatArrayOf(0.95f, 0.78f, 0.12f)
        ),
        // Visors
        CosmeticItem(
            id = "visor_cyan",
            name = "Visor Ciano HUD",
            slot = CosmeticSlot.VISOR,
            description = "Óptica tática padrão com realce de cobertura.",
            costCredits = 0,
            primaryRgb = floatArrayOf(0.22f, 0.75f, 0.97f),
            accentRgb = floatArrayOf(0.22f, 0.75f, 0.97f)
        ),
        CosmeticItem(
            id = "visor_amber",
            name = "Visor Âmbar Solar",
            slot = CosmeticSlot.VISOR,
            description = "Filtro térmico dourado para combate sob fumaça densa.",
            costCredits = 160,
            primaryRgb = floatArrayOf(0.95f, 0.64f, 0.18f),
            accentRgb = floatArrayOf(0.95f, 0.64f, 0.18f)
        ),
        CosmeticItem(
            id = "visor_emerald",
            name = "Visor Visão Noturna",
            slot = CosmeticSlot.VISOR,
            description = "Amplificação fosforescente esmeralda para operações subterrâneas.",
            costCredits = 190,
            primaryRgb = floatArrayOf(0.16f, 0.88f, 0.42f),
            accentRgb = floatArrayOf(0.16f, 0.88f, 0.42f)
        ),
        CosmeticItem(
            id = "visor_crimson",
            name = "Visor Predador",
            slot = CosmeticSlot.VISOR,
            description = "Rastreamento infravermelho carmesim de alta agressividade.",
            costCredits = 240,
            primaryRgb = floatArrayOf(0.95f, 0.22f, 0.24f),
            accentRgb = floatArrayOf(0.95f, 0.22f, 0.24f)
        ),
        // Weapon Camos
        CosmeticItem(
            id = "camo_matte",
            name = "Preto Fosco Militar",
            slot = CosmeticSlot.WEAPON_CAMO,
            description = "Acabamento antirreflexo de fábrica.",
            costCredits = 0,
            primaryRgb = floatArrayOf(0.18f, 0.20f, 0.23f),
            accentRgb = floatArrayOf(0.45f, 0.48f, 0.52f)
        ),
        CosmeticItem(
            id = "camo_desert",
            name = "Areia Tática",
            slot = CosmeticSlot.WEAPON_CAMO,
            description = "Pintura fosca ocre de operações urbanas em ruínas.",
            costCredits = 180,
            primaryRgb = floatArrayOf(0.55f, 0.47f, 0.34f),
            accentRgb = floatArrayOf(0.28f, 0.24f, 0.18f)
        ),
        CosmeticItem(
            id = "camo_amber_forged",
            name = "Forja da Fronteira",
            slot = CosmeticSlot.WEAPON_CAMO,
            description = "Chassi escurecido com trilhos em liga de âmbar incandescente.",
            costCredits = 320,
            primaryRgb = floatArrayOf(0.16f, 0.16f, 0.18f),
            accentRgb = floatArrayOf(0.92f, 0.60f, 0.15f)
        ),
        CosmeticItem(
            id = "camo_aegis",
            name = "Pulso Aegis",
            slot = CosmeticSlot.WEAPON_CAMO,
            description = "Revestimento experimental com filamentos energizados ciano.",
            costCredits = 420,
            primaryRgb = floatArrayOf(0.14f, 0.24f, 0.32f),
            accentRgb = floatArrayOf(0.18f, 0.86f, 0.96f)
        )
    )

    fun cosmeticById(id: String): CosmeticItem = cosmetics.firstOrNull { it.id == id } ?: cosmetics.first()

    val achievements: List<AchievementSpec> = listOf(
        AchievementSpec("ach_first_blood", "Primeiro Contato", "Elimine sua primeira criatura Abissal.", 75),
        AchievementSpec("ach_cover_master", "Tática de Trincheira", "Elimine 15 inimigos disparando em cobertura.", 150),
        AchievementSpec("ach_sharpshooter", "Atirador de Elite", "Consiga 15 tiros críticos na cabeça.", 175),
        AchievementSpec("ach_ch1_clear", "Sobrevivente da Queda", "Conclua a Missão 01 — A Queda.", 120),
        AchievementSpec("ach_ch2_clear", "Retomada Militar", "Conclua a Missão 02 — Setor Militar.", 160),
        AchievementSpec("ach_ch3_clear", "Nas Profundezas", "Conclua a Missão 03 — Sob o Solo.", 200),
        AchievementSpec("ach_ch4_clear", "Verdade Oculta", "Conclua a Missão 04 — A Origem.", 240),
        AchievementSpec("ach_boss_slayer", "Caçador de Titãs", "Derrote o Colosso do Abismo na Missão 05.", 400),
        AchievementSpec("ach_arsenal_pro", "Armeiro da Vanguarda", "Desbloqueie 4 ou mais armas no Arsenal.", 180),
        AchievementSpec("ach_veteran_50", "Muralha de Aço", "Alcance 50 eliminações acumuladas na campanha.", 220)
    )

    val chapters: List<ChapterSpec> = listOf(
        ChapterSpec(
            chapterNumber = 1,
            code = "MISSÃO 01",
            title = "A QUEDA",
            locationLabel = "Cidade Destruída & Posto de Evacuação",
            synopsis = "Fendas sísmicas abriram o centro metropolitano. O Sgt. Lucas Varga chega à zona de colapso para resgatar sobreviventes da Base Humana e conter a primeira vaga Abissal.",
            briefingQuote = "\"Use cada mureta como escudo, Varga. Em campo aberto, os Rastejadores não dão segunda chance.\"",
            unlockWeaponId = "krag12_shotgun",
            completionXp = 320,
            completionCredits = 220,
            biome = ChapterBiomePalette(
                skyRgb = floatArrayOf(0.08f, 0.10f, 0.14f),
                fogRgb = floatArrayOf(0.11f, 0.13f, 0.17f),
                floorRgb = floatArrayOf(0.20f, 0.21f, 0.23f),
                wallRgb = floatArrayOf(0.28f, 0.29f, 0.32f),
                coverRgb = floatArrayOf(0.36f, 0.35f, 0.33f),
                accentGlowRgb = floatArrayOf(0.95f, 0.45f, 0.12f),
                fogDensity = 0.017f
            ),
            introDialogues = listOf(
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Varga, sensores confirmam fendas ativas na Avenida Central. Use as barreiras de concreto como cobertura!"),
                RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "Copiado, Sato. Estou vendo sobreviventes perto do posto avançado. Avançando sob fogo.")
            ),
            midDialogues = listOf(
                RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Bom trabalho no primeiro perímetro! Ative o terminal de evacuação e prepare-se para reforços hostis.")
            ),
            outroDialogue = RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Sinal de evacuação confirmado! Mas detectamos movimentação massiva no Setor Militar abandonado.")
        ),
        ChapterSpec(
            chapterNumber = 2,
            code = "MISSÃO 02",
            title = "SETOR MILITAR",
            locationLabel = "Instalação Militar & Complexo Industrial",
            synopsis = "A base blindada do Comando Sul caiu em silêncio há 48 horas. Infiltre-se no pátio industrial, recupere os códigos de defesa e neutralize os Brutamontes Blindados.",
            briefingQuote = "\"Os Brutamontes absorvem tiros no peito. Mire na cabeça ou use barris explosivos para quebrar a carapaça.\"",
            unlockWeaponId = "longshot_sr4",
            completionXp = 440,
            completionCredits = 300,
            biome = ChapterBiomePalette(
                skyRgb = floatArrayOf(0.10f, 0.09f, 0.08f),
                fogRgb = floatArrayOf(0.15f, 0.13f, 0.11f),
                floorRgb = floatArrayOf(0.22f, 0.22f, 0.21f),
                wallRgb = floatArrayOf(0.31f, 0.28f, 0.25f),
                coverRgb = floatArrayOf(0.40f, 0.34f, 0.24f),
                accentGlowRgb = floatArrayOf(0.96f, 0.65f, 0.16f),
                fogDensity = 0.016f
            ),
            introDialogues = listOf(
                RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Esta instalação guarda o arsenal pesado da fronteira. Os Abissais montaram emboscadas entre os contêineres."),
                RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "Rifle pronto. Vou limpar o pátio industrial e reativar os geradores do setor.")
            ),
            midDialogues = listOf(
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Alerta! Brutamontes Blindado e Artífice Ácido entrando pelo portão norte. Troque de cobertura se o ácido cair!")
            ),
            outroDialogue = RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Códigos recuperados! As leituras sísmicas apontam um túnel colossal logo abaixo da fundição.")
        ),
        ChapterSpec(
            chapterNumber = 3,
            code = "MISSÃO 03",
            title = "SOB O SOLO",
            locationLabel = "Túneis Subterrâneos",
            synopsis = "Descendo pelas galerias escavadas pelas criaturas, a escuridão esconde Espectros Sombrios e ninhos bioluminescentes que conectam toda a cidade.",
            briefingQuote = "\"Eles não são invasores do espaço, Varga... essas estruturas sob a crosta são muito mais antigas.\"",
            unlockWeaponId = "mgl6_launcher",
            completionXp = 560,
            completionCredits = 380,
            biome = ChapterBiomePalette(
                skyRgb = floatArrayOf(0.04f, 0.06f, 0.09f),
                fogRgb = floatArrayOf(0.06f, 0.09f, 0.13f),
                floorRgb = floatArrayOf(0.15f, 0.17f, 0.21f),
                wallRgb = floatArrayOf(0.19f, 0.23f, 0.28f),
                coverRgb = floatArrayOf(0.26f, 0.30f, 0.35f),
                accentGlowRgb = floatArrayOf(0.18f, 0.82f, 0.92f),
                fogDensity = 0.022f
            ),
            introDialogues = listOf(
                RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "Visor em modo subterrâneo. Estas paredes não são rocha natural... há condutos metálicos aqui embaixo."),
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Cuidado com Espectros Sombrios flanqueando pelas laterais. Mantenha a retaguarda protegida!")
            ),
            midDialogues = listOf(
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Descobri o destino do túnel: ele leva direto ao antigo Laboratório Setor Zero, selado há vinte anos!")
            ),
            outroDialogue = RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "Encontrei a comporta blindada do laboratório. Entrando agora — precisamos saber a origem disso.")
        ),
        ChapterSpec(
            chapterNumber = 4,
            code = "MISSÃO 04",
            title = "A ORIGEM",
            locationLabel = "Laboratório Secreto & Região Contaminada",
            synopsis = "Dentro do complexo científico contaminado, registros confidenciais revelam o projeto que despertou a colmeia subterrânea — e o protótipo Aegis-X criado para detê-la.",
            briefingQuote = "\"O Projeto Fronteira perfurou o manto em busca de energia geotérmica... e abriu a jaula dos Abissais.\"",
            unlockWeaponId = "aegis_plasma",
            completionXp = 680,
            completionCredits = 480,
            biome = ChapterBiomePalette(
                skyRgb = floatArrayOf(0.05f, 0.11f, 0.08f),
                fogRgb = floatArrayOf(0.08f, 0.16f, 0.11f),
                floorRgb = floatArrayOf(0.18f, 0.22f, 0.20f),
                wallRgb = floatArrayOf(0.24f, 0.30f, 0.28f),
                coverRgb = floatArrayOf(0.32f, 0.38f, 0.35f),
                accentGlowRgb = floatArrayOf(0.22f, 0.92f, 0.45f),
                fogDensity = 0.019f
            ),
            introDialogues = listOf(
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "A atmosfera está saturada de esporos tóxicos, mas seu traje suporta. Baixe os arquivos do núcleo central!"),
                RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Os cientistas desenvolveram o Canhão de Plasma Aegis-X antes da queda. Recupere os dados a qualquer custo.")
            ),
            midDialogues = listOf(
                RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "Arquivos decodificados! Os Abissais obedecem a uma entidade alfa na Fenda Central. Se cair, a invasão para.")
            ),
            outroDialogue = RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Aegis-X liberado no Arsenal! Prepare sua melhor carga, Varga — a Última Fronteira nos espera.")
        ),
        ChapterSpec(
            chapterNumber = 5,
            code = "MISSÃO 05",
            title = "ÚLTIMA FRONTEIRA",
            locationLabel = "Fenda Central — Arena do Colosso",
            synopsis = "Na borda da cratera vulcânica que ameaça engolir a última cidade humana, o Sgt. Lucas Varga encara o titânico Colosso do Abismo em uma batalha decisiva de três fases.",
            briefingQuote = "\"Mire no núcleo brilhante no peito quando ele recarregar. Hoje a humanidade recupera a superfície.\"",
            unlockWeaponId = "vulcan_m80",
            completionXp = 1000,
            completionCredits = 750,
            biome = ChapterBiomePalette(
                skyRgb = floatArrayOf(0.14f, 0.05f, 0.04f),
                fogRgb = floatArrayOf(0.19f, 0.07f, 0.05f),
                floorRgb = floatArrayOf(0.19f, 0.16f, 0.16f),
                wallRgb = floatArrayOf(0.26f, 0.18f, 0.16f),
                coverRgb = floatArrayOf(0.34f, 0.24f, 0.20f),
                accentGlowRgb = floatArrayOf(1.0f, 0.28f, 0.12f),
                fogDensity = 0.014f
            ),
            introDialogues = listOf(
                RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Tremor escala 9! O Colosso do Abismo está emergindo da Fenda Central. Todos os esquadrões, fogo concentrado!"),
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Varga, a blindagem dele tem três estágios. Use as pilastras reforçadas como cobertura e atinja o núcleo!")
            ),
            midDialogues = listOf(
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "A carapaça rachou! O Colosso entrou em sobrecarga e está chamando Rastejadores — não perca a cobertura!")
            ),
            outroDialogue = RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "Colosso neutralizado. A fenda está colapsando... a Última Fronteira resistiu. Missão cumprida.")
        )
    )

    fun chapterByNumber(num: Int): ChapterSpec = chapters.firstOrNull { it.chapterNumber == num } ?: chapters.first()

    fun xpRequiredForLevel(level: Int): Int = 250 + (level - 1) * 180

    fun computeLevelFromXp(xp: Int): Int {
        var lvl = 1
        var remaining = xp.coerceAtLeast(0)
        while (lvl < 100) {
            val needed = xpRequiredForLevel(lvl)
            if (remaining >= needed) {
                remaining -= needed
                lvl++
            } else {
                break
            }
        }
        return lvl
    }
}
