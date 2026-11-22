# 0013 Marquee visual direction

Status: Superseded by 0015 (2026-11-23). Originally accepted 2026-11-22. Supersedes ADR 0012's frost material and Room, and DESIGN.md
v0.14-v0.18. ADR 0012's page stage and flight transitions are not adopted now; they return as a
proposal when navigation motion is built.

## Context
The phone Home built to DESIGN.md v0.14-v0.17 (immersive hero, cover-tinted ground, fog-glass
buttons, floating nav) and then a port of Uta's frost onto it were both rejected on the device by
the owner ("insanely bad"). A design interview found: everything read generic, dark and muddy; the
glass, the hero and the font were wrong. The owner wants premium like Apple TV, Mubi or Netflix,
never editorial, dark but not gloomy, a geometric modern face, and no glass or blur at all. Four
directions were mocked up on phone and TV with real artwork; the owner chose A, Marquee.

## Decision
Velvet's look is Marquee, specified in DESIGN.md ("Marquee", v0.19) with every screen mocked up in
`design/marquee/`:
- Graphite `#0E0E10` page, `#1B1B1E` cards, `#F5F5F7` text and the one action; no colour from covers.
- DM Sans for all text, DM Mono for release names (both OFL, bundled as font resources).
- Full-bleed key art with title logos and dark shades; one white primary per screen.
- No glass, blur or backdrop effects anywhere (Haze is not used); panels over video are dark fills.
- Phone: solid bottom bar. TV: text top bar; focus is size and shadow, never a border.

## Consequences
- `:core:designsystem` gets new tokens, fonts and components; Mona Sans, fog glass and the
  cover-tint ground go once nothing uses them.
- Screens are rebuilt to the mockups, Home first; the player and stream list keep their logic and are
  restyled.
- Agents build from the mockups' CSS values; a screen is not done until it matches them on the POCO.
