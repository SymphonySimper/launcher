package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemDefaults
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
internal fun ConfirmSheet(
    title: String,
    changes: String,
    changesAbout: String,
    staysAbout: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberSheetState()
    val scope = rememberCoroutineScope()
    fun closeThen(then: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { then() }
    }
    PageSheet(title, onDismiss, state) {
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            InfoRow(0, 2, Ic.restore, changes, changesAbout)
            InfoRow(1, 2, Ic.check, stringResource(R.string.stays), staysAbout)
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton(
                stringResource(R.string.cancel),
                ButtonDefaults.outlinedButtonColors(),
                border = ButtonDefaults.outlinedButtonBorder(),
            ) { closeThen(onDismiss) }
            ControlButton(confirm, MaterialTheme.colorScheme.run { ButtonDefaults.buttonColors(error, onError) }) { closeThen(onConfirm) }
        }
    }
}

@Composable
private fun InfoRow(i: Int, n: Int, icon: ImageVector, title: String, about: String) = SegmentedListItem(
    shapes = ListItemDefaults.segmentedShapes(i, n),
    colors = itemColors,
    leadingContent = { Lead(icon) },
    supportingContent = { Text(about) },
) { Text(title) }
