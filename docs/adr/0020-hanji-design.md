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
(warm white `#F0ECE3`), each with its own ink, dims, surfaces and hairlines from `packages/tokens`. Twelve accents
(Scarlet the default; Rose, Ember, Amber, Lime, Moss, Teal, Azure, Cobalt, Iris, Violet, Mono), each a pair for light
and dark papers, with a soft tint and a `-text` stop nudged to 4.5:1 on its grounds (Hanji's `css.ts` text ramp, with
the readable-label fix of hanji-web pull request #1). Status keeps its own colours with every accent: Ready is green,
"Downloads first" blue, warnings amber. Pictures, the TV hero, the player and anything over a picture stay dark on
every paper (they use Hanji's `scrim` and `on-scrim`).

**The accent marks three things only:** the TV focus ring, what is chosen (a tab, a season, a filter: accent-soft
fill, `-text` label) and progress.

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

**TV focus** (the owner's direction; it replaces "no focus borders"): what has focus grows (a button 1.06, a card 1.08)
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
- Focus animates scale, ring and tint in draw or graphics-layer lambdas; moving focus recomposes nothing.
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
