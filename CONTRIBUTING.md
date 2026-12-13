# Contributing

Read [AGENTS.md](AGENTS.md) for the performance rules and commit style, and [DESIGN.md](DESIGN.md)
before changing anything visible.

## Building

The [justfile](justfile) has the common tasks; run `just` to list them. `just install` puts the
dev build on a connected phone. It's optimized like a release, but has its own package
(`com.symphonysimper.launcher.dev`, shown as "Launcher dev"), so it installs next to the Play or
GitHub copy without touching it. `just bench` runs on the dev build too. `just test` runs the unit
tests, and `just check` runs shellcheck and lint too, as the pre-push hook does. Any other Gradle
task runs with `just gradle <task>`.

With [Nix](https://nixos.org), `just` gets every tool except the Android SDK from
[flake.nix](flake.nix). Without it, have a JDK in `JAVA_HOME`, and `adb` and `shellcheck` on your
`PATH`. The SDK comes from Android Studio or `ANDROID_HOME`. `just store-images` always needs Nix.

## Releasing

To publish a release, fast-forward the `release` branch to main as it is on GitHub:

```sh
just release
```

It stops if main's version code is already out on another commit, which happens after history is
rewritten. One more commit on main fixes it.

The Release workflow then builds a signed APK and an app bundle (`.aab`, for Google Play) and
publishes both as a GitHub release. It creates the `v<version>` tag on that commit itself, so don't
tag by hand. The version is `<commit date in UTC>.<commit count>` (like `2026.11.28.100`), and the
count makes every release install over the one before it. The count needs the full history, so the
build fails on a shallow clone (`git fetch --unshallow` fixes it). Signing uses the secrets listed
at the top of [release.yml](.github/workflows/release.yml).

The workflow then runs [scripts/release-play](scripts/release-play), which uploads the app bundle to
Play's closed test (the `alpha` track) and rolls it out to testers. Its release notes list the `app:` and `ui:` commits since the newest build on Play, so
write those subjects for testers. Play signs in through Workload Identity Federation, so no Google
key lives in the repository. Google only trusts release.yml running from the `release` branch, and
its service account can't release to production. Production stays a manual promotion in Play
Console.

If the Play upload fails, run the workflow again. It skips the build when the GitHub release exists,
and the upload when Play already has the version.

The Build workflow only runs when started by hand (Actions → Build → Run workflow, or
`gh workflow run build.yml`). It builds a release APK signed with the debug key, since it has no
secrets, and keeps it as a workflow artifact for 7 days. It doesn't publish anything.
