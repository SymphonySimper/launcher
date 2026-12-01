# Contributing

Read [AGENTS.md](AGENTS.md) for the performance rules and commit style, and [DESIGN.md](DESIGN.md)
before changing anything visible.

## Building

The [justfile](justfile) has the common tasks; run `just` to list them. `just install` puts the
dev build on a connected phone. It's optimized like a release, but has its own package
(`com.symphonysimper.launcher.dev`, shown as "Launcher dev"), so it installs next to the Play or
GitHub copy without touching it. `just profile` and `just bench` run on the dev build too.
`just install-release` installs the release build itself, which only installs over a GitHub
release. `just backup` / `just restore` save and bring back the launcher's settings over adb. It uses Android Studio's bundled JDK when `JAVA_HOME` isn't set.

## Releasing

To publish a release, fast-forward the `release` branch to main as it is on GitHub:

```sh
just release   # or: git push origin origin/main:release
```

The Release workflow then builds a signed APK and an app bundle (`.aab`, for Google Play) and
publishes both as a GitHub release. It creates the `v<version>` tag on that commit itself, so don't
tag by hand. The version is `<commit date in UTC>.<commit count>` (like `2026.11.28.100`), and the
count makes every release install over the one before it. The count needs the full history, so the
build fails on a shallow clone (`git fetch --unshallow` fixes it). Signing uses the secrets listed
at the top of [release.yml](.github/workflows/release.yml).

The Build workflow only runs when started by hand (Actions → Build → Run workflow, or
`gh workflow run build.yml`). It builds a release APK signed with the debug key, since it has no
secrets, and keeps it as a workflow artifact for 7 days. It doesn't publish anything.
