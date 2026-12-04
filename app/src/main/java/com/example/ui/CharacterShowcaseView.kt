package com.example.ui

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
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.GameCatalog
import com.example.data.PlayerProfile
import com.example.data.WeaponCategory
import com.example.engine.MatrixTransformStack
import com.example.engine.MeshLibrary
import com.example.engine.PlayerAnimState
import com.example.engine.ShaderProgram
import com.example.engine.SoldierCharacterRenderer
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.ArmorBorder
import com.example.ui.theme.HudCyan
import com.example.ui.theme.MilitaryAmber
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.TacticalSteel
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sin

@DrawableRes
fun resolveCharacterPortraitRes(speakerName: String): Int {
    val upper = speakerName.uppercase()
    return when {
        upper.contains("REYES") -> R.drawable.img_portrait_reyes_1796392776517
        upper.contains("DORIA") -> R.drawable.img_portrait_doria_1796392775085
        upper.contains("SATO") -> R.drawable.img_portrait_sato_1796392777587
        else -> R.drawable.img_portrait_varga_1796392775104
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
    Box(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.extraSmall)
            .border(1.5.dp, accent, MaterialTheme.shapes.extraSmall)
            .background(AbyssalGraphite)
    ) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = "Retrato tático de $speaker",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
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

private class ShowcaseVisualState {
    @Volatile var armorRgb: FloatArray = floatArrayOf(0.28f, 0.34f, 0.42f)
    @Volatile var accentRgb: FloatArray = floatArrayOf(0.88f, 0.58f, 0.16f)
    @Volatile var visorRgb: FloatArray = floatArrayOf(0.22f, 0.85f, 1.0f)
    @Volatile var camoRgb: FloatArray = floatArrayOf(0.22f, 0.25f, 0.30f)
    @Volatile var camoAccentRgb: FloatArray = floatArrayOf(0.88f, 0.58f, 0.16f)
    @Volatile var weaponCategory: WeaponCategory = WeaponCategory.ASSAULT_RIFLE
    @Volatile var showAllyReyes: Boolean = false
    @Volatile var autoRotate: Boolean = true
    @Volatile var userYawDeg: Float = 158f
}

private class CharacterShowcaseGLRenderer(
    private val state: ShowcaseVisualState
) : GLSurfaceView.Renderer {

    private val shader = ShaderProgram()
    private val meshes = MeshLibrary()
    private val soldierRenderer = SoldierCharacterRenderer(shader, meshes)
    private val xf = MatrixTransformStack()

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

        GLES30.glClearColor(0.055f, 0.075f, 0.11f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        shader.use()

        val aspect = width.toFloat() / height.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.1f, 30f)
        val camX = 0f
        val camY = 1.38f
        val camZ = 3.25f
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, 1.02f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Studio three-point PBR lighting so chamfered steel plates gleam!
        GLES30.glUniform3f(shader.uLightDir, 0.52f, 0.72f, 0.48f)
        GLES30.glUniform3f(shader.uCameraPos, camX, camY, camZ)
        GLES30.glUniform3f(shader.uFogColor, 0.06f, 0.09f, 0.14f)
        GLES30.glUniform1f(shader.uFogDensity, 0.012f)
        GLES30.glUniform1f(shader.uTime, elapsed)
        GLES30.glUniform1f(shader.uWetness, 0.45f)
        GLES30.glUniform1f(shader.uFresnelStrength, 0.78f)

        // Dynamic accent rim light orbiting subtly behind pedestal
        val rimPulse = 0.85f + 0.15f * sin(elapsed * 2.4f)
        val rimR = if (state.showAllyReyes) 0.18f else 0.95f
        val rimG = if (state.showAllyReyes) 0.85f else 0.62f
        val rimB = if (state.showAllyReyes) 1.0f else 0.22f
        GLES30.glUniform3f(shader.uPointLightPos, -1.6f, 2.2f, -1.4f)
        GLES30.glUniform3f(shader.uPointLightColor, rimR * rimPulse, rimG * rimPulse, rimB * rimPulse)

        // Subtle overhead spotlight cone onto the soldier armor
        GLES30.glUniform3f(shader.uSpotPos, 0.8f, 3.8f, 1.8f)
        GLES30.glUniform3f(shader.uSpotDir, -0.22f, -0.88f, -0.42f)
        GLES30.glUniform3f(shader.uSpotColor, 0.85f, 0.92f, 1.0f)

        // Illuminated Tactical Armorer Pedestal
        xf.resetIdentity()
        xf.translate(0f, -0.09f, 0f)
        xf.rotateY(elapsed * 10f)
        xf.drawPart(shader, vpMatrix, meshes.octagonalPlate, 1.55f, 0.14f, 1.55f, 0.14f, 0.18f, 0.24f, 1f, 0f, 4, 0.85f, 0.28f)
        xf.translate(0f, 0.075f, 0f)
        xf.drawPart(shader, vpMatrix, meshes.cylinder, 1.38f, 0.03f, 1.38f, rimR, rimG, rimB, 0.85f, 1.0f, 6, 0.9f, 0.12f)

        // Render Live Articulated Soldier (Sgt. Lucas Varga OR Cabo Marcus Reyes)
        if (state.showAllyReyes) {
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
        } else {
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

@Composable
fun CharacterShowcase3DCard(
    profile: PlayerProfile,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val visualState = remember { ShowcaseVisualState() }
    var showAlly by remember { mutableStateOf(false) }
    var autoRotate by remember { mutableStateOf(true) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    val armorSpec = GameCatalog.cosmeticById(profile.equippedArmorSkinId)
    val visorSpec = GameCatalog.cosmeticById(profile.equippedVisorId)
    val camoSpec = GameCatalog.cosmeticById(profile.equippedWeaponCamoId)
    val primaryWeapon = GameCatalog.weaponById(profile.equippedPrimaryId)

    LaunchedEffect(armorSpec, visorSpec, camoSpec, primaryWeapon, showAlly, autoRotate) {
        visualState.armorRgb = armorSpec.primaryRgb
        visualState.accentRgb = armorSpec.accentRgb
        visualState.visorRgb = visorSpec.primaryRgb
        visualState.camoRgb = camoSpec.primaryRgb
        visualState.camoAccentRgb = camoSpec.accentRgb
        visualState.weaponCategory = primaryWeapon.category
        visualState.showAllyReyes = showAlly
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

    Surface(
        color = TacticalSteel,
        border = BorderStroke(1.5.dp, if (showAlly) HudCyan else MilitaryAmber.copy(alpha = 0.8f)),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.testTag("character_3d_showcase_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Live OpenGL ES 3.0 3D Turntable Surface
            AndroidView(
                factory = { ctx ->
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(3)
                        preserveEGLContextOnPause = true
                        setRenderer(CharacterShowcaseGLRenderer(visualState))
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

            // Top Soldier Identity Overlay + HD Portrait Mini-Badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CharacterPortraitAvatar(
                        speaker = if (showAlly) "CB. MARCUS REYES" else "SGT. LUCAS VARGA",
                        size = 40.dp,
                        accent = if (showAlly) HudCyan else MilitaryAmber,
                        showLiveDot = false
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (showAlly) "CB. MARCUS REYES" else "SGT. LUCAS VARGA",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (showAlly) HudCyan else MilitaryAmber
                        )
                        Text(
                            text = if (showAlly) "Reconhecimento & Suporte" else "${armorSpec.name} • ${primaryWeapon.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                }
            }

            // Bottom Interactive Controls (Drag hint + Toggle Soldier + Auto-Spin)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(AbyssalGraphite.copy(alpha = 0.72f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "ARRASTE PARA GIRAR 360° • PBR METÁLICO AO VIVO",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudCyan
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    FilterChip(
                        selected = showAlly,
                        onClick = { showAlly = !showAlly },
                        leadingIcon = {
                            Icon(
                                imageVector = if (showAlly) Icons.Filled.Person else Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (showAlly) "VER VARGA" else "VER CB. REYES",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HudCyan,
                            selectedLabelColor = AbyssalGraphite
                        ),
                        modifier = Modifier.testTag("showcase_toggle_soldier_button")
                    )

                    FilterChip(
                        selected = autoRotate,
                        onClick = { autoRotate = !autoRotate },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Autorenew,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (autoRotate) "GIRO AUTO" else "PAUSADO",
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
