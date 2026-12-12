package com.github.kr328.clash.presentation.screens

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens

internal val LocalDockPadding = staticCompositionLocalOf { 0.dp }

@Composable
internal fun Modifier.glassCanvas(): Modifier {
    val c = MaterialTheme.colorScheme
    if (c.background == Color.Black) return background(Color.Black)
    return drawWithCache {
        val top = Brush.radialGradient(
            listOf(c.primary.copy(alpha = .18f), Color.Transparent),
            Offset(size.width * .12f, 0f), size.width * .96f
        )
        val bottom = Brush.radialGradient(
            listOf(c.tertiary.copy(alpha = .16f), Color.Transparent),
            Offset(size.width * .94f, size.height * .84f), size.width * .92f
        )
        onDrawBehind {
            drawRect(c.background)
            drawRect(top)
            drawRect(bottom)
        }
    }
}

@Composable
internal fun glassTint(): Color {
    val c = MaterialTheme.colorScheme
    return if (c.surface.luminance() < .5f) c.surfaceContainerHigh.copy(alpha = .74f)
    else Color.White.copy(alpha = .68f)
}

@Composable
internal fun glassEdge(): BorderStroke {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    return BorderStroke(1.dp, Brush.linearGradient(listOf(
        Color.White.copy(alpha = if (dark) .26f else .94f),
        MaterialTheme.colorScheme.outline.copy(alpha = .10f),
        Color.White.copy(alpha = if (dark) .09f else .65f)
    )))
}

@Composable
internal fun GlassDock(
    backdrop: LayerBackdrop,
    useGlass: Boolean,
    destinations: List<Triple<String, ImageVector, String>>,
    route: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val tint = c.surface.copy(alpha = if (c.surface.luminance() < .5f) .72f else .62f)
    val material = if (useGlass && Build.VERSION.SDK_INT >= 31) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { CircleShape },
            effects = {
                blur(10.dp.toPx())
                lens(14.dp.toPx(), 20.dp.toPx(), depthEffect = true)
            },
            onDrawSurface = { drawRect(tint) }
        )
    } else Modifier.clip(CircleShape).background(c.surfaceContainerHigh).border(glassEdge(), CircleShape)
    val selected = destinations.indexOfFirst { it.first == route }.coerceAtLeast(0)
    val position by animateFloatAsState(
        selected.toFloat(), spring(dampingRatio = .82f, stiffness = 460f), label = "tab"
    )
    BoxWithConstraints(modifier.widthIn(max = 388.dp).fillMaxWidth().then(material).padding(5.dp)) {
        val tabWidth = maxWidth / destinations.size
        Box(Modifier.matchParentSize().offset { androidx.compose.ui.unit.IntOffset((tabWidth.toPx() * position).toInt(), 0) }) {
            Box(Modifier.width(tabWidth).fillMaxHeight().clip(CircleShape)
                .background(c.primary.copy(alpha = .15f)).border(glassEdge(), CircleShape))
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            destinations.forEach { (id, icon, label) ->
                val active = id == route
                val color = if (active) c.primary else c.onSurface
                Column(
                    Modifier.weight(1f).clip(CircleShape)
                        .selectable(active, role = Role.Tab, onClick = { onSelect(id) })
                        .heightIn(min = 54.dp).padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
                    Text(label, color = color, style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}
