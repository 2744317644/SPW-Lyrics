package dev.gaboron.spwlyrics.integration.composeui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun DesktopButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, primary: Boolean = false, loading: Boolean = false,
    glyph: DesktopGlyph? = null,
    sizeAlignment: Alignment = Alignment.TopStart,
) {
    com.moriafly.salt.ui.Button(onClick, modifier = modifier
        .animateContentSize(tween(160), alignment = sizeAlignment), enabled = enabled,
        appearance = if (primary) com.moriafly.salt.ui.ButtonAppearance.Filled else com.moriafly.salt.ui.ButtonAppearance.Subtle) {
        val ink by animateColorAsState(com.moriafly.salt.ui.LocalContentColor.current, tween(150), label = "button ink")
        DesktopButtonIndicator(loading, glyph, ink)
        Crossfade(text, animationSpec = tween(140), label = "button label") { Text(it, color = ink, maxLines = 1) }
    }
}

@Composable
internal fun EmptyWorkspace(title: String, detail: String = "", loading: Boolean = false, glyph: DesktopGlyph = DesktopGlyph.Search) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (loading) DesktopCircularProgressIndicator(Modifier.size(24.dp), color = SaltTheme.colors.highlight)
        else DesktopIcon(glyph, SaltTheme.colors.subText, Modifier.size(32.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, color = SaltTheme.colors.text)
        if (detail.isNotBlank()) { Spacer(Modifier.height(7.dp)); Text(detail, style = SaltTheme.textStyles.sub, color = SaltTheme.colors.subText) }
    }
}
