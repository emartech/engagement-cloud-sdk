# Android binary API compatibility

The core SDK, FCM, and HMS modules have JVM binary API snapshots generated from their current local AARs. This is the initial pre-GA reference, not a comparison with a historical release.

## Initial baseline acceptance

During pre-GA setup, the initial snapshots were explicitly refreshed with operator approval to the current local `dev` API (HEAD context: `edb7caa9f0526a29b8ec976183f00f5533ea5d8f`). The core SDK had changed since the first uncommitted snapshot: recommendation APIs were added, 35 class identities were removed or moved—including generated serializers and former `webExtend` types—and existing core interfaces gained abstract members. `MissingEventUrl` was replaced by `MissingEventUrlException`.

This refresh accepts that current API as the starting reference; it is **not** a claim of binary compatibility with the earlier snapshot. Future differences still fail and require explicit review. FCM/HMS snapshots were unchanged by this refresh. HEAD is recorded for context; the snapshots come from local built AARs rather than an assumed clean Git checkout.

Before committing this initial setup, `origin/dev` was pulled to `07e2352a220ca60915d0d7585588ef443f3faf29`. The committed baseline was refreshed from that clean code plus the Android validation configuration. The difference from the previously approved snapshot was confined to Compose-generated lambda-holder method names; no SDK source files were modified for this refresh. Validation was also exercised without `.env` or signing credentials.

## Commands

Check all three modules:

```sh
./gradlew androidBinaryApiCheck
# Equivalent convenience target:
make api-check-android
```

Check one module:

```sh
./gradlew :engagement-cloud-sdk:androidBinaryApiCheck
```

For an intentional API change, explicitly regenerate snapshots and review the diff:

```sh
./gradlew androidBinaryApiDump
# Equivalent convenience target:
make api-dump-android

git diff -- '*api/android/*.api'
```

For newly created baseline files, inspect them before adding them to Git; `git diff` does not show untracked files. Commit the `.api` files together with the task configuration. Check commands never create or update accepted baselines. Missing/empty baselines and empty generated APIs fail.

Baseline files:

- `engagement-cloud-sdk/api/android/engagement-cloud-sdk.api`
- `engagement-cloud-sdk-android-fcm/api/android/engagement-cloud-sdk-android-fcm.api`
- `engagement-cloud-sdk-android-hms/api/android/engagement-cloud-sdk-android-hms.api`

Generated candidate dumps are under each module's `build/binary-api/android/` directory. The validator's suggested `:<module>:apiDump` command is also available as an explicit Android-only update alias.

## How it works

`gradle/android-binary-api.gradle.kts` uses the official Binary Compatibility Validator 0.18.2 JVM build/compare tasks. The runtime uses the project's Kotlin metadata reader version and pinned ASM dependencies, in analysis-only configurations that do not become SDK dependencies.

Automatic BCV plugin wiring is not used: it expects a `release` Kotlin compilation, while the AGP KMP Android target has `main`, and AGP built-in Kotlin does not apply `kotlin-android`. Explicit tasks avoid a green check that silently skips a module.

For each module the task chain is:

```text
bundleAndroidMainAar / bundleReleaseAar
  -> androidBinaryApiJar (classes.jar plus JVM classes from bundled libs/*.jar)
  -> androidBinaryApiBuild
  -> androidBinaryApiCheck
```

The extraction checks for missing classes, unsafe entry names, and conflicting duplicated classes. API dumps are deterministic text snapshots. All effectively public/protected Kotlin/JVM declarations are included using BCV's visibility rules, including generated constructors/copy methods and `@PublishedApi` declarations. No package allowlist or annotation-based exclusion is configured in this first slice; public declarations marked `@InternalSdkApi` also appear and changes to them require review.

Snapshot equality is conservative: compatible additions also fail the check until the updated snapshot is reviewed. While pre-GA, intentional breaking changes can be accepted by an explicit reviewed snapshot update; a green check does not decide whether a change is appropriate.

## CI

`.github/workflows/android_binary_api.yml` is called by PR/push, nightly, and selected KMP release workflows. It runs the negative-control fixture and checks the actual SDK AARs. Generated text dumps are uploaded on failure for comparison; CI never calls the dump/update task.

Android/KMP snapshot publishing depends on the check. The KMP release pipeline explicitly requires a successful API-check job, including when ordinary tests are skipped. The check jobs do not inherit publishing secrets.

Configure the resulting Android Binary API status as a required repository/ruleset check to enforce PR merging. Workflow YAML alone does not establish branch protection. Review baseline changes independently: changing a baseline can intentionally accept an API break.

## Verification fixture

```sh
python3 scripts/compatibility/test_android_binary_api.py
```

Requires Python 3.11+, JDK 17+, and access to the pinned Gradle dependencies on the first run. It creates temporary JVM libraries packaged as AARs and verifies:

- Missing/empty baselines fail.
- Classes from bundled JARs are included.
- Unchanged APIs pass.
- A renamed method or added default argument fails without changing baselines.
- Restoring the source passes without updating baselines.
- Configuration cache stores and reuses the check.
- An AAR missing `classes.jar` fails.

It does not change SDK source code or the accepted SDK baselines.

## Limits

This slice checks Android JVM binary signatures only. It does not cover Native/JS klibs, Swift, TypeScript, behavioral changes, all source-compatibility details, Android resource/manifest contracts, or consumer Kotlin/AGP version compatibility. Manual Maven Central promotion and arbitrary external publishing commands are not guarded by this slice. Those need separate work if required.

Sources: [Binary Compatibility Validator](https://github.com/Kotlin/binary-compatibility-validator/tree/0.18.2) and [Kotlin backward-compatibility guidelines](https://kotlinlang.org/docs/api-guidelines-backward-compatibility.html).
