package com.symphonysimper.launcher

import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.symphonysimper.launcher.settings.ActionSheet
import com.symphonysimper.launcher.settings.mainButtonColors
import com.symphonysimper.launcher.ui.AppIcon
import com.symphonysimper.launcher.ui.LeadGap
import com.symphonysimper.launcher.ui.theme.LauncherTheme
import com.symphonysimper.launcher.ui.theme.Sizes

class PinShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = getSystemService(LauncherApps::class.java).getPinItemRequest(intent)
        val info = request?.shortcutInfo
        if (info == null || !request.isValid) {
            finish()
            return
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            LauncherTheme {
                PinSheet(info, onAdd = { name -> add(request, info, name) }, onDismiss = ::finish)
            }
        }
    }

    private fun add(request: LauncherApps.PinItemRequest, info: ShortcutInfo, name: String) {
        val added = try {
            request.accept()
        } catch (_: IllegalStateException) {
            false
        }
        if (added) LauncherApp.instance.apps.added(info, name) else toast(R.string.cant_add_shortcut)
        finish()
    }
}

@Composable
private fun PinSheet(info: ShortcutInfo, onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    val apps = LauncherApp.instance.apps
    val preview by produceState<App?>(null, info) { value = apps.preview(info) }
    val shortcut = preview ?: return
    var name by rememberSaveable { mutableStateOf(shortcut.label) }
    // An outlined field adds half its label's height above its box.
    val labelRise = with(LocalDensity.current) { MaterialTheme.typography.bodySmall.lineHeight.toDp() / 2 }
    ActionSheet(
        stringResource(R.string.add_shortcut_title),
        stringResource(R.string.add_shortcut_about),
        stringResource(R.string.add),
        mainButtonColors,
        { onAdd(name) },
        onDismiss,
    ) {
        Row(Modifier.padding(start = 16.dp), Arrangement.spacedBy(LeadGap), Alignment.CenterVertically) {
            Box(Modifier.padding(top = labelRise)) { AppIcon(shortcut, Sizes.RowLead) }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.shortcut_name)) },
                placeholder = { Text(shortcut.label) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f),
            )
        }
    }
}
