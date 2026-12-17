package dev.spwlyrics.verify

import dev.gaboron.spwlyrics.application.BatchMetadataOptions
import dev.gaboron.spwlyrics.application.BatchMetadataWriter
import dev.gaboron.spwlyrics.application.LyricsBatchItemState
import dev.gaboron.spwlyrics.application.LyricsBatchProcessor
import dev.gaboron.spwlyrics.application.LyricsBatchState
import dev.gaboron.spwlyrics.application.LyricsResolver
import dev.gaboron.spwlyrics.application.ResolvedLyrics
import dev.gaboron.spwlyrics.codec.AudioArtworkImages
import dev.gaboron.spwlyrics.codec.MetadataLyricsExport
import dev.gaboron.spwlyrics.codec.MetadataLyricsFormat
import dev.gaboron.spwlyrics.domain.AudioMetadata
import dev.gaboron.spwlyrics.domain.AudioMetadataField
import dev.gaboron.spwlyrics.domain.LyricLine
import dev.gaboron.spwlyrics.domain.LyricsCandidate
import dev.gaboron.spwlyrics.domain.LyricsDocument
import dev.gaboron.spwlyrics.domain.LyricsFormat
import dev.gaboron.spwlyrics.domain.LyricsQuality
import dev.gaboron.spwlyrics.domain.LyricsSource
import dev.gaboron.spwlyrics.domain.ProviderSearchStatus
import dev.gaboron.spwlyrics.domain.TrackQuery
import dev.gaboron.spwlyrics.integration.BundledFfmpeg
import dev.gaboron.spwlyrics.provider.LyricsProvider
import dev.gaboron.spwlyrics.storage.AudioArtworkTags
import dev.gaboron.spwlyrics.storage.FileAudioMetadataStore
import dev.gaboron.spwlyrics.storage.FileLyricsCache
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.deleteRecursively
import kotlin.system.exitProcess

private const val LYRICS = "[00:01.00]第一句歌词\n[00:02.50]Second line"

private fun check(condition: Boolean, message: () -> String) {
    if (!condition) error(message())
}

private fun log(message: String) = println("[verify] $message")

private fun coverPng(): ByteArray {
    val image = BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB)
    val graphics = image.createGraphics()
    graphics.color = Color(36, 108, 214)
    graphics.fillRect(0, 0, 16, 16)
    graphics.dispose()
    return ByteArrayOutputStream().use { output ->
        ImageIO.write(image, "png", output)
        output.toByteArray()
    }
}

private fun run(vararg command: String) {
    val process = ProcessBuilder(*command).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText()
    check(process.waitFor() == 0) { "command failed: ${command.joinToString(" ")}\n$output" }
}

