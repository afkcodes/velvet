# Architecture

Velvet is one Android app (one APK) with a TV layout and a phone layout, written in Kotlin with
Jetpack Compose. It has no server of its own: it talks to AIOStreams on the owner's home server and
to any other Stremio add-on by HTTP. Playback is Velvet's own engine on Media3, with native
libraries where Media3 stops (ADR 0011).

Read this before adding a module, a class that crosses layers, or a dependency. Decisions and their
reasons are in `docs/adr/`; the visual spec is `design/DESIGN.md`.

## System context

```
Fire TV / phone (Velvet)
  ├─ HTTPS over Tailscale ─► AIOStreams (home server) ─► Usenet, indexers, TorBox, torrent add-ons
  │                                                    └─ blocked lookups via ProtonVPN (gluetun)
  ├─ HTTPS ─► other Stremio add-ons (Cinemeta, OpenSubtitles, …)
  └─ HTTPS ─► TorBox / Easynews (video plays direct)
```

Infrastructure lives in `infra/` (compose, env examples, `netcheck.py`). The app never assumes a
specific add-on except AIOStreams' Search API, which is optional.

## Layers

Google's recommended architecture, strictly one direction:

```
UI (Compose)  →  ViewModel  →  Repository  →  Data source (network, Room, DataStore, player engine)
     ▲               │
     └── UiState ◄───┘   (one immutable StateFlow per screen; events go in as function calls)
```

- **UI layer**: stateless composables that render a `UiState` and call `onX` lambdas. No repository,
  network, database or player calls from composables. TV and phone layouts are separate composables
  over the same ViewModel and `UiState`.
- **ViewModel**: owns screen state, combines repository flows, exposes `StateFlow<UiState>`
  (`stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)`), and one-off effects
  as part of state (consumed and cleared), not as channels the UI can miss.
- **Domain logic**: lives in repositories or small pure functions in `core` modules. A use-case
  class is added only when the same logic is needed by two ViewModels.
- **Data layer**: repositories are the single source of truth. Remote data is cached in Room and
  exposed as `Flow`; screens render cached data first, then refresh.

## Modules

