set shell := ["scripts/env"]
set positional-arguments

dev := "com.symphonysimper.launcher.dev"
export ANDROID_SERIAL := env("ANDROID_SERIAL", "emulator-5592")

[private]
default:
    @just --list --unsorted

# Run every check the pre-push hook runs: shellcheck, lint, the lint rules' tests and the unit tests
check:
    shellcheck $(grep -lE '^#!.*sh$' scripts/* .githooks/*)
    ./gradlew --quiet :lint:test :app:lintDebug :app:testDebugUnitTest

# Run the unit tests
test:
    ./gradlew :app:testDebugUnitTest

# Run any Gradle task
gradle *args:
    ./gradlew "$@"

# Start the emulator with 300 made-up apps and 3,000 made-up contacts that the adb recipes use
emulator:
    scripts/bench --emulator

# Install the dev build next to the Play or GitHub copy (judge speed and smoothness on this one)
install:
    scripts/keep-home ./gradlew :app:installDev

# Run a command with the dev build as the home app, then put the old home app back
dev-home +command:
    scripts/keep-home --dev "$@"

# Show the dev build's memory and frame stats
stats:
    adb shell dumpsys meminfo {{ dev }} | sed -n '/App Summary/,/TOTAL SWAP/p'
    adb shell dumpsys gfxinfo {{ dev }} | sed -n '/Total frames/,/Number Frame deadline missed/p'

# Follow the dev build's log
log:
    adb logcat --pid="$(adb shell pidof {{ dev }})"

# Regenerate the baseline profile on an emulator Gradle starts
profile:
    ./gradlew :app:generateReleaseBaselineProfile -Pandroid.testInstrumentationRunnerArguments.class=com.symphonysimper.launcher.baselineprofile.BaselineProfileGenerator

# Measure speed and memory on an emulator with 300 made-up apps, 3,000 made-up contacts and 20 pinned shortcuts, next to the last run
bench *tests:
    scripts/bench "$@"

# Remake the Play listing's images from the current app
store-images:
    nix develop --no-warn-dirty .#store --command scripts/store-images

# Publish a GitHub release of main as it is on GitHub
[confirm("Publish a release of origin/main?")]
release:
    git fetch -q --tags origin main
    scripts/release-version origin/main
    gh workflow run release.yml --ref main
