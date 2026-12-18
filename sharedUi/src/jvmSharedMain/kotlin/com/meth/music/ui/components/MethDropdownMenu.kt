package com.meth.music.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/**
 * METH: a small menu that drops from a button, in the hold pop-up's look: sheet colour, 22 dp
 * corners, hairline edge, soft shadow. A drop-in for Material's [DropdownMenu].
 */
@Composable
fun MethDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = methSheetColors()
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(22.dp),
        containerColor = colors.sheet,
        tonalElevation = 0.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(0.5.dp, colors.line),
        content = content,
    )
}
