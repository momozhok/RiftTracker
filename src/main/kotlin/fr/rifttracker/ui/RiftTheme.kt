package fr.rifttracker.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

object RiftColors {
    val background = Color(0xFF111416)
    val panel = Color(0xFF1B1E23)
    val elevated = Color(0xFF252930)
    val border = Color(0xFF2C3038)
    val text = Color(0xFFF0F1F4)
    val secondary = Color(0xFFA6ABB5)
    val muted = Color(0xFF727985)
    val purple = Color(0xFFB48AF7)
    val gold = Color(0xFFDEBC66)
    val aqua = Color(0xFF88C7D7)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiftTheme(content: @Composable () -> Unit) {
    val inter = FontFamily(
        Font(resource = "fonts/Inter-Regular.otf", weight = FontWeight.Normal),
        Font(resource = "fonts/Inter-SemiBold.otf", weight = FontWeight.SemiBold),
    )
    val defaults = Typography()
    val typography = Typography(
        displayLarge = defaults.displayLarge.copy(fontFamily = inter),
        displayMedium = defaults.displayMedium.copy(fontFamily = inter),
        displaySmall = defaults.displaySmall.copy(fontFamily = inter),
        headlineLarge = defaults.headlineLarge.copy(fontFamily = inter),
        headlineMedium = defaults.headlineMedium.copy(fontFamily = inter),
        headlineSmall = defaults.headlineSmall.copy(fontFamily = inter),
        titleLarge = defaults.titleLarge.copy(fontFamily = inter),
        titleMedium = defaults.titleMedium.copy(fontFamily = inter),
        titleSmall = defaults.titleSmall.copy(fontFamily = inter),
        bodyLarge = defaults.bodyLarge.copy(fontFamily = inter),
        bodyMedium = defaults.bodyMedium.copy(fontFamily = inter),
        bodySmall = defaults.bodySmall.copy(fontFamily = inter),
        labelLarge = defaults.labelLarge.copy(fontFamily = inter),
        labelMedium = defaults.labelMedium.copy(fontFamily = inter),
        labelSmall = defaults.labelSmall.copy(fontFamily = inter),
    )
    MaterialTheme(
        typography = typography,
        shapes = Shapes(extraSmall = RoundedCornerShape(3.dp), small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(4.dp), large = RoundedCornerShape(6.dp), extraLarge = RoundedCornerShape(6.dp)),
        colorScheme = darkColorScheme(
            primary = RiftColors.purple,
            background = RiftColors.background,
            surface = RiftColors.panel,
            onSurface = RiftColors.text,
            onBackground = RiftColors.text,
            outline = RiftColors.border,
        ),
        content = {
            CompositionLocalProvider(LocalRippleConfiguration provides null, LocalIndication provides FlatHover) {
                content()
            }
        },
    )
}
