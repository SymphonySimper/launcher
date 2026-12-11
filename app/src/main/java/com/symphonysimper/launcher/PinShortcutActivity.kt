package com.symphonysimper.launcher

import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.symphonysimper.launcher.settings.PageSheet
import com.symphonysimper.launcher.settings.rememberSheetState
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.ControlButton
import com.symphonysimper.launcher.ui.theme.LauncherTheme
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.ui.theme.mainAction
import com.symphonysimper.launcher.ui.theme.onMainAction
import com.symphonysimper.launcher.ui.theme.raised
import kotlinx.coroutines.launch

class PinShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = getSystemService(LauncherApps::class.java).getPinItemRequest(intent)
        val info = request?.shortcutInfo
        if (request == null || !request.isValid || info == null) {
            finish()
            return
        }
        WindowCompat.enableEdgeToEdge(window)
        setContent {
            LauncherTheme {
                PinSheet(
                    info,
                    onAdd = {
                        try {
                            request.accept()
                        } catch (_: IllegalStateException) {
                            toast(R.string.cant_add_shortcut)
                        }
                    },
                    onDone = ::finish,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinSheet(info: ShortcutInfo, onAdd: () -> Unit, onDone: () -> Unit) {
    val state = rememberSheetState()
    val scope = rememberCoroutineScope()
    val preview by produceState<App?>(null, info) { value = LauncherApp.instance.apps.preview(info) }
    fun close(then: () -> Unit = {}) {
        scope.launch { state.hide() }.invokeOnCompletion {
            then()
            onDone()
        }
    }
    PageSheet(stringResource(R.string.add_to_search), onDone, state) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.raised, ListItemDefaults.segmentedShapes(0, 1).shape)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            preview?.let { AppIcon(it, Sizes.RowLead) } ?: Spacer(Modifier.size(Sizes.RowLead))
            Spacer(Modifier.width(16.dp))
            Column {
                Text((info.longLabel ?: info.shortLabel)?.toString().orEmpty(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                preview?.shortcut?.owner?.let {
                    Text(it.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { close() },
                shapes = ControlButton.shapes,
                contentPadding = ControlButton.contentPadding,
                modifier = Modifier.weight(1f).height(Sizes.Control),
            ) { ControlButton.Label { Text(stringResource(R.string.cancel)) } }
            Button(
                onClick = { close(onAdd) },
                shapes = ControlButton.shapes,
                contentPadding = ControlButton.contentPadding,
                colors = MaterialTheme.colorScheme.run { ButtonDefaults.buttonColors(mainAction, onMainAction) },
                modifier = Modifier.weight(1f).height(Sizes.Control),
            ) { ControlButton.Label { Text(stringResource(R.string.add)) } }
        }
    }
}
