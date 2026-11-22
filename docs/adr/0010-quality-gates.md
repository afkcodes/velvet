# 0010 Quality gates in the build

Status: Accepted (2026-11-22)

## Context
The owner's bar for the code is highly performant, clean, scalable, modular, extendable and
maintainable for years. Most code is written by agents, and rules that only live in documents
drift. The bar has to be checked by the build where it can be.

## Decision
`./gradlew check` enforces, for our modules (not `third_party/`):
- ktfmt formatting; detekt with the Compose rules and these thresholds: functions at most 40 lines
  (composables 80), cyclomatic complexity at most 10, nesting at most 4, at most 6 parameters
  (optional composable parameters excluded), files at most 400 lines.
- Kotlin and Android Lint warnings as errors; no lint or detekt baseline files.
- Kotlin explicit API mode in `:core:*` modules.
- A module-graph check in `build-logic`: no feature-to-feature dependency, no Android plugin in the
  pure JVM modules, only `:core:playback` depends on `:third_party`.
- Compose compiler stability reports; screen-level composables must be skippable.
- StrictMode (thread and VM policies) in debug builds.

Performance budgets are measured with macrobenchmarks on the Fire TV Stick for
performance-sensitive changes; a regression of more than 10% against the last recorded run needs a
fix or the owner's sign-off.

## Consequences
- Wired up with the Gradle skeleton in phase 2, in the `velvet.quality` convention plugin.
- No new library family: detekt, its Compose rules, ktfmt (through Spotless) and Roborazzi are
  already in the standards; the module-graph check is our own code in `build-logic`.
- A threshold is changed only through a new ADR, never by suppressing a finding to get green.
