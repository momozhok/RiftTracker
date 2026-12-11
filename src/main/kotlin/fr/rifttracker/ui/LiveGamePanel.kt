package fr.rifttracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.rifttracker.data.*
import kotlinx.coroutines.CancellationException

@Composable
internal fun LiveGamePanel(api: RiotApi, player: Player, catalog: ChampionCatalog?) {
    var revision by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var game by remember { mutableStateOf<LiveGame?>(null) }
    LaunchedEffect(api, player.puuid, revision) {
        loading = true; error = null; game = null
        try { game = api.liveGame(player) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (problem: Exception) { error = problem.message ?: "Partie en direct indisponible." }
        finally { loading = false }
    }
    DashboardCard {
        SectionTitle("Partie en direct")
        when {
            loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Label("Vérification auprès de Riot…", RiftColors.secondary, 12)
            }
            error != null -> Label(error!!, lossColor, 12)
            game == null -> {
                Label("Aucune partie en cours trouvée pour ${player.displayName}.", size = 16, bold = true)
                Label("Cette vue affiche uniquement les parties disponibles via le mode spectateur de Riot.", RiftColors.secondary, 12)
            }
            else -> {
                val current = game!!
                Label("File ${current.queueId} · ${current.elapsedSeconds.coerceAtLeast(0) / 60} min depuis le début", RiftColors.secondary, 12)
                current.participants.groupBy { it.teamId }.toSortedMap().forEach { (team, participants) ->
                    Label(if (team == 100) "ÉQUIPE BLEUE" else "ÉQUIPE ROUGE", if (team == 100) RiftColors.aqua else lossColor, 10, true)
                    participants.forEach { participant ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val champion = catalog?.champions?.firstOrNull { it.numericId == participant.championId }
                            if (champion != null) ChampionImage(champion, Modifier.size(36.dp))
                            Column {
                                Label(participant.name + participant.tag?.let { "#$it" }.orEmpty(), size = 12, bold = true)
                                Label(champion?.name ?: "Champion ${participant.championId}", RiftColors.secondary, 10)
                            }
                        }
                    }
                }
            }
        }
        FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { revision++ }, enabled = !loading) { Label("Actualiser", RiftColors.purple, 11, true) }
    }
}
