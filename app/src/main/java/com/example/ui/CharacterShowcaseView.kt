package com.example.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.EnemyClass
import com.example.data.GameCatalog
import com.example.data.PlayerProfile
import com.example.data.WeaponCategory
import com.example.engine.EnemyCharacterRenderer
import com.example.engine.EnemyEntity
import com.example.engine.MatrixTransformStack
import com.example.engine.MeshLibrary
import com.example.engine.PbrDynamicLight
import com.example.engine.PbrMaterialSystem
import com.example.engine.PlayerAnimState
import com.example.engine.ShaderProgram
import com.example.engine.SoldierCharacterRenderer
import com.example.engine.TextureManager
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.CrimsonImpact
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

@DrawableRes
fun resolveCharacterPortraitRes(speakerName: String): Int {
    val upper = speakerName.uppercase()
    return when {
        upper.contains("REYES") -> R.drawable.img_portrait_reyes_1796407890350
        upper.contains("DORIA") -> R.drawable.img_portrait_doria_1796407892040
        upper.contains("SATO") -> R.drawable.img_portrait_sato_1796407889079
        else -> R.drawable.img_portrait_varga_1796407890157
    }
}

@Composable
fun rememberSafeDrawablePainter(@DrawableRes resId: Int, maxDimPx: Int = 1280): Painter? {
    val context = LocalContext.current
    return remember(resId, maxDimPx) {
        runCatching {
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                inScaled = false
            }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxSide / (sample * 2) >= maxDimPx) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = sample
            }
            val bmp = BitmapFactory.decodeResource(context.resources, resId, opts)
            bmp?.let { BitmapPainter(it.asImageBitmap()) }
        }.getOrNull()
    }
}

@Composable
fun CharacterPortraitAvatar(
    speaker: String,
    size: Dp = 52.dp,
    accent: Color = HudCyan,
    showLiveDot: Boolean = true,
    modifier: Modifier = Modifier
) {
    val resId = resolveCharacterPortraitRes(speaker)
    val portraitPainter = rememberSafeDrawablePainter(resId, maxDimPx = 384)
    Box(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.extraSmall)
            .border(1.5.dp, accent, MaterialTheme.shapes.extraSmall)
            .background(AbyssalGraphite)
    ) {
        if (portraitPainter != null) {
            Image(
                painter = portraitPainter,
                contentDescription = "Retrato tático de $speaker",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (showLiveDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(7.dp)
                    .background(ShieldEmerald, CircleShape)
            )
        }
    }
}

private enum class ShowcaseSubject(val shortLabel: String, val displayName: String, val subtitle: String) {
    VARGA("VARGA", "SGT. LUCAS VARGA", "Forças Especiais • Colete Kevlar 4K"),
    REYES("REYES", "CB. MARCUS REYES", "Reconhecimento • Capacete FAST"),
    ABYSSAL("ABISSAL", "BRUTAMONTE ABISSAL", "Anatomia Orgânica 4K + SSS")
}

private class ShowcaseVisualState {
    @Volatile var armorRgb: FloatArray = floatArrayOf(0.28f, 0.34f, 0.42f)
    @Volatile var accentRgb: FloatArray = floatArrayOf(0.88f, 0.58f, 0.16f)
    @Volatile var visorRgb: FloatArray = floatArrayOf(0.22f, 0.85f, 1.0f)
    @Volatile var camoRgb: FloatArray = floatArrayOf(0.22f, 0.25f, 0.30f)
    @Volatile var camoAccentRgb: FloatArray = floatArrayOf(0.88f, 0.58f, 0.16f)
    @Volatile var weaponCategory: WeaponCategory = WeaponCategory.ASSAULT_RIFLE
    @Volatile var subject: ShowcaseSubject = ShowcaseSubject.VARGA
    @Volatile var lightingPresetIdx: Int = 0
    @Volatile var autoRotate: Boolean = true
    @Volatile var userYawDeg: Float = 158f
}

