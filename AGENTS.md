# AGENTS.md

## Kotlin changes: Detekt

- While editing, run `make detekt-files FILES="<paths>"` on the files you changed. Before finishing, run `make detekt`. Neither needs a `.env`.
- Each finding's message states the fix; the rules and their reasons live in `config/detekt/detekt.yml`.
- Full reports: `<module>/build/reports/detekt/detekt.md`, or `files.md` after `make detekt-files`.
- Resolve findings in code. The baselines in `config/detekt/baseline/` hold findings that predate Detekt.
- A baseline grows only for an accepted finding (a false positive, or legacy code the change leaves alone) or for renamed or moved code that already had baselined findings. Then run `make detekt-baseline`, commit the baseline files, and say why in the PR description.
- A growing baseline fails the `Detekt baseline must not grow` check until a reviewer adds the label `detekt-baseline-update`. The reviewer adds it, not the author.
