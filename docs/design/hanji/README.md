# Velvet in Hanji: the approved mocks

Approved by the owner on 2026-12-07 (ADR 0020). Build every screen to these, and measure the result on the devices:
the TV mocks are laid out at 960 x 540 dp and rendered at 1920 x 1080 (the Sony's screen); the phone mocks at 412 dp
wide, rendered at twice that (the POCO is 393 dp wide: keep the mock's proportions and the dp values below).

The values (sizes, colours, radii, spacing) are in `source/`: `vv.css` is the shared stylesheet on top of Hanji's own
(`design/parts/00-head.html` in hanji-web), and each `*.screen.html` is one screen with its own styles at the top.
`hanji_tokens.py` is Hanji's colour maths ported from `packages/tokens/src`: the papers, the twelve accents, the status
colours and the readable `-text` stops (Velvet uses its Ink and Charcoal and the accents' dark stops only). Where the
mock and Hanji's source disagree, the mock wins; where a value is missing from both, ask the architect.

## Screens

| Mock | Screen and state |
| --- | --- |
| `tv-home-play.jpg` | TV Home, focus on Play: accent ring, filled with the hero's colour (rust) |
| `tv-home-card-ink.jpg` | TV Home, focus on the first Continue watching card: accent ring, the card's own picture glowing behind it; the hero follows the card |
| `tv-home-row2.jpg` | TV Home, a poster row further down, Home Alone in focus |
| `tv-home-nav.jpg` | TV Home, focus on the Series tab; Home stays chosen |
| `tv-series.jpg` | TV series page, focus on Resume S1 · E4; Season 1 chosen; episodes with ticks and progress |
| `tv-sources.jpg` | TV Sources panel from the right, the source playing now in focus; a fake flagged |
| `tv-player.jpg` | TV player controls, focus on Sources; chapters on the seek bar |
| `tv-player-white.jpg`, `tv-player-bars.jpg` | The same over a white frame and over colour bars |
| `tv-appearance.jpg` | TV Settings, Appearance: papers and accents; focus on Charcoal (ring on a lighter card). Its third card, Paper, is no longer built (below) |
| `tv-home-card-charcoal.jpg`, `tv-home-card-paper.jpg`, `tv-home-card-ink-azure.jpg` | TV Home on Charcoal, on Paper (no longer built), and on Ink with Azure |
| `phone-home-ink.jpg` | Phone Home, top of the page |
| `phone-title.jpg` | Phone film page: Resume, progress, "Play picks", the story |
| `phone-sources-sheet.jpg` | Phone Sources sheet, 4K chosen |
| `phone-player.jpg`, `phone-player-white.jpg`, `phone-player-bars.jpg` | Phone player sideways, and over white and colour bars |
| `phone-upright.jpg`, `phone-upright-white.jpg` | Phone player upright, and over white |
| `phone-appearance.jpg` | Phone Settings, Appearance. Its third card, Paper, is no longer built (below) |
| `phone-home-charcoal.jpg`, `phone-home-paper.jpg`, `phone-title-amber.jpg` | Phone Home on Charcoal and on Paper (no longer built); the film page with Amber |

**Paper is no longer built** (ADR 0020, amended 2026-12-08: "also remove paper theme as it looks weird"). Velvet has
two papers, Ink and Charcoal. The Paper mocks and the third card of the Appearance mocks stay here as history; build
Appearance with the two cards across the room the three took, and build nothing from a Paper value in `source/`.

## Rules the mocks show

- The accent is TV focus, what is chosen (accent-soft fill, `-text` label) and progress. Nothing else.
- TV focus (amended 2026-12-07, ADR 0020; the mocks still draw the ring and the tinted fill it replaced): no ring
  anywhere. A control (a button, a circle, a tab, a segment, a side tab, a row of words) grows as the mocks show (1.06;
  rows do not grow) and fills with the exact accent, its words and glyphs in `onAccentFocus` (an ink in the accent's own
  hue at 4.5:1 or better on it: deep, HSL lightness .16, Scarlet's `#520400`; never white or black; values and second
  lines too, set apart by weight), under a glow of the title's colour where it has a picture (none without one). A card
  grows (1.08) under its own picture's light and its name turns the exact accent. A release in the sources and a
  paper's card grow a little onto the lighter surface, their main words in the exact accent; an accent's swatch keeps
  its colour, its name in the accent. What is chosen and not focused keeps its accent-soft fill.
- Over a picture, controls carry their own dark (`--vv-over`, the scrim at 60 %, and a hairline). No outlined words.
- Status keeps its colours with every accent: Ready green, Downloads first blue, warnings amber.
- Pictures, the TV hero and the player are dark on both papers.

Screens without a mock (Search, Library, the rest of Settings, setup, the side menus) use the same parts and rules.
