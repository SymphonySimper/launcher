package com.symphonysimper.launcher.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.ControlButton
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.pageBackground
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
    option: (@Composable () -> Unit)? = null,
) {
    val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    fun closeThen(then: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { then() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = MaterialTheme.colorScheme.pageBackground,
    ) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = Sizes.ThumbLift)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 16.dp, bottom = 20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                InfoRow(0, 2, Ic.restore, changes, changesAbout)
                InfoRow(1, 2, Ic.check, stringResource(R.string.stays), staysAbout)
            }
            if (option != null) {
                Spacer(Modifier.height(12.dp))
                option()
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { closeThen(onDismiss) },
                    shapes = ControlButton.shapes,
                    contentPadding = ControlButton.contentPadding,
                    modifier = Modifier.weight(1f).height(Sizes.Control),
                ) { ControlButton.Label { Text(stringResource(R.string.cancel)) } }
                Button(
                    onClick = { closeThen(onConfirm) },
                    shapes = ControlButton.shapes,
                    contentPadding = ControlButton.contentPadding,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.weight(1f).height(Sizes.Control),
                ) { ControlButton.Label { Text(confirm) } }
            }
        }
    }
}

@Composable
private fun InfoRow(i: Int, n: Int, icon: ImageVector, title: String, about: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceBright, ListItemDefaults.segmentedShapes(i, n).shape)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Lead(icon)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title)
            Text(about, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
