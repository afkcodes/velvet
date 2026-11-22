# 0014 Design spec and mockups removed

Status: Accepted (2026-11-22).

## Context
After several rounds (Mona Sans and fog glass, then Marquee, then a direction on the owner's hanji design system),
the owner judged that none of the designs matched what they expect and asked for everything in `design/` and every
published design page to be deleted.

## Decision
- `design/` is removed: `DESIGN.md`, the Marquee mockups and their generator, the original HTML prototype and its
  tools, and `design/brand` (the app icon and TV banner sources; the app keeps its generated icon and banner
  resources).
- The published design pages are deleted: the four directions, Marquee every screen, the player in every state,
  Velvet on hanji, the original prototype and the app-icon concepts.
- ADRs 0008, 0012 and 0013 and the plan stay as history; their links to `design/` no longer resolve.

## Consequences
- Until a new spec lands, the code in `:core:designsystem` (Figtree, graphite and white, squircle buttons, solid
  Phosphor icons) is the reference for UI work, and the look changes only on the owner's direction.
- The `velvet-design-system` skill describes that code, not a spec.
