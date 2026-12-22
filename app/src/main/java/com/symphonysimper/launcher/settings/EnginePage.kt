package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.CUSTOM_ENGINE
import com.symphonysimper.launcher.ENGINES
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.searchUrlProblem

@Composable
internal fun EnginePage(onBack: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val options = ENGINES.map { (key, value) -> key to value.name } + (CUSTOM_ENGINE to stringResource(R.string.custom_engine))
    PageScaffold(stringResource(R.string.search_engine), onBack) {
        Group {
            options.forEach { (key, name) ->
                row { shapes ->
                    val chosen = prefs.engine == key
                    RadioRow(
                        shapes,
                        name,
                        chosen,
                        supporting = if (key == CUSTOM_ENGINE) {
                            { CustomAddress(chosen) }
                        } else null,
                    ) { prefs.engine = key }
                }
            }
        }
    }
}

@Composable
private fun CustomAddress(chosen: Boolean) {
    val prefs = LauncherApp.instance.prefs
    val problem = prefs.customUrl.takeIf { chosen || it.isNotBlank() }?.let(::searchUrlProblem)
    OutlinedTextField(
        value = prefs.customUrl,
        onValueChange = {
            prefs.customUrl = it.trim()
            if (it.isNotBlank()) prefs.engine = CUSTOM_ENGINE
        },
        placeholder = { Text("https://…?q=%s") },
        isError = problem != null,
        supportingText = problem?.let { { Text(stringResource(it.message)) } },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}
