# 0006 Hilt, Navigation 3, Room, DataStore and Tink

Status: Accepted (2026-11-22)

## Decision
- DI: Hilt with KSP (Google-recommended, integrates with ViewModels and Navigation 3).
- Navigation: Jetpack Navigation 3 with `@Serializable` keys; back handling through NavigationEvent.
- Persistence: Room for library, progress, add-ons, manifests and catalog cache; DataStore for
  preferences; secrets (AIOStreams link and login) encrypted with Tink-backed DataStore.
- Networking: OkHttp 5 + kotlinx.serialization (no Retrofit: add-on URLs are dynamic and routing is
  ours).
- Images: Coil 3; accent colours with androidx.palette.

## Consequences
Agents follow the `navigation-3` and `navigation-event` skills for patterns.
