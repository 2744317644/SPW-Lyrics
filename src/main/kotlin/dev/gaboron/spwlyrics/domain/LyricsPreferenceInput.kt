package dev.gaboron.spwlyrics.domain

/** Human-readable settings lists use the same order as automatic and manual selection. */
internal object LyricsPreferenceInput {
    const val DEFAULT_QUALITIES = "逐字, 逐行, 普通"
    val DEFAULT_SOURCE_ORDER: List<LyricsSource> = LyricsPreferences.DEFAULT_SOURCES
    val DEFAULT_SOURCES = DEFAULT_SOURCE_ORDER.joinToString(", ") { sourceName(it) }
    private val qualityNames = mapOf("逐字" to LyricsQuality.KARAOKE_SYNCED, "逐行" to LyricsQuality.LINE_SYNCED, "普通" to LyricsQuality.PLAIN)
    private val sourceNames = mapOf(
        "amll" to LyricsSource.AMLL,
        "qq" to LyricsSource.QQ,
        "网易" to LyricsSource.NETEASE,
        "网易云" to LyricsSource.NETEASE,
        "酷狗" to LyricsSource.KUGOU,
        "汽水" to LyricsSource.SODA,
        "apple" to LyricsSource.APPLE,
        "apple music" to LyricsSource.APPLE,
        "lrc.red" to LyricsSource.APPLE,
        "musicbrainz" to LyricsSource.MUSICBRAINZ,
        "lrclib" to LyricsSource.LRCLIB,
        "lunabeat" to LyricsSource.LUNABEAT,
        "unison" to LyricsSource.UNISON,
        "酷我" to LyricsSource.KUWO,
        "petitlyrics" to LyricsSource.PETITLYRICS,
    )

    fun sourceName(source: LyricsSource): String =
        if (source == LyricsSource.MUSICBRAINZ) "MusicBrainz" else source.displayName

    fun defaultSelection(): LyricsSourceSelection =
        LyricsSourceSelection(LyricsPreferences.DEFAULT_SOURCES, LyricsPreferences.DEFAULT_DISABLED_SOURCES)

    fun parseQualities(text: String): List<LyricsQuality> =
        values(text, "歌词类型") { name -> qualityNames[name] ?: LyricsQuality.entries.find { it.name.equals(name, true) } }

    fun parseLegacySourceOrder(text: String): List<LyricsSource> =
        values(text, "来源") { name -> resolveSource(name) }

    fun migrateLegacySources(text: String): LyricsSourceSelection {
        val listed = runCatching { parseLegacySourceOrder(text) }.getOrNull() ?: return defaultSelection()
        val omitted = DEFAULT_SOURCE_ORDER.filterNot { it in listed }
        return LyricsSourceSelection(listed + omitted, omitted.toSet())
    }

    fun parseSourceSelection(text: String): LyricsSourceSelection {
        val tokens = text.split(Regex("[,，、;；\\r\\n]+")).map(String::trim).filter(String::isNotEmpty)
        require(tokens.isNotEmpty()) { "歌词来源顺序不能为空。" }
        val order = mutableListOf<LyricsSource>()
        val disabled = mutableSetOf<LyricsSource>()
        tokens.forEach { token ->
            val separator = token.indexOfFirst { it == '=' || it == ':' }
            val name = (if (separator >= 0) token.substring(0, separator) else token).trim()
            val value = if (separator >= 0) token.substring(separator + 1).trim().lowercase() else "1"
            val source = resolveSource(name) ?: error("无法识别来源“$name”，请检查名称或恢复默认排序。")
            require(order.none { it == source }) { "来源顺序有重复项，请删除重复名称或重置。" }
            val enabled = when (value) {
                "", "1", "true", "on", "enabled", "enable", "启用" -> true
                "0", "false", "off", "disabled", "disable", "禁用" -> false
                else -> error("无法识别来源“$name”的开关状态“$value”。")
            }
            order += source
            if (!enabled) disabled += source
        }
        // Sources introduced by a newer version are appended in their default position but stay
        // disabled until the user explicitly turns them on, so upgrades never start extra requests.
        val omitted = DEFAULT_SOURCE_ORDER.filterNot { it in order }
        return LyricsSourceSelection(order + omitted, disabled + omitted)
    }

    fun normalize(selection: LyricsSourceSelection): LyricsSourceSelection {
        val listed = selection.order.filter { it != LyricsSource.LOCAL }.distinct()
        val omitted = DEFAULT_SOURCE_ORDER.filterNot { it in listed }
        val order = listed + omitted
        val disabled = selection.disabled.filter { it in order }.toSet() + omitted
        return LyricsSourceSelection(order, disabled)
    }

    fun formatSourceSelection(selection: LyricsSourceSelection): String {
        val normalized = normalize(selection)
        return normalized.order.joinToString(", ") { "${it.name}=${if (it in normalized.disabled) "0" else "1"}" }
    }

    private fun resolveSource(name: String): LyricsSource? {
        val trimmed = name.trim()
        return sourceNames[trimmed.lowercase()] ?: findByEnum(trimmed)
    }

    private fun findByEnum(name: String): LyricsSource? = LyricsSource.entries.find {
        it != LyricsSource.LOCAL && (it.name.equals(name, true) || it.displayName.equals(name, true))
    }

    private fun <T> values(text: String, label: String, resolve: (String) -> T?): List<T> {
        val tokens = text.split(Regex("[,，、;；\\r\\n>→]+")).map(String::trim).filter(String::isNotEmpty)
        require(tokens.isNotEmpty()) { "${label}顺序不能为空，可点击“重置歌词排序”。" }
        val values = tokens.map { resolve(it) ?: error("无法识别${label}“$it”，请检查名称或重置歌词排序。") }
        require(values.distinct().size == values.size) { "${label}顺序有重复项，请删除重复名称或重置。" }
        return values
    }
}
