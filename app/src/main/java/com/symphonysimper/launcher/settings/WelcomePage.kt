package com.symphonysimper.launcher.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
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
import androidx.compose.ui.unit.dp
import com.symphonysimper.launcher.LauncherApp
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
            trailingContent = { Icon(Ic.check, "Added", tint = MaterialTheme.colorScheme.primary) },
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
internal fun WelcomePage(resumes: Int, open: (Page) -> Unit) {
    val prefs = LauncherApp.instance.prefs
    val activity = LocalActivity.current
    val access = rememberAccess(resumes)
    fun about(wanted: Boolean, allowed: Boolean, usual: String) =
        if (prefs.restoredFromAccount && wanted && !allowed) "On in your backup. Allow it on this phone." else usual
    val leave: () -> Unit = {
        welcomeWaitsForHome = false
        activity?.finish()
    }
    BackHandler(onBack = leave)
    LaunchedEffect(access.isDefault) { if (access.isDefault) welcomeWaitsForHome = false }

    PageScaffold("Welcome", onBack = null, bottom = {
        Button(
            onClick = leave,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = Sizes.ThumbLift)
                .fillMaxWidth()
                .height(Sizes.Control),
        ) { Text("Done") }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                "Set up what you need now. You can change all of it later in Launcher settings.",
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
                        supportingContent = { Text("Your dock, hidden apps and search came back from your Google account.") },
                    ) { Title("Settings restored") }
                }
                Spacer(Modifier.height(12.dp))
            }
            Group {
                SetupRow(0, 4, Ic.home, "Set as default launcher", "Press Home to come back here", access.isDefault) {
                    welcomeWaitsForHome = true
                    access.askHome()
                }
                SetupRow(
                    1, 4, Ic.person, "Contacts in search",
                    about(prefs.contacts, access.contacts, "Call or message people from search"),
                    access.contactsOn, access.askContacts,
                )
                SetupRow(
                    2, 4, Ic.bell, "Notification badges",
                    about(prefs.badges, access.badges, "A dot on apps with something new"),
                    access.badgesOn,
                ) {
                    prefs.badges = true
                    access.askBadges()
                }
                NavRow(3, 4, Ic.image, "Wallpaper", "Pebbles, or your own images") { open(Page.Wallpaper) }
            }
        }
    }
}
