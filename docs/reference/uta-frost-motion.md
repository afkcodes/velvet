<!-- Reference for Velvet's frost material, page stage and flight transitions (ADR 0012). Source: the owner's
     own app Uta, private repository afkcodes/uta at commit 5cfbd3e. Get it with
     `gh repo clone afkcodes/uta <dir>`; paths below are relative to that checkout (uta/...).
     Port and adapt to Velvet's architecture and standards; Uta's code is the owner's and may be reused. -->

# Uta: technical digest of the frost look, animations and transitions, for reuse in Velvet

Paths are relative to a checkout of the Uta repository (`uta/...`). In the prose only file names appear; each section's

**Three corrections to the brief:**
- **No `MaterialDraw`, `FrostMath` or `DeeperVeil` source files exist.** Those are test classes: `MaterialDrawTest`, `FrostMathTest`, `DeeperVeilTest`. `deeperVeil()` and `RoomFade` live inside `Room.kt`.
- **Navigation does not use `NavDisplay`.** It uses a custom `PageStage`. Navigation 3 still supplies the entries, saved state and ViewModels through its decorators.
- **Shared elements do not use `SharedTransitionLayout`.** They use a hand-written `FlightDeck` overlay.

---

## 1. Frost (fog glass)

### Files
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/FrostGlass.kt`: `GlassStyle`, `Modifier.frostGlass`, `FrostGlassNode`, `blurRadiusFor`, `glassEffect`, `cssGradient`/`cssGradientLine`, `GlassPill`, `LocalGlassVisible`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/Backdrop.kt`: `Backdrop`, `rememberBackdrop`, `Modifier.backdropSource`, `rememberBackdropBand`, `Modifier.backdropBand`, `LocalBackdrop`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/GlassAvailability.kt`: `rememberGlassLive()`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/SoftBlurStrip.kt`: `SoftBlurStrip`, `StripKind`, `fadeInkAlpha`, `stripInputRows`, `stripEffect`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/Room.kt`: `Room`, `LocalStandsInRoom`, `deeperVeil`, `RoomFade`, `DriftClock`, `driftPose`, `toothPaint`, `rememberToothTile`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/RoomBake.kt`: the pure bake
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/RoomBakes.kt`: the process LRU of baked rooms
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/RecordLight.kt`: `RecordLight`, `LocalArt`, `recordColour`, the `remember*RecordLight` functions
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/Tooth.kt`: noise tile (SVG `feTurbulence` port)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Frost.kt`: every number, plus `glassBlurScale()` and `PressScale`
- Tests, in `uta/core/designsystem/src/test/kotlin/codes/afk/uta/core/designsystem/frost/`: `FrostMathTest.kt`, `MaterialDrawTest.kt`, `RoomBakeTest.kt`, `RoomFadeTest.kt`, `DeeperVeilTest.kt`
- Wiring: `uta/app/src/main/kotlin/codes/afk/uta/UtaApp.kt` and `uta/feature/player/src/main/kotlin/codes/afk/uta/feature/player/BottomUnit.kt`
- Docs: `uta/.claude/rules/design-system.md` ("The Frost material", with cost tables), `uta/docs/design/frost/SPEC.md`, `uta/docs/design/frost/BUILT.md`

### The material has two separate halves

1. **The Room: a pre-baked "room" bitmap.** It is the page ground: the cover blurred once, off the main thread, at 128×128, drawn 1040 dp square and centred. A vertical ink veil and a noise tile go over it.
2. **The glass: a live capture of what is behind it.** A `Backdrop` is a `GraphicsLayer` (a render node) holding what a subtree drew. Glass redraws that layer, downscaled, through a `RenderEffect` blur plus saturation, clipped to a rounded rect, and puts tint, sheen and rim on top.

The glass itself has no noise or grain. The grain is only on the Room.

### How capture works (`Backdrop.kt`)
- `Modifier.backdropSource(b)`: `onPlaced` stores the coordinates, then in `drawWithContent` it runs `b.layer.record { drawContent() }` and `drawLayer(b.layer)`. The content is drawn once on screen and is replayable by reference: no bitmap copy, no `PixelCopy`. If `!b.live`, it just draws the content.
- A backdrop must not contain the glass that reads it. The app has two:
  - `underSheet` holds everything, with the `Frost.Device` ground and `Modifier.underSheet`. The sheet reads it.
  - `underChrome` holds the pages plus the pages' flight overlay. The tab bar and mini player read it.
- Pages with glass over their own list (search field, floating back button, feature card caption) make their own `rememberBackdrop()`. Inside `UtaApp.kt` the pages are wrapped in `CompositionLocalProvider(LocalBackdrop provides null)`.

### Draw order of `FrostGlassNode.draw()` (a `DrawModifierNode`, no recomposition)
1. `tracks?.invoke()` is read in the draw phase. It is for glass inside a layer that moves through its backdrop (the sheet rising, the mini player folding). If `visible?.invoke() == false`, it draws only the content and blurs nothing.
2. `prepare()` rebuilds the clip `Path`, corner, sheen `Brush`, rim rects and shadow paint only when size or radius changes. Radius is clamped to `minDimension/2`, and `GlassPill = 999.dp` gives a capsule.
3. `drawShadow()` (API 28+ only). It is clipped with `ClipOp.Difference` so it is never drawn under the see-through box.
   - `Frost` style: a round rect at y +14 dp, spread −18 dp, sigma 15 dp, black at 0.7. This is CSS `0 14px 30px -18px`.
   - `Sheet` style: a plain rect (analytic blur) at y −20 dp, sigma 25 dp, black at 0.5.
   - `Mini`, `Nav`, `Caption`: no shadow.
