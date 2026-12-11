package fr.rifttracker.ui

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.launch

/** Desktop feedback: a flat rectangular overlay, with no circular ripple. */
internal object FlatHover : IndicationNodeFactory {
    override fun equals(other: Any?) = other === this
    override fun hashCode() = System.identityHashCode(this)
    override fun create(interactionSource: InteractionSource): DelegatableNode = FlatHoverNode(interactionSource)
}

private class FlatHoverNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private var hovered = false
    private var focused = false
    private var pressed = false

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { interaction ->
                when (interaction) {
                    is HoverInteraction.Enter -> hovered = true
                    is HoverInteraction.Exit -> hovered = false
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                    is PressInteraction.Press -> pressed = true
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val alpha = when { pressed -> 0.12f; hovered || focused -> 0.06f; else -> 0f }
        if (alpha > 0f) drawRect(Color.White.copy(alpha = alpha))
    }
}

@androidx.compose.runtime.Composable
internal fun FlatTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.ui.graphics.RectangleShape,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.material3.ButtonDefaults.TextButtonContentPadding,
    content: @androidx.compose.runtime.Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    androidx.compose.material3.TextButton(onClick = onClick, enabled = enabled, shape = shape,
        modifier = modifier.indication(source, FlatHover), interactionSource = source,
        contentPadding = contentPadding, content = content)
}

@androidx.compose.runtime.Composable
internal fun FlatOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.ui.graphics.RectangleShape,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.material3.ButtonDefaults.ContentPadding,
    content: @androidx.compose.runtime.Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val source = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    androidx.compose.material3.OutlinedButton(onClick = onClick, enabled = enabled, shape = shape,
        modifier = modifier.indication(source, FlatHover), interactionSource = source,
        contentPadding = contentPadding, content = content)
}
