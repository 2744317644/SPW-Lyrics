@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package dev.gaboron.spwlyrics.integration.timingui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moriafly.salt.ui.Card
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import dev.gaboron.spwlyrics.codec.LyricEditTime
import dev.gaboron.spwlyrics.domain.EditableLyricWord
import dev.gaboron.spwlyrics.integration.composeui.crispDp
import dev.gaboron.spwlyrics.integration.composeui.crispSp

@Composable
internal fun TimingWordCell(word: EditableLyricWord, selected: Boolean, playing: Boolean, enabled: Boolean,
    choose: () -> Unit, modifier: Modifier = Modifier) {
    val selection by animateFloatAsState(if (selected) .27f else 0f, tween(if (selected) 20 else 90), label = "selected word")
    val activity by animateFloatAsState(if (playing) .11f else 0f, tween(if (playing) 20 else 90), label = "playing word")
    val fill = SaltTheme.colors.highlight.copy(alpha = maxOf(selection, activity))
    val edge by animateColorAsState(if (selected) SaltTheme.colors.highlight else SaltTheme.colors.stroke,
        tween(if (selected) 30 else 120), label = "timing cursor")
    val edgeWidth by animateDpAsState(if (selected) 2.dp else 1.dp, tween(if (selected) 40 else 120), label = "timing cursor width")
    Card(
        modifier = modifier.widthIn(min = 94.dp, max = 220.dp).width(IntrinsicSize.Max)
            .selectable(selected, enabled = enabled, role = Role.Button, onClick = choose)
            .semantics { stateDescription = when { selected && playing -> "已选中，正在播放"; selected -> "已选中"; playing -> "正在播放"; else -> "未选中" } },
        shape = SaltTheme.shapes.small, color = fill, border = BorderStroke(crispDp(edgeWidth), edge),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TimingTimeLabel(word.start, start = true)
            Text(word.text, fontSize = crispSp(22f), fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(vertical = 2.dp))
            TimingTimeLabel(word.end, start = false)
        }
    }
}

@Composable
internal fun TimingTimeLabel(value: String, start: Boolean) {
    val text = remember(value) { runCatching { LyricEditTime.format(LyricEditTime.parse(value)) }.getOrDefault(value).ifBlank { "--:--.---" } }
    val dark = SaltTheme.configs.isDarkTheme
    val ink = if (start) { if (dark) Color(0xFF88D9B8) else Color(0xFF176847) }
        else { if (dark) Color(0xFFF0A2B3) else Color(0xFF992E49) }
    Card(shape = SaltTheme.shapes.small, color = ink.copy(alpha = .13f), border = null) {
        Text(text, color = ink, style = SaltTheme.textStyles.sub.copy(fontFamily = FontFamily.Monospace, fontSize = crispSp(12f)),
            maxLines = 1, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
    }
}
