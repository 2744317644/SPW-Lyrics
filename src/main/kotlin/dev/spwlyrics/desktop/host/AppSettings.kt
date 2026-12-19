package dev.spwlyrics.desktop.host

import dev.gaboron.spwlyrics.application.AutomaticReplacementPolicy
import dev.gaboron.spwlyrics.domain.LyricsContentMode
import dev.gaboron.spwlyrics.domain.LyricsPreferenceInput
import dev.gaboron.spwlyrics.domain.LyricsPreferences
import dev.gaboron.spwlyrics.domain.LyricsPriorityMode
import dev.gaboron.spwlyrics.domain.LyricsSourceSelection
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

/** Title ordering chosen for the sidebar library list. */
internal enum class LibrarySortOrder(val storageValue: String) {
    TITLE_ASCENDING("title_ascending"),
    TITLE_DESCENDING("title_descending");

    fun toggled(): LibrarySortOrder =
        if (this == TITLE_ASCENDING) TITLE_DESCENDING else TITLE_ASCENDING

    companion object {
        fun fromStorage(value: String?): LibrarySortOrder =
            entries.firstOrNull { it.storageValue == value } ?: TITLE_ASCENDING
    }
}

/**
 * Standalone replacement for the plugin's host config manager. Values keep the upstream key names so a
 * migration from the plugin data directory stays readable.
 */
