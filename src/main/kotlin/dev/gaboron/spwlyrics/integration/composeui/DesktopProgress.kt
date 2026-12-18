@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package dev.gaboron.spwlyrics.integration.composeui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.moriafly.salt.ui.Card
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.animateInfiniteRotationState

/**
 * SaltUI 3.1.0-alpha02 exposes no progress/loading component, so the progress bar is composed
 * from Salt [Card] surfaces and Salt colours instead of drawing on a Canvas.
 */
@Composable
internal fun DesktopLinearProgressIndicator(
    progress: Float? = null,
    modifier: Modifier = Modifier,
    color: Color = SaltTheme.colors.highlight,
    trackColor: Color = SaltTheme.colors.stroke,
    height: Dp = 4.dp,
) {
    val trackHeight = crispDp(height)
    val shape = RoundedCornerShape(50)
    Card(modifier = modifier.fillMaxWidth().height(trackHeight), shape = shape, color = trackColor, border = null) {
        if (progress != null) {
            Card(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight(), shape = shape, color = color, border = null) {}
        } else {
            val transition = rememberInfiniteTransition(label = "linear progress")
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
                label = "linear phase",
            )
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val bar = maxWidth * 0.3f
                val x = (maxWidth + bar) * phase - bar
                Card(Modifier.offset(x = x).width(bar).fillMaxHeight(), shape = shape, color = color, border = null) {}
            }
        }
    }
}

/** Salt Icon + Salt's infinite rotation animation; no Canvas spinner is needed. */
@Composable
internal fun DesktopCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = SaltTheme.colors.highlight,
) {
    val angle by animateInfiniteRotationState(key = Unit, rotating = true, repeatDuration = 900)
    Icon(
        imageVector = DesktopGlyph.Loader.vector,
        contentDescription = null,
        modifier = modifier.rotate(angle),
        tint = color,
    )
}
