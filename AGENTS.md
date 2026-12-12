# AGENTS.md

## Design

Before changing anything visible, read [DESIGN.md](DESIGN.md): colors, sizes, shapes, components and
motion the launcher already uses. Follow it, and update it when you settle a new pattern,
replacing the old rule.

Never edit or cover the wallpaper to make the clock or bar icons readable. Accept the pictures that
don't read well (DESIGN.md, Color).

## Checks

`just check` runs lint and the tests. A pre-push hook runs it, and a commit-msg hook checks the
commit format. Gradle turns both hooks on. The lint rules in `lint/` enforce parts of this file and
DESIGN.md. Each rule names its check. The checks catch common cases only. The written rule still
applies where they're silent. Suppress one with `@SuppressLint("<id>")` only where the
rule doesn't hold, like a bitmap whose pixels are read.

## Performance

Speed, memory and battery come first, with no trade-offs on any of them. Every change keeps the
launcher fast, lean and idle when nothing is happening:

- **Nothing runs off screen.** Listeners, receivers and timers are tied to the lifecycle
  (`LifecycleStartEffect`), not just to composition, so they stop while another app is open. No
  polling; react to system events. (`ListenerInEffect`, `Polling`)
- **Animate in the draw phase.** Values that change every frame are read only inside `graphicsLayer`
  or draw lambdas, never during composition.
- **Bitmaps are GPU-only** (`Bitmap.Config.HARDWARE`) unless their pixels must be read, and decoded no
  larger than they're shown. (`SoftwareBitmap`)
- **Prove it on the dev build** (`just install`, optimized like release): compare `dumpsys meminfo`
  and `dumpsys gfxinfo` before and after anything that might cost memory or frames.
- **Keep the baseline profile current.** `baselineprofile/` records the code home, the drawer and
  search run, so it's compiled ahead of time; the result is committed in `app/src/release/generated`.
  After adding a screen or reworking a main path, extend `Journeys.kt` and regenerate with
  `just profile`. It records the dev build on an API 36 emulator that Gradle starts, and saves the
  result for release. Below API 34, Macrobenchmark resets the app by reinstalling it, which wipes its
  data. So never record on the phone. `just bench` (`LauncherBenchmarks`) measures the gain on the
  phone and restores the dev build's settings and permissions afterwards.
- **Test on the dev build, not the phone's real launcher.** The dev build
  (`com.symphonysimper.launcher.dev`) is signed with the release key, while the Play copy is signed
  with Google's key, so a local release build can't install over a Play install.
- **Dev is always the default home app while you work.** Run `just dev-home` before any work that
  touches the phone. It sets the dev build as home if it isn't (installing it if missing), and
  `just install` runs it too. Leave dev as home when you're done.
- **Back up the dev build's settings before** anything that reinstalls or resets it, and restore them
  afterwards: `just backup` saves them to `launcher-backup.json`, and `just restore` puts them back.
  Only the dev build can do this over adb (`BuildConfig.ADB_BACKUP`). Before anything that reinstalls
  or resets the real launcher (`com.symphonysimper.launcher`), save a file on the phone from its
  Backup & reset page, and restore it there.
  An uninstall also drops notification access for badges; give it back with
  `adb shell cmd notification allow_listener com.symphonysimper.launcher/com.symphonysimper.launcher.BadgeService`.

## Code

- **No comments that explain our own code.** Make names and types say it instead: an enum, not a
  nullable `Boolean` (`NullableBoolean`); `suspend` on IO, not "call off the main thread". Only comment on behavior of
  Android or a library that the code can't show.
- **Write comments in short, plain sentences**: one fact per sentence, about 20 words at most. Split
  a long sentence instead of chaining clauses with commas, semicolons or colons.
- **No compatibility code until the app is published.** It's in closed testing, so old backups, stored
  settings and data formats can break. Don't write migrations. This ends with the first production
  release on Play. From then on, updates must keep people's settings and old backups working. Delete
  this rule then, along with the same one in DESIGN.md, Backup.
- **No dead code.** Remove unused parameters, defaults every caller overrides, and branches that can't
  run, rather than keeping them for later. (`UnusedParameter`)

## Privacy

[PRIVACY.md](PRIVACY.md) is the policy Google Play links to, so it must match the app. Update it in
the same commit as any change to what the launcher reads, keeps, shares or opens elsewhere. That
covers permissions, new stored data, what backups include and what leaves the phone through other
apps. `PrivacyPolicyTest` fails when a permission in the manifest isn't named in it. Bump its date
when you change it.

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

## Commit messages

Use the format `<scope>: <message>`.

- `<scope>` is the area of the codebase the change touches, in lowercase (e.g. `app`, `ui`, `theme`, `build`, `deps`, `docs`, `repo`).
- Use `repo` (not `project`) for repository-wide changes such as scaffolding, `.gitignore`, IDE or CI config; "project" is ambiguous with the Gradle project.
- `<message>` is a short, imperative summary in lowercase (e.g. "add app drawer", not "Added app drawer.").
- Keep the subject line under ~72 characters with no trailing period. Add a body after a blank line if the change needs explanation.

Examples:

```
ui: add app drawer grid
build: bump compose bom to latest
docs: add commit convention to agents.md
```
