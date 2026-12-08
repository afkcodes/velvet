---
name: velvet-design-system
description: Velvet's visual system for Jetpack Compose on TV and phone, moving from Uta's look (ADR 0015) to Hanji's (ADR 0020) - Hanji's two dark papers and twelve accents (VelvetColorScheme), Hanji's type (VelvetType: Figtree and DM Mono, laid out as CSS lays lines), radii and spacing, its components (pill and circle buttons, quality tag, status pill, segmented choice, progress bar, page dots, section header, paper choice card, accent picker, seek bar, the phone's grouped rows as cards), the one TV focus (grow; controls fill with the exact accent, labels in onAccentFocus; cards and rich rows turn their words the accent; no ring; the title's own colour from TitleTint as a glow), Hanji's icons (outline at rest, solid when active), and Uta's tokens, frost, Home room and glass components that the screens still use until they move. Use for any UI work - a new screen, component, focus effect, animation or styling change - and when reviewing UI. Build to the approved mocks in docs/design/hanji; measure against them, never eyeball.
---

# Velvet design system: Hanji, and Uta until the screens move

Velvet is being rebuilt in Hanji, the owner's own design system (ADR 0020, approved 2026-12-07): the mocks and their
exact values are in `docs/design/hanji/` (`vv.css` and each `*.screen.html`; where Hanji's source and the mock
disagree, the mock wins). Screens move one by one; until a screen has moved it keeps Uta's look (ADR 0015, the rest of
this skill after the Hanji section). Everything visual lives in `:core:designsystem`; feature modules never declare
colours, fonts or icons themselves. Build from the mock's CSS values and **measure** (mock: headless Chrome
`getBoundingClientRect`, 1 CSS px = 1 dp; device: uiautomator bounds px / 2.75): within 1 dp, or say why.

## Hanji (ADR 0020): what new and rebuilt screens use

- **Theme.** `VelvetTheme(formFactor, paper, accent)`: the app root (`MainActivity`) reads the viewer's paper and
  accent once (`AppViewModel.appearance`, `PaperChoice.paper` and `AccentChoice.accent` in `:core:ui`) and passes them;
  a screen that wraps itself again (`VelvetTheme(FormFactor.Tv)`) inherits them. `VelvetTheme.colors` is the
  `VelvetColorScheme` of that paper and accent, made once and kept (`VelvetColorScheme.of`), so changing either swaps
  one object and restyles everything at once. Two papers, both dark: Ink (the default) and Charcoal (ADR 0020, amended
  2026-12-08: Paper, the light one, is removed, and a stored choice of it reads as Ink). Pictures, the TV hero and the
  player are drawn in the current scheme; there is no stage theme and no light-paper branch: never test which paper it
  is to draw something differently.
- **Colours** (`VelvetColorScheme`, Hanji's `packages/tokens` maths in `ColorMath`, pinned to `hanji_tokens.py` by
  `ColorSchemeTest`): `bg`, `bgSoft`, `surface`, `surface2`, `line`; words `fg`, `fgDim` (4.5:1 on every surface),
  `fgMute` (3:1, never body text); the accent `accent` (fill: progress, a focused TV control, a chosen radio),
  `onAccent`, `onAccentFocus` (a focused TV control's words and glyphs on the accent: an ink in the accent's own
  hue at 4.5:1 or better, `ColorMath.focusInkOn`; deep, HSL lightness .16 and darker only if needed, Scarlet's
  `#520400`; never white or black, only ever on the accent's fill), `accentSoft`
  (what is chosen) and `accentText` (words in the accent, 4.5:1 on the ground and on `accentSoft`);
  status `success*` (Ready), `info*` (Downloads first), `warning*`, `danger*`, each with `Text` and `Soft`, the same with
  every accent; `scrim` and `onScrim`; Velvet's `over` (a control over a picture, the scrim at 60 %) and `overLine`,
  `secondary` (the ink at 8 %), `track` and `trackOnPicture`, `dot`, `focusSurface` (what TV focus lifts rich content
  onto). **The accent marks only TV focus, what is chosen and progress.**
- **Type** (`VelvetTheme.type`, `VelvetType`): the mocks' roles, TV at 960 x 540, phone at 412 wide, chosen once per
  form factor: `brand`, `display`, `title`, `heading`, `playerTitle`, `body`, `rowTitle`, `story`, `meta`,
  `cardTitle`, `sub`, `caption`, `eyebrow` and `smallEyebrow` (uppercased by the caller), `button`, `buttonLarge`,
  `buttonSmall`, `tab`, `segment`, `segmentSmall`, `action`, `status`, `label`, `choiceTitle`, and in DM Mono
  `choiceDetail`, `tag`, `mono`, `time`, `size`, `fileName`. Roles carry no colour: give words the scheme's (a
  `ColorProducer`, `BasicText(color = { colors.fgDim })`). A role whose line is shorter than Figtree's own takes
  `cssLineBox`. Only DM Mono Regular ships, so its 500 draws as 400.
