@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package dev.spwlyrics.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Switcher
import com.moriafly.salt.ui.Text
import dev.gaboron.spwlyrics.domain.LyricsSource
import dev.gaboron.spwlyrics.integration.composeui.DesktopGlyph
import dev.gaboron.spwlyrics.integration.composeui.DesktopIcon
import dev.gaboron.spwlyrics.integration.composeui.HorizontalHairline
import kotlin.math.floor
import kotlin.math.roundToInt

private val SOURCE_ROW_HEIGHT = 56.dp
private val sourceDragHandleWidth = 36.dp

/** Salt-styled rows: drag handle for priority, switch for whether a source takes part in matching. */
@Composable
internal fun SourceOrderList(
    order: List<LyricsSource>,
    disabled: Set<LyricsSource>,
    onMove: (from: Int, to: Int) -> Unit,
    onToggle: (LyricsSource, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { SOURCE_ROW_HEIGHT.toPx() }
    val dragState = remember { SourceDragState() }
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnToggle by rememberUpdatedState(onToggle)

    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            order.forEachIndexed { index, source ->
                val enabled = source !in disabled
                val dragging = dragState.source == source
                val dropTarget = dragState.active && dragState.startIndex != index && dragState.dropIndex == index
                val background = when {
                    dragging -> lerp(SaltTheme.colors.background, SaltTheme.colors.highlight, 0.14f)
                    dropTarget -> SaltTheme.colors.highlight.copy(alpha = 0.07f)
                    else -> Color.Transparent
                }
                Box(
                    Modifier.fillMaxWidth().height(SOURCE_ROW_HEIGHT)
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { translationY = if (dragging) dragState.offsetY else 0f }
                        .background(background)
                        .let { base ->
                            if (dragging) {
                                base.border(1.dp, SaltTheme.colors.highlight.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                            } else base
                        },
                ) {
                    Row(
                        Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.width(sourceDragHandleWidth).fillMaxHeight()
                                .semantics { contentDescription = "拖动调整${source.displayName}顺序" }
                                .pointerInput(source, index, order.size, rowHeightPx) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var overSlop = 0f
                                        val start = awaitTouchSlopOrCancellation(down.id) { change, offset ->
                                            overSlop = offset.y
                                            change.consume()
                                        } ?: return@awaitEachGesture
                                        if (!dragState.start(source, index)) return@awaitEachGesture
                                        try {
                                            dragState.move(overSlop, rowHeightPx, order.size)
                                            val released = drag(start.id) { change ->
                                                val delta = change.positionChange().y
                                                change.consume()
                                                dragState.move(delta, rowHeightPx, order.size)
                                            }
                                            val move = dragState.finish()
                                            if (released && move != null && move.first != move.second) {
                                                currentOnMove(move.first, move.second)
                                            }
                                        } finally {
                                            if (dragState.active) dragState.clear()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            DesktopIcon(
                                DesktopGlyph.Drag,
                                if (dragging) SaltTheme.colors.highlight else SaltTheme.colors.subText,
                                Modifier.width(18.dp).height(18.dp),
                            )
                        }
                        Column(
                            Modifier.weight(1f).padding(end = 10.dp),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        ) {
                            Text(
                                source.displayName,
                                style = SaltTheme.textStyles.main.copy(
                                    fontWeight = if (enabled) FontWeight.Normal else FontWeight.Light,
                                ),
                                color = if (enabled) SaltTheme.colors.text else SaltTheme.colors.subText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!enabled) {
                                Text(
                                    "已禁用，不参与歌词匹配",
                                    style = SaltTheme.textStyles.sub,
                                    color = SaltTheme.colors.subText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else if (!source.hasLyrics) {
                                Text(
                                    "仅提供元数据",
                                    style = SaltTheme.textStyles.sub,
                                    color = SaltTheme.colors.subText,
                                    maxLines = 1,
                                )
                            }
                        }
                        Switcher(
                            enabled,
                            { checked -> currentOnToggle(source, checked) },
                            Modifier.padding(end = 12.dp),
                        )
                    }
                    if (index < order.lastIndex) {
                        HorizontalHairline(
                            SaltTheme.colors.stroke,
                            Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
        if (dragState.active && dragState.dropIndex >= 0 && dragState.dropIndex != dragState.startIndex) {
            val insertionSlot = if (dragState.dropIndex < dragState.startIndex) dragState.dropIndex else dragState.dropIndex + 1
            val totalHeight = rowHeightPx * order.size
            val lineHalf = with(density) { 1.dp.toPx() }
            val lineY = (insertionSlot * rowHeightPx).coerceIn(lineHalf, (totalHeight - lineHalf).coerceAtLeast(lineHalf))
            Box(
                Modifier.offset { IntOffset(0, (lineY - lineHalf).roundToInt()) }
                    .padding(horizontal = 8.dp)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(SaltTheme.colors.highlight, RoundedCornerShape(1.dp)),
            )
        }
    }
}

@Stable
private class SourceDragState {
    var source by mutableStateOf<LyricsSource?>(null)
        private set
    var startIndex by mutableIntStateOf(-1)
        private set
    var offsetY by mutableFloatStateOf(0f)
        private set
    var dropIndex by mutableIntStateOf(-1)
        private set
    val active: Boolean get() = source != null

    fun start(source: LyricsSource, index: Int): Boolean {
        if (active) return false
        this.source = source
        startIndex = index
        dropIndex = index
        offsetY = 0f
        return true
    }

    fun move(deltaY: Float, rowHeightPx: Float, count: Int) {
        if (!active || count <= 0 || startIndex !in 0 until count) return
        val minOffset = -startIndex * rowHeightPx
        val maxOffset = (count - 1 - startIndex) * rowHeightPx
        offsetY = (offsetY + deltaY).coerceIn(minOffset, maxOffset)
        val center = startIndex * rowHeightPx + rowHeightPx / 2f + offsetY
        dropIndex = floor(center / rowHeightPx).toInt().coerceIn(0, count - 1)
    }

    fun finish(): Pair<Int, Int>? {
        val fromIndex = startIndex
        val toIndex = dropIndex
        clear()
        return if (fromIndex >= 0 && toIndex >= 0) fromIndex to toIndex else null
    }

    fun clear() {
        source = null
        startIndex = -1
        offsetY = 0f
        dropIndex = -1
    }
}