4. The backdrop, if all of these hold: backdrop live, coordinates attached, API 31+.
   - **Mini/Nav with a band** (`source.chromeBlur != null`): `drawSharedBlur`. It clips to the path, translates by `-origin` and scales by `1/k`, then `drawLayer(shared)`. There is no layer or pass of its own.
   - **Otherwise** `drawBackdrop`:
     - It creates its own `GraphicsLayer` with `renderEffect = glassEffect(sigma, saturation)`, rebuilt only when sigma changes.
     - It reads 40 dp past its own edges (`BLUR_MARGIN`), clamped to the backdrop's bounds so the blur never fades into nothing.
     - It records `source.layer` scaled by `k / source.reduction` into a layer of `ceil((size + margins) * k)`.
     - It draws a `Frost.Device` (#050506) round rect underneath, then clips and draws the layer scaled up by `1/k`.
   - **Otherwise** (no backdrop, below API 31, or blur off): `drawRoundRect(Frost.Solid #1C1D20)`.
5. Tint round rect (`recipe.tint`).
6. Sheen: a CSS-style `linear-gradient(angle, top 0, bottom stop)`.
7. Rim:
   - An inset stroke (`rimAllWidth`), drawn half a width inside the edge.
   - A top highlight: `drawDoubleRoundRect(outer, inner shifted down 1 dp)` on API 29+. It is analytic, with no path mask.
8. `drawContent()`.

### Recipes (`Frost.kt`)

| Style | Used for | Tint | Sheen | Rim (all / top) | Saturation | Shadow |
|---|---|---|---|---|---|---|
| `Frost` | search field, floating back/⋮ (`IconButtonGround.Glass`) | #141518 @ .56 | 170°, white .07 → .015 at 60 % | white .15 @ 0.5 dp / white .10 @ 1 dp | 1.4 | lift (above) |
| `Caption` | feature-card caption | same as Frost | same | same | 1.4 | none |
| `Sheet` | the one bottom sheet (radius 26) | #141518 @ .68 | same as Frost | white .06 / .05 (softened from the design's .15/.10) | 1.4 | y −20, sigma 25, black .5 |
| `Mini` | mini player | #1C1A18 @ .38 | 180°, white .07 → .025 | white .05 @ 1 dp / white .08 | 1.5 (`DOCK_SATURATION`) | none |
| `Nav` | tab bar | #1C1A18 @ .32 | 180°, white .06 → .02 | white .045 @ 1 dp / white .07 | 1.5 | none |

- Blur for every style: `Frost.FrostBlur = 26.dp`, treated as a CSS standard deviation.
- Selected tab pill: `Frost.NavOn = #F3EEE5 @ .10`.
- Solid fallback: `Frost.Solid = #1C1D20`. Ground: `Frost.Ink = #0C0D0F`.

### Formulas pinned by `FrostMathTest` (code in `FrostGlass.kt`, `Frost.kt`, `SoftBlurStrip.kt`, `Room.kt`, `RecordLight.kt`)
- **CSS sigma to Android radius:** `blurRadiusFor(sigma) = max(0, (sigma - .5) / .57735)`. This inverts the platform's `sigma = radius*.57735 + .5`.
- **Glass downscale:** `glassBlurScale(density) = min(GLASS_BLUR_SIGMA / (26 * density), BLUR_INPUT_SCALE)`, with `GLASS_BLUR_SIGMA = 3.6` and `BLUR_INPUT_SCALE = .125`.
  - On the test phone (POCO, 2.75 density) that is 0.0503, about 1/20.
  - The effective sigma in the small layer is always ≤ 4 px. Below about 4, Skia does not do its own downsampling passes, which cut passes from 6 to 2.
- **Blur effect:** `glassEffect = RenderEffect.createColorFilterEffect(ColorMatrix.setSaturation(s), RenderEffect.createBlurEffect(r, r, CLAMP))`.
- **CSS gradient line:** `dx = sin a`, `dy = -cos a`, `half = (|w*dx| + |h*dy|) / 2`, from centre ∓ (dx, dy)·half. The far corners take the end colours exactly.
- **Bottom strip ink:** `fadeInkAlpha(at) = ramp(at) * min(1, at / .55)`.
  - `ramp` goes from 0 to .55 at 45 %, then to .82 at 100 %.
  - The colour is always `Frost.FadeInk #0E0D0C`, only the alpha changes (gradient hue rule).
  - It is sampled at stops `[0, .1, .2, .3, .4, .45, .5, .55, 1]`.
- **Strip input rows:** `stripInputRows(Top) = floor(h*k)`, `stripInputRows(Bottom) = ceil(h*k)`, minimum 1. The top strip never reads a partial row past its foot. Without this, a band appeared over the cover as it landed.
- **Drift:** `driftPose(ms)`: a 42 000 ms there-and-back cycle on `Css.EaseInOut`.
- **Record colour:** `recordColour(hasPicture, analysed, tint, pigment)` returns:
  - the generated pigment when there is no picture,
  - `null` (keep the old light) while not yet analysed,
  - otherwise `tint ?: Frost.NoRecord (#A7ADB4)`.
- **Noise tile** (`Tooth`): a 160 dp tile, base frequency 1.15, 2 octaves, stitched, alpha ×0.06, painted white. The tile tiles seamlessly; its mean is about 0.06 × 0.5 × 255, roughly 8 levels.

### `SoftBlurStrip` (not glass; a blurred, masked band of the page)
- **Bottom** (`.fade`): 190 dp tall, sigma 8 dp. Mask: clear → solid at .55 → solid. It also draws the ink gradient above.
- **Top** (`.top::before`): normally 112 dp, but callers pass `pageTopFoot()`. Sigma 10 dp. Mask: solid → solid at .62 → clear.
- It reads its backdrop at `BLUR_INPUT_SCALE = .125`. The mask is applied inside the same `RenderEffect` (`createBlendModeEffect(blur, shaderEffect(LinearGradient), DST_IN)`), so there is no second layer.
- `shown: () -> Float`: at 0 it draws and blurs nothing. The artist page fades its strip in over 48 dp from 96 dp of scroll.

### The band: one capture shared by three surfaces (`rememberBackdropBand` / `backdropBand`)
- A `Spacer` 190 dp tall at the bottom (in `BottomUnit`) records the source layer into a band layer at 1/8 resolution (`CompositingStrategy.Offscreen`, `reduction = .125`).
- On API 31+ it also records a second layer at `glassBlurScale` with the glass blur and 1.5 saturation. That layer is `chromeBlur`, which the mini player and tab bar both clip from.
- The bottom strip reads the band. So the render thread replays the page once, not three times.
- `PageTop` uses the same mechanism for the back button, the ⋮ and the top strip.

### `Room` (the pre-baked ground)
1. A `Box` with `fillMaxSize`, `clipToBounds`, no semantics, and `drawBehind { drawRect(Frost.Ink) }`.
2. Picture `Spacer`:
   - `graphicsLayer` applies the drift transform, only when `drifts`.
   - `drawBehind` draws `fade.under` and `fade.over` as `drawImage(dstSize = 1040 dp square, centred, FilterQuality.Low, alpha)`.
3. Veil `Spacer` with `drawWithCache`:
   - A vertical gradient of `Frost.Ink` at alpha `deeperVeil(.30)` at 0, `deeperVeil(.76)` at .52, and `deeperVeil(.92)` at 1.
   - Then the noise via a `BitmapShader(REPEAT)` paint, painted white.
4. `deeperVeil(alpha, more) = alpha + (1 - alpha) * more`. Home passes `HomeHead.ROOM_DARKER = .18`; every other room passes 0, which leaves the veil bit-exact.
5. Drift, on the player and Lyrics only while playing and on screen:
   - from `(-26 dp, -20 dp)`, rotate −4°, scale 1.03
   - to `(30, 24)`, rotate 5°, scale 1.1
   - 42 s each way, `Css.EaseInOut`.
   - The clock steps every `DRIFT_TICK_MS = 66` (about 15 fps) to let the screen idle. Lyrics at 30 fps drew 28 % more frames.
   - Reduced motion holds it still.
6. **`RoomFade`:** `under`/`over` `ImageBitmap` state plus an `Animatable` going 0 → 1 over `ROOM_CROSSFADE_MS = 1100` on `Css.Ease`.
   - If the record changes mid-fade before half way, the old `under` stays; after half way, `over` becomes `under`.
   - The first picture comes in whole unless `firstComesIn = true`, which pages with their own not-yet-baked record use.
   - A record going away fades out.
   - Reduced motion snaps.

### `RoomBake` (pure; tested against the design's Chromium canvas within ±2 levels)
1. 128×128 opaque ARGB, first composited over the record colour (`RoomBakes.overRecord`).
2. Box blur, radius 7, 3 passes, rows then columns, ends clamped, in gamma space. Values are then rounded to bytes.
3. Saturation 1.2 around the mean grey `(r+g+b)/3`.
4. A CSS `color` blend of the record colour at 0.6, using non-separable SetLum/ClipColor with `lum = .3r + .59g + .11b`.
5. Multiply by `exposure = round(255 * (.72 - relLum(record) * .56)) / 255`, where `relLum` is WCAG luminance on linearised channels. Bright sleeves get less light, so text keeps its contrast.

### `RoomBakes`
- An LRU of 32, each 64 KB, about 2 MB in total.
- Keyed by art id and fed from the same 128 px sample the palette reads (no extra fetch or decode).
- `bitmap.prepareToDraw()` uploads the texture off the render thread's first frame.
- `prepare(context, artId, source)` readies a room ahead of need.
- A record with no picture is baked from its generated cover, lit by `generatedArtFor(id).palette.bright`. Neutral record colour: #777777.

### `RecordLight` (see section 4)
- It is the "only light".
- `.color` is snapshot state and must be read only in draw lambdas.
- It eases over 700 ms on `Css.Ease`.

### Without `RenderEffect`
`rememberGlassLive()` returns false in either case:
- below API 31;
- when `WindowManager.isCrossWindowBlurEnabled` is false (user setting, battery saver, unsupported device). A listener follows it while the app runs.

When not live:
- `backdropSource` records nothing.
- Glass draws `Frost.Solid` plus tint, sheen and rim.
- The strips draw only their ink (the bottom kind). The Room is a bitmap, so it looks the same everywhere.
- Shadows need API 28; the top rim needs API 29.

This matters for Velvet: Fire OS on API 28–30 always gets the solid path.

### Keeping scroll cheap (comments plus measured numbers in `design-system.md`)
- **No recomposition.** A list moving under glass only invalidates the backdrop render node. Glass re-renders on the render thread. `MaterialDrawTest` asserts `Recomposer.changeCount` does not change over 8 scroll steps.
- **One band per strip of screen**, and **one shared blur** for the two capsules.
- **Few pixels:** 1/8 for strips, about 1/20 for glass.
- **`LocalGlassVisible`:** glass covered by the player or a sheet is told to stop. A layer at alpha 0 still renders its blur.
- **Moving pages are textures:** `CompositingStrategy.Offscreen` while sliding or going back. This was the biggest single gain: a sheet open/close went from p50 12 / p95 20 to p50 7 / p95 10. It only works if the glass inside the moving part stops.
- **Measured cost** on the POCO at 120 Hz, Home fling: chrome without blur p50 8 / p95 10; shipped glass (shared blur at 1/20) p50 9 / p95 11 / janky 1.0–1.7 %. That is about 1 ms at the median.
- **History:** three separate blurs, each replaying the page at 1/4 resolution, ran p50 10 / p95 12–14 with 97 % of frames over 8.33 ms.

### What the tests assert
- **`MaterialDrawTest`** (Robolectric, native graphics):
  - A room with no record equals ink within 14 levels.
  - A held drift recomposes nothing.
  - The light eases on `Css.Ease` over 700 ms, drawn without composition.
  - A mid-ease retarget starts from the current colour.
  - Glass with no backdrop shows solid plus tint and none of the red behind it.
  - A list moving behind glass recomposes nothing, with and without a band.
- **`RoomBakeTest`:** pixel values for blue, straw and red records versus Chromium; relative luminances; rejection of the wrong size; and the worst case. A white cover under any record still gives at least 6:1 contrast for #F4F2EF text at 42 % of screen height and at least 4.5:1 at 16.6 %.
- **`RoomFadeTest`:** crossfade timing; fade-out on record loss; first picture whole; `comesIn`; reduced motion snaps; `hasRecord`.
- **`DeeperVeilTest`:** `more = 0` is exact; the share shown through scales; `ROOM_DARKER` is in [.1, .25).

---

## 2. Flight (shared-element transitions)

### Files
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/flight/FlightDeck.kt`: `FlightDeck`, `FlightPlan`, `FlightLayer`, `FlightOverlay`, `LocalFlightDeck`, `rememberFlightDeck`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/flight/FlightEnd.kt`: `FlightEnd`, `Modifier.flightEnd`, `FlightRoot`, `Modifier.flightRoot`, `LocalFlightRoot`, `titleOverhang`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/flight/FlightMath.kt`: pure maths
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/flight/FlightBed.kt`: `FlightBed`, `FlightBedLayer`, `FootFade`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/flight/CoverShadows.kt`: `ShadowPainter`, `Modifier.coverShadow`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/flight/CoverEdge.kt`: `drawCoverEdge` (hairline)
- `uta/core/navigation/src/main/kotlin/codes/afk/uta/core/navigation/CoverFlights.kt`: `CoverFlights`, `Cover(kind,id)`, `rememberCoverOrigin`, `rememberCoverTarget`, `rememberPlayerOrigin`
- `uta/core/navigation/src/main/kotlin/codes/afk/uta/core/navigation/PageStage.kt`: `PageStage`, `PageFrame`, `PageScrim`, `StageBack`, `StandsInRoomOf`, `PaintsItsOwnRoom`
- `uta/core/navigation/src/main/kotlin/codes/afk/uta/core/navigation/StageState.kt`: `StageState`, `PageSlot`, push/pop/tab, back gesture, `awaitFramesOnTime`
- `uta/core/navigation/src/main/kotlin/codes/afk/uta/core/navigation/StageMotion.kt`: `pageX`, `pushDim`, `pushShadowShare`, `backGoesOut`, `changeFrom`, `tabDirection`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/motion/BackCorners.kt`: `roundAsItGoesBack`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Poses.kt` and `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Feel.kt`
- Player: `uta/feature/player/src/main/kotlin/codes/afk/uta/feature/player/PlayerMotion.kt`, `uta/feature/player/src/main/kotlin/codes/afk/uta/feature/player/PlayerHost.kt`, `uta/feature/player/src/main/kotlin/codes/afk/uta/feature/player/PlayerOverlay.kt`, `uta/feature/player/src/main/kotlin/codes/afk/uta/feature/player/PlayerPages.kt`, `uta/feature/player/src/main/kotlin/codes/afk/uta/feature/player/PlayerBackGesture.kt`
- Users:
  - `uta/core/ui/src/main/kotlin/codes/afk/uta/core/ui/CatalogRail.kt` (tile origin)
  - `uta/feature/detail/src/main/kotlin/codes/afk/uta/feature/detail/DetailPage.kt` (hero target)
  - `uta/feature/detail/src/main/kotlin/codes/afk/uta/feature/detail/ArtistPageFrame.kt` (`FlightBed`)
- Tests: `uta/core/designsystem/src/test/kotlin/codes/afk/uta/core/designsystem/flight/` (`FlightDeckTest`, `FlightMathTest`, `TitleFlightTest`, `TitleOverhangTest`, `FlyerWindowTest`, `FlightBedTest`)
- Rules: `uta/.claude/rules/navigation.md` ("The stage", "Flights"), `uta/.claude/rules/player.md`

### Why custom
The documented criteria were: interruptible at any frame, its own spring, one render node drawn per frame, no recomposition or layout of the landing page.
- `SharedTransitionLayout` is tied to one `Transition` clock. Its lookahead pass cost 10–20 ms in a pop's first frame (25 % of main-thread samples in the scroll trace), and it re-lays out the content at each bound.
- `NavDisplay` runs `AnimatedContent` on one clock, so a page cannot follow a finger 1:1. The page under was re-composed on every pop, a 41–48 ms hitch.

### Stage and page motion (`PageStage` + `StageState`)
**Model:** one `Animatable` per page (`PageSlot`):
- `arrival`: 0 is off to the right, 1 is in place.
- `fade` and `slide` (dp) are for tabs.
- Everything is read in `graphicsLayer` blocks or placement.

**Push** (destination enters from the right):
- `x = pageX(arrival, aboveArrival, width, -118dp) = (1-arrival)*width + above*(-118dp)`. The page under moves to −118 dp.
- Spring: `Feels.Nav` (response .44, damping 1; stiffness = (2π/.44)² ≈ 204), animating `arrival` 0 → 1.
- `PageScrim`, drawn only while 0 < arrival < 1:
  - black dim at `.26 * arrival`;
  - a left-edge shadow as a 5-stop horizontal gradient of black at `.5 × (0, .06, .24, .42, .62)`. It spans from `edge - (18-10)dp - 44dp` to `edge`, where `edge = (1-arrival)*width`.
  - Shadow alpha is `pushShadowShare = min(1, arrival / .12)`, so it fades over the last 12 % instead of vanishing with the page.
- A fresh page first runs `awaitFramesOnTime()`: up to 24 frames, waiting until one frame gap is under 20 ms before starting the spring. Otherwise a heavy first composition ate 45 % of the spring before it showed.
- Then, all launched undispatched: `flights.pushed(to)`, the arrival spring, and `parts.enter(40ms)`.

**Pop:** the reverse on `Feels.Nav`, or with a handed velocity on `Feels.BackOut` (.38, 1) after a gesture. The cover flies back only if both ends are within the screen 40 dp in from top and foot (`standsInView`).

**Tab:** the new page's `fade` 0 → 1 on `Feels.Fade` (.3, 1). Bodies slide ±16 dp on `Feels.Nav`. Direction comes from tab order. A tab change reversed mid-fade turns the fade around instead of starting a new one.

**Texture while moving:** the frame layer uses `CompositingStrategy.Offscreen` when `x != 0 || arrival.isRunning`, except while its parts are entering or it holds a `FlightBed` flyer.

**Each page has its own `Room` behind it** in `PageFrame`. Its alpha is 0 if the page paints its own (`PaintsItsOwnRoom`); `StandsInRoomOf(light, deeper)` retargets it.

**Composed set:**
- the top page, the page under it, and each visited tab's top page (at most 5);
- off-screen pages are composed but not placed;
- `tidy()` runs only when `settled` (no gesture, nothing moving, no flight in the air).

**Back and predictive back** (`StageBack`):
- Uses `androidx.navigationevent`: `rememberNavigationEventState` plus `NavigationBackHandler`, enabled while there is somewhere to go or a gesture is live.
- `InProgress` calls `stage.backMoved`. The page follows the finger's own touch travel (`|touchX - startX|`, or `progress*width` if there is no touch): `arrival.snapTo(startArrival - p)`. At a tab root it scrubs `fade` and `slide` instead. The gesture start calls `deck.landNow()`.
- On completion, the design's rule decides: out if moved > 130 dp or speed > 0.45 dp/ms (`backGoesOut`); a key press (moved 0) always goes. Otherwise it returns on `Feels.BackReturn` (.36, 1) **even if the system said completed**.
- The finger speed is handed on as `Feels.handedVelocity(speed, left) = min(|v|*1000 / max(60, left), 14)`, in shares of the remaining distance per second.

### `FlightDeck` engine
- **State:** one `Animatable<Rect>` (rest threshold 0.5 px), one corner `Animatable` (rest 0.25), one `titleProgress`, one `Trip`.
- **Two overlays (`FlightLayer`):**
  - `Pages` is drawn over the pages but under the chrome, inside the `underChrome` backdrop, so a flying cover is seen through the mini-player and tab-bar glass.
  - `Player` is over everything.
  - `FlightOverlay(deck, layer)` is a `Spacer` with its own `graphicsLayer()` that calls `drawFlights(layer)` in `drawBehind`. Only the active overlay redraws.
  - It sets `deck.density` from composition via `SideEffect`; a draw scope's density read later is 1, which broke corners.
- **Ends (`FlightEnd` + `Modifier.flightEnd`, a `DrawModifierNode` + `LayoutAwareModifierNode`):**
  - When `recording`, it records its own content into a `GraphicsLayer` and draws that layer (or nothing when `hidden`).
  - **What flies is the larger end's own render node**: no second image, nothing to decode, and the same pixels land.
  - Title ends record into an Offscreen layer padded by `titleOverhang` (0.6 em above and below, 0.25 em across) so descenders are not cut.
  - `liveRect` is the bounding box through every layer. `restRect` is measured from the `FlightRoot` (placed inside the moving layer), so it gives where the end will rest.
- **`fly(plan)` sequence:**
  1. Record the larger cover end plus both titles, and wake any `asleep` ends.
  2. Cancel the old job, marking the old trip superseded.
  3. Wait until the recordings exist (at most 3 frames), then `takeOff`.
  4. Read the from-rect (or where the current flyer is seen, if one is already in the air) and the rest rect.
  5. Land the previous trip, hide both ends, then animate the rect and corner on `plan.ghost.spec()` (default `Feels.Ghost`, .5 / .84). The title animates on `ghost.progress()`.
  6. Await `carriers` (for example `{ to.arrival.isRunning }`) before landing.
  7. Landing is one state write: the flyer disappears and both ends show in the same frame.
- **Interruption:** the rect's value is kept and its velocity reset (starts from still) unless `handed > 0`. A title between the same two ends continues from its progress.
- **Under a finger:** `flyUnderFinger(plan)` holds; `fingerAt(p)` lerps from the held rect to rest; a later `fly()` releases it. `follow { offset }` makes a flyer in the air come down on an end being dragged; within `FlyerFollowRange = 160dp` it takes `followShare` of that offset.
- **Drawing the cover flyer:**
  - Translate to the rect, scale by `rect / laidOutSize`.
  - Clip to a round rect with `counterScaledRadius(corner, min(sx, sy)) = corner / scale`.
  - `drawLayer(end.layer)`.
  - Corner: `cornerOf(radius, shorter) = min(radius.px, shorter/2)`; it travels straight between the ends.
  - `window` (crop rect in shares) is lerped by path progress `p = moved / (moved + left)` via `flyerWindow`. Example: the feature card's crop opening to the whole square.
  - `FootFade` is applied through `saveLayer` + `DstOut` gradient, but only on such flights.
  - Hairline: `drawCoverEdge`, white .10 at 0.5 dp, in screen pixels, scaled by `flyerEndShare`.
- **Shadows:** the flyer carries `Poses.FlyerShadow` (y 26, blur 50, spread 22, alpha .7). Within `FlyerShadowFadeOver = 48dp` of an end it cross-fades to that end's own `CoverShadow` (`endShadowShare`, `sharedShadowShare`), so there is no shadow step on take-off or landing. `ShadowPainter` draws a `BlurMaskFilter` on a plain rect, rebuilt only when the sigma changes.
- **Titles:**
  - old alpha `titleOutAlpha = clamp(1 - p/.34)`;
  - new alpha `titleInAlpha = clamp((p - .22) / (.60 - .22))`;
  - scale `lerp(1, toSp/fromSp, p)` for the old and `lerp(fromSp/toSp, 1, p)` for the new;
  - centre x `lerp(from.cx, to.cx, p) - w*scale/2`, so it stands by its middle;
  - y lerps top to top.
  - If the destination text changes width mid-flight, `seeWhereItLands` re-reads the rest rect.
- **`FlightBed`:** for a picture with things standing on it (the artist hero), the flyer is drawn inside the page (`FlightBedLayer`), under the scrim, name, buttons and strip. While it flies, the page is not an Offscreen texture (`PageSlot.holdsFlyer`).

### Which elements fly (`CoverFlights`)
- **Tile → page:** the cover plus the title (tile `TypeToken.TileTitle` 14 sp to the page's `DispAlbum` 52 or `PageTitle` 30).
  - `rememberCoverOrigin(cover, radius = Cv.TileRadius 8 | GlassPill for artists, title, shadow, window, edged)`.
  - A tile becomes an end only once pressed. It is identified by `currentCompositeKeyHashCode` plus the page key, so the right one of duplicate tiles flies and a recomposed page finds it again.
  - `origin.take()` is called before `onClick` / navigation.
  - `rememberCoverTarget(Cover(kind, id), enabled, radius, title, shadow, window, fade, bed, edged)` sets up the hero with `alwaysRecording = true`, so it records from the page's first, off-screen frame.
  - `pushed()` looks for the target for up to 4 frames.
- **Also:** Search's top result → full player (`rememberPlayerOrigin`); full player → album page (`takeFrom`, Player layer); full player ↔ the small cover and title of Queue and Lyrics (`FadePage`).
- **Tested** (`FlightDeckTest`): both ends hidden while flying; page flights under the chrome, player flights over; no shadow or hairline step on landing; many frames compose nothing; reversed flights land once; held under a finger; re-sent from still; handed speed; landing waits for carriers; `landNow`.

### Mini player → full player (`PlayerMotion`; the player is an overlay, not a route)
- **Values:** `page` (0 off the bottom, 1 in place) and `under` (0 at rest, 1 back). Both use `Feels.Modal` (.5, .9) when opening. The cover and title are a flight on `Feels.Ghost`, from `dockCover` (radius 9) / `dockTitle` (`TileTitle`) to `stageCover` (radius 12, `alwaysRecording`, shadow y34/blur60/spread18/.75) / `stageTitle` (`PageTitle`).
- **`UnderPlayer`** (the pages plus the bottom unit):
  - `translationY = 10dp*under`, `scale = 1 - .075*under`;
  - `roundAsItGoesBack(under, scale)`: outline radius `26dp*under/scale`, from a cache of 256 pre-made `Shape` steps, so no per-frame allocation;
  - Offscreen while `under != 0`; alpha 0 when the player covers everything.
- **Dim:** black at `.4*under`.
- **Player page:** `translationY = (1-page)*height`, Offscreen while moving (unless its parts are entering).
- **Open sequence:** start both springs; `parts.hold()`; wait for `stageCover.isThere` (8 frames max); `fly`; `awaitTakeOff()`; `parts.enter(40)`.
- **Close:** `Feels.ModalClose` (.46, 1); the flight uses `Feels.ModalCloseGhost` (.46, .92).
- **Drag down** anywhere not busy:
  - starts at 9 dp, abandoned at 14 dp if sideways;
  - upward rubber band ×0.2;
  - `under = 1 - min(1, d/height*1.5)`;
  - out if > 150 dp or > 0.6 dp/ms, on `Feels.DragOut` (.42, 1); else `Feels.ModalReturn` (.42, .86), with handed velocity.
- **Finger on the mini player** (`grabMoved` / `grabEnded`): `flyUnderFinger`, with `fingerAt(grabFlight(page, from))` so the cover stays proportional to the page. On release, `grabOpens`: speed > 0.6 decides by direction, otherwise by distance > 150 dp.
- **Back** works like a drag over the full height: `PlayerBackGesture` reports progress and the motion's `backMoved` turns it into a drag.
- **Stays composed:** the player is built 1.2 s after a song exists (`PlayerMade`) and parked at alpha 0, so the stage cover has its bitmap before the first flight. `PrefetchPlayerCovers` pre-decodes the neighbouring covers at the player's tier.

### Keeping 120 Hz smooth
- Everything is read in the draw or layer phase. One node draws per frame.
- No second bitmap: the end's own render node flies.
- Pages are Offscreen textures while moving.
- Launches use `CoroutineStart.UNDISPATCHED` so the first pose is in the first frame.
- `settled` includes "flight in the air", because a page that disappeared early took the picture with it (112–333 ms empty tile).
- **Images:**
  - Coil memory cache of 192 MB (or half the heap class); hardware bitmaps.
  - `heldCopyOf` puts a smaller rung already in memory as the placeholder (`placeholderMemoryCacheKey`; the key is the URL), so a hero opened from a row paints immediately.
  - `CoverPalettes.prime` reads the palette from a rung already on disk.
  - `RoomBakes.prepare` bakes ahead.
  - `rememberRecordLight(artId)` peeks the cache, so the page opens already lit.
- A press that has nothing to draw costs the next page the fast CPU cores. `PressLayerNode.drawWhileTheFingerIsOn` invalidates every frame for up to 500 ms; this took the card push's p90 from 14–15 ms to 9.5–10 ms.
- **Measured** (`navigation.md`): tile → album and back p50 7 / p95 12–13 / p99 15–16; player open/close p50 6 / p95 8.

---

## 3. Bottom navigation pill and mini player

### Files
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/TabBar.kt`: `TabBar`, `TabItem`, `TabItemPolicy`, `TabBarMotion`, `tabInkAlpha`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/ChromeRow.kt`: `ChromeRow`, `dockPlace`, `barSlide`, `pillDrop`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/ChromeFold.kt`: `ChromeFold`, `rememberChromeFold`, `LocalChromeFold`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/FoldTravel.kt`: scroll thresholds (pure)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/PlayerDockSurface.kt`: the mini player
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/DockSwipe.kt`: sideways skip
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Parts.kt` (`object Chrome`, `Toasts`, `Pills`, `Cv`)
- `uta/feature/player/src/main/kotlin/codes/afk/uta/feature/player/BottomUnit.kt`: `BottomUnit`, `DockSlot`, `chromeBottom`, `toastAboveChrome`
- `uta/feature/player/src/main/kotlin/codes/afk/uta/feature/player/PlayerHost.kt`: the fold's nested-scroll hookup, `MiniPlayer`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Spacing.kt` (`listBottomInset`)
- Rules: `uta/.claude/rules/player.md` ("The bottom unit", "Folded while a page is read")

### Structure
- `BottomUnit` is a `Box` aligned to the bottom, containing:
  1. the band recorder `Spacer` (190 dp);
  2. `SoftBlurStrip(Bottom)`;
  3. `ChromeRow(fold, dock, bar)`, padded from the bottom by `chromeBottom(navInset)`.
- It provides `LocalBackdrop = band`, `LocalGlassVisible = !motion.covers && !sheet.coversChrome` (a sheet covers the chrome past 0.7 of its travel), and `LocalChromeFold`.
- **Insets:** `chromeBottom(inset) = if (inset <= 32dp) 22dp else inset + 8dp`. A gesture bar gets the design's 22 dp; three-button navigation sits 8 dp above the buttons. `TabBar` takes no insets itself.
- **Content under it:** lists add `Spacing.listBottomInset = 150dp` plus the navigation-bar inset to `contentPadding`. `Screen` never pads the bottom. Nothing changes on fold.
- **Toast** sits at `chromeBottom + 48 + 8 + 54 + 8`.
- **Mini player entrance:** `DockSlot` animates 0 → 1 on `Feels.Soft` (.62, 1): alpha plus a 16 dp rise.

### Tab bar (`TabBar`)

| Value | dp |
|---|---|
| capsule height `TabsHeight` | 48 |
| inner padding `TabsPadding` | 4 |
| tab height | 40 |
| closed tab min width | 50 |
| open tab padding start / end | 13 / 16 |
| glyph | 20 |
| label gap | 7 |
| label type | `Text13Medium` |

- **The capsule** is a `Spacer` with `frostGlass(GlassStyle.Nav)` plus `drawBehind` for the highlight. The highlight is a round rect in `Frost.NavOn`:
  - x = `highlightX + grownBy*selectedIndex`, y = 4;
  - width = `highlightWidth + grownBy`;
  - height = h − 8, radius (h−8)/2.
- **Sliding:** `TabBarMotion.choose(i)` animates:
  - `highlightX` to `inset + 50dp*i` (all earlier tabs are closed);
  - `highlightWidth` to the chosen tab's whole width (`max(50, 13+20+7+labelW+16)`);
  - each tab's `open` progress (0 or 1).

  All on `Feels.Snap` (.36, .78; stiffness ≈ 305).
- **Labels:** alpha over 220 ms on `Css.Ease`; glyph and label ink over 250 ms, from DockBone .52 to 1.0. Labels are drawn with `CompositingStrategy.ModulateAlpha` so nothing gets clipped.
- **Recomposition:** the springs are read in the `Layout` measure (tab widths must move the touch targets), but the bar always reports the same size, so nothing above re-measures. Colours and highlight are read in the draw phase.
- **Press:** scale 0.93.

### Fold on scroll ("nav compacts, mini player collapses")
- `ChromeFold.value` is one `Animatable` from 0 to 1 on `Feels.Nav`.
- **Trigger:** a `NestedScrollConnection` on the `Box` around `pages()` in `PlayerHost`. It only observes (`onPostScroll`, `onPostFling`).
- **`FoldTravel` rules:**
  - Only consumed scroll counts, in one direction; a direction change resets the count.
  - Fold after 48 dp down (`FoldAfter`); unfold after 64 dp up (`UnfoldAfter`).
  - An upward pull past the top (`available.y > 0`) or an upward fling leftover unfolds at once.
  - Overscroll at the bottom is ignored.
  - Any tab press or tab change unfolds.
- **Allowed only when:** the mini player and bar are both shown, no screen reader is exploring by touch, and the folded bar fits (`fits`, written from `TabBar`'s measure).
- **The bar does not shrink.** It slides from centred to x = 14 dp (`MiniSide`) and grows to `W − 2·14 − 88 − 8`, which is 269 dp on a 393 dp phone versus about 200 at rest. Each tab grows by an equal share.
- **The mini player becomes an 88 dp pill** (`PillWidth = 8 + 32 + 4 + 40 + 4`): the cover disc plus the ring, at the bar's 48 dp height, at the end of the row.
- **`dockPlace(folded)`:**
  - `x = lerp(14, W-14-88, barSlide)`
  - `y = lerp(openY, barTop, pillDrop)`
  - `width = lerp(W-28, 88, barSlide)`
  - `height = lerp(54, 48, pillDrop)`
  - `barSlide = min(1, f/.625)` closes early; `pillDrop = f²` drops late, so the two hardly overlap.
- **Inside the mini player** (layout modifiers, so no recomposition):
  - padding 8/6 → 8/4;
  - cover 38 → 32 dp (`shrinksInThePill`, on `pillDrop`);
  - title, second line and Next fade by `1 - min(1, barSlide*2)` with ModulateAlpha;
  - the gap before the ring closes from 11 to 0;
  - the title block collapses to a single line height.
- `frostGlass(Mini, tracks = { fold() })` re-reads the backdrop as it moves.
- **Measured cost:** a Home fling with the fold goes from p50 7 / p95 9 to p99 11–16 versus 9–13 before, which three runs cannot tell from noise.

### Mini player (`PlayerDockSurface`)

| Value | |
|---|---|
| height | 54 dp |
| side margin | 14 dp |
| gap above the bar | 8 dp |
| cover | 38 dp, radius 9 (`Cv.DiscRadius`) |
| internal gap | 11 dp |
| ring | 40 dp box; circle r 19 of a 44 box; stroke 1.8; track white .12; played `DockBone` @ .85; starts at −90° |
| buffering arc | 22 units, turning in 1100 ms linear |
| Next | 38 dp, `DockBone3` / `DockBone4` |
| press scale | 0.985 |

- Progress is a lambda read in the ring's own `graphicsLayer`, so a clock tick redraws only the ring, not the glass.
- **Gestures:**
  - Tap or drag up on the cover and words opens the player.
  - Sideways swipe skips: commit at 64 dp or 0.5 dp/ms, fade over 112 dp, resistance 0.2. It is disabled past half folded.
  - Touches in the system back-gesture strips that go sideways are yielded to the system (`ownsItsTouches`).

---

## 4. Cover-tinted ground

### Files
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/artwork/CoverPalette.kt`: `CoverPalette`, `CoverPalettes`, `chooseCoverPalette`, `CoverChoice`, `CoverSwatch`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/RecordLight.kt` and `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/frost/Room.kt` (above)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/theme/UtaColors.kt`: `UtaColors`, `FrostColors`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/theme/ColorMath.kt`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/theme/Gradient.kt`: `fadeStops`, `washStops`, the hue rule
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/theme/Tone.kt`, `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/theme/UtaTheme.kt`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Elevation.kt`, `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/ArtPalettes.kt`
- Light consumers:
  - `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/AlbumHead.kt` (`AlbumLight`)
  - `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/HomeHead.kt` (`HomeLight`)
  - `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/FeatureCard.kt`
  - `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/PlayerSurface.kt`
  - `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/StatusBarScrim.kt`
  - `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/Screen.kt`

### Colour extraction (`CoverPalettes`)
1. A cover asks for a palette (`palette = true` puts `RequestKey` in the request extras). When Coil finishes, the **same file** is re-read from Coil's disk cache at 128 px (power-of-two `inSampleSize`, ARGB_8888), on `Dispatchers.IO`. The on-screen bitmap stays a hardware bitmap; there is no GPU read-back.
2. `androidx.palette` runs on the sample. The candidates, in order: vibrant, darkVibrant, lightVibrant, muted, darkMuted, lightMuted.
3. `chooseCoverPalette` picks the first candidate that is chromatic (HSL saturation ≥ 0.25 and lightness in [0.12, 0.88]) and whose **hue family** covers at least 8 % of the total swatch population. A family is all chromatic swatches within 24° of hue.
   - Otherwise it uses the dominant swatch (a grey wash for monochrome covers).
   - Otherwise `null`, and the light becomes `Frost.NoRecord #A7ADB4`.
   - Family rather than single swatch is a measured lesson: a vivid red cover arrives as six small reds and loses to a big dark red shadow.
4. One read gives two products: `cache.put(palette)` (LRU 512) and `RoomBakes.keep(...)`. Then `announce()` bumps a `StateFlow` counter.
5. `prime()` uses any rung already on disk (no fetch). `prepare()` fetches the smallest rung of at least 128 px. Failures are not cached.

### Ground colour maths
- **Page ground** is the `Room`: `Ink #0C0D0F`, then the 1040 dp baked picture (the cover after RoomBake's blur, 1.2× saturation, 0.6 colour blend and the `.72 − lum*.56` exposure), then the veil (Ink at .30 / .76 at 52 % / .92 at the foot), then noise at 6 %.
- "The record lights the top of the screen and is gone by the middle."
- **`RecordLight.color = ColorMath.lerpColor(from, to, ease)`**: a per-channel sRGB blend with half-up rounding. `easeTo` uses 700 ms `tween` on `Css.Ease` and always starts from the current colour. The old colour stays until the new one is known.
  - `settled` (the target) is for things that can't read in the draw phase, such as the text-field caret.
  - The app has one holder, which the player feeds (`follow(artId, source)`). Pages make their own with `rememberRecordLight(artId, source)` and provide it via `LocalArt`; it starts at the cached tint, so there is no ease from grey.
- **Draw-phase lights:**
  - `AlbumLight`: radial gradient `art @ .22 → art @ 0`, centred at (50 %, 22 %) of a 560 dp box, radii 0.7w × 0.55h (an ellipse made by scaling a circle). It scrolls with the list.
  - `HomeLight`: alpha `.26 × (1 − .18)`, centre x at 0.58, radii 0.7 / 0.62, cut off at 0.76, 600 dp tall. A `graphicsLayer` translates it by −scroll; alpha 0 once past.
  - Player: `LitHeight 720`, alpha .22, centre y .34.
  - Feature card ground: `androidx.compose.ui.graphics.lerp(Ink, art, .5)`, which is an Oklab mix, matching CSS `color-mix(in oklab, art 50%, ink)`.
  - Device chip ink: `lerp(Bone, art, .55)`. Play-on row fill: art @ .26.
- **Cross-cover animation:**
  - The colour eases over 700 ms.
  - The room picture crossfades over 1100 ms (`RoomFade`).
  - Both happen in the draw phase only, with zero recomposition (asserted in `MaterialDrawTest`).

### Contrast rules
- **Text:** Bone #F5F3EE, at .72 / .55 / .25 / .09 for the dimmer tones. The dock uses a warmer #F3EEE5 (1 / .52 / .24).
- **Surfaces are translucent white tints:** `surface` .055, `surface2` .085, `Tint3` .12, `line` .08 / .15. A card reads the same over any room. Only `bgSoft` is flattened.
- `fgMute` is only legal on plain bg/surfaces; anything over a wash or artwork takes at least `fgDim` (`Tone.kt`).
- **Ink painted on an extracted colour:** `ColorMath.contrastOn(c) = luminance(c) > .55 ? #0B0A09 : #FFFFFF`, using gamma-encoded `luminance = (.2126r + .7152g + .0722b)/255`.
- The exposure term and the veil guarantee at least 6:1 for text at mid-screen even on a white cover (`RoomBakeTest`).
- `StatusBarScrim` in a room runs at 0.6 strength, a 6-stop fade of `bg`. `PageTop`'s `NameInk` is an Ink 0.55 → 0 gradient behind the collapsing title. Home's room is darker (`ROOM_DARKER .18`).
- **Gradient hue rule:** a fade to clear uses the same RGB at alpha 0, never `Color.Transparent`. `fadeStops` builds such fades with smoothstep stops.
- **`washStops`** (a tint blended into bg): `top = lerp(bg, tint, .55)`; offsets 0 / .25 / .5 / .75 / 1 mixing toward bg by 0 / .35 / .65 / .88 / 1; all opaque. It is an older API; Frost pages use the Room instead.
- **`Elevation`:** there is no shadow scale. Depth comes from the tint steps plus hairlines, and `artShadow` (12 dp, black) only on covers that lift, never on circles.
- **`ArtPalettes`:** 12 pigment triples (deep / mid / bright) for generated covers. The order is load-bearing (hash index). `bright` also lights the room of a record with no picture.

---

## 5. Page templates

### Files
- `uta/core/ui/src/main/kotlin/codes/afk/uta/core/ui/TitledPage.kt`
- `uta/core/ui/src/main/kotlin/codes/afk/uta/core/ui/CatalogRail.kt` (`CatalogRail`, `CatalogTile`, `CatalogGridRow`, `gridTileEdge`, `CatalogItem.key`)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/PageTop.kt` (`PageTop`, `pageTopFoot`, `NameInk`)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/AlbumHead.kt` (`AlbumHead`, `AlbumCover`, `AlbumLight`, `AlbumTop`, `rememberAlbumTitleToken`, `BylineLine`, `MetaLine`)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/ArtistHead.kt`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/FeatureCard.kt`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/PillChip.kt`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/TextField.kt` (`SearchField`)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/Skeleton.kt`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/motion/PageParts.kt`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/motion/ListFlip.kt`
- `uta/feature/detail/src/main/kotlin/codes/afk/uta/feature/detail/DetailPage.kt`, `uta/feature/detail/src/main/kotlin/codes/afk/uta/feature/detail/RowCascade.kt`
- `uta/feature/library/src/main/kotlin/codes/afk/uta/feature/library/LibraryScreen.kt`, `uta/feature/library/src/main/kotlin/codes/afk/uta/feature/library/RowsFlip.kt`
- `uta/feature/search/src/main/kotlin/codes/afk/uta/feature/search/SearchScreen.kt`, `uta/feature/search/src/main/kotlin/codes/afk/uta/feature/search/SearchFaces.kt`
- Tokens: `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Album.kt`, `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Search.kt`, `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Artist.kt`, `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Library.kt`, `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Np.kt`, `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Cards.kt`, `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/TypeScale.kt`
- Rules: `uta/.claude/rules/pages.md`, `uta/.claude/rules/library.md`

### The common frame
```
Box {
  Box(Modifier.backdropSource(own backdrop)) { Room(light); LazyColumn { … } }
  PageTop / AlbumTop   // floating back + ⋮ on GlassStyle.Frost, Top soft strip, one band
}
```
- The page's own backdrop must include a ground (the `Room`), otherwise the strip blurs onto nothing and sharp rows show through.
- **`PageTop`:**
  - Row at `top inset + 2dp`, height 54, side padding 12.
  - Buttons are `IconButton` with `IconButtonGround.Glass`, 44 dp, which is `frostGlass(GlassStyle.Frost)` with the lift shadow.
  - Strip height `pageTopFoot(inset, restBelow) = inset + 2 + 54 + restBelow`. It stops exactly where content rests, so content at rest is never blurred into a band.
- **Large titles** (`TypeScale`):
  - `Disp` 60/0.9, Bold, −0.03 em (Library header);
  - `DispAlbum` 52/0.9;
  - `PageTitle` 30/1, −0.02 em;
  - `rememberAlbumTitleToken` uses 52 if the title fits on one line, otherwise 30 on two lines.
  - `TileTitle` is 14 Medium, −0.01 em. The typeface is Figtree.

### `TitledPage` (See all, sections)
- Calls `PaintsItsOwnRoom()` and builds its own backdrop and `Room()`.
- `LazyColumn` with `contentPadding` top `pageTopFoot(top, 4dp)` and bottom `nav + 150`.
- Item 0 is the name (`pagePart(0, wordsOnly = true)`) plus an optional note (Text13, Bone3, 6 dp above).
- **Collapsing title:** `titleShown = clamp((firstVisibleItemScrollOffset − nameHeight) / 48dp)`, read in the draw phase. It fades the name in between the buttons (`Text15Strong`, ModulateAlpha) with `NameInk` behind it. `nameHeight` is a plain field written in layout.

### `CatalogRail`
- `LazyRow`, spacing 12 dp (`Cards.gap`), horizontal content padding 16 (`Spacing.gutter`).
- Tiles: 150 dp (`Cards.standard`), or 128 (`Cards.small`) on the artist page.
- Keys: `"$tileType/$source/$id"`; `contentType = tileType`.
- One stable `open(key)` lambda per rail, so tiles allocate no closures.
- Each `CatalogTile` uses `rememberCoverOrigin(item.cover, radius = 8dp or GlassPill for artists, title = TileTitle)` and calls `origin.take()` before `onClick`.
- Stations are round and have a spinner disc (`QuietDisc` 40 dp at alpha .7) when busy.
- `CatalogGridRow` and `gridTileEdge(width, cols) = (width − 32 − 12*(cols−1)) / cols`, with one row per lazy item.

### Album / detail page (`DetailPage` → `AlbumHead` + `AlbumTop`)
- **`AlbumHead`** is item 0:
  - `AlbumLight` behind it (560 dp, zero height in layout);
  - cover 244 dp, radius 10, shadow y30 / blur60 / spread20 / .8 (`coverShadow`), placed at `albumCoverTop`, the same foot as the strip;
  - title 24 dp below; byline 12 dp (24 dp round cover plus name, `pagePart(0)`); meta 6 dp (`pagePart(1)`); actions 18 dp (`pagePart(2)`);
  - actions: download/save, Play 64 dp with 6 dp margins, shuffle, radio; gap 10;
  - 18 dp before the list.
- **Parallax ("sink")** in `AlbumCover`'s `graphicsLayer`: `t = clamp(scroll / 320dp)`, `translationY = 34dp*t`, `scale = lerp(1, .84, t)`, `alpha = lerp(1, .45, t)`. `scroll` is `firstVisibleItemScrollOffset` while item 0 is visible, otherwise infinity.
- **Flight target:** `rememberCoverTarget(hero.flight, enabled = inList && sameAsTile, radius = 10dp, title = titleToken, shadow = AlbumPage.CoverShadow)`. A collage cover does not fly.
- **Loading:**
  - The page opens as the tapped tile (preview data).
  - The byline, meta and actions show skeletons (`SkeletonLine`, `SkeletonAlbumActions`), plus `PageSkeleton.rows` skeleton track rows, section headers and a rail.
  - Skeletons are still `surface2` shapes with **no shimmer**.
  - When data lands, the skeletons go in that same frame (never `animateItem(fadeOutSpec)`, which stuck on device). The real content fades in where they stood:
    - byline and meta via `Crossfade(Arrives.fade())`, 180 ms on `EaseOutCubic (.33, 1, .68, 1)`;
    - rows via `RowCascade`: one clock, row *i* starting at `35ms*i`, fading over 240 ms on `Css.Ease`, only the first 8 rows; a layer only while running.
  - `isPageArriving()` holds rows that land mid-push until the page is fully in.
- **Artist page** (`ArtistHero`):
  - hero 410 dp, fading from 58 % to 97 %, a scrim reaching .3 at 85 %;
  - parallax `y +104dp*t`, `scale lerp(1, 1.06, t)` over 410 dp, on one Offscreen layer;
  - the strip appears over 48 dp starting 96 dp down;
  - the flyer goes into a `FlightBed`;
  - `Room(firstComesIn = true)`.

### Library tab (`LibraryScreen`)
- Header: `Disp` "Library" at `top + 12`, start 16 / end 12, plus Find and New-playlist icon buttons.
- Filter pills 18 dp below (`PillChip` with a shared `rememberPillFill()`).
- **`PillChip`:**
  - 34 dp tall (`pillHeight` grows with font size), padding 14, gap 6, row gap 8;
  - quiet ground `Bone @ .09`; selected fill is Bone, ink lerps Bone → Ink;
  - fill alpha 220 ms, ink 250 ms, both `Css.Ease`;
  - **the fill slides** from the previously selected pill's position and width (`PillSlide.arrive`, `localPositionOf`) on `Feels.Snap`;
  - all in `drawBehind`; press scale 0.9.
- **Filtering:** `RowsFlip`/`ListFlip`. Kept rows glide via `animateItem(placementSpec = Snap)`. New rows rise from 10 dp on `Feels.Soft`, 18 ms apart, at most 6.
- No strip at rest; `StatusBarScrim(alpha = scroll/scrimOver)` appears as rows pass under the clock.
- Rows are 72 dp with 56 dp covers.

### Search (`SearchScreen`)
- **The search field pill:**
  - `SearchField` with `frostGlass(GlassStyle.Frost, radius = 999dp)`;
  - 48 dp tall, at `inset + 10dp`, sides 16, padding 14 / 6 (+8 for the placeholder at large fonts);
  - no focus ring; the caret colour is `RecordLight.settled`.
- **Glass setup:**
  - The page has its own backdrop, and the room is clipped to `fieldBottom + 40dp` inside it so the glass has a ground to read.
  - One band holds both the field and a top `SoftBlurStrip` ending 12 dp under the field.
  - The list's top padding is `fieldBottom + 18` for Explore and `+12` for results (the pills scroll with the list).
- **Faces** (Explore / Recents / Results), switched with the design's fade-through:
  - the leaving face fades over 130 ms `EaseOut` as one layer (`partsTogether`);
  - the entering face's rows use `partEnters` with a wait of 70 ms, 26 ms steps and a 16 dp rise on `Soft`;
  - the field never moves; the room crossfades.
- **Featured card** (`FeatureCard`):
  - 392 dp tall, radius 18;
  - picture 17 dp wider than each side and shifted up by 25 % of its size;
  - fades into the ground `lerp(Ink, art, .5)` from 74 % to 84 % (a gradient drawn over it, not a mask, so no offscreen pass);
  - glass panel: the caption is `GlassStyle.Caption` (frost without shadow), radius 13, inset 8, padding 14, reading the card's **own** `rememberBackdrop()`;
  - kicker in `ChipBadInk`, title `PageTitle` on 2 lines, Play 48;
  - no press scale;
  - `FeatureWindow` passes the visible crop to the flight.
- `SkeletonFeatureCard`, `SkeletonMoods`, `SkeletonPills` and `SkeletonTopResult` show only when nothing is on screen.

### Page parts entrance (`PageParts`)
- One clock: `elapsedMs` is written once per frame.
- Part *i* starts at `wait + 26*i` ms (wait 40 for a push, 70 through a fade) and follows `Feels.Soft.at(t)` for alpha and a 16 dp rise.
- Only the first 8 parts enter; later ones simply stand.
- `pagePart(i, wordsOnly)` uses ModulateAlpha for text-only parts, so glyph tails are not clipped. `layerWithRoomAbove` raises the layer for parts that contain their own layers.

---

## 6. Motion tokens and performance lessons

### Files
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Feel.kt` (`Feel`, `Feels`, `Css`)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Motion.kt` (`Arrives`, `RowsArrive`, `Press`)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Poses.kt`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Frost.kt` (timings, `PressScale`)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/token/Sheet.kt`
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/theme/ReducedMotion.kt` (`rememberReducedMotion`, one process-wide `ContentObserver` on `ANIMATOR_DURATION_SCALE == 0`)
- `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/Eased.kt` (`rememberEased`), `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/Pressable.kt` (`PressLayerNode`), `uta/core/designsystem/src/main/kotlin/codes/afk/uta/core/designsystem/component/FramePrefetch.kt`
- Docs: `uta/docs/scroll-performance.md`, `uta/docs/design/frost/SPEC.md`, `uta/docs/design/frost/BUILT.md`, `uta/docs/design/desktop/design-language.md`, `uta/docs/design/desktop/decisions.md`, `uta/docs/design/desktop/decisions/motion.md` (plus `home.md`, `search.md`, `pages.md`, `library.md`, `player.md`, `settings.md` in the same folder), `uta/CLAUDE.md`, `uta/README.md`, `uta/.claude/rules/rules.md` (section 4, Performance)

### Springs (`Feels`)
Each `Feel(response, damping)` maps to `spring(dampingRatio = damping, stiffness = (2π/response)²)`, mass 1. `Feel.at(t, v0)` is the closed-form solution (pinned by `FeelTest`). `progress()` uses a rest threshold of 0.001.

| Feel | response / damping | stiffness | Use |
|---|---|---|---|
| Nav | .44 / 1 | 204 | push, pop, tab body slide, chrome fold |
| Modal | .50 / .90 | 158 | full player opening |
| Sheet | .46 / .86 | 187 | sheet rising |
| Ghost | .50 / .84 | 158 | shared cover/title flight |
| Fade | .30 / 1 | 439 | tab content fade |
| Snap | .36 / .78 | 305 | tab highlight, pill fill, list glide |
| Bounce | .42 / .66 | 224 | switch thumb |
| Press | .32 / .58 | 386 | release after press |
| Soft | .62 / 1 | 103 | parts entering, mini player and toast entrance, lyrics |
| ModalClose / ModalCloseGhost | .46 / 1 and .46 / .92 | 187 | player closing and its cover |
| SheetClose | .40 / 1 | 247 | |
| BackOut / BackReturn | .38 / 1 and .36 / 1 | 273 / 305 | edge-swipe release |
| DragOut / SheetReturn / ModalReturn | .42 / 1, .38 / .84, .42 / .86 | | drag release |

- `handedVelocity(speed dp/ms, left dp) = min(|v|*1000 / max(60, left), 14)`.

### Easings and durations
- `Css.Ease (.25, .1, .25, 1)`, `EaseOut (0, 0, .58, 1)`, `EaseInOut (.42, 0, .58, 1)`, `EaseOutCubic (.33, 1, .68, 1)`.
- Durations:

| Token | Value |
|---|---|
| `ART_EASE_MS` | 700 |
| `ROOM_CROSSFADE_MS` | 1100 |
| `DRIFT_MS` | 42 000 (tick 66) |
| `Arrives.MS` | 180 |
| `RowsArrive` | step 35, fade 240 |
| `FADE_OUT_MS` (fade-through) | 130 |
| `PARTS_WAIT` | 40 / 70; step 26; rise 16 dp; first 8 parts |
| Flip | rise 10 dp, step 18 ms, at most 6 |
| Pills | fill 220, ink 250 |
| Tab | label 220, ink 250 |
| `RowWash` | in 50, out 320 |
| `PressScale.DOWN_MS` | 90 (`Css.EaseOut` down, `Feels.Press` up) |
| Toast hold | 4000 |
| Sheet confirm | 650 |

- Press scales: control 0.90, play 0.91, tab 0.93, tile 0.965, mini player 0.985, row 1 (it washes instead).
- **Reduced motion:** everything snaps, nothing flies (`FlightDeck.enabled = false`), no drift.

### `docs/scroll-performance.md` (Home fling: 5.0 % late to 1.5 %)
- **Method:** release build compiled AOT (`cmd package compile -m speed` and restart), 120 Hz real device, scripted flings, `gfxinfo`; alternate A/B builds and pool the runs; Perfetto traces. Debug builds are about 2× slower and meaningless. The budget is 8.33 ms; the platform deadline is 11.67 ms.
- **Round one:**
  - settled covers painted as the shape (bitmap shader fill) with no clip and no layer;
  - image memory cache raised to 128 MB;
  - `SongShelf` stopped using `BoxWithConstraints`, whose subcomposition can't be split or prefetched (20–34 ms blocks);
  - content capture turned off (semantics walks of up to 12 ms);
  - mini player no longer path-clips;
  - one-line `Text` without a line-height span (faster StaticLayout path);
  - Baseline Profile.
- **Round two:**
  - `TrackRow` as a single `Layout` (5 nodes instead of 15);
  - `Pressable` makes its spring and layer only on the first press;
  - `Text` is one node;
  - one shared painter per glyph;
  - Coil cache 192 MB, enough to hold a whole pass of Home;
  - no invisible shadows;
  - a cover never seen before settles without a fade;
  - `FramePrefetch` corrects the frame time Android 16+ reports, which otherwise disabled prefetch after one late frame.
- **Lessons:**
  - Measure on release and pool runs.
  - A list is only as fast as its row multiplied; make rare things (press layers) only when they happen.
  - Don't draw what can't be seen.
  - One lazy `item` per row.
  - `contentType` means structural identity.
  - Check `FramePrefetch` on every Compose upgrade.
  - Shared-transition lookahead cost about 25 % of the main thread, which is one reason the custom flight exists.

### `docs/design/frost/SPEC.md`
- The source of truth is `hours_uta_frost.html` (base CSS plus a Frost skin). 1 CSS px = 1 dp at 390×844.
- "No brand colour; the only light comes from the record."
- **Glass is rationed** to the mini player, tab bar, search field, sheet, floating back buttons and feature caption. Cards and lists are tints; controls are flat.
- Full token list, the springs table, and the transition table:

| Transition | Pose | Dim |
|---|---|---|
| push | right → top, under → −118 | .26 |
| modal | down → top, under → back (0, 10, .925) | .40 |
| sheet | | .24 |
| fade-through | | |
| tab | ±16 dp | |

- Gestures: 30 dp edge, 9/14 dp start/abandon, 130 dp or .45 dp/ms out; player drag `p = min(1, d/844*1.5)`.
- Shared elements and title timings (34 % / 22–60 %). One departure: page flights go **under** the chrome.
- Room bake recipe; crate and other small motions; device-size "bands, not numbers".
- Priority one: "performance and smoothness of the animations, shared element transitions".

### `docs/design/frost/BUILT.md`
- The API guide to what was built (frost, components, tokens, stage, flights, player, pages).
- Measured lessons:
  - the glass costs about 1 ms at the median on a fling;
  - a page under a transition must be an Offscreen texture (the largest gain);
  - keep a new page's first composition small (Settings' first frame is 19–26 ms);
  - an accessibility service adds about 0.8 ms per frame.
- Decisions:
  - a back page rounds to the sheet's 26 dp radius, not the design's 46;
  - one room at the root with see-through pages;
  - tab bar 22 dp up;
  - reduced transparency is `isCrossWindowBlurEnabled`.

### `docs/design/desktop/*` (pre-Frost desktop mock, 2026-10-16)
These predate the Frost redesign. Their four springs (snappy 380/28, firm 380/32, gentle 210/24, bouncy 320/14) and charcoal/ink themes with an accent are **superseded** on the phone by `Feels` and the single Frost palette.
- **`design-language.md`:**
  - a desk workspace (rail, page, now-playing card), real data only, no audio-tech words;
  - tokens only, accent means "on", artwork is the colour;
  - choreography: open page 300 ms (scale 0.94 → 1, cover flies), back 250 ms, place change 260 ms fade-through, press 0.97;
  - reduced motion becomes a 150 ms cross-fade;
  - restraint: no shimmer, no idle loops, no parallax;
  - a review gate.
- **`decisions.md`:** an index of per-area decisions. The cover "holds a column, lit from its own picture"; the card grows into the player.
- **`decisions/motion.md`:** springs solved in closed form from the current value and velocity (interruptible); only the cover travels between pages and nothing slides; one value drives the card-to-player morph; reduced motion described.
- **`home.md`, `search.md`, `pages.md`, `library.md`, `player.md`, `settings.md`:** layout and state decisions per area for the desktop mock.

### Design rules in `CLAUDE.md`, `README.md` and the rules files
- No Material at all. Tokens only: no raw `Color`, `.sp` or `.dp` outside the token and theme files.
- 12 semantic colours and 6 tones; 4-pt spacing grid with no s7/s9/s11; list bottom inset on `contentPadding`.
- **Every spring is a `Feel`**; non-spring values use a `Css` timing.
- Shadows only from the design (Frost lift and sheet shadows, `artShadow`).
- **Glass rationed**; nothing else blurs live, except the Lyrics page's step blur. A baked blur (`RoomBakes`) is not a live blur.
- Gradient hue rule (`fadeStops`; never `Color.Transparent`).
- **The review gate:**
  - every animation in the draw phase (`graphicsLayer`, `drawWithCache`, `Animatable`) with zero recomposition per frame;
  - flags are `derivedStateOf` over the animation, never a separate boolean;
  - motion must explain something;
  - one item per row; gallery entry for every component;
  - haptics on 4 actions only;
  - no system dialogs or toasts.
- Measure on a release build at the real refresh rate (8.33 ms at 120 Hz), and use `tools/perf/speed.sh` (compile, then restart).
- `rules.md` section 4: performance is priority one; nothing recomposes per frame.
- README: one dark palette, Figtree, `:design-lab` gallery as the review gate.

### Porting notes for Velvet
- **TV / Fire OS:** API 28–30 has no `RenderEffect`, so glass falls back to `Frost.Solid` and the strips to their ink. The Room (a baked bitmap) and `RecordLight` work on every API.
- **No touch on TV:** the gesture paths (back scrubbing, `flyUnderFinger`, chrome fold via nested scroll) are touch-specific. `fly()` / `land()` and the key path of back (`backGoesOut` with 0 movement) still apply.
- **Minimum set to port:** `FrostGlass.kt`, `Backdrop.kt`, `GlassAvailability.kt`, `SoftBlurStrip.kt`, `Room.kt`, `RoomBake.kt`, `RoomBakes.kt`, `Tooth.kt`, `RecordLight.kt`, the `Frost` token object, `CoverPalette.kt`, the `flight/` folder, `PageStage`/`StageState`/`StageMotion`/`CoverFlights`, `PageParts`, `BackCorners`, and the `Feel`/`Css`/`Poses` tokens.