internal class AppSettings private constructor(
    private val path: Path,
    private val onSelectionChanged: () -> Unit,
    private val onContentChanged: () -> Unit,
) {
    private val values = Properties()

    init {
        runCatching {
            if (Files.isRegularFile(path)) Files.newInputStream(path).use(values::load)
        }
        migrateSourceSelection()
    }

    var libraryFolder: String
        get() = values.getProperty(KEY_LIBRARY_FOLDER, "").trim()
        set(value) {
            if (value == libraryFolder) return
            write(mapOf(KEY_LIBRARY_FOLDER to value.trim()))
        }

    /** Absolute path of the track that was active when the application last closed. */
    var activeTrackPath: String
        get() = values.getProperty(KEY_ACTIVE_TRACK, "")
        set(value) {
            if (value == activeTrackPath) return
            write(mapOf(KEY_ACTIVE_TRACK to value))
        }

    var darkTheme: Boolean
        get() = values.getProperty(KEY_DARK_THEME, "false").toBoolean()
        set(value) = write(mapOf(KEY_DARK_THEME to value.toString())).let { }

    var volume: Float
        get() = values.getProperty(KEY_VOLUME, "1").toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
        set(value) {
            write(mapOf(KEY_VOLUME to value.coerceIn(0f, 1f).toString()))
        }

    var librarySortOrder: LibrarySortOrder
        get() = LibrarySortOrder.fromStorage(values.getProperty(KEY_LIBRARY_SORT))
        set(value) {
            if (value == librarySortOrder) return
            write(mapOf(KEY_LIBRARY_SORT to value.storageValue))
        }

    fun automaticReplacementPolicy(): AutomaticReplacementPolicy =
        AutomaticReplacementPolicy.fromConfigValue(values.getProperty(KEY_POLICY, AutomaticReplacementPolicy.ALWAYS.configValue))

    fun defaultLyricsContent(): LyricsContentMode =
        LyricsContentMode.fromConfigValue(values.getProperty(KEY_CONTENT, LyricsContentMode.DEFAULT.configValue))

    fun priorityMode(): LyricsPriorityMode =
        LyricsPriorityMode.entries.firstOrNull { it.configValue == values.getProperty(KEY_PRIORITY_MODE) }
            ?: LyricsPriorityMode.TYPE_FIRST

    fun qualityOrder(): String = values.getProperty(KEY_QUALITY_ORDER, LyricsPreferenceInput.DEFAULT_QUALITIES)

    fun sourceSelection(): LyricsSourceSelection {
        values.getProperty(KEY_SOURCE_LIST)?.let { stored ->
            return runCatching { LyricsPreferenceInput.parseSourceSelection(stored) }
                .getOrElse { LyricsPreferenceInput.defaultSelection() }
        }
        values.getProperty(KEY_SOURCE_ORDER)?.let { legacy ->
            return runCatching { LyricsPreferenceInput.migrateLegacySources(legacy) }
                .getOrElse { LyricsPreferenceInput.defaultSelection() }
        }
        return LyricsPreferenceInput.defaultSelection()
    }

    fun lyricsPreferences(): LyricsPreferences {
        val selection = sourceSelection()
        val qualities = runCatching { LyricsPreferenceInput.parseQualities(qualityOrder()) }
            .getOrElse { LyricsPreferences().qualities }
        return LyricsPreferences(priorityMode(), qualities, selection.order, selection.disabled)
    }

    fun setAutomaticReplacementPolicy(value: AutomaticReplacementPolicy) =
        write(mapOf(KEY_POLICY to value.configValue)).also { if (it) onSelectionChanged() }

    fun setDefaultLyricsContent(value: LyricsContentMode) =
        write(mapOf(KEY_CONTENT to value.configValue)).also { if (it) onContentChanged() }

    fun setPriorityMode(value: LyricsPriorityMode) =
        write(mapOf(KEY_PRIORITY_MODE to value.configValue)).also { if (it) onSelectionChanged() }

    /** Returns false when the text cannot be parsed; the previous order is kept. */
    fun setQualityOrder(text: String): Boolean {
        val parsed = runCatching { LyricsPreferenceInput.parseQualities(text) }.getOrNull() ?: return false
        return write(mapOf(KEY_QUALITY_ORDER to parsed.joinToString(", ") { qualityName(it) }))
            .also { if (it) onSelectionChanged() }
    }

    /** Persists a reordered or toggled source list immediately; disabled rows keep their position. */
    fun setSourceSelection(selection: LyricsSourceSelection): Boolean {
        val normalized = LyricsPreferenceInput.normalize(selection)
        if (normalized == sourceSelection()) return true
        return write(mapOf(KEY_SOURCE_LIST to LyricsPreferenceInput.formatSourceSelection(normalized)))
            .also { if (it) onSelectionChanged() }
    }

    /** Used by the “保存顺序” button: validates the quality text and saves both lists together. */
    fun saveSelection(qualitiesText: String, selection: LyricsSourceSelection): Boolean {
        val qualities = runCatching { LyricsPreferenceInput.parseQualities(qualitiesText) }.getOrNull() ?: return false
        val normalized = LyricsPreferenceInput.normalize(selection)
        return write(
            mapOf(
                KEY_QUALITY_ORDER to qualities.joinToString(", ") { qualityName(it) },
                KEY_SOURCE_LIST to LyricsPreferenceInput.formatSourceSelection(normalized),
            ),
        ).also { if (it) onSelectionChanged() }
    }

    /** Restores the default order, but keeps each source's current enabled/disabled switch. */
    fun resetSelection(): Boolean {
        val current = sourceSelection()
        val reset = LyricsPreferenceInput.normalize(
            LyricsSourceSelection(LyricsPreferences.DEFAULT_SOURCES, current.disabled),
        )
        return write(
            mapOf(
                KEY_PRIORITY_MODE to LyricsPriorityMode.TYPE_FIRST.configValue,
                KEY_QUALITY_ORDER to LyricsPreferenceInput.DEFAULT_QUALITIES,
                KEY_SOURCE_LIST to LyricsPreferenceInput.formatSourceSelection(reset),
            ),
        ).also { if (it) onSelectionChanged() }
    }

    /** Moves the legacy comma-separated order into the new ordered list once, then removes the old key. */
    private fun migrateSourceSelection() {
        if (values.getProperty(KEY_SOURCE_LIST) != null) return
        val legacy = values.getProperty(KEY_SOURCE_ORDER) ?: return
        val selection = runCatching { LyricsPreferenceInput.migrateLegacySources(legacy) }
            .getOrElse { LyricsPreferenceInput.defaultSelection() }
        write(
            mapOf(KEY_SOURCE_LIST to LyricsPreferenceInput.formatSourceSelection(selection)),
            remove = setOf(KEY_SOURCE_ORDER),
        )
    }

    private fun write(changes: Map<String, String>, remove: Set<String> = emptySet()): Boolean {
        val backup = Properties()
        backup.putAll(values)
        return runCatching {
            changes.forEach { (key, value) -> values.setProperty(key, value) }
            remove.forEach { key -> values.remove(key) }
            Files.createDirectories(path.toAbsolutePath().parent)
            val pending = path.resolveSibling(path.fileName.toString() + ".pending")
            Files.newOutputStream(pending).use { values.store(it, "Lyrics Editor settings") }
            runCatching { Files.move(pending, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
                .getOrElse { Files.move(pending, path, StandardCopyOption.REPLACE_EXISTING) }
            true
        }.getOrElse {
            values.clear()
            values.putAll(backup)
            false
        }
    }

    companion object {
        private const val KEY_POLICY = "automatic_replacement_policy"
        private const val KEY_CONTENT = "default_lyrics_content"
        private const val KEY_PRIORITY_MODE = "lyrics_priority_mode"
        private const val KEY_QUALITY_ORDER = "lyrics_quality_order"
        private const val KEY_SOURCE_ORDER = "lyrics_source_order"
        private const val KEY_SOURCE_LIST = "lyrics_source_order_v2"
        private const val KEY_LIBRARY_FOLDER = "library_folder"
        private const val KEY_ACTIVE_TRACK = "active_track"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_VOLUME = "volume"
        private const val KEY_LIBRARY_SORT = "library_sort_order"

        fun qualityName(quality: dev.gaboron.spwlyrics.domain.LyricsQuality): String = when (quality) {
            dev.gaboron.spwlyrics.domain.LyricsQuality.KARAOKE_SYNCED -> "逐字"
            dev.gaboron.spwlyrics.domain.LyricsQuality.LINE_SYNCED -> "逐行"
            dev.gaboron.spwlyrics.domain.LyricsQuality.PLAIN -> "普通"
        }

        fun sourceName(source: dev.gaboron.spwlyrics.domain.LyricsSource): String =
            if (source == dev.gaboron.spwlyrics.domain.LyricsSource.MUSICBRAINZ) "MusicBrainz" else source.displayName

        fun load(
            path: Path,
            onSelectionChanged: () -> Unit = {},
            onContentChanged: () -> Unit = {},
        ): AppSettings = AppSettings(path, onSelectionChanged, onContentChanged)
    }
}
