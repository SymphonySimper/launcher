#!/usr/bin/env bash
# Captures every raw screen that .github/store/shots.json names, on the test36 emulator.
# Usage: capture.sh <work dir>. Writes <work dir>/raw/<screen>.png.
# Needs the emulator running and app/build/outputs/apk/dev/app-dev.apk built.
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

a install -r "$repo/app/build/outputs/apk/dev/app-dev.apk" >/dev/null
sh cmd package set-home-activity "$MAIN" >/dev/null
sh pm grant "$P" android.permission.READ_CONTACTS
sh cmd notification allow_listener "$P/com.symphonysimper.launcher.BadgeService"
trap 'work_profile on; demo exit; sh settings put global auto_time 1; night no' EXIT
work_profile off

theme() {
    python3 "$here/seed.py" "$work/wallpapers" "$work/seed.zip" "$1"
    night no
    home
    restore_zip "$work/seed.zip"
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

open_drawer() { home; sh input swipe 540 1700 540 500 250; sleep 3; }

theme Dunes
home; capture home-dunes-light
sh input tap 540 2160; sleep 2; sh input text ma; sleep 3; capture search
hide_keyboard; open_drawer; capture drawer
settings_page Themes; tap_text Dunes; sleep 3; capture theme-editor
night yes; home 3; capture home-dunes-dark

theme Tide
night yes; home 3; capture home-tide-dark

theme Bloom
open_drawer; capture drawer-bloom-light
home
