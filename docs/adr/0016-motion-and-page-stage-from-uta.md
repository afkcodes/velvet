# 0016 Motion and the page stage from Uta

Status: Accepted (2026-11-23). Takes up the motion part of ADR 0012 that 0013 superseded and 0015 left out; ADR 0006
(Navigation 3 for the back stack, saved state and ViewModels) stands. Uta's cover flights were adopted with it on
2026-11-23 (see "Cover flights" below).

## Context
The owner: "the animations are missing for everything, the navigation bar switches and all other places we need the
same animations and transitions like uta." Velvet's phone cut between tabs and pages, ripples or nothing answered a
press, and pictures and data popped in. Uta, the owner's music app and Velvet's design sibling (ADR 0015), has a
measured motion system on the same POCO F4 at 120 Hz, and its source is the owner's to reuse.

Uta does not use `NavDisplay`: its one `AnimatedContent` runs two pages on one transition's clock, so a page cannot
follow a finger 1:1 and carry its speed into a spring, and the page under is composed anew at every pop (Uta measured
41 to 48 ms on that frame). Uta's page stage keeps one value a page instead.

## Decision
- **Uta's tokens, number for number** in `:core:designsystem/motion`: `Feel` (a response and a damping, Compose's own
  spring, `FeelTest` holds it to the design's curve) and `Feels` (`Nav`, `Fade`, `Snap`, `Bounce`, `Press`, `Soft`,
  `BackOut`, `BackReturn`; the rest come with the moment that needs them), `Css` (`Ease`, `EaseOut`, `EaseOutCubic`),
  `PressScale`, `Poses`, `Arrives`, `RowsArrive`, `PageParts`, `FingerSpeed` and `rememberReducedMotion`. TV keeps
  `VelvetMotion` for its focus spring and glides.
- **One pressable** (`pressable`, `Pressable`, `rowPress`): scale only, no ripple, down from the finger's landing in 90
  ms on `EaseOut`, back on `Press`, read in a layer's block; a surface at rest has no layer, animation or coroutine.
  Rows wash instead. It replaces `PhonePress` and every `clickable` on the phone.
- **The tab bar** (`TabBar`): one highlight travels on `Snap`, x and width together; the chosen label opens on the same
  spring, its opacity over .22 s and the glyph's ink over .25 s; Velvet's Remix line glyph cross-fades to its fill on
  that same .25 s. Only the bar re-lays out while a choice lands; nothing recomposes.
- **The page stage** (`PageStage`, `StageState`, `TabStacks` in `:core:navigation`, which now depends on
  `:core:designsystem`): a stack per tab, each tab keeping its pages, scroll and ViewModels (every stack decorated by
  Navigation 3's own decorators, entries keyed by root, depth and key); a push comes in from the right on `Nav` over
  the page under, which goes to −118 dp under a .26 dim and the pushed page's shadow; a pop is the reverse; a tab change
  fades in on `Fade` and slides 16 dp from its side; the back gesture follows the finger and goes past 130 dp or .45
  dp/ms on `BackOut` with its speed, else returns on `BackReturn`; a moving page is an offscreen texture; each page has
  its own back dispatcher, enabled while it is on top. Reduced motion lands pages and makes a back swipe a cross-fade.
  The TV keeps `NavDisplay` over one stack.
- **Chrome under its root.** Velvet's pushed pages hide the tab bar, which Uta's never do. The nearest Uta pose is a
  page coming over everything under it, so the tab bar is drawn as the tab root's chrome (`stageChrome`): it goes to
  −118 dp with its root under the same dim and shadow, cut at the incoming page's edge. It stays outside what its glass
  reads.
- **Content arriving**: pictures from the disk or the network fade in over `Arrives` (Coil's crossfade, as Uta's
  covers; none from memory); Home, Search and Library fade in over `Arrives` where they replace placeholders; the
  stream list's first answer cascades on `RowsArrive` (Uta's album rows) and later sections fade in; a pushed page's
  parts enter on `Soft`; the hero settles on `Nav`, its words moving with their page (the owner turned down Uta's crate
  words, 2026-11-23) and its dots following the pager while drawing; quality badges arrive over `Arrives`; the switch moves on `Bounce` with Uta's track and thumb timings;
  Library's list pills slide their fill on `Snap`; My List's glyph pops from .6 on `Press`, as Uta's like.

