@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package dev.gaboron.spwlyrics.integration.composeui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.Card
import com.moriafly.salt.ui.ControlSize
import com.moriafly.salt.ui.LocalContentColor
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DesktopIconButton(label: String, glyph: DesktopGlyph, click: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true) {
    DesktopTooltip(label) {
        Button(
            onClick = click,
            enabled = enabled,
            appearance = ButtonAppearance.Subtle,
            size = ControlSize.Small,
            modifier = modifier.size(36.dp).semantics { contentDescription = label },
        ) {
            DesktopIcon(glyph, LocalContentColor.current)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DesktopTooltip(label: String, content: @Composable () -> Unit) {
    TooltipArea(tooltip = {
        Card(shape = SaltTheme.shapes.medium, color = SaltTheme.colors.popup, border = null) {
            Box(Modifier.padding(8.dp)) {
                Text(label, style = SaltTheme.textStyles.sub)
            }
        }
    }, content = content)
}
