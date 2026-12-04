package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CosmeticItem
import com.example.data.DifficultyLevel
import com.example.data.GameSettings
import com.example.data.HordeLeaderboardEntry
import com.example.data.HordeOutcomePayload
import com.example.data.MissionOutcomePayload
import com.example.data.MissionRecord
import com.example.data.PlayerProfile
import com.example.data.ProfileRepository
import com.example.data.SettingsStore
import com.example.data.WeaponSpec
import com.example.data.WeaponStatType
import com.example.engine.GameMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AppScreen {
    data object MainMenu : AppScreen
    data object ChapterSelect : AppScreen
    data object HordeHub : AppScreen
    data object Arsenal : AppScreen
    data object CustomizeStore : AppScreen
    data object StatsAchievements : AppScreen
    data object Settings : AppScreen
    data object HudEditor : AppScreen
    data class Gameplay(
        val chapterNumber: Int,
        val checkpointIndex: Int,
        val gameMode: GameMode = GameMode.CAMPAIGN,
        val hordeArenaId: String = "sector_zero"
    ) : AppScreen
}

class MainViewModel(
    private val uid: String,
    private val displayName: String?,
    private val repository: ProfileRepository,
    private val settingsStore: SettingsStore
) : ViewModel() {

    private val _screen = MutableStateFlow<AppScreen>(AppScreen.MainMenu)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _lastUnlockedAchievements = MutableStateFlow<List<String>>(emptyList())
    val lastUnlockedAchievements: StateFlow<List<String>> = _lastUnlockedAchievements.asStateFlow()

    val profileState: StateFlow<UiState<PlayerProfile>> = repository.observeProfile(uid)
        .map<PlayerProfile?, UiState<PlayerProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Loading
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Erro ao sincronizar perfil na nuvem."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val missionRecords: StateFlow<List<MissionRecord>> = repository.observeMissionRecords(uid)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val hordeLeaderboard: StateFlow<List<HordeLeaderboardEntry>> = repository.observeHordeLeaderboard(limitCount = 25L)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val settings: StateFlow<GameSettings> = settingsStore.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = GameSettings()
        )

    init {
        initializeProfile()
    }

    fun initializeProfile() {
        viewModelScope.launch {
            val res = repository.ensureProfileInitialized(displayName)
            res.onFailure {
                _statusBanner.value = "Falha ao inicializar perfil: ${it.localizedMessage ?: "verifique a conexão"}"
            }
        }
    }

    fun navigateTo(target: AppScreen) {
        _screen.value = target
    }

    fun navigateBackToMenu() {
        _screen.value = AppScreen.MainMenu
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun continueCampaign(profile: PlayerProfile) {
        _lastUnlockedAchievements.value = emptyList()
        _screen.value = AppScreen.Gameplay(
            chapterNumber = profile.lastPlayedChapter.toInt().coerceIn(1, 7),
            checkpointIndex = profile.lastCheckpointIndex.toInt().coerceIn(0, 10),
            gameMode = GameMode.CAMPAIGN
        )
    }

    fun startNewCampaign() {
        viewModelScope.launch {
            repository.resetCampaignProgress()
            _lastUnlockedAchievements.value = emptyList()
            _screen.value = AppScreen.Gameplay(chapterNumber = 1, checkpointIndex = 0, gameMode = GameMode.CAMPAIGN)
        }
    }

    fun launchChapter(chapterNumber: Int) {
        _lastUnlockedAchievements.value = emptyList()
        _screen.value = AppScreen.Gameplay(
            chapterNumber = chapterNumber.coerceIn(1, 7),
            checkpointIndex = 0,
            gameMode = GameMode.CAMPAIGN
        )
    }

    fun launchHorde(arenaId: String) {
        _lastUnlockedAchievements.value = emptyList()
        _screen.value = AppScreen.Gameplay(
            chapterNumber = 1,
            checkpointIndex = 0,
            gameMode = GameMode.HORDE,
            hordeArenaId = arenaId
        )
    }

    fun onCheckpointReached(chapterNumber: Int, checkpointIndex: Int) {
        viewModelScope.launch {
            repository.saveCheckpoint(chapterNumber, checkpointIndex)
        }
    }

    fun onMissionEnded(profile: PlayerProfile, outcome: MissionOutcomePayload) {
        viewModelScope.launch {
            val res = repository.recordMissionOutcome(profile, outcome)
            res.onSuccess { unlocked ->
                _lastUnlockedAchievements.value = unlocked
            }.onFailure {
                _statusBanner.value = "Progresso salvo localmente (aguardando nuvem)."
            }
        }
    }

    fun onHordeEnded(profile: PlayerProfile, outcome: HordeOutcomePayload) {
        viewModelScope.launch {
            val res = repository.recordHordeOutcome(profile, outcome)
            res.onSuccess { unlocked ->
                _lastUnlockedAchievements.value = unlocked
                _statusBanner.value = "Recorde da Horda sincronizado com o Ranking Global!"
            }.onFailure {
                _statusBanner.value = "Resultado da Horda salvo localmente (aguardando nuvem)."
            }
        }
    }

    fun unlockWeapon(profile: PlayerProfile, weapon: WeaponSpec) {
        viewModelScope.launch {
            repository.unlockWeapon(profile, weapon)
                .onSuccess { _statusBanner.value = "${weapon.name} desbloqueada no Arsenal!" }
                .onFailure { _statusBanner.value = it.message ?: "Não foi possível desbloquear." }
        }
    }

    fun upgradeWeapon(profile: PlayerProfile, weaponId: String, stat: WeaponStatType) {
        viewModelScope.launch {
            repository.upgradeWeapon(profile, weaponId, stat)
                .onSuccess { _statusBanner.value = "Melhoria aplicada com sucesso!" }
                .onFailure { _statusBanner.value = it.message ?: "Créditos insuficientes." }
        }
    }

    fun equipWeapon(profile: PlayerProfile, weaponId: String, asPrimary: Boolean) {
        viewModelScope.launch {
            repository.equipWeapon(profile, weaponId, asPrimary)
                .onSuccess { _statusBanner.value = if (asPrimary) "Equipada como Arma Primária." else "Equipada como Arma Secundária." }
                .onFailure { _statusBanner.value = it.message ?: "Erro ao equipar arma." }
        }
    }

    fun purchaseOrEquipCosmetic(profile: PlayerProfile, item: CosmeticItem) {
        viewModelScope.launch {
            val owned = profile.ownedSkinIds.contains(item.id)
            repository.purchaseOrEquipCosmetic(profile, item)
                .onSuccess {
                    _statusBanner.value = if (owned) "${item.name} equipado!" else "${item.name} adquirido e equipado!"
                }
                .onFailure { _statusBanner.value = it.message ?: "Créditos insuficientes." }
        }
    }

    fun setDifficulty(difficulty: DifficultyLevel) {
        viewModelScope.launch {
            repository.updateDifficulty(difficulty)
                .onSuccess { _statusBanner.value = "Dificuldade ajustada para ${difficulty.labelPt}." }
        }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch {
            settingsStore.updateSettings(transform)
        }
    }

    fun resetHudLayout() {
        viewModelScope.launch {
            settingsStore.resetHudLayout()
            _statusBanner.value = "Layout do HUD restaurado para o padrão."
        }
    }
}
