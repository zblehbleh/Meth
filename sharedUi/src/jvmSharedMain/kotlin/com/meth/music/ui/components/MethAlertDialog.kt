package com.meth.music.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * METH: every small "are you sure / pick one" pop-up in the menus' look: the sheet colour, round
 * 28 dp corners, no tint. A drop-in for Material's [AlertDialog], so each pop-up keeps its own
 * buttons and logic.
 */
@Composable
fun MethAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    val colors = methSheetColors()
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        title = title,
        text = text,
        shape = RoundedCornerShape(28.dp),
        containerColor = colors.sheet,
        titleContentColor = colors.label,
        textContentColor = colors.sub,
        tonalElevation = 0.dp,
    )
}
