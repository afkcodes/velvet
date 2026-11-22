---
name: velvet-design-system
description: Velvet's visual system for Jetpack Compose on TV and phone - colour tokens, artwork tint, Mona Sans type scale, shapes (pills, circles, 12 dp cards), Phosphor outline/fill icons, the three TV focus styles (Projector, Loupe, Depth) with exact values, fog glass and its Fire OS fallback, motion curves, logo and contrast rules. Use for any UI work - a new screen, component, focus effect, animation or styling change - and when reviewing UI against design/DESIGN.md and the HTML prototype.
---

# Velvet design system

The source of truth is `design/DESIGN.md` plus the prototype (`design/prototype/src.html`, live at
https://claude.ai/artifact/Fh9mCaK8ZkpCVFgr7ycETT). When this skill and the prototype disagree,
the prototype wins; fix this skill. Everything here lives in `:core:designsystem`; feature modules
never declare colours, sizes, fonts or icons themselves.

## Units: prototype to Compose

- TV prototype is 1920x1080 **px**; Android TV at 1080p is 960x540 **dp**. Divide TV px by 2.
  (Card 520 px wide = 260 dp; label 17 px = 8.5 sp; overscan 96 px = 48 dp.)
- Phone prototype is 412 px wide = 412 dp. Use the numbers as dp/sp directly.

## Colour

| Token | Value | Use |
| --- | --- | --- |
| `ground` | `#000000` | Every screen background |
| `s1` `s2` `s3` `s4` | `#0C0C0E` `#161619` `#212125` `#2E2E33` | Sheets, focused rows, tracks, chips |
| `line` | white 9% | Hairlines between rows |
| `fg` `fg2` `fg3` `fg4` | `#F2F2F3` at 100 / 78 / 64 / 20% | Text roles; `fg4` is decoration only, never text |
| `ready` `warn` `bad` | `#5EE08F` `#F3B450` `#FF7A7A` | Cached, not cached or may buffer, failed |
| `tint` / `deep` | sampled per title (default `#E8E8EA` / `#2A2A2E`) | Focus glow, primary button, progress, nav underline |
| `hatch` | 135deg stripes, white 17%, 3 px on 9 px | Not aired, credits, bitrate over the connection |

- `tint` comes from the artwork (androidx.palette in the data layer, cached per title), never
  computed in a composable. Skin tones are penalised when choosing it. Expose it through a
  `LocalTitleTint` composition local set by the screen.
- Contrast: body text at least 4.5:1, large text and icons at least 3:1, measured in the dimmed
  state too (Projector dims unfocused cards to 42%: their text must still pass). Small text never
  below `fg3`.

## Type

Mona Sans variable (`wdth` 75-125, weights 400/500/700), bundled as a font resource with variation
settings. One family, two cuts: wide (112-125%) for display and labels, normal (100%) for text.
Tabular figures for all numbers; units at 60% size in `fg3` ("9.8 GB", "25 Mb/s").

| Role | TV (sp, from 1080p px / 2) | Phone (sp) |
| --- | --- | --- |
| Display (tier, code, page title) | 24-52, 700, wide | 34-40 |
| Title | 14-17, 600 | 18-20 |
| Body | 13, line height 1.45 | 14-15 |
| Label / eyebrow | 8.5, 600, uppercase, +0.1em, wide | 10.5-11.5 |
| Data | 11-15, 500, tabular | 13-18 |

## Shape

- Buttons are pills (`RoundedCornerShape(50)`), icon-only buttons are circles. Never rounded
  squares for buttons.
- Radius: 6 dp data badges, 12 dp cards and list rows, 20 dp overlays, 28 dp sheets.

## Icons

Phosphor (MIT), shipped as two `ImageVector` sets: Regular (outline) and Fill. One API:
`VelvetIcon(icon, active = isFocused || selected || current || on)` swaps outline to fill.
Transport (play, pause, next, back 10, forward 10) and status (wifi, battery) are always Fill.
Never Material Symbols.

## TV focus: no borders, focus is scale and light

All three styles sit behind one `FocusStyle` interface so the choice is one line. Set tv-material
`border` to none and `glow` to none; apply Velvet's modifiers. `k` is 1 for posters and 0.5 for
wide cards (continue watching, episodes) so wide cards grow half as much.

| Style | Focused | Others | Light |
| --- | --- | --- | --- |
| **Projector** (recommended) | scale `1 + 0.12k`, spring with slight overshoot | brightness 42%, saturation 65%; their text stays at 82% opacity | halo: a pre-downscaled blurred copy of the card's own artwork behind it (no RenderEffect); one glint sweep on arrival; list rows light from the left in `tint`, others step back to 50% |
| **Loupe** | scale `1 + 0.16k`; neighbours `1 + 0.08k` and `1 + 0.025k`; side margins 30 / 12 / 3 px (15 / 6 / 1.5 dp) | brightness 62% beyond the neighbours | tinted shadow below (tint 55% mixed with black) |
| **Depth** | scale `1 + 0.1k`, swings in from the travel direction (rotateY 22deg, rotateX 16deg, 800 ms) | brightness 70% | logo floats forward 8 px with a drop shadow; specular sweep; shadow falls away from travel |

Rules for all three:
- Rows keep the focused card pinned to the left edge and remember their position
  (`Modifier.focusRestorer()`); the focused card grows away from the pinned edge.
- Nothing overlaps or clips when focused: headings sit 20 dp above the scaled card's top, labels
  and the row's left margin are never covered, and no container clips a glow or shadow (use
  `graphicsLayer { clip = false }`, padding that covers the halo, and curtains instead of masks).
