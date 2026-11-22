# Engineering standards

These rules apply to every change, by a person or an agent. `./gradlew check` enforces most of
them; the rest are checked in review against the checklist at the end. When a rule and one of
Google's Android skills (installed globally, listed in `tools/google-skills.txt`) disagree, this
file wins only where it says so explicitly (see "Deliberate departures").

## Toolchain (pinned to match the forked playback modules)

| Item | Version | Why |
| --- | --- | --- |
| JDK | 17 | AGP 9 minimum; the owner's machine has 17 |
| Gradle / AGP | wrapper / 9.4.1 | Same AGP as AIOStreams' Android build |
| Kotlin | 2.4.21 (K2, KSP2) | Same as the fork |
| compileSdk / targetSdk / minSdk | 37 (minor 2) / 36 / 28 | Fork's compile and target; min 28 = Fire OS 7 |
| NDK | 30.0.16248370 | Needed by the fork's Rust and native libraries |
| ABIs | `armeabi-v7a` (Fire TV sticks), `arm64-v8a` (phones, Shield), `x86_64` (emulator) | One APK per ABI |

Library versions live only in `gradle/libs.versions.toml`. Bumping AGP, Kotlin, the SDK levels or
the NDK needs an ADR, because the fork must move with them.

## Kotlin

- Format with ktfmt (kotlinlang style, 4-space indent, 120 columns) through Spotless. Never
  hand-format against it.
- `val` over `var`; immutable data classes; `kotlinx.collections.immutable` for lists in UI state.
- No `!!`. No `lateinit` outside DI and tests. No platform types escaping Java interop.
- Visibility: `internal` by default inside a module; `public` only for the module's API.
- Prefer sealed interfaces and exhaustive `when` for states and errors. No boolean flags that
  combine into impossible states.
- Small functions, early returns, names that say what and why. Comments explain why, never what.
- No `TODO` without an issue reference. No commented-out code. No unused code.

## Coroutines and Flow

- Inject dispatchers (`@IoDispatcher`, `@DefaultDispatcher`); never hard-code `Dispatchers.IO` in
  classes. Main-safe suspend functions: callers never switch threads for you.
- Scope work to a lifecycle: `viewModelScope`, a repository-owned scope injected via DI, or the
  player service. No `GlobalScope`, no `runBlocking` outside tests.
- Every network call has a timeout. Parallel add-on requests use `async` inside `coroutineScope`
  with a per-add-on timeout, and return partial results.
- Always rethrow `CancellationException`. `runCatching` around suspend calls is forbidden.
- Screen state: `StateFlow` built with `stateIn(viewModelScope, WhileSubscribed(5_000), initial)`.
  Collect in Compose with `collectAsStateWithLifecycle()`.

## Errors and logging

- Data sources may throw; repositories catch at the boundary and return `Outcome<T>` with a typed
  `DomainError` (network, timeout, add-on error, not found, unauthorized, parse).
- Every screen has explicit loading, empty, error and partial states, each with copy that says
  what happened and what the user can do.
- Log through the `Logger` facade only. Never log secrets: manifest URLs (they embed
  configuration), AIOStreams credentials, debrid or Usenet keys, Tailscale addresses. The
  network logger redacts path segments after the add-on host.
- No crash reporters, analytics or telemetry services. Diagnostics stay on the device.

## Jetpack Compose (shared)

- Composables are stateless: state in, lambdas out. Hoist state to the ViewModel; keep only
  ephemeral UI state (`remember`, `rememberSaveable`) in composables.
- Signature order: required data, `modifier: Modifier = Modifier`, optional params, trailing
  content lambda. The `modifier` is applied to the root element only.
- `UiState` classes are `@Immutable`; lambdas passed to lists are stable (method references or
  remembered).
- Lazy lists always pass `key` and `contentType`. No work in composition: no sorting, filtering,
  date formatting or palette extraction inside a composable body; that belongs in the ViewModel.
