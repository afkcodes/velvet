# Velvet: design spec (v0.1)

Working name. A private, native Android phone, Android TV and Fire TV player for Stremio add-ons
(AIOStreams and any other add-on link). No Stremio account or Stremio servers needed. Personal use,
private repo. The interactive prototype is
`design/prototype/index.html` (rebuild with `python3 -I tools/build.py <scratch-dir>`).

## Marquee: the current visual system (v0.19, 2026-11-22)

**This section wins over everything below it that disagrees.** The owner rejected the fog-glass,
cover-tinted, Mona Sans look on the device and chose direction A, **Marquee** (Apple TV-like), from
four mockups. Every screen is mocked up on phone and TV in `design/marquee/` (published:
https://claude.ai/artifact/ARXkBAvTMzVjdqZprv3uPc); its CSS is the source of every value. CSS px
are dp. Supersedes v0.14-v0.18 and ADR 0012's frost material and Room (ADR 0013).

- **Stance:** the artwork carries the screen, the chrome stays quiet, one white button says what to do
  next. Cinematic, quiet, premium; dark but never gloomy. No glass panels: over a picture, a dark shade
  (gradient of the page colour or black), and (v0.20, owner) the hero's picture goes softly out of focus
  behind its text and buttons, as in the Apple TV app (`HeroArt`, Android 12+). No colour tinted from covers.
- **Colour:** page graphite `#0E0E10`; card and field `#1B1B1E`; text `#F5F5F7` at 100 %, 68 %
  (secondary) and 48 % (tertiary, so it passes AA on page and cards); lines white 8 %; the one action is `#F5F5F7` with page-colour
  text; secondary buttons white 14 %; pills white 10 %; Instant / connected `#6FD39A`; not cached
  `#F2BF5E`.
- **Type:** Figtree (OFL; rounded geometric, owner's choice over DM Sans) 400 / 500 / 600, DM Mono 400 for release names only. Phone: page title
  34/600 (-0.035em), section 20/600 (-0.02em), body and titles 15, facts 13.5, eyebrow 11/600 caps
  +0.1em, nav labels 11/500. TV: the same roles one step larger (see the TV files). Tabular figures.
- **Shape:** buttons 52 dp tall (TV 46), radius 12; pills 34 tall, fully rounded; icon buttons are
  circles (40 on art, 48 in action rows); posters and stills radius 10, posters without captions on
  Home; grouped lists on cards radius 14; badges (4K, DOLBY VISION, ATMOS) 10/600 caps with a
  1 dp outline at 38 %.
- **Home:** full-bleed key art (610 dp on phone) with the title logo (dark logos drawn as light
  silhouettes), eyebrow, facts, badges, white Play + a 14 % square for the watchlist, page dots;
  Continue Watching as 256x144 stills with progress and "S3 · E4 · 18 min left"; catalogs as
  128x192 posters. TV: the art fills the screen, text and buttons on the left over a left and bottom
  shade, top bar of text tabs centred, a row of 16:9 cards peeking at the bottom.
- **Navigation:** phone: a solid bottom bar (page colour at 98 %, top hairline), four items with
  icon and label, the current one white, others at 48 %. TV: a top bar (brand left, Home, Movies,
  Series, Library centred, search and settings icons right), current in white.
- **TV focus:** size (x1.07) and a soft shadow; never a border. Cards keep the focus style setting.
- **Detail:** the same art; one dominant action that says what it plays ("Resume S2 · E3", "31 min
  left" under it); round actions with labels (watchlist, trailer, releases); season pills; episode
  rows with still (progress or a watched tick), number, title, runtime, date, two-line summary;
  cast as name cards; About as a two-column list.
- **Streams:** a "Best for this phone / TV" card first, with the reason in a sentence (what plays in
  Dolby Vision, what reaches the receiver or is mixed down), then releases grouped by quality: mono
  release name, fact chips, Instant or not cached, size, play. An add-on that did not answer gets a
  row with Try again.
- **Search:** people as well as titles; top result as a still with its logo; per-add-on "cannot
  search" lines. TV: a letter grid beside the results.
- **Library:** Watchlist / Continue / Watched pills with counts; a three-column poster grid (six on
  TV) with New episode tags, progress and watched ticks.
- **Settings:** grouped lists on cards: add-ons with their state, playback choices in plain words,
  toggles for two-state options; on TV, categories on the left.
- **Player:** controls on a shade over the picture: back, title and format, lock and cast; skip
  back 10 / pause / skip forward 10 in dark circles; scrub bar with buffer; times played and left;
  audio and subtitle chips named in full; Releases; "Ends at 22:56". TV: the same along the bottom.
- **Kept from below:** the playback engine and picture-and-sound rules, the platform (no Stremio
  account), D-pad behaviour, logos rule, Phosphor icons, always solid (Fill), WCAG AA.

## Brief

- **Platforms:** Android TV / Google TV / Fire TV at 1920x1080 (dp = px / 2), D-pad only; Android
  phone at 412dp. One APK, UI chosen at launch.
- **User:** on the couch at night with a remote or phone; pays for Real-Debrid, TorBox and Usenet;
  wants to be watching within seconds and trust that it will play.
- **The one idea:** press play with confidence. What to watch next is always first; picking a
  stream is a glance, not a read.
- **Mood:** cinematic, calm, effortless. References: Apple TV app, Infuse, Netflix.
- **Language and mode:** custom product (not Material chrome), Android behaviour kept: system Back,
  D-pad focus, 48dp touch targets. Consumer mode on every screen.
- **Appetite:** confident. Familiar structure, new ideas in the stream picker and the season view.

## Direction

**Stance: projection room.** True black; the artwork is the only light. One accent per title,
sampled from its artwork (Android `Palette`, Vibrant swatch, skin tones down-weighted), spent only on
focus glow, the primary button and progress.

| Screen | Signature move | Bespoke element |
|---|---|---|
| Home | Backdrop of the focused title fills the top 58%, its colour spilling onto the black | Continue watching cards that resume on OK and open details on hold-OK |
| Detail | Title logo over the backdrop, one tinted primary that says what it will play | Episode rail that carries every state: check for watched, progress for started, a dated tile and blurred still for not aired. Season tabs + "2 of 10 watched · E4 airs tomorrow" |
| Streams | Quality ladder: 4K / 1080p / 720p / SD with ready dots | **Bitrate bars against your connection**: Mb/s = size x 8000 / runtime, one vertical line at your measured speed; bars past it hatched with "May buffer" |
| Player | Controls only, full-bleed frame | **Up next with the same release**: countdown ring, release group and source, then auto-plays. **Playback info** panel: DV profile, audio format and passthrough, display mode, buffer, engine |
| Setup (TV) | The pairing code at display size | QR opens a setup page served by the TV on your LAN; paste the AIOStreams link on your phone. One-time "Import from Stremio" |
| Streams (extra) | | **Compatibility line per release**, computed from the detected TV, receiver and device: "Profile 7 converted to 8.1", "TrueHD Atmos sent untouched", "DTS-HD MA arrives as DTS core on this stick", "No HDR10 layer: colours look wrong on this phone" (sorted down) |

Runner-up idea (cinema ticket stubs for releases) lost: decorative, and it hid the size and bitrate
behind a metaphor.

## Visual system

| Token | Value | Use |
|---|---|---|
| ground | `#000000` | Every screen (user asked for true black; OLED and projector friendly) |
| s1 / s2 / s3 / s4 | `#0C0C0E` / `#161619` / `#212125` / `#2E2E33` | Sheets, focused rows, tracks, chips |
| line | `rgba(255,255,255,.09)` | Hairlines between rows |
| fg / fg2 / fg3 | `#F2F2F3` / 78% / 64% | Text roles; every text passes WCAG AA on black, including when dimmed by focus (checked by `verify.sh`) |
| tint | sampled per title, e.g. The Odyssey `#E18F70`, Dexter `#5BACF6`, Slow Horses `#79D1D8` | Focus glow, primary button, progress |
| ready / warn / bad | `#5EE08F` / `#F3B450` / `#FF7A7A` | Cached, not cached or may buffer, failed |
| hatch | 135deg stripes, white 17% | Not aired, credits, over-connection bitrate |

**Type:** Mona Sans (variable, `wdth` 75-125), one family in two cuts. Display and labels at width
112-125%, text at 100%. Weights 400 / 500 / 700. Tabular figures everywhere; units shrunk to 60% in
fg3 ("9.8 GB", "25 Mb/s").

| Role | TV (px at 1080p) | Phone (dp) |
|---|---|---|
| Display (tier, code, page title) | 48-104, 700, wide | 34-40 |
| Title | 28-34, 600 | 18-20 |
| Body | 26, line 1.45 | 14-15 |
| Label / eyebrow | 17, 600, uppercase, +0.1em, wide | 10.5-11.5 |
| Data | 22-30, 500, tabular | 13-18 |

**Shape:** buttons are pills (fully rounded), icon-only buttons are circles. Radius 6 for data badges, 12 for cards and list rows, 20 for overlays, 28 for sheets. Icons: Phosphor (MIT), outline
(Regular) at rest and Fill when the item is focused, selected, current or on; transport (play, pause,
skip) and status icons always Fill. Compose: both weights as ImageVectors, swapped by state.

**Focus (TV): no borders anywhere.** Three directions are live in the prototype (Focus style switch):
- **Projector (recommended):** house lights down. Every other card drops to 42% brightness, the focused one
  springs to 1.12 with a slight overshoot, spills its own colours onto the black (a blurred copy of its
  own artwork behind it) and catches one glint as it arrives. List rows light from the left in the tint;
  other rows step back to 50%. Compose: graphicsLayer scale/alpha, a pre-downscaled bitmap for the halo
  (no RenderEffect, so it runs on Fire OS / Android 11), an animated gradient for the glint.
- **Loupe:** the row magnifies like a loupe over a contact sheet: focused 1.16, neighbours 1.08 and 1.025
  (half that growth on wide cards), spacing opens 30 / 12 / 3 px to make room.
- **Depth:** the card swings in from the direction you moved (rotateY/rotateX spring), its logo floats
  forward off the artwork, the shadow falls away from the direction of travel.
 Rows keep the focused
card pinned left and remember their last position. Navigation is a top bar of light type over the artwork (Search icon, Home, Movies, Series, Library, Settings icon): current page in white, others at 60%, focus adds a 3px underline in the title's tint. No panel and no dimming. Down returns to where you were.
OK = primary action; hold OK = second action (CW card: details; poster: play or resume).

**Logos:** use Cinemeta logos; if the logo's mean luminance is under 0.33, render it as a white
silhouette (Severance, Tulsa King, The Odyssey would vanish otherwise).

**Fog glass:** only where something sits behind it. A dissolving frosted cloud behind the hero and detail
text (blur 30, darkened, radial fade, no edges); a frosted band behind the top navigation; frosted panels
for the player's up-next, info, chips and toasts; the phone's stream sheet and hero base. Never on cards
or lists. On Fire TV (Android 11, no RenderEffect) the hero fog is a pre-blurred copy of the backdrop and
player panels fall back to a darker translucent fill; real backdrop blur on Android 12+ (Compose: Haze).

**Motion:** Loupe and the row scroll share one curve with no overshoot; the row scrolls straight to where
the focused card will end up (spacing computed first), so each press is one glide of about 400 ms.
`prototype/tools/motion.mjs` records every frame in real Chrome and reports reversals, overshoot and
late movement.

## Picture and sound (playback engine)

| Capability | How |
|---|---|
| Dolby Vision 5 / 8.1 | Hardware decoder through Media3 on DV devices; profile 8.1 falls back to HDR10 elsewhere |
| Dolby Vision 7 (UHD Blu-ray remux) | Convert the RPU to 8.1 while playing with libdovi in a native bridge (Kodi ships the same idea as "Dolby Vision compatibility mode"); drop the enhancement layer |
| Dolby Vision 5 on non-DV screens | No HDR10 layer, so warn in the picker and rank it last |
| HDR10, HDR10+, HLG | Passed to the display; HDR10+ shows as HDR10 when the TV lacks it |
| Atmos (DD+ JOC, TrueHD) | Bitstream passthrough to the receiver via HDMI; checked against Android's reported audio capabilities |
| DTS, DTS-HD MA, DTS:X | Passthrough where the device allows (Fire TV Stick 4K Max: DTS core only); otherwise FFmpeg decode to multichannel PCM |
| Frame rate and resolution | Switch display mode to the content's rate (23.976 / 24 / 25 / 50 / 59.94) and back on stop |
| Subtitles | SRT, PGS, VobSub, WebVTT; full ASS/SSA styling through libass; OpenSubtitles add-on; offset and style |
| Engines | Media3 ExoPlayer primary (hardware, HDR, passthrough, tunneling); libmpv fallback for odd codecs and anime typesetting; hand off to an external player as last resort |

## Platform: no Stremio account

- **Streams and catalogs:** the Stremio add-on protocol (manifest, catalog, meta, stream, subtitles).
  AIOStreams is the main stream add-on; any other add-on link works too.
- **Metadata:** Cinemeta (an add-on) to start; TMDB can add recommendations and cast later.
- **Library and progress:** stored on each device and synced through AIOStreams' Jellyfin-compatible
  media server (watch state both ways); AIOStreams can forward plays to Trakt.
- **Debrid and Usenet keys:** live in AIOStreams; the app only reads account status for expiry warnings.
- **Setup on TV:** the app serves a small LAN page (pairing code + QR) so links are pasted on the phone.

## States designed

Not cached (amber, "Download first"), may buffer (hatched bar), no streams from the chosen sources,
episode not aired (date, blurred still), spoiler blur for unwatched stills, search with no results,
Usenet payment failed, sign-in waiting and approved, keep-one-source guard.

## Feedback log

- v0.2: removed the season strip above the episodes (the dashed "not aired" segments read as broken).
  Its information moved into the season header line and the episode cards. Unaired cards no longer
  use hatching.
- v0.3: side rail focus was a full-width white slab and hero text showed through behind the labels.
  Now a soft pill hugging the label, a solid panel, and the screen dims behind it.
- v0.4: the side rail still did not match the cinematic tone; replaced by a top bar of light type over
  the artwork. All icons switched to solid (Material Symbols Rounded, filled).
- v0.5: focus ring removed. Focus is now scale and light; three directions to compare (Projector,
  Loupe, Depth). Rows fade out at the left content edge instead of peeking into the margin.
- v0.6: focused cards overlapped headings, neighbours and the left margin. Fixes: scale grows right from
  the left-pinned card, wide cards scale half as much as posters (1.06 vs 1.12), 40px under row headings,
  26px above labels, Loupe scales the artwork only. `prototype/tools/verify.sh` focuses every item on
  every screen in every style and reports overlaps, clipping and margin bleed: currently no issues.
- v0.7: focus glows were sliced by edge masks; masks replaced by soft curtains over the margins (checker
  now also tests glow clipping: 123 cases before, 0 after). Secondary text raised to pass contrast when
  dimmed. Fog glass added. Buttons are pills and circles. Loupe's double motion and overshoot removed
  (before: 42 px overshoot, settles at 780 ms; after: none, about 400 ms).
- v0.8: Material Symbols left search, check, plus, arrows and close as outlines even when filled; switched
  to Phosphor Fill so every icon is solid.
- v0.9: Phosphor outline at rest, filled when active.
- v0.10 (no visual change): spec aligned with the prototype and the build plan: Loupe scale is 1.16 (set
  when the jump was fixed), progress syncs through AIOStreams instead of Trakt directly. The prototype
  dataset now lives in `prototype/data/`, so `python3 -I prototype/tools/build.py` rebuilds it.
- v0.11: app icon. The first icon (a play triangle in a square) read as generic. Four directions were
  explored (Curtain, Beam, Monogram, Beam on velvet; board: https://claude.ai/artifact/9m1MXxyqS7ZHN63Veom3WR);
  the owner chose Beam on velvet, refined as 4A: a wide warm projector beam rising in a V from one
  point of light, running off the top of the frame, dust in the light, a warm spill on oxblood velvet.
  Adaptive icon (velvet background layer, beam foreground layer, themed glyph) in `app/src/main/res`;
  the artwork and the TV banner source are in `design/brand/`.
- v0.12 (phase 2 M4 review): a resting primary button is the tint at brightness .72 and saturation .9 with
  dark ink; for darker tints that is about 4.3:1, which passes as large text (the TV label is 25 px at
  1080p, and the prototype's verifier counts 24 px and up as large). To keep the detail beside it
  ("1 h 38 min") large too, it now uses the label size instead of 22 px. Focused TV primaries and all
  phone primaries meet 4.5:1.
- v0.13 (phase 2 M4b): all three focus styles are built (Projector, Loupe, Depth), switchable in one place.
  Decisions from the review: Depth's sheen stays at 25% after its sweep (as the prototype's `forwards`);
  the floating logo gets a soft plate shadow, since a silhouette shadow needs RenderEffect (not on Fire OS);
  Loupe dims unfocused rows to 62% only while a card in another row is focused; rows are full-bleed with
  the 48 dp edge as padding, and no card is ever displaced left of it (Loupe opens to the right at a row's
  start).
- v0.14 (owner, on the phone build, reference: the owner's Uta app): the phone Home becomes more immersive.
  The hero is about 74 % of the screen, full-bleed under the status bar, with 0.5x parallax; below it a
  heavily blurred, darkened copy of the hero artwork continues behind the first rows and fades to true black,
  so rows sit in the film's light. The hero's Play and info buttons are fog glass (blurred artwork behind,
  white 16 % fill with a 22 % title-tint wash, a hairline highlight on the top edge, white text at AA)
  instead of a solid tint fill. The phone bottom navigation is a detached fog-glass pill, centred, 16 dp
  above the system bar: the selected item is an inner pill with the filled icon and its label, the others
  are outline icons; content scrolls under it. Live blur uses Haze on Android 12+, a darker translucent fill
  below. The TV layout is unchanged.
- v0.15 (owner, same review): the whole app's ground takes the cover's tint instead of true black: a deep
  version of the title tint (its hue, low saturation, value about 0.11) behind every screen, gliding to the
  next title's tint when the hero changes; black when no title is on screen. Surfaces become translucent
  white layers over that ground so they carry the tint too. Phone posters are about 20 % wider (136 dp). A
  row's source label sits on the heading's baseline. The rating is the word IMDb in the label style followed
  by the number in tabular figures, with no badge.
- v0.16 (owner: "all navigation buttery smooth, shared element animations"; measured frame by frame from
  the owner's Uta app on the POCO: about 300 ms of main motion settling by 380 ms, the cover flying from the
  mini-player into the full artwork while the sheet rises in the cover's colour, controls a beat later).
  Every navigation where an element persists uses a shared-element transition: poster or backdrop to Detail
  (artwork morphs position, size and corner radius into the Detail hero; logo and title travel with it),
  Detail to Streams (the hero stays), Streams or a continue-watching card to Player (the backdrop expands to
  full screen, then hands over to video). Enter 350-400 ms, emphasized decelerate (cubic-bezier(.05,.7,.1,1));
  exit about 250 ms, emphasized accelerate (cubic-bezier(.3,0,.8,.15)); destination content follows 40-60 ms
  later with a fade and a 16 dp rise. The destination starts on the title's tinted ground and reuses the
  loaded image (no flash, no reload). Phone back is predictive: the gesture scrubs the transition. The nav
  pill's selection slides and resizes between items; tab content crossfades; the nav hides on full-screen
  screens. The bar: no dropped frames at 120 Hz on the POCO during any transition.
- v0.17 (owner asked to study all of Uta; album, search, library and tab switches recorded on the POCO and
  read frame by frame): opening a title's Detail on the phone slides the page in from the right already in the
  title's tinted ground while the poster flies from its card to the hero and the card's caption grows into
  the big title (about 280 ms); actions and lists show soft skeletons until data arrives, so motion never
  waits on the network; Back mirrors it (about 300 ms, the page sliding out to the right). Switching tabs
  crossfades the content in about 120 ms while the nav's selection pill slides. Scrolling down compacts the
  floating nav (labels hide, the pill narrows); scrolling up restores it. Top-level screens (Library, Search,
  Settings) open with a large wide-cut title; filters are pills (selected solid fg, others fog glass); the
  search field is a fog-glass pill; a featured title is artwork with a tinted glass panel holding eyebrow,
  title, credits and actions.
- v0.18 (owner: "reference Uta's design, fog effect, animations and transitions"; ADR 0012): Velvet uses
  Uta's material and motion. Fog glass is light (nav tint about 32 %, mini 38 %, frost 56 %) over a live
  blur of what is behind it (saturation x1.5, sigma 26 dp), with a sheen and a hairline rim; readability
  comes from the ground, which is a Room: the cover baked small, blurred and exposure-corrected, under a
  veil and fine grain, lighting the top of the screen and gone by the middle, crossfading over 1.1 s
  between titles. Navigation runs on a page stage: pages push in from the right on a critically damped
  spring while the page underneath recedes 118 dp and dims, tabs fade, predictive back follows the
  finger, and covers and titles fly between screens as the tile's own pixels. Haze and NavDisplay's
  animations are not used. Reference: docs/reference/uta-frost-motion.md.
- v0.19 (owner, on the device: "this design is insanely bad, scrap this and redesign"; then chose A of
  four directions): **Marquee** replaces v0.14-v0.18. No glass, blur or cover tints; DM Sans (now Figtree, v0.20); graphite
  `#0E0E10` and white; solid bottom bar. See the Marquee section at the top and ADR 0013.
- v0.20 (owner, comparing the app with the mockups on the POCO: "the font is so bad", "the blur behind the
  buttons and text is missing", "the status bar shade is too strong"): Figtree replaces DM Sans; the hero
  gets Apple TV-style soft focus behind its text (`HeroArt`); buttons centre their action with the detail
  line under it; the status-bar shade stays within the bar.
- v0.21 (owner): the phone hero's buttons are Details (left), Play or Resume (middle, with time left under it)
  and Add to watchlist (right), all 52 dp squircles; the hero is 560 dp and the first section sits 6 dp under it.
- v0.21 (owner, again: "use solid icons, I have explicitly asked"): every icon is Phosphor Fill, in every state.
  State shows in colour (white current, fg3 others), never in weight. The outline set is removed.

## Compare score (references 145 Android cover-tinted player, 010 F1 full-bleed photo, 149 photo detail with pinned primary)

| Quality | Round 1 | Round 2 |
|---|---|---|
| Composition | Weaker: Detail info collided with the season strip | Matches: artwork owns the top, rows compressed below, as 010 |
| Scale | Weaker: code 82px, stream header 46px | Matches: logo ~6x body on Home, "4K" 68px over 21px, code 104px |
| Atmosphere | Matches: artwork plus tinted spill, one place, as 145 | Matches |
| Bespoke element | Matches: bitrate ladder, season strip | Matches |
| Typographic character | Matches: wide/normal cuts, shrunk units as 010's grey hundredths | Matches |
| Micro-detail | Matches: "Same as last time", Today marker, Ends at, synced 2 min ago | Matches |
| Real content | Matches: live Cinemeta data, real air dates | Matches |
| Confidence | Matches | Matches |

## Chosen not to do

- No autoplaying trailers on Home: they fight the calm mood and cost bandwidth on Fire TV sticks.
- No one-press "Play best" button: tiers plus a best-match first row keep the choice visible.
- No genre carousels or "Because you watched" rows: Stremio has no recommendation data; rows come
  from your add-on catalogs only.
