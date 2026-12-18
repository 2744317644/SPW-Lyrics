package dev.gaboron.spwlyrics.integration.composeui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.moriafly.salt.ui.Card
import com.moriafly.salt.ui.UnstableSaltUiApi
import com.moriafly.salt.ui.dialog.AdaptiveDialogSize
import com.moriafly.salt.ui.dialog.BasicAdaptiveDialog
import com.moriafly.salt.ui.dialog.DialogDefaults

@OptIn(UnstableSaltUiApi::class)
@Composable
internal fun DesktopDialog(dismiss: () -> Unit, content: @Composable () -> Unit) {
    BasicAdaptiveDialog(dismiss, AdaptiveDialogSize.Standard) {
        Card(
            shape = DialogDefaults.shape,
            color = DialogDefaults.containerColor,
            border = DialogDefaults.border,
        ) {
            Box(Modifier.padding(DialogDefaults.contentPadding)) { content() }
        }
    }
}
