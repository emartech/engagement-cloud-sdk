# Implementation Plan: Detekt quality gate for engagement-cloud-sdk

- **Worktree:** `../engagement-cloud-sdk-detekt`
- **Branch:** `chore/detekt-integration`, created from `dev` @ `b200124b`
- **Task list:** `tasks/todo.md`
- **Status:** approved. Phase 0 is in progress.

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
| D3 | Formatting uses Detekt's `ktlint-wrapper` rule set (`ktlint_official`) with `autoCorrect`. | One tool, one config, one report. |
| D4 | Max line length is 140, enforced by ktlint only. Detekt's `MaxLineLength` is off. | 140 is the `ktlint_official` default and matches `kotlin.code.style=official`. Keeping one rule avoids double reports. |
| D5 | Sample apps get a relaxed overlay, `detekt-samples.yml`, layered on the shared config. | They are demo code; correctness rules still apply. |
| D6 | One baseline per module at `config/detekt/baseline/<module>.xml`. CI fails only on new findings. A PR that grows a baseline requires a label. | It is predictable, reviewable, and needs no merge scripts. |
| D7 | **The single source of truth for principles is `detekt.yml`.** Every forbidden or customised entry carries a `reason:` that states the positive alternative. `AGENTS.md` points to the tool and does not restate the rules. | One-place edits. The finding message itself tells the agent the fix. |
| D8 | Express principles through configuration first (`Forbidden*` rules). Write in-repo custom rules only where configuration can't express the principle. | Custom rules cost upkeep across Detekt alphas. |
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

## Phases and PRs

| Phase | Tasks | PR | Exit |
|---|---|---|---|
| 0. Spike (risk-first) | 1–3 | none | Checkpoint 0: human go/fallback decision |
| 1. Tooling | 4–9 | PR 1 | `make detekt` green in all modules |
| 2. CI | 10–11 | PR 2 | A violation fails the PR and shows an annotation |
| 3. Formatting | 12 | PR 3 | One whitespace-only commit, ignored in blame |
| 4. Agent and developer feedback loop | 13–15 | PR 4 | Agents get findings on save and commit |
| 5. Custom rules and typed analysis | 16–19 | PR 5+ | P1–P10 enforced |
| 6. Burn-down visibility | 20 | PR 6 | Nightly baseline metrics |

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
3. Which `jsMain` packages count as the "JS facade" for P8? This is resolved in Task 5 from the current `@JsExport` locations, then confirmed with you.

## Further recommendations (not in scope)

- `allWarningsAsErrors` for main compilations, once explicit-API warnings are burned down.
- `dependency-analysis-gradle-plugin` for unused or misdeclared dependencies.
- Retire the old Detekt attempt after PR 2 merges.
