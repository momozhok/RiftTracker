package fr.rifttracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.rifttracker.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun PlayerScreen(
    initialPlayer: Player, api: RiotApi, database: PlayerDatabase, catalog: ChampionCatalog?,
    onHome: () -> Unit, onPlayer: (Player) -> Unit, configureKey: () -> Unit,
) {
    var player by remember { mutableStateOf(initialPlayer) }
    var tab by remember { mutableStateOf("Aperçu") }
    var queue by remember { mutableStateOf<Int?>(null) }
    var role by remember { mutableStateOf("Tous") }
    var champion by remember { mutableStateOf<String?>(null) }
    val games = remember { mutableStateListOf<GameMatch>() }
    var spells by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var profileError by remember { mutableStateOf<String?>(null) }
    var nextStart by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }
    var revision by remember { mutableIntStateOf(0) }
    var generation by remember { mutableIntStateOf(0) }
    var updatedAt by remember { mutableStateOf<Instant?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun loadPage(start: Int, expectedGeneration: Int) {
        loading = true; error = null
        try {
            val page = api.matchPage(player, start, queue)
            if (expectedGeneration != generation) return
            games.addAll(page.matches.filter { match -> games.none { it.id == match.id } })
            nextStart = page.nextStart; hasMore = page.hasMore
            if (page.errors.isNotEmpty()) error = "Certaines parties n’ont pas été chargées. ${page.errors.first()}"
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (problem: Exception) { if (expectedGeneration == generation) error = problem.message ?: "Historique indisponible." }
        finally { if (expectedGeneration == generation) loading = false }
    }
    LaunchedEffect(api, queue, revision) {
        generation++
        val current = generation
        games.clear(); nextStart = 0; hasMore = true; error = null; loading = true
        profileError = null
        try {
            if (revision > 0 || player.level == null) player = api.findPlayer(player.riotId, player.region)
            updatedAt = Instant.now()
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (problem: Exception) { profileError = problem.message ?: "Profil indisponible." }
        loadPage(0, current)
    }
    LaunchedEffect(catalog?.version) {
        val version = catalog?.version ?: return@LaunchedEffect
        try { spells = api.spellImages(version) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Text fallbacks remain visible if the CDN is unavailable. */ }
    }
    var participantError by remember { mutableStateOf<String?>(null) }
    var openingParticipant by remember { mutableStateOf(false) }
    fun openParticipant(participant: GameParticipant) {
        if (openingParticipant || participant.puuid == player.puuid || participant.tag.isNullOrBlank()) return
        scope.launch {
            openingParticipant = true; participantError = null
            try { onPlayer(api.findPlayer(participant.riotId, player.region)) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (problem: Exception) { participantError = problem.message }
            finally { openingParticipant = false }
        }
    }

    Surface(color = RiftColors.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 1000.dp
                val searchWidth = if (compact) maxWidth * 0.48f else 390.dp
                Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = onHome, contentPadding = PaddingValues(0.dp), modifier = Modifier.height(32.dp)) { Wordmark(true) }
                    if (!compact) {
                        FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = onHome, modifier = Modifier.height(32.dp)) { Label("Accueil", RiftColors.secondary, 12) }
                        FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { tab = "Champions" }, modifier = Modifier.height(32.dp)) { Label("Champions", RiftColors.secondary, 12) }
                    }
                    Spacer(Modifier.weight(1f))
                    FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = configureKey, contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.height(32.dp)) { Label("Clé API", RiftColors.secondary, 11) }
                    Box(Modifier.width(searchWidth)) { PlayerQuickSearch(api, database, player.region, onPlayer) }
                }
            }
            Surface(color = RiftColors.panel, shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, RiftColors.border)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 0.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        PlayerImage(player, catalog?.version, Modifier.size(52.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Label(player.displayName, size = 22, bold = true, modifier = Modifier.weight(1f, fill = false), maxLines = 1)
                                Label(player.tagLine?.let { "#$it" }.orEmpty(), RiftColors.muted, 12, maxLines = 1)
                                Label(player.region.name, RiftColors.muted, 10, maxLines = 1)
                            }
                            val time = updatedAt?.atZone(ZoneId.systemDefault())?.format(DateTimeFormatter.ofPattern("HH:mm"))
                            Label("${player.level?.let { "Niveau $it" } ?: "Niveau indisponible"}  ·  ${time?.let { "Actualisé à $it" } ?: "Chargement du profil"}", RiftColors.secondary, 11, maxLines = 1)
                        }
                        FlatOutlinedButton(onClick = { revision++ }, enabled = !loading, shape = androidx.compose.ui.graphics.RectangleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.height(32.dp)) { Label("Actualiser", size = 11, bold = true) }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Aperçu", "Champions", "En direct").forEach { item ->
                            CompactTab(item, tab == item, { tab = item }, underline = true)
                        }
                    }
                }
            }
            profileError?.let { InlineError(it) { revision++ } }
            participantError?.let { Label(it, lossColor, 11) }
            if (openingParticipant) LinearProgressIndicator(Modifier.fillMaxWidth())
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val wide = maxWidth >= 1050.dp
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (wide) Column(Modifier.width(286.dp).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        PlayerSidebar(player, games.toList(), catalog) { tab = "Champions" }
                    }
                    val visible = games.filter { game ->
                        val self = game.participant(player.puuid)
                        self != null && (role == "Tous" || self.role == role) && (champion == null || self.champion == champion)
                    }
                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                        if (!wide) item { DashboardCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), spacing = 6.dp) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    SectionTitle("Classé Solo / Duo")
                                    Label("${rankName(player.tier)} ${player.division} · ${player.leaguePoints} LP", rankColor(player.tier), 16, true)
                                }
                                Label("${player.wins}V — ${player.losses}D", RiftColors.secondary, 11)
                            }
                        } }
                        when (tab) {
                            "Champions" -> {
                                item { DashboardCard {
                                    SectionTitle("Champions joués · ${games.size} parties chargées")
                                    ChampionPerformance(games, player.puuid, catalog, onChampion = { champion = it; tab = "Aperçu" })
                                    Label("Cliquer un champion filtre l’historique. Les remakes sont exclus des statistiques.", RiftColors.muted, 10)
                                } }
                                if (hasMore) item { LoadMore(loading) { scope.launch { loadPage(nextStart, generation) } } }
                            }
                            "En direct" -> item { LiveGamePanel(api, player, catalog) }
                            else -> {
                                item { RecentSummary(games, player.puuid, catalog) }
                                item { MatchFilters(queue, { queue = it; champion = null }, role, { role = it }) }
                                if (champion != null) item {
                                    FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { champion = null }) { Label("Champion : $champion  × Effacer", RiftColors.purple, 11) }
                                }
                                if (error != null) item { InlineError(error!!) { revision++ } }
                                if (loading && games.isEmpty()) item { DashboardCard {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                                        Label("Chargement des dernières parties…", RiftColors.secondary, 12)
                                    }
                                } }
                                if (!loading && visible.isEmpty() && error == null) item { DashboardCard {
                                    Label(if (games.isEmpty()) "Aucune partie disponible pour cette file." else "Aucune partie ne correspond aux filtres dans l’historique chargé.", RiftColors.secondary, 12)
                                } }
                                visible.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate() }.forEach { (day, matches) ->
                                    item(key = "date-$day") {
                                        Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Label(day.format(DateTimeFormatter.ofPattern("dd MMM", Locale.FRANCE)), size = 12, bold = true)
                                            val wins = matches.count { it.participant(player.puuid)?.win == true && !it.remake }
                                            Label("${wins}V · ${matches.count { !it.remake } - wins}D${if (matches.any { it.remake }) " · remake" else ""}", RiftColors.muted, 10)
                                        }
                                    }
                                    items(matches, key = { it.id }) { game -> MatchCard(game, player, catalog, spells, ::openParticipant) }
                                }
                                if (hasMore) item { LoadMore(loading) { scope.launch { loadPage(nextStart, generation) } } }
                                item { Label("${games.size} parties chargées · Données officielles Riot Games", RiftColors.muted, 10) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadMore(loading: Boolean, load: () -> Unit) {
    FlatOutlinedButton(onClick = load, enabled = !loading, shape = androidx.compose.ui.graphics.RectangleShape, modifier = Modifier.fillMaxWidth()) {
        Label(if (loading) "Chargement…" else "Charger 10 parties supplémentaires", RiftColors.purple, 11, true)
    }
}

@Composable
private fun MatchFilters(queue: Int?, setQueue: (Int?) -> Unit, role: String, setRole: (String) -> Unit) {
    @Composable fun Queues() {
        Surface(color = RiftColors.panel, shape = RoundedCornerShape(6.dp)) {
            Row(Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(null to "Toutes", 420 to "Solo/Duo", 440 to "Flex", 450 to "ARAM").forEach { (id, title) ->
                    CompactTab(title, queue == id, { setQueue(id) })
                }
            }
        }
    }
    @Composable fun Roles() {
        Surface(color = RiftColors.panel, shape = RoundedCornerShape(6.dp)) {
            Row(Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf("Tous", "TOP", "JGL", "MID", "ADC", "SUP").forEach { item ->
                    CompactTab(item, role == item, { setRole(item) })
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 680.dp) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Queues(); Roles() }
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Queues(); Roles() }
    }
}

@Composable
private fun RecentSummary(games: List<GameMatch>, puuid: String, catalog: ChampionCatalog?) = DashboardCard {
    val played = games.filterNot { it.remake }.mapNotNull { it.participant(puuid) }
    SectionTitle("${played.size} dernières parties chargées")
    if (played.isEmpty()) Label("Les statistiques apparaîtront avec les parties chargées.", RiftColors.secondary, 12)
    else BoxWithConstraints(Modifier.fillMaxWidth()) {
        val showChampions = maxWidth >= 850.dp
        Row(Modifier.fillMaxWidth().height(80.dp), verticalAlignment = Alignment.Top) {
            val wins = played.count { it.win }
            Row(Modifier.weight(1f).fillMaxHeight().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryMetric("WINRATE", "${wins * 100 / played.size}%", "${wins}V / ${played.size - wins}D")
            }
            if (showChampions) {
                SummaryDivider()
                Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Label("CHAMPIONS JOUÉS", RiftColors.muted, 9, maxLines = 1)
                    played.groupBy { it.champion }.entries.sortedByDescending { it.value.size }.take(2).forEach { (champion, entries) ->
                        Row(Modifier.height(22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MatchChampion(champion, catalog?.version, 20, catalog)
                            Label("$champion  ${entries.count { it.win }}V / ${entries.count { !it.win }}D", RiftColors.secondary, 10, maxLines = 1)
                        }
                    }
                }
            }
            SummaryDivider()
            val deaths = played.sumOf { it.deaths }
            Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 20.dp)) {
                SummaryMetric("KDA MOYEN", if (deaths == 0) "PARFAIT" else decimal(played.sumOf { it.kills + it.assists }.toDouble() / deaths, 2),
                    "${decimal(played.map { it.kills }.average())} / ${decimal(played.map { it.deaths }.average())} / ${decimal(played.map { it.assists }.average())}", winColor)
            }
            SummaryDivider()
            val damage = played.mapNotNull { it.damage }
            Box(Modifier.weight(1f).fillMaxHeight().padding(start = 20.dp)) {
                SummaryMetric("DÉGÂTS MOYENS", if (damage.isEmpty()) "—" else "${decimal(damage.average() / 1000)}k", "aux champions")
            }
        }
    }
}

@Composable
private fun SummaryMetric(title: String, value: String, caption: String, color: androidx.compose.ui.graphics.Color = RiftColors.text) {
    Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Label(title, RiftColors.muted, 9, maxLines = 1)
        Label(value, color, 26, true, maxLines = 1)
        Label(caption, RiftColors.secondary, 10, maxLines = 1)
    }
}

@Composable
private fun SummaryDivider() {
    Box(Modifier.fillMaxHeight().padding(vertical = 4.dp).width(1.dp).background(RiftColors.border))
}
