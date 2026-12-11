package fr.rifttracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import fr.rifttracker.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/** Compact search shared by profile subpages. Identity suggestions never pretend to be live ranks. */
@Composable
internal fun PlayerQuickSearch(api: RiotApi, database: PlayerDatabase, region: Region, select: (Player) -> Unit) {
    var query by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    var matches by remember { mutableStateOf<List<PlayerIdentity>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var suggesting by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    val loading = suggesting || submitting
    var resolved by remember { mutableStateOf<Player?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(query, region, api, open) {
        if (!open) { suggesting = false; return@LaunchedEffect }
        error = null; matches = emptyList(); resolved = null; suggesting = false
        if (query.isBlank()) return@LaunchedEffect
        try {
            delay(150)
            if (region == Region.EUW) matches = database.search(query)
            if (runCatching { parseRiotId(query) }.isSuccess) {
                suggesting = true
                delay(350)
                val result = api.findPlayer(query, region)
                coroutineContext.ensureActive()
                resolved = result
                matches = listOf(PlayerIdentity(result.puuid, result.displayName, result.tagLine.orEmpty()))
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (problem: Exception) { error = problem.message }
        finally { suggesting = false }
    }
    fun submit(id: String) {
        if (submitting) return
        open = false
        val cached = resolved?.takeIf { it.riotId.equals(id, true) }
        if (cached != null) { select(cached); query = ""; return }
        scope.launch {
            submitting = true; error = null
            try { select(api.findPlayer(id, region)); query = "" }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (problem: Exception) { error = problem.message }
            finally { submitting = false }
        }
    }
    BoxWithConstraints(Modifier.widthIn(max = 390.dp).fillMaxWidth()) {
        Surface(color = RiftColors.panel, shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, if (focused) RiftColors.purple.copy(alpha = 0.65f) else RiftColors.border)) {
            Row(Modifier.fillMaxWidth().height(42.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchGlyph()
                BasicTextField(query, { query = it; open = true }, singleLine = true,
                    modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = RiftColors.text, fontSize = 12.sp, lineHeight = 18.sp),
                    cursorBrush = SolidColor(RiftColors.purple),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit(query) }),
                    decorationBox = { inner -> Box {
                        if (query.isEmpty()) Label("Rechercher un joueur…", RiftColors.secondary, 12, maxLines = 1)
                        inner()
                    } })
                if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { submit(query) }, enabled = query.isNotBlank(),
                    modifier = Modifier.height(28.dp), contentPadding = PaddingValues(0.dp)) { Label(region.name, RiftColors.purple, 10) }
            }
        }
        DropdownMenu(focused && (open || error != null) && query.isNotBlank(), { open = false; error = null },
            modifier = Modifier.width(maxWidth), containerColor = RiftColors.elevated,
            properties = androidx.compose.ui.window.PopupProperties(focusable = false)) {
            matches.forEach { identity -> DropdownMenuItem(
                text = { Column { Label(identity.riotId, size = 12, bold = true); Label(region.name, RiftColors.muted, 10) } },
                onClick = { submit(identity.riotId) }, enabled = !loading,
            ) }
            if (loading) Label("Recherche Riot…", RiftColors.secondary, 11, modifier = Modifier.padding(12.dp))
            error?.let { Label(it, lossColor, 11, modifier = Modifier.padding(12.dp)) }
            if (matches.isEmpty() && !loading && error == null) Label("Saisis un pseudo#tag complet pour un autre joueur.", RiftColors.secondary, 11, modifier = Modifier.padding(12.dp))
        }
    }
}
