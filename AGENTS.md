# engagement-cloud-sdk

## Kotlin changes: Detekt

- When your change is complete: `make detekt-format-files FILES="<paths>"`, then `make detekt-files FILES="<paths>"` on the same files; fix what remains and re-run only after further changes. Run `make detekt` once before handing over. None of them needs a `.env`.
- Findings name their rule; for the project's own rules the message also states the fix. Rules and reasons live in `config/detekt/detekt.yml`.
- Reports: `<module>/build/reports/detekt/detekt.md`, or `files.md` after `make detekt-files`.
- Resolve findings in code. A `@Suppress` or a baseline entry needs a reason the reviewer accepts, written next to it or in the PR description.
- The baselines in `config/detekt/baseline/` hold findings that predate Detekt. They grow only when the person you work for accepts a finding, or when renamed or moved code already had baselined findings: then run `make detekt-baseline`, commit the baseline files, and state why in the PR.
- A growing baseline fails the `Detekt baseline must not grow` check until a reviewer adds the label `detekt-baseline-update`.
- Rule and build changes (`config/detekt/`, `build-logic/`) go to sdk-team review: propose them instead of editing the rules to get a change through.
- Humans: `make install-hooks` runs `detekt-files` on staged Kotlin files before each commit (`SKIP_DETEKT=1` skips once). `make detekt-format` formats all modules.
