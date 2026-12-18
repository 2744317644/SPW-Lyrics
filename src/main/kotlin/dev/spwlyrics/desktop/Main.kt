@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package dev.spwlyrics.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.moriafly.salt.ui.SaltColors
import com.moriafly.salt.ui.SaltConfigs
import com.moriafly.salt.ui.SaltDynamicColors
import com.moriafly.salt.ui.SaltTextStyles
import com.moriafly.salt.ui.SaltTheme
import dev.spwlyrics.desktop.host.AppRuntime
import dev.spwlyrics.desktop.ui.MainScreen
import java.awt.Dimension
import kotlin.math.roundToInt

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
        val dynamicColors = remember { appDynamicColors }
        SaltTheme(configs = configs, dynamicColors = dynamicColors) {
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
                    baselineStyles.withWindowsFont(density)
                }
                val titleBar = remember(window) { WindowTitleBar(window) }
                DisposableEffect(titleBar) {
                    titleBar.attach()
                    onDispose { titleBar.detach() }
                }
                SaltTheme(configs = configs, dynamicColors = dynamicColors, textStyles = textStyles) {
                    val colors = SaltTheme.colors
                    LaunchedEffect(dark, colors) {
                        titleBar.update(
                            dark = dark,
                            backgroundArgb = colors.background.toArgb(),
                            textArgb = colors.text.toArgb(),
                            borderArgb = colors.stroke.toArgb(),
                        )
                    }
                    DisposableEffect(Unit) {
                        window.minimumSize = Dimension(960, 640)
                        onDispose { }
                    }
                    MainScreen(runtime)
                }
            }
        }
    }
}

/**
 * Opaque page/card/stroke steps built on SaltUI's default palette. Avoid stacking translucent
 * grey surfaces: the previous dark theme mixed subBackground at 3% white with alpha strokes,
 * which made dark mode look grey and washed out; light mode relied on translucent white too.
 */
private val appDynamicColors = SaltDynamicColors(
    light = SaltColors.defaultLight().copy(
        highlight = Color(0xFF0A68D8),
        text = Color(0xFF16181D),
        subText = Color(0xFF5A6472),
        background = Color(0xFFEEF0F4),
        subBackground = Color(0xFFFFFFFF),
        popup = Color(0xFFFFFFFF),
        stroke = Color(0xFFD0D5DD),
        onHighlight = Color(0xFFFFFFFF),
    ),
    dark = SaltColors.defaultDark().copy(
        highlight = Color(0xFF2E94FF),
        text = Color(0xFFF2F5F9),
        subText = Color(0xFFA6B0BE),
        background = Color(0xFF121418),
        subBackground = Color(0xFF1B1F25),
        popup = Color(0xFF232830),
        stroke = Color(0xFF343B46),
        onHighlight = Color(0xFFFFFFFF),
    ),
)

private fun SaltTextStyles.withWindowsFont(density: Density): SaltTextStyles {
    // Windows 自带的 Microsoft YaHei UI 带完整 TrueType 微调指令，在 125%/150% 等
    // 非整数缩放下比缺少微调指令的 MiSans 更清晰。字体栅格化保持 Skia 默认行为：
    // 此前强制 SubpixelAntiAlias / RGB_H 会在分数缩放下产生彩边和粗细不均，
    // 反而让文字发虚；实测默认灰度抗锯齿最干净。
    val font = FontFamily("Microsoft YaHei UI")
    fun TextStyle.crisp(): TextStyle {
        val snappedSize = with(density) {
            fontSize.toPx().roundToInt().coerceAtLeast(1).toSp()
        }
        return copy(fontFamily = font, fontSize = snappedSize)
    }
    return SaltTextStyles(
        main = main.crisp(),
        sub = sub.crisp(),
        paragraph = paragraph.crisp(),
        largeTitle = largeTitle.crisp(),
    )
}