## Consequences
- Pages under the stage stay composed while they are a tab's top or under the page on top: back and tab changes have
  nothing to compose. A page out of view draws nothing and hears no back.
- The phone's back stack is now three saved stacks (four on the first run, Setup's), and Settings, a title's page and
  the player open on the tab they were asked from. The TV's navigation is unchanged.
- **A page that keeps the tab bar.** A title's page belongs to the tab it was opened on, so the tab bar stays over it
  with that tab active (2026-11-23). Its entry says so (`StageMetadata.keepsTabBar()`): the tab bar holds still while
  the page pushes in over its root, and from then on the page carries it as a root does (pages pushed over it, such as
  the player, take it under with the page). Every other pushed page still hides it.
- New motion takes a Uta number or names the Uta moment it borrows; `motion/` grows only with a moment that needs it.
- **Orientation by destination.** The pages you browse (Home, Search, Library, Settings, Setup, a title's page) are
  portrait, whatever the phone does; only the player turns, to the sensor's landscape. The app
  asks for it from the page on top (`PhoneOrientation`), not the manifest, so the player keeps turning. Uta never
  turns, so the one hop into and out of the player is its reduced-motion cross-fade (on `Feels.Fade`, the page under
  staying in place): a page sliding across a turning screen reads as neither (`StageMetadata.crossFade`).
- **One sheet.** Uta's sheet came with the title page (2026-11-23): one `SheetHost` over the pages and the tab bar,
  raised through `LocalSheet` (the sources, "⋯"), on `Feels.Sheet`, `SheetClose`, `DragOut` and `SheetReturn`, dismissed
  by a pull past 110 dp or faster than .5 dp/ms, the dim, Back or an action. The TV's equivalent is a side panel
  (`TvSidePanel`) on the same springs.
- Not adopted: Uta's modal player (and the flights to and from it), and its title flights (a card's name does not fly:
  the title page names a title with its logo).

## Amendment: cover flights (2026-11-23)
The title page came, and with it Uta's cover flights, ported into `:core:designsystem/flight` (the engine and the
cards' and heroes' sides of it, because the cards live in `:core:designsystem` and `:core:ui`, which cannot see
`:core:navigation`) and driven by the page stage.
- **What flies.** On the phone, a card that opens a title (Home's posters and the hero, Search's top result and its
  posters, the Library's My List, See all, the title page's "More") hands its picture to the title page's hero: tapped,
  the picture lifts and flies, on `Feels.Ghost` (.5, .84) with Uta's flyer shadow (`Poses.FlyerShadow`, `0 26 50 -22`
  at .7, crossfaded with each end's own over 48 dp), to where the hero's art stands, cropped as the hero crops it
  (`object-position: 50% 30%`) and coming to its fade at the foot; its corner goes from the card's 8 dp to none. Only
  the card pressed flies (by its place in the composition, against its page); the TV has no stage and nothing flies.
- **The card's own picture, both ways** (Uta's `motion.md` §2): the hero shows the title's backdrop once it has come,
  not the poster that was tapped, so what flies is the card's render node, scaled, never a second picture. Going home,
  it takes the hero's place from the first frame and flies back to the very card.
- **Hand-over.** While it flies the card and the hero are hidden. It lands when its spring and the page's arrival have
  both come to rest; the hero (its art, the five blurs and the shade of `FlowingBlurArt`) is then shown under it and the
  flyer fades over it in `Arrives` (180 ms): the blur appears as it lands, not before. A card, on the way home, is the
  flyer's own picture, so it lands in one frame.
