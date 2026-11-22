# 0005 Module structure and convention plugins

Status: Accepted (2026-11-22)

## Context
Two form factors, a JVM-testable protocol client, a vendored native player and agents working in
parallel all benefit from clear boundaries and fast, isolated builds.

## Decision
Modules as listed in `docs/ARCHITECTURE.md`: `:app`, eight `:feature:*` modules, `:core:*`
(model, common, network, addons, database, datastore, data, playback, designsystem, ui,
navigation, testing), `:third_party:*`, `:benchmark`. Build configuration lives in `build-logic/`
convention plugins; versions only in `gradle/libs.versions.toml`. Gradle configuration cache and
build cache on.

## Consequences
- Features can't depend on each other; navigation goes through `:core:navigation` keys.
- New modules need an ADR.
