package dev.spwlyrics.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.ControlSize
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import dev.gaboron.spwlyrics.application.AutomaticReplacementPolicy
import dev.gaboron.spwlyrics.domain.LyricsContentMode
import dev.gaboron.spwlyrics.domain.LyricsPriorityMode
import dev.gaboron.spwlyrics.integration.batchui.BatchProcessingContent
import dev.gaboron.spwlyrics.integration.composeui.DesktopButton
import dev.gaboron.spwlyrics.integration.composeui.DesktopCheck
import dev.gaboron.spwlyrics.integration.composeui.DesktopDialog
import dev.gaboron.spwlyrics.integration.composeui.DesktopField
import dev.gaboron.spwlyrics.integration.composeui.DesktopGlyph
import dev.gaboron.spwlyrics.integration.manualui.ManualSearchContent
import dev.gaboron.spwlyrics.integration.metadataui.MetadataDiscardDialog
import dev.gaboron.spwlyrics.integration.metadataui.MetadataEditorContent
import dev.gaboron.spwlyrics.integration.metadataui.MetadataWriteDialog
import dev.gaboron.spwlyrics.integration.workspace.LyricsToolPage
import dev.gaboron.spwlyrics.integration.workspace.LyricsTabs
import dev.gaboron.spwlyrics.integration.workspace.LyricsViewport
import dev.gaboron.spwlyrics.integration.workspace.LyricsWorkspaceSession
import dev.spwlyrics.desktop.host.AppRuntime
import dev.spwlyrics.desktop.host.LibraryTrack
import kotlinx.coroutines.delay

private val PAGE_ORDER = listOf(LyricsToolPage.METADATA, LyricsToolPage.SEARCH, LyricsToolPage.BATCH)
private val PAGE_TITLES = listOf("标签编辑", "歌词搜索", "批量处理")

@Composable
internal fun MainScreen(runtime: AppRuntime) {
    var settingsOpen by remember { mutableStateOf(false) }
    val session = runtime.workspace.session
    val track = runtime.currentTrack

    // The workspace session owns the editor controllers. Create it once on start-up so the pages
    // can live inside the main window instead of a second "lyrics management" window.
    LaunchedEffect(Unit) {
        if (runtime.workspace.session == null) runtime.openWorkspace(LyricsToolPage.METADATA)
    }

    // Keep the metadata editor and manual search aligned with the selected library track.
    LaunchedEffect(track?.path) {
        val active = runtime.workspace.session ?: return@LaunchedEffect
        if (track == null) return@LaunchedEffect
        when (active.page) {
            LyricsToolPage.METADATA -> {
                if (active.metadata.state.loaded?.path?.toString() != track.path.toString()) active.metadata.current()
            }
            LyricsToolPage.SEARCH -> active.manual.followCurrentTrack()
            LyricsToolPage.BATCH -> Unit
        }
    }

    Box(Modifier.fillMaxSize().background(SaltTheme.colors.background)) {
        Row(Modifier.fillMaxSize()) {
            Sidebar(runtime, Modifier.width(304.dp).fillMaxHeight())
            Box(Modifier.width(1.dp).fillMaxHeight().background(SaltTheme.colors.stroke))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                TopBar(runtime) { settingsOpen = true }
                Box(Modifier.width(1.dp).fillMaxWidth().height(1.dp).background(SaltTheme.colors.stroke))
                if (session == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("正在准备编辑器…", color = SaltTheme.colors.subText, fontSize = 14.sp)
                    }
                } else {
                    PageHeader(runtime, session)
                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                        WorkspacePages(session)
                    }
                }
            }
        }
        ToastHost(runtime)
    }
    if (settingsOpen) SettingsDialog(runtime) { settingsOpen = false }
}

