package dev.gaboron.spwlyrics.integration.composeui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.moriafly.salt.ui.Icon

internal enum class DesktopGlyph { Search, Refresh, Chevron, Dropdown, Check, Library, Lyrics, Back, Exit, Edit, Drag, Undo, Redo, Loader, LocateFixed, Warning, Settings }

/**
 * Single icon slot backed by the Lucide linear icon set (24x24 viewBox, 2-unit rounded stroke).
 * Using one vector family keeps stroke weight, caps and optical size consistent across the app.
 */
@Composable
internal fun DesktopIcon(glyph: DesktopGlyph, color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Icon(imageVector = glyph.vector, contentDescription = null, modifier = modifier, tint = color)
}

private fun lucide(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        paths.forEach { data ->
            addPath(
                pathData = PathParser().parsePathString(data).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

private fun dot(cx: Int, cy: Int, r: Int = 1): String =
    "M${cx + r} ${cy}a$r $r 0 1 1 -${2 * r} 0 $r $r 0 1 1 ${2 * r} 0"

private val desktopIcons: Map<DesktopGlyph, ImageVector> by lazy {
    mapOf(
        DesktopGlyph.Search to lucide("Search", "m21 21-4.34-4.34", "M19 11a8 8 0 1 1-16 0 8 8 0 1 1 16 0"),
        DesktopGlyph.Refresh to lucide("Refresh",
            "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8",
            "M21 3v5h-5",
            "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16",
            "M8 16H3v5"),
        DesktopGlyph.Chevron to lucide("Chevron", "m6 9 6 6 6-6"),
        DesktopGlyph.Dropdown to lucide("Dropdown", "m6 9 6 6 6-6"),
        DesktopGlyph.Check to lucide("Check", "M20 6 9 17l-5-5"),
        DesktopGlyph.Library to lucide("Library", "m16 6 4 14", "M12 6v14", "M8 8v12", "M4 4v16"),
        DesktopGlyph.Lyrics to lucide("Lyrics",
            "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z",
            "M14 2v5a1 1 0 0 0 1 1h5",
            "M10 9H8",
            "M16 13H8",
            "M16 17H8"),
        DesktopGlyph.Back to lucide("Back", "m15 18-6-6 6-6"),
        DesktopGlyph.Exit to lucide("Exit", "M18 6 6 18", "m6 6 12 12"),
        DesktopGlyph.Edit to lucide("Edit",
            "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z",
            "m15 5 4 4"),
        DesktopGlyph.Drag to lucide("Drag",
            dot(9, 5), dot(9, 12), dot(9, 19), dot(15, 5), dot(15, 12), dot(15, 19)),
        DesktopGlyph.Undo to lucide("Undo",
            "M9 14 4 9l5-5",
            "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11"),
        DesktopGlyph.Redo to lucide("Redo",
            "m15 14 5-5-5-5",
            "M20 9H9.5A5.5 5.5 0 0 0 4 14.5 5.5 5.5 0 0 0 9.5 20H13"),
        DesktopGlyph.Loader to lucide("Loader", "M21 12a9 9 0 1 1-6.219-8.56"),
        DesktopGlyph.LocateFixed to lucide("LocateFixed",
            "M2 12h3", "M19 12h3", "M12 2v3", "M12 19v3",
            "M19 12a7 7 0 1 1-14 0 7 7 0 1 1 14 0",
            "M15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0"),
        DesktopGlyph.Warning to lucide("Warning",
            "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 20h16a2 2 0 0 0 1.73-2Z",
            "M12 9v4",
            "M12 17h.01"),
        DesktopGlyph.Settings to lucide("Settings",
            "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.38a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
            "M15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0"),
    )
}

internal val DesktopGlyph.vector: ImageVector
    get() = desktopIcons.getValue(this)
