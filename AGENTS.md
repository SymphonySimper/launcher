# AGENTS.md

## Design

Before changing anything visible, read [DESIGN.md](DESIGN.md): colors, sizes, shapes, components and
motion the launcher already uses. Follow it, and update it when you settle a new pattern,
replacing the old rule.

**Change the shared thing, never add a second one.** When a shared value or component (the bottom
edge, a color role, a size, a row) can't do what a screen needs, change it in its one place so every
screen gets the change. Never build a parallel version for one screen, even a better one. Screens
that drift apart are the worst outcome here.

Never edit or cover the wallpaper to make the clock or bar icons readable. Accept the pictures that
don't read well (DESIGN.md, Color).

## Checks

`just check` runs shellcheck, lint and the tests. A pre-push hook runs it, and a commit-msg hook
checks the commit's format, scope and release note. Gradle turns both hooks on. The lint rules in
`lint/` enforce parts of this file and DESIGN.md. Each rule names its check. The checks catch common
cases only. The written rule still applies where they're silent. Suppress one with
`@SuppressLint("<id>")` only where the rule doesn't hold, like a bitmap whose pixels are read.

## Performance

Speed, memory and battery come first, with no trade-offs on any of them. Every change keeps the
launcher fast, lean and idle when nothing is happening:

- **Build for the heaviest phones.** Assume 3,000 contacts and 300 apps, not the test phone's few.
  Nothing waits for a whole list when its first part is enough.
- **Measure on the heavy emulator.** `just bench` runs `LauncherBenchmarks` on an emulator with 300
  made-up apps, 3,000 made-up contacts and 20 made-up pinned shortcuts. Never judge speed on the user's phone or an empty emulator.
  Both have too little on them to show slow code. Run it before and after any change to loading,
  search, the drawer or the menus. It prints each number next to the last trusted run's. `just bench <test>`
  runs one test.
- **Bench on an idle computer that's plugged in.** Otherwise the same code can look three times slower.
  `just bench` then prints "DON'T TRUST THESE NUMBERS" and saves nothing. Never report such a run as a
  result. Ask the user to plug in and leave the computer alone, then run it again.
- **Know which numbers to trust.** `timeToFullDisplay`, `contactsReady`, `iconsReady` and
  `longestRecompose` stayed within about 20% on the same code. Frame times swing much more, because
  the emulator draws without a graphics chip. Run twice before believing one. The times aren't a
  phone's, so only compare them with each other. Watch `memoryRssAnonMax` for the peak.
  `dumpsys meminfo` can miss it.
- **Nothing runs off screen.** Listeners, receivers and timers are tied to the lifecycle
  (`LifecycleStartEffect`), not just to composition, so they stop while another app is open. No
  polling; react to system events. (`ListenerInEffect`, `Polling`)
- **Animate in the draw phase.** Values that change every frame are read only inside `graphicsLayer`
  or draw lambdas, never during composition.
- **Bitmaps are GPU-only** (`Bitmap.Config.HARDWARE`) unless their pixels must be read, and decoded no
  larger than they're shown. (`SoftwareBitmap`)
- **Icons render on several threads.** `AppRepository.load` draws each app's icon on a pool that it
  closes when done, because threads keep native drawing caches until they exit. Code in that per-app
  block must be thread-safe: `mutate()` drawables before drawing them, and share nothing mutable
  except concurrent maps. `System.gc()` after each batch keeps 300 full-size icons from piling up in
  memory.
- **Check smoothness on the heavy emulator too**, after `just bench`. The dev build (`just install`)
  is optimized like release. Compare its `just stats` before and after anything that might cost
  memory or frames, alternating the old and new build for three rounds.
- **Keep the baseline profile current.** `baselineprofile/` records the code home, the drawer,
  search and pinning a shortcut run, so it's compiled ahead of time; the result is committed in `app/src/release/generated`.
  After adding a screen or reworking a main path, extend `Journeys.kt` and regenerate with
  `just profile`. It records the release build on an API 36 emulator that Gradle starts. Below API 34,
  Macrobenchmark resets the app by reinstalling it, which wipes its data. So never record on the
  phone.
- **Try things on the heavy emulator, not the user's phone.** `just emulator` starts it from the
  filled snapshot, and every adb recipe targets it (`ANDROID_SERIAL` defaults to `emulator-5592`).
  Use the phone only when the user asks for it. Then set `ANDROID_SERIAL` to it and follow the next
  three rules.
- **Test on the dev build, not the phone's real launcher.** The dev build
  (`com.symphonysimper.launcher.dev`) is signed with the release key, while the Play copy is signed
  with Google's key, so a local release build can't install over a Play install.
- **Never change the phone's home app by hand.** `just install` leaves it as it was.
  Open the dev build with `adb shell am start -n com.symphonysimper.launcher.dev/com.symphonysimper.launcher.MainActivity`.
  Only a test of the home press or gesture needs dev as home. Run it as one command through
  `just dev-home <command>`, which puts the old home app back when the command ends.
- **Never reinstall or reset the real launcher** (`com.symphonysimper.launcher`). Only the user can
  save its settings, with Back up settings, and permissions aren't in that file.
