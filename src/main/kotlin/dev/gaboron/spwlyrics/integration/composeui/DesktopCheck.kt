@file:OptIn(com.moriafly.salt.ui.UnstableSaltUiApi::class)

package dev.gaboron.spwlyrics.integration.composeui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.moriafly.salt.ui.ItemCheck

/**
 * Thin adapter over Salt [ItemCheck]; Salt owns the row height, indicator icon, toggle semantics
 * and palette. Call sites give each item its own row or a bounded-width cell.
 */
@Composable
internal fun DesktopCheck(checked: Boolean, onChange: () -> Unit, enabled: Boolean, text: String = "", modifier: Modifier = Modifier) {
    ItemCheck(checked, { onChange() }, text, modifier, enabled)
}
