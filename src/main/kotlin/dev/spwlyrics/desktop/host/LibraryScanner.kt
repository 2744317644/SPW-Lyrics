package dev.spwlyrics.desktop.host

import dev.gaboron.spwlyrics.domain.TrackQuery
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

internal data class LibraryTrack(
    val path: Path,
    val query: TrackQuery,
    val fileName: String,
    val folder: String,
    val trackIndex: Int?,
) {
    val key: String get() = query.key
    val title: String get() = query.title
    val artistText: String get() = query.artists.joinToString(" / ")
}

/** Walks the configured music folder and turns supported files into lyric lookup queries. */
internal class LibraryScanner(private val inspector: MediaInspector) {
    fun scan(
        folder: Path,
        onProgress: (Int) -> Unit = {},
        cancelled: () -> Boolean = { false },
    ): List<LibraryTrack> {
        if (!Files.isDirectory(folder)) return emptyList()
        val files = mutableListOf<Path>()
        runCatching {
            Files.walkFileTree(folder, object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (cancelled()) return FileVisitResult.TERMINATE
                    val name = dir.fileName?.toString().orEmpty()
                    if (dir != folder && (name.startsWith(".") || name.startsWith("$") || name.equals("System Volume Information", true))) {
                        return FileVisitResult.SKIP_SUBTREE
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (cancelled()) return FileVisitResult.TERMINATE
                    if (attrs.isRegularFile && MediaInspector.isSupported(file)) files.add(file)
                    return FileVisitResult.CONTINUE
                }

                override fun visitFileFailed(file: Path, exc: java.io.IOException): FileVisitResult =
                    FileVisitResult.CONTINUE
            })
        }
        files.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.toString() })
        val tracks = ArrayList<LibraryTrack>(files.size)
        files.forEachIndexed { index, file ->
            if (cancelled()) return@forEachIndexed
            if (index % 8 == 0) onProgress(index)
            val info = runCatching { inspector.inspect(file) }.getOrNull() ?: return@forEachIndexed
            val query = TrackQuery(
                title = info.title,
                artists = info.artists,
                album = info.album,
                albumArtists = info.albumArtists,
                path = file.toString(),
                durationMs = info.durationMs,
            )
            tracks.add(
                LibraryTrack(
                    path = file,
                    query = query,
                    fileName = file.fileName.toString(),
                    folder = runCatching { folder.relativize(file.parent).toString().replace('\\', '/') }
                        .getOrDefault("").takeUnless { it == "." }.orEmpty(),
                    trackIndex = info.trackIndex,
                ),
            )
        }
        onProgress(tracks.size)
        return tracks
    }
}