private class CharacterShowcaseGLRenderer(
    private val context: Context,
    private val state: ShowcaseVisualState
) : GLSurfaceView.Renderer {

    private val shader = ShaderProgram()
    private val meshes = MeshLibrary()
    private val textures = TextureManager()
    private val soldierRenderer = SoldierCharacterRenderer(shader, meshes, textures)
    private val enemyRenderer = EnemyCharacterRenderer(shader, meshes, textures)
    private val xf = MatrixTransformStack()
    private val showcaseLights = Array(ShaderProgram.MAX_DYNAMIC_LIGHTS) { PbrDynamicLight() }

    private val showcaseMonster = EnemyEntity(
        id = 999,
        archetype = EnemyClass.JUGGERNAUT,
        x = 0f,
        y = 0.01f,
        z = 0f,
        spawnX = 0f,
        spawnZ = 0f,
        hp = 400f,
        maxHp = 400f
    )

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private var width = 640
    private var height = 640
    private var lastNanos = 0L
    private var elapsed = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.055f, 0.075f, 0.105f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        shader.compile()
        meshes.init()
        textures.init(context)
        lastNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        GLES30.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastNanos = now
        elapsed += dt

        if (state.autoRotate) {
            state.userYawDeg = (state.userYawDeg + dt * 24f) % 360f
        }

        val presets = PbrMaterialSystem.showcaseLightingPresets
        val env = presets[state.lightingPresetIdx.coerceIn(0, presets.lastIndex)]

        GLES30.glClearColor(env.clearSkyColor[0], env.clearSkyColor[1], env.clearSkyColor[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        shader.use()

        val aspect = width.toFloat() / height.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.1f, 30f)
        val isAbyssal = state.subject == ShowcaseSubject.ABYSSAL
        val camX = 0f
        val camY = if (isAbyssal) 1.62f else 1.38f
        val camZ = if (isAbyssal) 4.10f else 3.25f
        val targetY = if (isAbyssal) 1.24f else 1.02f
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, targetY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Apply Full Cook-Torrance PBR Environment IBL Profile
        shader.applyEnvironmentLighting(env, camX, camY, camZ, elapsed, rimScale = 1.05f)

        // Dynamic orbiting studio/biome point lights so specular glints sweep across beveled steel & chitin!
        val orbitAngle = elapsed * 0.95f
        val rimPulse = 0.88f + 0.16f * sin(elapsed * 2.6f)
        val accentR = when (state.subject) {
            ShowcaseSubject.REYES -> 0.18f
            ShowcaseSubject.ABYSSAL -> 1.0f
            ShowcaseSubject.VARGA -> env.envHorizonColor[0].coerceAtLeast(0.45f)
        }
        val accentG = when (state.subject) {
            ShowcaseSubject.REYES -> 0.88f
            ShowcaseSubject.ABYSSAL -> 0.34f
            ShowcaseSubject.VARGA -> env.envHorizonColor[1].coerceAtLeast(0.36f)
        }
        val accentB = when (state.subject) {
            ShowcaseSubject.REYES -> 1.0f
            ShowcaseSubject.ABYSSAL -> 0.14f
            ShowcaseSubject.VARGA -> env.envHorizonColor[2].coerceAtLeast(0.32f)
        }

        // Light 0: Orbiting dynamic specular key sweeps across armor bevels & chitin ribs
        showcaseLights[0].set(
            cos(orbitAngle) * 2.4f, 2.35f, sin(orbitAngle) * 2.4f,
            env.keyColor[0], env.keyColor[1], env.keyColor[2], 0.95f
        )
        // Light 1: Back-left atmospheric rim accent
        showcaseLights[1].set(
            -1.8f, 2.0f, -1.6f,
            accentR, accentG, accentB, 1.15f * rimPulse
        )
        // Light 2: Low pedestal bounce light (illuminates underside of pauldrons & organic belly SSS!)
        showcaseLights[2].set(
            0.0f, 0.28f, 1.35f,
            env.fillColor[0], env.fillColor[1], env.fillColor[2], 0.82f
        )
        shader.applyDynamicLights(showcaseLights, 3)

        // Subtle overhead inspection spotlight cone
        GLES30.glUniform3f(shader.uSpotPos, 0.75f, 3.8f, 1.8f)
        GLES30.glUniform3f(shader.uSpotDir, -0.20f, -0.88f, -0.42f)
        GLES30.glUniform3f(shader.uSpotColor, 0.90f, 0.95f, 1.05f)

        // Textured Concrete & Steel Tactical Inspection Base
        val pedestalScale = if (isAbyssal) 1.92f else 1.55f
        xf.resetIdentity()
        xf.translate(0f, -0.09f, 0f)
        xf.rotateY(elapsed * 8f)
        xf.drawPart(
            shader, vpMatrix, meshes.cylinder, pedestalScale, 0.14f, pedestalScale,
            0.52f, 0.54f, 0.56f, 1f, 0f, 2, 0.25f, 0.62f, clearcoat = 0.25f,
            textures = textures, texSlot = TextureManager.TEX_ASPHALT,
            texMode = ShaderProgram.TEX_MODE_TRIPLANAR_WORLD, uvScaleX = 0.65f, uvScaleY = 0.65f, texBlend = 0.88f
        )
        xf.translate(0f, 0.075f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.cylinder, pedestalScale * 0.90f, 0.025f, pedestalScale * 0.90f, accentR, accentG, accentB, 0.72f, 0.85f, 6, 0.5f, 0.15f, clearcoat = 1f, textures = textures)

        // Render Live Articulated Subject (Varga / Reyes / Organic Abyssal Juggernaut)
        when (state.subject) {
            ShowcaseSubject.REYES -> {
                soldierRenderer.drawHeavySoldier(
                    vpMatrix = vpMatrix,
                    x = 0f, y = 0.01f, z = 0f,
                    yawDeg = state.userYawDeg,
                    animState = PlayerAnimState.IDLE,
                    animTime = elapsed * 1.4f,
                    weaponCategory = WeaponCategory.ASSAULT_RIFLE,
                    armorRgb = floatArrayOf(0.20f, 0.28f, 0.38f),
                    accentRgb = floatArrayOf(0.16f, 0.68f, 0.88f),
                    visorRgb = floatArrayOf(0.18f, 0.96f, 0.72f),
                    ledRgb = floatArrayOf(0.18f, 0.86f, 1.0f),
                    camoRgb = floatArrayOf(0.18f, 0.21f, 0.26f),
                    camoAccentRgb = floatArrayOf(0.18f, 0.78f, 0.96f),
                    isReconMedic = true,
                    isAiming = false,
                    drawShadow = true
                )
            }
            ShowcaseSubject.ABYSSAL -> {
                showcaseMonster.yawDeg = state.userYawDeg
                showcaseMonster.animTime = elapsed * 1.35f
                enemyRenderer.drawEnemy(vpMatrix, showcaseMonster, drawShadow = true)
            }
            ShowcaseSubject.VARGA -> {
                soldierRenderer.drawHeavySoldier(
                    vpMatrix = vpMatrix,
                    x = 0f, y = 0.01f, z = 0f,
                    yawDeg = state.userYawDeg,
                    animState = PlayerAnimState.IDLE,
                    animTime = elapsed * 1.4f,
                    weaponCategory = state.weaponCategory,
                    armorRgb = state.armorRgb,
                    accentRgb = state.accentRgb,
                    visorRgb = state.visorRgb,
                    ledRgb = state.visorRgb,
                    camoRgb = state.camoRgb,
                    camoAccentRgb = state.camoAccentRgb,
                    isReconMedic = false,
                    isAiming = false,
                    drawShadow = true
                )
            }
        }
    }
}

