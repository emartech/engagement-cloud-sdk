# Task List: Detekt quality gate

The design is in `tasks/plan.md`. The Definition of Done applies to every task. Default verification for build changes is `./gradlew help --configuration-cache`, plus the task-specific checks below.

## Phase 0: Spike (risk-first, time-boxed to one day; notes go to `tasks/plan.md` § Spike results)

- [x] **Task 1: Run alpha.8 plain analysis on the current toolchain**
  - **Description:** Apply `dev.detekt` 2.0.0-alpha.8 to `engagement-cloud-sdk` only (throwaway). Set `source` to all `src/*/kotlin` dirs, and run on Gradle 9.4.1, AGP 9.1.0 and Kotlin 2.3.10.
  - **Acceptance:**
    - Configuration succeeds with the configuration cache.
    - `detekt` analyses all 12 source sets with zero "analysis failed" or parse errors.
    - Cold and warm wall time and peak heap are recorded.
  - **Verify:** `./gradlew :engagement-cloud-sdk:detekt --configuration-cache --info`. Check that the file count in the report matches `find engagement-cloud-sdk/src -name '*.kt' | wc -l`.
  - **Dependencies:** none. **Files:** `gradle/libs.versions.toml`, `engagement-cloud-sdk/build.gradle.kts`. **Size:** S

- [x] **Task 2: Plugin and custom-rule compatibility**
  - **Description:** Load Compose rules 0.7.0 and the ktlint wrapper. Check whether Doist supports 2.x. Compile a throwaway one-rule module against `detekt-api` alpha.8 and test it with `detekt-test`.
  - **Acceptance:**
    - Both plugins report findings.
    - The throwaway rule compiles and its test passes, or the Plan B (an included build on Kotlin 2.5) is proven.
    - The Doist decision is recorded.
  - **Verify:** the rule's `./gradlew :<spike>:test`, and the plugin rule IDs appear in `build/reports/detekt/detekt.md`.
  - **Dependencies:** 1. **Files:** spike-only. **Size:** S

- [x] ~~**Task 3: Gradle-only bump with client-compat proof (only if Task 1 fails on 9.4.1)**~~ Skipped, because alpha.8 works on Gradle 9.4.1.
  - **Description:** Bump the wrapper to the lowest Gradle version alpha.8 accepts. Prove that published artifacts are unchanged for clients.
  - **Acceptance:**
    - `publishToMavenLocal` before and after: the `.pom` and `.module` files of all four published libraries differ only in `createdBy`.
    - The binary and klib API checks pass unchanged.
    - The npm `package.json`/`.d.ts` and SPM `Package.swift` outputs are byte-identical.
  - **Verify:** `diff -r` of the before and after `~/.m2/repository/com/sap/ec`, and `make build-android build-web` succeeds.
  - **Dependencies:** 1. **Files:** `gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`, `gradlew`, `gradlew.bat`. **Size:** S

### Checkpoint 0
- [x] Spike results written into `tasks/plan.md`.
- [x] **Human decision:** proceed on alpha.8 (with or without the Gradle bump), or take the `detekt-cli` `JavaExec` fallback.
- [x] Spike code reverted. No wrapper bump was needed.

## Phase 1: Tooling (PR 1)

- [x] **Task 4: `build-logic` included build with the `ec.detekt` convention plugin**
  - **Description:** Version-catalog entries for `detekt`, `detekt-compose` and `detekt-ktlint`. The convention plugin sets:
    - the source globs, the shared config and the per-module baseline path;
    - `basePath = rootDir`, `parallel = true` and `buildUponDefaultConfig = true`;
    - `sarif`, `md` and `html` reports;
    - the plugin dependencies;
    - a `detektFormat` task (`autoCorrect`, ktlint rules only).
  - **Acceptance:**
    - `includeBuild("build-logic")` resolves.
    - The plugin compiles.
    - No module applies it yet, so the build is unchanged.
  - **Verify:** `./gradlew help --configuration-cache` passes twice, and the second run reuses the cache.
  - **Dependencies:** Checkpoint 0. **Files:** `settings.gradle.kts`, `build-logic/settings.gradle.kts`, `build-logic/build.gradle.kts`, `build-logic/src/main/kotlin/ec.detekt.gradle.kts`, `gradle/libs.versions.toml`. **Size:** M

