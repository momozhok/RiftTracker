package fr.rifttracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import fr.rifttracker.data.*

internal val winColor = Color(0xFF9DADE8)
internal val lossColor = Color(0xFFE29393)
internal val winBackground = Color(0xFF2B3451)
internal val lossBackground = Color(0xFF4A3138)

internal fun rankColor(tier: String) = when (tier) {
    "GOLD" -> Color(0xFFD9BA58); "EMERALD" -> Color(0xFF51BF92)
    "SILVER" -> Color(0xFFAFBEC5); "BRONZE" -> Color(0xFFB58763)
    "PLATINUM" -> Color(0xFF71BDBA); "DIAMOND" -> Color(0xFF8EA5F0)
    "MASTER" -> Color(0xFFC28AE2); "GRANDMASTER" -> Color(0xFFDC7777)
    "CHALLENGER" -> Color(0xFFDEBC66); else -> RiftColors.secondary
}

@Composable
internal fun DashboardCard(modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(16.dp), spacing: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), color = RiftColors.panel, shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, RiftColors.border)) {
        Column(Modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

@Composable
internal fun SectionTitle(text: String) = Label(text.uppercase(), RiftColors.purple, 10, true)

@Composable
internal fun MatchChampion(name: String, version: String?, size: Int, catalog: ChampionCatalog? = null) {
    val champion = catalog?.champions?.firstOrNull { it.id == name }
    OfficialImage(name, Modifier.size(size.dp), localPath = "images/champion-$name.png",
        url = champion?.imageUrl ?: version?.let { "https://ddragon.leagueoflegends.com/cdn/$it/img/champion/${if (name == "FiddleSticks") "Fiddlesticks" else name}.png" }, fallback = name.take(2))
}

@Composable
internal fun ItemBuild(items: List<Int>, version: String?, size: Int = 22) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        items.forEach { id ->
            if (id == 0) Box(Modifier.size(size.dp).background(RiftColors.background, RoundedCornerShape(3.dp)))
            else OfficialImage("Objet $id", Modifier.size(size.dp), url = version?.let { "https://ddragon.leagueoflegends.com/cdn/$it/img/item/$id.png" }, fallback = "·")
        }
    }
}

@Composable
internal fun PercentageStat(value: Int?, color: Color, size: Int = 56) {
    Column(Modifier.width(size.dp).height(48.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(value?.let { "$it%" } ?: "—", color, if (size > 45) 16 else 12, true, maxLines = 1)
        Box(Modifier.fillMaxWidth().height(3.dp).background(RiftColors.background)) {
            if (value != null && value > 0) Box(Modifier.fillMaxWidth(value.coerceIn(0,100) / 100f).fillMaxHeight().background(color))
        }
    }
}

@Composable
internal fun InlineError(message: String, retry: () -> Unit) = DashboardCard {
    Label(message, lossColor, 12)
    FlatTextButton(shape = androidx.compose.ui.graphics.RectangleShape, onClick = retry) { Label("Réessayer", RiftColors.purple, 11, true) }
}

@Composable
internal fun CompactTab(text: String, selected: Boolean, onClick: () -> Unit, underline: Boolean = false) {
    Box(Modifier.width(IntrinsicSize.Max).height(32.dp).widthIn(min = 40.dp)
        .clip(androidx.compose.ui.graphics.RectangleShape)
        .background(if (selected && !underline) RiftColors.elevated else Color.Transparent)
        .selectable(selected = selected, role = Role.Tab, onClick = onClick)
        .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Label(text, if (selected) RiftColors.purple else RiftColors.secondary, 11, selected, maxLines = 1)
        if (selected && underline) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(RiftColors.purple))
    }
}

@Composable
internal fun SearchGlyph() {
    Canvas(Modifier.size(18.dp)) {
        drawCircle(RiftColors.muted, 5.dp.toPx(), Offset(7.dp.toPx(), 7.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        drawLine(RiftColors.muted, Offset(11.dp.toPx(), 11.dp.toPx()), Offset(16.dp.toPx(), 16.dp.toPx()), 1.5.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
internal fun ChevronGlyph(expanded: Boolean) {
    Canvas(Modifier.size(16.dp)) {
        val edge = if (expanded) 10.dp.toPx() else 6.dp.toPx()
        val middle = if (expanded) 6.dp.toPx() else 10.dp.toPx()
        drawLine(RiftColors.secondary, Offset(4.dp.toPx(), edge), Offset(8.dp.toPx(), middle), 1.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(RiftColors.secondary, Offset(8.dp.toPx(), middle), Offset(12.dp.toPx(), edge), 1.5.dp.toPx(), cap = StrokeCap.Round)
    }
}
