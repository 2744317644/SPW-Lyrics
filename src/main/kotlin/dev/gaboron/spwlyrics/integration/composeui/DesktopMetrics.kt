@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package dev.gaboron.spwlyrics.integration.composeui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import com.moriafly.salt.ui.Card
import com.moriafly.salt.ui.ItemDivider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Snaps a dp value to whole physical pixels so 1dp borders never stop at 1.5px. */
@Composable
internal fun crispDp(value: Dp): Dp {
    val density = LocalDensity.current
    return with(density) {
        (value.value * density.density).roundToInt().coerceAtLeast(1).toDp()
    }
}

@Composable
internal fun Modifier.crispHairlineBorder(width: Dp, color: Color, shape: Shape): Modifier =
    border(crispDp(width), color, shape)

@Composable
internal fun VerticalHairline(color: Color, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxHeight().width(crispDp(1.dp)), shape = RectangleShape, color = color, border = null) {}
}

@Composable
internal fun HorizontalHairline(color: Color, modifier: Modifier = Modifier) {
    ItemDivider(modifier.fillMaxWidth(), color = color, startIndent = 0.dp)
}

/** Snaps a font size in sp to a whole number of physical pixels at the current density. */
@Composable
internal fun crispSp(value: Float): TextUnit {
    val density = LocalDensity.current
    return with(density) {
        value.sp.toPx().roundToInt().coerceAtLeast(1).toSp()
    }
}

@Composable
internal fun crispTextUnit(unit: TextUnit): TextUnit {
    if (unit == TextUnit.Unspecified) return unit
    val density = LocalDensity.current
    return with(density) {
        val px = unit.toPx()
        if (px.isFinite() && px > 0f) px.roundToInt().coerceAtLeast(1).toSp() else unit
    }
}

/** Pure-pixel snap for Canvas/DrawScope code, where composable helpers are unavailable. */
internal fun snapPx(value: Float): Float = value.roundToInt().coerceAtLeast(1).toFloat()
