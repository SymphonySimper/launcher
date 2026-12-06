#!/usr/bin/env bash
# Prints the path of a headless Chromium.
# The desktop Chromium on NixOS hangs in headless mode, because its policies force-install extensions.
set -euo pipefail
browsers="$(nix build --no-link --print-out-paths nixpkgs#playwright-driver.browsers)"
ls "$browsers"/chromium_headless_shell-*/chrome-headless-shell-linux64/chrome-headless-shell | head -1