@Composable
private fun TopBar(runtime: AppRuntime, onOpenSettings: () -> Unit) {
    val track = runtime.currentTrack
    Row(
        Modifier.fillMaxWidth().height(64.dp)
            .background(Brush.horizontalGradient(listOf(SaltTheme.colors.subBackground, SaltTheme.colors.background)))
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                track?.title ?: "未选择歌曲",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = SaltTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track?.let { track.artistText.ifBlank { it.fileName } } ?: "从左侧曲库选择歌曲，或直接打开音频文件",
                fontSize = 12.sp,
                color = SaltTheme.colors.subText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            text = if (runtime.darkTheme) "浅色主题" else "深色主题",
            onClick = { runtime.toggleTheme() },
            appearance = ButtonAppearance.Subtle,
            size = ControlSize.Small,
        )
        Button(
            text = "设置",
            onClick = onOpenSettings,
            appearance = ButtonAppearance.Subtle,
            size = ControlSize.Small,
        )
    }
}

@Composable
private fun PageHeader(runtime: AppRuntime, session: LyricsWorkspaceSession) {
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LyricsTabs(
            PAGE_TITLES,
            PAGE_ORDER.indexOf(session.page).coerceAtLeast(0),
            { index ->
                val target = PAGE_ORDER[index]
                runtime.openWorkspace(target)
                val active = runtime.workspace.session ?: return@LyricsTabs
                val track = runtime.currentTrack ?: return@LyricsTabs
                when (target) {
                    LyricsToolPage.METADATA -> if (active.metadata.state.loaded?.path?.toString() != track.path.toString()) active.metadata.current()
                    LyricsToolPage.SEARCH -> active.manual.followCurrentTrack()
                    LyricsToolPage.BATCH -> Unit
                }
            },
        )
        val hint = when (session.page) {
            LyricsToolPage.METADATA -> "编辑歌曲标签、封面与内嵌歌词，保存时写回音频文件。"
            LyricsToolPage.SEARCH -> "从在线歌词源搜索、预览并导入歌词；也可以从本地文件导入。"
            LyricsToolPage.BATCH -> "选择多首歌曲，批量匹配歌词或写入元数据。"
        }
        Text(hint, fontSize = 12.sp, color = SaltTheme.colors.subText.copy(alpha = 0.85f))
    }
}

@Composable
private fun WorkspacePages(session: LyricsWorkspaceSession) {
    when (session.page) {
        LyricsToolPage.METADATA -> LyricsViewport(Modifier.fillMaxSize()) {
            MetadataEditorContent(session.metadata, session.timing, session.lyricsView, session::selectLyricsView)
        }
        LyricsToolPage.SEARCH -> LyricsViewport(Modifier.fillMaxSize()) {
            ManualSearchContent(session.manual)
        }
        LyricsToolPage.BATCH -> LyricsViewport(Modifier.fillMaxSize()) {
            BatchProcessingContent(session.batch, session.batchMetadata)
        }
    }
    MetadataDiscardDialog(session.metadata)
    MetadataDiscardDialog(session.batchMetadata)
    MetadataWriteDialog(session.metadata)
    MetadataWriteDialog(session.batchMetadata)
}

