package fr.rifttracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import fr.rifttracker.data.*
import java.text.Normalizer
import java.util.Locale

@Composable
internal fun ChampionsScreen(catalog: ChampionCatalog?, error: String?, initialChampion: Champion?, onBack: () -> Unit, retry: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(initialChampion) }
    fun normalize(text: String) = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFKD).replace(Regex("\\p{M}+"), "")
    val roles = listOf(null to "Tous", "Fighter" to "Combattants", "Mage" to "Mages", "Assassin" to "Assassins", "Marksman" to "Tireurs", "Tank" to "Tanks", "Support" to "Supports")
    val champions = catalog?.champions.orEmpty().filter {
        normalize(it.name).contains(normalize(query.trim())) && (selectedRole == null || selectedRole in it.tags)
    }
    Surface(color = RiftColors.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = onBack, contentPadding = PaddingValues(0.dp), modifier = Modifier.height(32.dp)) { Wordmark(true) }
                FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = onBack, modifier = Modifier.height(32.dp)) { Label("Retour à l’accueil", RiftColors.secondary, 12) }
                Spacer(Modifier.weight(1f))
                Label(catalog?.version?.let { "PATCH $it" }.orEmpty(), RiftColors.muted, 10)
            }
            HorizontalDivider(color = RiftColors.border)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Label("Champions", size = 26, bold = true)
                    Label("Catalogue officiel League of Legends · ${catalog?.champions?.size ?: 0} champions", RiftColors.secondary, 12)
                }
                Surface(Modifier.width(320.dp), color = RiftColors.panel, shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, RiftColors.border)) {
                    Row(Modifier.height(42.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SearchGlyph()
                        BasicTextField(query, { query = it }, singleLine = true, modifier = Modifier.weight(1f),
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = RiftColors.text), cursorBrush = SolidColor(RiftColors.purple),
                            decorationBox = { inner -> Box { if (query.isEmpty()) Label("Rechercher un champion…", RiftColors.muted, 12); inner() } })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                roles.forEach { (role, title) -> CompactTab(title, selectedRole == role, { selectedRole = role }) }
            }
            selected?.let { champion ->
                Surface(color = RiftColors.panel, shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, RiftColors.border)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        ChampionImage(champion, Modifier.size(64.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Label(champion.name, size = 20, bold = true)
                            Label(champion.title, RiftColors.secondary, 12)
                            Label(champion.tags.joinToString(" / ") { tag -> roles.firstOrNull { it.first == tag }?.second ?: tag }, RiftColors.purple, 11)
                        }
                        FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = { selected = null }) { Label("Fermer le détail", RiftColors.secondary, 11) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Label("${champions.size} résultats", RiftColors.secondary, 11)
                Label("A–Z", RiftColors.muted, 10)
            }
            when {
                error != null -> InlineError(error, retry)
                catalog == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                champions.isEmpty() -> Label("Aucun champion ne correspond à cette recherche.", RiftColors.secondary, 13)
                else -> LazyVerticalGrid(columns = GridCells.Adaptive(210.dp), modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(champions, key = { it.id }) { champion ->
                        Surface(color = if (selected?.id == champion.id) RiftColors.elevated else RiftColors.panel,
                            shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, if (selected?.id == champion.id) RiftColors.purple else RiftColors.border)) {
                            Row(Modifier.fillMaxWidth().height(80.dp).clickable { selected = champion }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ChampionImage(champion, Modifier.size(44.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Label(champion.name, size = 13, bold = true, maxLines = 1)
                                    Label(champion.tags.joinToString(" / ") { tag -> roles.firstOrNull { it.first == tag }?.second ?: tag }, RiftColors.secondary, 10, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