| Module | Kind | Owns | May depend on |
| --- | --- | --- | --- |
| `:app` | Android app | `Application`, `MainActivity`, Hilt root, form-factor switch, Nav3 hosts, baseline profile consumer | everything below |
| `:feature:home` `:feature:detail` `:feature:streams` `:feature:player` `:feature:search` `:feature:library` `:feature:settings` `:feature:setup` | Android library | One screen family each: ViewModel, `ui/tv/`, `ui/phone/`, previews, screenshot tests | `:core:*` (never another feature) |
| `:core:navigation` | Android library | `@Serializable` Nav3 keys for every destination, shared nav helpers | `:core:model` |
| `:core:designsystem` | Android library | Velvet tokens (colour, type, shape, motion), Phosphor icons (outline + fill), focus styles, fog glass, base components for TV and phone | nothing app-specific |
| `:core:ui` | Android library | Components that know domain models: poster and episode cards, release rows, quality tiers, bitrate bar | `:core:designsystem`, `:core:model` |
| `:core:data` | Android library | Repositories (catalogs, meta, streams, library, progress, add-ons, settings), sync, connectivity and home-network detection | `:core:addons`, `:core:database`, `:core:datastore`, `:core:network`, `:core:model`, `:core:common` |
| `:core:addons` | JVM library | `AddonClient` (manifest, catalog, meta, streams, subtitles; parallel stream fan-out), manifest routing (`serving`), stream filtering, `AiostreamsSearchClient`; protocol DTOs are internal | `:core:network`, `:core:model`, `:core:common` |
| `:core:network` | JVM library | `createHttpClient` (the one OkHttp client), `HttpFetcher` (JSON GET, every failure mapped to `DomainError` in one place), `velvetJson`, URL redaction (Tailscale hosts print as `tailnet`) | `:core:common` |
| `:core:database` | Android library | Room database, DAOs, entities, migrations | `:core:model` |
| `:core:datastore` | Android library | Preferences and encrypted secrets (DataStore + Tink) | `:core:model` |
| `:core:playback` | Android library | `PlayerController` API and Velvet's Media3 engine: device capabilities (HDR, Dolby Vision, passthrough), frame-rate matching, MediaSession, `PlayerSurface` | Media3, `:core:model`, `:core:common` |
| `:core:model` | JVM library | Plain data types shared everywhere: add-on manifest, meta, streams, Search API results, and the secret-carrying `AddonUrl` and `AiostreamsAccount` (their `toString` prints nothing; hosts can identify the owner's network) | nothing |
| `:core:common` | JVM library | `Outcome` and `DomainError`, the `Logger` facade, dispatcher qualifiers | nothing |
| `:core:testing` | Android library | Fakes, fixtures (recorded add-on responses), test dispatchers and rules | the modules it fakes |
| `:benchmark` | test | Macrobenchmarks and the baseline profile generator | `:app` |
| `build-logic/` | included build | Convention plugins: `velvet.android.application`, `velvet.android.library`, `velvet.android.feature`, `velvet.compose`, `velvet.jvm.library`, `velvet.serialization`, `velvet.hilt`, `velvet.room`, `velvet.quality` | — |

Rules:

- `:core:model`, `:core:common`, `:core:network` and `:core:addons` are pure JVM: no Android types,
  so their tests run on the JVM without Robolectric.
- Features never depend on each other; they navigate with keys from `:core:navigation`.
- Only `:core:playback` imports Media3 or the native player modules; features and the rest of core
  see the `PlayerController` API only. Native modules (libdovi, libass, FFmpeg, libmpv) arrive in
  phase 4, each with its own ADR.
- New modules need an ADR; new dependencies go through `gradle/libs.versions.toml` only.

## Form factors

One APK. At start, `MainActivity` reads `UiModeManager` (and `FEATURE_LEANBACK`) once and hosts
either `TvApp` or `PhoneApp`. Both share ViewModels, repositories and navigation keys; each feature
provides `ui/tv/` and `ui/phone/` composables. TV is D-pad first: every action works with the arrows,
OK, long-press OK and Back. The phone is touch first and adapts to tablets through window size
classes.

## Navigation

Jetpack Navigation 3. Destinations are `@Serializable` keys in `:core:navigation`; the back stack is
app-owned state. TV and phone have their own `NavDisplay` with their own scenes (the phone stream
picker is a bottom sheet scene; on TV it is a full screen). Back is handled with the NavigationEvent
library. See the `navigation-3` and `navigation-event` skills.

## Data flow examples

- **Home**: `HomeViewModel` combines `LibraryRepository.continueWatching()` and
  `CatalogRepository.rows(homeConfig)`. `CatalogRepository` calls `AddonClient.catalog` for the add-on
  and catalog each row was configured with, in parallel with per-add-on timeouts, caches in Room, and
  emits rows as they arrive.
- **Play**: `StreamsViewModel` gets `StreamRepository.streams(videoId)`, which collects
  `AddonClient.streamsFromAddons` (routed with `serving`, in parallel, a snapshot per answering
  add-on, AIOStreams first, other add-ons below) and merges in `AiostreamsSearchClient` details. The
  ViewModel groups the releases into quality tiers and annotates each with `DeviceCapabilities`
  (what this TV will do with it). Choosing a release hands a `PlaybackRequest` to
  `PlayerController`; progress is written locally and synced to AIOStreams' Jellyfin-compatible
  server.
- **Auto-next**: the next episode's stream with the same `behaviorHints.bingeGroup` is resolved
  before the credits; without a match the picker opens instead.

## Cross-cutting

| Concern | Decision |
| --- | --- |
| DI | Hilt, with KSP. Constructor injection everywhere; modules per core library |
| Concurrency | Coroutines and Flow. Dispatchers are injected (`@IoDispatcher`, `@DefaultDispatcher`); no `GlobalScope`; every network call has a timeout |
| Errors | Data sources throw at the edges; repositories map to `Outcome<T>` with typed `DomainError`; ViewModels turn errors into explicit `UiState` states. `CancellationException` is always rethrown |
| Networking | OkHttp 5 + kotlinx.serialization. One client, per-host timeouts, a redacting logger (manifest URLs carry configuration secrets) |
| Persistence | Room for library, progress, add-ons, manifests and catalog cache; DataStore for preferences; secrets (AIOStreams link and login) encrypted with Tink |
| Images | Coil 3 with explicit sizes; artwork accent colours from androidx.palette, cached per title |
| Playback | `PlayerController` interface in `:core:playback`; Velvet's own Media3 ExoPlayer engine (hardware Dolby Vision and HDR, passthrough, tunneling, frame-rate matching, MediaSession); profile 7 conversion, libass and an mpv fallback as our own native modules in phase 4 |
| Logging | `Logger` facade in `:core:common`; no third-party crash or analytics services; secrets never logged |
| Security | Minimal exported components; validated intents; no cleartext traffic except hosts the owner adds; see the security skills |

## Open items

- The TV setup page (a small LAN HTTP server on the TV for pasting links from the phone): library
  choice pending, ADR required.
- Focus style: Projector, Loupe or Depth (prototype); the design system implements the chosen one
  behind one `FocusStyle` interface so switching is cheap.
