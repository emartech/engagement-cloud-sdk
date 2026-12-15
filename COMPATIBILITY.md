# Compatibility policy

Consumers must be able to upgrade to any new **minor** or **patch** release without changing or recompiling their
code. Background: [Kotlin backward-compatibility guidelines for library authors](https://kotlinlang.org/docs/api-guidelines-backward-compatibility.html).

## What we promise

We follow [Semantic Versioning](https://semver.org/):

| Release | Binary compatible | Source compatible | Behaviour |
|---------|-------------------|-------------------|-----------|
| Patch `x.y.Z` | ✅ | ✅ | bug fixes only |
| Minor `x.Y.0` | ✅ | ✅ (deprecation *warnings* allowed) | additive features |
| Major `X.0.0` | ❌ allowed | ❌ allowed | only after a deprecation cycle |

Declarations annotated with `@InternalSdkApi` are **not** public API and are excluded from validation.

## Binary compatibility validation

We use the Kotlin Gradle plugin's
[binary compatibility validation](https://kotlinlang.org/docs/gradle-binary-compatibility-validation.html).
The public ABI is committed as reference dumps:

| Module | Reference dumps |
|--------|-----------------|
| `engagement-cloud-sdk` | `api/android/engagement-cloud-sdk.api` (Android), `api/engagement-cloud-sdk.klib.api` (iOS, JS) |
| `ios-notification-service` | `api/ios-notification-service.klib.api` |

```shell
make api-check   # = ./gradlew checkKotlinAbi -Pjs.variant=canvas, CI runs it on the iOS (macOS) job
make api-dump    # = ./gradlew updateKotlinAbi -Pjs.variant=canvas, after an intentional API change
```

- `-Pjs.variant=canvas` is required: it's the JS variant published to Maven, and the `html` variant has a different JS ABI.
  Without the flag (for example in a plain `./gradlew check`, which also runs `checkKotlinAbi`), the JS part fails.
- Use macOS: other hosts can't compile the iOS targets.

### npm (TypeScript) API

The public TypeScript API of `@sap/engagement-cloud-sdk` (the assembled `dist/npm/*.d.mts`, built with the `html` JS
variant) is validated with [API Extractor](https://api-extractor.com/) (`@microsoft/api-extractor`, API report). The
report is committed, the config is `engagement-cloud-sdk/api-extractor.json`:

| Package | Reference report |
|---------|------------------|
| `@sap/engagement-cloud-sdk` (npm) | `engagement-cloud-sdk/api/js/engagement-cloud-sdk.api.md` |

```shell
npm install          # once, installs API Extractor
make api-check-npm   # builds the html JS variant, assembles dist/npm and compares the API, CI runs it on the web (Linux) job
make api-dump-npm    # same build + `api-extractor run --local`, after an intentional API change
```

- Doesn't need macOS. The check fails with a diff when the report changes.
- The root `package.json` has a `name` (and `"private": true`) only because API Extractor needs a named `package.json`
  next to its config. Keep it equal to the published package name.

**Every change to an `api/**/*.api` or `api/js/*.api.md` file is an API change and must be reviewed as such.**
Additions also require source, binary, and behavioural compatibility review: for example, new abstract members can break
implementations and new overloads can make source calls ambiguous. Breaking changes are only acceptable in a major
release.

## Explicit API mode

All published modules use `explicitApiWarning()`: public declarations need an explicit visibility modifier and return
type, so nothing becomes public API by accident. New code must not add warnings. Once the existing warnings are fixed,
switch to `explicitApi()` (errors).

## Kotlin version policy

The SDK is built with **the latest patch of the previous Kotlin minor (N-1)**, currently **Kotlin 2.4.21** (the newest
Kotlin is 2.5). Most JetBrains and AndroidX KMP libraries follow the same approach.

| Consumer | Minimum Kotlin |
|----------|----------------|
| Kotlin Multiplatform (iOS / JS klibs from Maven) | **2.4.0**. Klibs carry the ABI version of the compiler that built them, and older compilers reject them. |
| Android / JVM (AAR from Maven) | **2.3**. `languageVersion` and `apiVersion` are pinned to 2.3 for the published code. |
| Swift (SPM / XCFramework), web (npm) | no Kotlin compiler involved |

- Upgrade to new **patch** releases of the current minor (2.4.x) at any time.
- Move to the next minor (2.5.x) only once the one after it has shipped (2.6), in a minor SDK release, announced in
  `CHANGELOG.md` one release ahead.
- Raising the pinned `languageVersion`/`apiVersion` raises the Android minimum. Treat it like a floor change.
- Dependency upgrades can raise the floor too: a dependency built with a newer Kotlin passes its klib ABI requirement on
  to our consumers.

## Not covered by the tooling (reviewer's responsibility)

- **`engagement-cloud-sdk-android-fcm` / `-hms`**: with AGP built-in Kotlin the Android compilations expose no class
  files to KGP (Kotlin 2.4.21, AGP 9.1), so these modules don't have ABI validation yet.
- **The Swift/Obj-C header**, for example `@ObjCName` renames.
- **The script-tag facade** `engagement-cloud-sdk-loader.js`: it is hand-written JavaScript, not part of the npm
  declarations that API Extractor analyses.
- Raising `minSdk` or the iOS deployment target; major upgrades of `api(...)` dependencies; changes to consumer ProGuard
  rules; changed defaults or semantics.

## Rules for changing public API

- **Never remove or rename.** Deprecate first with
  `@Deprecated(message = "Use X because Y", replaceWith = ReplaceWith("X(...)"), level = DeprecationLevel.WARNING)`.
  Keep the level at `WARNING` throughout the current major version. Raise it to `ERROR` or `HIDDEN` (which retains
  binary compatibility), or remove the declaration, only in a major release. List every deprecation in `CHANGELOG.md`.
- **Don't add parameters** to existing functions or constructors, not even with default values. Add an overload instead.
- **Don't change return or parameter types**, whether wider or narrower.
- **Avoid `data class` in new public API**: adding a property changes the constructor, `copy()` and `componentN()`.
- **Interfaces implemented by consumers**: only add members that have a default implementation.
- **Enums / sealed types** returned to consumers: a new entry can break exhaustive `when`s, so call it out in the changelog.
- **Declare return types explicitly** on public declarations.
- `public inline` functions and `@PublishedApi internal` declarations are public API.
- **Don't change the `@Target`s** of published annotations.
- **Mark new, unstable API** with a `@RequiresOptIn` marker. Never use opt-in markers to deprecate.
