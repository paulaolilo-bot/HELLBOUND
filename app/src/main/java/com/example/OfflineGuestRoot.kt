package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.GameSettings
import com.example.data.MissionOutcomePayload
import com.example.data.PlayerProfile
import com.example.ui.GameplayScreen
import com.example.ui.theme.AbyssalGraphite
import com.example.ui.theme.MilitaryAmber

/** Debug-only guest preview. It never touches Firebase and does not persist progress. */
@Composable
fun OfflineGuestRoot() {
    var inMission by remember { mutableStateOf(false) }
    var chapter by remember { mutableStateOf(1) }
    var settings by remember { mutableStateOf(GameSettings()) }
    val guestProfile = remember { PlayerProfile(userId = "offline-guest", callsign = "CONVIDADO") }

    if (inMission) {
        GameplayScreen(
            chapterNumber = chapter,
            initialCheckpoint = 0,
            profile = guestProfile,
            settings = settings,
            newlyUnlockedAchievements = emptyList(),
            onUpdateSettings = { transform -> settings = transform(settings) },
            onCheckpointReached = { },
            onMissionEnded = { _: MissionOutcomePayload -> },
            onLaunchNextChapter = { next -> chapter = next.coerceIn(1, 5) },
            onExitToMenu = { inMission = false }
        )
    } else {
        Column(
            modifier = Modifier.fillMaxSize().background(AbyssalGraphite).padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("HELLBOUND", style = MaterialTheme.typography.headlineLarge, color = MilitaryAmber)
            Spacer(Modifier.height(12.dp))
            Text("MODO CONVIDADO OFFLINE — PRÉVIA DE TESTE", color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(8.dp))
            Text("Firebase não configurado. Esta sessão é local; progresso e login não serão salvos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
            Button(onClick = { inMission = true }) { Text("INICIAR MISSÃO LOCAL") }
        }
    }
}