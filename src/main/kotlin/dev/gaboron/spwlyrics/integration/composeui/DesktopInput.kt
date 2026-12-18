@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package dev.gaboron.spwlyrics.integration.composeui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.moriafly.salt.ui.Card
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.ItemEdit
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.UnstableSaltUiApi

/** One Salt [Card] frame per input, with the same visible surface for empty and populated fields. */
@Composable
private fun DesktopInputCard(invalid: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val stroke by animateColorAsState(when {
        invalid -> DesktopColors.Error
        focused -> DesktopColors.Accent
        else -> SaltTheme.colors.stroke
    }, tween(150), label = "input focus")
    Card(
        modifier = modifier.onFocusChanged { focused = it.hasFocus },
        shape = SaltTheme.shapes.medium,
        color = DesktopColors.Surface,
        border = BorderStroke(crispDp(1.dp), stroke),
    ) {
        content()
    }
}

@OptIn(UnstableSaltUiApi::class)
@Composable
internal fun DesktopField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier,
    placeholder: String = "", enabled: Boolean = true, onEnter: () -> Unit = {},
    glyph: DesktopGlyph? = null, suffix: String? = null, invalid: Boolean = false) {
    DesktopInputCard(invalid, modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).onPreviewKeyEvent {
            if (it.type == KeyEventType.KeyDown && it.key in listOf(Key.Enter, Key.NumPadEnter) && !it.isCtrlPressed) {
                onEnter(); true
            } else false
        }, verticalAlignment = Alignment.CenterVertically) {
            if (glyph != null) Icon(glyph.vector, contentDescription = null,
                modifier = Modifier.padding(start = 12.dp).size(16.dp), tint = DesktopColors.Muted)
            ItemEdit(
                text = value,
                onChange = onValueChange,
                modifier = Modifier.weight(1f),
                hint = placeholder.takeIf { it.isNotEmpty() },
                hintColor = DesktopColors.Muted,
                readOnly = !enabled,
                actionContent = suffix?.let { text ->
                    {
                        Text(text, color = DesktopColors.Muted, style = SaltTheme.textStyles.sub,
                            modifier = Modifier.padding(start = 4.dp))
                    }
                },
            )
        }
    }
}

@OptIn(UnstableSaltUiApi::class)
@Composable
internal fun DesktopTextArea(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, placeholder: String = "", invalid: Boolean = false, growWithContent: Boolean = false) {
    // Salt ItemEdit wraps a multi-line BasicTextField (singleLine = false, unbounded maxLines);
    // the scroll viewport and desktop scrollbar stay outside the Salt card so wheel scrolling works.
    val scroll = rememberScrollState()
    DesktopInputCard(invalid, modifier) {
        if (growWithContent) {
            Box(Modifier.fillMaxWidth().heightIn(min = 40.dp), contentAlignment = Alignment.CenterStart) {
                ItemEdit(
                    text = value,
                    onChange = onChange,
                    modifier = Modifier.fillMaxWidth(),
                    hint = placeholder.takeIf { it.isNotEmpty() },
                    hintColor = DesktopColors.Muted,
                    readOnly = !enabled,
                )
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val viewportHeight = maxHeight
                Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    // Give the Salt edit field at least the viewport height so clicking anywhere in
                    // the box focuses the text and the caret lands where the user clicked.
                    ItemEdit(
                        text = value,
                        onChange = onChange,
                        modifier = Modifier.fillMaxWidth().heightIn(min = viewportHeight),
                        hint = null,
                        hintColor = DesktopColors.Muted,
                        readOnly = !enabled,
                    )
                }
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    // Salt's inline hint centers itself inside a tall edit field; keep the
                    // placeholder top-left like the editor's text so the empty box reads as before.
                    Text(
                        placeholder,
                        style = SaltTheme.textStyles.main,
                        color = DesktopColors.Muted,
                        modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 8.dp),
                    )
                }
                VerticalScrollbar(
                    rememberScrollbarAdapter(scroll),
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(4.dp),
                )
            }
        }
    }
}