- Use `derivedStateOf` for values computed from fast-changing state; read scroll or animation
  state in lambdas (`graphicsLayer { }`, `offset { }`) so changes skip recomposition.
- Every component has `@Preview`s for TV (960x540 dp) and phone (412x915 dp) where it applies,
  using sample data from `:core:testing` or `PreviewParameterProvider`.
- Follow the `jetpack-compose-performance` skill when writing or reviewing anything in a list,
  animation or focus effect.

## TV (Compose for TV)

- Use `androidx.tv.material3` primitives (`Surface`, `Card`, `Button`) for anything focusable on
  TV: they bring D-pad focus, click and long-press handling. Never mobile `material3` on TV.
- Visuals come from Velvet: no focus borders. Focus is scale plus light, provided by the
  design system's `FocusStyle` (Projector, Loupe or Depth); set `border` to none and pass Velvet's
  scale and glow.
- Every `LazyRow` and grid gets `Modifier.focusRestorer()`. Initial focus is requested explicitly
  per screen. No focus traps: every screen is fully reachable with the four arrows, OK, long-press
  OK and Back, and Back always leaves the screen.
- Overscan-safe padding (48 dp horizontal, 24 dp vertical at the root); long text constrained to
  600 dp.
- A focused card grows away from the row's pinned edge and never overlaps headings, labels or
  neighbours. Glows and shadows are never clipped by a container.
- Interactions are tested with key events (`performKeyInput { pressKey(Key.DirectionRight) }`),
  not touch.

## Phone

- Edge-to-edge with correct insets (`edge-to-edge` skill). Touch targets at least 48 dp.
- Adapts to tablets and foldables with window size classes (`adaptive` skill); no fixed widths.
- The stream picker is a bottom sheet; the player rotates to landscape.

## Design system

- Colours, type, shapes, spacing, motion and icons come only from `:core:designsystem`. No raw
  hex colours, `dp` literals for spacing, font files or icon imports in feature modules.
- Icons: Phosphor, outline at rest and fill when the element is focused, selected, current or on;
  transport and status icons are always fill.
- Buttons are pills; icon-only buttons are circles. Cards and rows use the 12 dp radius.
- Fog glass only where text or controls sit on artwork or video. On API 30 and below (Fire OS),
  use the pre-blurred artwork fallback, never a live blur.
- Text contrast: at least 4.5:1 for body text and 3:1 for large text and icons, in every state,
  including dimmed ones.
- `design/DESIGN.md` and the prototype are the source of truth for layout; deviations need the
  owner's approval and a note in `DESIGN.md`.

## Testing

Fakes before mocks; MockK only where a fake is impossible. JUnit4 throughout.

| Layer | What | Tooling | Required |
| --- | --- | --- | --- |
| `:core:addons`, `:core:network`, `:core:common` | Protocol parsing, routing, merging, redaction | JUnit4 on the JVM, recorded JSON fixtures, MockWebServer | Every public function; every bug gets a failing test first |
| Repositories | Caching, error mapping, partial results | JUnit4, fakes, in-memory Room (Robolectric) | Every repository |
| ViewModels | State transitions for every event | JUnit4, Turbine, `StandardTestDispatcher` | Every ViewModel |
| Composables | Screen states (loading, empty, error, full) on TV and phone | Roborazzi on Robolectric (TV qualifier `television`, 960x540 dp; phone 412x915 dp) | Every screen and design-system component |
| TV interaction | D-pad journeys: focus order, restore, long-press, Back | Compose UI test on Robolectric with key events | Every screen |
| Performance | Cold start, row scroll, focus moves, player start | Macrobenchmark on a Fire TV Stick (release build, R8, baseline profile) | Before each release |

- Screenshot baselines are recorded deliberately (`./gradlew recordRoborazziDebug`) and reviewed
  as images in the PR; never re-record to make a failing test pass without looking.
- Tests are deterministic: no real network, no sleeps, injected clocks and dispatchers.

