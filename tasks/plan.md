# Implementation Plan: Detekt quality gate for engagement-cloud-sdk

- **Worktree:** `../engagement-cloud-sdk-detekt`
- **Branch:** `chore/SDK-660-detekt-integration`, created from `dev` @ `b200124b`
- **Task list:** `tasks/todo.md`
- **Status:** Phases 0–4 are on PR #294 (draft); the required status checks are open. Task 15 (Claude Code hook) was dropped. Next: Checkpoint 5 review, then landing #294; Phase 5 follows in a second PR.

## Overview

Adopt Detekt as the single static-analysis and formatting tool for all seven Kotlin modules. The goals are:
- consistent code;
- enforced project principles;
- a credential-free CI gate that fails on new findings only;
- the same fast, readable feedback loop for agents and humans.

## Assumptions (correct these before Task 1)

1. **"Without breaking clients"** means no change to the published artifacts' Maven POM, Gradle module metadata (apart from `createdBy`), binary/klib API, npm `package.json`/`.d.ts`, or SPM `Package.swift`.
2. `explicitApiWarning()` lands from another branch. This branch adds no rules that overlap with it.
3. The previous attempt's artifacts stay where they are; this plan doesn't touch them. These are the untracked `config/`, `scripts/` and `tasks/` (including a different `tasks/plan.md`) in the main checkout, and the `ci/detekt-verification` branch. Retiring them is a separate decision.
4. Sample apps are `androidApp` and `composeApp`. Library modules are `engagement-cloud-sdk`, `-android-fcm`, `-android-hms`, `ios-notification-service` and `web-push-service-worker`.

## Architecture Decisions

| # | Decision | Rationale |
|---|---|---|
| D1 | Pin Detekt `2.0.0-alpha.8`. If needed, bump the Gradle wrapper (never AGP or Kotlin), and only with client-compat proof. | alpha.8 analyses with the Kotlin 2.5 Analysis API. Compose rules 0.7.0 target it. 1.23.8 cannot handle Kotlin 2.3 sources or load Compose rules 0.7. |
| D2 | **Plain (source) analysis.** One `detekt` task per module over `src/*/kotlin` and `*.gradle.kts`, on Linux. Type resolution is opt-in later (Task 19). | It is host-independent, needs no compilation, finds each issue once, and gives one baseline per module. Type-resolved KMP analysis is what blocked the previous attempt. |
| D3 | Formatting uses Detekt's `ktlint-wrapper` rule set (`ktlint_official`) with `autoCorrect`. `ktlint.NoConsecutiveBlankLines` stays **inactive** until the upstream fix lands (see Spike results). | One tool, one config, one report. |
| D4 | Max line length is 140, enforced by ktlint only. Detekt's `MaxLineLength` is off. | 140 is the `ktlint_official` default and matches `kotlin.code.style=official`. Keeping one rule avoids double reports. |
| D5 | Sample apps get a relaxed overlay, `detekt-samples.yml`, layered on the shared config. | They are demo code; correctness rules still apply. |
| D6 | One baseline per module at `config/detekt/baseline/<module>.xml`. CI fails only on new findings. A PR that grows a baseline requires a label. | It is predictable, reviewable, and needs no merge scripts. |
| D7 | **The single source of truth for principles is `detekt.yml`.** Every forbidden or customised entry carries a `reason:` that states the positive alternative. `AGENTS.md` points to the tool and does not restate the rules. | One-place edits. The finding message itself tells the agent the fix. |
| D8 | Express principles through configuration first (`Forbidden*` rules). Write in-repo custom rules only where configuration can't express the principle. Custom rules live in the **`detekt-rules` included build on Kotlin 2.5.0**, consumed via `detektPlugins("com.sap.ec.detekt:detekt-rules")`. | Custom rules cost upkeep across Detekt alphas. `detekt-api` alpha.8 has Kotlin 2.5 metadata, which the repo's Kotlin 2.3.10 cannot read. |
| D9 | The convention lives in a `build-logic` included build (plugin `ec.detekt`). Each module applies it with one line. | It keeps module build files clean and gives one place to change the Detekt setup. |

## Rule set selection

