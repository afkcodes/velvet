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
  (parameters with defaults excluded), files at most 400 lines.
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

## Update (2026-11-22, phase 2 M1)
- detekt 2.0.0-alpha.6 with Compose rules 0.6.8: the versions built for Kotlin 2.4 (detekt 1.23.8
  targets Kotlin 2.0). Build tooling only; move to detekt 2.0 stable when it ships.
- detekt can't set a separate limit for composables or a file-length limit, so build-logic's
  `checkSourceLimits` enforces files at most 400 lines and composables at most 80.
- Lint's version-update checks (`GradleDependency`, `NewerVersionAvailable`,
  `AndroidGradlePluginVersion`) are off: versions move in the monthly update pass, and these checks
  would otherwise fail the build whenever an upstream release appears.