- An uninstall drops notification access for badges. Give it back with
  `adb shell cmd notification allow_listener <package>/com.symphonysimper.launcher.BadgeService`.

## Tools

- **`flake.nix` declares every tool** the scripts and recipes use, and `flake.lock` pins them.
  `just` enters that shell itself, so start everything with `just`. Never call `nix run nixpkgs#…` or
  search for a program in a script. Add it to the flake. `nix flake update` moves the versions.
- **The Android SDK stays in `~/Android/Sdk`.** Android Studio writes that path to `local.properties`,
  which Gradle prefers over `ANDROID_HOME`.
- **The `justfile` only runs things.** A recipe is a command or two. Anything with a condition, a loop
  or a cleanup goes in `scripts/`, where shellcheck reads it. Run any Gradle task with
  `just gradle <task>`.
- **Put device work in an instrumented test, not a shell script.** A test waits for the screen instead
  of sleeping, and Gradle starts a clean emulator for it. `just bench` starts its own instead. Gradle's
  have two cores and start empty every time.

## Code

- **No comments that explain our own code.** Make names and types say it instead: an enum, not a
  nullable `Boolean` (`NullableBoolean`); `suspend` on IO, not "call off the main thread". Only comment on behavior of
  Android or a library that the code can't show.
- **Write comments in short, plain sentences**: one fact per sentence, about 20 words at most. Split
  a long sentence instead of chaining clauses with commas, semicolons or colons.
- **Updates keep people's settings.** Phones keep what older versions stored. Never rename a stored
  key or change its type or format, including the app keys in the dock and hidden lists. Backup files
  use the same keys. `PrefsTest` pins both. When a change needs a new form, read the old one too, or
  add a migration.
- **No dead code.** Remove unused parameters, defaults every caller overrides, and branches that can't
  run, rather than keeping them for later. (`UnusedParameter`)

## Privacy

[PRIVACY.md](PRIVACY.md) is the policy Google Play links to, so it must match the app. Update it in
the same commit as any change to what the launcher reads, keeps, shares or opens elsewhere. That
covers permissions, new stored data and what leaves the phone through other apps. `PrivacyPolicyTest`
fails when a permission in the manifest isn't named in it. Bump its date when you change it.

## Known OEM issues

These come from the phone's own system, not our code. Don't spend time measuring or fixing them
unless the user asks. Only re-check one if a report doesn't match what's described here.

- **Slow home press on OnePlus (ColorOS/OxygenOS 16).** Pressing home takes about 950 ms with any
  third-party launcher. The stock launcher takes 510–555 ms. ColorOS sends the home press through
  its own recents animation (`AbsSwipeUpHandler` in `com.android.launcher`). That window covers our
  home until `RecentsController.finish`. Our home has already drawn by 135–190 ms. Lawnchair takes
  the same 941–973 ms on the same phone. Animation scales don't change it. Measured 2026-12-02 on a
  CPH2613. To confirm a report, compare `ACTION_UP, keyCode=KEYCODE_HOME` with
  `RecentsController.finish` in logcat.
- **Stuck recents screen after a dark/light switch on OnePlus.** The next home press can leave the
  OEM recents screen up: a zoomed wallpaper with no dock or clock. A second press reaches home. The
  same OEM path causes it.

## History

Never make merge commits. Keep history linear. When a branch has diverged, rebase onto it instead of
merging. Ask before rewriting a branch that's already pushed.

## Commit messages

Use the format `<scope>: <message>`.

- `<message>` is a short, imperative summary in lowercase (e.g. "add app drawer", not "Added app drawer.").
- Keep the subject line at 72 characters or fewer with no trailing period. Add a body after a blank line if the change needs explanation.

### Scopes

Use only these. The commit-msg hook reads this list and refuses anything else. Never make one up or
add one to get a commit through. Pick the closest, and ask the user if none fits.

- `app`: what runs behind the screens, like loading apps, icons, contacts and badges
- `ui`: home, the drawer, menus and shared components
- `search`: matching, ranking and showing results
- `settings`: the settings and welcome screens
- `theme`: colors, sizes, type and motion
- `build`: Gradle, versions and the baseline profile
- `bench`: the benchmarks and their emulator
- `lint`: our own lint rules
- `deps`: dependency updates
- `store`: the Play listing and its screenshots
- `docs`: AGENTS.md, DESIGN.md, README.md and PRIVACY.md
- `repo`: everything else around the code, like workflows, hooks, scripts, skills and the Nix flake

When two fit, use the one the change is for. A new screenshot script is `store`, not `repo`.

### Release notes

Play shows people the `Release-note` lines of every commit in a release as its "What's new", and
nothing else. The hook requires one on `app`, `ui`, `search`, `settings` and `theme`. Other scopes
can add one.

- Write what someone using the launcher notices, as one short sentence in plain words.
- Write `Release-note: none` when they wouldn't notice, like a cleanup.
- Put it in the last paragraph, with any `Co-Authored-By`. Git doesn't find it anywhere else.

Example:

```
app: show the list before every icon is drawn

Release-note: Apps show up sooner after a restart
```
