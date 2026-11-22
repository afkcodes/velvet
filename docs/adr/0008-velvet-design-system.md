# 0008 Velvet design system rules

Status: Accepted (2026-11-22); its look (colours, type, Phosphor icons, fog glass) superseded by 0015 (2026-11-23)

## Decision
The design in `design/DESIGN.md` and the prototype is binding:
- Projection-room look: true black, accent sampled from each title's artwork for focus, Play and
  progress. Type: Mona Sans (wide cut for display, normal for text).
- Icons: Phosphor, outline at rest and fill when focused, selected, current or on; transport and
  status icons always fill.
- Buttons are pills, icon-only buttons circles; cards and rows 12 dp radius.
- TV navigation is a top bar of light text over artwork; no sidebar.
- No focus borders. Focus is scale plus light through one `FocusStyle` interface (Projector,
  Loupe, Depth; choice pending). Focused items never overlap headings or neighbours; glows are never
  clipped; Loupe motion has no overshoot.
- Fog glass only where text or controls sit on artwork or video; pre-blurred fallback on API 30-.
- All text passes WCAG AA, including dimmed states.

## Consequences
All tokens and components live in `:core:designsystem`; features never hard-code visuals.
