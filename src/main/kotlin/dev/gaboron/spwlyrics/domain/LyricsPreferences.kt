package dev.gaboron.spwlyrics.domain

/** Ordered source list plus the user's enabled flags. Disabled sources stay in place but never match. */
data class LyricsSourceSelection(
    val order: List<LyricsSource> = LyricsPreferences.DEFAULT_SOURCES,
    val disabled: Set<LyricsSource> = LyricsPreferences.DEFAULT_DISABLED_SOURCES,
) {
    val enabled: List<LyricsSource> get() = order.filter { it !in disabled }
    val allDisabled: Boolean get() = order.isNotEmpty() && order.all { it in disabled }
    val hasEnabledLyrics: Boolean get() = enabled.any { it.hasLyrics }

    fun withEnabled(source: LyricsSource, enabled: Boolean): LyricsSourceSelection =
        if (source !in order) this else copy(disabled = if (enabled) disabled - source else disabled + source)
}

/**
 * Immutable snapshot of enabled sources controlling search dispatch, cache reuse, and upgrades.
 * [sourceOrder] keeps the standalone settings list order (also used for search dispatch order);
 * matching itself follows the upstream quality-first ranking.
 */
data class LyricsPreferences(
    val enabledSources: Set<LyricsSource> = DEFAULT_ENABLED_SOURCES,
    val sourceOrder: List<LyricsSource> = DEFAULT_SOURCES,
) {
    private val orderedSources: List<LyricsSource>
        get() = (sourceOrder + DEFAULT_SOURCES).distinct().filter { it != LyricsSource.LOCAL }

    /** Enabled lyric sources in the user's configured order, never including the local source. */
    val sources: List<LyricsSource>
        get() = orderedSources.filter { it in enabledSources }

    val key: String
        get() = orderedSources.filter { it in enabledSources }.joinToString(",") { it.name }

    fun isEnabled(source: LyricsSource): Boolean = source != LyricsSource.LOCAL && source in enabledSources

    /** Position of [source] in the user's configured list; lower ranks win ties. */
    fun sourceRank(source: LyricsSource): Int =
        orderedSources.indexOf(source).takeIf { it >= 0 } ?: Int.MAX_VALUE

    companion object {
        /**
         * Default enabled set keeps the standalone fork's previous defaults for the original sources
         * and opts out of the newly added upstream providers until the user enables them.
         */
        val DEFAULT_ENABLED_SOURCES: Set<LyricsSource> = linkedSetOf(
            LyricsSource.AMLL,
            LyricsSource.QQ,
            LyricsSource.KUGOU,
            LyricsSource.NETEASE,
            LyricsSource.SODA,
            LyricsSource.APPLE,
            LyricsSource.LRCSHARE,
            LyricsSource.MUSICBRAINZ,
        )

        /** Preserves the standalone list order for existing sources and appends new upstream sources. */
        val DEFAULT_SOURCES: List<LyricsSource> = listOf(
            LyricsSource.AMLL,
            LyricsSource.QQ,
            LyricsSource.SODA,
            LyricsSource.KUGOU,
            LyricsSource.NETEASE,
            LyricsSource.APPLE,
            LyricsSource.LRCSHARE,
            LyricsSource.MUSICBRAINZ,
            LyricsSource.LRCLIB,
            LyricsSource.LUNABEAT,
            LyricsSource.UNISON,
            LyricsSource.KUWO,
            LyricsSource.PETITLYRICS,
        )

        val DEFAULT_DISABLED_SOURCES: Set<LyricsSource> =
            DEFAULT_SOURCES.filterNot { it in DEFAULT_ENABLED_SOURCES }.toSet()

        fun isDefaultEnabled(source: LyricsSource): Boolean = source in DEFAULT_ENABLED_SOURCES
    }
}
