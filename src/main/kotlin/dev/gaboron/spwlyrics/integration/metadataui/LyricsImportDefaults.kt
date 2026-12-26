package dev.gaboron.spwlyrics.integration.metadataui

import dev.gaboron.spwlyrics.domain.LyricsPart

/**
 * Default checkbox state for the online import review panel.
 *
 * [ALL] reproduces the original behaviour: lyrics are still only pre-selected when the
 * fill-missing preset applies, and every available lyric part is kept.
 */
internal data class LyricsImportDefaults(
    val lyrics: Boolean = true,
    val translation: Boolean = true,
    val romanization: Boolean = true,
) {
    fun allows(part: LyricsPart): Boolean = when (part) {
        LyricsPart.ORIGINAL -> true
        LyricsPart.TRANSLATION -> translation
        LyricsPart.ROMANIZATION -> romanization
    }

    companion object {
        val ALL = LyricsImportDefaults()
    }
}