| Source | Decision |
|---|---|
| Built-in rule sets | Use the defaults (`buildUponDefaultConfig`) with `config.validation: true`, and only overrides in `detekt.yml`. Tests get relaxed rules through per-rule `excludes`. The details belong in Task 5's file, not here. |
| `io.nlopez.compose.rules:detekt:0.7.0` | ✅ Covers `commonComposeMain`, `jsHtml` and `composeApp`. |
| `detekt-rules-ktlint-wrapper` | ✅ (D3) |
| `detekt-rules-ruleauthors` | ✅ Only on the custom `detekt-rules` module. |
| Complexity / statistics processors | ✅ |
| `detekt-rules-libraries` | ❌ Explicit API covers it. |
| Koin-Detekt | ❌ Built against Detekt 1.23.8, so it is binary-incompatible. Its useful checks are covered by custom rule P7. |
| Doist | ❓ Decided in Task 2. |
| Faire, Hbmartin, Kure, Hint, Compiler, Security Scanner, appKODE | ❌ Overlap with built-ins or CodeQL, unclear 2.x support, or too opinionated. |

## Project principles (written into `detekt.yml` reasons)

| ID | Principle (positive form) | Mechanism |
|---|---|---|
| P1 | Log through `Logger`/`SdkLogger` | Custom rule; `ForbiddenMethodCall` in typed mode |
| P2 | Launch coroutines in injected scopes | `GlobalCoroutineUsage` |
| P3 | Choose dispatchers in DI modules | Custom `DispatchersOnlyInDi` |
| P4 | Read time from the injected `InstantProvider` | `ForbiddenImport` plus custom `NoClockSystem` |
| P5 | Use `runCatchingWithoutCancellation` in suspend code | Custom `NoRunCatchingInSuspend` |
| P6 | Keep main code non-blocking (`runBlocking` only in tests) | Custom rule |
| P7 | Resolve Koin dependencies in DI modules only | Custom `KoinOnlyInDi` |
| P8 | Keep `@JsExport` in JS facade packages | `ForbiddenAnnotation` with path excludes |
| P9 | Sample apps use the public API only | `ForbiddenImport` of `@InternalSdkApi` in `detekt-samples.yml` |
| P10 | Give a reason with every Detekt `@Suppress` | Custom `SuppressWithReason` |

## Spike results (Phase 0, 2026-12, macOS arm64, JDK 25 launcher, Gradle 9.4.1, AGP 9.1.0, Kotlin 2.3.10)

| Check | Result |
|---|---|
| alpha.8 plugin on the current toolchain | ✅ It configures with the configuration cache, so **no Gradle bump is needed** (Task 3 skipped). |
| Plain analysis of `engagement-cloud-sdk`, all `src/*/kotlin` | ✅ 1,003 files, zero analysis or parse errors, no compile tasks pulled in. |
| Run time | 56 s cold (daemon start and configuration), **2.5 s warm** with `--rerun-tasks`. The daemon heap used about 560 MB after the run. |
| `check` wiring | `check` depends only on the plain `detekt` task. The generated per-source-set and type-resolved tasks are not wired in. |
| Built-in findings (defaults, before tuning) | 1,760: `NewLineAtEndOfFile` 736, `MaxLineLength` 386, `FunctionNaming` 219, `EmptyFunctionBlock` 95, `MagicNumber` 83, `TooGenericExceptionCaught` 82, and others |
| Compose rules 0.7.0 | ✅ 49 findings (`ParameterNaming` 21, `ComposableParamOrder` 6, `LambdaParameterInRestartableEffect` 6, `MutableStateParam` 5, and others) |
| ktlint wrapper alpha.8 | ⚠️ 7,977 findings once one rule is disabled. Largest: `TrailingCommaOnCallSite` 2,576, `FinalNewline` 736, `ArgumentListWrapping` 676, `FunctionSignature` 601. **Bug:** `NoConsecutiveBlankLines` crashes the whole run (`KtlintRule.emitFinding`: `checkNotNull(root.findElementAt(offset))` is null when ktlint reports at EOF). The trigger is a file ending in a blank line; 6 files today. Workaround: keep the rule inactive and file the issue upstream. |
| Doist rules | ❌ Built against Detekt 1.23.8 and published only to authenticated GitHub Packages |
| Custom rule on Kotlin 2.3.10 | ❌ `detekt-api` metadata is 2.5.0, and the 2.3 compiler reads up to 2.4 |
| Custom rule as an included build on Kotlin 2.5.0 | ✅ It compiles, the `detekt-test` tests pass, and it loads through `detektPlugins` next to the root's KGP 2.3.10. The rule set must be activated in the config (`ec: active: true`). `NoClockSystem` found 14 hits, one of them in main code (`embeddedmessaging/util/TimeStampFormatter.kt`). |
| Linux | Not run locally. Plain analysis needs no host tooling, and CI already configures the project on Ubuntu. Task 10 verifies it. |
| Notes | `check --dry-run` prints "Configuration 'detekt'/'detektPlugins' was resolved during configuration time". This is a Gradle deprecation; check it in Task 4. |

