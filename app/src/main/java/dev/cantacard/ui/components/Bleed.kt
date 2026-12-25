package dev.cantacard.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp

/** Allarga il contenuto di [side] per lato, oltre i margini di chi lo contiene (righe che scorrono di lato). */
fun Modifier.bleed(side: Dp): Modifier = layout { measurable, constraints ->
    val bleed = (side * 2).roundToPx()
    val width = constraints.maxWidth + bleed
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed / 2, 0) }
}
