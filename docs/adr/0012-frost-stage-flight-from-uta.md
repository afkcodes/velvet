# 0012 Frost material, page stage and flight transitions from Uta

Status: Superseded by 0013 (2026-11-22): the owner rejected the frost look on the device. The page stage and flights may return as a new proposal. Originally accepted 2026-11-22. Supersedes the Haze choice in DESIGN.md v0.14 and the NavDisplay
animation and `SharedTransitionLayout` parts of DESIGN.md v0.16. ADR 0006 (Navigation 3 for the back
stack, saved state and ViewModels) stands.

## Context
The owner wants Velvet's look and motion to match their own app, Uta: a light fog glass, a page
ground lit by the cover, and buttery shared-element navigation. Uta already solves this on the
owner's POCO F4 at 120 Hz, with measured numbers (`docs/reference/uta-frost-motion.md`):
- Its glass is light (nav tint at 32 %) over a live blur of the content behind, read at about 1/20
  resolution with one shared blur for the bottom chrome; readability comes from the ground, a baked,
  exposure-corrected "Room". Velvet's first fog glass (Haze) needed 70-97 % black to keep AA over
  worst-case posters and read as dark slate.
- It replaced `NavDisplay`'s `AnimatedContent` and `SharedTransitionLayout` after measuring a 10-20 ms
  lookahead cost on a pop's first frame and a 41-48 ms hitch from recomposing the page underneath.
  Its own page stage and flight deck run tile → album and back at p50 7 ms, p95 12-13 ms.
The owner gave Velvet permission to reuse Uta's design and code.

## Decision
Port Uta's foundations into Velvet, adapted to Velvet's modules, standards and TV support:
- **Frost** in `:core:designsystem`: backdrop capture (GraphicsLayer recording), the glass node and its
  recipes, the shared band blur for the bottom chrome, soft blur strips, glass availability (API 31+
  with cross-window blur enabled), the solid fallback. Haze is removed.
- **Room** replaces the flat tinted ground: the cover baked small and off the main thread (blur,
  saturation, colour blend, exposure), veil and grain, crossfaded between titles, with the record
  light eased in the draw phase. Cover palette selection by hue family.
- **Motion**: Uta's spring and timing tokens (`Feels`, CSS curves) in `VelvetMotion`.
- **Page stage** (presentation only; Navigation 3 keeps the back stack, saved state and ViewModels):
  one spring per page, push from the right over a dimmed page that recedes, tab fades, pages drawn as
  Offscreen textures while moving, predictive back that follows the finger on the phone and keys on TV.
- **Flight deck**: shared-element flights that draw the larger end's own render node (no second
  bitmap), interruptible, with title flights and shadow hand-off; tile → Detail, Detail → Streams,
  continue watching → Player.

## Consequences
- Velvet gets Uta's measured smoothness and look; the code is the owner's and is adapted, not
  pasted (Velvet's packages, tokens, tests and quality gates apply).
- Fire OS (API 28-30) gets the solid glass path and the baked Room, which needs no RenderEffect.
- Screens built before the port (Home, Setup, the player in progress) move onto the stage and frost.
- `docs/reference/uta-frost-motion.md` is the shared reference for every agent.