@Composable
private fun Sidebar(runtime: AppRuntime, modifier: Modifier = Modifier) {
    var filter by remember { mutableStateOf("") }
    val library = runtime.library
    val filtered = remember(library, filter) {
        if (filter.isBlank()) library else library.filter {
            it.title.contains(filter, ignoreCase = true) ||
                it.artistText.contains(filter, ignoreCase = true) ||
                it.fileName.contains(filter, ignoreCase = true)
        }
    }
    Column(modifier.background(SaltTheme.colors.subBackground)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(SaltTheme.colors.highlight),
                contentAlignment = Alignment.Center,
            ) {
                Text("♪", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Column {
                Text("SPW Lyrics", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = SaltTheme.colors.text)
                Text("音乐标签编辑器", fontSize = 11.sp, color = SaltTheme.colors.subText)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                text = "导入文件夹",
                onClick = { runtime.chooseLibraryFolder() },
                modifier = Modifier.weight(1f),
                appearance = ButtonAppearance.Subtle,
                size = ControlSize.Small,
            )
            Button(
                text = "打开文件",
                onClick = { runtime.chooseAudioFile() },
                modifier = Modifier.weight(1f),
                appearance = ButtonAppearance.Subtle,
                size = ControlSize.Small,
            )
        }

        DesktopField(
            value = filter,
            onValueChange = { filter = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            placeholder = "搜索歌曲、歌手或文件名",
            glyph = DesktopGlyph.Search,
        )

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "曲库",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = SaltTheme.colors.subText,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "${library.size} 首",
                fontSize = 11.sp,
                color = SaltTheme.colors.subText.copy(alpha = 0.65f),
            )
            Spacer(Modifier.weight(1f))
            if (runtime.libraryFolder.isNotBlank()) {
                Text(
                    runtime.libraryFolder.substringAfterLast('\\').ifBlank { runtime.libraryFolder },
                    fontSize = 11.sp,
                    color = SaltTheme.colors.subText.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(120.dp),
                )
            }
        }

        if (runtime.libraryLoading) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    "正在扫描曲库… 已发现 ${runtime.libraryProgress} 个文件",
                    fontSize = 11.sp,
                    color = SaltTheme.colors.subText,
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }

        if (!runtime.libraryLoading && library.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("曲库还是空的", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SaltTheme.colors.text)
                Text(
                    "点击“导入文件夹”扫描整个音乐文件夹，或点击“打开文件”选择单个音频文件。支持 MP3、FLAC、M4A、OGG、WAV 等格式。",
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    color = SaltTheme.colors.subText,
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(filtered, key = { it.path.toString() }) { track -> TrackRow(runtime, track) }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                "修改只会写入你保存的音频文件",
                fontSize = 10.sp,
                color = SaltTheme.colors.subText.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun TrackRow(runtime: AppRuntime, track: LibraryTrack) {
    val selected = runtime.currentTrack?.path == track.path
    val backgroundColor = if (selected) SaltTheme.colors.highlight.copy(alpha = 0.14f) else Color.Transparent
    Row(
        Modifier.fillMaxWidth().clickable { runtime.select(track) }.background(backgroundColor)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                .background(if (selected) SaltTheme.colors.highlight else SaltTheme.colors.stroke.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                track.path.fileName.toString().substringAfterLast('.', "?").take(4).uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else SaltTheme.colors.subText,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = SaltTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artistText.ifBlank { track.fileName },
                fontSize = 11.sp,
                color = SaltTheme.colors.subText.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        track.query.durationMs?.let { duration ->
            Text(formatTime(duration), fontSize = 11.sp, color = SaltTheme.colors.subText.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun SettingsDialog(runtime: AppRuntime, onDismiss: () -> Unit) {
    val settings = runtime.settings
    var policy by remember { mutableStateOf(settings.automaticReplacementPolicy()) }
    var content by remember { mutableStateOf(settings.defaultLyricsContent()) }
    var priority by remember { mutableStateOf(settings.priorityMode()) }
    var qualities by remember { mutableStateOf(settings.qualityOrder()) }
    var sources by remember { mutableStateOf(settings.sourceOrder()) }
    var message by remember { mutableStateOf<String?>(null) }
    DesktopDialog(onDismiss) {
        Column(
            Modifier.width(580.dp).heightIn(max = 660.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("设置", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)

            Text("自动匹配歌词", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SaltTheme.colors.subText)
            AutomaticReplacementPolicy.entries.forEach { option ->
                DesktopCheck(policy == option, {
                    policy = option
                    settings.setAutomaticReplacementPolicy(option)
                }, enabled = true, text = policyLabel(option))
            }

            Text("歌词显示内容", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SaltTheme.colors.subText)
            LyricsContentMode.entries.forEach { option ->
                DesktopCheck(content == option, {
                    content = option
                    settings.setDefaultLyricsContent(option)
                }, enabled = true, text = contentLabel(option))
            }

            Text("歌词优先级", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SaltTheme.colors.subText)
            LyricsPriorityMode.entries.forEach { option ->
                DesktopCheck(priority == option, {
                    priority = option
                    settings.setPriorityMode(option)
                }, enabled = true, text = if (option == LyricsPriorityMode.TYPE_FIRST) "优先歌词类型（逐字优先）" else "优先歌词来源")
            }

            Text("歌词质量顺序", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SaltTheme.colors.subText)
            DesktopField(value = qualities, onValueChange = { qualities = it }, modifier = Modifier.fillMaxWidth(), placeholder = "逐字, 逐行, 普通")

            Text("歌词来源顺序", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SaltTheme.colors.subText)
            DesktopField(value = sources, onValueChange = { sources = it }, modifier = Modifier.fillMaxWidth(), placeholder = "AMLL TTML DB, QQ音乐, …")

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(text = "保存顺序", onClick = {
                    val qualityOk = settings.setQualityOrder(qualities)
                    val sourceOk = settings.setSourceOrder(sources)
                    message = if (qualityOk && sourceOk) "已保存排序。" else "排序内容无法识别，请检查输入。"
                }, appearance = ButtonAppearance.Filled, size = ControlSize.Small)
                Button(text = "恢复默认排序", onClick = {
                    if (settings.resetSelection()) {
                        qualities = settings.qualityOrder()
                        sources = settings.sourceOrder()
                        priority = settings.priorityMode()
                        message = "已恢复默认排序。"
                    } else {
                        message = "恢复失败。"
                    }
                }, appearance = ButtonAppearance.Subtle, size = ControlSize.Small)
            }
            message?.let { Text(it, fontSize = 12.sp, color = SaltTheme.colors.highlight) }

            Box(Modifier.fillMaxWidth().height(1.dp).background(SaltTheme.colors.stroke))

            Text("曲库文件夹", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SaltTheme.colors.subText)
            Text(
                runtime.libraryFolder.ifBlank { "（尚未导入）" },
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = SaltTheme.colors.text,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(text = "更换曲库…", onClick = { runtime.chooseLibraryFolder() }, appearance = ButtonAppearance.Subtle, size = ControlSize.Small)
                Button(text = "打开缓存目录", onClick = { runtime.openCacheFolder() }, appearance = ButtonAppearance.Subtle, size = ControlSize.Small)
                Button(text = "重置教程", onClick = { runtime.resetTutorials() }, appearance = ButtonAppearance.Subtle, size = ControlSize.Small)
            }

            DesktopCheck(runtime.darkTheme, { runtime.toggleTheme() }, enabled = true, text = "深色主题")

            Box(Modifier.fillMaxWidth().height(1.dp).background(SaltTheme.colors.stroke))
            Text(
                "SPW Lyrics · 独立音乐标签编辑器。不包含音乐播放功能，所有修改由你手动保存并写入音频文件。",
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = SaltTheme.colors.subText.copy(alpha = 0.8f),
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(text = "关闭", onClick = onDismiss, appearance = ButtonAppearance.Filled)
            }
        }
    }
}

private fun policyLabel(policy: AutomaticReplacementPolicy): String = when (policy) {
    AutomaticReplacementPolicy.ALWAYS -> "总是自动匹配在线歌词"
    AutomaticReplacementPolicy.WHEN_LOCAL_MISSING -> "仅本地缺少歌词时自动匹配"
    AutomaticReplacementPolicy.MANUAL_ONLY -> "仅手动匹配"
}

private fun contentLabel(mode: LyricsContentMode): String = when (mode) {
    LyricsContentMode.ROMANIZATION_TRANSLATION -> "原文 · 罗马音 · 翻译"
    LyricsContentMode.TRANSLATION_ROMANIZATION -> "原文 · 翻译 · 罗马音"
    LyricsContentMode.TRANSLATION -> "原文 · 翻译"
    LyricsContentMode.ROMANIZATION -> "原文 · 罗马音"
    LyricsContentMode.ORIGINAL -> "仅原文"
}

internal fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

@Composable
private fun BoxScope.ToastHost(runtime: AppRuntime) {
    val toast = runtime.toast ?: return
    LaunchedEffect(toast) {
        delay(3_500)
        runtime.dismissToast()
    }
    Box(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)
            .clip(RoundedCornerShape(12.dp)).background(SaltTheme.colors.popup)
            .border(1.dp, SaltTheme.colors.stroke, RoundedCornerShape(12.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(toast, fontSize = 13.sp, color = SaltTheme.colors.text)
    }
}
