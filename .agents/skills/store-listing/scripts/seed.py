"""Writes the launcher's settings file that sets up the emulator for store screenshots.

It's Android's SharedPreferences XML. device.sh copies it over the app's own file.

Usage: seed.py <out.xml>
"""
import json
import sys
from xml.sax.saxutils import escape, quoteattr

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
    "com.symphonysimper.launcher.debug/com.symphonysimper.launcher.MainActivity",
    "com.symphonysimper.launcher.dev/com.symphonysimper.launcher.MainActivity",
    "dev.test.themeicons/android.app.Activity",
    "dev.test.themeicons/dev.test.themeicons.Globe",
]

SETTINGS = {
    "initialized": True,
    "welcomed": True,
    "dock": DOCK,
    "hidden": set(HIDDEN),
    "hidden_in_search": False,
    "badges": True,
    "contacts": True,
    "contact_whatsapp": True,
    "contact_message": True,
    "contact_call": True,
    "engine": "google",
    "custom_url": "",
    "portrait_only": True,
    "themed_icons": True,
    "layout_scale": 1.0,
}


def entry(name, value):
    key = quoteattr(name)
    if isinstance(value, bool):
        return f"<boolean name={key} value=\"{str(value).lower()}\" />"
    if isinstance(value, float):
        return f"<float name={key} value=\"{value}\" />"
    if isinstance(value, set):
        items = "".join(f"<string>{escape(item)}</string>" for item in sorted(value))
        return f"<set name={key}>{items}</set>"
    if isinstance(value, list):
        value = json.dumps(value, separators=(",", ":"))
    return f"<string name={key}>{escape(value)}</string>"


if __name__ == "__main__":
    with open(sys.argv[1], "w") as out:
        out.write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n")
        out.writelines(f"    {entry(name, value)}\n" for name, value in SETTINGS.items())
        out.write("</map>\n")
