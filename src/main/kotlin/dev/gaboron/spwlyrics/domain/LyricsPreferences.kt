package dev.gaboron.spwlyrics.domain

enum class LyricsPriorityMode(val configValue: String) { TYPE_FIRST("type_first"), SOURCE_FIRST("source_first") }

/** Ordered source list plus the user's enabled flags. Disabled sources stay in place but never match. */
data class LyricsSourceSelection(
    val order: List<LyricsSource> = LyricsPreferences.DEFAULT_SOURCES,
    val disabled: Set<LyricsSource> = emptySet(),
) {
    val enabled: List<LyricsSource> get() = order.filter { it !in disabled }
    val allDisabled: Boolean get() = order.isNotEmpty() && order.all { it in disabled }
    val hasEnabledLyrics: Boolean get() = enabled.any { it.hasLyrics }

    fun withEnabled(source: LyricsSource, enabled: Boolean): LyricsSourceSelection =
        if (source !in order) this else copy(disabled = if (enabled) disabled - source else disabled + source)
}

/** One immutable snapshot controls search, selection, cache reuse and later upgrades. */
data class LyricsPreferences(
    val mode: LyricsPriorityMode = LyricsPriorityMode.TYPE_FIRST,
    val qualities: List<LyricsQuality> = listOf(LyricsQuality.KARAOKE_SYNCED, LyricsQuality.LINE_SYNCED, LyricsQuality.PLAIN),
    val sources: List<LyricsSource> = DEFAULT_SOURCES,
    val disabledSources: Set<LyricsSource> = emptySet(),
) {
    val enabledSources: List<LyricsSource> get() = sources.filter { it !in disabledSources }

    val key: String get() = listOf(
        mode.configValue,
        qualities.joinToString(",") { it.name },
        sources.joinToString(",") { it.name },
        sources.filter { it in disabledSources }.joinToString(",") { it.name },
    ).joinToString("|")

    fun sourceRank(source: LyricsSource): Int =
        if (source in disabledSources) Int.MAX_VALUE else sources.indexOf(source).takeIf { it >= 0 } ?: Int.MAX_VALUE

    fun qualityRank(quality: LyricsQuality): Int = qualities.indexOf(quality).takeIf { it >= 0 } ?: Int.MAX_VALUE

    fun compare(leftSource: LyricsSource, leftQuality: LyricsQuality, rightSource: LyricsSource, rightQuality: LyricsQuality): Int {
        val source = sourceRank(leftSource).compareTo(sourceRank(rightSource))
        val quality = qualityRank(leftQuality).compareTo(qualityRank(rightQuality))
        return if (mode == LyricsPriorityMode.TYPE_FIRST) quality.takeIf { it != 0 } ?: source else source.takeIf { it != 0 } ?: quality
    }

    fun canImprove(document: LyricsDocument): Boolean = enabledSources.any { source ->
        source != LyricsSource.LOCAL && source.hasLyrics && compare(source, qualities.first(), document.source, document.quality) < 0
    }

    companion object {
        val DEFAULT_SOURCES: List<LyricsSource> = LyricsSource.entries.filter { it != LyricsSource.LOCAL }
    }
}
