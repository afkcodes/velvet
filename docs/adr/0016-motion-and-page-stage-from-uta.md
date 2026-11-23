# 0016 Motion and the page stage from Uta

Status: Accepted (2026-11-23). Takes up the motion part of ADR 0012 that 0013 superseded and 0015 left out; ADR 0006
(Navigation 3 for the back stack, saved state and ViewModels) stands. Flights between pages are still not adopted.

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
- Not adopted: Uta's cover flights (the title page's key already carries the tapped card's picture and its hero shows
  it until the title's art comes; the flight itself is still to come) and its modal player.
