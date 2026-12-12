package com.symphonysimper.launcher.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.CUSTOM_ENGINE
import com.symphonysimper.launcher.ENGINES
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.searchUrlProblem

@Composable
internal fun EnginePage(onBack: () -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val options = ENGINES.map { (key, value) -> key to value.first } + (CUSTOM_ENGINE to stringResource(R.string.custom_engine))
    PageScaffold(stringResource(R.string.search_engine), onBack) {
        Group {
            options.forEachIndexed { i, (key, name) ->
                SegmentedListItem(
                    onClick = { prefs.engine = key },
                    shapes = ListItemDefaults.segmentedShapes(i, options.size),
                    modifier = Modifier.semantics {
                        role = Role.RadioButton
                        selected = prefs.engine == key
                    },
                    colors = itemColors,
                    leadingContent = { RadioButton(selected = prefs.engine == key, onClick = null) },
                    supportingContent = if (key == CUSTOM_ENGINE) {
                        {
                            val problem = prefs.customUrl.takeIf { it.isNotBlank() }?.let(::searchUrlProblem)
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
                    } else null,
                ) { Text(name) }
            }
        }
    }
}
