package dev.gaboron.spwlyrics.application

import dev.gaboron.spwlyrics.domain.LyricsPreferences
import dev.gaboron.spwlyrics.domain.LyricsQualityProfile
import dev.gaboron.spwlyrics.domain.LyricsQualityRanking
import dev.gaboron.spwlyrics.domain.LyricsSource
import dev.gaboron.spwlyrics.domain.RankedLyric

/** Ranks fetched candidates by parsed lyric quality, match confidence, and internal source priority. */
internal object LyricsSelectionPolicy {
    private val PRIMARY_SOURCES = setOf(
        LyricsSource.AMLL,
        LyricsSource.QQ,
        LyricsSource.KUGOU,
        LyricsSource.NETEASE,
    )

    fun select(candidates: List<FetchedLyrics>, order: LyricsPreferences? = null): FetchedLyrics? =
        candidates.minWithOrNull(Comparator { left, right -> compare(left, right, order) })

    fun compare(left: FetchedLyrics, right: FetchedLyrics, order: LyricsPreferences? = null): Int =
        LyricsQualityRanking.compare(left.toRanked(), right.toRanked(), sourceRank(order))

    fun canReplace(current: RankedLyric, replacement: RankedLyric, order: LyricsPreferences? = null): Boolean =
        LyricsQualityRanking.compare(replacement, current, sourceRank(order)) < 0

    private fun sourceRank(order: LyricsPreferences?): (LyricsSource) -> Int =
        if (order == null) ({ source -> source.priority }) else ({ source -> order.sourceRank(source) })

    fun shouldUpgrade(profile: LyricsQualityProfile, enabledSources: Set<LyricsSource>): Boolean =
        enabledSources.any { it != LyricsSource.LOCAL && it.hasLyrics } && !profile.isSufficientlyGood

    /**
     * Stops remaining queued or in-flight requests once the best result is unbeatable or already
     * satisfies the quality threshold and remaining slower sources are unlikely to upgrade it.
     */
    fun canStopEarly(best: FetchedLyrics, pendingSources: List<LyricsSource>, order: LyricsPreferences? = null): Boolean {
        if (pendingSources.isEmpty()) return true
        val profile = best.profile
        val rank = sourceRank(order)
        val bestRank = rank(best.candidate.source)
        if (profile.isAbsoluteCeiling &&
            pendingSources.none { rank(it) < bestRank }
        ) {
            return true
        }
        if (!profile.isSufficientlyGood) return false
        if (best.candidate.source == LyricsSource.AMLL &&
            best.sameRecording &&
            (profile.structuralRichness >= 1 || profile.secondaryRichness == 2)
        ) {
            return true
        }
        val primaryPending = pendingSources.any { it in PRIMARY_SOURCES }
        if (!primaryPending && (
                profile.structuralRichness >= 1 ||
                    best.candidate.source == LyricsSource.AMLL ||
                    best.sameRecording
                )
        ) {
            return true
        }
        return profile.secondaryRichness == 2 &&
            pendingSources.none { rank(it) < bestRank }
    }

    private fun FetchedLyrics.toRanked() = RankedLyric(
        profile = profile,
        matchScore = matchScore,
        sameRecording = sameRecording,
        source = candidate.source,
    )
}
