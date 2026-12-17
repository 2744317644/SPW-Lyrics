package dev.spwlyrics.desktop.host

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.gaboron.spwlyrics.application.NativeTtmlReceiver
import dev.gaboron.spwlyrics.domain.LyricsDocument
import dev.gaboron.spwlyrics.domain.LyricsSource
import dev.gaboron.spwlyrics.domain.TrackQuery

/**
 * Renders what [dev.gaboron.spwlyrics.application.LyricsOutputRouter] delivers inside this window.
 *
 * The router keeps its delivery in sync through [state] and hands over whole documents with
 * [selectDocument], so the standalone player keeps the [LyricsDocument] itself and renders it with
 * the same content-mode rules the library uses for remote lyrics.
 */
internal class LocalLyricsReceiver : NativeTtmlReceiver {

    internal class Delivery(
        val query: TrackQuery,
        val document: LyricsDocument,
        val offsetMs: Int,
        val revision: Long,
    )

    internal class State(
        val document: LyricsDocument?,
        val offsetMs: Int,
        val revision: Long,
    ) {
        override fun equals(other: Any?): Boolean =
            other is State && other.document === document && other.revision == revision

        override fun hashCode(): Int = 31 * System.identityHashCode(document) + revision.hashCode()
    }

    var delivery by mutableStateOf<Delivery?>(null)
        private set

    private var accepted = 0L

    override fun state(): Any = State(delivery?.document, delivery?.offsetMs ?: 0, accepted)

    override fun submit(query: TrackQuery, rawTtml: String, offsetMs: Long): Boolean = false

    override fun select(query: TrackQuery, rawTtml: String?, offsetMs: Long): Boolean = false

    override fun selectDocument(query: TrackQuery, document: LyricsDocument?, offsetMs: Int): Boolean? {
        if (document == null) return null
        accepted += 1
        delivery = Delivery(query, document, offsetMs, accepted)
        return true
    }

    override fun clear(query: TrackQuery) {
        accepted += 1
        delivery = null
    }

    override fun close() {
        delivery = null
    }

    /** The source that produced the document currently on screen, for the header caption. */
    val source: LyricsSource?
        get() = delivery?.document?.source
}