- **Drawn on the page, in a bed** (Uta's `FlightBed`): the hero's words, buttons of frost, Back and "⋯" stand on it, so
  the flyer is drawn in the hero's place under them and inside what their glass reads, at the stage's coordinates as
  the page moves; the page carrying it is not drawn as a texture while it does.
- **Home's hero keeps its place.** Its art is the ground of its page, with the words and buttons on it: it is never
  hidden, and its flyer is seen only over the title page, which slides in over the art where it stands.
- **Back** (button, key or swipe) flies it home if both the card and the hero stand in view (40 dp in from the top and
  the foot, Uta's `inView`); a card scrolled away or no longer composed, or a hero scrolled off, and the page just pops.
  A finger on the back gesture lands whatever is in the air. A page stays on the stage until what is in the air has come
  down. Reduced motion: nothing flies.
- **Nothing recomposes while it flies**: one `Animatable` holds the picture's rectangle and one its corner, read only
  in the bed's draw; ends hide in the draw phase. The cards that open a title carry the flight's key
  (`FlightKey`: the title's type and id), and Search and the Library now hand the title page the poster that was tapped,
  as Home does, so the hero has the picture the flyer lands on.

## Amendment: the flyer becomes the hero (2026-11-24)
The owner: "The blur in the hero around the details on the title page comes late after the navigation, which feels
like a flash", and going home "the name of the title comes late as an overlay". Filmed on the POCO: the flyer, the
tile's sharp picture alone, came down about 100 ms after the tap with the title's words already on it, and the hero's
blur and low shade then faded in under them over the 180 ms hand-over; going home the flyer carried the picture alone,
and the tile's shade and logo appeared in one frame as it landed.
- **What flies is all of the card's picture box**: the picture uncut, and what stands on it, its foot shade and its
  logo (or its name), recorded apart (`CoverOrigin.overlayModifier`). A tag over the picture and the caption under it
  stay where they are; only the box is hidden while it is away. What stands on the picture is the card's alone, so it
  is on a shorter curve of the same flight (`overlayShare`): leaving the card it is gone by 35 % of the way, eased
  (`Css.EaseOut`), so no ghost of the logo follows the picture up (the architect saw one for 60 % of the flight);
  coming home it comes in from 65 % and is whole as it lands, so the card still takes over in one frame.
- **The flyer carries both looks.** A hero gives its flight its look, the very bitmap it draws in its place
  (`rememberCoverTarget(look = …)`). On the flight's own progress (`Feels.Ghost`) the flyer cross-fades, in the draw
  phase, from the card's drawing into that look (`lookShare`: the look under, the card's drawing over it in a layer of
  the bed's at what is left of it; where the look does not reach, a poster's top and foot, the card's drawing stays
  whole), so it comes down as exactly what the hero draws. It is drawn one frame at rest, then the hero is shown and the
  flyer goes in the same frame: no fade, and nothing on the page changes after. Going home it is the reverse: it leaves
  as the hero's look and comes down as exactly the card, shade and logo and all.
- **The hero's look is baked before take-off, off the main thread.** The title page's hero is `FlowingBlurArt`'s look
  baked in software (`prepareHeroArt`: the art read at the hero's size, cut as the hero cuts it, and its five blurs,
  each at the smallest size that holds it as the platform's blur does, three box blurs on premultiplied colour;
  `bakeLook`: those composed for where the words stand, each band drawn only where it shows). It is within 5 of 255 of
  the live look (mean under 1), so the page looks as it did. The heavy part starts as a finger presses the card
  (`rememberHeroLookPrewarm`, as `VideoFrames.prepare` warms the player; the press, which the platform reports once it
  is not a scroll), with the hero-sized logo, so the page's words stand where they stay from its first frame; the rest
  is baked once the words are laid out. The flyer takes off once the card's drawing is recorded and the look is baked,
  or one frame later without it; a look that comes later grows in over the rest of the way from wherever the flyer is,
  one that comes only after it has landed grows in where it rests (a second and a half at most), and a hero that gets
  none is shown under the flyer, which fades over it in `Arrives` as before. A hero waits hidden from the tap until the
  flyer lands on it. The latest art and the latest two looks are kept, so a title opened again has its look at once.
- **The words' anchor is final**: the blur is anchored to the words once they stand where they stay (their logo's shape
  known) and never moved. The badges' row keeps its place while their answer is unknown, and they fade in when it
  comes; a video already known to carry none (#17's cache, fresh or stale: `QualityRepository.known`) is laid out with
  no row from the start. Decided once for each video the page plays, so the words never move for it.
- **The corner's spring** (`Feels.Ghost`) goes a little past the hero's square corner, and a path given a corner below
  none is empty: the flyer was cut away for the last few frames before it landed, a flash of its own. The corner is held
  at none.
- **Measured** on the POCO, profile build, 120 Hz, `gfxinfo` over ten trips from a Home tile to its page and back with a
  real press: before, 2.72 % and 2.43 % of frames past their deadline, p99 40 ms; now 2.04 %, 1.94 % and (with the
  shade and logo on their own curve) 1.85 %, p99 19 to 20 ms,
  and 1.65 %, p99 18 ms, over nine trips through three titles whose looks were not kept (GPU p95 6 ms, 4 to 5 before).
  The hero no longer draws five live blurs in its first frames nor reads them back on the main thread. Off the main
  thread a cold title's art is read in 17 to 34 ms, blurred in 43 to 69 and baked in 23 to 29; its look came 6 to 22 %
  of the way into the flight and grew in from there, and a title opened again had it at take-off. Every landing was the
  one-frame swap. Filmed at 30 ms steps: no blur comes in after the landing, and the tile's logo is on every frame of
  its landing home.

## Amendment: the bed stands behind the list (2026-12-07)
The owner, on the phone, after the Hanji rebuild (ADR 0020): "the shared animations the poster fly and back does not
work". Filmed on the Motorola: tapped, the tile went blank and the picture showed only inside the title page as it slid
in; on Back the tile stayed a hole while nothing was seen flying, and came back in one frame.
- **Why.** The Hanji title page (#135) moved the hero's picture and its bed into its lazy list, the list's first item.
  A lazy list clips what it holds to its bounds (Compose's scroll clip: at its top and foot, and sideways only 30 dp past
  its sides), so the flyer, drawn in the bed but flying over the page under, was cut at the title page's edge. The
  engine's tests flew into heroes of their own making, which stood behind their list as the title page's had
  (`TitleStage`), so none of them met the page that changed.
- **The bed stands on the page behind its list, never inside anything that scrolls**; the hero, the flight's end, stays
  in the list, and its words stand over the bed as before. `TitleFlightTest` flies a real tile into the real title
  page, moved half way as a push has it, and home again; it failed before this and passes now.
- **The tile's hairline flies with what stands on its picture** (`.vv-art::after`, over the foot shade as the mock draws
  it): on the picture it opened with the flyer, a frame of the tile's edge riding inside it both ways.
- **The flight's corner is Hanji's art's** (12 dp) unless a card says otherwise; it was Uta's 8 dp.
- **A person's films fly too.** Their poster learns its page only once Velvet's id for it is found, after the tap: the
  page takes it with that key just before it opens (`rememberLateCoverOrigin`, `CoverOrigin.take(key)`).
- **Measured** on the Motorola (profile build, adaptive 60 to 120 Hz): ten trips from a Home tile to its page and back,
  1,037 frames, 0.39 % janky, p50 5 ms, p90 8 ms, p95 9 ms, p99 13 ms, GPU p95 6 ms. The flyer flies over Home both
  ways from Home's rows and hero, Search's results and top result, the Library and a title page's More; each lands as
  the hero and comes home as the tile, logo and corners whole, in one frame.
