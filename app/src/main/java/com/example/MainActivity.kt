package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AuthManager
import com.example.data.LocalProfileStore
import com.example.data.ProfileRepository
import com.example.data.SettingsStore
import com.example.engine.GamepadInputBridge
import com.example.ui.ArsenalScreen
import com.example.ui.AuthScreen
import com.example.ui.ChapterSelectScreen
import com.example.ui.CustomizeStoreScreen
import com.example.ui.GameplayScreen
import com.example.ui.HordeHubScreen
import com.example.ui.HudEditorScreen
import com.example.ui.MainMenuScreen
import com.example.ui.SettingsScreen
import com.example.ui.StatsAchievementsScreen
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.CrimsonImpact
import com.example.ui.theme.HudCyan
import com.example.ui.theme.LastFrontierTheme
import com.example.ui.theme.MilitaryAmber
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            LastFrontierTheme {
                LastFrontierRoot()
            }
        }

        window.decorView.post { configureImmersiveLandscape() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) configureImmersiveLandscape()
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        return GamepadInputBridge.onGenericMotionEvent(event) || super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return GamepadInputBridge.onKeyDown(keyCode, event) || super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        return GamepadInputBridge.onKeyUp(keyCode, event) || super.onKeyUp(keyCode, event)
    }

    private fun configureImmersiveLandscape() {
        runCatching {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        }
    }
}

private sealed interface SessionMode {
    data object SignedOut : SessionMode
    data class GoogleCloud(val uid: String, val displayName: String?) : SessionMode
    data class LocalOffline(val callsign: String) : SessionMode
}

