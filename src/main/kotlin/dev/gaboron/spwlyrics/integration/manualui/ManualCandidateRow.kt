@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package dev.gaboron.spwlyrics.integration.manualui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moriafly.salt.ui.*
import dev.gaboron.spwlyrics.domain.CandidateScore
import dev.gaboron.spwlyrics.integration.composeui.*

@Composable
internal fun ManualCandidateRow(
    row: CandidateScore,
    selected: Boolean,
    enabled: Boolean,
    automatic: Boolean,
    applied: Boolean,
    click: () -> Unit,
) {
    val checked by animateFloatAsState(if (selected) 1f else 0f, tween(160), label = "candidate check")
    val fill by animateColorAsState(
        if (selected) SaltTheme.colors.highlight.copy(alpha = .12f) else Color.Transparent,
        tween(160), label = "candidate surface",
    )
    Card(
        modifier = Modifier.fillMaxWidth().selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = click),
        shape = SaltTheme.shapes.medium, color = fill, border = null,
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(row.candidate.title, Modifier.weight(1f, fill = false), fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (applied || automatic) Card(
                        shape = SaltTheme.shapes.small,
                        color = SaltTheme.colors.highlight.copy(alpha = .12f), border = null,
                    ) {
                        Text(if (applied) "当前应用" else "自动搜索",
                            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            color = SaltTheme.colors.highlight, style = SaltTheme.textStyles.sub)
                    }
                }
                Text(listOf(row.candidate.artists.joinToString(" / "), row.candidate.album).filter(String::isNotBlank).joinToString(" · "),
                    color = SaltTheme.colors.subText, style = SaltTheme.textStyles.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${CandidateColumn.SOURCE.text(row)} · ${CandidateColumn.QUALITY.text(row)} · ${CandidateColumn.DURATION.text(row)} · 匹配 ${CandidateColumn.SCORE.text(row)}",
                    color = SaltTheme.colors.subText, style = SaltTheme.textStyles.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // Keep the marker's geometry even while it fades out; selection never moves the text.
            DesktopIcon(DesktopGlyph.Check, SaltTheme.colors.highlight, Modifier.size(16.dp).graphicsLayer { alpha = checked; scaleX = checked; scaleY = checked })
        }
    }
}
