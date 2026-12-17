package dev.spwlyrics.desktop.host

import dev.gaboron.spwlyrics.integration.BundledFfmpeg
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey

internal data class AudioFileInfo(
    val title: String,
    val artists: List<String>,
    val album: String,
    val albumArtists: List<String>,
    val durationMs: Long?,
    val trackIndex: Int?,
)

/** Reads local audio tags and durations for both the library list and the metadata editor. */
internal class MediaInspector(private val ffmpeg: BundledFfmpeg) {
    fun inspect(path: Path): AudioFileInfo {
        val tagged = runCatching { readTags(path) }.getOrNull()
        val duration = tagged?.durationMs?.takeIf { it > 0 } ?: runCatching { probeDurationMs(path) }.getOrNull()
        val fallbackTitle = path.fileName.toString().substringBeforeLast('.', path.fileName.toString())
        val (nameTitle, nameArtist) = splitFileName(fallbackTitle)
        return AudioFileInfo(
            title = tagged?.title?.takeIf(String::isNotBlank) ?: nameTitle,
            artists = tagged?.artists?.takeIf(List<String>::isNotEmpty) ?: listOfNotNull(nameArtist),
            album = tagged?.album?.takeIf(String::isNotBlank) ?: "",
            albumArtists = tagged?.albumArtists.orEmpty(),
            durationMs = duration,
            trackIndex = tagged?.trackIndex,
        )
    }

    fun durationMs(path: Path): Long? = runCatching { readTags(path)?.durationMs?.takeIf { it > 0 } }
        .getOrNull()
        ?: runCatching { probeDurationMs(path) }.getOrNull()

    private fun readTags(path: Path): AudioFileInfo? {
        if (!Files.isRegularFile(path)) return null
        val audio = AudioFileIO.read(path.toFile())
        val tag = runCatching { audio.tag }.getOrNull()
        val header = audio.audioHeader
        val seconds = runCatching { header.trackLength }.getOrDefault(0)
        val artists = tag?.getFirst(FieldKey.ARTIST).orEmpty()
            .split(ARTIST_SEPARATOR).map(String::trim).filter(String::isNotBlank)
        val albumArtists = tag?.getFirst(FieldKey.ALBUM_ARTIST).orEmpty()
            .split(ARTIST_SEPARATOR).map(String::trim).filter(String::isNotBlank)
        val track = tag?.getFirst(FieldKey.TRACK).orEmpty().takeWhile(Char::isDigit).toIntOrNull()
        return AudioFileInfo(
            title = tag?.getFirst(FieldKey.TITLE).orEmpty(),
            artists = artists,
            album = tag?.getFirst(FieldKey.ALBUM).orEmpty(),
            albumArtists = albumArtists,
            durationMs = seconds.takeIf { it > 0 }?.toLong()?.times(1000),
            trackIndex = track?.takeIf { it > 0 },
        )
    }

    /** Tag readers do not cover every container the bundled decoder plays, so ask ffmpeg as a fallback. */
    fun probeDurationMs(path: Path): Long? {
        val executable = runCatching { ffmpeg.executable() }.getOrNull() ?: return null
        val process = ProcessBuilder(executable.toString(), "-nostdin", "-hide_banner", "-i", path.toString())
            .redirectErrorStream(true)
            .start()
        val text = process.inputStream.bufferedReader().use { reader -> reader.readText() }
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return null
        }
        process.destroy()
        return DURATION.find(text)?.let { match ->
            val hours = match.groupValues[1].toLong()
            val minutes = match.groupValues[2].toLong()
            val seconds = match.groupValues[3].toDouble()
            hours * 3_600_000L + minutes * 60_000L + (seconds * 1000).toLong()
        }
    }

    private fun splitFileName(stem: String): Pair<String, String?> {
        val separator = stem.indexOf(" - ")
        if (separator <= 0 || separator >= stem.length - 3) return stem to null
        return stem.substring(separator + 3).trim() to stem.substring(0, separator).trim().ifBlank { null }
    }

    companion object {
        val SUPPORTED_EXTENSIONS = setOf(
            "mp3", "flac", "m4a", "m4b", "mp4", "ogg", "oga", "opus", "wav", "aif", "aiff",
            "ape", "wv", "wma", "aac", "mka", "webm", "alac",
        )
        private val ARTIST_SEPARATOR = Regex("[/、,;&;]|\\s+&\\s+")
        private val DURATION = Regex("Duration:\\s*(\\d+):(\\d+):(\\d+(?:\\.\\d+)?)")

        fun isSupported(path: Path): Boolean {
            val name = path.fileName?.toString() ?: return false
            return name.substringAfterLast('.', "").lowercase() in SUPPORTED_EXTENSIONS
        }
    }
}
