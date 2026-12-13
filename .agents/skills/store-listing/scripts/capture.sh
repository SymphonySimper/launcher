#!/usr/bin/env bash
# Captures every raw screen that .github/store/shots.json names, on the test36 emulator.
# Usage: capture.sh <work dir>. Writes <work dir>/raw/<screen>.png.
# Needs the emulator running and app/build/outputs/apk/debug/app-debug.apk built.
set -euo pipefail
work="$(realpath "${1:?usage: capture.sh <work dir>}")"
here="$(cd "$(dirname "$0")" && pwd)"
repo="$(cd "$here/../../../.." && pwd)"
export SERIAL="${SERIAL:-emulator-5554}"
export WORK_HIDDEN="$work/work-profile-apps.txt"
source "$here/device.sh"

raw="$work/raw"
mkdir -p "$raw"
[ -d "$work/wallpapers" ] || "$here/wallpapers.sh" "$work/wallpapers"

# Lawnicons themes the icons Google's apps leave plain. The F-Droid apps fill the drawer like a phone in use.
cache="${XDG_CACHE_HOME:-$HOME/.cache}/launcher-store"
mkdir -p "$cache"
[ -f "$cache/app.lawnchair.lawnicons.apk" ] ||
    gh release download -R LawnchairLauncher/lawnicons -p '*.apk' -O "$cache/app.lawnchair.lawnicons.apk"
for pkg in org.fossify.musicplayer com.beemdevelopment.aegis de.danoeh.antennapod; do
    [ -f "$cache/$pkg.apk" ] && continue
    code="$(curl -fsS "https://f-droid.org/api/v1/packages/$pkg" | python3 -c 'import json, sys; print(json.load(sys.stdin)["suggestedVersionCode"])')"
    curl -fsS -o "$cache/$pkg.apk" "https://f-droid.org/repo/${pkg}_$code.apk"
done
for apk in "$cache"/*.apk; do
    sh pm path --user 0 "$(basename "$apk" .apk)" >/dev/null 2>&1 || a install --user 0 "$apk" >/dev/null
done

a install -r "$repo/app/build/outputs/apk/debug/app-debug.apk" >/dev/null
sh cmd package set-home-activity "$MAIN" >/dev/null
sh pm grant "$P" android.permission.READ_CONTACTS
sh cmd notification allow_listener "$P/com.symphonysimper.launcher.BadgeService"
trap 'work_profile on; demo exit; sh settings put global auto_time 1; night no' EXIT
work_profile off
english_keyboard

python3 "$here/seed.py" "$work/seed.xml"
home
seed_settings "$work/seed.xml"

# Sets <scene>-<mode>.jpg as the wallpaper, in that mode.
scene() {
    night no
    set_wallpaper "$work/wallpapers/$1-$2.jpg"
    [ "$2" = dark ] && night yes
    home 3
}

# Settles the screen, then pins the clocks right before the screenshot.
capture() {
    sleep 1
    clean_status_bar
    pin_time
    sleep 2
    shot "$raw/$1.png"
    echo "$raw/$1.png"
}

open_drawer() {
    home
    for _ in 1 2 3; do
        sh input swipe 540 1700 540 500 250; sleep 3
        ui_xml | grep -q 'text="Aegis"' && return
    done
}

scene dunes dark; capture home-dunes-dark

scene tide light
sh input tap 540 2160; sleep 2; sh input text ma; sleep 3; capture search-tide-light
hide_keyboard
scene tide dark; capture home-tide-dark

scene bloom light; open_drawer; capture drawer-bloom-light
scene bloom dark; capture home-bloom-dark

scene moss dark; capture home-moss-dark
scene moss light; settings_page Style; sleep 2; capture style-moss-light
home
