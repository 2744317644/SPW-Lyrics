package dev.spwlyrics.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.moriafly.salt.ui.SaltConfigs
import com.moriafly.salt.ui.SaltTheme
import dev.spwlyrics.desktop.host.AppRuntime
import dev.spwlyrics.desktop.ui.MainScreen
import java.awt.Dimension

/**
 * SPW Lyrics - a standalone desktop music tag editor built on the SPW Lyrics core.
 * There is no audio playback; the application focuses on tag editing, embedded lyrics,
 * online lyrics search and batch processing.
 */
fun main() {
    application {
        val runtime = remember { AppRuntime() }
        DisposableEffect(runtime) {
            onDispose { runCatching { runtime.close() } }
        }
        val dark = runtime.darkTheme
        SaltTheme(configs = remember(dark) { SaltConfigs.default(isDarkTheme = dark) }) {
            Window(
                onCloseRequest = ::exitApplication,
                title = "SPW Lyrics - 音乐标签编辑器",
                state = rememberWindowState(
                    size = DpSize(1280.dp, 840.dp),
                    position = WindowPosition(Alignment.Center),
                ),
            ) {
                DisposableEffect(Unit) {
                    window.minimumSize = Dimension(960, 640)
                    onDispose { }
                }
                DevicePixelContent { MainScreen(runtime) }
            }
        }
    }
}

/**
 * Skiko derives its scale from the monitor while the JVM already reports AWT coordinates in
 * device pixels, so Compose paints larger than the window and clips the right/bottom edges on
 * scaled displays. Undo the duplicated scale so every edge stays inside the window.
 */
@Composable
internal fun DevicePixelContent(content: @Composable () -> Unit) {
    val density = LocalDensity.current.density
    val factor = if (density > 0f) 1f / density else 1f
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .graphicsLayer(scaleX = factor, scaleY = factor, transformOrigin = TransformOrigin(0f, 0f)),
        ) {
            content()
        }
    }
}
