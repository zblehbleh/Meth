package com.meth.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * METH: every bottom sheet in the app in the menus' look (docs/design/meth-app-mock.html): it
 * floats 8 dp in from the edges with 34 dp corners, in the menus' sheet colour, under a small grab
 * bar. A drop-in for [ModalBottomSheet], so a sheet keeps its own state and behaviour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MethModalSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    /** For a sheet over the player, which is dark in both themes. */
    dark: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = if (dark) MethSheetDark else methSheetColors()
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = Modifier
            .navigationBarsPadding()
            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        shape = RoundedCornerShape(34.dp),
        containerColor = colors.sheet,
        contentColor = colors.label,
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 9.dp, bottom = 8.dp)
                    .size(width = 38.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.sub.copy(alpha = 0.35f)),
            )
        },
        contentWindowInsets = { WindowInsets(0) },
        content = content,
    )
}
