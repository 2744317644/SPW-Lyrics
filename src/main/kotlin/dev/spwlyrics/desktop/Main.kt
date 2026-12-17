@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package dev.spwlyrics.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.FontHinting
import androidx.compose.ui.text.FontRasterizationSettings
import androidx.compose.ui.text.FontSmoothing
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.PlatformParagraphStyle
import androidx.compose.ui.text.PlatformSpanStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.moriafly.salt.ui.SaltConfigs
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.SaltTextStyles
import dev.spwlyrics.desktop.host.AppRuntime
import dev.spwlyrics.desktop.ui.MainScreen
import java.awt.Component
import java.awt.Container
import java.awt.Dimension
import kotlin.math.roundToInt
import org.jetbrains.skia.PixelGeometry
import org.jetbrains.skiko.SkiaLayer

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
        val configs = remember(dark) { SaltConfigs.default(isDarkTheme = dark) }
        SaltTheme(configs = configs) {
            val baselineStyles = SaltTheme.textStyles
            Window(
                onCloseRequest = ::exitApplication,
                title = "SPW Lyrics - 音乐标签编辑器",
                icon = painterResource("app-icon.png"),
                state = rememberWindowState(
                    size = DpSize(1280.dp, 840.dp),
                    position = WindowPosition(Alignment.Center),
                ),
            ) {
                val density = LocalDensity.current
                val textStyles = remember(baselineStyles, density.density) {
                    baselineStyles.withCrispText(density)
                }
                SaltTheme(configs = configs, textStyles = textStyles) {
                    DisposableEffect(Unit) {
                        window.minimumSize = Dimension(960, 640)
                        applyLcdPixelGeometry(window)
                        onDispose { }
                    }
                    MainScreen(runtime)
                }
            }
        }
    }
}

/**
 * Skia only rasterizes RGB subpixel (ClearType-like) text when the render surface knows the
 * display's subpixel layout. Skiko's Compose layer defaults that layout to UNKNOWN, which forces
 * grayscale antialiasing and makes text look soft on Windows. Point the layer's Skia surface at
 * horizontal RGB subpixels; standard LCD monitors use that ordering.
 */
private fun applyLcdPixelGeometry(root: Component): Boolean {
    var applied = false
    fun walk(component: Component) {
        if (component is SkiaLayer) {
            runCatching {
                val field = SkiaLayer::class.java.getDeclaredField("pixelGeometry")
                field.isAccessible = true
                field.set(component, PixelGeometry.RGB_H)
                component.repaint()
                applied = true
            }
        }
        if (component is Container) {
            component.components.forEach(::walk)
        }
    }
    walk(root)
    return applied
}

private fun crispPlatformStyle(): PlatformTextStyle = PlatformTextStyle(
    spanStyle = PlatformSpanStyle.Default,
    paragraphStyle = PlatformParagraphStyle(
        fontRasterizationSettings = FontRasterizationSettings(
            smoothing = FontSmoothing.SubpixelAntiAlias,
            hinting = FontHinting.Full,
            subpixelPositioning = false,
            autoHintingForced = true,
        ),
    ),
)

private fun SaltTextStyles.withCrispText(density: Density): SaltTextStyles {
    val style = crispPlatformStyle()
    // Windows 自带的 Microsoft YaHei UI 带完整 TrueType 微调指令，
    // 在 125%/150% 等非整数缩放下比缺少微调指令的 MiSans 更清晰。
    val font = FontFamily("Microsoft YaHei UI")
    fun TextStyle.crisp(): TextStyle {
        val snappedSize = with(density) {
            fontSize.toPx().roundToInt().coerceAtLeast(1).toSp()
        }
        return copy(fontFamily = font, platformStyle = style, fontSize = snappedSize)
    }
    return SaltTextStyles(
        main = main.crisp(),
        sub = sub.crisp(),
        paragraph = paragraph.crisp(),
        largeTitle = largeTitle.crisp(),
    )
}
