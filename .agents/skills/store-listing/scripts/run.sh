#!/usr/bin/env bash
# Makes every store image from scratch and puts it in .github/store.
# Usage: run.sh [work dir]. Builds the debug APK, boots test36 if it isn't running, captures, frames,
# then writes <work dir>/sheet.jpg to review all screenshots at once.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
repo="$(cd "$here/../../../.." && pwd)"
work="$(realpath "${1:-$(mktemp -d)}")"
mkdir -p "$work"
export SERIAL="${SERIAL:-emulator-5554}"
store="$repo/.github/store"
cd "$repo"

started=""
if ! adb -s "$SERIAL" get-state >/dev/null 2>&1; then
    # The emulator's prebuilt binaries look for these libraries in FHS paths, which NixOS doesn't have.
    LD_LIBRARY_PATH="$(nix build --no-link --print-out-paths $(just --evaluate emulator_libs) | sed 's|$|/lib|' | paste -sd:)" \
        ~/Android/Sdk/emulator/emulator -avd test36 -no-window -no-audio -no-boot-anim -no-snapshot-save \
        -gpu swiftshader_indirect >"$work/emulator.log" 2>&1 &
    started=1
    trap 'adb -s "$SERIAL" emu kill >/dev/null 2>&1 || true' EXIT
fi
timeout 300 adb -s "$SERIAL" wait-for-device || { echo "The emulator didn't start, see $work/emulator.log" >&2; exit 1; }
until [ "$(adb -s "$SERIAL" shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
[ -n "$started" ] && sleep 20

JAVA_HOME="$(just --evaluate JAVA_HOME)" ./gradlew --quiet :app:assembleDebug
"$here/wallpapers.sh" "$work/wallpapers"
"$here/capture.sh" "$work"
python3 "$here/frame.py" "$work" "$work/out"

cp "$work/out/feature-graphic.png" "$store/feature-graphic.png"
rm -rf "$store/screenshots"
cp -r "$work/out/screenshots" "$store/screenshots"
nix shell nixpkgs#imagemagick -c magick montage "$store"/screenshots/*.png -tile x1 -geometry 360x640+12+12 \
    "$work/sheet.jpg"
echo "Review $work/sheet.jpg and $store/feature-graphic.png"
