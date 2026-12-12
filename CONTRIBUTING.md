# Contributing

Read [AGENTS.md](AGENTS.md) for the performance rules and commit style, and [DESIGN.md](DESIGN.md)
before changing anything visible.

## Building

The [justfile](justfile) has the common tasks; run `just` to list them. `just install` puts the
dev build on a connected phone. It's optimized like a release, but has its own package
(`com.symphonysimper.launcher.dev`, shown as "Launcher dev"), so it installs next to the Play or
GitHub copy without touching it. `just profile` and `just bench` run on the dev build too.
`just test` runs the unit tests, and `just check` runs lint too, as the pre-push hook does. `just install-release` installs the release build itself, which only installs over a GitHub
release. `just backup` / `just restore` save and bring back the dev build's settings over adb. It uses Android Studio's bundled JDK when `JAVA_HOME` isn't set.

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

The workflow then uploads the app bundle to Play's closed test (the `alpha` track) and rolls it out
to testers. Its release notes list the `app:` and `ui:` commits since the newest build on Play, so
write those subjects for testers. Play signs in through Workload Identity Federation, so no Google
key lives in the repository. Google only trusts release.yml running from the `release` branch, and
its service account can't release to production. Production stays a manual promotion in Play
Console.

The Build workflow only runs when started by hand (Actions → Build → Run workflow, or
`gh workflow run build.yml`). It builds a release APK signed with the debug key, since it has no
secrets, and keeps it as a workflow artifact for 7 days. It doesn't publish anything.
