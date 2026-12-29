# Releasing

Change `appVersion` only with release authorization. Workflows own signing, checksums, publication and cleanup. Package names and download channels are in [installation](install/README.md#get-the-package).

## Reuse verification

Keep release commits to `appVersion`, `versionCode` and release metadata. `.github/scripts/release_verification.py` follows first-parent history to find the source commit whose tree differs only in `gradle.properties` version assignments, `docs/changelog.md` and `fastlane/metadata/android/*/changelogs/*.txt`. Any other Gradle property or source change ends that search. Manual retries with release fixes must verify those fixes too.

Before creating staging or starting platform builds, releases query GitHub for the applicable Android, iOS and repository jobs in CI. The gate uses the same path rules as PR verification, and accepts scheduled, pushed or dispatched CI runs on main or the release tag. It requires successful, completed GitHub Actions check runs from the expected main-branch workflows. A successful workflow with a skipped required job is insufficient. Android verification must include the debug checks, not just release APK assembly. A failed CI run blocks reuse even if the last commit did not touch that platform, because one push can contain several commits.

The gate first tries the release revision, then each metadata-equivalent ancestor through the source commit. If it cannot prove verification, it fails before packaging. It does not start a second test matrix or wait for another run. Finish or rerun verification, then retry the failed release run. Pushes to main start no CI, so a release usually needs a run dispatched on its tag, such as `gh workflow run ci.yml --ref v14.1.0`, unless the daily run already covered its source commit. The gate trusts runs on main and on the release tag, the same code the release builds. To verify the current main revision explicitly, run the needed commands below and wait for success.

```bash
gh workflow run ci.yml --ref main
```

Once the gate passes, release jobs build, sign and upload. They skip unit tests, lint and the duplicate iOS simulator job. They still inspect archive versions and verify APK signatures. See [release verification gate](build-performance.md#release-verification-gate) for where skipped checks run.

The prepare jobs have read-only Actions and checks permissions for this gate. Release credentials stay in the platform and publication jobs. Credential-bearing Gradle configuration caches are never persisted.

## Nightly prereleases

[`nightly.yml`](../.github/workflows/nightly.yml) runs daily at 03:00 UTC on main. Scheduled jobs use [Blacksmith Flex scheduling](https://docs.blacksmith.sh/blacksmith-runners/flex-scheduling), so each job can wait up to 24 hours for capacity before starting. Later scheduled runs leave the active nightly running. Manual dispatches on main use standard runners and cancel the active nightly so they can start sooner. A scheduled run stops after its version job when the published nightly already targets main's head. The daily CI run checks every platform's ktlint and unit tests, without debug APK assembly. Scheduled Apple jobs only package; manual nightlies also run iOS simulator tests.

Both builds must succeed before publication. The `nightly` tag stays where it was first created, because moving it pushes a ref that the repository's push webhooks announce as a new commit. The release's `target_commitish` records the built commit for update checks instead, and the "MegaPlayer Nightly" prerelease replaces its assets with exactly one signed Android release APK and one ad-hoc signed iOS IPA. The assets have fixed names without a version, so `https://github.com/Galis228/MegaPlayer/releases/download/nightly/<name>` always points at the latest nightly: `MegaPlayer.apk` and `MegaPlayer.ipa`. Sign the IPA for your device before installation. The release notes and the app show the version. Publication keeps the release in draft while replacing assets, then publishes it as a prerelease without marking it latest. A failed publication can leave a draft; rerun the workflow to finish it.

Notes link the built commit and cover two ranges: first-parent commits since the previous nightly, read back from the commit its published notes link, and since the latest stable release's publish date. Release tags need not be ancestors of main after a history rewrite, hence the date. A read-only job lists up to 50 commit subjects and short hashes per range. Nightly builds override `appVersion` with the commit as semver build metadata, such as `14.0.0+abc1234`, so the app and release notes show the exact commit. Build metadata keeps update checks treating a nightly as equal to its base release, where a `-suffix` would mark it older and offer the stable release as an update. The reusable Android and iOS workflows take this through their `app-version` input, which sets `ORG_GRADLE_PROJECT_appVersion`. The iOS version helper reads that override too and strips prerelease and build metadata for Apple's numeric bundle version fields; the shared app version retains the full nightly value. Android uses the same signing, Last.fm and Lyprio secrets as stable releases; signing must be available to scheduled runs. Signing secrets stay in the Android job. Android nightlies omit the Sentry SDK and use the same no-op reporters as the FOSS build. Nightlies do not send Sentry reports, offer Sentry consent, or upload or finalize Sentry releases. Saved reporting consent is preserved for stable releases.

Apps on the nightly update channel, the default for nightly builds and a switch in Updates settings, read the nightly from the same hourly release list request. A nightly counts as new when its platform asset's SHA-256 digest differs from the one the app last confirmed as installed; a nightly built from the running commit confirms its digest. If the nightly is rebuilt between the check and the Android download, the package no longer matches the cached size or digest; the app then fetches the nightly release again and retries once with its current digest. The signing-key check still applies. After a crash, Android also offers the nightly on the stable channel when no newer release exists.

## Stable releases

`release.yml` runs on `v*.*.*` tags. The tag must be exactly `vMAJOR.MINOR.PATCH` and equal the suffix-free `appVersion`.

Raise `versionCode` in `androidApp/build.gradle.kts` above the previous stable release before each tag. Legacy 13.7.0 used 153. Legacy v13 apps update from `Galis228/MegaPlayer` `releases/latest`: they read the release title as a dotted version and download `MegaPlayer.apk`. Keep the title as the bare version and that asset name. Releases no longer publish `MegaPlayer-with-Google-Cast.apk`, so legacy v13 Google Cast builds stop receiving in-app updates.

The Android workflow runs `zipalign -z 4` on the unsigned standard APK before signing it with `apksigner`. For FOSS, CI builds the unsigned APK on the runner, then `scripts/fdroid_rebuild.sh` builds the same commit again with `fdroid build` in F-Droid's current buildserver image. The second build uses Debian's JDK and F-Droid's Gradle launcher, SDK manager, source scanner and APK scanner. CI prints both SHA-256 hashes and requires a byte match before signing with `apksigner`. After signing, `scripts/verify_fdroid_signature.sh` copies the signature onto F-Droid's rebuild with fdroidserver's own code and verifies it. `apksigner` needs `--alignment-preserved true`: from build-tools 35 it otherwise realigns entries and that verification fails even when the unsigned APKs match. FOSS skips recompression.

The `foss` product flavor is the free build: no Sentry, no in-app updater, no install permission and no Sentry DSN or Lyprio credentials. The updater's permissions, receivers, Shizuku dependency and privileged installer live in `androidApp/src/standard`. R8 removes the remaining updater code because `UPDATER_ENABLED` is a compile-time constant. `scripts/collect_android_apks.py` rejects a FOSS APK that contains updater, Sentry, Shizuku, Play Services or Firebase classes, or a `sentry.io` DSN. Onboarding and settings omit crash reporting. F-Droid builds it with `gradle: [foss]`, and stable releases publish it as `MegaPlayer-foss.apk`, built with `:androidApp:assembleFossRelease`. Its Last.fm API key and shared secret come only from the committed `lastfm.properties`; FOSS builds never use CI, environment or `local.properties` overrides, so F-Droid can reproduce the same APK. Standard release builds may still use Last.fm overrides, but keep them identical to the committed values. Gradle generates one shared `BuildConfig` per invocation. When the task graph includes FOSS compilation, every target in that invocation uses the committed Last.fm values and omits Lyprio and the Sentry DSN. FOSS and standard builds share one `appVersion`. Build the standard release separately to keep its overrides.

Use Temurin 25 as described in [Development](development.md#set-up-a-checkout). Builds accept any JDK 25 vendor that meets the minimum Java version. Requests that name a FOSS task disable Sentry plugin telemetry and Develocity build scan publication, even on CI.

Release APKs omit AGP's `version-control-info.textproto`. A commit that changes only store metadata or docs therefore builds the same APK as the release tag, and the F-Droid recipe can point at it.

The recipe in `scripts/fdroid_rebuild.sh` must match the build block of `metadata/com.megaplayer.music.yml` in fdroiddata. It needs no source patches. Set `submodules: true` for Metroproto and libopus, install `openjdk-25-jdk-headless` with `sudo`, set `ndk: 30.0.16248370` and run `sdkmanager 'cmake;4.1.2'` in `prebuild` for the libopus build. Add `shared/src/jvmSharedTest/resources/glyphmind/mandarin.bin` to `rm` before scanning. This [dictionary fixture](test-fixtures.md#glyphmind-dictionary-downloads) is only used by JVM tests.

For a signed FOSS APK without publishing a release, dispatch `gh workflow run build-android.yml --ref <branch> -f variant=foss`. Download `MegaPlayer-foss.apk` from the run's `android-build` artifact.

`buildOpusJni` strips libopus with the pinned NDK's linker. APK packaging must preserve those bytes: a second, optional NDK strip rewrites the ELF section-name table, which caused the v14.1.0 reproducibility failure. `keepDebugSymbols` excludes libopus from that second pass; the library already has no debug symbols.

For unsigned rebuilds, unset `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` first; the `foss` variant uses the release build type, so it is signed with the same configuration when these variables are set.

To check reproducibility against F-Droid's setup, run `scripts/fdroid_rebuild.sh` with the `docker run` command in its header on a pushed commit and pass its APK and the one CI signed from the same commit to `scripts/verify_fdroid_signature.sh` in that image. F-Droid makes the same check before it publishes our signed APK. `check apk` in fdroiddata also rejects extra signing blocks, so keep `dependenciesInfo.includeInApk` off.

To check without Docker, build the same committed source in two fresh recursive clones with `./gradlew clean assembleFossRelease --no-build-cache --no-configuration-cache --no-daemon`. Use separate Gradle user homes and the pinned toolchains; FOSS reads Last.fm constants from `lastfm.properties`, so no CI or local credential setup is needed. Compare the unsigned APKs with `sha256sum` and `cmp`. To compare a signed APK with an unsigned rebuild, use IzzyOnDroid's [signature verification procedure](https://izzyondroid.org/docs/reproducibleBuilds/DebugFailedRBs/); matching extracted files alone does not prove that the APK can reproduce the signature.

1. Run the affected [checks](checks.md) before tagging.
2. Supply Android signing, Last.fm, Lyprio and Sentry credentials. The workflow checks the APK with `apksigner`.
3. Let platform jobs produce Android and unsigned iOS packages.
4. Publication validates expected assets and checksums in a draft, then publishes. A rerun cannot modify a published release; it succeeds only when all expected assets already exist.
5. Sentry finalization and intermediate-artifact cleanup run after successful publication. Failures keep artifacts for retry within their retention period.

The `SENTRY_DSN` and `SENTRY_AUTH_TOKEN` repository secrets enable crash reports and symbol uploads. In `Galis228/MegaPlayer`, every standard Android and iOS release job fails without them. Forks skip both checks and all uploads, and their packages do not report unless they set their own `SENTRY_DSN` secret. Other workflows, including nightlies, never pass the DSN.

The standard Android release build uploads its R8 mapping to Sentry to restore source line numbers in crash reports. The Android workflow artifact contains only the APK. Redacted crash traces still include the R8 map identifier.

## Release notes and metadata

`docs/changelog.md` supplies stable release notes. `.github/scripts/parse_changelog.sh vX.Y.Z` reads it by default and extracts the exact `---vX.Y.Z` entry up to the next version marker. It rejects missing or empty entries and TODO markers, ignoring case. Preserve released entries and contributor credits.

The stable prepare job validates that entry and requires a nonempty `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, using the value in `androidApp/build.gradle.kts`. These checks run before the verification gate and all packaging jobs. Publication uses the extracted notes for new releases and refreshes existing drafts; it never falls back to generated notes or changes a published release. Tester notes keep their separate generation flow.

Keep each store note in plain text, at most 500 characters, and derive it from the corresponding release entry. Start list items with `•`. The F-Droid app prints release notes as they are, so HTML tags and Markdown markers would show. Full descriptions are the opposite: F-Droid renders `<ul>`, `<li>` and simple text tags there and no Markdown. `.github/tests/test_release_notes.py` checks every locale for both rules and for the F-Droid length limits. The first multiplatform release links to the published tag's commit history because the standalone v13.7.0 tag is not in this repository's history.

Android store metadata lives in `fastlane/metadata/android/`, with per-version notes under `changelogs/<versionCode>.txt`. The English listing describes the current app. Translated listings come from the original Android app. Keep source provenance. Before store distribution, provide current phone screenshots and `featureGraphic.png` in the English metadata tree. This does not authorize Google Play publication.
