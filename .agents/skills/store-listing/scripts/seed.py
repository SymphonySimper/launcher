"""Writes the launcher backup zip that sets up the emulator for store screenshots.

Usage: seed.py <wallpaper dir> <out.zip> [active theme]
The wallpaper dir holds <scene>-light.jpg and <scene>-dark.jpg for every theme below.
"""
import json
import sys
import zipfile
from pathlib import Path

THEMES = ["Dunes", "Tide", "Bloom", "Moss"]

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
    "version": 2,
    "dock": DOCK,
    "hiddenApps": sorted(HIDDEN),
    "searchOnlyApps": [],
    "notificationBadges": True,
    "portraitOnly": True,
    "layoutScale": 1,
    "shuffle": "daily",
    "search": {
        "engine": "google",
        "customUrl": "",
        "contacts": True,
        "contactWhatsApp": True,
        "contactMessage": True,
        "contactCall": True,
    },
}


def theme_json(name: str) -> dict:
    return {
        "name": name,
        "framing": {},
        "looks": {mode: {"color": None, "dock": True, "drawer": True} for mode in ("light", "dark")},
        "colors": {},
        "archived": False,
    }


def main(wallpapers: Path, out: Path, active: str) -> None:
    settings = dict(SETTINGS, activeTheme=active.lower())
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as zip:
        zip.writestr("settings.json", json.dumps(settings, indent=2))
        for name in THEMES:
            folder = f"themes/{name.lower()}"
            zip.writestr(f"{folder}/theme.json", json.dumps(theme_json(name), indent=2))
            zip.write(wallpapers / f"{name.lower()}-light.jpg", f"{folder}/homeLight.jpg")
            zip.write(wallpapers / f"{name.lower()}-dark.jpg", f"{folder}/homeDark.jpg")


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3] if len(sys.argv) > 3 else THEMES[0])
