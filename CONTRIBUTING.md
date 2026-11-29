# Contributing

Check the [roadmap](docs/PLAN.md) and agree on scope in an issue before starting. Base each branch on current `main` and keep one small task per branch and PR. Write issues, PRs, and reports in English.

Name branches after the change using `type/short-topic`. Use `feat/`, `fix/`, `perf/`, `test/`, `ci/`, `docs/`, or `chore/`. Use descriptive change names in commits and docs.

Use a Conventional Commit-style PR title such as `test: add UI and integration tests on five Android versions`. Keep the description short and cover what changed, why, and how it was tested. Keep detailed validation results in the PR description.

Use small GPG-signed Conventional Commits, such as `feat(download): show video qualities`. Run the checks below and include the results in the PR. Test behavior and relevant failure cases. Discuss new dependencies with the maintainer and document their version, license, and measured size.

```sh
./gradlew ktlintCheck detekt lint testDebugUnitTest assembleDebug --warning-mode fail
```

The maintainer rebases and merges PRs and creates release tags. After the changes for a release are merged, prepare the release PR for the planned version. Keep private media links, credentials, and personal information out of Git, issues, and PRs.

## Android conventions

- Use Kotlin, Compose, Material 3, immutable screen state, ViewModels, Coroutines and Flow, and manual dependency injection. Organize code by feature under `app.myownware.perseid` and keep shared platform code in `core`. Put UI text in string resources and comment only where the reason for the code is unclear.
- Use one system sans-serif font, a 4/8 dp spacing scale, Material Symbols, touch targets of at least 48 dp, AA contrast, and support font scaling and reduced motion. Use purposeful 150–300 ms transitions. Use neutral surfaces with amber `#E8A13A` as the sole accent. Preserve the icon's `#121417` background and `#F2EFE8` foreground. Avoid gradients, glass effects, glows, decorative icons, and unnecessary cards.
- Keep data on device and exclude private app data from Android backup and transfer. Use the minimum permissions and restrict network requests to user-authorized previews, transfers, retries, and manual engine updates. Keep the app free of accounts, ads, analytics, telemetry, crash reporting, trackers, and Google Play Services.
- Support Android 10 and later. Use Room for downloads and the library, SharedPreferences for preferences, WorkManager for background jobs, youtubedl-android for yt-dlp, Android MediaMuxer for merging tracks, and Media3 for playback.
- Run one download at a time. Default to video up to 1080p. For audio, prefer the best m4a stream and otherwise save the best audio as-is. Save finished media in `Download/Perseid/`. Preserve interrupted partial downloads. If safe resume is impossible, explain why and wait for the user's decision. Delete abandoned partials on cancellation or when the user clears failed or cancelled downloads in Settings.
- Distribute signed arm64-v8a APKs under GPL-3.0 via GitHub Releases. Use x86_64 for emulators. Audit the exact bundled artifacts, retain notices, and provide corresponding sources.

## How to bump yt-dlp

1. Download the Unix `yt-dlp` asset, `SHA2-256SUMS` and its signature from the [official release](https://github.com/yt-dlp/yt-dlp/releases).
2. Check the signature with the [upstream signing key](https://github.com/yt-dlp/yt-dlp/blob/master/public.key). Match the asset's SHA-256 against the signed checksums.
3. Replace `app/src/main/assets/engine/yt-dlp` and update its version and SHA-256 together in `app/build.gradle.kts`. Refresh the engine notices, run the Android checks and verify a fresh install offline before testing a download.

The manual updater verifies the detached signature with Bouncy Castle OpenPGP 1.87 and a pinned yt-dlp key. Review any upstream signing-key change before updating the pin. [License notices](app/src/main/assets/licenses/bouncycastle.txt) · [Corresponding source](https://github.com/bcgit/bc-java/tree/r1rv87).

## Prepare a release

1. Bump bundled yt-dlp to the latest stable before every release.
2. Open a release PR titled `chore(release): vX.Y.Z`. Generate `CHANGELOG.md` from commits using the pinned git-cliff version.

   ```sh
   (
     set -e
     release_tools=$(mktemp -d)
     trap 'rm -rf -- "$release_tools"' EXIT
     bash .github/scripts/install-git-cliff.sh "$release_tools"
     "$release_tools/git-cliff" --config cliff.toml --tag v0.1.0 --output CHANGELOG.md
   )
   ```

3. Add `docs/releases/vX.Y.Z.md` with a short title on a Markdown heading line (`# Short title`), then two or three sentences on what changed for users. Run a preview and review the generated notes before merging the PR.
4. After the release PR is merged, the owner creates and pushes a signed annotated tag on `main` using the release key pinned in `.github/keys/release-signing.asc`. The workflow runs the existing Android checks and verifies the tag before signing or publishing. Keep minor and patch numbers below 100 so the Android version code stays unique. Development builds use `0.0.0-dev`.

The **Release** workflow's **Run workflow** button previews a version on a fork or branch without signing or publishing. The workflow must exist on the repository's default branch before GitHub can offer it for manual runs. The published APK certificate fingerprint is read from the signed APK and is separate from the Git tag signing key.

To preview locally without a tag or release secrets, run the CI Gradle checks, then run:

```sh
(
  set -e
  release_tools=$(mktemp -d)
  trap 'rm -rf -- "$release_tools"' EXIT
  bash .github/scripts/install-git-cliff.sh "$release_tools"
  bash .github/scripts/preview-release-apk.sh
  PATH="$release_tools:$PATH" python3 .github/scripts/release-notes.py v0.1.0 MyOwnware/perseid --dry-run
)
```

## Device verification

Run the Compose UI and loopback integration tests on the five Gradle Managed Devices:

```sh
./gradlew :app:qualityGroupDebugAndroidTest -Pandroid.testoptions.manageddevices.emulator.gpu=swiftshader_indirect
```

The group covers APIs 29, 33, 34, 35, and 36. The PR workflow runs unit checks and one API 36 emulator job. Only `Android checks` is required to merge. The five-emulator matrix runs for release checks before publishing. The loopback server runs inside the test process. Live site checks belong on a separate test install and use public media you have permission to download.

For the manual device check, open each Download, Library, and Settings screen in English, French, and Arabic. Check the largest font size and TalkBack. Queue video and audio, pull down the shade, switch apps, lock the screen, lose and restore the connection, and reboot with an unfinished transfer. Confirm that completed files open from the Library and that interrupted jobs preserve progress or explain why they cannot resume. Remove the test files and uninstall only the separate test package.

Run the cold start and Library scrolling benchmarks on a physical device:

```sh
./gradlew :benchmark:connectedBenchmarkAndroidTest -PperseidArm64=true
```

Use a device with stable battery and thermal conditions. The benchmark target uses its own package and removes its Library fixture after each test run.
