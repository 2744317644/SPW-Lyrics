package dev.spwlyrics.verify

import dev.gaboron.spwlyrics.application.OnlineArtworkImport
import dev.gaboron.spwlyrics.domain.OnlineMetadataImport
import dev.gaboron.spwlyrics.domain.TrackQuery
import dev.gaboron.spwlyrics.provider.ProviderHttpClient
import dev.gaboron.spwlyrics.provider.QqMusicProvider
import dev.gaboron.spwlyrics.provider.QqSearchClient
import java.time.Duration
import kotlin.system.exitProcess

private fun check(condition: Boolean, message: () -> String) {
    if (!condition) error(message())
}

private fun log(message: String) = println("[verify-online] $message")

fun main() {
    val http = ProviderHttpClient(Duration.ofSeconds(12))
    val provider = QqMusicProvider(http)
    val query = TrackQuery(title = "晴天", artists = listOf("周杰伦"), album = "叶惠美", durationMs = 269_000)
    try {
        val searchClient = QqSearchClient(http, timeoutMillis = 20_000)
        val candidates = try {
            searchClient.search("晴天 周杰伦", 5)
        } finally {
            searchClient.close()
        }
        check(candidates.isNotEmpty()) { "online search returned no candidates" }
        log("search OK: ${candidates.size} candidates; first=${candidates.first().title} / ${candidates.first().artists.joinToString("/")}")
        val candidate = candidates.first()
        val metadata = provider.metadata(candidate)
        log("metadata OK: title=${metadata.title} artists=${metadata.artists.joinToString("/")} album=${metadata.album}")
        val document = provider.fetch(metadata) ?: error("online lyrics fetch returned null")
        check(document.lines.any { it.text.isNotBlank() }) { "online lyrics fetch returned no lines" }
        log("lyrics fetch OK: source=${document.source} format=${document.format} lines=${document.lines.size}")
        val pending = OnlineMetadataImport.from(metadata)
        check(pending.fields.isNotEmpty()) { "metadata import would write no fields" }
        val withCover = OnlineArtworkImport().retry(pending)
        check(withCover.cover != null) { withCover.coverNotice ?: "online cover import failed" }
        log("metadata/cover import OK: fields=${pending.fields.keys} coverBytes=${withCover.cover!!.bytes.size}")
        println("[verify-online] ONLINE CHECKS PASSED")
    } catch (error: Throwable) {
        System.err.println("[verify-online] FAILED: ${error.message}")
        error.printStackTrace()
        exitProcess(1)
    }
}