@Composable
fun LastFrontierRoot() {
    val context = LocalContext.current
    var session by remember {
        val firebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val initial = when {
            firebaseUser != null -> SessionMode.GoogleCloud(firebaseUser.uid, firebaseUser.displayName)
            LocalProfileStore.isLocalSessionActive(context) -> SessionMode.LocalOffline(LocalProfileStore.getLocalCallsign(context))
            else -> SessionMode.SignedOut
        }
        mutableStateOf<SessionMode>(initial)
    }

    DisposableEffect(Unit) {
        val auth = runCatching { Firebase.auth }.getOrNull()
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val u = firebaseAuth.currentUser
            if (u != null) {
                LocalProfileStore.setLocalSession(context, false)
                session = SessionMode.GoogleCloud(u.uid, u.displayName)
            } else if (session is SessionMode.GoogleCloud) {
                session = SessionMode.SignedOut
            }
        }
        runCatching { auth?.addAuthStateListener(listener) }
        onDispose { runCatching { auth?.removeAuthStateListener(listener) } }
    }

    when (val active = session) {
        SessionMode.SignedOut -> {
            AuthScreen(
                onAuthSuccess = {
                    val u = runCatching { Firebase.auth.currentUser }.getOrNull()
                    if (u != null) {
                        LocalProfileStore.setLocalSession(context, false)
                        session = SessionMode.GoogleCloud(u.uid, u.displayName)
                    }
                },
                onContinueWithoutGoogle = {
                    val callsign = LocalProfileStore.getLocalCallsign(context)
                    LocalProfileStore.setLocalSession(context, true, callsign)
                    session = SessionMode.LocalOffline(callsign)
                }
            )
        }

        is SessionMode.GoogleCloud -> {
            key("cloud_${active.uid}") {
                AuthenticatedGameApp(
                    uid = active.uid,
                    displayName = active.displayName,
                    isLocalOffline = false,
                    onSwitchToLocalOffline = {
                        val callsign = active.displayName?.uppercase()?.take(24) ?: "SGT. VARGA"
                        LocalProfileStore.setLocalSession(context, true, callsign)
                        session = SessionMode.LocalOffline(callsign)
                    },
                    onSignedOut = {
                        LocalProfileStore.setLocalSession(context, false)
                        session = SessionMode.SignedOut
                    }
                )
            }
        }

        is SessionMode.LocalOffline -> {
            key("local_${LocalProfileStore.LOCAL_UID}") {
                AuthenticatedGameApp(
                    uid = LocalProfileStore.LOCAL_UID,
                    displayName = active.callsign,
                    isLocalOffline = true,
                    onSwitchToLocalOffline = {},
                    onSignedOut = {
                        LocalProfileStore.setLocalSession(context, false)
                        session = SessionMode.SignedOut
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedGameApp(
    uid: String,
    displayName: String?,
    isLocalOffline: Boolean,
    onSwitchToLocalOffline: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }

    val vmKey = if (isLocalOffline) "local_$uid" else "cloud_$uid"
    val vm: MainViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                MainViewModel(
                    uid = uid,
                    displayName = displayName,
                    repository = ProfileRepository(context.applicationContext, isLocalOffline = isLocalOffline),
                    settingsStore = SettingsStore(context.applicationContext)
                )
            }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val missionRecords by vm.missionRecords.collectAsStateWithLifecycle()
    val hordeLeaderboard by vm.hordeLeaderboard.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val screen by vm.screen.collectAsStateWithLifecycle()
    val banner by vm.statusBanner.collectAsStateWithLifecycle()
    val newAchievements by vm.lastUnlockedAchievements.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(banner) {
        if (banner != null) {
            snackbarHostState.showSnackbar(banner!!)
            vm.clearBanner()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(AbyssalGraphite)) {
        when (val state = profileState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = MilitaryAmber)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (isLocalOffline) "CARREGANDO PERFIL LOCAL DA VANGUARDA 7..." else "SINCRONIZANDO DADOS DA VANGUARDA 7...",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("FALHA DE CONEXÃO COM O QG", style = MaterialTheme.typography.headlineMedium, color = CrimsonImpact)
                    Spacer(Modifier.height(8.dp))
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { vm.initializeProfile() },
                            colors = ButtonDefaults.buttonColors(containerColor = MilitaryAmber, contentColor = AbyssalGraphite)
                        ) {
                            Text("TENTAR NOVAMENTE", style = MaterialTheme.typography.labelLarge)
                        }
                        if (!isLocalOffline) {
                            OutlinedButton(
                                onClick = onSwitchToLocalOffline,
                                border = BorderStroke(1.dp, HudCyan)
                            ) {
                                Text("JOGAR SEM GOOGLE", style = MaterialTheme.typography.labelLarge, color = HudCyan)
                            }
                        }
                    }
                }
            }

            is UiState.Success -> {
                val profile = state.data
                when (val current = screen) {
                    AppScreen.MainMenu -> MainMenuScreen(
                        profile = profile,
                        onContinueCampaign = { vm.continueCampaign(profile) },
                        onNewCampaign = { vm.startNewCampaign() },
                        onNavigate = { vm.navigateTo(it) },
                        onSignOut = {
                            if (isLocalOffline || credentialManager == null) {
                                onSignedOut()
                            } else {
                                AuthManager.signOut(credentialManager, scope) {
                                    onSignedOut()
                                }
                            }
                        }
                    )

                    AppScreen.ChapterSelect -> ChapterSelectScreen(
                        profile = profile,
                        records = missionRecords,
                        onDifficultyChange = { vm.setDifficulty(it) },
                        onLaunchChapter = { vm.launchChapter(it) },
                        onBack = { vm.navigateBackToMenu() }
                    )

                    AppScreen.HordeHub -> HordeHubScreen(
                        profile = profile,
                        leaderboard = hordeLeaderboard,
                        onDifficultyChange = { vm.setDifficulty(it) },
                        onLaunchHorde = { arenaId -> vm.launchHorde(arenaId) },
                        onBack = { vm.navigateBackToMenu() }
                    )

                    AppScreen.Arsenal -> ArsenalScreen(
                        profile = profile,
                        onUnlockWeapon = { vm.unlockWeapon(profile, it) },
                        onUpgradeWeapon = { id, stat -> vm.upgradeWeapon(profile, id, stat) },
                        onEquipWeapon = { id, primary -> vm.equipWeapon(profile, id, primary) },
                        onBack = { vm.navigateBackToMenu() }
                    )

                    AppScreen.CustomizeStore -> CustomizeStoreScreen(
                        profile = profile,
                        onPurchaseOrEquip = { vm.purchaseOrEquipCosmetic(profile, it) },
                        onBack = { vm.navigateBackToMenu() }
                    )

                    AppScreen.StatsAchievements -> StatsAchievementsScreen(
                        profile = profile,
                        onBack = { vm.navigateBackToMenu() }
                    )

                    AppScreen.Settings -> SettingsScreen(
                        settings = settings,
                        onUpdateSettings = { vm.updateSettings(it) },
                        onOpenHudEditor = { vm.navigateTo(AppScreen.HudEditor) },
                        onBack = { vm.navigateBackToMenu() }
                    )

                    AppScreen.HudEditor -> HudEditorScreen(
                        settings = settings,
                        onSaveLayout = { newScale, newPositions ->
                            vm.updateSettings { it.copy(hudScale = newScale, hudPositions = newPositions) }
                        },
                        onResetDefault = { vm.resetHudLayout() },
                        onBack = { vm.navigateTo(AppScreen.Settings) }
                    )

                    is AppScreen.Gameplay -> GameplayScreen(
                        chapterNumber = current.chapterNumber,
                        initialCheckpoint = current.checkpointIndex,
                        gameMode = current.gameMode,
                        hordeArenaId = current.hordeArenaId,
                        profile = profile,
                        settings = settings,
                        newlyUnlockedAchievements = newAchievements,
                        onUpdateSettings = { vm.updateSettings(it) },
                        onCheckpointReached = { cp -> vm.onCheckpointReached(current.chapterNumber, cp) },
                        onMissionEnded = { outcome -> vm.onMissionEnded(profile, outcome) },
                        onHordeEnded = { outcome -> vm.onHordeEnded(profile, outcome) },
                        onLaunchNextChapter = { next -> vm.launchChapter(next) },
                        onExitToMenu = { vm.navigateBackToMenu() }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}
