@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package dev.spwlyrics.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moriafly.salt.ui.Button
import com.moriafly.salt.ui.ButtonAppearance
import com.moriafly.salt.ui.Card
import com.moriafly.salt.ui.ControlSize
import com.moriafly.salt.ui.ItemButton
import com.moriafly.salt.ui.ItemCheck
import com.moriafly.salt.ui.ItemContainer
import com.moriafly.salt.ui.ItemDivider
import com.moriafly.salt.ui.ItemEdit
import com.moriafly.salt.ui.ItemSwitcher
import com.moriafly.salt.ui.LocalContentColor
import com.moriafly.salt.ui.RoundedColumn
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Surface
import com.moriafly.salt.ui.Text
import dev.gaboron.spwlyrics.application.AutomaticReplacementPolicy
import dev.gaboron.spwlyrics.domain.LyricsContentMode
import dev.gaboron.spwlyrics.integration.composeui.DesktopButton
import dev.gaboron.spwlyrics.integration.composeui.DesktopGlyph
import dev.gaboron.spwlyrics.integration.composeui.DesktopIcon
import dev.gaboron.spwlyrics.integration.composeui.DesktopLinearProgressIndicator
import dev.gaboron.spwlyrics.integration.composeui.DesktopTooltip
import dev.gaboron.spwlyrics.integration.composeui.HorizontalHairline
import dev.gaboron.spwlyrics.integration.composeui.VerticalHairline
import dev.gaboron.spwlyrics.integration.composeui.crispDp
import dev.gaboron.spwlyrics.integration.composeui.DesktopDialog
import dev.gaboron.spwlyrics.integration.metadataui.MetadataDiscardDialog
import dev.gaboron.spwlyrics.integration.metadataui.MetadataWriteDialog
import dev.gaboron.spwlyrics.integration.workspace.BatchTutorialPage
import dev.gaboron.spwlyrics.integration.workspace.LyricsToolPage
import dev.gaboron.spwlyrics.integration.workspace.LyricsTabs
import dev.gaboron.spwlyrics.integration.workspace.LyricsWorkspaceSession
import dev.gaboron.spwlyrics.integration.workspace.ManualTutorialPage
import dev.gaboron.spwlyrics.integration.workspace.MetadataTutorialPage
import dev.spwlyrics.desktop.host.AppRuntime
import dev.spwlyrics.desktop.host.LibrarySortOrder
import dev.spwlyrics.desktop.host.LyricsImportOption
import dev.spwlyrics.desktop.host.LibraryTrack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

    // Salt's Surface is only a semantics/structure wrapper and does not paint a background.
    // Salt's dark subBackground is translucent white, so without this opaque base the window's
    // white default background shows through and makes the whole dark theme look washed out.
    // Do not propagate the full-window minimum size to the overlay children: ToastHost's Card
    // would otherwise be forced to fill the whole window and hide the editor behind a white sheet.
    Surface(Modifier.fillMaxSize().background(SaltTheme.colors.background), propagateMinConstraints = false) {
        Row(Modifier.fillMaxSize()) {
            Sidebar(runtime, Modifier.width(304.dp).fillMaxHeight())
            VerticalHairline(SaltTheme.colors.stroke)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                TopBar(runtime) { settingsOpen = true }
                HorizontalHairline(SaltTheme.colors.stroke)
                if (session == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("正在准备编辑器…", color = SaltTheme.colors.subText, style = SaltTheme.textStyles.sub)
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
            .background(SaltTheme.colors.background)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                track?.title ?: "未选择歌曲",
                style = SaltTheme.textStyles.main.copy(fontWeight = FontWeight.SemiBold),
                color = SaltTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track?.let { track.artistText.ifBlank { it.fileName } } ?: "从左侧曲库选择歌曲，或直接打开音频文件",
                style = SaltTheme.textStyles.sub,
                color = SaltTheme.colors.subText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = onOpenSettings,
            appearance = ButtonAppearance.Subtle,
            size = ControlSize.Large,
        ) {
            val ink = LocalContentColor.current
            DesktopIcon(DesktopGlyph.Settings, ink, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "设置",
                style = SaltTheme.textStyles.main.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                color = ink,
                maxLines = 1,
            )
        }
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
        Text(hint, style = SaltTheme.textStyles.sub, color = SaltTheme.colors.subText)
        runtime.automaticLyricsFailure?.let { failure ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DesktopIcon(DesktopGlyph.Warning, SaltTheme.colors.error)
                Text(
                    failure,
                    style = SaltTheme.textStyles.sub,
                    color = SaltTheme.colors.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WorkspacePages(session: LyricsWorkspaceSession) {
    when (session.page) {
        // Reuse the shared tutorial pages so first-run hints, skipping and "重置教程" behave
        // exactly like the workspace host, while the session controllers keep loading normally.
        LyricsToolPage.METADATA -> MetadataTutorialPage(session)
        LyricsToolPage.SEARCH -> ManualTutorialPage(session)
        LyricsToolPage.BATCH -> BatchTutorialPage(session)
    }
    MetadataDiscardDialog(session.metadata)
    MetadataDiscardDialog(session.batchMetadata)
    MetadataWriteDialog(session.metadata)
    MetadataWriteDialog(session.batchMetadata)
}

@Composable
private fun Sidebar(runtime: AppRuntime, modifier: Modifier = Modifier) {
    var filter by remember { mutableStateOf("") }
    var initialLocateDone by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val library = runtime.library
    val sortOrder = runtime.librarySortOrder
    val filtered = remember(library, filter, sortOrder) {
        val matches = if (filter.isBlank()) library else library.filter {
            it.title.contains(filter, ignoreCase = true) ||
                it.artistText.contains(filter, ignoreCase = true) ||
                it.fileName.contains(filter, ignoreCase = true)
        }
        val byTitle = Comparator<LibraryTrack> { a, b ->
            val title = String.CASE_INSENSITIVE_ORDER.compare(a.title, b.title)
            if (title != 0) title else {
                val artist = String.CASE_INSENSITIVE_ORDER.compare(a.artistText, b.artistText)
                if (artist != 0) artist else String.CASE_INSENSITIVE_ORDER.compare(a.fileName, b.fileName)
            }
        }
        val ordered = matches.sortedWith(byTitle)
        if (sortOrder == LibrarySortOrder.TITLE_DESCENDING) ordered.reversed() else ordered
    }
    val selectedPath = runtime.currentTrack?.path?.toString()
    // After a restart the library and active track arrive asynchronously; once both are ready,
    // jump directly to the restored row so the selected song is visible without scrolling.
    LaunchedEffect(filtered, selectedPath) {
        if (initialLocateDone || selectedPath == null) return@LaunchedEffect
        val index = filtered.indexOfFirst { it.path.toString() == selectedPath }
        if (index >= 0) {
            listState.scrollToItem(index)
            initialLocateDone = true
        }
    }
    val locateCurrent: () -> Unit = {
        val track = runtime.currentTrack
        if (track == null) {
            runtime.notify("请先选择一首歌曲")
        } else {
            val index = filtered.indexOfFirst { it.path == track.path }
            if (index >= 0) {
                initialLocateDone = true
                scope.launch { listState.scrollToItem(index) }
            } else {
                runtime.notify(if (filter.isNotBlank()) "当前歌曲不在筛选结果中" else "当前歌曲不在曲库列表中")
            }
        }
    }
    Column(modifier.background(SaltTheme.colors.background)) {
        RoundedColumn(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 16.dp),
            paddingValues = PaddingValues(0.dp),
        ) {
            ItemButton({ runtime.chooseLibraryFolder() }, "导入文件夹")
            ItemDivider()
            ItemButton({ runtime.chooseAudioFile() }, "打开文件")
        }

        RoundedColumn(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            paddingValues = PaddingValues(0.dp),
        ) {
            ItemEdit(filter, { filter = it }, hint = "搜索歌曲、歌手或文件名")
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "曲库",
                style = SaltTheme.textStyles.sub.copy(fontWeight = FontWeight.SemiBold),
                color = SaltTheme.colors.subText,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "${library.size} 首",
                style = SaltTheme.textStyles.sub,
                color = SaltTheme.colors.subText,
            )
            Spacer(Modifier.width(8.dp))
            if (runtime.libraryFolder.isNotBlank()) {
                Text(
                    runtime.libraryFolder.substringAfterLast('\\').ifBlank { runtime.libraryFolder },
                    style = SaltTheme.textStyles.sub,
                    color = SaltTheme.colors.subText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
            } else {
                Spacer(Modifier.weight(1f))
            }
            DesktopTooltip("定位当前歌曲") {
                Button(
                    onClick = locateCurrent,
                    enabled = runtime.currentTrack != null,
                    appearance = ButtonAppearance.Subtle,
                    size = ControlSize.Small,
                ) {
                    val ink = LocalContentColor.current
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DesktopIcon(DesktopGlyph.LocateFixed, ink)
                        Spacer(Modifier.width(4.dp))
                        Text("定位", color = ink, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Button(
                text = if (runtime.librarySortOrder == LibrarySortOrder.TITLE_ASCENDING) "标题 ↑" else "标题 ↓",
                onClick = { runtime.toggleLibrarySortOrder() },
                appearance = ButtonAppearance.Subtle,
                size = ControlSize.Small,
            )
        }

        if (runtime.libraryLoading) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    "正在扫描曲库… 已发现 ${runtime.libraryProgress} 个文件",
                    style = SaltTheme.textStyles.sub,
                    color = SaltTheme.colors.subText,
                )
                Spacer(Modifier.height(6.dp))
                DesktopLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        if (!runtime.libraryLoading && library.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                shape = SaltTheme.shapes.large,
                color = SaltTheme.colors.subBackground,
                border = BorderStroke(crispDp(1.dp), SaltTheme.colors.stroke),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "曲库还是空的",
                        style = SaltTheme.textStyles.main.copy(fontWeight = FontWeight.SemiBold),
                        color = SaltTheme.colors.text,
                    )
                    Text(
                        // Break on phrase boundaries so Chinese words such as “音乐文件夹” are never
                        // split across lines in the narrow sidebar, and keep a relaxed line height.
                        "点击“导入文件夹”扫描整个音乐文件夹，\n" +
                            "或点击“打开文件”选择单个音频文件。\n" +
                            "支持 MP3、FLAC、M4A、\n" +
                            "OGG、WAV 等格式。",
                        style = SaltTheme.textStyles.sub.copy(lineHeight = 20.sp),
                        color = SaltTheme.colors.subText,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize().padding(end = 12.dp), state = listState) {
                itemsIndexed(filtered, key = { _, track -> track.path.toString() }) { index, track ->
                    TrackRow(runtime, track, index + 1)
                }
            }
            VerticalScrollbar(
                rememberScrollbarAdapter(listState),
                Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            )
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                "修改只会写入你保存的音频文件",
                style = SaltTheme.textStyles.sub,
                color = SaltTheme.colors.subText,
            )
        }
    }
}

@Composable
private fun TrackRow(runtime: AppRuntime, track: LibraryTrack, position: Int) {
    val selected = runtime.currentTrack?.path == track.path
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
            .clickable { runtime.select(track) },
        color = if (selected) SaltTheme.colors.highlight.copy(alpha = 0.16f) else SaltTheme.colors.subBackground,
        border = BorderStroke(crispDp(1.dp), if (selected) SaltTheme.colors.highlight.copy(alpha = 0.55f) else SaltTheme.colors.stroke),
    ) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            position.toString(),
            style = SaltTheme.textStyles.sub,
            color = SaltTheme.colors.subText.copy(alpha = 0.85f),
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.width(28.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = SaltTheme.textStyles.main.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                color = SaltTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artistText.ifBlank { track.fileName },
                style = SaltTheme.textStyles.sub,
                color = SaltTheme.colors.subText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        track.query.durationMs?.let { duration ->
            Text(formatTime(duration), style = SaltTheme.textStyles.sub, color = SaltTheme.colors.subText)
        }
    }
    }
}

@Composable
private fun SettingsDialog(runtime: AppRuntime, onDismiss: () -> Unit) {
    val settings = runtime.settings
    var policy by remember { mutableStateOf(settings.automaticReplacementPolicy()) }
    var content by remember { mutableStateOf(settings.defaultLyricsContent()) }
    var importDefaults by remember { mutableStateOf(settings.importDefaults()) }
    var sourceSelection by remember { mutableStateOf(settings.sourceSelection()) }
    var message by remember { mutableStateOf<String?>(null) }
    DesktopDialog(onDismiss) {
        Column(
            Modifier.width(580.dp).heightIn(max = 660.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("设置", style = SaltTheme.textStyles.largeTitle, color = SaltTheme.colors.text)

            SettingsGroup("自动匹配歌词") {
                AutomaticReplacementPolicy.entries.forEach { option ->
                    ItemCheck(policy == option, { checked ->
                        if (checked) {
                            policy = option
                            settings.setAutomaticReplacementPolicy(option)
                        }
                    }, policyLabel(option))
                }
            }

            SettingsGroup("歌词显示内容") {
                LyricsContentMode.entries.forEach { option ->
                    ItemCheck(content == option, { checked ->
                        if (checked) {
                            content = option
                            settings.setDefaultLyricsContent(option)
                        }
                    }, contentLabel(option))
                }
            }

            SettingsGroup("导入歌词时的默认选项") {
                ItemSwitcher(importDefaults.lyrics, { enabled ->
                    if (settings.setImportDefault(LyricsImportOption.LYRICS, enabled)) {
                        importDefaults = importDefaults.copy(lyrics = enabled)
                    } else message = "导入默认选项保存失败，请检查数据目录权限。"
                }, "内嵌歌词")
                ItemSwitcher(importDefaults.translation, { enabled ->
                    if (settings.setImportDefault(LyricsImportOption.TRANSLATION, enabled)) {
                        importDefaults = importDefaults.copy(translation = enabled)
                    } else message = "导入默认选项保存失败，请检查数据目录权限。"
                }, "导入翻译")
                ItemSwitcher(importDefaults.romanization, { enabled ->
                    if (settings.setImportDefault(LyricsImportOption.ROMANIZATION, enabled)) {
                        importDefaults = importDefaults.copy(romanization = enabled)
                    } else message = "导入默认选项保存失败，请检查数据目录权限。"
                }, "导入音译")
            }
            Text(
                "打开在线导入确认页时，按这里的设置预先勾选“内嵌歌词”“导入翻译”“导入音译”；更改立即保存。" +
                    "在页面内当次手动调整不会写回设置。",
                style = SaltTheme.textStyles.sub,
                color = SaltTheme.colors.subText,
            )

            SettingsGroup("歌词来源顺序") {
                SourceOrderList(
                    order = sourceSelection.order,
                    disabled = sourceSelection.disabled,
                    onMove = { from, to ->
                        val reordered = sourceSelection.order.toMutableList()
                        if (from in reordered.indices && to in reordered.indices) {
                            val moved = reordered.removeAt(from)
                            reordered.add(to, moved)
                            val next = sourceSelection.copy(order = reordered)
                            if (settings.setSourceSelection(next)) {
                                sourceSelection = next
                                message = "来源顺序已更新，立即生效。"
                            } else {
                                message = "来源顺序保存失败，请检查数据目录权限。"
                            }
                        }
                    },
                    onToggle = { source, enabled ->
                        val previous = sourceSelection
                        val next = previous.withEnabled(source, enabled)
                        sourceSelection = next
                        if (settings.setSourceSelection(next)) {
                            message = if (!next.hasEnabledLyrics) "已禁用所有可用歌词来源。" else "已${if (enabled) "启用" else "禁用"}“${source.displayName}”。"
                        } else {
                            sourceSelection = previous
                            message = "来源设置保存失败，请检查数据目录权限。"
                        }
                    },
                )
            }
            Text(
                "拖动左侧手柄调整优先级，越靠上越优先；右侧开关可禁用来源，禁用后保留位置但不参与歌词匹配。更改会立即生效并保存。\n" +
                    "“恢复默认排序”只还原顺序，不会重新启用被禁用的来源。",
                style = SaltTheme.textStyles.sub,
                color = SaltTheme.colors.subText,
            )
            if (!sourceSelection.hasEnabledLyrics) {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = SaltTheme.shapes.medium,
                    color = SaltTheme.colors.error.copy(alpha = 0.10f),
                    border = BorderStroke(crispDp(1.dp), SaltTheme.colors.error.copy(alpha = 0.45f)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        DesktopIcon(DesktopGlyph.Warning, SaltTheme.colors.error)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                if (sourceSelection.allDisabled) "已禁用全部歌词来源" else "没有启用的歌词来源",
                                style = SaltTheme.textStyles.main.copy(fontWeight = FontWeight.SemiBold),
                                color = SaltTheme.colors.text,
                            )
                            Text(
                                "自动匹配和“全部来源”手动搜索不会请求在线歌词；打开任意歌词来源开关即可恢复。",
                                style = SaltTheme.textStyles.sub,
                                color = SaltTheme.colors.subText,
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(text = "保存顺序", onClick = {
                    if (settings.saveSelection(sourceSelection)) {
                        sourceSelection = settings.sourceSelection()
                        message = "已保存排序。"
                    } else {
                        message = "来源顺序保存失败，请检查数据目录权限。"
                    }
                }, appearance = ButtonAppearance.Filled, size = ControlSize.Small)
                Button(text = "恢复默认排序", onClick = {
                    if (settings.resetSelection()) {
                        sourceSelection = settings.sourceSelection()
                        message = "已恢复默认排序（保留已禁用的来源）。"
                    } else {
                        message = "恢复失败。"
                    }
                }, appearance = ButtonAppearance.Subtle, size = ControlSize.Small)
            }
            message?.let { Text(it, style = SaltTheme.textStyles.sub, color = SaltTheme.colors.highlight) }

            ItemDivider(Modifier.fillMaxWidth())

            SettingsGroup("曲库文件夹") {
                ItemContainer {
                    Text(
                        runtime.libraryFolder.ifBlank { "（尚未导入）" },
                        style = SaltTheme.textStyles.main,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = SaltTheme.colors.text,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(text = "更换曲库…", onClick = { runtime.chooseLibraryFolder() }, appearance = ButtonAppearance.Subtle, size = ControlSize.Small)
                Button(text = "打开缓存目录", onClick = { runtime.openCacheFolder() }, appearance = ButtonAppearance.Subtle, size = ControlSize.Small)
                Button(text = "重置教程", onClick = { runtime.resetTutorials() }, appearance = ButtonAppearance.Subtle, size = ControlSize.Small)
            }

            ItemDivider(Modifier.fillMaxWidth())

            SettingsGroup("外观") {
                ItemSwitcher(runtime.darkTheme, { runtime.applyDarkTheme(it) }, "深色主题")
            }
            Text(
                "切换后立即生效：界面配色与窗口标题栏同步变化。",
                style = SaltTheme.textStyles.sub,
                color = SaltTheme.colors.subText,
            )

            ItemDivider(Modifier.fillMaxWidth())
            Text(
                "SPW Lyrics · 独立音乐标签编辑器。不包含音乐播放功能，所有修改由你手动保存并写入音频文件。",
                style = SaltTheme.textStyles.sub,
                color = SaltTheme.colors.subText,
            )
            Text(
                "界面字体使用 Windows 系统字体 Microsoft YaHei UI。",
                style = SaltTheme.textStyles.sub,
                color = SaltTheme.colors.subText,
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(text = "关闭", onClick = onDismiss, appearance = ButtonAppearance.Filled)
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = SaltTheme.textStyles.sub, color = SaltTheme.colors.subText)
        RoundedColumn(Modifier.fillMaxWidth(), paddingValues = PaddingValues(0.dp), content = content)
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
    Card(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp),
    ) {
        Box(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text(toast, style = SaltTheme.textStyles.main, color = SaltTheme.colors.text)
        }
    }
}