- **Shapes and spacing.** Hanji's radii `VelvetRadius.xs` 8, `sm` 12 (art), `md` 16 (a choice card), `lg` 20 (a sheet),
  `xl` 28, as `VelvetShapes.xs` to `xl`; pills and circles fully round (`VelvetShapes.pill`, `circle`); quality tags 6.
  Spacing `VelvetSpacing.s1` to `s12` (4 to 48) and `gutter` (20).
- **Components** (`hanji/`, our own Compose code; previews and Roborazzi on Ink and Charcoal with several
  accents): `PillButton` / `TvPillButton` (`ButtonKind.Primary` Hanji's ink button, `Secondary`, `Over` with the scrim
  at 60 % and a hairline; `ButtonSize` 34, 44, 52; an icon and a `value` after the label), `CircleButton` /
  `TvCircleButton` (laid out 48 dp for a finger), `QualityTag` (DM Mono, outlined in its ink at 38 %), `StatusPill`
  (`Status.Ready` green with a bolt, `Waiting` blue, `Warning` amber), `SegmentedChoice` / `TvSegmentedChoice` (the
  one choice of a few everywhere: a capsule of the surface with a hairline, one accent-soft fill travelling in draw,
  the chosen word in `accentText`, the rest `fgDim`; see **Segmented choice** below), `ProgressBar` (4 dp, read in
  draw), `PageDots`, `SectionHeader` (title, a mono
  count, the accent's "See all" on the phone), `PaperChoiceCard` / `TvPaperChoiceCard` (a live preview of the paper
  drawn in one pass, its row of tiles running on to its right edge; Appearance sets the two across the room the mock's
  three took), `AccentPicker` / `TvAccentPicker` (two rows of six, a D-pad grid on TV), `SeekBar` (chapters as
  gaps, buffer, the accent's thumb, no keyline: a grey track and soft shadows under it).
- **Grouped rows on the phone are cards** (ADR 0020, amended 2026-12-08; the owner: "the mobile settings screen looks
  like a ruled notebook so we need to redo that better"). Settings and its pages (Add-ons, an add-on's page, the
  subtitle style page, Backup) and the phone's setup group their rows with `phone/GroupedRows.kt`: each group is one
  card of `surface2` at `VelvetRadius.md` (16, as Hanji's Card and Appearance's paper cards), a gutter in from the
  page. `GroupHead` stands over it: the 24 dp between cards, then the `groupLabel` eyebrow (uppercased by the caller,
  `fgDim`) where the card's words start, 8 dp over the card; with no words, the space alone. Each `GroupRow` is its
  `GroupPlace` in the card (`Alone`, `First`, `Middle`, `Last`; `GroupPlace.of(index, count)` in a lazy list) and draws
  its own part of it, so a card's rows can be a lazy list's items: the card's corners round only at its ends, the words
  16 dp in, at least 56 dp tall (65 with a second line). A divider, the paper's `line` at 60 % of its strength, 1 dp,
  stands over every row but the first, from where its words start (16, or 52 after a 20 dp glyph) to the card's edge:
  never full width, never between cards, never above the first row or below the last, and no other line on the page
  but the top bar's once it has scrolled. Pressed, the row's whole part takes Hanji's pressed tint (the ink at 6 %,
  `rowPress(place = …)`) inside the card's corners, on the row wash's clock; it never moves. At its end a
  `GroupValue` (dim, or a status's ink as `tone`; a colour's `Swatch`), a `StatusPill`, the chevron or a `GroupSwitch`
  (Hanji's switch: its off track is the second surface under the hairline, as on Hanji's own cards); what is too wide
  beside the words at a large font goes under them. Each part is one rounded rectangle and a rect drawn in draw: no
  clip, no layer, nothing allocated. A row with no place stands bare: the TV's setup rules its own list.
