# Velvet in Hanji: the approved mocks

Approved by the owner on 2026-12-07 (ADR 0020). Build every screen to these, and measure the result on the devices:
the TV mocks are laid out at 960 x 540 dp and rendered at 1920 x 1080 (the Sony's screen); the phone mocks at 412 dp
wide, rendered at twice that (the POCO is 393 dp wide: keep the mock's proportions and the dp values below).

The values (sizes, colours, radii, spacing) are in `source/`: `vv.css` is the shared stylesheet on top of Hanji's own
(`design/parts/00-head.html` in hanji-web), and each `*.screen.html` is one screen with its own styles at the top.
`hanji_tokens.py` is Hanji's colour maths ported from `packages/tokens/src`: the papers, the twelve accents, the status
colours and the readable `-text` stops. Where the mock and Hanji's source disagree, the mock wins; where a value is
missing from both, ask the architect.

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
| `tv-appearance.jpg` | TV Settings, Appearance: papers and accents; focus on Charcoal (ring on a lighter card) |
| `tv-home-card-charcoal.jpg`, `tv-home-card-paper.jpg`, `tv-home-card-ink-azure.jpg` | TV Home on Charcoal, on Paper, and on Ink with Azure |
| `phone-home-ink.jpg` | Phone Home, top of the page |
| `phone-title.jpg` | Phone film page: Resume, progress, "Play picks", the story |
| `phone-sources-sheet.jpg` | Phone Sources sheet, 4K chosen |
| `phone-player.jpg`, `phone-player-white.jpg`, `phone-player-bars.jpg` | Phone player sideways, and over white and colour bars |
| `phone-upright.jpg`, `phone-upright-white.jpg` | Phone player upright, and over white |
| `phone-appearance.jpg` | Phone Settings, Appearance |
| `phone-home-charcoal.jpg`, `phone-home-paper.jpg`, `phone-title-amber.jpg` | Phone Home on Charcoal and Paper; the film page with Amber |

## Rules the mocks show

- The accent is the focus ring, what is chosen (accent-soft fill, `-text` label) and progress. Nothing else.
- TV focus: grow (button 1.06, card 1.08), the accent ring (2 dp, 3 dp on a card's art), the tint from the title's own
  picture (a button's fill; a card's glow is its own picture, blurred). No picture: the ring on a lighter surface.
- Over a picture, controls carry their own dark (`--vv-over`, the scrim at 60 %, and a hairline). No outlined words.
- Status keeps its colours with every accent: Ready green, Downloads first blue, warnings amber.
- Pictures, the TV hero and the player stay dark on every paper.

Screens without a mock (Search, Library, the rest of Settings, setup, the side menus) use the same parts and rules.