## Phase 1 deviations and findings

| Task | Deviation or finding | Reason |
|---|---|---|
| 4 | `ec.detekt` applies `DetektPlugin` with `apply<DetektPlugin>()`, not a `plugins {}` block, and uses `configure<DetektExtension>` and `"detektPlugins"(…)`. | A `plugins {}` block makes Gradle apply the plugin while generating build-logic accessors, and that fails with `NoClassDefFoundError: KotlinSourceSet`: the Kotlin Gradle plugin is only on the consuming build's classpath. Adding KGP to build-logic would load it twice. |
| 4 | The source globs also include `src/*/java/**/*.kt`. | `-android-fcm` and `-android-hms` keep their Kotlin main code in `src/main/java`; `src/*/kotlin` alone would skip it. |
| 4 | The "Configuration 'detekt'/'detektPlugins' was resolved during configuration time" deprecation does not appear with the convention plugin applied (`check --dry-run --warning-mode all`, with and without the configuration cache). | Nothing to fix; the spike's ad-hoc build script triggered it. |
| 5 | P2 uses `ForbiddenImport` of `kotlinx.coroutines.GlobalScope`, not `GlobalCoroutineUsage`. | `GlobalCoroutineUsage` has a fixed message, so it cannot carry the P2 reason. `ForbiddenImport` can, and runs in plain analysis. A fully qualified `kotlinx.coroutines.GlobalScope` call without an import goes unreported. |
| 5 | **P8 is configured but not enforced yet.** `ForbiddenAnnotation` needs the Analysis API, and plain analysis silently skips every such rule (see the next row). The allowlist is in `detekt.yml` and takes effect with typed analysis (Task 19). Decision at Checkpoint 2: no custom rule for P8 for now. | Plain analysis has no other way to see an annotation's fully qualified name. |
| 5 | In alpha.8 plain analysis skips all rules that implement `RequiresAnalysisApi` — 103 of the 224 built-in rules, including `UnusedImport`, `UnusedPrivate*`, `LongParameterList`, `ForbiddenMethodCall`, `ForbiddenAnnotation` and every coroutines rule except `GlobalCoroutineUsage`. | Measured by inspecting the rule classes; no such rule produced a finding on the 1,003 files. Typed analysis (Task 19) is the only way to get them. |
| 5 | Detekt's ktlint wrapper ignores `.editorconfig`; it reads `code_style` and `maxLineLength` from `detekt.yml` only, and `maxLineLength` defaults to 120 per rule. `detekt.yml` sets 140 on every rule that has the property (through one YAML anchor). `.editorconfig` serves the IDE and the ktlint CLI. | Measured: without the per-rule setting, `MaximumLineLength` reported at 120. |
| 5 | Duplicate rules are switched off on one side: ktlint owns layout (`FinalNewline`, `NoWildcardImports`), Detekt owns naming (`naming.*`, `MatchingDeclarationName`). Off: `style.NewLineAtEndOfFile`, `style.WildcardImport`, `ktlint.Filename`, `ktlint.PackageName`, `ktlint.PropertyName`, `ktlint.EnumEntryNameCase`. | The same issue was reported twice (737 × 2 for the final newline). This extends D4. |
| 5 | The `ktlint.NoConsecutiveBlankLines` comment describes the crash instead of linking an upstream issue. | No upstream issue will be filed (decision at Phase 1 start). |
| 5 | `ktlint.StringTemplate` keeps reporting but has `autoCorrect: false`. | Its autocorrect crashes the whole `detektFormat` run in alpha.8 (found by bisecting the ktlint rules). |
| 8 | The samples get their own plugin, `ec.detekt.samples`, which applies `ec.detekt` and appends `detekt-samples.yml`. | Keeps one plugin line per module (D9) and no module-name checks inside `ec.detekt`. Later config files override earlier ones; verified because an injected `kotlin.time.Clock` import and a magic number in `composeApp` were not reported. |
| 8 | `detekt-samples.yml` omits `StringLiteralDuplication` (inactive by default) and P1, P3, P5, P7 (custom rules that do not exist yet). | Restating defaults is a no-op. Phase 5 must switch the new `ec` rules off in this overlay. |
| 8 | P9 applies to `androidApp` only, as a second rule instance `ForbiddenImport/PublicApiOnly` that excludes `composeApp`. It catches an import of `com.sap.ec.InternalSdkApi`. | `composeApp` opts in to `InternalSdkApi` for all source sets on purpose (decision at Checkpoint 2), so P9 does not apply there. The separate instance keeps P2 active in `composeApp`. |
| 9 | `detektFiles` is a task in every module plus a root aggregate; each module analyses only the requested files among its own sources, with its config and baseline. Reports go to `<module>/build/reports/detekt/files.*`. | One code path for agents and the pre-commit hook; the baseline keeps old findings out of the loop. Measured: 7 s when the file list changes (configuration cache miss), 0.7 s warm. |
| 9 | The aggregates depend on `subprojects`, so every new module must apply `ec.detekt` (or the aggregate fails). | The module list stays in `settings.gradle.kts` only. |
| 7 | Linux check done locally in Docker (`eclipse-temurin:17-jdk-noble`, amd64, empty Android SDK dir, a `git archive` copy of the branch): `detektAll` ran all seven `detekt` tasks green against the committed baselines. | Shows that no task needs macOS tooling or the Android SDK, and that the baselines are path-independent (`basePath` = repo root). CI (Task 10) remains the authoritative check. |
| 9 | Root `build.gradle.kts`, `settings.gradle.kts` and `build-logic/**` are not analysed. | Only module sources and module build scripts are in scope (D2). Add them with Task 16 if wanted. |
| 10 | The aggregates moved from the root `build.gradle.kts` into a third precompiled plugin, `ec.detekt.root`, applied in the root `plugins {}` block. It also registers `detektSarif` (`ReportMergeTask`), which writes the merged `build/reports/detekt/detekt.sarif`. | The root build script cannot see Detekt classes; build-logic can. `upload-sarif` takes one run per tool and category, so the seven module reports are merged into one (verified: one `run`, repo-relative URIs, zero results when clean). A single-module `detekt` run locally merges whatever stale reports the other modules left; CI starts clean. |
| 10 | `detektSarif` finalizes every module's `detekt` task, not `detektAll` (wired in `ec.detekt` as `tasks.named("detekt") { finalizedBy(":detektSarif") }`; the merge task in `ec.detekt.root` still reads the subprojects' report paths); `make detekt` passes `--continue`. | Measured: when one module fails on findings, Gradle skips `detektAll` and its finalizer, so the merged file would be stale or missing exactly when it matters. Without `--continue` the modules after the failing one do not run and are missing from the report. |
| 10 | The SARIF upload step is skipped for fork PRs and Dependabot PRs; the report artifact is still uploaded. | Fork PRs always get a read-only `GITHUB_TOKEN`, so the upload would fail the job although detekt passed. Dependabot runs also get a read-only token by default, and `permissions` may raise it; excluding them is conservative and unverified (a failed upload would block Dependabot auto-merge). Findings still fail the `make detekt` step; only the annotations are missing. |
| 10 | `make lint` already depends on `detekt` (Task 6), so the existing `lint` jobs run detekt a second time next to the new `detekt` job. Left as is. | Measured locally: 4–8 s for a warm `detektAll`; a cold CI run is not measured yet. The parent decides whether to drop the dependency. |
| 11 | The guard is its own workflow, `detekt_baseline_guard.yml`, not a step in `on_push_workflow.yml`; it diffs `origin/<base branch>...head.sha` (net-new IDs only: added and not removed, so moved entries pass) and reads the label from the event payload. | The push workflow triggers on `opened, reopened, synchronize`, so adding the label would not re-run it. Tested locally against real history: this branch against `origin/dev` fails without the label (4,428 added IDs) and passes with it; a removal-only commit passes; a one-ID addition fails. |
| 10 | `make lint` is split: `lint: detekt lint-android`. The CI `lint` jobs run `make lint-android`. | `make lint` would otherwise run detekt a second time in CI, on the macOS runner in the push workflow. Locally `make lint` still runs both (Task 9). |
| 12 | The baseline regeneration added 8 IDs instead of only removing entries: 6 re-keyed existing findings and 2 new `LongMethod` findings caused by wrapping. `detektFormat` needs two passes to converge. | Detekt baseline IDs include signature text, and line-wrapping lengthens functions. Both are consequences of formatting, so they stay in the baseline. |
| 13 | Added `detektFormatFiles` (`make detekt-format-files FILES=…`), and `AGENTS.md` tells agents to run the file-level format and check once per completed change. | `make detekt-format` formats all modules (6–30 s) and would put other people's unformatted files into an agent's diff. |
| 13 | `AGENTS.md` asks for a reason with every `@Suppress`. | Temporary exception to D7 until `SuppressWithReason` (P10, PR 2) enforces it; Task 19 removes the line. |