- [x] **Task 5: Shared rule config and `.editorconfig`**
  - **Description:** `config/detekt/detekt.yml` holds overrides only:
    - complexity thresholds;
    - coroutine, exception and potential-bug rules for main code;
    - test relaxations through `excludes`;
    - `MaxLineLength` off;
    - the comments rule set limited to `com.sap.ec.api.**`;
    - the configuration-expressible principles P2, P4 (import) and P8;
    - `ktlint.NoConsecutiveBlankLines` inactive, with a `reason` that links the upstream issue;
    - Compose rule settings.

    `.editorconfig` uses `ktlint_official`, `max_line_length = 140`, a Composable naming exception, and relaxed filename rules for `*.android.kt`, `*.ios.kt` and `*.js.kt`.
  - **Acceptance:**
    - `config.validation` passes.
    - Every non-default entry has a `reason:` or a comment that states the positive alternative.
    - The P8 allowlist matches the current `@JsExport` locations.
  - **Verify:** validation runs as part of Task 6's `detekt`. Review the `reason:` text manually.
  - **Dependencies:** 4. **Files:** `config/detekt/detekt.yml`, `.editorconfig`. **Size:** S

- [x] **Task 6: Apply to `engagement-cloud-sdk` and baseline it (vertical slice)**
  - **Description:** Apply `ec.detekt` to the main SDK module and generate its baseline.
  - **Acceptance:**
    - `:engagement-cloud-sdk:detekt` passes with the baseline.
    - A temporary `GlobalScope.launch {}` in commonMain fails it, and the message shows the P2 reason.
    - The baseline contains no findings from generated sources (`build/`).
  - **Verify:** `./gradlew :engagement-cloud-sdk:detekt`, then inject the violation, check it goes red, and revert. `grep -c '/build/' config/detekt/baseline/engagement-cloud-sdk.xml` returns 0.
  - **Dependencies:** 5. **Files:** `engagement-cloud-sdk/build.gradle.kts`, `config/detekt/baseline/engagement-cloud-sdk.xml` (generated). **Size:** S

### Checkpoint 1
- [x] The SDK module is green. The build and `make test-android` are unchanged. (Verified at Checkpoint 2 with the Gradle tasks behind `make build-android` and `make test-android`, without `connectedAndroidDeviceTest`, which needs a device.)
- [x] The finding counts per rule look sane. A rule with more than 300 findings gets a quick human look: tune it, or accept it into the baseline. (Accepted at Checkpoint 2, including the 309 `Undocumented*` findings on `com.sap.ec.api` in the baseline.)

- [x] **Task 7: Apply to the remaining library modules**
  - **Description:** Apply the plugin to `-android-fcm`, `-android-hms`, `ios-notification-service` and `web-push-service-worker`, with baselines.
  - **Acceptance:**
    - The four `detekt` tasks pass on Linux (no macOS-only configuration paths).
    - Each module has exactly one baseline.
  - **Verify:** `./gradlew :engagement-cloud-sdk-android-fcm:detekt :engagement-cloud-sdk-android-hms:detekt :ios-notification-service:detekt :web-push-service-worker:detekt`
  - **Dependencies:** 6. **Files:** four `build.gradle.kts` files, plus four generated baselines. **Size:** M

- [x] **Task 8: Relaxed overlay for the sample apps**
  - **Description:** `config/detekt/detekt-samples.yml` layers on the shared config.
    - **Off:** comments, `MagicNumber`, `LongMethod`, `LongParameterList`, `TooManyFunctions`, `StringLiteralDuplication`, P1, P3–P5 and P7.
    - **Kept:** bugs, coroutines, naming, formatting, Compose, P2, P9 and P10.

    Apply it to `androidApp` and `composeApp`.
  - **Acceptance:**
    - Both sample modules pass with their baselines.
    - An `@InternalSdkApi` import in `composeApp` fails with the P9 reason. (Changed at Checkpoint 2: P9 applies to `androidApp` only; verified there.)
  - **Verify:** `./gradlew :androidApp:detekt :composeApp:detekt`, plus the injected-violation check.
  - **Dependencies:** 6. **Files:** `config/detekt/detekt-samples.yml`, `androidApp/build.gradle.kts`, `composeApp/build.gradle.kts`, plus two generated baselines. **Size:** S

- [x] **Task 9: Aggregate tasks and Make targets**
  - **Description:** Root tasks `detektAll`, `detektFormatAll`, `detektBaselineAll` and `detektFiles -Pdetekt.files=…`. Make targets `detekt`, `detekt-format`, `detekt-baseline` and `detekt-files FILES=…`. `make lint` depends on `detekt`. None of these targets require `check-env`.
  - **Acceptance:**
    - `make detekt` runs exactly seven `detekt` tasks.
    - `make detekt-files FILES=<one file>` finishes in under 30 s warm and reports only that file.
    - It works without a `.env`.
  - **Verify:** `./gradlew detektAll --dry-run | grep -c ':detekt '` returns 7. Time `make detekt-files`, and run with `.env` moved away.
  - **Dependencies:** 7, 8. **Files:** `build.gradle.kts`, `Makefile`, `build-logic/src/main/kotlin/ec.detekt.gradle.kts`. **Size:** S

