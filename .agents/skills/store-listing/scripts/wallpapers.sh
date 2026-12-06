#!/usr/bin/env bash
# Renders every theme's light and dark wallpaper to <out>/<scene>-<mode>.jpg at the emulator's 1080x2400.
set -euo pipefail
out="${1:?usage: wallpapers.sh <out dir>}"
here="$(cd "$(dirname "$0")" && pwd)"
page="$(cd "$here/../../../../.github/store/wallpapers" && pwd)/wallpaper.html"
shell="$("$here/shell.sh")"
mkdir -p "$out"
for scene in dunes tide bloom moss; do
    for mode in light dark; do
        "$shell" --no-sandbox --hide-scrollbars --window-size=1080,2400 \
            --screenshot="$out/$scene-$mode.png" "file://$page?scene=$scene&mode=$mode" >/dev/null 2>&1
        nix shell nixpkgs#imagemagick -c magick "$out/$scene-$mode.png" -quality 92 "$out/$scene-$mode.jpg"
        rm "$out/$scene-$mode.png"
    done
done
