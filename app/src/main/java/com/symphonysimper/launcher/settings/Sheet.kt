package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.PageSide
import com.symphonysimper.launcher.ui.bottomFloor
import com.symphonysimper.launcher.ui.theme.pageBackground

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSheetState(): SheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PageSheet(
    title: String,
    onDismiss: () -> Unit,
    state: SheetState,
    content: @Composable ColumnScope.() -> Unit,
) {
    val background = MaterialTheme.colorScheme.pageBackground
    val scroll = rememberScrollState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = background) {
        Column(Modifier.verticalScroll(scroll).padding(horizontal = PageSide).windowInsetsPadding(bottomFloor())) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 16.dp, bottom = 20.dp))
            content()
        }
    }
}
