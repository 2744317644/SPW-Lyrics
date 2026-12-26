package dev.spwlyrics.desktop.host

import java.nio.file.Path
import kotlin.io.path.Path

/** All mutable state of the standalone application lives under one user data root. */
internal class AppPaths private constructor(val root: Path) {
    val cache: Path = root.resolve("cache")
    val amllIndex: Path = cache.resolve("AMLL 索引")
    val lrcShare: Path = cache.resolve("LrcShare 目录")
    val lunaBeatIndex: Path = cache.resolve("LunaBeat 索引")
    val delays: Path = root.resolve("歌词延迟")
    val uiState: Path = root.resolve("界面状态.properties")
    val decoderCache: Path = root.resolve("音频解码器")
    val calibration: Path = root.resolve("打轴输入校准.properties")
    val settings: Path = root.resolve("设置.properties")
    val legacyAmllIndex: Path = root.resolve("amll").resolve("amll-index.jsonl")

    fun prepare(): Path {
        runCatching { java.nio.file.Files.createDirectories(root) }
        runCatching { java.nio.file.Files.createDirectories(cache) }
        return root
    }

    companion object {
        fun default(): AppPaths {
            val local = System.getenv("LOCALAPPDATA")?.takeIf(String::isNotBlank)
            val base = if (local != null) Path(local) else Path(System.getProperty("user.home"))
            return AppPaths(base.resolve("SPW Lyrics"))
        }
    }
}
