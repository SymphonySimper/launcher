package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.ControlButton
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.Lead
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionSheet(
    title: String,
    note: String?,
    action: String,
    colors: ButtonColors,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberSheetState()
    val scope = rememberCoroutineScope()
    fun closeThen(then: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { then() }
    }
    PageSheet(title, note, onDismiss, state) {
        content()
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton(
                stringResource(R.string.cancel),
                ButtonDefaults.outlinedButtonColors(),
                border = ButtonDefaults.outlinedButtonBorder(),
            ) { closeThen(onDismiss) }
            ControlButton(action, colors) { closeThen(onConfirm) }
        }
    }
}

@Composable
internal fun ConfirmSheet(
    title: String,
    changes: String,
    changesAbout: String,
    staysAbout: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    notes: RowList.() -> Unit = {},
) = ActionSheet(title, note = null, confirm, MaterialTheme.colorScheme.run { ButtonDefaults.buttonColors(error, onError) }, onConfirm, onDismiss) {
    SegmentedRows {
        notes()
        row { InfoRow(it, Ic.restore, changes, changesAbout) }
        row { InfoRow(it, Ic.check, stringResource(R.string.stays), staysAbout) }
    }
}

@Composable
internal fun InfoRow(shapes: ListItemShapes, icon: ImageVector, title: String, about: String) = SegmentedListItem(
    shapes = shapes,
    colors = itemColors,
    leadingContent = { Lead(icon) },
    supportingContent = { Text(about) },
) { Text(title) }
