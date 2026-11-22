---
name: velvet-design-system
description: Velvet's visual system, the video sibling of Uta (ADR 0015), for Jetpack Compose on TV and phone - Uta's Ink, Bone and chrome colour tokens, Figtree type laid out as CSS lays lines, Remix icons (line at rest, fill when active), frost glass on chrome and buttons (Backdrop, frostGlass, the status bar and bottom strips, the solid fallback below Android 12), the Home room, the floating phone tab bar and the TV top bar, TV focus by size and shadow (and the card focus styles), shapes, logos and contrast. Use for any UI work - a new screen, component, focus effect, animation or styling change - and when reviewing UI. The approved reference is the phone Home mock; measure against it, never eyeball.
---

# Velvet design system: Uta's video sibling

Velvet looks like the owner's music app Uta (ADR 0015). The approved reference is the phone Home mock
(`home3/home-phone.html`, 393 x 873 dp = the POCO F4); other screens are being redesigned to it and change only on the
owner's direction. Everything visual lives in `:core:designsystem`; feature modules never declare colours, fonts or
icons themselves. Build from the mock's CSS values and **measure** (mock: headless Chrome `getBoundingClientRect`, 1
CSS px = 1 dp; device: uiautomator bounds px / 2.75): within 1 dp, or say why.

## Units

- Phone: the POCO is 393 x 873 dp at 2.75x, status bar 28 dp, gesture navigation 24 dp. The mock's fake status bar is
  34 dp: place the top row relative to the real status bar (mock 38 = bar + 4). TV: 960 x 540 dp.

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

Remix Icon (Apache-2.0), one API: `VelvetIcon(icon: RemixIcon, contentDescription, modifier, active = false, tint)`.
The **line** glyph at rest, the **fill** glyph when `active`: the current tab, a saved title, a control under the
finger, TV focus. Transport glyphs (Play, Pause, seek) are always the fill. Search's fill is a blob, so active Search is
`search-2-line`. A new icon is a new `RemixIcon` entry plus a run of `tools/generate-remix-icons.py`. Never Material
Symbols, never Phosphor.

## Frost (`frost/`)

One blur mechanism for the whole app:
- `rememberBackdrop()` + `Modifier.backdropSource(backdrop)` record part of the screen as it draws (a render node).
  **A backdrop never contains the glass that reads it.**
- `Modifier.frostGlass(backdrop, radius = GlassPill, tracks)`: Uta's "nav" glass (blur 26 dp, saturation 1.5, tint
  `#1C1A18` .32, sheen white .06 to .02, rim white .045 + .07 top edge). Only on chrome and buttons: the tab capsule,
  Home's Settings capsule, the hero's round buttons. Pass `tracks` for glass that moves across its backdrop.
- `StatusBarStrip(backdrop, shown)`: under the clock, blur 14, ink .62 to clear, bar + 24 dp; fades in once the page
  has moved 40 dp. `ChromeFade(backdrop)`: 120 dp under the tab bar, blur 8, ink .82 at the foot.
- `rememberGlassLive()`: false below Android 12 (Fire OS) or with window blurs off; glass is then solid `#1C1D20` with
  the same tint and rim, and strips are their ink alone.
- Costs: everything runs on the render thread from recorded nodes; nothing recomposes while content moves under glass.

## The Home room

`Room(picture)`: the front hero's art blurred into light (`bakeRoomPicture`, the mock's `blur(60px) saturate(1.25)
brightness(.72)`, baked off the main thread by the image loader and cached there: `rememberRoomPictures`), under a 6 %
grain and a veil of ink (.30 at the top, .62 at 52 %, .90 at 80 %, ink at the foot), 760 dp tall, crossfading in 1.1 s.

## Components and shapes

- Buttons are pills, icon-only buttons circles. `PlayPill` (48 tall, min 156, Bone, play fill 22 + label, soft shadow,
  95 % when pressed); `GlassCircleButton` (48, icon 22 in chrome, 92 % when pressed); `GlassCapsuleButton` (a 44
  capsule, 40 circle, laid out 48 for the thumb). Touch targets are at least 48 dp even where the drawing is smaller.
- Art radius 8: stills 236 x 133, posters 128 x 192, the title and a "2023 · Drama" line under each (`CardCaption`).
- `QualityBadge`: 19 tall, padding 6, radius 4, 1 dp Bone .36 line, the release's own words ("Dolby Vision").
- `SectionHeader`: title and "See all ›" on one baseline.
- Logos: `HeroLogo` fits 240 x 84 at the logo's own shape with a soft shadow; a dark logo is a white silhouette.

## Navigation

- Phone: `PhoneTabBar`, a frost capsule (48 tall, padding 4) of Home, Search and Library, 22 dp above the bottom
  (higher by tappable system buttons); the current tab is a pill with its fill icon and label, the others their line
  icon at 52 %. Settings opens from Home's top row. Pages under it end with `tabBarClearance()` of space.
- TV: a top bar over the art (`TvTopBar`); focus is scale 1.07 and a soft shadow, never a border; cards keep the
  `FocusStyle` setting (Projector, Loupe, Depth). Overscan-safe padding 48 dp.

## Motion

- Standard curve `CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)`; the room's crossfade uses CSS `ease`.
- Animate in `graphicsLayer {}` and lambda modifiers so nothing recomposes per frame (see
  `jetpack-compose-performance`).

## Checking your work

- Roborazzi at the POCO's size (`w393dp-h873dp-440dpi`, the POCO's insets, `allowWindowBlurs()` so glass is live) for
  every state of a screen; TV at 960 x 540 dp.
- Then the POCO: install over the existing app (never uninstall), screenshot, dump bounds, side by side with the mock,
  a measurement table (the `velvet-verify` skill).