@Composable
fun CharacterShowcase3DCard(
    profile: PlayerProfile,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val visualState = remember { ShowcaseVisualState() }
    var subject by remember { mutableStateOf(ShowcaseSubject.VARGA) }
    var lightingIdx by remember { mutableIntStateOf(0) }
    var autoRotate by remember { mutableStateOf(true) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    val presets = PbrMaterialSystem.showcaseLightingPresets
    val activeLighting = presets[lightingIdx % presets.size]

    val armorSpec = GameCatalog.cosmeticById(profile.equippedArmorSkinId)
    val visorSpec = GameCatalog.cosmeticById(profile.equippedVisorId)
    val camoSpec = GameCatalog.cosmeticById(profile.equippedWeaponCamoId)
    val primaryWeapon = GameCatalog.weaponById(profile.equippedPrimaryId)

    LaunchedEffect(armorSpec, visorSpec, camoSpec, primaryWeapon, subject, lightingIdx, autoRotate) {
        visualState.armorRgb = armorSpec.primaryRgb
        visualState.accentRgb = armorSpec.accentRgb
        visualState.visorRgb = visorSpec.primaryRgb
        visualState.camoRgb = camoSpec.primaryRgb
        visualState.camoAccentRgb = camoSpec.accentRgb
        visualState.weaponCategory = primaryWeapon.category
        visualState.subject = subject
        visualState.lightingPresetIdx = lightingIdx % presets.size
        visualState.autoRotate = autoRotate
    }

    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accentColor = when (subject) {
        ShowcaseSubject.REYES -> HudCyan
        ShowcaseSubject.ABYSSAL -> CrimsonImpact
        ShowcaseSubject.VARGA -> MilitaryAmber
    }

    Surface(
        color = TacticalSteel,
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.85f)),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.testTag("character_3d_showcase_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Live OpenGL ES 3.0 Cook-Torrance PBR 3D Turntable Surface
            AndroidView(
                factory = { ctx ->
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(3)
                        runCatching { setEGLConfigChooser(8, 8, 8, 8, 16, 0) }
                        preserveEGLContextOnPause = true
                        setRenderer(CharacterShowcaseGLRenderer(ctx, visualState))
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        glViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            autoRotate = false
                            visualState.autoRotate = false
                            visualState.userYawDeg = (visualState.userYawDeg - dragAmount.x * 0.55f) % 360f
                        }
                    }
            )

            // Top Subject Identity Overlay + HD Portrait Mini-Badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (subject != ShowcaseSubject.ABYSSAL) {
                        CharacterPortraitAvatar(
                            speaker = subject.displayName,
                            size = 40.dp,
                            accent = accentColor,
                            showLiveDot = false
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Column {
                        Text(
                            text = subject.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = accentColor
                        )
                        Text(
                            text = if (subject == ShowcaseSubject.VARGA) {
                                "${armorSpec.name} • ${primaryWeapon.name}"
                            } else {
                                subject.subtitle
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }
                }
            }

            // Bottom Interactive PBR Inspection Controls (Subject + Environment Lighting Rig + Auto-Spin)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(AbyssalGraphite.copy(alpha = 0.78f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PBR AO VIVO • LUZ: ${activeLighting.labelPt}",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudCyan
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    FilterChip(
                        selected = subject != ShowcaseSubject.VARGA,
                        onClick = {
                            val values = ShowcaseSubject.entries
                            subject = values[(subject.ordinal + 1) % values.size]
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                text = subject.shortLabel,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor,
                            selectedLabelColor = AbyssalGraphite
                        ),
                        modifier = Modifier.testTag("showcase_toggle_soldier_button")
                    )

                    FilterChip(
                        selected = lightingIdx != 0,
                        onClick = { lightingIdx = (lightingIdx + 1) % presets.size },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.LightMode,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "AMBIENTE",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HudCyan,
                            selectedLabelColor = AbyssalGraphite
                        ),
                        modifier = Modifier.testTag("showcase_cycle_lighting_button")
                    )

                    FilterChip(
                        selected = autoRotate,
                        onClick = { autoRotate = !autoRotate },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Autorenew,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (autoRotate) "360°" else "PAUSA",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MilitaryAmber,
                            selectedLabelColor = AbyssalGraphite
                        ),
                        modifier = Modifier.testTag("showcase_autorotate_button")
                    )
                }
            }
        }
    }
}
