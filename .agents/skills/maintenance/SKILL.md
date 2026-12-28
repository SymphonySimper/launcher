---
name: maintenance
description: Periodic cleanup and performance pass over the whole launcher codebase. Finds repeated code, workarounds, deprecated APIs, dead code, AGENTS.md and DESIGN.md breaks, outdated docs (PRIVACY.md, README.md) and performance waste, then fixes them in small measured commits. Use when asked for maintenance, a cleanup or tidy-up pass, a code health check, or to go over the codebase.
---

# Maintenance pass

Sweep the whole codebase, not the last diff. Hurried changes leave a workaround where an API or a
shared helper exists, a copied block, or a listener that outlives the screen. `AGENTS.md` and
`DESIGN.md` hold the rules. Read both first. This file only says how to sweep.

## 1. Baseline

- Start on a clean `main`, level with `origin/main`.
- `just test` and `just gradle :app:assembleDev` pass.
- Compiler warnings:
  `just gradle --warning-mode all --rerun-tasks :app:compileDevKotlin :baselineprofile:compileNonMinifiedDevKotlin 2>&1 | grep -A3 "Problem found"`
- Lint: `just gradle :app:lintDebug`, then read `app/build/reports/lint-results-debug.txt`.
- Every warning is a finding, deprecations included. An extension shadowed by a member means calls
  run the member, so the code silently does something else.
- Read `git log --oneline -40`. The files touched most often hide the most hurried fixes.
- Note the current commit. It is the "before" build for step 5.

## 2. Read everything

Read every file in `app/src` (tests too, but not `release/generated`), `baselineprofile/` and `lint/`,
and the Gradle files, `flake.nix`, `justfile` and `scripts/`, in full. Note each finding as `file:line`, the problem and the proper fix.

**Performance**
- Listeners, receivers or coroutines in `DisposableEffect` or `LaunchedEffect` that should stop off
  screen (`LifecycleStartEffect`).
- Per-frame values (`Animatable`, `animate*AsState`, drag and scroll offsets) read in composition
  instead of in `graphicsLayer`, draw or layout lambdas. Allocation inside draw lambdas, and a
  fresh `Paint` per bitmap in icon rendering where one fixed paint does.
- Insets read in composition (`WindowInsets.ime.getBottom`, `asPaddingValues().calculate…`). The IME
  moves them every frame. Wrap a yes/no in `derivedStateOf`, and pass sizes on as `WindowInsets`
  (`add`, `windowInsetsPadding`, `windowInsetsBottomHeight`) so layout reads them.
- IO, decoding or package queries on the main thread. Activity result callbacks and click handlers
  are easy to miss.
- Content built while hidden, like menu or sheet items composed while closed. Pass them as a lambda.
- State wider than its readers need, like a count map read only for membership.
- `pointerInput` blocks that use a remembered object missing from their keys. After the first touch the
  block keeps the old object.
- A composable parameter whose default builds an object (`= FocusRequester()`), which makes a new one
  on every recomposition. Wrap it in `remember`.
- The same service call, query or prefs read in several places, or on every load for a result only a
  rare path uses.

**Repetition**
- Near-identical modifier chains, rows, intents, or color and inset math. Extract one helper beside
  the shared code (`ui/Common.kt`, `settings/Rows.kt`, `Actions.kt`, `Prefs.kt`). Name new shared
  components in `DESIGN.md`.
- Literal dp or colors that a `Sizes` token or a color role covers.
- Previews (`SizeGroup`) copying a screen's sizes, and one shape drawn twice, once as a Compose
  `Shape` and once as an `android.graphics.Path`.
- The same acquire, use and release block, like render a bitmap then `recycle()` in `finally`.
- Merge only copies that mean the same thing.

**Workarounds**
- A hand-rolled version of something Compose, AndroidX or the platform provides.
- A catch-all `try` or `runCatching` where a check fits. Around a suspend call it also catches the
  cancellation, so leaving a page looks like a failure. Booleans an enum or derived state would
  express. Wrapper types whose fields always hold the same value. `!!` and `@Suppress`.
- Deprecated APIs. Read the replacement's signature from its jar in the Gradle cache with `javap`,
  not from memory.
- Before changing an odd line, check `git log -S`. Many are device quirks (Motorola, ColorOS, Samsung).

**Dead code**
- Unused functions, parameters, resources, strings and dependencies. Defaults every caller overrides, and
  parameters every caller passes the same value.
  Branches that can't run.
