package dev.gaboron.spwlyrics.integration.manualui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.LocalContentColor
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.UnstableSaltUiApi
import com.moriafly.salt.ui.popup.PopupActionMenu
import dev.gaboron.spwlyrics.domain.LyricsPart
import dev.gaboron.spwlyrics.domain.availableParts
import dev.gaboron.spwlyrics.integration.composeui.DesktopGlyph
import dev.gaboron.spwlyrics.integration.composeui.DesktopIcon
import dev.gaboron.spwlyrics.integration.composeui.DesktopTooltip
import dev.gaboron.spwlyrics.integration.tutorialui.tutorialTarget

@OptIn(UnstableSaltUiApi::class)
@Composable
internal fun ManualApplyLyrics(controller: ManualSearchController) {
    val state = controller.state
    val document = state.document
    val available = remember(document) { document?.availableParts().orEmpty() }
    val defaults = controller.defaultContent
    val defaultSelection = defaults.availableIn(available)
    val applied = state.appliedContentIn(available)
    val defaultApplied = applied == defaultSelection
    val enabled = state.canMutate && available.isNotEmpty()
    var open by remember(state.selected?.candidate?.remoteId, state.selected?.candidate?.source) { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<LyricsPart>()) }

    Box(Modifier.tutorialTarget(ManualTutorialTarget.APPLY)) {
        DesktopTooltip("仅更改当前歌曲使用的歌词，不修改歌曲文件") {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    { controller.apply() },
                    Modifier,
                    enabled && defaultSelection.parts.isNotEmpty() && !defaultApplied,
                    ButtonAppearance.Filled,
                ) {
                    val ink = LocalContentColor.current
                    DesktopIcon(DesktopGlyph.Check, ink)
                    Spacer(Modifier.width(6.dp))
                    Text(if (defaultApplied) "已应用" else "应用歌词", color = ink, maxLines = 1)
                }
                Button(
                    {
                        selected = applied?.parts ?: defaultSelection.parts
                        open = true
                    },
                    Modifier.size(36.dp).semantics { contentDescription = "选择要应用的歌词内容" },
                    enabled,
                    ButtonAppearance.Filled,
                ) {
                    DesktopIcon(DesktopGlyph.Dropdown, LocalContentColor.current, Modifier.size(16.dp))
                }
            }
        }
        PopupActionMenu(open && enabled, { open = false }) {
            for (part in LyricsPart.entries) {
                val label = when (part) {
                    LyricsPart.ORIGINAL -> "歌词正文"
                    LyricsPart.TRANSLATION -> "翻译"
                    LyricsPart.ROMANIZATION -> "音译"
                }
                toggleItem(
                    text = { Text(label) },
                    checked = part in selected,
                    onCheckedChange = { checked -> selected = if (checked) selected + part else selected - part },
                    enabled = part in available,
                    closeOnClick = false,
                )
            }
            divider()
            item(
                text = { Text("应用所选内容") },
                onClick = { controller.apply(selected) },
                enabled = selected.any { it in available } && defaults.copy(parts = selected).availableIn(available) != applied,
            )
        }
    }
}
