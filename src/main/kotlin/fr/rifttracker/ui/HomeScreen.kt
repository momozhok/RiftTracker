package fr.rifttracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.rifttracker.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

@Composable
fun HomeScreen() = RiftTheme {
    var region by remember { mutableStateOf(Region.EUW) }
    var key by remember { mutableStateOf(AppConfig.riotKey()) }
    var keyDialog by remember { mutableStateOf(false) }
    var catalog by remember { mutableStateOf<ChampionCatalog?>(null) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var catalogRevision by remember { mutableIntStateOf(0) }
    var players by remember { mutableStateOf<List<Player>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var rankError by remember { mutableStateOf<String?>(null) }
    var rankRevision by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    var selectedChampion by remember { mutableStateOf<Champion?>(null) }
    var selectedPlayer by remember { mutableStateOf<Player?>(null) }
    var lastPlayer by remember { mutableStateOf<Player?>(null) }
    var allChampions by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    var suggestionsOpen by remember { mutableStateOf(false) }
    var suggesting by remember { mutableStateOf(false) }
    var suggestionError by remember { mutableStateOf<String?>(null) }
    var remoteSuggestion by remember { mutableStateOf<Player?>(null) }
    val knownPlayers = remember { mutableStateListOf<Player>() }
    val suggestionCache = remember(key) { mutableMapOf<Pair<Region, String>, Player>() }
    var about by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val database = remember { PlayerDatabase() }
    var localSuggestions by remember { mutableStateOf<List<PlayerIdentity>>(emptyList()) }
    var databaseError by remember { mutableStateOf<String?>(null) }
    val api = remember(key, database) { RiotApi(database) { key } }

    LaunchedEffect(query, region, searchFocused, suggestionsOpen) {
        localSuggestions = emptyList()
        databaseError = null
        if (region != Region.EUW || query.isBlank() || !searchFocused || !suggestionsOpen) return@LaunchedEffect
        try {
            delay(100)
            val results = database.search(query)
            coroutineContext.ensureActive()
            localSuggestions = results
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { databaseError = "Propositions locales indisponibles. La recherche Riot reste disponible." }
    }

    LaunchedEffect(catalogRevision) {
        catalogError = null
        try { catalog = api.championCatalog() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { catalogError = error.message ?: "Impossible de charger les champions." }
    }
    LaunchedEffect(region, api, rankRevision) {
        players = emptyList()
        rankError = null
        loading = true
        try { players = api.leaderboard(region, forceRefresh = rankRevision > 0) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { rankError = error.message ?: "Classement indisponible." }
        finally { loading = false }
    }

    LaunchedEffect(players) {
        players.forEach { player ->
            knownPlayers.removeAll { it.puuid == player.puuid && it.region == player.region }
            knownPlayers.add(player)
        }
    }
    LaunchedEffect(query, region, api, searchFocused, suggestionsOpen) {
        remoteSuggestion = null
        suggestionError = null
        suggesting = false
        val term = query.trim()
        if (!searchFocused || !suggestionsOpen || runCatching { parseRiotId(term) }.isFailure) return@LaunchedEffect
        val cacheKey = region to term.lowercase(java.util.Locale.ROOT)
        val cached = suggestionCache[cacheKey]
        if (cached != null) { remoteSuggestion = cached; return@LaunchedEffect }
        suggesting = true
        try {
            delay(500)
            val player = api.findPlayer(term, region)
            coroutineContext.ensureActive()
            suggestionCache[cacheKey] = player
            remoteSuggestion = player
            knownPlayers.removeAll { it.puuid == player.puuid && it.region == player.region }
            knownPlayers.add(player)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { suggestionError = error.message ?: "Recherche indisponible." }
        finally { suggesting = false }
    }

    fun searchPlayer() {
        if (searching) return
        val term = query
        val searchedRegion = region
        val searchedApi = api
        suggestionsOpen = false
        val cached = suggestionCache[searchedRegion to term.trim().lowercase(java.util.Locale.ROOT)]
        if (cached != null) {
            selectedPlayer = cached
            lastPlayer = cached
            return
        }
        val champion = catalog?.champions?.firstOrNull { it.name.equals(term.trim(), true) }
        if (champion != null && '#' !in term) {
            selectedChampion = champion
            searchError = null
            return
        }
        scope.launch {
            searching = true
            searchError = null
            try {
                val player = searchedApi.findPlayer(term, searchedRegion)
                selectedPlayer = player
                lastPlayer = player
                suggestionCache[searchedRegion to term.trim().lowercase(java.util.Locale.ROOT)] = player
                knownPlayers.removeAll { it.puuid == player.puuid && it.region == player.region }
                knownPlayers.add(player)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { searchError = error.message ?: "La recherche a échoué." }
            finally { searching = false }
        }
    }

    if (keyDialog) ApiKeyDialog(key, { keyDialog = false }) { key = it; keyDialog = false; rankRevision++ }
    val activePlayer = selectedPlayer
    if (activePlayer != null) {
        androidx.compose.runtime.key(activePlayer.puuid, activePlayer.region) {
            PlayerScreen(activePlayer, api, database, catalog,
                onHome = { selectedPlayer = null }, onPlayer = { selectedPlayer = it; lastPlayer = it },
                configureKey = { keyDialog = true })
        }
        return@RiftTheme
    }

    if (allChampions || selectedChampion != null) {
        ChampionsScreen(catalog, catalogError, selectedChampion,
            onBack = { allChampions = false; selectedChampion = null }, retry = { catalogRevision++ })
        return@RiftTheme
    }

    Surface(color = RiftColors.background, modifier = Modifier.fillMaxSize().onPreviewKeyEvent {
        if (it.type == KeyEventType.KeyDown && it.isCtrlPressed && it.key == Key.K) {
            focus.requestFocus(); true
        } else false
    }) {
        Column(Modifier.fillMaxSize().padding(top = 20.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                Wordmark(small = true)
                Spacer(Modifier.width(26.dp))
                FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { allChampions = true }) { Label("Champions", RiftColors.secondary, 11) }
                FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { rankRevision++ }) { Label("Classement", RiftColors.secondary, 11) }
                FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { query = "T12 momozhok#T12"; region = Region.EUW; searchPlayer() }) { Label("Mon profil", RiftColors.purple, 11, true) }
                Spacer(Modifier.weight(1f))
                FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { keyDialog = true }) { Label("Clé API", RiftColors.secondary, 11) }
                Label("FR", RiftColors.muted, 10)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val wide = maxWidth >= 1120.dp
                val topPadding = if (maxHeight >= 760.dp) 54.dp else 24.dp
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp).padding(top = topPadding, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Wordmark()
                    Spacer(Modifier.height(16.dp))
                    Label("Votre progression commence ici.", RiftColors.secondary, 14)
                    Spacer(Modifier.height(20.dp))
                    BoxWithConstraints(Modifier.widthIn(max = 730.dp).fillMaxWidth()) {
                        SearchBar(query, {
                            query = it; searchError = null; suggestionsOpen = it.isNotBlank()
                        }, region, {
                            region = it; searchError = null; suggestionsOpen = query.isNotBlank()
                        }, focus, searching, {
                            searchFocused = it
                            if (it && query.isNotBlank()) suggestionsOpen = true
                        }, ::searchPlayer)
                        val championMatches = if (query.isNotBlank() && '#' !in query) catalog?.champions
                            ?.filter { it.name.contains(query.trim(), true) }?.take(4).orEmpty() else emptyList()
                        val playerMatches = (listOfNotNull(remoteSuggestion, lastPlayer) + knownPlayers)
                            .filter { it.region == region && it.gameName != null && it.tagLine != null }
                            .distinctBy { it.puuid }
                            .filter { it.riotId.contains(query.trim(), true) }.take(5)
                        val indexedMatches = localSuggestions.filter { identity -> playerMatches.none { it.puuid == identity.puuid } }
                        DropdownMenu(
                            expanded = searchFocused && suggestionsOpen && query.isNotBlank() && selectedChampion == null && selectedPlayer == null,
                            onDismissRequest = { suggestionsOpen = false },
                            modifier = Modifier.width(maxWidth),
                            containerColor = RiftColors.elevated,
                            properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                        ) {
                            if (playerMatches.isNotEmpty() || indexedMatches.isNotEmpty()) {
                                Label("JOUEURS · ${region.name}", RiftColors.purple, 10, true, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                                playerMatches.forEach { player ->
                                    DropdownMenuItem(
                                        text = { Column {
                                            Text(player.riotId, color = RiftColors.text)
                                            Label("${player.tier} ${player.division} · ${player.leaguePoints} LP", RiftColors.secondary, 11)
                                        } },
                                        leadingIcon = { PlayerImage(player, catalog?.version, Modifier.size(32.dp)) },
                                        onClick = {
                                            suggestionsOpen = false; query = player.riotId
                                            selectedPlayer = player; lastPlayer = player
                                        },
                                    )
                                }
                            }
                            indexedMatches.forEach { identity ->
                                DropdownMenuItem(
                                    text = { Column {
                                        Text(identity.riotId, color = RiftColors.text)
                                        Label("EUW · Voir le profil", RiftColors.secondary, 11)
                                    } },
                                    leadingIcon = { Surface(color = RiftColors.panel, shape = RoundedCornerShape(4.dp)) {
                                        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                            Label(identity.gameName.take(2).uppercase(), RiftColors.purple, 11, true)
                                        }
                                    } },
                                    onClick = { query = identity.riotId; searchPlayer() },
                                )
                            }
                            databaseError?.let { Label(it, RiftColors.secondary, 11, modifier = Modifier.padding(16.dp)) }
                            if (championMatches.isNotEmpty()) {
                                Label("CHAMPIONS", RiftColors.purple, 10, true, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                                championMatches.forEach { champion ->
                                    DropdownMenuItem(
                                        text = { Text(champion.name, color = RiftColors.text) },
                                        leadingIcon = { ChampionImage(champion, Modifier.size(28.dp)) },
                                        trailingIcon = { Label(champion.tags.firstOrNull().orEmpty(), RiftColors.muted, 10) },
                                        onClick = { suggestionsOpen = false; selectedChampion = champion; query = champion.name },
                                    )
                                }
                            }
                            if (suggesting) Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp)); Label("Recherche Riot…", RiftColors.secondary, 12)
                            }
                            suggestionError?.let { Label(it, Color(0xFFDB8B8A), 12, modifier = Modifier.padding(16.dp)) }
                            if (!suggesting && suggestionError == null && championMatches.isEmpty() && playerMatches.isEmpty() && indexedMatches.isEmpty()) {
                                Label("Aucune proposition. Pour un joueur, saisis son pseudo#tag complet.", RiftColors.secondary, 12, modifier = Modifier.padding(16.dp))
                            } else if ('#' !in query) {
                                Label("Autre joueur ? Saisis son pseudo#tag complet.", RiftColors.muted, 11, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                            }
                        }
                    }
                    searchError?.let { message ->
                        Spacer(Modifier.height(10.dp))
                        Label(message, Color(0xFFDB8B8A), 12, modifier = Modifier.widthIn(max = 730.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    val recent = lastPlayer
                    if (recent == null) {
                        Label("Cherche un champion ou saisis un Riot ID complet : nom#tag", RiftColors.muted, 10)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Label("RÉCENT", RiftColors.muted, 9)
                            Surface(
                                onClick = { selectedPlayer = recent }, color = RiftColors.panel,
                                shape = RoundedCornerShape(4.dp),
                            ) { Text(recent.riotId + "  ›", Modifier.padding(8.dp), color = RiftColors.text, fontSize = 11.sp) }
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                    if (wide) {
                        Row(Modifier.widthIn(max = 1040.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            ChampionCard(catalog, catalogError, { catalogRevision++ }, { selectedChampion = it }, { allChampions = true }, Modifier.weight(1f))
                            LeaderboardCard(region, { region = it }, players, catalog?.version, loading, rankError,
                                { rankRevision++ }, { keyDialog = true }, { selectedPlayer = it }, Modifier.weight(1f))
                        }
                    } else {
                        Column(Modifier.widthIn(max = 730.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            ChampionCard(catalog, catalogError, { catalogRevision++ }, { selectedChampion = it }, { allChampions = true })
                            LeaderboardCard(region, { region = it }, players, catalog?.version, loading, rankError,
                                { rankRevision++ }, { keyDialog = true }, { selectedPlayer = it })
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Label("Données officielles Riot Games · Solo / Duo", RiftColors.muted, 10)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                Label("RiftTracker", RiftColors.muted, 10)
                Spacer(Modifier.weight(1f))
                FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { about = true }) { Label("À propos · Riot Games", RiftColors.muted, 10) }
            }
        }
    }

    if (about) AlertDialog(
        onDismissRequest = { about = false }, title = { Text("À propos de RiftTracker") },
        text = { Text("RiftTracker n’est pas approuvé par Riot Games et ne reflète pas les opinions de Riot Games ou des personnes impliquées dans League of Legends. Riot Games et ses propriétés sont des marques de Riot Games, Inc.\n\nLes classements viennent de Riot. Aucune tierlist ou statistique globale de champion n’est inventée.") },
        confirmButton = { FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { about = false }) { Text("Fermer") } },
    )
}

@Composable
internal fun Wordmark(small: Boolean = false) {
    Row {
        val size = if (small) 14.sp else 48.sp
        Text("RIFT", color = RiftColors.text, fontSize = size, lineHeight = (size.value * 1.15).sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold)
        Text("TRACKER", color = RiftColors.purple, fontSize = size, lineHeight = (size.value * 1.15).sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Label(text: String, color: Color = RiftColors.text, size: Int = 12, bold: Boolean = false, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier, color = color, fontSize = size.sp, lineHeight = (size * 1.4).sp,
        letterSpacing = 0.sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
}

@Composable
private fun SearchBar(
    query: String, onQuery: (String) -> Unit, region: Region, onRegion: (Region) -> Unit,
    focus: FocusRequester, searching: Boolean, onFocus: (Boolean) -> Unit, onSearch: () -> Unit,
) {
    var regionMenu by remember { mutableStateOf(false) }
    Surface(color = RiftColors.panel, shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, RiftColors.border)) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Label("⌕", RiftColors.secondary, 26)
            Spacer(Modifier.width(14.dp))
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged { onFocus(it.isFocused) },
                textStyle = TextStyle(color = RiftColors.text, fontSize = 15.sp),
                cursorBrush = SolidColor(RiftColors.purple),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                decorationBox = { inner ->
                    Box { if (query.isEmpty()) Text("Rechercher un joueur ou un champion…", color = RiftColors.secondary, fontSize = 15.sp); inner() }
                },
            )
            Box {
                FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { regionMenu = true }) { Label("${region.name}  ⌄", size = 11, bold = true) }
                DropdownMenu(regionMenu, { regionMenu = false }) {
                    Region.entries.forEach { item -> DropdownMenuItem(text = { Text(item.name) }, onClick = {
                        onRegion(item); regionMenu = false
                    }) }
                }
            }
            if (query.isEmpty()) {
                Surface(color = RiftColors.elevated, shape = RoundedCornerShape(4.dp)) {
                    Text("Ctrl K", Modifier.padding(6.dp), fontSize = 10.sp, color = RiftColors.muted)
                }
            } else if (searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = onSearch) { Label("Chercher", RiftColors.purple, 11, true) }
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), color = RiftColors.panel, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, RiftColors.border)) {
        Column { content(); Box(Modifier.fillMaxWidth().height(3.dp).background(RiftColors.purple)) }
    }
}

@Composable
private fun ChampionCard(
    catalog: ChampionCatalog?, error: String?, retry: () -> Unit,
    select: (Champion) -> Unit, showAll: () -> Unit, modifier: Modifier = Modifier,
) = Panel(modifier) {
    Row(Modifier.fillMaxWidth().height(57.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Label("Champions & builds", size = 16, bold = true, modifier = Modifier.weight(1f))
        Surface(color = RiftColors.elevated, shape = RoundedCornerShape(4.dp)) {
            Text(catalog?.version?.let { "PATCH $it" } ?: "RIOT", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = RiftColors.purple, fontSize = 9.sp)
        }
    }
    HorizontalDivider(color = RiftColors.border)
    Row(Modifier.fillMaxWidth().height(31.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Label("CHAMPION", RiftColors.muted, 9, modifier = Modifier.weight(1f))
        Label("CLASSE", RiftColors.muted, 9)
    }
    when {
        error != null -> StatusArea(error, retry)
        catalog == null -> LoadingArea("Chargement des champions…")
        else -> {
            // Featured champions are a display choice, not a ranking or a tier assignment.
            val featured = listOf("Ahri", "Garen", "Jinx", "Syndra", "Ezreal")
                .mapNotNull { id -> catalog.champions.firstOrNull { it.id == id } }
            featured.forEachIndexed { index, champion ->
                Row(Modifier.fillMaxWidth().height(56.dp).clickable { select(champion) }.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChampionImage(champion, Modifier.size(34.dp))
                    Spacer(Modifier.width(12.dp))
                    Label(champion.name, bold = true, modifier = Modifier.weight(1f))
                    Label(champion.tags.firstOrNull().orEmpty(), RiftColors.secondary, 11)
                }
                if (index < featured.lastIndex) HorizontalDivider(color = RiftColors.border)
            }
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 18.dp, vertical = 8.dp)) {
        Label("Tier et winrate global : non fournis par Riot.", RiftColors.muted, 10)
    }
    FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = showAll, modifier = Modifier.fillMaxWidth().height(40.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) { Label("Tous les champions", RiftColors.purple, 11, true, Modifier.weight(1f)); Label("›", RiftColors.purple, 16) }
    }
}

@Composable
private fun LeaderboardCard(
    region: Region, onRegion: (Region) -> Unit, players: List<Player>, version: String?,
    loading: Boolean, error: String?, retry: () -> Unit, configureKey: () -> Unit,
    select: (Player) -> Unit, modifier: Modifier = Modifier,
) = Panel(modifier) {
    Row(Modifier.fillMaxWidth().height(57.dp)) {
        Region.entries.forEach { item ->
            Box(Modifier.weight(1f).fillMaxHeight().background(if (region == item) RiftColors.elevated else RiftColors.panel)
                .clickable { onRegion(item) }, contentAlignment = Alignment.Center) {
                Label(item.name, if (region == item) RiftColors.text else RiftColors.secondary, 12, true)
            }
        }
    }
    HorizontalDivider(color = RiftColors.border)
    Row(Modifier.fillMaxWidth().height(31.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Label("JOUEUR", RiftColors.muted, 9, modifier = Modifier.weight(1f))
        Label("CLASSEMENT", RiftColors.muted, 9, modifier = Modifier.width(116.dp))
        Label("WR", RiftColors.muted, 9, modifier = Modifier.width(42.dp))
    }
    when {
        loading -> LoadingArea("Chargement du top Challenger…")
        error != null -> StatusArea(error, retry, configureKey)
        players.isEmpty() -> StatusArea("Aucun joueur classé disponible pour cette région.", retry)
        else -> players.forEachIndexed { index, player ->
            Row(Modifier.fillMaxWidth().height(56.dp).clickable { select(player) }.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Label("${index + 1}", RiftColors.muted, 11, modifier = Modifier.width(25.dp))
                PlayerImage(player, version, Modifier.size(32.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(player.displayName, color = RiftColors.gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Label(player.tagLine?.let { "#$it" }.orEmpty(), RiftColors.muted, 10)
                }
                Row(Modifier.width(116.dp), verticalAlignment = Alignment.CenterVertically) {
                    OfficialImage("Rang Challenger", Modifier.size(24.dp), localPath = "images/emblem-challenger.png", imageScale = 2.7f, backgroundColor = Color.Transparent)
                    Spacer(Modifier.width(5.dp))
                    Label("${player.leaguePoints} LP", RiftColors.aqua, 12, true)
                }
                Surface(color = RiftColors.elevated, shape = RoundedCornerShape(4.dp)) {
                    Text(player.winRate?.let { "$it%" } ?: "—", Modifier.width(42.dp).padding(vertical = 5.dp), textAlign = TextAlign.Center, fontSize = 11.sp, color = RiftColors.text)
                }
            }
            if (index < players.lastIndex) HorizontalDivider(color = RiftColors.border)
        }
    }
    Box(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
        Label("Top 5 Challenger · Classé Solo / Duo", RiftColors.muted, 10)
    }
    FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = retry, modifier = Modifier.fillMaxWidth().height(40.dp)) {
        Label("Actualiser le classement", RiftColors.purple, 11, true)
    }
}

@Composable
private fun LoadingArea(message: String) {
    Column(Modifier.fillMaxWidth().height(284.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        Spacer(Modifier.height(16.dp)); Label(message, RiftColors.secondary, 12)
    }
}

@Composable
private fun StatusArea(message: String, retry: () -> Unit, configure: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().height(284.dp).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(message, color = RiftColors.secondary, fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Row { FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = retry) { Text("Réessayer") }; if (configure != null) FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = configure) { Text("Clé API") } }
    }
}

@Composable
internal fun ChampionImage(champion: Champion, modifier: Modifier) = OfficialImage(
    champion.name, modifier, champion.localImage, champion.imageUrl, champion.name.take(2),
)

@Composable
internal fun PlayerImage(player: Player, version: String?, modifier: Modifier) = OfficialImage(
    "Icône de ${player.displayName}", modifier,
    url = if (version != null && player.profileIconId != null) "https://ddragon.leagueoflegends.com/cdn/$version/img/profileicon/${player.profileIconId}.png" else null,
    fallback = player.displayName.take(2),
)

@Composable
private fun ApiKeyDialog(currentKey: String, dismiss: () -> Unit, save: (String) -> Unit) {
    var draft by remember { mutableStateOf(currentKey) }
    AlertDialog(
        onDismissRequest = dismiss, title = { Text("Clé API Riot") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("La clé reste en mémoire pour cette session. Tu peux aussi définir RIOT_API_KEY avant de lancer l’application.", fontSize = 12.sp)
            FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { draft = AppConfig.riotKey() }) { Text("Relire .env") }
            OutlinedTextField(draft, { draft = it }, singleLine = true, label = { Text("Clé de développement") }, visualTransformation = PasswordVisualTransformation())
        } },
        confirmButton = { FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { save(draft.trim()) }, enabled = draft.trim().startsWith("RGAPI-")) { Text("Utiliser cette clé") } },
        dismissButton = { FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = dismiss) { Text("Annuler") } },
    )
}

