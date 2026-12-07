# Engineering standards

These rules apply to every change, by a person or an agent. `./gradlew check` enforces most of
them; the rest are checked in review against the checklist at the end. When a rule and one of
Google's Android skills (installed globally, listed in `tools/google-skills.txt`) disagree, this
file wins only where it says so explicitly (see "Deliberate departures").

## Quality bar

Velvet's code must be highly performant, clean, scalable, modular, extendable and maintainable for
years. Each of these has a concrete meaning here and a gate that checks it. When two pull against
each other, choose the simpler design that keeps the module seams intact.

### Performant

- The main thread only renders. No disk, network, JSON parsing, image decoding, palette extraction
  or sorting on it; StrictMode catches violations in debug builds.
- `Application.onCreate` builds the DI graph and installs the system tracer, nothing else; everything else starts
  lazily.
- Compose: screen-level composables are skippable (no unstable parameters), lazy items have keys
  and content types, fast-changing values are read in layout or draw lambdas, and nothing allocates
  inside animation or draw code.
- Images are decoded at display size; one OkHttp client with caching and connection reuse.
- A television's GPU fills pixels slowly (a 1080p Android 9 TV spent 19 ms a frame on Home when it painted the screen
  five times over), and every frame repaints the whole window. So on a full-screen surface: nothing is painted under
  an opaque picture; shades over art are one `artShades` pass over only what they darken; a picture fades by being
  painted at an alpha (`HeroArt`'s `alpha`), never under `graphicsLayer { alpha }` with the default compositing,
  which the platform draws through an offscreen buffer as large as the content; words and other parts that do not
  overlap fade with `CompositingStrategy.ModulateAlpha`. Below Android 12 a screen-filling picture and its shades are
  baked off the main thread into one opaque bitmap in graphics memory (`rememberBakedBackdrop`, once focus has rested
  on a title, the latest few kept), so TV Home at rest paints the screen once; the window's background costs nothing
  (the GPU makes a whole-screen fill of one colour the frame's clear). A TV's backdrops are made at the size
  `backdropPixels` decides, the one place for it, by what the device can do and not its Android version: on a lean
  one (32-bit only, low on memory, or under 2.5 GB) 1280 x 720 of a 1080p screen, drawn scaled. A screen that changes
  this keeps a `frameCost()` test (`HomeTvFrameCostTest`): screens of pixels painted per frame, full-screen draws,
  clears and buffers.
- A television's GPU is slow at each draw as much as at each pixel, and its CPU at words it has not seen. So no clip per
  card: a TV card's picture comes cut to its corners, with its shade and hairline, where it is decoded
  (`rememberCardArtwork`), and `TvCard` draws it in one draw (a path clip per card cost the 2018 Sony 2.4 ms of a
  frame's 7.3 on its RenderThread); nothing is drawn that the screen does not show (a row laid out past its foot); and
  words that change in one frame (TV Home's hero) are laid out and drawn into a picture off the main thread
  (`TextPreparer`), so that frame only draws them.
- *Gates:* Compose compiler stability reports in `check`; the budgets below, measured with
  macrobenchmarks on the Fire TV Stick for every performance-sensitive change; a regression of
  more than 10% against the last recorded run needs a fix or the owner's sign-off.

### Clean

- One way to do each thing: one state pattern, one error model, one navigation pattern, one way to
  load data. Copy the closest existing pattern; if a new one is needed, change this document first.
- Small units with one job: functions at most 40 lines (composables 80), cyclomatic complexity at
  most 10, nesting at most 4, at most 6 parameters (parameters with defaults excluded),
  files at most 400 lines.
- Names say what and why; comments say why; no dead code, commented-out code or untracked `TODO`.
- *Gates:* ktfmt; detekt with these thresholds and the Compose rules; Kotlin and Lint warnings are
  errors; no lint or detekt baseline files to hide existing problems.

### Scalable

- Data: catalogs and the library load incrementally (the add-on `skip` paging), never whole into
  memory; Room queries are indexed and run off the main thread; lists of hundreds of releases stay
  smooth.
- Sources: any number of add-ons run in parallel with a concurrency limit and a timeout each; one
  slow or broken add-on never blocks or breaks the others.
- Code: a new screen is a new feature module from the convention plugin, touching only its own
  module, `:core:navigation` and the nav hosts in `:app`. The build stays fast as modules grow
  (configuration cache, build cache, `implementation` over `api`).

### Modular

- Dependencies point inward: features → core → model. Core never knows a feature; features never
  know each other; only `:core:playback` sees Media3 and the native player modules.
- Each module exposes a small, deliberate API; everything else is `internal`.
- *Gates:* Kotlin explicit API mode in core modules; a module-graph check in `build-logic` (run by
  `check`) fails the build on a forbidden dependency.

### Extendable

- Extension comes from seams at real boundaries, not speculative abstraction (AGENTS.md rule 9).
  The planned seams: add-on sources (any manifest), `PlayerController` engines (ExoPlayer, mpv),
  and repositories (swapped for fakes in tests). TV focus is one treatment (ADR 0020), not a seam.
- Closed sets are sealed types (UI states, errors, tiers); open sets are interfaces. A new interface
  needs a second implementation or a test fake that exists today.
- Adding a variant means adding a class, not editing a `when` scattered across modules.

### Maintainable for the long run

- Tests pin behaviour, so refactoring is safe: a refactor that isn't a behaviour change doesn't
  change tests.
- Dependencies are kept current: a monthly update pass through `gradle/libs.versions.toml`, on the
  latest stable releases. No abandoned libraries.
- Native libraries are built from pinned upstream sources by script and never patched by hand;
  Velvet's own code wraps them behind `:core:playback`.
- Deprecations are fixed when they appear (warnings are errors). Docs and ADRs change in the same
  commit as the code they describe.
- A change that makes code harder to understand simplifies it in the same change.

## Picture and sound quality

AGENTS.md rule 11: Velvet never lowers the quality of what it plays. Each processing step in the player's path is held to
these checks, in review and in its tests:

- **No clipping.** No sample at or over full scale comes out of Velvet's processing: anything that can add level goes
  through the -1 dBFS look-ahead limiter, and its tests feed full-scale signals (every channel, alone and together, a
  burst after silence) and assert nothing comes out over the ceiling.
- **Off is bit-exact.** With the viewer's processing off (night mode, dialogue boost), the samples come out as they went
  in, bit for bit, at most delayed; a test compares raw bits.
- **Float from the decoder to the output.** Decoded sound reaches the output as float: FFmpeg and the device's Codec2
  decoders are asked for float (one that computes float gives its own), every PCM encoding is read into float exactly,
  and nothing rounds it to 16 bits on the way. An OMX decoder isn't asked: it gives 16 bits, and the platform's float
  from it is those bits widened, behind a converter Android 9 crashes in. A value over full scale (a lossy decoder's
  overshoot) is never clamped before the limiter, which brings it to -1 dBFS.
- **Multichannel keeps its route.** A format change must never cost multichannel its direct route to the device:
  for more than two channels the output opens in the first encoding a direct route takes (float, 32-, 24-, then
  16-bit), float only when none does. Quantizing to an integer encoding is the last step, with TPDF dither, and only
  where the sample isn't already exact at that depth, so a source of that depth with nothing done to it is bit-exact.
- **No time shift.** A step that looks ahead holds frames back but plays each in its own time: the position the sink
  reports is the film's time of the frame playing, as without the step, and the frames held come out at the end of the
  stream and before a new configuration; a test compares positions and counts frames in and out.
- **No needless resampling.** Velvet never changes the sample rate; the decoder's rate goes to the output.
- **No scaling of the video beyond what the fit asks.** The picture is drawn at the size the chosen fit gives it, and no
  Velvet step scales, crops or converts it otherwise.
- **Measured on the device.** An audio or video change is measured on a real device (the POCO, the Fire TV) with the
  same capture before it is called done; the PR states the numbers.

## Toolchain (latest stable, ADR 0011)

| Item | Version | Why |
| --- | --- | --- |
| JDK | 17 | AGP 9 minimum; the owner's machine has 17 |
| Gradle / AGP | 9.9.2 (wrapper) / 9.5.2 | Latest stable |
| Kotlin | 2.4.21 (K2), KSP 2.3.14 | Latest stable |
| compileSdk / targetSdk / minSdk | 37.2 / 37 / 28 | Latest platform (Compose needs 37.1+ to compile); min 28 = Fire OS 7 |
| NDK | r29 (29.0.14206865), latest stable | Only for the build scripts in `third_party/` (FFmpeg and libdovi now); the app's build uses their committed AARs and needs none |
| Rust | 1.99.1 with cargo-ndk, latest stable | Only for `third_party/libdovi/build.sh`, which refuses another version; the app's build needs none |
| ABIs | `armeabi-v7a` (Fire TV sticks), `arm64-v8a` (phones, Shield) | One APK per ABI; testing is on real devices only |

Library versions live only in `gradle/libs.versions.toml`. Bumping AGP, Kotlin or the SDK levels is
a change of its own, verified on the Fire TV.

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
- Visuals come from Velvet: focus is the design system's one treatment (ADR 0020, amended 2026-12-07), never
  tv-material's: set its `border`, `glow` and `scale` to none and use Velvet's components (`TvPillButton`,
  `TvCircleButton`, `TvListRow`, `TvFocusRow`, `TvCard`, …), which grow, fill with the exact accent (controls) or turn
  their words the exact accent (cards, rich rows) and glow with the title's colour (`ProvideTitleTint`) in draw, so
  moving focus recomposes nothing. Words inside a focusable row take its `TvRowInks`, a card's name its
  `TvCardScope.nameInk`.
- Every `LazyRow` and grid gets `Modifier.focusRestorer()`. Initial focus is requested explicitly
  per screen. No focus traps: every screen is fully reachable with the four arrows, OK, long-press
  OK and Back, and Back always leaves the screen.
- Overscan-safe padding (48 dp horizontal, 24 dp vertical at the root); long text constrained to
  600 dp.
- A focused card grows about the middle of its width and 40 % of its height (the mock's `transform-origin`) and
  never overlaps headings, labels or neighbours. Glows, lights and shadows are never clipped by a container: rows and
  screens leave `CardLightReach` around cards.
- Interactions are tested with key events (`performKeyInput { pressKey(Key.DirectionRight) }`),
  not touch.

## Motion and navigation transitions

- Shared-element transitions wherever an element persists between screens; enter and exit curves and durations from `VelvetMotion`;
  predictive back on the phone scrubs the transition.
- No frame dropped at 120 Hz on the POCO during a transition: destination data comes from the cache before
  navigating, images reuse their memory-cache key, animated values are read only in layout, draw or
  graphics-layer lambdas. Verify with `adb shell dumpsys gfxinfo` on the device and report the numbers.

## Phone

- Edge-to-edge with correct insets (`edge-to-edge` skill). Touch targets at least 48 dp.
- Adapts to tablets and foldables with window size classes (`adaptive` skill); no fixed widths.
- A title's sources are a bottom sheet (on TV a side panel); the player rotates to landscape.

## Design system

- Colours, type, shapes, spacing, motion and icons come only from `:core:designsystem`. No raw
  hex colours, `dp` literals for spacing, font files or icon imports in feature modules.
- Tokens are Hanji's (ADR 0020): the paper (Ink or Charcoal; Paper was removed on 2026-12-08) and the
  accent come from the user's settings through `VelvetTheme`; nothing hard-codes either. The accent marks only TV focus, what
  is chosen and progress; status keeps its own colours with every accent.
- Icons: Hanji's, through one icon API (`VelvetIcon` drawing a `VelvetGlyph`), the outline glyph at rest
  and the solid glyph when active (current, saved, pressed, focused); Play, Pause and the marks that state
  a fact (star, bolt, watched) always solid; the 10-second jumps outline at rest, as the player mocks draw
  them. The one exception is the active Search, whose solid is a filled disc: it is the outline drawn 1.35
  times as thick. The path data is generated from a pinned hanji-web commit by
  `tools/generate-hanji-icons.py`, never hand-copied; a new glyph is a `VelvetGlyph` entry and a run of
  the script. Velvet's own marks (the Velvet mark, the TMDB logo) stay as they are.
- Buttons are pills; icon-only buttons are circles. Art uses Hanji's small radius.
- TV focus (ADR 0020, amended 2026-12-07): no ring. A control grows and fills with the exact accent (no mix, no
  alpha), its words and glyphs in the scheme's `onAccentFocus`, under a glow of the title's colour where it has one
  (picked off the main thread, cached); a card or a row of rich content does not fill: it grows (a rich row onto the
  lighter `focusSurface`) and its name or main words turn the exact accent. What is chosen and not focused keeps its
  accent-soft fill, so focus and chosen differ.
- No frost or live blur. Over a picture, controls carry their own dark fill; no outlined text.
- Text contrast: at least 4.5:1 for body text and 3:1 for large text and icons, in every state,
  including dimmed ones.
- Build to the owner's approved mocks (`docs/design/hanji/`) and measure the result on the Sony TV and
  the POCO (within 1 dp); change the look only on the owner's direction.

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
| Sources shown after opening the sheet (cached) | at most 300 ms |
| Playback start (TorBox or Usenet, cached) | at most 3 s to first frame |
| APK size per ABI | track and justify any increase over 5 MB |

Release builds use R8 and baseline profiles. Never measure a debuggable build.

### Measuring with the profile variant

The `profile` build type (convention plugin `velvet.android.application`) is the release build with a
different identity: R8 and shrinking, not debuggable, `profileable` (so `dumpsys gfxinfo` and Perfetto
work), package `codes.afk.velvet.profile`, label "Velvet Profile", signed with the debug key and never
shipped. It installs beside the owner's debug build, which a release install could not do without
uninstalling it and wiping its encrypted add-on setup. Like debug, it allows plain HTTP to the loopback
only, so the sample add-on (`tools/dev-addon`) is reachable over `adb reverse`.

- `tools/profile-measure.sh [--no-build] [adb-serial]` builds, installs, compiles ahead of time, clears
  the profile package's data (never `codes.afk.velvet`), runs first-run setup (sample add-on and
  Cinemeta) and prints p50, p90, p95, p99, janky frames and GPU p95 from `dumpsys gfxinfo` for Home
  flings, hero swipes, tab switches, Settings push and back swipe, the title page, and the player in three parts: its
  start (the screen turns), its controls shown and hidden over the playing film, and leaving it. Serve the sample
  add-on first (`tools/dev-addon/serve.sh`); the phone is a real one (1080x2400 coordinates), never an emulator.
- `tools/tv-home-measure.sh [--no-build] [--apk FILE] [--runs N] <adb-serial>` does the same on a television, keeping
  the profile package's data (set it up once on the TV by restoring a backup): Home browsed along a row (15 presses,
  each settled), down three rows and back, and twelve presses each way 90 ms apart, driven by the fixed monkey scripts
  in `benchmark/tv-home/` (one process sends every key, so presses keep their timing; never `input keyevent` for
  timing, which starts a JVM per key). It polls `dumpsys gfxinfo framestats` through each journey and prints, per run
  and their median, the frames whose deadline was missed and the app's own work per frame, UI thread and RenderThread
  (`benchmark/tv-home/frames.py`). Some televisions' display pipelines block every animated frame's swap about a
  vsync (the 2018 Sony: gfxinfo's frame times never fall under ~24 ms there), so compare those, three runs each, before
  and after a change; `--apk` measures another build (the base of a branch) the same way.
- Report profile numbers, not debug ones, in PRs that claim a frame cost. Debug runs about 2x slower.
- Before measuring a new screen, add its journey to the script and walk it once by hand.

### Tracing on a device

Velvet names its work in the system trace, so a trace says what a busy thread is doing. The facade is `:core:common`'s
`Tracing.kt`, usable from every module, pure JVM ones included: `traced(label) { }` for work that doesn't suspend (a
slice on its thread), `tracedAsync(label) { }` for work that suspends and moves between threads (an async slice on the
process), and `Flow.tracedUntil(label) { reached }` for what a screen waits for (from collection to the first value it
waits for). The app installs `SystemTracer` (androidx.tracing over `android.os.Trace`) in `VelvetApplication.onCreate`;
until then, and in tests, sections go nowhere. While no trace is recorded a section costs one boolean read: no label is
made, nothing is begun. Android 9 answers whether a trace is on through reflection, so the answer is kept a quarter of a
second there. Before Android 12 the platform drops an app's own sections unless the app is debuggable (or, from Android
10, profileable); the tracer lets them in at start-up, so the release build and the profile build both show them.

Record on the device (the profile build is `codes.afk.velvet.profile`; any build works, release included), then open the
file in [ui.perfetto.dev](https://ui.perfetto.dev):

```sh
adb shell atrace -a codes.afk.velvet -b 65536 -t 20 -o /data/local/tmp/velvet.trace \
  sched freq idle gfx view input dalvik am wm binder_driver
adb pull /data/local/tmp/velvet.trace
```

In the Perfetto UI's query page, Velvet's sections, the costliest first (wall time; `async` for async sections):

```sql
WITH velvet AS (SELECT upid FROM process WHERE name GLOB 'codes.afk.velvet*'),
sections AS (
  SELECT s.ts, s.dur, s.name, t.name AS thread
  FROM slice s JOIN thread_track tt ON s.track_id = tt.id JOIN thread t USING (utid)
  WHERE t.upid IN (SELECT upid FROM velvet)
  UNION ALL
  SELECT s.ts, s.dur, s.name, 'async' AS thread
  FROM slice s JOIN process_track pt ON s.track_id = pt.id
  WHERE pt.upid IN (SELECT upid FROM velvet)
),
ours AS (
  SELECT * FROM sections
  WHERE substr(name, 1, instr(name, '.') - 1) IN ('addon', 'aio', 'art', 'cast', 'catalog', 'db', 'home', 'http',
    'image', 'intro', 'media', 'meta', 'placeholder', 'placeholders', 'player', 'releases', 'sources', 'store',
    'streams', 'title', 'tmdb', 'warm')
)
SELECT name, thread, COUNT(*) AS n, ROUND(SUM(dur) / 1e6, 1) AS total_ms, ROUND(MAX(dur) / 1e6, 1) AS max_ms
FROM ours
GROUP BY name, thread
ORDER BY total_ms DESC;
```

For them in time order, end it with `SELECT ts, ROUND(dur / 1e6, 1) AS ms, name, thread FROM ours ORDER BY ts;` in
place of the last four lines. The CPU each of Velvet's thread sections kept its thread running (a nested section counts
in its parent too), which tells work from waiting:

```sql
SELECT s.name, t.name AS thread, COUNT(DISTINCT s.id) AS n,
  ROUND(SUM(MIN(s.ts + s.dur, ss.ts + ss.dur) - MAX(s.ts, ss.ts)) / 1e6, 1) AS cpu_ms
FROM slice s
JOIN thread_track tt ON s.track_id = tt.id
JOIN thread t USING (utid)
JOIN process p USING (upid)
JOIN sched_slice ss ON ss.utid = tt.utid AND ss.ts < s.ts + s.dur AND ss.ts + ss.dur > s.ts
WHERE p.name GLOB 'codes.afk.velvet*'
  AND substr(s.name, 1, instr(s.name, '.') - 1) IN ('addon', 'aio', 'art', 'cast', 'catalog', 'db', 'home', 'http',
    'image', 'intro', 'media', 'meta', 'placeholder', 'placeholders', 'player', 'releases', 'sources', 'store',
    'streams', 'title', 'tmdb', 'warm')
GROUP BY s.name, thread
ORDER BY cpu_ms DESC;
```

Labelling rules:

- A label is `area.thing`, a step after another dot (`addon.stream.decode`), short and lower camel case
  (`releases.stepDown`). The area is one of those in the query above; a new area goes into that list in the same change.
- Never anything of the viewer's: no title, id, link, host, file or add-on name, query or token. A count, a size, a
  depth, a type's name or a MIME type may follow after a space, as `key=value` (`streams.read n=120`).
- A label that carries a value is made in a lambda (`traced({ "streams.read n=${part.size}" }) { }`), so nothing is
  built while no trace is recorded; a constant needs none.
- Label the cost where it is, once: a shared function labels itself (`rankReleases` is `releases.rank` for every
  caller), and a loop is labelled as a whole with its count, never per item. One item that took too long may be marked
  after it, with what made it long (`streams.readSlow chars=48211 ms=37`), so the next trace says which.
- `traced` never wraps a suspension: a slice ends on the thread it began on. Work that suspends is `tracedAsync`.

### Release builds

`release` is what the owner installs (ADR 0017, `docs/release.md`): R8 and shrinking exactly as `profile` measured them
(`profile` is `initWith(release)`), not debuggable, not profileable, HTTPS only, package `codes.afk.velvet`.

- It is signed with the owner's release key, read from four Gradle properties or environment variables
  (`VELVET_RELEASE_STORE_FILE`, `…_STORE_PASSWORD`, `…_KEY_ALIAS`, `…_KEY_PASSWORD`) set in `~/.gradle/gradle.properties`,
  outside the repository. Without them `assembleRelease` builds unsigned and says how to sign; `check` and CI never
  need them; half of them stops the build. Never read, print or commit the keystore or those properties, and never put
  them in `local.properties`.
- Once the phone runs the release, a debug build cannot be installed over it: test on `codes.afk.velvet.profile`.
  Never uninstall or clear `codes.afk.velvet`.

## Security and privacy

- Secrets are stored encrypted (Tink) and never in plain preferences, logs, screenshots or bug
  reports. The owner's `.env`, `proton.env`, keystores and `local.properties` are never read or
  committed by agents.
- A secret leaves the device only inside a backup's ciphertext (ADR 0017: PBKDF2-HMAC-SHA256 and AES-256-GCM from
  `javax.crypto`, through the system's document picker, or Velvet's own folder on a device with none, no storage
  permission). A passphrase is a `CharArray` that the
  repository wipes, never part of a screen's state.
- Network security config: HTTPS only, except hosts the owner explicitly adds as local.
- Minimal exported components; validate every incoming intent (`android-intent-security`,
  `android-permissions-security` skills).
- No third-party SDKs that phone home.

## Dependencies

- Add only what the platform, Kotlin or an existing dependency can't do. Each addition is a
  reviewed change to `gradle/libs.versions.toml` with a one-line reason in the PR.
- Prefer AndroidX and Google libraries; then well-maintained, permissively licensed ones.
- Velvet's code is our own. Learn from other projects, never copy their code; use well-maintained
  libraries through the catalog instead. Check each native library's license when it is added
  (libdovi MIT, libass ISC, FFmpeg and libmpv as LGPL builds).

## Git and reviews

- Trunk-based on `main`: short-lived branches named `feat/…`, `fix/…`, `chore/…`, `docs/…`.
- Conventional Commits (`feat(streams): rank ready releases first`). One logical change per
  commit; squash-merge.
- Agents commit and push verified work without asking; delegated agents' branches reach `main` only
  through a reviewed pull request (`gh pr create`, `gh pr merge --squash`). Force-pushes need the
  owner.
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
| Compose Preview Screenshot Testing | Roborazzi on Robolectric | TV focus states are captured after D-pad key events; preview-based screenshots can't drive focus |
| `CardDefaults.scale(focusedScale = 1.1f)` and standard TV focus | Velvet's one focus (ADR 0020, amended 2026-12-07: 1.06 or 1.08, a solid fill of the exact accent or words in it, the title's colour as a glow) drawn by the design system over tv-material's `Surface` | The owner's design: the accent marks focus, the title lends the glow |
| No `AndroidView` in Compose screens | Allowed only inside `:core:playback`, for libmpv's `SurfaceView` (phase 4) | libmpv renders to a `SurfaceView`; features still see only Compose |

