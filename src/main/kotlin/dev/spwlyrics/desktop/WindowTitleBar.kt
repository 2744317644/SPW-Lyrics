package dev.spwlyrics.desktop

import androidx.compose.ui.awt.ComposeWindow
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

internal interface DwmApi : Library {
    fun DwmSetWindowAttribute(hwnd: Pointer, attribute: Int, pvAttribute: IntByReference, cbAttribute: Int): Int
}

internal interface User32WindowApi : Library {
    fun FindWindowW(className: WString?, windowName: WString?): Pointer?
}

/**
 * Paints the native Windows caption (title bar) with the app theme through DWM.
 *
 * - Windows 10 2004+ / Windows 11 understand DWMWA_USE_IMMERSIVE_DARK_MODE (20; older Windows 10
 *   builds used 19), which switches caption glyphs and buttons between light and dark.
 * - Windows 11 22H2 (build 22621+) also understands DWMWA_CAPTION_COLOR / DWMWA_TEXT_COLOR /
 *   DWMWA_BORDER_COLOR, which let the caption background, caption text and window border use the
 *   exact app colours instead of the system white/graphite. On systems that reject those
 *   attributes the class still applies immersive dark/light; the light caption then stays
 *   system-coloured (Windows limitation, not a bug in the app).
 *
 * The attributes are re-applied when the theme changes, when the window is moved/resized, when it
 * is maximised/restored and when it is re-activated, because some Windows builds reset custom
 * caption colours on DWM state changes.
 */
internal class WindowTitleBar(private val window: ComposeWindow) {
    private val dwm: DwmApi? = runCatching { Native.load("dwmapi", DwmApi::class.java) }.getOrNull()
    private val user32: User32WindowApi? = runCatching { Native.load("user32", User32WindowApi::class.java) }.getOrNull()
    private var dark = false
    private var background = 0
    private var text = 0
    private var border = 0
    private var hasColors = false
    private var attached = false
    private var colorAttributesSupported = true

    private val componentListener = object : ComponentAdapter() {
        override fun componentResized(e: ComponentEvent?) = applyCaption()
        override fun componentMoved(e: ComponentEvent?) = applyCaption()
        override fun componentShown(e: ComponentEvent?) = applyCaption()
    }

    private val windowListener = object : WindowAdapter() {
        override fun windowActivated(e: WindowEvent?) = applyCaption()
        override fun windowDeiconified(e: WindowEvent?) = applyCaption()
        override fun windowStateChanged(e: WindowEvent?) = applyCaption()
    }

    fun attach() {
        if (attached) return
        attached = true
        window.addComponentListener(componentListener)
        window.addWindowListener(windowListener)
    }

    fun detach() {
        if (!attached) return
        attached = false
        window.removeComponentListener(componentListener)
        window.removeWindowListener(windowListener)
    }

    fun update(dark: Boolean, backgroundArgb: Int, textArgb: Int, borderArgb: Int) {
        this.dark = dark
        background = backgroundArgb
        text = textArgb
        border = borderArgb
        hasColors = true
        applyCaption()
    }

    private fun applyCaption() {
        if (!hasColors) return
        val api = dwm ?: return
        val hwnd = resolveHandle() ?: return
        val darkRef = IntByReference(if (dark) 1 else 0)
        val darkResult = api.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, darkRef, Int.SIZE_BYTES)
        if (darkResult != 0) api.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE_LEGACY, darkRef, Int.SIZE_BYTES)
        if (colorAttributesSupported) {
            val ok = setColor(api, hwnd, DWMWA_CAPTION_COLOR, headerColorRef(background)) and
                setColor(api, hwnd, DWMWA_TEXT_COLOR, headerColorRef(text)) and
                setColor(api, hwnd, DWMWA_BORDER_COLOR, headerColorRef(border))
            if (!ok) colorAttributesSupported = false
        }
    }

    private fun setColor(api: DwmApi, hwnd: Pointer, attribute: Int, colorRef: Int): Boolean {
        val ref = IntByReference(colorRef)
        return api.DwmSetWindowAttribute(hwnd, attribute, ref, Int.SIZE_BYTES) == 0
    }

    private fun resolveHandle(): Pointer? {
        val handle = runCatching { window.windowHandle }.getOrNull() ?: 0L
        if (handle != 0L) return Pointer(handle)
        return runCatching { user32?.FindWindowW(null, WString(window.title)) }.getOrNull()
    }

    private companion object {
        const val DWMWA_USE_IMMERSIVE_DARK_MODE_LEGACY = 19
        const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
        const val DWMWA_BORDER_COLOR = 34
        const val DWMWA_CAPTION_COLOR = 35
        const val DWMWA_TEXT_COLOR = 36

        /** ARGB -> Win32 COLORREF (0x00BBGGRR). */
        fun headerColorRef(argb: Int): Int =
            ((argb shr 16) and 0xFF) or (((argb shr 8) and 0xFF) shl 8) or ((argb and 0xFF) shl 16)
    }
}