- Unused imports. The compiler doesn't flag them. `getValue` and `setValue` serve `by` delegates.
- Comments that explain our own code.
- Lint test stubs for APIs no rule checks any more, and rules in `lint/` with no test. A rule can stop
  working while its test still passes: one of our own names changed, or the stub lacks the compiled
  name of the real API (`ModalBottomSheet-dYc4hso`). Try every rule on a file in `app/` that breaks
  it, in the "before" worktree.

**Docs that no longer match the app**
- `PRIVACY.md`: compare it with the manifest, `Prefs.kt`, and what the code reads, stores or hands to
  other apps. `PrivacyPolicyTest` only checks that permissions are named. Bump the date with any fix.
  If the app does more than the policy says, ask which of the two is wrong.
- `DESIGN.md`: components, sizes, colors and motion that moved or changed.
- `README.md` and `.github/store/listing/`: features that were added, changed or removed, and the
  lowest Android version. Show new listing text before changing it. `store-listing` uploads it.
- `AGENTS.md` and `CONTRIBUTING.md`: recipes, paths, tests and lint rules that no longer exist.

**Build**
- Dependency updates that lint reports go in one `deps:` commit. Fix new compiler errors or warnings
  they cause in a commit before it.
- Run `nix flake update`, then `just check`, in a `deps:` commit of its own.
- `justfile` recipes and `scripts/` that point at missing tasks or paths.
- `Journeys.kt` covers home, the drawer and search. Gesture with coordinates. A `UiObject2` held
  across a UI change goes stale.

## 3. Triage

- **Fix now**: low risk, and behavior stays the same or gets cheaper.
- **Ask**: anything the user would see or do differently, or a large restructure. Give a
  recommendation.
- **Leave**: deliberate. Drop findings without a concrete reason. Taste is not a finding.

## 4. Fix

- One concern per commit. After each, run `just gradle :app:assembleDev` and `just test`.
- If functions behind home, the drawer or search moved or were added, or libraries changed, run
  `just profile` last and commit `build: regenerate the baseline profile`. A stale profile costs
  janky frames.

## 5. Walk and measure on the heavy emulator

Use the emulator with 300 made-up apps and 3,000 made-up contacts, never the phone.

1. Start it in the background with `just emulator`, and wait for "emulator-5592 is ready". It fills
   itself first when it has to. Set `ANDROID_SERIAL=emulator-5592` for adb commands outside `just`,
   so a connected phone is never touched.
2. Build the before commit in a worktree (`git worktree add --detach`, copy `local.properties`).
   Set its `versionCode` to the commit count of `HEAD`, so the two APKs install over each other.
3. Install the after APK (`app/build/outputs/apk/dev/app-dev.apk`), grant `READ_CONTACTS` and
   `CALL_PHONE`, and make it home with `cmd package set-home-activity`. Open it, turn on "Contacts
   in search" on the welcome page, and press Done.
4. If home, the drawer or search changed, walk them with screenshots: open the drawer, long-press
   an icon, search an app, a contact and a sum, press Enter, clear, then hold
   home and open Launcher settings. When something looks wrong, repeat it on the before APK before calling it a
   regression.
5. Script each run: install, press home and wait 10 s for the profile installer,
   `cmd package compile -m speed-profile -f`, force-stop, home, reset `gfxinfo`, open and close
   the drawer 6 times, search and clear, then print `dumpsys meminfo` and `dumpsys gfxinfo`.
6. Alternate before and after for 3 rounds, or 5 when a number moves. Compare medians row by row.
7. Stop the emulator (`adb emu kill`) and remove the worktree. A regression blocks the push until
   it's explained.

Emulator quirks:
- Single runs are noise. PSS swings by several MB between identical runs.
- The first swipe after an install often misses while 300 icons load. Wait and swipe again.
- It draws without a graphics chip, so frame times only mean something next to each other.
- RSS in the Code row counts shared pages. A bigger baseline profile raises it while PSS stays
  flat, so judge memory by PSS.
- Screenshots are 1080×2400. Take tap coordinates from `uiautomator dump`, not from a scaled
  picture.

## 6. Push and report

Push to `origin main`. Report the fixes by kind with hashes, the before and after numbers, the Ask
list, and anything not tried on the emulator. If the pass found a kind of problem this file doesn't
name, add it. Cut checks that never find anything.
