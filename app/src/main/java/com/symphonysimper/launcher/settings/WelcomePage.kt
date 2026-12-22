package com.symphonysimper.launcher.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.welcomeWaitsForHome

@Composable
private fun SetupRow(
    shapes: ListItemShapes,
    icon: ImageVector,
    title: String,
    description: String,
    done: Boolean,
    onClick: () -> Unit,
) {
    val doneLabel = stringResource(R.string.done)
    val lead = @Composable { BadgeLead(icon, Ic.check.takeIf { done }, doneLabel.takeIf { done }) }
    val support = @Composable { Text(description) }
    if (done) {
        SegmentedListItem(
            shapes = shapes,
            colors = itemColors,
            leadingContent = lead,
            supportingContent = support,
        ) { Text(title) }
    } else {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            colors = itemColors,
            leadingContent = lead,
            supportingContent = support,
        ) { Text(title) }
    }
}

@Composable
internal fun WelcomePage(resumes: Int) {
    val prefs = LauncherApp.instance.prefs
    val activity = LocalActivity.current
    val access = rememberAccess(resumes)
    val leave: () -> Unit = {
        welcomeWaitsForHome = false
        activity?.finishAndRemoveTask()
    }
    BackHandler(onBack = leave)
    LaunchedEffect(access.isDefault) { if (access.isDefault) welcomeWaitsForHome = false }

    PageScaffold(stringResource(R.string.welcome), onBack = null, bottom = {
        BottomButton(null, stringResource(R.string.done), onClick = leave)
    }) {
        Text(
            stringResource(R.string.welcome_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        )
        Group {
            row {
                SetupRow(it, Ic.home, stringResource(R.string.set_default), stringResource(R.string.press_home), access.isDefault) {
                    welcomeWaitsForHome = true
                    access.askHome()
                }
            }
            row {
                SetupRow(
                    it, Ic.person, stringResource(R.string.contacts_in_search),
                    stringResource(R.string.contacts_about),
                    access.contactsOn, onClick = access.askContacts,
                )
            }
            row {
                SetupRow(
                    it, Ic.bell, stringResource(R.string.notification_badges),
                    stringResource(R.string.badges_about),
                    access.badgesOn,
                ) {
                    prefs.badges = true
                    access.askBadges()
                }
            }
        }
    }
}
