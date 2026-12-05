package com.symphonysimper.launcher.settings

import android.app.StatusBarManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.ui.ControlButton
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.requestAddStayAwakeTile
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.welcomeWaitsForHome
import com.symphonysimper.launcher.ui.fadingEdges
import com.symphonysimper.launcher.ui.theme.pageBackground

@Composable
private fun SetupRow(
    i: Int,
    n: Int,
    icon: ImageVector,
    title: String,
    description: String,
    done: Boolean,
    pending: ImageVector? = null,
    onClick: () -> Unit,
) {
    val shapes = ListItemDefaults.segmentedShapes(i, n)
    val doneLabel = stringResource(R.string.done)
    val lead = @Composable { BadgeLead(icon, if (done) Ic.check else pending, doneLabel.takeIf { done }, pending = !done) }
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
internal fun StayAwakeTileRow(i: Int, n: Int) {
    val context = LocalContext.current
    val notify = LocalNotify.current
    SetupRow(
        i, n, Ic.coffee, stringResource(R.string.stay_awake_label), stringResource(R.string.stay_awake_about),
        LauncherApp.instance.prefs.stayAwakeTileAdded,
        pending = Ic.add,
    ) {
        context.requestAddStayAwakeTile { result ->
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> notify(R.string.tile_added)
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> notify(R.string.tile_already_added)
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                else -> notify(R.string.tile_failed, failed = true)
            }
        }
    }
}

@Composable
internal fun WelcomePage(resumes: Int, open: (Page) -> Unit) {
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
        Button(
            onClick = leave,
            shapes = ControlButton.shapes,
            contentPadding = ControlButton.contentPadding,
            modifier = Modifier.weight(1f).height(Sizes.Control),
        ) { ControlButton.Label { Text(stringResource(R.string.done)) } }
    }) {
        val scroll = rememberScrollState()
        Column(Modifier.fadingEdges(scroll, MaterialTheme.colorScheme.pageBackground).verticalScroll(scroll).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.welcome_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            )
            Group {
                SetupRow(0, 5, Ic.home, stringResource(R.string.set_default), stringResource(R.string.press_home), access.isDefault) {
                    welcomeWaitsForHome = true
                    access.askHome()
                }
                SetupRow(
                    1, 5, Ic.person, stringResource(R.string.contacts_in_search),
                    stringResource(R.string.contacts_about),
                    access.contactsOn, onClick = access.askContacts,
                )
                SetupRow(
                    2, 5, Ic.bell, stringResource(R.string.notification_badges),
                    stringResource(R.string.badges_about),
                    access.badgesOn,
                ) {
                    prefs.badges = true
                    access.askBadges()
                }
                StayAwakeTileRow(3, 5)
                NavRow(4, 5, Ic.palette, stringResource(R.string.themes)) {
                    open(Page.Themes)
                }
            }
        }
    }
}
