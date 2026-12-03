package com.symphonysimper.launcher.settings

import android.app.StatusBarManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.symphonysimper.launcher.LauncherApp
import com.symphonysimper.launcher.R
import com.symphonysimper.launcher.requestAddStayAwakeTile
import com.symphonysimper.launcher.ui.Ic
import com.symphonysimper.launcher.ui.theme.Sizes
import com.symphonysimper.launcher.welcomeWaitsForHome

@Composable
private fun SetupRow(i: Int, n: Int, icon: ImageVector, title: String, description: String, done: Boolean, onClick: () -> Unit) {
    val shapes = ListItemDefaults.segmentedShapes(i, n)
    val lead = @Composable { Lead(icon) }
    val support = @Composable { Text(description) }
    if (done) {
        SegmentedListItem(
            shapes = shapes,
            colors = itemColors,
            leadingContent = lead,
            supportingContent = support,
            trailingContent = { Icon(Ic.check, stringResource(R.string.added), tint = MaterialTheme.colorScheme.primary) },
        ) { Title(title) }
    } else {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            colors = itemColors,
            leadingContent = lead,
            supportingContent = support,
            trailingContent = { Icon(Ic.add, null) },
        ) { Title(title) }
    }
}

@Composable
internal fun StayAwakeTileRow(i: Int, n: Int) {
    val context = LocalContext.current
    val notify = LocalNotify.current
    SetupRow(
        i, n, Ic.coffee, stringResource(R.string.stay_awake_label), stringResource(R.string.stay_awake_about),
        LauncherApp.instance.prefs.stayAwakeTileAdded,
    ) {
        context.requestAddStayAwakeTile { result ->
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> notify(R.string.tile_added)
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> notify(R.string.tile_already_added)
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                else -> notify(R.string.tile_failed)
            }
        }
    }
}

@Composable
internal fun WelcomePage(resumes: Int, open: (Page) -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val activity = LocalActivity.current
    val access = rememberAccess(resumes)
    @Composable
    fun about(wanted: Boolean, allowed: Boolean, @StringRes usual: Int) =
        stringResource(if (prefs.restoredFromAccount && wanted && !allowed) R.string.allow_on_phone else usual)
    val leave: () -> Unit = {
        welcomeWaitsForHome = false
        activity?.finish()
    }
    BackHandler(onBack = leave)
    LaunchedEffect(access.isDefault) { if (access.isDefault) welcomeWaitsForHome = false }

    PageScaffold(stringResource(R.string.welcome), onBack = null, bottom = {
        Button(
            onClick = leave,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = Sizes.ThumbLift)
                .fillMaxWidth()
                .height(Sizes.Control),
        ) { Text(stringResource(R.string.done)) }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.welcome_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            )
            if (prefs.restoredFromAccount) {
                Group {
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(0, 1),
                        colors = itemColors,
                        leadingContent = { Lead(Ic.cloudDone) },
                        supportingContent = { Text(stringResource(R.string.restored_from_account)) },
                    ) { Title(stringResource(R.string.settings_restored)) }
                }
                Spacer(Modifier.height(12.dp))
            }
            Group {
                SetupRow(0, 5, Ic.home, stringResource(R.string.set_default), stringResource(R.string.press_home), access.isDefault) {
                    welcomeWaitsForHome = true
                    access.askHome()
                }
                SetupRow(
                    1, 5, Ic.person, stringResource(R.string.contacts_in_search),
                    about(prefs.contacts, access.contacts, R.string.contacts_about),
                    access.contactsOn, access.askContacts,
                )
                SetupRow(
                    2, 5, Ic.bell, stringResource(R.string.notification_badges),
                    about(prefs.badges, access.badges, R.string.badges_about),
                    access.badgesOn,
                ) {
                    prefs.badges = true
                    access.askBadges()
                }
                StayAwakeTileRow(3, 5)
                NavRow(4, 5, Ic.palette, stringResource(R.string.wallpaper_style), stringResource(R.string.wallpaper_style_about)) {
                    open(Page.Style)
                }
            }
        }
    }
}