private fun writeSampleWav(path: Path, seconds: Double = 0.6, sampleRate: Int = 16000) {
    val samples = (seconds * sampleRate).toInt()
    val dataBytes = samples * 2
    val bytes = java.nio.ByteBuffer.allocate(44 + dataBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    bytes.put("RIFF".toByteArray()).putInt(36 + dataBytes).put("WAVE".toByteArray())
    bytes.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(sampleRate)
    bytes.putInt(sampleRate * 2).putShort(2).putShort(16)
    bytes.put("data".toByteArray()).putInt(dataBytes)
    for (i in 0 until samples) {
        val value = (kotlin.math.sin(2.0 * kotlin.math.PI * 440.0 * i / sampleRate) * 12000).toInt().toShort()
        bytes.putShort(value)
    }
    Files.write(path, bytes.array())
}

private fun encodeSample(ffmpeg: Path, wavSource: Path, output: Path, codec: String) {
    if (output.fileName.toString().endsWith(".wav")) {
        Files.copy(wavSource, output, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        return
    }
    run(
        ffmpeg.toString(), "-y", "-v", "error", "-i", wavSource.toString(),
        "-c:a", codec, "-b:a", "64k", output.toString(),
    )
}

private fun verifySingleTrack(ffmpeg: Path, wavSource: Path, dir: Path, extension: String, codec: String, decodeCheck: Boolean) {
    val path = dir.resolve("single.$extension")
    encodeSample(ffmpeg, wavSource, path, codec)
    val store = FileAudioMetadataStore()
    val original = store.read(path)
    val cover = AudioArtworkImages.decode(coverPng())
    val edited = AudioMetadata(
        fields = mapOf(
            AudioMetadataField.TITLE to "测试歌曲",
            AudioMetadataField.ARTIST to "测试歌手",
            AudioMetadataField.ALBUM to "测试专辑",
            AudioMetadataField.ALBUM_ARTIST to "专辑歌手",
            AudioMetadataField.GENRE to "Pop",
            AudioMetadataField.TRACK to "3",
        ),
        lyrics = LYRICS,
        artwork = listOf(cover),
    )
    val saved = store.save(original, edited)
    val readBack = store.read(saved.snapshot.path).metadata
    check(readBack[AudioMetadataField.TITLE] == "测试歌曲") { "$extension title mismatch: ${readBack[AudioMetadataField.TITLE]}" }
    check(readBack[AudioMetadataField.ARTIST] == "测试歌手") { "$extension artist mismatch: ${readBack[AudioMetadataField.ARTIST]}" }
    check(readBack[AudioMetadataField.ALBUM] == "测试专辑") { "$extension album mismatch" }
    check(readBack[AudioMetadataField.ALBUM_ARTIST] == "专辑歌手") { "$extension album artist mismatch" }
    check(readBack[AudioMetadataField.GENRE] == "Pop") { "$extension genre mismatch" }
    check(readBack[AudioMetadataField.TRACK] == "3") { "$extension track mismatch: ${readBack[AudioMetadataField.TRACK]}" }
    check(readBack.lyrics == LYRICS) { "$extension embedded lyrics mismatch: ${readBack.lyrics}" }
    check(AudioArtworkTags.matches(listOf(cover), readBack.artwork)) { "$extension artwork mismatch: ${readBack.artwork}" }
    if (decodeCheck) run(ffmpeg.toString(), "-v", "error", "-i", path.toString(), "-f", "null", "-")
    log("single-track roundtrip OK: $extension (tags, lyrics, cover${if (decodeCheck) ", audio decode" else ""})")

    if (extension == "mp3") {
        val second = AudioMetadata(
            fields = readBack.fields + (AudioMetadataField.TITLE to "修改后的标题"),
            lyrics = "",
            artwork = emptyList(),
        )
        store.save(store.read(path), second)
        val cleared = store.read(path).metadata
        check(cleared[AudioMetadataField.TITLE] == "修改后的标题") { "mp3 second title edit mismatch" }
        check(cleared.lyrics.isEmpty()) { "mp3 lyrics not cleared: ${cleared.lyrics}" }
        check(cleared.artwork.isEmpty()) { "mp3 artwork not cleared: ${cleared.artwork}" }
        log("single-track clear/edit OK: mp3 (title change, lyrics + cover removal)")
    }
}

private class FakeLyricsProvider(private val document: LyricsDocument) : LyricsProvider {
    override val source: LyricsSource = LyricsSource.QQ

    override fun search(query: TrackQuery, keywords: String, limit: Int): List<LyricsCandidate> =
        listOf(
            LyricsCandidate(
                source = source,
                remoteId = "verify-1",
                title = query.title,
                artists = query.artists,
                album = query.album,
                durationMs = query.durationMs,
                qualityHint = LyricsQuality.LINE_SYNCED,
            ),
        )

    override fun fetch(candidate: LyricsCandidate): LyricsDocument = document
}

private fun verifyBatch(ffmpeg: Path, wavSource: Path, dir: Path) {
    val document = LyricsDocument(
        source = LyricsSource.QQ,
        format = LyricsFormat.LRC,
        lines = listOf(
            LyricLine(startMs = 1000, endMs = 2000, text = "批量第一句"),
            LyricLine(startMs = 2500, endMs = 3500, text = "批量第二句"),
        ),
    )
    val audio = dir.resolve("batch.wav")
    encodeSample(ffmpeg, wavSource, audio, "pcm_s16le")
    val query = TrackQuery(title = "批量歌曲", artists = listOf("批量歌手"), album = "批量专辑", path = audio.toString(), durationMs = 600)
    val cache = FileLyricsCache(dir.resolve("cache"))
    cache.prepare()
    val resolver = LyricsResolver(listOf(FakeLyricsProvider(document)))
    LyricsBatchProcessor(loadLibrary = { listOf(query) }, cache = cache, resolver = resolver).use { processor ->
        val first = processor.start(includeCached = false)
        check(first.state == LyricsBatchState.RUNNING) { "batch did not start: ${first.state}" }
        val deadline = System.nanoTime() + 15_000_000_000L
        var snapshot = processor.snapshot()
        while (snapshot.state == LyricsBatchState.RUNNING && System.nanoTime() < deadline) {
            Thread.sleep(100)
            snapshot = processor.snapshot()
        }
        check(snapshot.state == LyricsBatchState.COMPLETED) { "batch did not complete: ${snapshot.state} / ${snapshot.items}" }
        val item = snapshot.items.single()
        check(item.state == LyricsBatchItemState.COMPLETED) { "batch item failed: ${item.state} ${item.message}" }
        check(cache.getLyrics(query) != null) { "batch cache entry missing" }
        log("batch processor OK: ${item.state} source=${item.source} quality=${item.quality}")

        val metadataWriter = BatchMetadataWriter(resolver)
        val resolved = ResolvedLyrics(
            candidate = LyricsCandidate(
                source = LyricsSource.QQ,
                remoteId = "verify-1",
                title = "批量歌曲",
                artists = listOf("批量歌手"),
                album = "批量专辑",
                durationMs = 600,
            ),
            document = document,
            selectionKey = resolver.selectionKey(),
        )
        val message = metadataWriter.write(
            query,
            resolved,
            BatchMetadataOptions(
                fields = setOf(AudioMetadataField.TITLE, AudioMetadataField.ARTIST, AudioMetadataField.ALBUM),
                lyrics = true,
            ),
        )
        val readBack = FileAudioMetadataStore().read(audio).metadata
        check(readBack[AudioMetadataField.TITLE] == "批量歌曲") { "batch metadata title mismatch" }
        check(readBack[AudioMetadataField.ARTIST] == "批量歌手") { "batch metadata artist mismatch" }
        check(readBack[AudioMetadataField.ALBUM] == "批量专辑") { "batch metadata album mismatch" }
        val expectedLyrics = MetadataLyricsExport.encode(document, MetadataLyricsFormat.TTML)
        check(readBack.lyrics == expectedLyrics) { "batch lyrics mismatch: ${readBack.lyrics}" }
        log("batch metadata/lyrics write OK: $message")
    }
}

@OptIn(kotlin.io.path.ExperimentalPathApi::class)
fun main() {
    val dir = Files.createTempDirectory("spw-lyrics-verify")
    try {
        val ffmpeg = BundledFfmpeg(dir.resolve("ffmpeg")).executable()
        log("bundled ffmpeg ready: $ffmpeg")
        val encoderFfmpeg = System.getenv("SPWLYRICS_VERIFY_FFMPEG")?.takeIf { it.isNotBlank() }?.let(Path::of) ?: ffmpeg
        log("sample encoder ffmpeg: $encoderFfmpeg")
        val wavSource = dir.resolve("source.wav")
        writeSampleWav(wavSource)
        val allFormats = listOf(
            "mp3" to "libmp3lame",
            "flac" to "flac",
            "ogg" to "libvorbis",
            "m4a" to "aac",
            "wav" to "pcm_s16le",
        )
        val fullFfmpeg = !System.getenv("SPWLYRICS_VERIFY_FFMPEG").isNullOrBlank()
        val formats = if (fullFfmpeg) {
            allFormats
        } else {
            log("bundled ffmpeg has no sample encoders; verifying wav only (set SPWLYRICS_VERIFY_FFMPEG to a full ffmpeg for mp3/flac/ogg/m4a)")
            allFormats.filter { it.first == "wav" }
        }
        for ((extension, codec) in formats) {
            verifySingleTrack(encoderFfmpeg, wavSource, dir, extension, codec, decodeCheck = fullFfmpeg)
        }
        verifyBatch(encoderFfmpeg, wavSource, dir)
        println("[verify] ALL LOCAL CHECKS PASSED")
    } catch (error: Throwable) {
        System.err.println("[verify] FAILED: ${error.message}")
        error.printStackTrace()
        exitProcess(1)
    } finally {
        runCatching { dir.deleteRecursively() }
    }
}