## Definition of done

1. `./gradlew spotlessApply check` passes (format, Android Lint, detekt with Compose rules, the
   module-graph check, Compose stability reports, unit and screenshot tests), with no warnings.
2. The change meets the quality bar above; performance-sensitive changes are measured against the
   budgets.
3. New logic has tests; a fixed bug has the test that would have caught it.
4. UI changes: screenshots for TV and phone states reviewed; D-pad journey tested; checked on the
   POCO.
5. No suppressed lint or detekt rule without a comment saying why.
6. Docs and ADRs updated if a decision or structure changed.
7. The change summary lists what was verified and what was not.

## Review checklist

- Does the change respect the layer and module rules in `docs/ARCHITECTURE.md`?
- Are loading, empty, error and partial states handled and shown?
- Any secret that could reach a log, URL, screenshot or crash?
- Any new dependency, permission, exported component or network host? Justified?
- TV: reachable by D-pad, focus restored, Back works, nothing clipped or overlapping?
- Performance: any work in composition, unkeyed lazy item, or recomposition from fast-changing
  state?
- Tests: meaningful assertions, deterministic, fakes over mocks?
- Is this the simplest design that works, and does it follow the existing pattern?
- Would someone new understand and safely change this in two years?
- Does it add a seam only where a second implementation or a test fake exists today?
