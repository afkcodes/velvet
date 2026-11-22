---
name: velvet-design-system
description: Velvet's Marquee visual system for Jetpack Compose on TV and phone - graphite and white colour tokens, Figtree and DM Mono type scale, shapes (52 dp buttons at radius 12, pills, circles, radius 10 art), full-bleed key art with title logos, dark shades and Apple TV-style soft focus behind hero text (no glass panels), the phone bottom bar and TV top bar, TV focus by size and shadow (and the card focus styles), solid Phosphor icons, logo and contrast rules. Use for any UI work - a new screen, component, focus effect, animation or styling change - and when reviewing UI against design/DESIGN.md and the Marquee mockups.
---

# Velvet design system: Marquee

The source of truth is the **Marquee** section at the top of `design/DESIGN.md` (v0.19, ADR 0013)
and the mockups in `design/marquee/` (every screen on phone and TV; published at
https://claude.ai/artifact/ARXkBAvTMzVjdqZprv3uPc). The CSS in `design/marquee/gen/` is the source of
every value; when this skill and the mockups disagree, the mockups win, and you fix this skill.
Everything visual lives in `:core:designsystem`; feature modules never declare colours, sizes,
fonts or icons themselves.

Older parts of DESIGN.md (true black, cover tints, Mona Sans, fog glass, Haze, pills everywhere) are
superseded wherever the Marquee section says otherwise. The old prototype
(`design/prototype/`) is history for TV focus motion only.

## Units

- Mockup CSS px are dp. Phone screens are 412 dp wide; TV screens are 960 x 540 dp (1080p / 2).
  The phone player is landscape, 915 x 412 dp.
- Open `design/marquee/m-<screen>-phone.html` or `-tv.html` (after `design/marquee/fetch-art.sh`)
  to see a screen at its true size; render it with headless Chrome to compare with a Roborazzi
  screenshot of the same state.

## Colour

| Token | Value | Use |
| --- | --- | --- |
| page | `#0E0E10` | Every screen background, and the colour of every shade over art |
| card | `#1B1B1E` | Cards, fields, grouped lists, skeletons |
| fg / fg2 / fg3 | `#F5F5F7` at 100 / 68 / 48 % | Text roles; never text below fg3 |
| line | white 8 % | Hairlines between rows, the bottom bar's top edge |
| action | `#F5F5F7` with page-colour text | The one primary button per screen |
| secondary | white 14 % | Secondary buttons and square icon buttons |
| pill | white 10 % (selected: `#F5F5F7` with page text) | Filters, seasons, library tabs |
| ok / warn | `#6FD39A` / `#F2BF5E` | Instant or connected / not cached |

- No colour comes from covers. No tinted grounds, glows or washes.
- Contrast: body text at least 4.5:1, large text and icons 3:1, on the page, on cards and on the
  darkest point of a shade where text sits over art.

## Type

Figtree (OFL, rounded geometric, bundled as a variable font resource) at 400, 500 and 600 only; DM Mono 400 for release names
only. Tabular figures for all numbers.

| Role | Phone (sp) | TV (sp) |
| --- | --- | --- |
| Page title | 34 / 600, -0.035em | see TV mockups |
| Section heading | 20 / 600, -0.02em | 15 / 600 |
| Title in a row | 15 / 600 | 13.5-14.5 / 600 |
| Body | 14.5-15 / 400, line 1.5-1.55 | 14 / 400, line 1.5 |
| Facts and meta | 13.5 / 400, fg2 | 14 / 400 |
| Eyebrow | 11 / 600, uppercase, +0.1em, fg3 or fg2 | 11 / 600 |
| Button | 16 / 600 | 15 / 600 |
| Nav label | 11 / 500 | 15 / 500 tabs |
| Release name | DM Mono 12.5 | DM Mono 12.5 |

## Shape

- Buttons: 52 dp tall on phone (46 on TV), radius 12. The primary is white; secondaries are white
  14 %. A two-line primary (action plus "31 min left") is 58 tall.
- Pills: 34 tall, fully rounded. Icon-only buttons: circles (40 over art, 48 in action rows with a
  label under them).
- Art: posters and stills radius 10; Home posters have no captions; episode stills 138 x 78 on phone.
- Grouped lists: cards radius 14, rows at least 56 tall with hairlines between them.
- Badges (4K, DOLBY VISION, ATMOS): 10 sp 600 caps, 1 dp outline at 38 %, radius 4. Chips (release
  facts): 11 sp 600 on white 10 %, radius 5; the decisive one inverted.

## Art, shades and logos

- Heroes are full-bleed key art with a dark shade in the page colour: top for the status bar, bottom
  (and left on TV) behind the text. Text sits only where the shade is darkest.
- No glass panels and no backdrop blur behind controls. The one blur is `HeroArt`'s soft focus: the hero's own
  picture goes out of focus where its text and buttons sit (Apple TV style, Android 12+; Fire OS keeps the
  shade only). Over video, controls sit on a black gradient and in black 50 % circles.
- Title logos from Cinemeta; a logo whose mean luminance is under 0.33 is drawn as a light
  silhouette. Missing art uses a card-coloured fallback, never an empty box.
- Progress: a 3 dp white bar on white 28 % inside the still; a watched tick is a filled white
  circle with a page-coloured check.

## Navigation

- Phone: a solid bottom bar, page colour at 98 % with a top hairline; Home, Search, Library,
  Settings with icon (24 dp) and label; current white, others fg3. No floating pill.
- TV: a top bar over the art: brand left, Home, Movies, Series, Library centred, search and settings
  icons right; current in white, others fg2. No sidebar, no panel.
- OK is the primary action; long-press OK is the second. Back is always the system Back.

## TV focus

- Buttons, pills, rows and keys: scale 1.07 and a soft shadow (`0 14 34 black 55 %`), never a
  border or ring. A focused list row also gets a white 10 % fill.
- Cards keep the `FocusStyle` setting (Projector, Loupe, Depth): no borders, nothing overlaps or
  clips when focused, rows keep the focused card pinned and remember their position.
- Overscan-safe padding: 48 dp at the sides.

## Icons

Phosphor (MIT), **always the solid Fill weight**, in every state (the owner's explicit rule). State shows in
colour (current white, others fg3), never in weight; there is no outline set. One API: `VelvetIcon(icon, ...)`.
Never Material Symbols.

## Motion

- Standard curve `CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)`, no overshoot on scrolling.
- Animate in `graphicsLayer {}` and lambda modifiers so nothing recomposes per frame (see
  `jetpack-compose-performance`).

## Checking your work

- Roborazzi screenshots for every state of a screen on phone (412 x 915 dp) and TV (960 x 540 dp),
  compared side by side with the mockup of the same screen.
- Then the POCO (the `velvet-verify` skill): the screen must match the mockup on the device.
