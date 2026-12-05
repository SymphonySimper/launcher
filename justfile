package := "com.symphonysimper.launcher"
home := package + "/.MainActivity"
dev_package := package + ".dev"
dev_home := dev_package + "/" + package + ".MainActivity"

studio_jbr := `for d in "$(grep -o '/nix/store/[a-z0-9]*-android-studio-unwrapped[^/" ]*' "$(readlink -f "$(command -v android-studio)" 2>/dev/null)" 2>/dev/null | head -1)/jbr" /opt/android-studio/jbr "$HOME/android-studio/jbr" "/Applications/Android Studio.app/Contents/jbr/Contents/Home"; do [ -x "$d/bin/java" ] && echo "$d" && break; done; true`
export JAVA_HOME := env("JAVA_HOME", studio_jbr)

keep_installed := "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
emulator_libs := "nixpkgs#xorg.libX11 nixpkgs#xorg.libxcb nixpkgs#xorg.libXext nixpkgs#xorg.libXfixes nixpkgs#xorg.libXrender nixpkgs#xorg.libXdamage nixpkgs#xorg.libXcomposite nixpkgs#xorg.libXcursor nixpkgs#xorg.libXi nixpkgs#xorg.libXrandr nixpkgs#xorg.libXtst nixpkgs#xorg.libICE nixpkgs#xorg.libSM nixpkgs#xorg.libXau nixpkgs#xorg.libXdmcp nixpkgs#libglvnd nixpkgs#libpulseaudio nixpkgs#nss nixpkgs#nspr nixpkgs#zlib nixpkgs#expat nixpkgs#alsa-lib nixpkgs#dbus nixpkgs#freetype nixpkgs#libxkbcommon nixpkgs#systemd nixpkgs#libbsd nixpkgs#libpng"

[private]
default:
    @just --list --unsorted

# Build the optimised release APK
build:
    ./gradlew :app:assembleRelease

# Run the unit tests
test:
    ./gradlew :app:testDebugUnitTest

# Run lint, the lint rules' tests and the unit tests, as the pre-push hook does
check:
    ./gradlew --quiet :lint:test :app:lintDebug :app:testDebugUnitTest

# Install the dev build next to the Play or GitHub copy (judge speed and smoothness on this one)
install: && dev-home
    ./gradlew :app:installDev

# Make the dev build the phone's default home app, installing it first if it's missing
dev-home:
    #!/usr/bin/env bash
    set -euo pipefail
    current="$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1 | tr -d '\r')"
    if [ "$current" = "{{dev_home}}" ]; then echo "Dev is the default home app"; exit 0; fi
    adb shell pm path {{dev_package}} >/dev/null 2>&1 || ./gradlew :app:installDev
    adb shell cmd package set-home-activity {{dev_home}}
    adb shell input keyevent KEYCODE_HOME
    echo "Dev is now the default home app (was $current)"

# Install the release build; it only installs over a GitHub release, not over the Play copy
install-release:
    ./gradlew :app:installRelease

# Install the debug build
debug:
    ./gradlew :app:installDebug

# Publish a GitHub release of main as it is on GitHub
[confirm("Publish a release of origin/main?")]
release:
    git fetch -q origin main
    git push origin origin/main:refs/heads/release
    @echo "The Release workflow is building it: gh run list --workflow release.yml"

# Save the launcher's settings and themes from the phone to a zip (add dev as the second argument for the dev build)
backup file="launcher-backup.zip" app="":
    #!/usr/bin/env bash
    set -euo pipefail
    app="{{app}}"
    pkg="{{package}}${app:+.$app}"
    folder="/sdcard/Android/data/$pkg/files"
    adb shell am start -n "$pkg/{{package}}.MainActivity" >/dev/null
    sleep 1
    adb shell dumpsys activity "$pkg/{{package}}.MainActivity" backup
    adb pull "$folder/backup.zip" "{{file}}"
    adb shell rm "$folder/backup.zip"

# Put the launcher's settings and themes back on the phone from a zip (add dev as the second argument for the dev build)
restore file="launcher-backup.zip" app="":
    #!/usr/bin/env bash
    set -euo pipefail
    app="{{app}}"
    pkg="{{package}}${app:+.$app}"
    folder="/sdcard/Android/data/$pkg/files"
    adb shell am start -n "$pkg/{{package}}.MainActivity" >/dev/null
    sleep 1
    adb shell mkdir -p "$folder"
    adb push "{{file}}" "$folder/backup.zip"
    adb shell dumpsys activity "$pkg/{{package}}.MainActivity" restore
    adb shell rm "$folder/backup.zip"

# Show the dev build's memory and frame stats
stats:
    adb shell dumpsys meminfo {{dev_package}} | sed -n '/App Summary/,/TOTAL SWAP/p'
    adb shell dumpsys gfxinfo {{dev_package}} | sed -n '/Total frames/,/Number Frame deadline missed/p'

# Follow the dev build's log
log:
    adb logcat --pid="$(adb shell pidof {{dev_package}})"

# Regenerate the baseline profile on an emulator Gradle starts, and save it for release
profile:
    #!/usr/bin/env bash
    set -euo pipefail
    # The emulator's prebuilt binaries look for these libraries in FHS paths, which NixOS doesn't have.
    if [ -e /etc/NIXOS ]; then
        export LD_LIBRARY_PATH="$(nix build --no-link --print-out-paths {{emulator_libs}} | sed 's|$|/lib|' | paste -sd:)"
    fi
    ./gradlew :app:generateDevBaselineProfile
    mv app/src/dev/generated/baselineProfiles/*.txt app/src/release/generated/baselineProfiles/
    rm -r app/src/dev/generated

# Run the startup and scrolling benchmarks on the phone's dev build, keeping its settings, themes and permissions
bench: dev-home
    #!/usr/bin/env bash
    set -euo pipefail
    saved="$(mktemp --suffix .zip)"
    just backup "$saved" dev
    granted="$(adb shell dumpsys package {{dev_package}} | sed -n '/runtime permissions:/,$p' | grep -o '[A-Za-z_.]*: granted=true' | cut -d: -f1 | sort -u)"
    # Below API 34, Macrobenchmark resets the app by reinstalling it, which wipes its data.
    restore() {
        just dev-home
        just restore "$saved" dev
        adb shell cmd notification allow_listener {{dev_package}}/{{package}}.BadgeService
        for permission in $granted; do adb shell pm grant {{dev_package}} "$permission"; done
    }
    trap restore EXIT
    ./gradlew :baselineprofile:connectedBenchmarkDevAndroidTest {{keep_installed}} \
        -Pandroid.testInstrumentationRunnerArguments.class={{package}}.baselineprofile.LauncherBenchmarks
