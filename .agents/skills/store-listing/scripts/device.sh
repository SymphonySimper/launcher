# Helpers for driving the emulator. Source this file; it reads $SERIAL.
P=com.symphonysimper.launcher.dev
MAIN=$P/com.symphonysimper.launcher.MainActivity

a() { adb -s "$SERIAL" "$@"; }
sh() { a shell "$@"; }
demo() { sh am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }

clean_status_bar() {
    sh settings put global sysui_demo_allowed 1
    demo enter
    demo clock -e hhmm 1008
    demo battery -e level 100 -e plugged false
    demo network -e wifi show -e level 4 -e fully true
    demo network -e mobile hide
    demo notifications -e visible false
    demo status -e volume hide -e bluetooth hide -e location hide -e alarm hide -e zen hide -e mute hide -e speakerphone hide -e managed_profile hide
}

# The launcher's clock reads the real time, so pin it to match the status bar.
pin_time() {
    sh settings put global auto_time 0
    sh cmd alarm set-time "$(date -d "today 10:08" +%s)000"
}

night() { sh cmd uimode night "$1" >/dev/null; sleep 2; }
home() { sh input keyevent KEYCODE_HOME; sleep "${1:-2}"; }
# Opens the launcher's settings, then its row $1.
settings_page() {
    sh am start -a android.intent.action.APPLICATION_PREFERENCES -p "$P" >/dev/null; sleep 3
    tap_text "$1"; sleep 2
}
shot() { a exec-out screencap -p > "$1"; }
hide_keyboard() { sh input keyevent KEYCODE_ESCAPE; sleep 1; }

ui_xml() { sh uiautomator dump /sdcard/ui.xml >/dev/null; a exec-out cat /sdcard/ui.xml; }

# Taps the centre of the first view whose text or description is $1.
tap_text() {
    local bounds
    bounds="$(ui_xml | python3 -c "
import re, sys
xml = sys.stdin.read()
for node in re.finditer(r'<node [^>]*>', xml):
    n = node.group(0)
    if re.search(r'(text|content-desc)=\"' + re.escape(sys.argv[1]) + '\"', n):
        print(*map(int, re.findall(r'\d+', re.search(r'bounds=\"([^\"]+)\"', n).group(1)))); break
" "$1")"
    [ -n "$bounds" ] || { echo "No view with text $1" >&2; return 1; }
    set -- $bounds
    sh input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# Gboard keeps its own language list and prints every language on the space bar.
# Removing all but English (US) leaves the space bar blank in the search shot.
english_keyboard() {
    sh am start --activity-clear-task -a android.settings.INPUT_METHOD_SETTINGS >/dev/null; sleep 3
    tap_text Gboard; sleep 3
    tap_text Languages; sleep 3
    local others
    others="$(ui_xml | grep -o 'content-desc="[^"]*, [^"]*"' | sed 's/content-desc="\(.*\), [^,]*"/\1/' | grep -vx 'English (US)' || true)"
    if [ -n "$others" ]; then
        tap_text Edit; sleep 2
        while read -r lang; do tap_text "$lang"; sleep 1; done <<< "$others"
        tap_text Remove; sleep 2
    fi
    home
}

# The launcher doesn't set wallpapers, so Android's own cropper sets the picture on home and lock.
set_wallpaper() {
    local name id before
    name="store-$(basename "$1")"
    a push "$1" "/sdcard/Pictures/$name" >/dev/null
    sh am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Pictures/$name" >/dev/null
    sleep 2
    id="$(sh "content query --uri content://media/external/images/media --projection _id --where \"_display_name='$name'\"" | sed -n 's/.*_id=\([0-9]*\).*/\1/p' | head -1)"
    before="$(wallpaper_id)"
    for _ in 1 2 3; do
        sh am start -a android.service.wallpaper.CROP_AND_SET_WALLPAPER -t image/jpeg --grant-read-uri-permission \
            -d "content://media/external/images/media/$id" -n com.android.wallpapercropper/.WallpaperCropActivity >/dev/null
        sleep 3
        tap_text "SET WALLPAPER" || true
        sleep 3
        if [ "$(wallpaper_id)" != "$before" ]; then
            # SystemUI holds back the new colors while the screen is on.
            sh input keyevent KEYCODE_SLEEP; sleep 2; sh input keyevent KEYCODE_WAKEUP; sleep 3
            return
        fi
    done
    echo "Couldn't set $1 as the wallpaper" >&2
    return 1
}

wallpaper_id() { sh dumpsys wallpaper | sed -n 's/^ *User 0: id=\([0-9]*\).*/\1/p' | head -1; }

# Replaces the launcher's settings with the file $1. Needs a root adb, so a Google APIs image, not Google Play.
seed_settings() {
    local prefs=/data/data/$P/shared_prefs/launcher.xml
    a root >/dev/null
    a wait-for-device
    a push "$1" /data/local/tmp/launcher.xml >/dev/null
    # The home app restarts as soon as it stops. The second stop makes it load the new file.
    sh "am force-stop $P && cp /data/local/tmp/launcher.xml $prefs && am force-stop $P && rm /data/local/tmp/launcher.xml"
    sh am start -n "$MAIN" >/dev/null
    sleep 3
}

# The emulator's work profile copies every app into the drawer, even while the profile is stopped.
# So capture disables its packages for the profile, and enables them again afterwards. The list lives in $WORK_HIDDEN.
work_profile() {
    local user
    user="$(sh pm list users | sed -n 's/.*UserInfo{\([0-9]*\):work.*/\1/p')"
    [ -n "$user" ] || return 0
    if [ "$1" = off ]; then
        sh cmd package query-activities --components -a android.intent.action.MAIN -c android.intent.category.LAUNCHER --user "$user" \
            | cut -d/ -f1 | sort -u > "$WORK_HIDDEN"
        while read -r pkg; do sh pm disable-user --user "$user" "$pkg" </dev/null >/dev/null; done < "$WORK_HIDDEN"
    else
        [ -f "$WORK_HIDDEN" ] || return 0
        while read -r pkg; do sh pm enable --user "$user" "$pkg" </dev/null >/dev/null; done < "$WORK_HIDDEN"
        rm "$WORK_HIDDEN"
    fi
}
