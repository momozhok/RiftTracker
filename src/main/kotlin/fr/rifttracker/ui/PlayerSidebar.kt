package fr.rifttracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.rifttracker.data.*

@Composable
internal fun PlayerSidebar(player: Player, games: List<GameMatch>, catalog: ChampionCatalog?, champions: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DashboardCard {
            SectionTitle("Classé Solo / Duo")
            RankSummary(player.tier, player.division, player.leaguePoints, player.wins, player.losses)
        }
        DashboardCard {
            SectionTitle("Classé Flex")
            val rank = player.flexRank
            if (rank == null) Label("Non classé", RiftColors.secondary, 12)
            else RankSummary(rank.tier, rank.division, rank.points, rank.wins, rank.losses)
        }
        DashboardCard(spacing = 8.dp) {
            SectionTitle("Performance par champion")
            ChampionPerformance(games, player.puuid, catalog, 4)
            FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = champions, modifier = Modifier.fillMaxWidth().height(28.dp), contentPadding = PaddingValues(0.dp)) { Label("ANALYSE DÉTAILLÉE  ›", RiftColors.text, 9, true) }
        }
        DashboardCard {
            SectionTitle("Performance par rôle")
            val participants = games.filterNot { it.remake }.mapNotNull { it.participant(player.puuid) }.filter { it.role != "—" }
            if (participants.isEmpty()) Label("Aucun rôle disponible dans les parties chargées.", RiftColors.muted, 10)
            participants.groupBy { it.role }.entries.sortedByDescending { it.value.size }.forEach { (role, entries) ->
                Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Label(role, size = 10, bold = true, modifier = Modifier.width(34.dp))
                    Label("${entries.size} parties", RiftColors.muted, 10, modifier = Modifier.weight(1f))
                    Label("${entries.count { it.win } * 100 / entries.size}% WR", RiftColors.secondary, 10, true)
                }
            }
        }
        Label("Statistiques calculées sur les ${games.size} parties chargées.", RiftColors.muted, 9)
    }
}

@Composable
private fun RankSummary(tier: String, division: String, lp: Int, wins: Int, losses: Int) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (tier != "NON CLASSÉ") OfficialImage("Emblème ${rankName(tier)}", Modifier.size(46.dp),
            localPath = "images/emblem-${tier.lowercase()}.png", imageScale = 2.7f, backgroundColor = androidx.compose.ui.graphics.Color.Transparent)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Label("${rankName(tier)} $division${if (tier != "NON CLASSÉ") " — $lp LP" else ""}", rankColor(tier), 12, true)
            if (wins + losses > 0) Label("${wins}V — ${losses}D  (${wins * 100 / (wins + losses)}%)", RiftColors.secondary, 11)
        }
    }
}

@Composable
internal fun ChampionPerformance(games: List<GameMatch>, puuid: String, catalog: ChampionCatalog?, limit: Int = Int.MAX_VALUE, onChampion: ((String) -> Unit)? = null) {
    val participants = games.filterNot { it.remake }.mapNotNull { it.participant(puuid) }
    if (participants.isEmpty()) Label("Aucune partie chargée.", RiftColors.muted, 11)
    participants.groupBy { it.champion }.entries.sortedByDescending { it.value.size }.take(limit).forEach { (champion, entries) ->
        val wins = entries.count { it.win }
        val deaths = entries.sumOf { it.deaths }
        val kda = if (deaths == 0) "Parfait" else decimal(entries.sumOf { it.kills + it.assists }.toDouble() / deaths, 2)
        Row(Modifier.fillMaxWidth().clickable(enabled = onChampion != null) { onChampion?.invoke(champion) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(46.dp).height(36.dp), contentAlignment = Alignment.CenterStart) {
                MatchChampion(champion, catalog?.version, 32, catalog)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Label(catalog?.champions?.firstOrNull { it.id == champion }?.name ?: champion, size = 12, bold = true, maxLines = 1)
                Label("${entries.size} parties · $kda KDA", RiftColors.muted, 10, maxLines = 1)
            }
            Column(Modifier.width(56.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Label("${wins * 100 / entries.size}% WR", size = 11, bold = true)
                Label("${wins}V — ${entries.size - wins}D", RiftColors.muted, 9)
            }
        }
    }
}