- Loupe layout is computed once per move (margins and the scroll target together), then the row
  glides there in one motion: no overshoot, about 400 ms.

## Motion

- Standard curve `cubic-bezier(.2, .7, .2, 1)` (`CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)`).
- Row scroll and Loupe share that curve, no overshoot, about 400 ms per press.
- Projector's focus spring may overshoot slightly; scroll never does.
- Animate with `graphicsLayer { }` and lambda-based modifiers so focus moves don't recompose
  (see `jetpack-compose-performance`).

## Fog glass

Only where text or controls sit on artwork or video: the cloud behind hero and detail text (blur
30, darkened, radial fade, no edges), the band behind the top nav, the player's panels, chips and
toasts, the phone's stream sheet and hero base. Never on cards or lists.

- Android 12+: real backdrop blur (Haze, if approved as a dependency) with brightness 0.8 and
  saturation 1.2.
- Android 11 and below (Fire OS): no RenderEffect. Hero fog is a pre-blurred, downscaled copy of the
  backdrop; panels fall back to a darker translucent `s1` fill.

## Navigation and layout (TV)

- Top bar of light type over the artwork: Search icon, Home, Movies, Series, Library, Settings icon.
  Current page `fg`, others 60%, focus adds a 3 px (1.5 dp) underline in `tint`. No sidebar, no
  panel, no dimming. Down returns to where you were.
- OK is the primary action; long-press OK is the second (continue-watching card: details; poster:
  play or resume).
- Overscan-safe root padding 48 dp horizontal, 24 dp vertical.

## Logos and artwork

- Cinemeta logos; if a logo's mean luminance is under 0.33, render it as a white silhouette with a
  soft shadow.
- Unwatched episode stills are spoiler-blurred; missing artwork uses a dimmed fallback, never an
  empty box.
- Never a dashed progress strip; progress is a solid track in `s3` with `tint` fill.

## Checking your work

- Compare the Compose screenshot (Roborazzi, TV 960x540 dp) side by side with the prototype at
  the same state: `design/prototype/tools/shot.sh '<hash>' out.png 1920 1080`.
- The prototype's verifier shows what "correct" means: `design/prototype/tools/verify.sh` (overlap,
  clipping, glow clipping, contrast for every focusable in all three styles) and
  `node design/prototype/tools/motion.mjs lens|light|depth` (reversals, overshoot, late movement).
  The Compose screenshot tests must assert the same things for the real screens.