- **Segmented choice, the one choice of a few** (the seasons on the title page and in the player, the sources'
  resolutions, Library's and Search's All / Movies / Series, the subtitle style's choices, See all's genres; ADR 0020,
  amended 2026-12-07 for the phone's heights). `SegmentsSize` measures each form factor apart. **Phone** (taller than
  the mocks at the owner's word, "segmentcontrol height is also too less in sheets and other places"): `Regular` 46 dp
  (the page's), `Small` 40 (in a sheet or beside a heading), the fill 4 dp in on every side (so its radius is half its
  height, concentric with the capsule), 16 or 14 dp beside each word, the words `type.segment` (13) and
  `type.segmentSmall` (12) centred in their segments. It is laid out at least 48 dp tall with the capsule in its
  middle, and every segment spans those 48 and is at least 48 across, so nothing next to it (a list's rows under the
  resolutions) can take a touch meant for it; its parent gives that room out of its own gaps. **TV** keeps the TV mocks'
  (`tv-series`, `tv-sources`): `Small` 32 (3 in, 11 beside), `Regular` 40 (4, 14); D-pad focus as below. Given
  `orPicker = PickerSheet(title, details)` it **never scrolls**: up to four options whose segments fit their room at the
  current width and font scale (measured with a `TextMeasurer` as it is laid out) are segments; more, or a room too
  small, and it is `PickerPill`: the same capsule as tall as the segments it stands for (and laid out 48), the chosen
  word in `fg` and a 16 dp down glyph in `fgDim` 4 after it, which raises the sheet under `title` with every option as a
  `SheetChoice` (its detail at the end, the tick on the chosen one, `PICKER_SHEET`), through `showOver` so a sheet that
  is up comes back. Without `orPicker` it is always segments (a choice known to fit, or the sources' resolutions,
  which scroll with their row). See all's genres are many: always the `PickerPill`.
- **TV focus, one treatment** (ADR 0020, amended 2026-12-07; the owner: "this focus ring does not look good on tv",
  "the focus or highlight should use accent exactly and not the some shade", "we need solid accent"). **No ring
  anywhere.** A control (`TvPillButton`, `TvCircleButton`, the top bar's `TvNavLabel` and `TvNavIcon`,
  `TvSegmentedChoice`'s segments, `TvSideTab`, `TvChoicePill`, `TvKey`) grows to `TV_FOCUS_SCALE` (1.06) and fills
  with the exact `accent` (no mix, no alpha); every word and glyph on it turns to the full `onAccentFocus` (a value on
  a pill, "S1 · E4", is set apart only by its weight, a row's second line by size and weight; never dimmed, and no weight changes with focus, which would
  lay the text out again on every move). A row of words (`TvListRow`, `TvFocusRow` with `TvRowFocus.Fill`:
  Settings, menus, the player's panels) fills the same way and does not grow; its content draws in the `TvRowInks` it
  is given (`fg`, `dim`, `turn(rest)`, `RowGlyph` for glyphs, and `VelvetSwitch(inks = …)`, which turns inside out on
  the fill); a row only to be read takes `rememberStillRowInks()`. Behind a focused control or row glows the colour of the title whose page it is on: `val
  tint = rememberTitleTint(backdropUrl, rememberHaloArt(backdropUrl))` and `ProvideTitleTint(tint) { … }` (`VividColor`:
  the main vivid hue of a 32 x 18 copy, taken off the main thread and kept by link); with none, nothing. What is
  chosen and not focused keeps its accent-soft fill and `-text` label. **What has a picture or rich content does not fill:** a card (`TvCard`) grows to 1.08 about 50 %, 40 % of its
  height under the Projector light (its own picture, blurred and saturated) and its name turns the exact accent: the
  `label` slot is a `TvCardScope`, pass `remember(ink) { nameInk(ink) }` to the name's `BasicText(color = …)`, or
  `CardCaption(…, card = this)`. `TvCard` draws its art with no clip: give it `rememberCardArtwork(url, width, height)`
  (`:core:ui`), its picture cut to the corners with the hairline (and a `FootShade`) in it where it is decoded, and keep
  what stands on it inside the corners (`footShade` for a shade). A
  release in the sources (`TvFocusRow` with `TvRowFocus.Raise`) grows 1.02 onto `focusSurface`, its tags and size
  (`TvRowInks.fg`) in the exact accent; `TvPaperChoiceCard` grows 1.06 onto `focusSurface`, its name in the accent;
  the accent picker's swatch keeps its colour and grows, its name in the accent; `TvFocusCircle` (a cast photo) grows,
  and its words take `progress.ink(colors.fg, colors.accent)`; a field and the player's stats panel lift onto
  `focusSurface`. Rows and screens leave `CardLightReach` (48 dp) of unclipped room around cards. The glyph stays the
  outline on focus, as the mocks draw it.
- **Cost.** Focus is a `Modifier.Node` (`tvFocus`) that animates growth, fill and glow in layout and draw: moving
  focus recomposes nothing and allocates nothing per frame (`TvControlsFocusTest`, `TvRowsFocusTest`,
  `CardFocusTest`); words turn through a `ColorProducer` (`TvFocusProgress.ink`, exact at each end) and glyphs
  cross-fade as their cached picture drawn twice at an alpha (`Glyph`, `RowGlyph`): no graphics layer. No `RenderEffect`, no
  `Modifier.blur`, no `graphicsLayer` alpha over large content, no offscreen layers for shades.
- **Goes once no screen uses it:** `VelvetColors`, `VelvetTypography` (`VelvetTheme.typography`), Uta's `VelvetShapes`
  (`button`, `art`, `group`, `overlay`, `chip`, `badge`) and `VelvetSpacing.xs`-`xxl`, `frost/`, `fog/`, the glass and
  Uta components in `phone/`, `component/` (`ButtonStyle`, `Pill`, `PageDots`, `Badges`, `Headings`, the sheet's glass)
  and `tv/` (`TvButton`, `TvCircleIconButton`, `TvRoundButton`, `tvFocusLift`), `PreviewSurface`.

## Units

- Phone: the POCO is 393 x 873 dp at 2.75x, status bar 28 dp, gesture navigation 24 dp. The mock's fake status bar is
  34 dp: place the top row relative to the real status bar (mock 38 = bar + 4). TV: 960 x 540 dp.

## Uta's look (ADR 0015), for the screens that have not moved

Everything from here on is Uta's: what a screen keeps until it is rebuilt in Hanji, and nothing a new screen uses.

## Colour (`VelvetColors`)

| Token | Value | Use |
| --- | --- | --- |
| page | Ink `#0C0D0F` | Every ground, every shade over art, the room's veil |
| card | `#1C1D20` | Cards and art that has not loaded, skeletons, glass's solid stand-in |
| fg / fg2 / fg3 / fg4 | Bone `#F5F3EE` at 1 / .72 / .55 / .25 | Titles / kicker, meta, badges / card subtitles, "See all" / rules, never text |
| chrome / chrome2 / chromeOn | `#F3EEE5` at 1 / .52 / .10 | The tab bar and glass buttons: current tab, other tabs, the current tab's pill and a pressed glass button |
| action / onAction | Bone / `#141414` | The one white button (Play) and its label |
| badgeLine / track | Bone .36 / .30 | Quality badge outline / progress track |

## Type (`VelvetTypography`)

Figtree (OFL, bundled variable font) at 400, 500, 600 and 700, tabular figures. Lines are laid out as CSS does
(`LineHeightStyle` centred, nothing trimmed), so a 22/26 heading is 26 dp tall with its glyphs centred. Phone roles from
the mock: section title 22/26 bold -0.3 dp; card title 14/18 medium; meta 12.5/17 fg3; kicker (`eyebrow`) 11/13
semibold +0.1 em fg2, set uppercase by the caller; hero meta 14/18 medium fg2; badge 10.5/19 bold +0.03 em fg2;
button 16 bold -0.01 em; tab label 13 medium; "See all" 14 medium fg3.

## Icons

Hanji's icons (ADR 0020; reshaped from Solar by 480 Design, CC BY 4.0, credited on the licences page), one API:
`VelvetIcon(icon: VelvetGlyph, contentDescription, modifier, active = false, tint)`. Each `VelvetGlyph` is named by
what it means in Velvet and drawn from one Hanji icon (`Search` is `minimalistic-magnifier`, `Home` is `home-2`; the
mocks' `#o-…` and `#s-…` name them). Hanji's **outline** at rest, its **solid** when `active`: the current tab, a saved
title, a control under the finger, TV focus. Play, Pause and the marks that state a fact (a rating's star, a ready
release's bolt, a watched check) are always the solid; the 10-second jumps are the outline at rest, as the player mocks
draw them. Hanji's solid magnifier is a filled disc, so the active Search is its outline drawn 1.35 times as thick
(`activeIsBolder`). Lines are strokes with round caps and joins, as Hanji draws them. A new glyph is a new
`VelvetGlyph` entry plus a run of `tools/generate-hanji-icons.py <hanji-web checkout>`, which reads the pinned commit;
never hand-copy path data. Velvet's own marks (`VelvetMark`, the TMDB logo) are not glyphs. Never Material Symbols,
Phosphor or Remix.

## Frost (`frost/`)

One blur mechanism for the whole app:
- `rememberBackdrop()` + `Modifier.backdropSource(backdrop)` record part of the screen as it draws (a render node).
  **A backdrop never contains the glass that reads it.**
- `Modifier.frostGlass(backdrop, radius = GlassPill, tracks)`: Uta's "nav" glass (blur 26 dp, saturation 1.5, tint
  `#1C1A18` .32, sheen white .06 to .02, rim white .045 + .07 top edge). Only on chrome and buttons: the tab capsule,
  Home's Settings capsule, the hero's round buttons. Pass `tracks` for glass that moves across its backdrop.
- `StatusBarStrip(backdrop, shown)`: under the clock, blur 14, ink .62 to clear, bar + 24 dp; fades in once the page
  has moved 40 dp. There is no strip under the tab bar: the owner removed it (2026-11-23).
- `rememberGlassLive()`: false below Android 12 (Fire OS) or with window blurs off; glass is then solid `#1C1D20` with
  the same tint and rim, and strips are their ink alone.
- Costs: everything runs on the render thread from recorded nodes; nothing recomposes while content moves under glass.

## The Home hero

540 dp from the top of the screen; the words 66 dp above its foot; the first section pulled 58 dp into it. The art is
`FlowingBlurArt`: sharp at the top, then five layers of its own blur fading in one after another from `--bt`, 27 dp
above the words' first line, measured per hero (`HeroBlurBands`: 2, 5, 10, 18 sat 1.1, 30 sat 1.15; clear at `--bt` +
0/32/65/108/162, whole at + 54/97/140/194/270), over Ink at 0 (`--bt` − 60), .22 (+ 40), .42 (+ 150), .55 (foot), all
under one mask (solid to 64 %, clear at the foot). Paging costs nothing again: a platform blur is applied each time
its layer is drawn, and the hero's glass draws the stage every frame, so once the art has arrived and `--bt` is known
the piece is drawn once into a picture and that is what moves. The title page has the same look at 540 dp (solid to
60 %), baked in software off the main thread (`prepareHeroArt` and `bakeLook`, through `rememberHeroLook` in
`:core:ui`; within 6 of 255 of the live one), so it can be made before its page is there and a card's picture flying in
can turn into it. `PageDots` stand 40 dp above the hero's foot, under the buttons.

Nothing on a hero page moves once it is shown (the owner's word): a page waits for its title's detail
(`HeroUi.settled`, 1.5 s at most) and fades in once, art and words together; the badges' row keeps its place while
its page is on screen, and a page known to have none is laid out without it when it is next shown.

## The title page (the Title mocks, `title.css`)

- Phone: the hero is 540 dp from the top of the screen, as Home's, `FlowingBlurArt` solid to 60 % with `--bt` 27 dp
  above the words; the words stand 66 dp above its foot, where Home's do, 20 in, centred: kicker, logo (at most 240 x
  84), the by-line (a solid
  star and the rating, then the facts), badges, then Sources (48 glass), Play (`PlayPill`) and My List 14 apart, and the
  resume line (a 64 x 3 bar). Back and "⋯" are 44 dp glass circles 4 dp under the status bar, over a tall status strip
  (`StatusBarStrip(below = 70.dp)`). Then the story, pulled 42 dp up into the hero's fade (15/22, three lines, "More"), the facts (72 dp labels, 12 apart),
  the episodes (a 140 x 79 still, the words 12 to its right, 16 apart; seasons in Hanji's `SegmentedChoice`, the
  picker where they do not fit) and "More <genre>"
  (posters). The words never move part by part: the page fades in once, as Home's hero. The badges' row keeps its
  place while their answer is unknown (they fade in when it comes) and is left out when the video is already known to
  carry none; the blur is anchored to the words once their logo's shape is known, and never moved after.
- Play's states keep the pill's size: looking is the spinner in place of the glyph ("Still looking…" after 8 s);
  nothing to play is a `QuietPill` and one line under the actions, "No add-on has this yet · Try again".
- Until the title has loaded its hero shows the picture of the card that opened it (`Detail.cover`).
- TV (the TV Title mock): the art 760 x 470 at the top right, fading in from its left and at its foot; the words at
  48, 52, 400 wide; Sources, Play, My List and "⋯" with focus starting on Play; the episodes and More in `TvCardRow`s;
  the sources and "⋯" in a `TvSidePanel` (440 dp from the right over a .55 dim) that keeps focus until Back.

## Sheets

One sheet in the app (`SheetHost` in `PhoneApp`, raised with `LocalSheet.current?.show(SheetContent(...))`): the
mock's `.sheet` frost (`GlassStyle.Sheet`: blur 30, saturate 1.5, `#161619` at .74, a sheen and a rim), radius 28, a
36 x 5 grab, over a dim of `#050506` at .5. It rises on `Feels.Sheet` and goes on `SheetClose`; pulled past 110 dp or
faster than .5 dp/ms it goes on `DragOut`, else it springs back on `SheetReturn`. It is as tall as what is on it, up
to 652 dp and never more than three quarters of the window (a list in it scrolls past that), and a change of height
while it is up moves on `Feels.Sheet`. Its head is `SheetHead` (a picture and a name, a line and a progress bar),
`SheetHeading` (a section title, a line and a close button) or `SheetTitle` (a setting's name and what it does); under
it action rows (`SheetAction`: a glyph, a verb, a value at the end; the first, whole, is Resume
or Play), a setting's choices (`SheetChoices` of `SheetChoice`: a name, a tag, its meaning, a value at the end, the
tick, a colour's `swatch` before its name; a long list scrolls) or a body of its own (the sources), which ends with
`sheetFoot()`. Rows stand straight on the sheet's glass, no card around them (the owner, 2026-11-28): their words 20
in, as the title's, a hairline between them from where the words start to 20 from the other side. A body that shows
several things builds them from `SheetActionGroup` (rows that run their action and leave the sheet up) and
`SheetChoiceGroup` (choices that lower it), which neither scroll nor end with the foot. The head stays where it is;
a list in the body scrolls under it, fades over `ScrollFadeLength` (24 dp) at an edge it can still be scrolled past
(`Modifier.scrollFade`, on the viewport, before `verticalScroll`; a lazy list has its own), and ends with
`sheetFoot()`, so its last row comes to rest over the window's bars. What stands on the sheet is a layer of its own:
a new frame behind (the player's film) draws it again as one picture. A choice made from a sheet that is up (a picker on the sources) uses `showOver`: it takes the sheet's place and
gives it back when it goes. A sheet shown in the place of the one it was opened from has the way back to it
(`SheetContent.back`, a `SheetBack`), which Back takes and its head's `SheetTitle(back = ...)` shows as a 36 dp
circle with the left chevron before the name, the name then as far in as the rows' words. A card's long-press menu is `CardMenuSheet` in `:core:ui`. Never compose a sheet of your
own.

The phone's player hosts its own `SheetHost` over the film (ADR 0015, amended 2026-11-28), provided as `LocalSheet`,
its state `rememberSheetState(GlassStyle.SheetOverFilm)`: real frost that shows the film (blur 24, saturate 1.8,
`#161619` at .77) over the film's copy dimmed by `SheetDims.FILM_DIM` (.26, Uta's dim under a push; `sheetDim`). On it
every quiet word takes `SheetInk.quiet` (secondary over the film, tertiary on the app's sheets), so every word keeps
4.5:1 over a frame that is all white (pinned in `ContrastTest`). In landscape it is a panel at the right
(`SheetPlacement.Side`): the window's whole height, `SheetWidth.Side` (360 dp) wide inside the bars and the cutout at
its top and end, its glass reaching under them, its start corners the sheet's 28; it comes in from the edge on the
sheet's springs and goes with a pull towards the edge, a tap beside it or Back. Upright it is the sheet from the foot.
Every menu of the player is on it, following `PlayerUiState.panel` (`FollowPanel`); while one is up the controls step
away. The TV keeps its side panels.

## Subtitles (`m-substyle.html`, ADR 0015's subtitle amendment)

- One renderer, `Subtitles` in `:core:ui`: the player's text cues (phone and TV) and the subtitle style page's preview,
  which is the same renderer at a `scale` (its Large is the mock's 19 on a 196 dp frame). Never draw subtitle text any
  other way, so the preview cannot lie.
- `player.cue` (Figtree semibold, lines of 25 for 19) at the viewer's size: 1, 1.2, 1.45 or 1.75 times
  `subtitleBaseSize` (18 phone, 22 TV), Large by default; inks `VelvetColors.subtitleWhite`, `…WarmWhite`, `…Yellow`,
  `…Cyan`, `…Green`. Edges: Shadow (`0 1px 3px` .9 and `0 0 8px` .6, the soft one from an invisible copy of the words),
  Outline (.12 em, round joins), Box (black at 40, 60 or 80 %, .4 em to each side, .12 above and below, radius .2 em),
  None. Copies drawn under the words are never read out.
- They rest 12, 30 or 56 dp above the foot (Low, Standard, Raised) and, kept clear of the controls, never lower than
  the screen's clearance while they show (read in layout, so a spring lifts them with no recomposition). Beside a
  menu's panel in landscape they keep to the film it leaves (`Subtitles(beside = PanelAtEnd)`): laid out only as the
  whole film and as the film beside the panel at rest hold them, never at a width between (no word jumps), the one
  crossfading into the other as it slides, both centred in what shows; a file's own lines keep the file's place.
- ASS/SSA lines (`SubtitleLine.look`, a `FileLook`) keep their colours, box and place in the video's frame
  (`videoFrame`); only the viewer's size scales them, Large keeping the file's own. Picture cues are the file's.
- The preview (`.preview`): 16 in, 18 under the title, 196 tall, radius 16, a .5 dp white 12 % rim, the frame at
  brightness .8; the title watched last, else the bundled neutral frame.
- Picture-in-picture: only the film and its subtitles, scaled with the window; its buttons are the transport's solid
  glyphs in white, drawn once into bitmaps (`VelvetGlyph.toBitmap`, the very vector `VelvetIcon` draws).

## The Home room

`Room(picture)`: the front hero's art blurred into light (`bakeRoomPicture`, the mock's `blur(60px) saturate(1.25)
brightness(.72)`, baked off the main thread by the image loader and cached there: `rememberRoomPictures`), under a 6 %
grain and a veil of ink (.30 at the top, .62 at 52 %, .90 at 80 %, ink at the foot), 760 dp tall, crossfading in 1.1 s.

## Components and shapes

- Buttons are pills, icon-only buttons circles. `PlayPill` (48 tall, min 156, Bone, play fill 22 + label, soft shadow);
  `GlassCircleButton` (48, icon 22 in chrome); `GlassCapsuleButton` (a 44 capsule, 40 circle, laid out 48 for the
  thumb). Touch targets are at least 48 dp even where the drawing is smaller. On TV every `TvButton` is a full pill
  (`VelvetShapes.pill`, a two-line one too); over the TV player's film its buttons are `ButtonStyle.OverVideo` (the
  secondary's 14 % over the fog glass's ink at 74 %, AA over a white frame on the fill alone) under
  `ArtShades.TvPlayerTop` and `TvPlayerBottom`, which hold the title, the times and the chapter line at AA over white.
- Every tappable phone surface goes through `pressable` / `Pressable` (or `rowPress` for a row): scale only, never a
  ripple or `clickable`'s default indication. Depths are Uta's `PressScale`: controls, glass and pills .9, Play .91,
  tabs .93, cards and posters .965; rows do not move, they wash (white .07, in 50 ms, out 320 ms). One haptic,
  `velvetTap` (the platform's `KeyboardTap`): Play, My List, and a pinch on the player's film as it passes half
  way (the owner, 2026-12-03; `LongPress` and `SegmentTick` were played on the POCO and not felt). Nothing else
  has one, and nothing calls the platform's haptics itself.
- Art radius 8: stills 236 x 133 and tiles 128 x 192, the title and a "2023 · Drama" line under each (`CardCaption`).
  A card that opens a title is a tile cut from its backdrop as its hero cuts it (`HeroArtAlignment`), its logo centred at
  the foot over the tile shade (`PhoneArtTile`; `PhoneGridArtTile` three a line in grids; `PhoneTopArtTile` for Search's
  top result), never a poster on the phone; its art comes through `TitleArtRepository.withArt` (ADR 0015, tiles). The TV
  keeps its posters.
- `QualityBadge`: 19 tall, padding 6, radius 4, 1 dp Bone .36 line, the release's own words ("Dolby Vision").
- The one choice of a few is Hanji's `SegmentedChoice` (above, **Segmented choice**): Uta's `GlassSegments`, its
  picker pill and `SegmentsSurface` are gone. Where it shares a row (Library's order, Search's count), the other side
  shortens first.
  `Spinner`: Uta's, one turn in 850 ms, three quarters of a ring.
- `SectionHeader`: title and "See all ›" on one baseline.
- Logos: `HeroLogo` fits 240 x 84 at the logo's own shape with a soft shadow; a dark logo is a white silhouette. A
  title with no logo, or whose logo cannot be loaded (metahub 404s many), shows its name in its place: `HeroLogo` and
  `LogoImage` (TV) take the name, in the caller's style; while the picture loads, the box keeps its size.

## The browsing pages (Search, Library, Settings, See all, an add-on's page, Setup)

From the owner's `pages.css` and `more.css`; type roles `pageHeading` (30/34) down to `maskedLink` (DM Mono 12).
- Every page stands on `PageGlow` (the warm `.glow`), moving with the page through `followPage`; it is the backdrop
  the page's fields, chips and segmented controls of frost read. The page itself is the backdrop of what stays put
  over it: `PageTopBar` (Back, a 44 dp circle of frost) and the status bar strip (`below = StripUnderTopBar` under a
  top bar, `.sbar.tall`), shown by `rememberStripShown`.
- A title whose line height is less than Figtree's own (30/34, 23/25, 26/30) takes `cssLineBox(style)`: Compose would
  keep its line as tall as the font and move everything under it.
- The page's title is 18 dp under the status bar (the mock's 52 under its 34 dp bar), 58 under it below a top bar.
- Frost on the page: `GlassChip` (36, a line glyph at 52 %), `GlassTag` (30, says only), `GlassPillButton` (46, laid
  out 48), `GlassBadge` (64). A choice of a few is Hanji's `SegmentedChoice`: segments or the picker pill, never a row
  of chips that scrolls.
- Grouped rows are Hanji's cards (above, **Grouped rows on the phone are cards**); a row with a control under its
  label (`below`: the subtitle style page's segments) stands at its top, the control 10 dp under the label.
- One page, one message: `EmptyState` (badge, title, one sentence, one way on), a little above the middle.
- Waiting is `Placeholder` blocks of Bone 7 %, still; what arrives fades in over them.
- Smaller controls are drawn at the mock's size (`GlassCircleButton`'s `diameter` and `glyph`, `PlayPillSize`), as the
  title page draws its own; Compose's touch expansion takes them to 48. `ActionPill` is a page's one way on at its
  foot (52).

## Navigation

- Phone: `PhoneTabBar` (over `TabBar`), a frost capsule (52 tall, a little more than Uta's 48 at the owner's word; padding 4) of Home, Search and Library, 22 dp above
  the bottom (higher by tappable system buttons); the current tab is a pill with its fill icon and label, the others
  their line icon at 52 %. Settings opens from Home's top row, pushed on Home's stack. Pages under it end with
  `tabBarClearance()` of space.
- Phone pages are on Uta's page stage (`PageStage` in `:core:navigation`, ADR 0016), a stack per tab (`TabStacks`):
  never a `NavDisplay` on the phone. The tab bar is the tab roots' chrome (`stageChrome`): it goes under with its root
  when a page is pushed over it. A title's page keeps it (`StageMetadata.keepsTabBar()`): the bar holds still as the
  page comes in, and then goes under with it.
- TV: a top bar over the art (`TvTopBar`, its tabs and circles in the one Hanji focus above); Uta's controls
  (`tvFocusLift`) still grow to 1.07 with a soft shadow until their screens move; cards take the one Hanji focus above (the focus-style choice of Projector, Loupe and Depth is
  retired). Overscan-safe padding 48 dp.

## Motion (ADR 0016: Uta's, number for number)

The phone moves as Uta does; the tokens are in `motion/` and the numbers are Uta's. Never invent one: use the nearest
Uta moment and say which.

- Springs (`Feels`, a response and a damping as iOS writes them): `Nav` (.44, 1) push, pop and the hero settling;
  `Fade` (.3, 1) a tab's body; `Snap` (.36, .78) the tab bar's highlight and labels, a pill's fill; `Bounce` (.42, .66)
  switches; `Press` (.32, .58) a press coming back and a glyph's pop; `Soft` (.62, 1) a page's parts and the hero's
  words; `BackOut` (.38, 1) and `BackReturn` (.36, 1) a back swipe let go past or short of 130 dp / .45 dp per ms.
- CSS curves (`Css`) for opacity and colour: `Ease` (tab ink .25 s, label .22 s, row wash, pill fill and ink, switch
  track and ink), `EaseOut` (a press going down, 90 ms), `EaseOutCubic` (`Arrives`, 180 ms: a picture or data replacing
  what stood for it). `RowsArrive`: rows 35 ms apart over 240 ms, on `Ease`.
- Poses: a pushed page comes from the right, the page under goes to −118 dp under a .26 dim and the pushed page's
  shadow; a tab's body slides 16 dp from its side; a pushed page's first eight parts rise 16 dp, 26 ms apart, 40 ms in.
- Pictures fade in over `Arrives` only when they come from the disk or the network (`rememberArtwork(arrives = true)`);
  from memory they are simply there. The hero's quality badges arrive the same way; My List's glyph pops from .6 on
  `Press`; the hero settles on `Nav` and its words move with their page (no word turns: the owner turned them down),
  with `PageDots` under the buttons following the pager while drawing.
- Cover flights (ADR 0016, `flight/`): a phone card that opens a title passes its `FlightKey` (the title's type and id;
  `PhoneArtTile`, `PhoneGridArtTile` and `PhoneTopArtTile` take it, anything else uses `rememberCoverOrigin` with the
  modifier on the picture's box inside its clip and `overlayModifier` on the box of its shade, logo and hairline, which
  fly too and leave the flyer by a third of the way, and `take()` before it opens the page; a card that learns its
  page only after the tap, a person's film, uses `rememberLateCoverOrigin` and `take(key)` just before the page opens).
  Its own drawing flies on `Feels.Ghost` with `Poses.FlyerShadow` into the title page's hero (`rememberCoverTarget`
  with the hero's baked look, and a `FlightBedLayer` on the page behind its list, under the hero's words: never inside
  a lazy list or anything that scrolls, which cut what they draw at their edges), cross-fading on its own progress into
  that look, so it lands as exactly the hero and goes in one frame; home on Back it is the reverse, landing as exactly
  the tile. The hero's look is made ready as a finger lands on the card (`rememberHeroLookPrewarm`). Home's hero keeps
  its place (`keepsPlace`).
- Reduced motion (`rememberReducedMotion`, the animator scale at 0): pages land, a back swipe is a cross-fade by the
  finger, and nothing flies.
- Not animated, as in Uta: no shimmer, no idle loops, no parallax, no hover lift; skeletons stand still.
- Read moving values in `graphicsLayer {}`, layout and draw lambdas so nothing recomposes per frame, and allocate
  nothing in them (see `jetpack-compose-performance`). TV keeps `VelvetMotion` (its focus spring and glides).
- A television's GPU pays for every pixel painted, every frame. Over key art: several shades are one `artShades`
  (one pass over what they darken), nothing is painted under an opaque picture, a picture fades by being painted at
  an alpha (`HeroArt(alpha = …)`; TV Home's backdrop comes in over the shown one, at most two drawn), and words fade
  with `CompositingStrategy.ModulateAlpha`. Nothing large that fades on every focus move does so under a plain
  `graphicsLayer { alpha }` or `Crossfade`: the platform draws it through an offscreen buffer as large as it (only
  content whose parts overlap, fading now and then, such as a row stepping aside, keeps one). A TV stage's backdrop is
  baked with its shades into one opaque picture by an image-loader transformation (`bakeStage`,
  `rememberBakedBackdrop`), at the size `rememberBackdropPixels` decides. `frameCost()` measures a screen.

## Checking your work

- Roborazzi at the POCO's size (`w393dp-h873dp-440dpi`, the POCO's insets, `allowWindowBlurs()` so glass is live) for
  every state of a screen; TV at 960 x 540 dp.
- Then the POCO: install over the existing app (never uninstall), screenshot, dump bounds, side by side with the mock,
  a measurement table (the `velvet-verify` skill).