## Performance budgets (reference device: Fire TV Stick, `armeabi-v7a`)

| Metric | Budget |
| --- | --- |
| Cold start to first frame (TTID) | at most 1.5 s |
| Home usable with cached rows (TTFD) | at most 2.5 s |
| Focus move in a row | p90 frame at most 16 ms, no frame over 33 ms |
| Stream list shown after opening the picker (cached) | at most 300 ms |
| Playback start (TorBox or Usenet, cached) | at most 3 s to first frame |
| APK size per ABI | track and justify any increase over 5 MB |

Release builds use R8 and baseline profiles. Never measure a debuggable build.

## Security and privacy

- Secrets are stored encrypted (Tink) and never in plain preferences, logs, screenshots or bug
  reports. The owner's `.env`, `proton.env`, keystores and `local.properties` are never read or
  committed by agents.
- Network security config: HTTPS only, except hosts the owner explicitly adds as local.
- Minimal exported components; validate every incoming intent (`android-intent-security`,
  `android-permissions-security` skills).
- No third-party SDKs that phone home.

## Dependencies

- Add only what the platform, Kotlin or an existing dependency can't do. Each addition is a
  reviewed change to `gradle/libs.versions.toml` with a one-line reason in the PR.
- Prefer AndroidX and Google libraries; then well-maintained, permissively licensed ones.
- AGPL code exists only in `third_party/aiostreams-playback/`. The app is private: never publish
  a build or the source without complying with AGPL-3.0.

## Git and reviews

- Trunk-based on `main`: short-lived branches named `feat/…`, `fix/…`, `chore/…`, `docs/…`.
- Conventional Commits (`feat(streams): rank ready releases first`). One logical change per
  commit; squash-merge.
- Agents never commit or push unless the owner asks.
- Every PR states what changed, why, how it was verified (commands, screenshots, devices) and
  what was not verified.

## Documentation

- `docs/ARCHITECTURE.md` stays true: update it in the same change that alters a module, layer or
  data flow.
- Decisions go in `docs/adr/NNNN-title.md` (context, decision, consequences). Superseded ADRs are
  marked, never deleted.
- KDoc on the public API of `core` modules; not on internal or obvious code.

## Deliberate departures from Google's skills

| Skill says | We do | Why |
| --- | --- | --- |
| Compose Preview Screenshot Testing | Roborazzi on Robolectric | Its test-suite setup needs AGP 9.5 alpha; we pin AGP 9.4.1 with the fork. Revisit when 9.5 is stable |
| `CardDefaults.scale(focusedScale = 1.1f)` and standard TV focus | Velvet `FocusStyle` (scale + glow, no border) on top of tv-material `Card`/`Surface` | The owner's design: no focus borders, focus as light |
| No `AndroidView` in Compose screens | Allowed only inside `:core:playback` for the fork's mpv surface | libmpv renders to a `SurfaceView`; features still see only Compose |

## Definition of done

1. `./gradlew spotlessApply check` passes (format, Android Lint, detekt with Compose rules, unit and
   screenshot tests).
2. New logic has tests; a fixed bug has the test that would have caught it.
3. UI changes: screenshots for TV and phone states reviewed; D-pad journey tested; matches
   `design/DESIGN.md`.
4. No new warnings; no suppressed lint or detekt rule without a comment saying why.
5. Docs and ADRs updated if a decision or structure changed.
6. The change summary lists what was verified and what was not.

## Review checklist

- Does the change respect the layer and module rules in `docs/ARCHITECTURE.md`?
- Are loading, empty, error and partial states handled and shown?
- Any secret that could reach a log, URL, screenshot or crash?
- Any new dependency, permission, exported component or network host? Justified?
- TV: reachable by D-pad, focus restored, Back works, nothing clipped or overlapping?
- Performance: any work in composition, unkeyed lazy item, or recomposition from fast-changing
  state?
- Tests: meaningful assertions, deterministic, fakes over mocks?