### Checkpoint 1 finding counts (`engagement-cloud-sdk`, tuned config, no baseline)

8,265 findings; the baseline holds 4,227 IDs. Every rule above 300 is a ktlint layout rule that `detektFormat` fixes in Phase 3: `TrailingCommaOnCallSite` 2,562, `FunctionSignature` 823, `FinalNewline` 736, `ClassSignature` 610, `TrailingCommaOnDeclarationSite` 575, `ArgumentListWrapping` 425, `Wrapping` 368, `FunctionExpressionBody` 341, `Indentation` 331. Largest non-ktlint rules: `UndocumentedPublicProperty` 121, `UndocumentedPublicFunction` 108, `TooGenericExceptionCaught` 82, `UndocumentedPublicClass` 80, `MagicNumber` 33, Compose `ParameterNaming` 21, `MatchingDeclarationName` 16, `LongMethod` 16. Principles: `ForbiddenImport` 2 (P2 `BroadcastReceiver.kt`, P4 `TimeStampFormatter.kt`).

## Phases and PRs

All phases except Phase 5 ship in one PR (#294), decided at Checkpoint 2. Phase 5 (custom rules and typed analysis) gets a second PR. The checkpoints stay as review points.

| Phase | Tasks | PR | Exit |
|---|---|---|---|
| 0. Spike (risk-first) | 1–3 | none | Checkpoint 0: human go/fallback decision |
| 1. Tooling | 4–9 | PR 1 | `make detekt` green in all modules |
| 2. CI | 10–11 | PR 1 | A violation fails the PR and shows an annotation |
| 3. Formatting | 12 | PR 1 | One whitespace-only commit, ignored in blame |
| 4. Agent and developer feedback loop | 13–14 (15 dropped) | PR 1 | Findings on commit through the opt-in hook |
| 5. Custom rules and typed analysis | 16–19 | PR 2 | P1–P10 enforced |
| 6. Burn-down visibility | 20 | PR 1 | `CODEOWNERS` on the Detekt config; nightly metrics postponed |

## Risks and Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| The alpha.8 plugin is incompatible with Gradle 9.4.1 or AGP 9.1 | High | Task 1. Then a Gradle-only bump with client proof (Task 3). Then the fallback: `detekt-cli` through a `JavaExec` task. |
| Custom rules can't compile with Kotlin 2.3 against Analysis API 2.5 metadata | Medium | Task 2 proves it early. Plan B: `detekt-rules` as an included build on Kotlin 2.5. |
| Analysis API memory or time on CI | Medium | Measure in Task 1. Set the worker heap explicitly. Target under 5 min warm. |
| Alpha schema or rule renames on upgrade | Medium | Exact pin, `config.validation`, dependabot ignore (Task 11) |
| Baselines become a dumping ground | Medium | Growth guard (Task 11), CODEOWNERS and metrics (Task 20) |
| The formatting commit conflicts with open PRs | Low/Med | Announce it, land it when quiet, and tell contributors to run `make detekt-format` after rebasing |

## Open Questions

1. ~~Commit trailers~~ → resolved: `ticket: SDK-660 epic: SDK-1300`.
2. ~~`secring.asc.gpg`~~ → resolved: deleted by the owner.
3. Which `jsMain` packages count as the "JS facade" for P8? This is resolved in Task 5 from the current `@JsExport` locations, then confirmed with you. Task 5 allowlist: `jsMain/.../com/sap/ec/api/**`, `JSEngagementCloud.kt`, and the four exported types outside it (`WebNotificationSettings.kt`, `EmbeddedMessage.kt`, `WebPushNotificationData.kt`, jsHtml `CustomElements.kt`). Not enforced until typed analysis (Task 19); no custom rule for now (decision at Checkpoint 2).
4. ~~Should `composeApp` drop its build-wide `InternalSdkApi` opt-in?~~ → resolved: no. `composeApp` may use internal API, so P9 is off there.
5. ~~Do the 309 `Undocumented*` findings on `com.sap.ec.api` go into the baseline?~~ → resolved: yes, and they are burned down over time.

## Further recommendations (not in scope)

- `allWarningsAsErrors` for main compilations, once explicit-API warnings are burned down.
- `dependency-analysis-gradle-plugin` for unused or misdeclared dependencies.
- Retire the old Detekt attempt after PR 1 merges.
