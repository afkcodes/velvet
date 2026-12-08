# 0020 Velvet in Hanji

Status: Accepted (2026-12-07). Supersedes 0015 (Uta's tokens, Remix icons, frost, the Home room). 0016 (motion and
the page stage on the phone) stands. 0008's rules stand where this ADR does not replace them.

## Context
The owner asked for Velvet to be redesigned in Hanji, their own design system (github.com/afkcodes/hanji-web: tokens
in `packages/tokens`, icons in `packages/icons`, the reference page `design/hanji.html`), on the TV and the phone.
Two rounds of mocks followed; the owner approved round 2 on 2026-12-07 with these words on focus: "the highlight
should be same as the accent color selected only the tint comes from poster colors", and asked for it to be built
"the most performant way we can build". The mocks, their stylesheet and their exact values are in
`docs/design/hanji/` and on the approved page (claude.ai/artifact/FQdWHdxH1bC4tzzd4TovQj).

The reference TV is a 2018 Sony (Android 9, 32-bit, Mali GPU, 1.9 GB): it took 30 ms a frame on today's TV Home,
and about 24 ms even with the backdrop switched off. The redesign is the chance to draw less.

## Decision

**Tokens are Hanji's.** Three papers, chosen in Settings: Ink (`#000000`, the default), Charcoal (`#111114`) and Paper
(warm white `#F0ECE3`; removed by the amendment of 2026-12-08 below, which leaves Ink and Charcoal), each with its own
ink, dims, surfaces and hairlines from `packages/tokens`. Twelve accents (Scarlet the default; Rose, Ember, Amber,
Lime, Moss, Teal, Azure, Cobalt, Iris, Violet, Mono), each a pair for light and dark papers, with a soft tint and a
`-text` stop nudged to 4.5:1 on its grounds (Hanji's `css.ts` text ramp, with the readable-label fix of hanji-web pull
request #1). Status keeps its own colours with every accent: Ready is green, "Downloads first" blue, warnings amber.
Pictures, the TV hero, the player and anything over a picture stay dark on every paper (they use Hanji's `scrim` and
`on-scrim`).

**The accent marks three things only:** TV focus (a ring until the amendment of 2026-12-07 below; now a solid fill of
the exact accent), what is chosen (a tab, a season, a filter: accent-soft fill, `-text` label) and progress.

**Type** is Figtree for words and DM Mono for data: quality tags, sizes, file names, times, eyebrows that count.
Sizes and weights are the mocks' (TV laid out at 960 x 540 dp, phone at 412 dp wide).

**Icons are Hanji's** (reshaped from Solar, CC BY 4.0; the licences page credits it), generated as path data from a
pinned hanji-web commit by a script, never hand-copied: the outline glyph at rest, the solid glyph when active. They
replace Remix Icon. (Amended 2026-12-07, with the icons: Play, Pause and the marks that state a fact are always the
solid, and the 10-second jumps are the outline at rest, as the player mocks draw them; Hanji's solid magnifier is a
filled disc, which reads as a dot, so the active Search is its outline drawn 1.35 times as thick, as Velvet's active
Search has been since 0015 and as Hanji's own tab bar thickens a chosen tab's outline.)

**Shapes.** Buttons, chips, tags' ends and tab pills are fully round; icon buttons are circles; art uses Hanji's small
radius.

**TV focus** (the owner's direction; it replaces "no focus borders"; its ring and tinted fill are replaced by the
amendment of 2026-12-07 below): what has focus grows (a button 1.06, a card 1.08)
and takes a 2 dp ring in the chosen accent (3 dp on a card's art). Its tint comes from the title's own picture: a
button fills with the title's colour, the picture's main vivid colour picked by Velvet's own code from a small copy
of the picture, off the main thread and cached; a card spills its own picture, blurred and saturated, behind it (the
Projector light, which already exists). Where there is no picture (Settings, the side menus) the ring sits on a
lighter surface. The focus-style setting (Projector, Loupe, Depth) is retired.

**Over a picture, controls carry their own dark:** a 60 % scrim fill and a hairline. Shading under the player's
controls is light (top .5 to 0 over 24 %, foot .34 to 0 over 18 %). No outlined words anywhere: the player's title has
a soft shadow, its times and chapter sit in small dark pills, the seek bar has no keyline and a grey track that
shows on dark and bright frames.

**No frost.** Hanji is flat: the live blur, the Room ground, the glass buttons and strips go. The phone's tab bar is
the paper with a hairline.

**Logos** keep their own colours unless they measure under 3:1 on their picture; then they are drawn as light
lettering. **TV Home's** hero follows the card in focus once focus has rested about 400 ms.

## Performance rules for the build
- One way to draw each thing, and the cheapest that matches the mock: no `RenderEffect`, no `Modifier.blur`, no
  `graphicsLayer` alpha over large content, no offscreen layers for shades.
- A screen-filling picture and its shades are one opaque bitmap baked off the main thread on the TV (the existing
  `rememberBakedBackdrop` and `BackdropBaker`); the title's colour is taken while baking.
- Focus animates scale, fill, glow and the words' ink in draw or graphics-layer lambdas; moving focus recomposes
  nothing.
- Colours are picked once per picture off the main thread and kept in a small cache by URL.
- Every screen pull request measures its journey on the Sony and the POCO against the budgets in
  `docs/ENGINEERING_STANDARDS.md`, and keeps or adds a `frameCost()` test for full-screen surfaces.

## Consequences
- `:core:designsystem` gets Hanji's tokens, type, shapes, icons and components; Uta's tokens, Remix, `frost/`,
  `fog/`, the glass components and the focus styles' choice are removed once no screen uses them.
- Paper and accent are two new settings in DataStore (no Room change). The focus-style key is no longer read.
- Every screen is rebuilt to the mocks, TV and phone. Screens without a mock (Search, Library, the rest of Settings,
  setup) take the same parts and rules.
- `AGENTS.md` rule 4, `docs/ENGINEERING_STANDARDS.md` ("Design system") and the `velvet-design-system` skill follow
  this ADR.

## Amendment (2026-12-07): TV focus is the solid accent, with no ring

### Context
The owner saw the ring on their TV and said: "this focus ring does not look good on tv", "the focus or highlight
should use accent exactly and not the some shade", and "we need solid accent and the text i dont know why its black".
The ring was thin at ten feet, a control's fill was the title's colour rather than the accent, and on the bright
accents of the dark papers the label on an accent fill was the near-black ink. The first answer (white where white
reached 3:1 on the accent, else the near-black ink) then drew: "the accessibility of texts over button is not good fix
that too": white on Scarlet was 3.07:1, and the near-black ink was the black the owner had turned down.

### Decision
- **No ring anywhere.** No TV focus draws a ring: buttons, circles, tabs, segments, side tabs, list rows, choice
  cards, cards, the sources' rows and panels.
- **Controls fill with the exact accent** (`VelvetColorScheme.accent`, no mix, no alpha, no shade) and grow as before
  (1.06): `TvPillButton`, `TvCircleButton`, the top bar's tabs and circles, `TvSegmentedChoice`'s segments,
  `TvSideTab`, `TvChoicePill`, the keyboard's keys, and the rows of words (`TvListRow`, `TvFocusRow` with
  `TvRowFocus.Fill`: Settings, menus, the player's panels), which still do not grow. Behind a focused control glows
  the title's colour where it has one (`rememberTitleTint`); with none, nothing on Ink and Charcoal and Hanji's paper
  shadow on Paper. What is chosen and not focused keeps its accent-soft fill and `-text` label, so focus and chosen
  still differ.
- **The label on the accent** is `VelvetColorScheme.onAccentFocus`, made once per paper and accent
  (`ColorMath.focusInkOn`): an ink in the accent's own hue, never white or black. On Ink and Charcoal, whose accents
  are the light stops, it is deep: the accent's hue and saturation (capped at 1) at HSL lightness .16, darkened a
  step of .01 at a time only if it does not yet reach 4.5:1 on the accent (Scarlet `#520400` 5.0:1, Iris `#130849`
  5.4, Amber `#4D3804` 6.6, Azure `#0A3747` 6.4, Mono `#2E2A24` 11.4; none needs a step). On Paper, whose accents are
  the deep stops, the rule turns round: a near-white in the accent's hue at lightness .97, lightened if needed
  (Scarlet `#FDF2F1` 5.9:1, Amber, the least, `#FFFAF0` 4.5). It is drawn only on the accent's fill, never on its soft
  tint (what is chosen keeps its `-text` label). `ColorSchemeTest` pins every accent on every paper at 4.5:1 or
  better. Every word and glyph on the fill takes the label's ink in full: a value on a pill ("S1 · E4")
  is set apart only by its weight (the mocks' `.val`), a row's second line by its size and weight. A switch that is
  on, in a focused row, turns inside out (its track in the label's ink, its knob in the accent), so it does not vanish
  into the fill.
- **What has a picture or rich content does not fill.** A card (16:9 or poster) grows to 1.08 under the Projector
  light of its own picture and its name turns the exact accent (`TvCardScope.nameInk`, a `ColorProducer` read in
  draw). The sources' rows (`TvRowFocus.Raise`) and the paper choice cards grow a little (1.02 and 1.06) onto the
  lighter `focusSurface`, and their main words (a release's tags and size, the paper's name) turn the exact accent.
  The accent picker's focused swatch keeps its own colour: it grows and its name turns the exact accent. A cast photo
  grows and its name turns the accent. A text field and the player's stats panel lift onto the lighter surface.
- Focus mechanics are unchanged (what takes focus, restore, the D-pad, Back), and so are the costs: the fill, glow and
  words' ink are read in draw from the focus's progress, nothing is allocated per frame, and moving focus recomposes
  nothing (`TvControlsFocusTest`, `TvRowsFocusTest`, `CardFocusTest`).

### Consequences
- `TitleTint` no longer fills anything: it is only the glow behind a focused control or row.
- `TvListRow`'s content is given the row's `TvRowInks`, and every row of words draws its words and glyphs (`RowGlyph`)
  in them. Card composables pass `nameInk` to their name (`CardCaption(…, card = this)`); `TvGridPoster` (Library,
  Search, a person's page) is still on Uta's lift and is moved to `TvCard` with Home's rebuild.
- A glyph that changes ink with focus is its cached picture drawn twice at an alpha, never a graphics layer.
- Every label on the fill reads at 4.5:1, body text's floor, so a value or a second line in a lighter weight reads
  too; font weights do not change with focus (that would lay text out again on every focus move). Nothing on the fill
  is dimmed below the label's ink.

## Amendment (2026-12-07): taller segments on the phone, one choice of a few

### Context
Using the phone, the owner said: "segmentcontrol height is also too less in sheets and other places make it a bit more
height". The mocks draw Hanji's segmented control 40 dp tall and its small one 32 (the sources sheet, the seasons),
which left the small one's segments 26 dp tall under a thumb. The player's episodes sheet still used Uta's frost
segments, and the title page and See all each drew a picker pill of their own.

### Decision
- On the phone `SegmentedChoice` is 46 dp tall (the page's) and 40 (in a sheet or beside a heading), the chosen one's
  fill 4 dp in on every side (its radius half its height), 16 or 14 dp beside each word, the words' roles unchanged
  (13 and 12 semibold). It is laid out at least 48 dp tall, the capsule in its middle, and each segment spans those 48
  and is at least 48 across, so every segment is a 48 dp target that nothing beside it can take.
- The TV, where nothing is touched, keeps the TV mocks' 40 and 32 (`tv-series`, `tv-sources`): at 40 the seasons beside
  "Episodes" stood a quarter taller than the approved mock and pushed the episodes down.
- One control everywhere: where up to four options do not fit their room (or there are more), the choice is Hanji's
  `PickerPill`, as tall as the segments it stands for, raising the options on the sheet. The player's and the title
  page's seasons and See all's genres use it; Uta's `GlassSegments`, its picker pill and `SegmentsSurface` are removed.
- The phone's quality filter on the sources (the sheet and the player's panel) never scrolls (the owner: "the sources
  quality segment control is not contained and it scrolls") and is always segments, whatever the count: one for each
  resolution there is and All, never the picker ("for phone i asked you to have segment control only without the
  count"). It shows the resolutions alone ("All", "4K", "1080p"); how many each holds is said ("4K, 4 sources"). It
  spans the sheet's words with `SegmentedChoice(fillWidth = true)`: each segment its word's width and an equal share of
  what the words leave. Where the words need more than that width (six at a large font), the first of these that fits:
  the room beside each word narrows from 14 dp down to 6; the words take the smaller type (`segmentTight`, 10.5); only
  then may a narrow segment be less than 48 dp across, every one still 48 tall. No word is ever cut or ellipsized. The
  four-option rule above stays for the choices with a picker (the seasons, the genres). The TV panel keeps its mock's
  counts.

## Amendment (2026-12-08): Paper is removed; two papers remain

### Context
The owner, on the light paper: "also remove paper theme as it looks weird".

### Decision
- **Two papers:** Ink (`#000000`, the default) and Charcoal (`#111114`). Paper, the warm white, is gone from Settings
  (TV and phone), from `:core:model` (`PaperChoice`) and from `:core:designsystem` (`Paper`), with every path that
  existed only for it: its colour roles, the accents' light-paper stops (each accent is now its one dark-paper stop,
  and its `-text` stop is unchanged), the near-white `onAccentFocus` (`ColorMath.focusInkOn` is only ever deep), the
  paper shadow under TV focus with no title colour and under art (`--vv-art-shadow`), the shorter heroes and stages
  that ended straight (phone Home 552 dp, TV Home's 300 dp stage, the TV title's 304 dp art), the light status bar
  over Home's hero, and the system bars' dark icons.
- **No stage theme.** `StageTheme` drew pictures, the hero and the player in Ink on Paper and changed nothing on Ink
  and Charcoal; with both papers dark it did nothing, and it is removed with its uses. Pictures and the player are dark
  on both papers; Charcoal's stage is Charcoal, as it always was.
- **A stored Paper reads as Ink.** A choice of Paper saved in DataStore, or in a backup, is a name no paper has any
  more, and reads as the default, Ink, keeping the accent; nothing is migrated and Room is untouched.
- **Settings › Appearance** shows the two papers as the mock's cards, across the room the mock's three took; each
  preview's row of tiles runs on to its right edge as a row of cards does. The notes under them say what each is for
  ("Black, for films and OLED screens." "Soft black, for a lit room.").

### Consequences
- The rest of this ADR stands for Ink and Charcoal; where it speaks of Paper (its values, its `onAccentFocus`, its
  shadow, its stage) it describes what was removed.
- `docs/design/hanji/` keeps the Paper mocks (`tv-home-card-paper.jpg`, `phone-home-paper.jpg`, the third card of the
  Appearance mocks) as history; they are not built.

## Amendment (2026-12-08): the phone's grouped rows are cards

### Context
The phone's Settings and its pages listed their rows as Hanji's settings list (`.p50-set`): full width, a hairline
under every row and under every group's label. The owner, using it on the phone: "the mobile settings screen looks like
a ruled notebook so we need to redo that better". There is no mock for these pages; the architect chose grouped cards,
built from Hanji's own parts (its Card's surface and radius, its List's divider from where the words start, its
pressed row's tint).

### Decision
- **A group is one card.** The second surface (`surface2`: it reads as a card on both Ink and Charcoal, as
  Appearance's paper cards do) at Hanji's medium radius (16 dp, Hanji's Card and ChoiceCard), a gutter in from the
  page, cards 24 dp apart. The group's label (the eyebrow) stands where the card's words start, 8 dp over it.
- **Rows inside a card** keep Hanji's settings row: 16 dp in from the card's sides, at least 56 dp tall (65 with a
  second line), the title in the row role, the second line dim, values, status pills, chevrons and switches at the
  end, and what is too wide goes under the words at a large font, as before.
- **The only lines are between rows inside a card:** the paper's hairline at 60 % of its strength, 1 dp, from where
  the row's words start to the card's edge (Hanji's `List` divider). None between cards, none full width, none above
  the first row or below the last. Once a page has scrolled, its top bar keeps its hairline, which is chrome, not a
  rule between rows.
- **Pressed**, a row's whole part of the card takes Hanji's pressed tint (the ink at 6 % in its paper), inside the
  card's corners at the first and last rows; rows still never move, and the tint keeps the row wash's clock (ADR 0016).
- Each row draws its own part of its card from its place in the group (`GroupPlace`), so Settings and the Add-ons
  page stay lazy lists that build only the rows on screen; drawing a part is a rounded rectangle and a rect in draw,
  with no clip, layer or allocation.
- Phone only. The TV keeps its focusable rows, and its setup keeps its ruled list of what is added.

### Consequences
- `GroupHead`, `GroupRow` (now given its `GroupPlace`, or none for a bare row) and `rowPress(place = …)` in
  `:core:designsystem` draw the cards; Settings, Add-ons, an add-on's page, the subtitle style page, Backup and the
  phone's setup use them. The TV's setup draws its own label and hairlines with `hairlineAt`.
- The sheets (`SheetChoices`, `SheetActionRows`) keep their own rows: they stand on the sheet's surface, not the page.
