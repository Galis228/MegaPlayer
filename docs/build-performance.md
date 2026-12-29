# Build performance

## Release verification gate

A version-only bump and its release metadata skip automatic platform verification. Before any packaging or staging, the release gate checks the equivalent source revision. It accepts only successful GitHub Actions check runs from the expected main-branch workflows, including the actual verification jobs. Missing, failed, pending and skipped required checks block the release. The gate retries transient API failures twice. Workflow display names do not affect it; renaming a workflow file requires updating the tested `CHECKS` mapping in `.github/scripts/release_verification.py`. See [releasing](releasing.md#reuse-verification) for recovery.

Release callers pass `run-verification: false` only after the gate passes. Manual package builds keep all verification.

| Work skipped in release packaging | Where it runs |
| --- | --- |
| iOS simulator backend tests | iOS verification and manual IPA builds |

Packaging jobs always keep APK signature checks, archive existence and version checks, provenance, Sentry uploads, staging and publication.

## Caches

Blacksmith routes the upstream `actions/cache` and Gradle setup requests to its [colocated cache](https://docs.blacksmith.sh/blacksmith-caching/dependencies-actions). Keep the pinned upstream actions; no cache fork, extra cache step or sticky disk is needed. Preserve these rules when changing workflows:

- Stable apps use the declared version. Only nightly builds append the first seven commit characters as version metadata.
- The [setup-jdk action](../.github/actions/setup-jdk/action.yml) downloads each JDK 25 archive from its release URL, checks its SHA-256 and caches it from main. It does not query api.adoptium.net. New Java updates are not picked up automatically: change the URL and checksum together, along with `gradle/gradle-daemon-jvm.properties` and `scripts/deps.sh`.
- Give each distinct task graph its own `prepare-ci-gradle` cache scope. Android debug and release, and iOS tests and packaging, must not overwrite each other's caches.
- Do not persist the configuration cache for builds that read credentials during configuration, including Android debug and iOS jobs. Release Android packaging uses `--no-configuration-cache` to avoid serializing secrets into a cache entry.
- Pull requests may restore caches but must not save them. Keep native cache keys specific to runner architecture, OS and toolchain. iOS caches `~/.konan` separately for tests and packaging, with a dependency fingerprint so changed dependencies can save an updated cache. Fallback restores must keep the full OS, architecture, Kotlin, Xcode and task-graph prefix. Releases reuse verified tests through the gate; manual IPA builds run tests and packaging. Rust toolchain caches include the pinned version, OS and architecture.
- Release Android skips `lintVitalStandardRelease` with `-x` because debug verification already runs lint. Do not replace this with `checkReleaseBuilds = false`, which unregisters the task.
- Measure cache changes on hosted runners with a cold run and repeated warm runs. Local timings do not show CI speedups.

Room's schema argument is an `InputDirectory` with relative path sensitivity, following the [Room schema export example](https://developer.android.com/training/data-storage/room/migrating-db-versions#export-schemas), so KSP does not treat the checkout's absolute path as an input. Compare every file under `shared/schemas` after generation. Android string catalogs and shared Compose accessors are cacheable Gradle tasks.

Gradle setup restores dependencies and the local task cache. Configuration-cache keys include the runner, cache scope, a configuration fingerprint and the commit SHA; restores fall back only within the same fingerprint.

[Sticky disks](https://docs.blacksmith.sh/blacksmith-caching/dependencies-sticky-disks) are not used because they allow PR writes unless dashboard branch protection is enabled, which workflow code cannot enforce.

## Runners

Android release packaging uses 8 vCPUs for compilation and R8; debug verification uses 4. iOS uses 6, with bounded iOS workers. iOS release links the device framework in its own step before Xcode packaging; the simulator and device frameworks target different architectures and cannot share a link.

## Blacksmith scheduling

Scheduled Nightly jobs and the monthly [AI model update](ai-translation-models.md) opt into [Flex scheduling](https://docs.blacksmith.sh/blacksmith-runners/flex-scheduling). The reusable build workflows default to standard scheduling, so PR checks, stable releases and manual builds keep on-demand runners. Each queued Flex job can take up to 24 hours to start; the workflow's dependent stages can extend the total wait beyond a day.

Use [right-sizing](https://docs.blacksmith.sh/blacksmith-runners/rightsizing) metrics before changing runner sizes. Review the last seven days with `blacksmith jobs diagnose rightsize --org Galis228 --repo Galis228/MegaPlayer --since 7d --objective cost`. Keep runner sizes when no safe downsizing is recommended. Speed recommendations can increase cost and need a separate decision. New Apple nightly jobs need their own run history before right-sizing them.

## Local edit regression in Kotlin 2.5

The build uses Kotlin and the Compose compiler 2.5.0. Kotlin 2.5 [disables](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/tools/kotlin-gradle-plugin/src/common/kotlin/org/jetbrains/kotlin/gradle/plugin/PropertiesProvider.kt#L639-L650) `kotlin.jvm.enableIncrementalCompilationOfCommonSources` by default, so a `commonMain` edit can report `Incremental compilation might be incorrect (KT-62686)` and rebuild all shared sources. Enabling that option failed common ABI edits with `EXPECT_ACTUAL_IR_MISMATCH` during preview testing. Keep the safe default until incremental ABI changes have been verified with a fixed compiler.

`gradle.properties` does not set the internal property because KGP reports its use. Do not disable `kotlin.internal.jvm.enableKmpClasspathMetadataForIncrementalCompilation`; [Kotlin PR 7638](https://github.com/JetBrains/kotlin/pull/7638) explains why common fragments need that metadata. Fresh CI checkouts compile non-incrementally. Clean `:shared` if a local build misbehaves after changing an expect/actual pair.

Room 3 requires KSP with Kotlin code generation ([Room 3 release notes](https://developer.android.com/jetpack/androidx/releases/room3#3.0.3)). [KSP2](https://github.com/google/ksp/blob/2.3.15/docs/ksp2.md) runs separately from the Kotlin compiler. Room KSP runs only in shared production source sets; `androidApp` does not apply KSP.

Kotlin's [release-cache options](https://kotlinlang.org/docs/native-improving-compilation-time.html#enable-caches-for-release-binaries) compile each dependency once into `~/.konan` and give up optimization across module boundaries. Kotlin 2.5.0 needs both `kotlin.native.binary.enableReleaseBinaryCache=true` and `kotlin.internal.native.enableReleaseBinaryCache=true`. Without the second one, every iOS release link optimizes the whole program again. The second one is an internal property, so Gradle prints a warning about it; check that it still exists when updating Kotlin. CI keeps these caches in its Kotlin/Native cache. A new Kotlin or Xcode version starts without them, so the first iOS build after one takes about twice as long.

## JVM compilation and daemon tuning

- `gradle.properties` and the CI Gradle workflows reserve 512 MB of JIT code cache (`-XX:ReservedCodeCacheSize=512m`) so in-process Kotlin, KSP, R8 and lint do not fill HotSpot's 240 MB default code cache and trigger repeated code-cache full GCs.
- `gradle.properties` enables `org.gradle.configuration-cache.parallel=true` to parallelize configuration-cache serialization and loading.
- `shared` and `androidApp` disable Compose trace markers (`includeTraceMarkers = false`) while keeping source information enabled for stack trace mapping.
- `generateResourceAccessorsForCommonMain` packs `(catalogIndex, offset, size)` resource triples into ASCII VLQ string literals and delegates through shared `lazyString` and `lazyPlurals` helpers instead of emitting one `by lazy { ... }` lambda and integer vararg list per resource.
- `shared` and `androidApp` detect non-empty locale string catalogs with a streaming StAX reader instead of DOM-parsing every `strings.xml` during configuration.
- Do not enable Kotlin's `-Xbackend-threads` greater than 1 on Kotlin 2.5.0: `org.jetbrains.kotlin.codegen.inline.InlineCache` stores class bytes in an unsynchronized `SLRUMap` and throws `ArrayIndexOutOfBoundsException` during concurrent inline code generation.
