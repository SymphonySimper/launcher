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
- A composable parameter whose default builds an object (`= FocusRequester()`), which makes a new one
  on every recomposition. Wrap it in `remember`.
- The same service call, query or prefs read in several places.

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
- A catch-all `try` or `runCatching` where a check fits. Booleans an enum or derived state would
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
- Lint test stubs for APIs no rule checks any more, and rules in `lint/` with no test.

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

- The phone walk and step 5 need the phone unlocked. If `dumpsys window` shows
  `isKeyguardShowing=true`, ask the user to unlock it before starting the fixes.
- One concern per commit. After each, run `just gradle :app:assembleDev` and `just test`.
- If home, the drawer or search changed, run `just install` and walk them on the phone: open the
  drawer, search an app, a contact and a sum, press Enter, clear, long-press an icon, open settings.
  Reach settings by searching "launcher" in the drawer.
- If functions on those paths moved or were added, or libraries changed, run `just profile` last
  and commit `build: regenerate the baseline profile`. A stale profile costs janky frames.

## 5. Measure

Single runs are noise. PSS swung from 26 to 76 MB between identical runs. Compare back to back:

1. Build the before commit in a worktree (`git worktree add --detach`, copy `local.properties`).
   Set its `versionCode` to the commit count of `HEAD`, never higher. A higher one blocks later
   installs as a downgrade.
2. Script each run and start the script with `just dev-home`, which puts the old home app back
   afterwards: install, press home and wait 10 s for the profile installer,
   `cmd package compile -m speed-profile -f`, force-stop, home, reset `gfxinfo`, open and close
   the drawer 6 times, search and clear, then print `dumpsys meminfo` and `dumpsys gfxinfo`.
3. Alternate before and after for 3 rounds. Compare medians.
4. Run `just install` and remove the worktree. A regression blocks the push until it's explained.

## 6. Push and report

Push to `origin main`. Report the fixes by kind with hashes, the before and after numbers, the Ask
list, and anything not tried on the phone. If the pass found a kind of problem this file doesn't
name, add it. Cut checks that never find anything.
