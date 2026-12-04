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
    COLOSSUS_BOSS("Colosso do Abismo", 1400f, 2.4f, 28f, 34f, 1.4f, false, 0.65f, 600, 350),
    LEVIATHAN_BOSS("Matriarca Leviatã", 1650f, 3.1f, 30f, 38f, 1.25f, false, 0.72f, 750, 450)
}

enum class WeatherType(val labelPt: String) {
    RAIN("Chuva Tática"),
    STORM_RAIN("Tempestade Orbital"),
    SPORES("Esporos Bioluminescentes"),
    ASH_EMBERS("Cinzas e Brasas")
}

data class HordeArenaSpec(
    val id: String,
    val name: String,
    val location: String,
    val description: String,
    val chapterBlueprint: Int
)

enum class HordeShopItemType {
    AMMO_REFILL,
    MEDKIT_SHIELD,
    SENTRY_TURRET,
    DAMAGE_OVERCHARGE,
    REVIVE_ALLY
}

data class HordeShopItem(
    val type: HordeShopItemType,
    val title: String,
    val description: String,
    val scrapCost: Int
)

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
    val fogDensity: Float,
    val weather: WeatherType = WeatherType.RAIN,
    val wetness: Float = 0.35f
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
        AchievementSpec("ach_veteran_50", "Muralha de Aço", "Alcance 50 eliminações acumuladas na campanha.", 220),
        AchievementSpec("ach_ch6_clear", "Fogo na Fundição", "Conclua a Missão 06 — Forja Ômega.", 280),
        AchievementSpec("ach_ch7_clear", "Guardião de Atlas", "Conclua a Missão 07 — Cidadela Atlas.", 360),
        AchievementSpec("ach_leviathan_slayer", "Algoz da Matriarca", "Derrote a Matriarca Leviatã na Cidadela Atlas.", 450),
        AchievementSpec("ach_horde_wave5", "Linha Inquebrável", "Sobreviva até a Onda 5 no Modo Horda.", 250),
        AchievementSpec("ach_executioner", "Lâmina da Fronteira", "Realize 5 execuções corpo a corpo em combate.", 200)
    )

    val hordeArenas: List<HordeArenaSpec> = listOf(
        HordeArenaSpec(
            id = "sector_zero",
            name = "Avenida Setor Zero",
            location = "Cidade Destruída",
            description = "Ruínas urbanas sob chuva pesada com trincheiras em zigue-zague e corredores de flanco.",
            chapterBlueprint = 1
        ),
        HordeArenaSpec(
            id = "forge_omega",
            name = "Forja Ômega",
            location = "Complexo Industrial",
            description = "Fundição siderúrgica cercada por canaletas de escória derretida e barris explosivos.",
            chapterBlueprint = 6
        ),
        HordeArenaSpec(
            id = "citadel_atlas",
            name = "Cidadela Atlas",
            location = "Base Humana Central",
            description = "Bastião tático sob tempestade orbital com pilastras defensivas e visão ampla de sniper.",
            chapterBlueprint = 7
        )
    )

    fun hordeArenaById(id: String): HordeArenaSpec = hordeArenas.firstOrNull { it.id == id } ?: hordeArenas.first()

    val hordeShopItems: List<HordeShopItem> = listOf(
        HordeShopItem(HordeShopItemType.AMMO_REFILL, "Caixa de Munição", "Recarrega 100% da reserva e +3 granadas", 70),
        HordeShopItem(HordeShopItemType.MEDKIT_SHIELD, "Bio-Gel + Escudo", "Restaura 100% da vida e sobrecarrega escudo", 85),
        HordeShopItem(HordeShopItemType.SENTRY_TURRET, "Torre Sentinela 3D", "Instala torre automática defensiva na arena", 180),
        HordeShopItem(HordeShopItemType.DAMAGE_OVERCHARGE, "Sobrecarga +35%", "Bônus de dano tático durante toda a próxima onda", 130),
        HordeShopItem(HordeShopItemType.REVIVE_ALLY, "Suporte Esquadrão", "Reanima/cura o Cabo Reyes e recarrega 2 revives", 110)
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
                fogDensity = 0.017f,
                weather = WeatherType.RAIN,
                wetness = 0.55f
            ),
            introDialogues = listOf(
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Varga, sensores confirmam fendas ativas na Avenida Central. Use as barreiras de concreto como cobertura!"),
                RadioDialogue("CB. MARCUS REYES", "ESQUADRÃO 7", "Estou na sua retaguarda, Sargento! Se você cair, eu cubro e te levanto — vamos limpar esta avenida.")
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
            locationLabel = "Instalação Militar Abandonada",
            synopsis = "A base blindada do Comando Sul caiu em silêncio há 48 horas. Infiltre-se no pátio militar, recupere os códigos de defesa e neutralize os Brutamontes Blindados.",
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
                fogDensity = 0.016f,
                weather = WeatherType.RAIN,
                wetness = 0.45f
            ),
            introDialogues = listOf(
                RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Esta instalação guarda o arsenal pesado da fronteira. Os Abissais montaram emboscadas entre os contêineres."),
                RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "Rifle pronto. Reyes, faça fogo de supressão pela esquerda enquanto avanço nas coberturas.")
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
                fogDensity = 0.022f,
                weather = WeatherType.SPORES,
                wetness = 0.30f
            ),
            introDialogues = listOf(
                RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "Visor em modo subterrâneo. Estas paredes não são rocha natural... há condutos metálicos aqui embaixo."),
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Cuidado com Espectros Sombrios flanqueando pelas laterais. Use a lâmina tática se fecharem distância!")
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
                fogDensity = 0.019f,
                weather = WeatherType.SPORES,
                wetness = 0.25f
            ),
            introDialogues = listOf(
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "A atmosfera está saturada de esporos tóxicos, mas seu traje suporta. Baixe os arquivos do núcleo central!"),
                RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Os cientistas desenvolveram o Canhão de Plasma Aegis-X antes da queda. Recupere os dados a qualquer custo.")
            ),
            midDialogues = listOf(
                RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "Arquivos decodificados! Os Abissais obedecem a entidades alfa na Fenda Central. Precisamos cortar a cabeça da colmeia.")
            ),
            outroDialogue = RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Aegis-X liberado no Arsenal! Prepare sua melhor carga, Varga — o Colosso emergiu na Fenda Central.")
        ),
        ChapterSpec(
            chapterNumber = 5,
            code = "MISSÃO 05",
            title = "ÚLTIMA FRONTEIRA",
            locationLabel = "Fenda Central — Arena do Colosso",
            synopsis = "Na borda da cratera vulcânica que ameaça engolir a última região livre, Varga e Reyes encaram o titânico Colosso do Abismo em uma batalha decisiva de três fases.",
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
                fogDensity = 0.014f,
                weather = WeatherType.ASH_EMBERS,
                wetness = 0.15f
            ),
            introDialogues = listOf(
                RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Tremor escala 9! O Colosso do Abismo está emergindo da Fenda Central. Todos os esquadrões, fogo concentrado!"),
                RadioDialogue("CB. MARCUS REYES", "ESQUADRÃO 7", "Que criatura colossal! Use as pilastras reforçadas e dispare no núcleo quando a blindagem abrir!")
            ),
            midDialogues = listOf(
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "A carapaça rachou! O Colosso entrou em sobrecarga e está chamando Rastejadores — não perca a cobertura!")
            ),
            outroDialogue = RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Colosso abatido! Mas espere... sinal energético absurdo detectado no Complexo Industrial Forja Ômega!")
        ),
        ChapterSpec(
            chapterNumber = 6,
            code = "MISSÃO 06",
            title = "FORJA ÔMEGA",
            locationLabel = "Complexo Industrial Siderúrgico",
            synopsis = "Os Abissais tomaram os reatores térmicos da Forja Ômega para incubar uma nova rainha. Sabote os condensadores entre fluxos de metal derretido sob fogo pesado.",
            briefingQuote = "\"O calor da forja alimenta a colmeia. Salte sobre as barreiras, flanqueie e sobrecarregue o reator principal.\"",
            unlockWeaponId = null,
            completionXp = 1150,
            completionCredits = 850,
            biome = ChapterBiomePalette(
                skyRgb = floatArrayOf(0.11f, 0.07f, 0.05f),
                fogRgb = floatArrayOf(0.16f, 0.10f, 0.07f),
                floorRgb = floatArrayOf(0.18f, 0.18f, 0.20f),
                wallRgb = floatArrayOf(0.27f, 0.23f, 0.21f),
                coverRgb = floatArrayOf(0.38f, 0.30f, 0.22f),
                accentGlowRgb = floatArrayOf(1.0f, 0.44f, 0.10f),
                fogDensity = 0.015f,
                weather = WeatherType.ASH_EMBERS,
                wetness = 0.28f
            ),
            introDialogues = listOf(
                RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "Varga, a Forja Ômega virou uma incubadora! A energia térmica está alimentando uma segunda entidade alfa."),
                RadioDialogue("CB. MARCUS REYES", "ESQUADRÃO 7", "Forno ligado no máximo por aqui. Fique atento aos barris de combustível industrial — ótimo para limpar grupos.")
            ),
            midDialogues = listOf(
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Reator sobrecarregado! Os alarmes atraíram a guarda pesada da colmeia. Aguente firme até a comporta abrir!")
            ),
            outroDialogue = RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "ALERTA MÁXIMO! A criatura escapou da forja e está atacando a Base Humana Cidadela Atlas! Retorno imediato!")
        ),
        ChapterSpec(
            chapterNumber = 7,
            code = "MISSÃO 07",
            title = "CIDADELA ATLAS",
            locationLabel = "Base Humana — Defesa Final",
            synopsis = "Sob tempestade orbital no coração da última fortaleza humana, Varga e Reyes enfrentam o cerco definitivo e a terrível Matriarca Leviatã para selar o destino da Terra.",
            briefingQuote = "\"Não há para onde recuar. A Cidadela Atlas é tudo o que resta — derrube a Matriarca Leviatã!\"",
            unlockWeaponId = null,
            completionXp = 1500,
            completionCredits = 1200,
            biome = ChapterBiomePalette(
                skyRgb = floatArrayOf(0.05f, 0.08f, 0.13f),
                fogRgb = floatArrayOf(0.08f, 0.12f, 0.19f),
                floorRgb = floatArrayOf(0.19f, 0.21f, 0.25f),
                wallRgb = floatArrayOf(0.25f, 0.29f, 0.36f),
                coverRgb = floatArrayOf(0.33f, 0.37f, 0.43f),
                accentGlowRgb = floatArrayOf(0.68f, 0.22f, 0.98f),
                fogDensity = 0.015f,
                weather = WeatherType.STORM_RAIN,
                wetness = 0.72f
            ),
            introDialogues = listOf(
                RadioDialogue("CPT. HENRIQUE DORIA", "COMANDO", "A muralha externa da Cidadela Atlas foi rompida! Todos os combatentes ao pátio central imediatamente!"),
                RadioDialogue("ESP. MARINA SATO", "INTELIGÊNCIA", "Detecto assinatura bio-psiônica classe Ômega: a Matriarca Leviatã! Ela coordena toda a enxameação Abissal!")
            ),
            midDialogues = listOf(
                RadioDialogue("CB. MARCUS REYES", "ESQUADRÃO 7", "Ela abriu as asas de energia! Use cobertura contra o feixe psiônico e acerte a coroa luminosa dela!")
            ),
            outroDialogue = RadioDialogue("SGT. LUCAS VARGA", "VANGUARDA 7", "A Matriarca caiu... os sinais da colmeia estão se apagando por todo o planeta. A Cidadela Atlas está de pé.")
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
