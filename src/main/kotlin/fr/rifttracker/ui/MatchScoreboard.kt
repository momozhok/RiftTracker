package fr.rifttracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import fr.rifttracker.data.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun MatchCard(match: GameMatch, player: Player, catalog: ChampionCatalog?, spells: Map<Int, String>, select: (GameParticipant) -> Unit) {
    val self = match.participant(player.puuid) ?: return
    var expanded by remember(match.id) { mutableStateOf(false) }
    val accent = if (match.remake) RiftColors.secondary else if (self.win) winColor else lossColor
    val background = if (match.remake) RiftColors.elevated else if (self.win) winBackground else lossBackground
    Surface(color = background, shape = RoundedCornerShape(6.dp)) {
        Column {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 1000.dp
                val rowWidth = maxOf(maxWidth, if (compact) 660.dp else 1000.dp)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    Row(Modifier.width(rowWidth).height(80.dp).clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
                        Row(Modifier.weight(1f).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.width(if (compact) 92.dp else 108.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Label(if (match.remake) "REMAKE" else if (self.win) "VICTOIRE" else "DÉFAITE", accent, 9, true)
                                Label("${match.durationText} · ${matchTime(match.startedAt)}", RiftColors.secondary, 9)
                                Label(match.queueName, size = 11, bold = true)
                            }
                            Row(Modifier.width(if (compact) 58.dp else 68.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                MatchChampion(self.champion, catalog?.version, if (compact) 36 else 42, catalog)
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    self.spells.take(2).forEach { id -> OfficialImage("Sort $id", Modifier.size(if (compact) 16.dp else 19.dp), url = spells[id], fallback = "·") }
                                }
                            }
                            Column(Modifier.width(if (compact) 120.dp else 118.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Label("${self.kills} / ${self.deaths} / ${self.assists}", size = 15, bold = true)
                                Label("${catalog?.champions?.firstOrNull { it.id == self.champion }?.name ?: self.champion} · ${self.role}", RiftColors.secondary, 9)
                                if (compact) Label("${self.kdaText} KDA", if (self.kda == null || self.kda!! >= 4) RiftColors.gold else RiftColors.text, 10, true)
                            }
                            if (!compact) Column(Modifier.width(130.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Label("${self.kdaText} KDA", if (self.kda == null || self.kda!! >= 4) RiftColors.gold else RiftColors.text, 11, true)
                                Label("${self.cs} CS · ${decimal(self.cs * 60.0 / match.duration.coerceAtLeast(1))}/min", RiftColors.secondary, 9)
                                Label("Vision ${self.vision ?: "—"} · KP ${match.participation(self)?.let { "$it%" } ?: "—"}", RiftColors.secondary, 9)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                ItemBuild(self.items, catalog?.version, if (compact) 18 else 22)
                                if (compact) Label("${self.cs} CS · Vision ${self.vision ?: "—"}", RiftColors.secondary, 9, maxLines = 1)
                            }
                            if (!compact) {
                            val opponent = match.participants.firstOrNull { it.teamId != self.teamId && it.role == self.role && self.role != "—" }
                            Column(Modifier.width(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Label("VS", RiftColors.muted, 8)
                                if (opponent != null) MatchChampion(opponent.champion, catalog?.version, 26, catalog)
                                else Label("—", RiftColors.muted, 12)
                            }
                            Column(Modifier.width(98.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Label("ÉQUIPE ALLIÉE", RiftColors.muted, 8)
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    match.participants.filter { it.teamId == self.teamId }.take(5).forEach { ally -> MatchChampion(ally.champion, catalog?.version, 17, catalog) }
                                }
                            }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                PercentageStat(match.participation(self), RiftColors.aqua, 38)
                                Label("KP", RiftColors.secondary, 9)
                            }
                            FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(width = 26.dp, height = 32.dp)) {
                                ChevronGlyph(expanded)
                            }
                        }
                    }
                }
            }
            if (expanded) MatchScoreboard(match, player.puuid, catalog, select)
        }
    }
}

@Composable
internal fun MatchScoreboard(match: GameMatch, currentPuuid: String, catalog: ChampionCatalog?, select: (GameParticipant) -> Unit) {
    Column(Modifier.fillMaxWidth().background(RiftColors.panel).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SectionTitle("Tableau des scores & dégâts")
            Label("${match.id} · ${match.durationText}", RiftColors.muted, 9)
        }
        val maxDamage = match.participants.mapNotNull { it.damage }.maxOrNull()?.coerceAtLeast(1) ?: 1
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxOf(maxWidth, 890.dp)
            Column(Modifier.horizontalScroll(rememberScrollState()).width(width), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Label("JOUEUR / CHAMPION", RiftColors.muted, 9, modifier = Modifier.weight(1f))
                    Label("K / D / A", RiftColors.muted, 9, modifier = Modifier.width(98.dp))
                    Label("CS", RiftColors.muted, 9, modifier = Modifier.width(42.dp))
                    Label("OBJETS", RiftColors.muted, 9, modifier = Modifier.width(172.dp))
                    Label("DÉGÂTS AUX CHAMPIONS", RiftColors.muted, 9, modifier = Modifier.width(215.dp))
                }
                match.participants.groupBy { it.teamId }.toSortedMap().forEach { (teamId, participants) ->
                    val color = if (teamId == 100) RiftColors.aqua else lossColor
                    val teamName = when (teamId) { 100 -> "Équipe bleue"; 200 -> "Équipe rouge"; else -> "Équipe $teamId" }
                    Label("$teamName · ${if (participants.first().win) "Victoire" else "Défaite"} · ${participants.sumOf { it.kills }} éliminations", color, 10, true, Modifier.padding(8.dp))
                    participants.forEach { participant ->
                        val current = participant.puuid == currentPuuid
                        Row(Modifier.fillMaxWidth().background(if (current) RiftColors.elevated else Color.Transparent, RoundedCornerShape(4.dp))
                            .clickable(enabled = !participant.tag.isNullOrBlank()) { select(participant) }
                            .padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(5.dp).background(color, RoundedCornerShape(3.dp)))
                            Spacer(Modifier.width(8.dp))
                            MatchChampion(participant.champion, catalog?.version, 30, catalog)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Label(participant.riotId, if (current) RiftColors.gold else RiftColors.text, 12, current, maxLines = 1)
                                Label("${participant.champion} · ${participant.role}", RiftColors.secondary, 10, maxLines = 1)
                            }
                            Label("${participant.kills}/${participant.deaths}/${participant.assists}", size = 11, modifier = Modifier.width(98.dp))
                            Label("${participant.cs}", RiftColors.secondary, 10, modifier = Modifier.width(42.dp))
                            Box(Modifier.width(172.dp)) { ItemBuild(participant.items, catalog?.version, 20) }
                            Row(Modifier.width(215.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.width(157.dp).height(6.dp).background(RiftColors.background, RoundedCornerShape(3.dp))) {
                                    val damage = participant.damage
                                    if (damage != null && damage > 0) Box(Modifier.fillMaxWidth(damage.toFloat() / maxDamage).fillMaxHeight().background(color, RoundedCornerShape(3.dp)))
                                }
                                Label(participant.damage?.let { "${decimal(it / 1000.0)}k" } ?: "—", RiftColors.secondary, 10)
                            }
                        }
                    }
                }
            }
        }
        Label("KP : participation aux éliminations de l’équipe. Dégâts infligés aux champions, toutes sources.", RiftColors.muted, 9)
    }
}

private fun matchTime(timestamp: Long): String = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE))
