"""Writes the launcher backup that sets up the emulator for store screenshots.

Usage: seed.py <out.json>
"""
import json
import sys

DOCK = [
    "com.google.android.dialer/com.google.android.dialer.extensions.GoogleDialtactsActivity",
    "com.google.android.apps.messaging/com.google.android.apps.messaging.ui.ConversationListActivity",
    "com.android.chrome/com.google.android.apps.chrome.Main",
    "com.google.android.apps.photos/com.google.android.apps.photos.home.HomeActivity",
]

HIDDEN = [
    "com.android.stk/com.android.stk.StkMain",
    "com.google.android.apps.safetyhub/com.google.android.apps.safetyhub.LauncherActivity",
    "com.google.android.googlequicksearchbox/com.google.android.googlequicksearchbox.VoiceSearchActivity",
    "app.lawnchair.lawnicons/app.lawnchair.lawnicons.MainActivity",
    "com.symphonysimper.launcher/com.symphonysimper.launcher.MainActivity",
    "com.symphonysimper.launcher.dev/com.symphonysimper.launcher.MainActivity",
    "dev.test.themeicons/android.app.Activity",
    "dev.test.themeicons/dev.test.themeicons.Globe",
]

SETTINGS = {
    "version": 5,
    "home": {
        "dock": DOCK,
        "hiddenApps": sorted(HIDDEN),
        "searchOnlyApps": [],
        "notificationBadges": True,
        "portraitOnly": True,
    },
    "style": {"size": 1, "themedDock": True, "themedDrawer": True},
    "search": {
        "engine": "google",
        "customUrl": "",
        "contacts": {"enabled": True, "whatsApp": True, "message": True, "call": True},
    },
}

if __name__ == "__main__":
    with open(sys.argv[1], "w") as out:
        json.dump(SETTINGS, out, indent=2)