### Checkpoint 2 (PR 1 opened as a draft)
- [x] `make detekt` is green, and `make build-android` and `make test-android` are unchanged. (`make` targets other than `detekt*` need `check-env`, so their Gradle tasks were run directly; `connectedAndroidDeviceTest` not run, no device.)
- [x] A human reviews the config and baselines, then PR 1 opens. (Opened as a draft; Phase 2 lands in the same PR.)

## Phase 2: CI (PR 1)

- [x] **Task 10: Detekt job in the CI workflows**
  - **Description:** Add a `detekt` job to `on_push_workflow.yml` and `nightly_workflow.yml`:
    - `ubuntu-latest`, JDK 17 and `gradle/actions/setup-gradle`;
    - no `needs`, so it runs first and in parallel (shift left);
    - no secrets, and `permissions: security-events: write`;
    - steps: `make detekt` → `upload-sarif` (per-module SARIF dir, category `detekt`) → report artifacts with `if: always()`.

    Add `detekt` to the `needs` of the publish jobs.
  - **Acceptance:**
    - A PR that adds a violation fails the job and shows an inline annotation on the changed line.
    - A clean PR passes in under 5 min warm.
    - Publish jobs don't start when `detekt` fails.
  - **Verify:** a throwaway PR with one violation goes red with an annotation. After reverting it, the PR goes green.
  - **Result (#295):** a `GlobalScope` import failed `Detekt` and the code-scanning check `detekt` annotated line 3 with the P2 reason; after the revert all detekt checks passed. The job took 2–2.5 min cold. The publish jobs wait for `detekt` through `needs` (they run only on `main`/`dev`, so not exercised).
  - **Dependencies:** 9. **Files:** `.github/workflows/on_push_workflow.yml`, `.github/workflows/nightly_workflow.yml`. **Size:** S

- [x] **Task 11: Baseline-growth guard and dependabot ignore**
  - **Description:**
    - Add a PR-only step that fails when the diff against the base branch adds `<ID>` lines under `config/detekt/baseline/`, unless the PR has the label `detekt-baseline-update`.
    - Make dependabot ignore `dev.detekt*` and `io.nlopez.compose.rules*`.
  - **Acceptance:**
    - A PR that adds a baseline entry fails without the label and passes with it.
    - A PR that removes entries passes.
  - **Verify:** two throwaway PRs, one adding an entry and one removing one.
  - **Result (#295):** one added ID failed the guard, the label made it pass, removing the label failed it again. The removal and move cases were tested locally against real history (a removal in CI would resurface a finding and fail `detekt`). #294 carries the label because it adds all baselines.
  - **Dependencies:** 10. **Files:** `.github/workflows/on_push_workflow.yml`, `.github/dependabot.yml`. **Size:** S

### Checkpoint 3
- [ ] CI is green on the PR. The required status check is configured by a repo admin (manual step, recorded in the PR).

## Phase 3: Formatting (PR 1)

- [x] **Task 12: One-shot formatting commit**
  - **Description:**
    1. Run `make detekt-format` and commit it as a single commit: `style: apply ktlint_official formatting`.
    2. In a second commit, add its SHA to `.git-blame-ignore-revs` and regenerate the baselines. They must only shrink.
    3. Add the `make detekt-format` line to the `AGENTS.md` Detekt section.
  - **Result:** 1,018 files (12,304+/13,429−). `make detekt-format` needed two passes to converge (the second pass changed 5 files; a third changed nothing). Baselines: 4,428 → 601 IDs, 3,835 removed and 8 added. Six of the added IDs are existing findings whose ID text changed with the formatting (a signature or condition gained a trailing comma or spaces); two are new `LongMethod` findings, because wrapping pushed two Composables (`getDefaultColorScheme`, `mapColorScheme`) past 60 lines. Verified locally: Android host tests, `compileAndroidDeviceTest`, JS and iOS-simulator main and test compilations of the SDK, `ios-notification-service` and `web-push-service-worker`, `composeApp` Android and iOS compilation. `composeApp:compileKotlinJs` fails with the same 7 errors before and after formatting (pre-existing; the Makefile excludes it). Full CI on #294 (`dd4f624e`, run 49512074336) passed: build, Android/web/iOS tests and lint on all three platforms.
  - **Acceptance:**
    - The formatting commit contains formatting changes only (`git diff -w --stat` is near-empty, apart from import order and wrapping).
    - The baseline diff removes entries only.
    - The build and all platform tests pass in CI.
  - **Verify:** `git diff -w HEAD~1`, `git diff HEAD~1 -- config/detekt/baseline | grep -c '^+.*<ID>'` returns 0, and the full CI run is green.
  - **Dependencies:** Checkpoint 3. **Files:** many (mechanical, generated), plus `.git-blame-ignore-revs`. **Size:** mechanical; the five-file limit does not apply.

### Checkpoint 4
- [ ] The formatting commit lands at an announced, quiet time.

## Phase 4: Agent and developer feedback loop (PR 1)

- [x] **Task 13: `AGENTS.md` and a `CLAUDE.md` pointer**
  - **Description:** A short, positively phrased "Kotlin changes" section.
    - The loop: `make detekt-files FILES=…` while editing, `make detekt` before finishing, `make detekt-format` for formatting.
    - Findings carry the fix in their message.
    - Read reports at `<module>/build/reports/detekt/detekt.md`.
    - Resolve findings in code. Baselines change only through `make detekt-baseline` with the `detekt-baseline-update` label.

    The principles are **not** restated (D7). `CLAUDE.md` contains `@AGENTS.md`.
  - **Done early (before Task 12):** the `make detekt-format` line is left out until the formatting commit lands, because before that it rewrites ~960 files. Task 12 adds it. `README.md` points to `AGENTS.md`. Fresh-agent check (Sonnet 5.5 in a throwaway worktree, prompt without any mention of Detekt): `AGENTS.md` reached it through the session's context files; it ran `make detekt-files` on both changed files, then `make detekt`, both green, and compiled commonMain. It logged through the injected `SdkLogger`, unprompted (noted for Checkpoint 6).
  - **Acceptance:**
    - The section is at most 15 lines.
    - Every command in it exists and works.
    - Nothing in it duplicates `detekt.yml` or the Makefile help.
  - **Verify:** run each listed command. A fresh agent session, asked to add a log call to commonMain, runs `make detekt-files` and fixes what it reports. (Narrowed at Checkpoint 5: "uses `Logger`" moves to Checkpoint 6, because P1 is enforced only by the Phase 5 rule.)
  - **Dependencies:** 9. **Files:** `AGENTS.md`, `CLAUDE.md`. **Size:** XS

- [x] **Task 14: Opt-in pre-commit hook**
  - **Description:** `.githooks/pre-commit` runs `make detekt-files` on staged `.kt`/`.kts` files. `make install-hooks` sets `core.hooksPath`. `SKIP_DETEKT=1` bypasses it locally, and CI stays authoritative.
  - **Acceptance:**
    - A commit with a staged violation is blocked, and the output names the file, line and rule.
    - A commit with no Kotlin files skips the hook in under 1 s.
  - **Verify:** stage a violation and commit (blocked). Stage a `.md` file and commit (fast).
  - **Dependencies:** 9. **Files:** `.githooks/pre-commit`, `Makefile`. **Size:** XS
  - **Result:** with `git -c core.hooksPath=.githooks`, a staged `GlobalScope` import blocked the commit and printed `file:3:1 … [ForbiddenImport]` (5 s warm); a commit without Kotlin files took 0.06 s. `make install-hooks` sets `core.hooksPath` in the clone's shared config, so it applies to every worktree; `make uninstall-hooks` removes it.

- [x] ~~**Task 15: Claude Code `PostToolUse` hook**~~ Dropped at Checkpoint 5 (decision): no Claude Code hook in the repo.
  - **Description:** A committed `.claude/settings.json` hook on Edit and Write of `*.kt`/`*.kts` files. It runs `make detekt-files FILES=$file` and returns the findings to the agent. It does not touch `.claude/settings.local.json`.
  - **Acceptance:**
    - An agent edit that introduces a violation gets the finding back in the same turn.
    - A clean edit adds less than 30 s.
  - **Verify:** in a Claude Code session, make an edit with a violation and confirm the hook output appears.
  - **Dependencies:** 9. **Files:** `.claude/settings.json`, `.gitignore` (so that `settings.json` is tracked and `settings.local.json` is not). **Size:** XS

### Checkpoint 5
- [ ] Human review of the agent docs and hooks.

## Phase 5: Custom rules and typed analysis (PR 2)

- [ ] **Task 16: `detekt-rules` module and the first rule, `NoClockSystem` (P4)**
  - **Description:** An unpublished included build, `detekt-rules/`, on Kotlin 2.5.0 (Task 2 proved that Kotlin 2.3.10 cannot compile against `detekt-api` alpha.8). Consume it from `ec.detekt` as `detektPlugins("com.sap.ec.detekt:detekt-rules")`, resolved by dependency substitution of the included build (plan D8). The `ruleauthors` rule set runs on the module itself.
  - **Acceptance:**
    - The rule's tests cover a positive case, a negative case and the allowlisted `TimestampProvider.kt`.
    - The SDK `detekt` run applies it, and existing hits go into the baseline.
  - **Verify:** `./gradlew :detekt-rules:test :detekt-rules:detekt :engagement-cloud-sdk:detekt`
  - **Dependencies:** 9. **Files:** `settings.gradle.kts`, `detekt-rules/{settings,build}.gradle.kts`, the rule-set provider and service file, `NoClockSystem.kt`, its test, plus `ec: active: true` in `detekt.yml`. **Size:** M

- [ ] **Task 17: `DispatchersOnlyInDi` (P3) and `KoinOnlyInDi` (P7)**
  - **Acceptance:**
    - Tests cover the allowlists: `**/di/**`, `*Injection.kt`, `SdkComponent.kt` and tests.
    - Each finding message names the positive alternative.
  - **Verify:** `./gradlew :detekt-rules:test detektAll`
  - **Dependencies:** 16. **Files:** two rules, two tests, the provider. **Size:** M

- [ ] **Task 18: `NoRunCatchingInSuspend` (P5), `NoRunBlockingInMain` (P6) and `LogThroughLogger` (P1)**
  - **Acceptance:**
    - Tests pass, including the `RunCatchingWithoutCancellation.kt` and `ConsoleLogger*.kt` allowlists.
    - `detektAll` stays green with the updated baselines.
  - **Verify:** `./gradlew :detekt-rules:test detektAll`
  - **Dependencies:** 16. **Files:** three rules and their tests. These are separate commits. **Size:** M

- [ ] **Task 19: `SuppressWithReason` (P10), plus a go/no-go on typed analysis**
  - **Description:**
    - Add the P10 rule.
    - Then try `detektMainAndroid` with `config/detekt/detekt-typed.yml`, which contains type-resolution rules only: `InjectDispatcher`, `IgnoredReturnValue`, `UnreachableCode` and `RedundantSuspendModifier`.
    - Keep typed analysis only if it shows zero "analysis failed" errors and runs in under 5 min on CI.
  - **Acceptance:**
    - The P10 rule's tests pass.
    - The typed-analysis decision and its evidence are recorded in `tasks/plan.md`.
  - **Verify:** `./gradlew :detekt-rules:test :engagement-cloud-sdk:detektMainAndroid --info`
  - **Dependencies:** 16. **Files:** the rule, its test, `detekt-typed.yml`, `ec.detekt.gradle.kts`. **Size:** M
  - **Also:** remove the `@Suppress` half of the "A `@Suppress` or a baseline entry needs a reason" line from `AGENTS.md` once `SuppressWithReason` reports it (temporary exception to D7, Checkpoint 5).

### Checkpoint 6
- [ ] P1–P10 are enforced (by config or custom rules), and `detektAll` and CI are green. Human review.
- [ ] A fresh agent session, asked to add a log call to commonMain, uses `Logger`/`SdkLogger` (moved here from Task 13).

## Phase 6: Burn-down visibility (PR 1, metrics postponed)

- [x] **Task 20: Baseline metrics and ownership** (Ownership done; the nightly metrics are postponed until the team decides to burn the baselines down.)
  - **Description:** The nightly `detekt` job writes `<ID>` counts per module and rule to `$GITHUB_STEP_SUMMARY`. A `CODEOWNERS` entry covers `config/detekt/**` and `build-logic/**`.
  - **Acceptance:**
    - The nightly summary shows the table.
    - A PR touching `config/detekt/**` requests review from the owners.
  - **Verify:** a manual `workflow_dispatch` run of the nightly workflow, and a test PR.
  - **Dependencies:** 11. **Files:** `.github/workflows/nightly_workflow.yml`, `.github/CODEOWNERS`. **Size:** XS
  - **Result:** `.github/CODEOWNERS` assigns `config/detekt/` and `build-logic/` to `@emartech/sdk-team` (the team has write access). Enforcing owner review needs branch protection's "Require review from Code Owners", part of the postponed required-checks step.
