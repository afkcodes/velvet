# 0015 Velvet as the video sibling of Uta

Status: Accepted (2026-11-23). Supersedes 0013 (Marquee) and the "no glass" part of 0008; follows 0014. ADR 0012's
frost and room are adopted again in the form below; its page stage and flights are still not adopted.

## Context
After 0014 removed every earlier design, the owner set the direction: Velvet is the video sibling of Uta, their own
music app, and approved one mock of the phone Home (`home3/home-phone.html`, 393 x 873 dp, the POCO F4's screen),
with the "g" hero actions (glass circles around a white Play). They want the app to match the mock exactly, measured
on the phone, and icons that change with state. Uta's frost already runs on the POCO at 120 Hz with measured costs
(`docs/reference/uta-frost-motion.md`).

## Decision
- **Tokens are Uta's** (`VelvetColors`, `VelvetTypography`): Ink `#0C0D0F` ground; Bone `#F5F3EE` text at 1 / .72 /
  .55 / .25; the chrome's warmer `#F3EEE5` at 1 / .52 (and .10 for the current tab's pill); cards `#1C1D20`; the one
  action Bone with `#141414` text. Figtree at 400 to 700, laid out as CSS lays lines (the line its full height, the
  glyphs centred in it), so sizes from the mock's stylesheet land where the mock puts them. Art radius 8.
- **Icons are Remix Icon** (Apache-2.0), one API, `VelvetIcon(icon, contentDescription, modifier, active, tint)`: the
  line glyph at rest, the fill glyph when active (the current tab, a saved title, a control under the finger, TV
  focus). Transport glyphs (Play, Pause, seek) are always the fill. Search is the one exception: its fill is a solid
  blob, so active Search is `search-2-line`. Phosphor is removed. The path data is generated from the pinned
  `remixicon` 4.5.0 package by `tools/generate-remix-icons.py`.
- **Frost, on chrome and buttons only**, ported from Uta into `:core:designsystem/frost` as Velvet's one blur
  mechanism (`StatusBarBlur` and `ScrollBackdrop` are gone): a `Backdrop` records part of the screen as it draws (a
  render node, not a bitmap), and `frostGlass` redraws it through a blur of 26 dp and saturation 1.5, small (about a
  twentieth on the POCO), under Uta's "nav" recipe (tint `#1C1A18` at .32, sheen white .06 to .02, rim white .045 and
  a .07 top edge). It is on the tab capsule, Home's Settings capsule and the hero's round buttons. Soft strips, not
  glass, take the status bar (blur 14, ink .62 to clear, shown once the page has moved 40 dp) and the bottom of the
  screen under the tab bar (blur 8, ink .82 at the foot). Below Android 12, or with window blurs off, glass is the
  solid `#1C1D20` with the same tint and rim, and the strips are their ink alone.
- **The room**: the front hero's art, baked once off the main thread (`blur(60px) saturate(1.25) brightness(.72)`, as
  the mock's CSS) and kept in the image loader's memory cache, lights the top of Home under a veil of ink and a 6 %
  grain, and crossfades in 1.1 s as the pager turns.
- **Phone navigation** is a floating frost capsule of three tabs (Home, Search, Library) 22 dp above the bottom of the
  screen (higher by the system's navigation buttons when there are any). Settings leaves the tabs and opens from
  Home's top row. The TV keeps its top bar.

## Consequences
- Home is drawn as the mock: its stage (room, art, shades) is drawn behind the list and moves with it, so the hero's
  glass reads a backdrop it is not part of. Other screens take the tokens and icons now and are redesigned next.
- Live blur costs the render thread a few small passes per frame while something moves under glass; nothing
  recomposes for it. Fire OS (API 28 to 30) always gets the solid glass.
- Screenshot tests at the POCO's size turn the platform's window blurs on, so they show the glass the phone shows.
- Every icon call site states whether its element is active.
