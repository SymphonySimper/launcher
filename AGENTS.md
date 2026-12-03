# AGENTS.md

## Design

Before changing anything visible, read [DESIGN.md](DESIGN.md): colors, sizes, shapes, components and
motion the launcher already uses. Follow it, and add to it when you settle a new pattern.

## Performance

Speed, memory and battery come first, with no trade-offs on any of them. Every change keeps the
launcher fast, lean and idle when nothing is happening:

- **Nothing runs off screen.** Listeners, receivers and timers are tied to the lifecycle
  (`LifecycleStartEffect`), not just to composition, so they stop while another app is open. No
  polling; react to system events.
- **Animate in the draw phase.** Values that change every frame are read only inside `graphicsLayer`
  or draw lambdas, never during composition.
- **Bitmaps are GPU-only** (`Bitmap.Config.HARDWARE`) unless their pixels must be read, and decoded no
  larger than they're shown.
- **Prove it on the dev build** (`just install`, optimized like release): compare `dumpsys meminfo`
  and `dumpsys gfxinfo` before and after anything that might cost memory or frames.
- **Keep the baseline profile current.** `baselineprofile/` records the code home, the drawer and
  search run, so it's compiled ahead of time; the result is committed in `app/src/release/generated`.
  After adding a screen or reworking a main path, extend `Journeys.kt` and regenerate with
  `just profile`. It records the dev build on an API 36 emulator that Gradle starts, and saves the
  result for release. Below API 34, Macrobenchmark resets the app by reinstalling it, which wipes its
  data. So never record on the phone. `just bench` (`LauncherBenchmarks`) measures the gain on the
  phone and restores the dev build's settings and permissions afterwards. Pick its wallpaper again
  after a bench.
- **Test on the dev build, not the phone's real launcher.** The dev build
  (`com.symphonysimper.launcher.dev`) is signed with the release key, while the Play copy is signed
  with Google's key, so a local release build can't install over a Play install.
- **Dev is always the default home app while you work.** Run `just dev-home` before any work that
  touches the phone. It sets the dev build as home if it isn't (installing it if missing), and
  `just install` runs it too. Leave dev as home when you're done.
- **Back up the phone's settings before** anything that reinstalls or resets the real launcher
  (`com.symphonysimper.launcher`), and restore them afterwards:
  `adb shell dumpsys activity com.symphonysimper.launcher/.MainActivity export-settings` prints the
  backup JSON (keep the part from `{` to `}`), and `... import-settings $(base64 -w0 backup.json)`
  restores it. The launcher must be on screen for both (`just backup` and `just restore` open it).
  An uninstall also drops notification access for badges; give it back with
  `adb shell cmd notification allow_listener com.symphonysimper.launcher/com.symphonysimper.launcher.BadgeService`.
- **Google account backup runs only while the phone charges**, after a setting changes. To test the
  Backup status row in settings without waiting, run `just cloud-backup`
  (`adb shell bmgr backupnow com.symphonysimper.launcher.dev`). Dev and Play each have their own
  backup, because they're different packages.

## Code

- **No comments that explain our own code.** Make names and types say it instead: an enum, not a
  nullable `Boolean`; `suspend` on IO, not "call off the main thread". Only comment on behavior of
  Android or a library that the code can't show.
- **Write comments in short, plain sentences**: one fact per sentence, about 20 words at most. Split
  a long sentence instead of chaining clauses with commas, semicolons or colons.
- **No dead code.** Remove unused parameters, defaults every caller overrides, and branches that can't
  run, rather than keeping them for later.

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
