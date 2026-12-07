# 0015 Velvet as the video sibling of Uta

Status: Superseded by 0020 (2026-12-07). Originally accepted 2026-11-23. Supersedes 0013 (Marquee) and the "no glass" part of 0008; follows 0014. ADR 0012's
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
  blob and `search-2-line` barely differs, so active Search is Velvet's own glyph, `search-line`'s geometry with the
  ring and handle 1.35 times as thick (`VelvetSearchBold`; amended 2026-11-23). Phosphor is removed. The path data is generated from the pinned
  `remixicon` 4.5.0 package by `tools/generate-remix-icons.py`.
- **Frost, on chrome and buttons only**, ported from Uta into `:core:designsystem/frost` as Velvet's one blur
  mechanism (`StatusBarBlur` and `ScrollBackdrop` are gone): a `Backdrop` records part of the screen as it draws (a
  render node, not a bitmap), and `frostGlass` redraws it through a blur of 26 dp and saturation 1.5, small (about a
  twentieth on the POCO), under Uta's "nav" recipe (tint `#1C1A18` at .32, sheen white .06 to .02, rim white .045 and
  a .07 top edge). It is on the tab capsule, Home's Settings capsule and the hero's round buttons. Soft strips, not
  glass, take the status bar (blur 14, ink .62 to clear, shown once the page has moved 40 dp); the strip that took
  the bottom of the screen under the tab bar was removed at the owner's word (amended 2026-11-23). Below Android 12, or with window blurs off, glass is the
  solid `#1C1D20` with the same tint and rim, and the strips are their ink alone.
- **The hero** (amended 2026-11-23, the mock `home4`): 540 dp from the top of the screen (was 610), its words 66 dp
  above its foot and the first section pulled 58 dp into it. The art is sharp at the top and flows into a blur from 27
  dp above the words' first line (`--bt`, measured per hero, as the logo and the title move it): five layers of the
  art's own blur (2, 5, 10, 18 with saturation 1.1, 30 with 1.15; CSS standard deviations), each fading in from
  `--bt` + 0/32/65/108/162 to whole at + 54/97/140/194/270 dp, over a shade of Ink at 0 at `--bt` − 60, .22 at + 40,
  .42 at + 150 and .55 at the foot; one mask fades the art, its blur and its shade into the room together (solid to 64
  %, clear at the foot), so the blur samples only the art. Below Android 12 one soft copy (the art decoded a tenth of
  its size) stands for the five. Once the art has arrived and `--bt` is known, the piece is drawn once into a picture
  that moves with the pager (a live platform blur is applied again at every draw, and the hero's glass draws the stage
  every frame). Nothing on a hero page moves once it is shown (the owner, 2026-11-23): a page waits for its title's detail
  (1.5 s at most) and then fades in once, art and words together; the badges' row keeps its place while its page is
  on screen, and a page whose releases carry none is laid out without it the next time it is shown. The carousel's dots
  stand 40 dp above the hero's foot, under the buttons.
- **The room**: the front hero's art, baked once off the main thread (`blur(60px) saturate(1.25) brightness(.72)`, as
  the mock's CSS) and kept in the image loader's memory cache, lights the top of Home under a veil of ink and a 6 %
  grain, and crossfades in 1.1 s as the pager turns.
- **Phone navigation** is a floating frost capsule of three tabs (Home, Search, Library), 52 dp tall (48 until the
  owner asked for a little more, 2026-11-23), 22 dp above the bottom of the screen (higher by the system's navigation buttons when there are any). Settings leaves the tabs and opens from
  Home's top row. The TV keeps its top bar.

## Consequences
- Home is drawn as the mock: its stage (room, art, shades) is drawn behind the list and moves with it, so the hero's
  glass reads a backdrop it is not part of. Other screens take the tokens and icons now and are redesigned next.
- Live blur costs the render thread a few small passes per frame while something moves under glass; nothing
  recomposes for it. Fire OS (API 28 to 30) always gets the solid glass.
- Screenshot tests at the POCO's size turn the platform's window blurs on, so they show the glass the phone shows.
- Every icon call site states whether its element is active.

## Amendment: the phone player (2026-11-23)
The owner approved the player's mock (`player.html`, `player-panel.html`, `pl-*.html`, 873 x 393 dp, the POCO in
landscape) and asked that every piece of its chrome be the same frost as Home's.
- **Frost over the film.** The video is on a `SurfaceView` (HDR, Dolby Vision, tunneling and secure decode need it;
  a `TextureView` is not an option), composited under the window, so a `Backdrop` of the screen holds only the hole the
  surface punches. While any of the player's glass is shown, `:core:playback` copies the picture (`PixelCopy`) at a
  sixth of its size (a twelfth since 2026-11-28, below), 12 times a second while it plays and once while it is paused (`VideoFrames`), and the screen
  records that copy, under the same dim and shades as the film, as the backdrop its glass reads
  (`backdropSource(shown = false)`: recorded, not drawn). Copying stops the moment the glass goes. Where the picture
  cannot be copied the glass is its solid stand-in, as below Android 12. Twelve was measured on the POCO against 8 and
  15: at 12 the frost lags the film by under 100 ms (a copy takes about 3 ms), at 8 it trails moving scenes by up to
  130 ms, and 15 costs a tenth of a core more for nothing seen.
- **The side panels** (the mock's `.ppanel`: blur 30, `#161619` at .74) are the sheet's glass, `GlassStyle.Sheet`, the
  same recipe, with the mock's lit left edge and the shadow it casts left; every other piece of the player's chrome is
  `GlassStyle.Nav`.
- **The 10-second jumps** follow the mock: the line glyph at rest and the fill under the finger, as the player's other
  glass buttons. Play and Pause stay solid.

## Amendment: tiles cut from the backdrop, and the title page's hero as Home's (2026-11-23)
The owner saw a card's poster turn into a backdrop on the title page ("the cover art is changing from tile to the detail
page"). Of the architect's options they first chose wide art cards, then, seeing them, **vertical tiles cut from the
backdrop**: the picture tapped is the picture the page opens on. Posters as the title page's hero were tried and turned
down.
- **The tile** (`home5/home.css`, `screens/base.css` `.vcard`, `.grid3v`): the approved poster size, 128 x 192 (2:3),
  radius 8, showing the title's backdrop cut to fill it at the place the title page's hero anchors it (`object-position:
  50% 30%`, `HeroArtAlignment`), so the tile is the hero's picture in small. Under a foot shade of `#08080A` at .72 at the
  foot, .25 at 34 % and clear from 58 %, the title's logo is centred at the foot, 10 dp in, at most 34 dp tall, its own
  shape, with `drop-shadow(0 2px 8px rgba(0,0,0,.5))`, a dark logo as a light silhouette. The name and its line stay
  under it as the posters had them. Rows (Home's catalog rows, Search's rows, the title page's "More") and grids, three a
  line, 12 dp apart and 18 between lines (My List with its NEW EP tag, See all with the year). Search's top result keeps
  its layout with a 104 x 156 tile of the backdrop, no logo (its name is beside it), under its soft shadow. Continue
  Watching keeps its wide stills.
- **The art** is what the add-on lists with the title (Cinemeta lists `background` and `logo`); what lacks it takes it
  from the title's cached detail, and a title never looked up is asked about (a few at a time, the first twelve of a
  list). With no backdrop anywhere the tile shows the poster, cut the same way, with the name in words. Never a blank
  tile. The logo's shadow and silhouette are baked once into its picture by the image loader, off the main thread.
- **The title page keeps the tile's picture**: its hero shows the backdrop the tile showed (the cover in its key), not
  another the title's detail brings, so the art is the same from the tap to the landing and back (ADR 0016's flight,
  which now carries the tile's backdrop uncut and opens from the tile's cut to the hero's).
- **The title page's hero is Home's** (the owner: "the detail screen hero height seems bigger than homescreen"; the
  mock's `title.css`): 540 dp, the words 66 dp above its foot (on a series the resume line under the actions lifts them
  by its height), the logo's box 240 x 84, and the story pulled 42 dp up into the hero's fade, as Home's first row is, so
  it starts 42 dp under the actions. The blur's anchor still follows the words (27 dp above the kicker).
- **The hero arrives once** (the owner saw "the blur on the detail page and the gradient flash"): the art was drawn
  sharp as soon as it came, and its blur and shade, anchored to the words, came when the title's detail had laid the
  words out. Now nothing of the art is drawn until the picture has come and the words are laid out; then the art, its
  five blurs and its shade fade in together over `Arrives` and never change. A flight landing on a hero not yet ready
  holds until it is (a second and a half at most) and lets go once it has faded in under it. (Amended 2026-11-24, ADR
  0016's "The flyer becomes the hero": the title page's hero is now the same look baked in software off the main
  thread, `prepareHeroArt` and `bakeLook`, measured within 5 of 255 of the live one; the words' anchor is taken once they
  stand where they stay, their logo's shape known, and the badges' row keeps its place while their answer is unknown, as
  Home's does, and is left out from the start when the video is already known to carry none. Opened with no flight, it still fades in once over `Arrives`.)

## Amendment: the frost over the film, measured (2026-11-23)
Measured on the profile build (R8, not debuggable) on the POCO at 120 Hz with Perfetto and `dumpsys gfxinfo`, over
Tears of Steel:
- **One blur for all the glass over the film.** Each piece of glass blurred the film for itself: with the controls up,
  six pieces were 24 render passes a frame, 12 frames a second, and the render thread's frame took 4.7 ms on the big
  cores and 11.2 ms whenever the scheduler woke it on a little one after the 80 ms between copies (every such frame
  missed its deadline). The film's backdrop is now shared (`rememberBackdrop(shared = true)`): it is blurred once for
  each recipe into a layer of its own, and each piece of glass draws its part of that one blur: 5 passes, 3.3 and
  8.3 ms. The look is unchanged (the player's screenshots move by at most 3 of 255 on the glass). Other backdrops keep a
  blur for each piece of glass, which reads only what lies near it.
- **Copies recompose nothing** (`VideoFrames.ready` changes only when readiness does; derived from each copy, it made
  every copy schedule a recomposition), and **one is taken ahead of the glass** as a finger comes down on the film
  (`VideoFrames.prepare`), so the glass's first frame stands on the film as it is, and its first copy, which waits 2 to
  9 ms on the GPU on the render thread, is not taken while the frames that bring the glass are drawn.
- **Tried and left out**, each measured on the same journey: a copy at a twelfth of the size is no quicker (its time is
  the wait for the GPU, not the pixels); asking for each copy just after a frame moved that wait onto the frame's own GPU
  work; waiting for a frame that draws nothing was no better than copying in turn. Twelve copies a second stand.
- **Result**, three runs each, frames past their deadline by `gfxinfo`: the controls shown and hidden twelve times over
  the film, 2.6 % before and 1.1 % after (p99 14 and 13 ms); the journey `profile-measure.sh` measured until now, whose
  taps after the first landed on Play and so paused and played the film with the controls up, 10.3 % and 6.3 % (p99 19
  and 17 ms), and 10.1 % and 5.5 % counted from the title page and back. That journey's p99 of 69 to 89 ms is the
  player's start (one frame of about 140 ms: 61 ms composing the player, 57 ms in its first effects) and leaving it
  (frames of 77 and 82 ms: 44 ms forgetting it, the window turning back), not the frost; the script now measures the
  three apart. With the controls and the Speed popover up over the playing film the app takes 37 % of a core, 40 %
  before (21 % and 20 % with no chrome).

## Amendment: one choice of a few, segments or a picker (2026-11-24)
The owner: "this segment control on the sources sheet looks weird, and in other places as well it seems to get clipped",
and then, of a capsule that scrolled when its segments did not fit: "this scrolling segment control is not good." Two
controls had grown apart (`GlassSegments` for the seasons and the sources, `SegmentedControl` for Library and Search),
each with its own geometry, motion and press; the chosen pill was not concentric with its capsule; on the sources sheet
the capsule was frost with no backdrop of its own, so it was the solid stand-in, a dark slab inside the sheet's glass;
and four seasons or more were crushed beside "Episodes". Decided by the architect, to whom the owner delegated it:
- **One control**, `GlassSegments`, wherever a choice of a few appears: the title page's and the player's seasons, the
  sources' resolutions, Library's and Search's All / Movies / Series, and See all's genres (which were a row of chips
  that scrolled, `ChoiceChip`, now removed). The player's speeds stay a row of Bone pills (`pl-speed`): a popover's
  choices, not a segmented control in its mock.
- **It never scrolls.** It is a segmented control for up to four short choices that fit on one line in the room it is
  given at the current width and font scale, measured as it is laid out; otherwise it is a **picker pill**: the same
  capsule, 36 dp, with the chosen one's label and a down line glyph ("Season 2 ⌄", "All genres ⌄"), which raises the
  one sheet with every choice as a row (its count or detail at the end, the chosen one ticked); a row chooses and lowers
  it. Raised from a sheet that is up (the sources' resolutions), the picker takes that sheet's place and gives it back
  (`SheetState.showOver`): still one sheet. Where it lands: a series with one to three seasons has segments beside
  "Episodes", four or more the seasons' picker (each season's row says how many episodes it holds); the sources'
  resolutions are segments while they fit (All and four resolutions are five: the picker); Library's and Search's All /
  Movies / Series are always segments (the order and the count beside them shorten first); See all's genres are the
  genres' picker.
- **Concentric segments.** The capsule is 36 dp tall (radius 18) and 3 dp in on all four sides, the segments 30 tall
  (radius 15), 13 dp to each side of their words (the mock's `.seasons`; `.seg2`'s 14 is not kept), each as wide as its
  label in semibold so a choice moves nothing. The highlight is drawn where the chosen segment is laid out, in the
  capsule's own space, so at either end it is as far from the capsule's end as from its top. It travels on `Snap`, x
  and width together, as the tab bar's; a segment goes down as a tab does and the capsule never moves; the pill goes down
  as glass buttons do.
- **Two surfaces.** Over the page the capsule is frost, its highlight the chrome's 10 %. Inside a sheet or a panel that
  is already glass it is a quiet fill on that glass, the chrome at 6 % under the frost's rim, never a blur of its own
  or the solid stand-in, its highlight the chrome at 12 %. The pill is the same capsule on either.
- **Words.** The chosen one semibold chrome, the rest the chrome at 52 %; a count 5 dp after its label, tertiary, and
  secondary on the chosen segment, where tertiary on 12 % is 4.35:1 against the 4.5 words need.

## Amendment: subtitles, one renderer and the viewer's style (2026-11-24)
The owner approved the subtitle style page's mock (`m-substyle.html`, `more.css`'s `.preview`, `.seg3`, `.srow.col`), and
the architect, to whom they delegated the rest, decided:
- **One renderer.** `Subtitles` in `:core:ui` draws every subtitle's text: the player's, on the phone and the TV, and the
  page's live preview, which is the same renderer scaled to its frame (so its Large is the mock's 19 on 196 dp), over the
  title watched last (an episode's still, else the backdrop) or Velvet's own neutral frame (drawn by
  `tools/draw-subtitle-preview-frame.py`). The preview cannot show anything the film will not.
- **The look.** Figtree semibold on lines of 25 for 19. Shadow, the default, is the mock's two shadows (`0 1px 3px` black .9
  and `0 0 8px` black .6, the soft one drawn by an invisible copy of the words under them); Outline a dark line of .12 em;
  Box a box of black at 40, 60 or 80 %, .4 em to each side of the words; None. Sizes are 1, 1.2, 1.45 and 1.75 times
  today's base (18 on the phone, 22 on TV), Large by default; the inks are white (Bone), a warm white, yellow, cyan and
  green, each light enough for the dark edge. The words rest 12, 30 or 56 dp above the picture's foot, and while the
  controls show they keep clear of them (8 above the phone's controls, over the TV's scrub bar) unless the viewer turns
  that off. Picture subtitles (PGS, VobSub) are left as their file places them.
- **ASS/SSA keep their own look.** Text from an ASS track keeps its colours, its box and its file's place and size in the
  video's frame; the viewer's size scales it (Large keeps the file's own), nothing else does. Where the file draws no box,
  its words take the outline, as ASS draws by default (Media3 does not report the file's own outline). A styled file's
  cues at the very same place are one block, a line each.
- **Picture-in-picture** shows the film and its subtitles alone, the subtitles scaled with the window; its three buttons
  are the transport's glyphs, white, drawn into bitmaps once (`RemixIcon.toBitmap`).

## Amendment: the phone player's menus on the app's sheet, fogged over the film (2026-11-28)
The owner liked the chapters' list on the app's sheet (`SheetTitle` and `SheetChoices`) but not its fog: that sheet
frosts the pages, which hold no film, so the film showed through it sharp. #81 moved the chapters into More's popover;
the owner then directed the opposite (2026-11-28):
- **Every menu of the phone's player is the app's sheet**: Speed, Fit (since 2026-12-03 in More, with Sources in its
  place on the bar) and More, each thing More opens (Chapters, Sleep
  timer, Audio delay, Subtitle delay, About this release; Stats for nerds puts the sheet away and shows the stats), and
  the two side panels, Subtitles & Audio and Episodes. The phone's popovers (`.pop`) and side panels (`.ppanel`, with
  their lit edge, shadow and dim) are gone; the 2026-11-23 amendment's side panels and the 2026-11-24 amendment's "the
  player's speeds stay a row of Bone pills" no longer hold on the phone.
- **Fogged over the film.** The player hosts its own `SheetHost` over the film and provides it as `LocalSheet`, so
  nothing in the player raises the app's sheet; its glass reads the film's copy, the backdrop the popovers read, and it
  is not in what it reads. One sheet implementation: the same parts, springs, dim, grab, pull and Back.
- **Centred and 600 dp at most** (`SheetWidth.OverFilm`) wherever the window is wider than that (landscape), so the film
  shows on both sides; full width upright, as the app's sheets are. Height by the sheet's own rule (652 dp, never more
  than three quarters of the window): 295 dp of the POCO's 393 in landscape, its top 98 dp down and 40 under the top
  row's circles; what is on it scrolls past that.
- A panel opened from another (More's rows, the delays under the tracks) shows its sheet in the other's place, the
  sheet never lowered between. Subtitles & Audio stacks its two lists, each under its name with its delay below it and
  the sound switches under the audio, because at 600 dp two columns leave a track's name 226 dp and its long names
  ("English · Dolby Digital Plus 5.1 · Atmos", 265 dp) would wrap; opened from Audio it opens at the audio. Episodes has
  the seasons at the end of its title's line, as the title page does (segments while they fit, else the picker).
- **No card inside the sheet** (the owner: "I don't think we need a card inside the sheet"): every sheet's rows, the
  app's too, stand straight on its glass, their words as far in as its title, a hairline between them.
- **The fog is dimmed as the stage is.** The player's copy of the film is dimmed under the sheet as the screen is, so the
  sheet's glass frosts the dimmed stage, as the mock's `.sheet` frosts its `.scrim`. Over a white frame its words then
  stand at 9.6:1 and more (primary) and 5.9:1 (secondary); without it the secondary words fell to 4.0:1. The tertiary
  words (a row's value or meaning) were 4.2:1 at the top of an untitled sheet over a frame that is all white, so the
  sheet over the film has its own glass, `GlassStyle.SheetOverFilm`: the sheet's recipe with its tint at .82 (the
  app's sheets keep the mock's .74, their pages being dark), the least that holds them at 4.5:1 on More's first row
  over white (the architect's decision).
- **Cheap over the film.** Measured with More up over a playing 24 fps film on the POCO at 120 Hz (Perfetto, 15 s):
  90 % of frames janky, the render thread's frame 10.5 ms at the median and 12.3 at p90, 94 % of it on the little
  cores (0 to 3, at 1.5 to 1.8 GHz), every frame drawn whole (2400 x 1080); per copy of the film 11 offscreen passes (2.5 ms:
  two shared blurs, the sheet's 30 dp at the chrome's scale being 4.15 pixels, past the 4 where Skia shrinks first, and
  each saturation a pass of its own), the copy read back on the render thread (`copySurfaceInto`, 3.7 ms) and uploaded
  again (0.66 ms for 400 x 170), the main pass's 47 ops (3.3 ms) and the swap (1.3 ms); the GPU 4.2 ms a frame. So:
  each recipe blurs at its own scale (two passes), the saturation is the blurred layer's paint (no pass of its own),
  the film is copied at a twelfth (a quarter of the pixels to read back and upload; glass reads it at about a
  twentieth), a copy is a layer of its own and redraws nothing around it, each piece of glass is a layer of its own,
  what stands on the sheet is cached as one, and nothing recomposes for a copy (pinned by tests).
- While a sheet is up the controls stay under its dim, but for the jumps and play, which step aside as they did for the
  popovers (the sheet rises where they stand).
- **Hold the dimmed controls' frost while a sheet is up; the sheet's fog stays live** (the owner, 2026-11-28, on the
  architect's measurements). From the moment a sheet opens the controls' glass reads the film's frame as it was then
  (`PlayerLive.HeldStill`, a copy of its own) under the same darkening and dim, and takes no new copies; one sheet
  taking another's place keeps it held; as the sheet goes down the live film comes back under the held frame, which
  fades as the sheet lowers (`heldShare`), so nothing cuts. While held the controls are one offscreen picture, each
  piece of glass is a render node clipped to its bounds, and the position's ticks (four a second) draw the times and
  the scrub bar in layers of their own. Measured on the POCO (2026-11-28, the 5.1 test film playing): scrolling a sheet
  over the film, 918 frames, 1.4 % past their deadline (90th percentile 9 ms, 99th 11 ms); a sheet standing, 37 % of
  the frames that carry only a new copy or a tick finish past 8.3 ms (median 10 ms, was 90.5 % at 17 ms), and
  SurfaceFlinger presents all but 2 in 15 s on time. The renderer still damages the whole window on every frame
  (`Drawing 0 0 2400 1080`), so the copy's redraw is not yet confined to the sheet's glass: issue #87.
- **The TV is unchanged**: its right-side panels stay, with the same items, order and words (AGENTS.md rule 3).

## Amendment: the player's menus at the side, the controls away, real frost (2026-11-28, later)
The owner, on the POCO, of the sheet above: "on sheet from bottom is not looking good". The owner chose a panel at the
right in landscape and left the rest to the architect ("you choose which has the best ux and easy ux"). This replaces,
for the phone's player, the sheet's place, the held frost and the sheet's tint above; the rest of that amendment holds.
- **Landscape: a panel at the right, the window's whole height** (`SheetPlacement.Side`, `SheetWidth.Side`, 360 dp).
  It is the same sheet (`SheetHost`, `SheetState`, its parts, springs, dim, Back), placed at the end: it comes in from
  the edge on `Feels.Sheet` and goes on `SheetClose`; a pull towards the edge past 110 dp or faster than .5 dp/ms puts it
  away on `DragOut`, else it springs back on `SheetReturn`; a tap on the film beside it and Back put it away too. Its
  start corners are the sheet's 28 dp, its others past the screen's edge. Its words keep clear of the system's bars and
  the camera's cutout at its top and its end, on whichever side the phone is turned (the POCO's cutout is at the left
  or the right in landscape), and its glass reaches under them. The film does not move: the panel stands over it. 360
  holds a track's long name on one line ("English · Dolby Digital Plus 5.1 · Atmos" needs 265 dp in the choice's type
  and has 286) and leaves the POCO 513 dp of film, its middle clear; 340 left one dp to spare, 380 takes 20 more of the
  film for nothing a row needs. Upright the player keeps the sheet from the foot, full width. The subtitles keep to the
  film beside the panel (2026-11-29): centred in what it leaves and wrapped to it. They are wrapped only at the two
  settled widths, the whole film and the film beside the panel at rest, never at a width between, so no word moves from
  line to line: as the panel slides the one layout crossfades into the other, both centred in what shows beside it
  (`PanelAtEnd` over `SheetState.endCoverPx`, read while placing and drawing). A file's own (ASS/SSA) lines keep the
  place the file gives them, and upright the sheet leaves them where they were.
- **One way back.** A panel opened from another (More's rows, the delays under the tracks) takes its place, never a
  second panel over it, and has the way back to it: an arrow in a 36 dp circle before its name (`SheetBack`, shown by
  `SheetTitle` in its head), which Back takes too; Back on a panel opened by itself puts it away, as a tap on the film
  and a pull do. Where a panel was opened from is the ViewModel's (`PlayerUiState.panelFrom`, `onPanelBack`). The
  architect's choice: Back undoes the last step, as Android's Back does, and the film and the pull put everything away.
- **Every panel has its name at its top, which stays** while what is under it scrolls; a list fades over 24 dp at an
  edge it can still be scrolled past (`scrollFade`, `ScrollFadeLength`), and its last row comes to rest the window's
  bottom inset and 10 dp over its foot (`sheetFoot`). More is "More"; Subtitles & Audio is under that name, its two lists
  under their names as the TV's panels set theirs (the kicker, uppercase): the subtitles and their delay, then the audio,
  night mode and dialogue boost (the TV's audio panel's order) and the audio's delay. The fade is the sheet's, so the
  app's sheets whose choices scroll (Settings' languages and licences) fade their last row where the screen's edge cut
  it; a list that does not scroll is drawn as it was.
- **The controls step away while any menu is up**, in either orientation (`PhoneLook.controls`): the top row, the
  transport, the times, the scrub bar and the options bar fade out on `Feels.Fade` as it opens and back as it goes. From
  the moment it opens they are out of what a screen reader reads (#88). The held frost of the amendment above
  (`PlayerLive.HeldStill`, `VideoStill`'s held copy, `heldShare` and the controls as one offscreen picture while held)
  is gone: it kept the dimmed controls' glass from taking new copies under the sheet, and with the controls away there
  is no glass under the menu to hold. Each piece of glass is no longer a render node of its own clipped to its bounds
  either: it was there to confine what a new copy of the film dirties, and it cannot: every Compose layer that changes
  has the window's whole view drawn again (`GraphicsLayerOwnerLayer.invalidate` calls `AndroidComposeView.invalidate`,
  checked in Compose UI 1.13), and the renderer damages a view whose drawing is recorded again over all of its bounds.
  Confining it (#87) needs the copy drawn outside Compose's invalidation, a change of its own.
- **The film behind is dimmed as Uta dims a page under a push** (`SheetDims.FILM_DIM` = `Poses.PUSH_DIM`, .26, where the
  app's sheets keep the scrim's .5): with the controls away nothing else on the film needs setting apart from the menu,
  and the glass's own tint keeps its words' contrast.
- **Real frost.** `GlassStyle.SheetOverFilm` is the sheet's glass with its blur at 24 dp (the film's shapes still move in
  it), its saturation at 1.8 (their colours come through) and its tint at .77, over the film dimmed by .26: the film
  shows through it at 17 % of its light, where it showed at 9 % under .82 and the full dim. Its quiet words (a row's
  value, a choice's meaning, a title's line, an episode's number and length, a fact's name, a season not chosen) are
  secondary there, not tertiary (`SheetInk`); the episode playing is all primary on its lit row. .77 is the least tint
  that holds every word at 4.5:1 at the glass's brightest (the sheen's top) over a frame that is all white: a season not
  chosen on the segments' 6 % capsule is the word that sets it (4.5:1), then the chosen one on its 12 % pill (5.0:1),
  the secondary words on the glass (5.1:1) and the primary (8.0:1); over a typical frame (`#6B7B88`) the least is 5.9:1.
  `ContrastTest` pins every one. The app's sheets keep the mock's `.sheet` (.74, blur 30, saturate 1.5) over the pages.
- **Cost, expected** (not yet measured on the POCO): with the controls away, a new copy of the film blurs once, for the
  menu's recipe alone (two passes, where the controls' recipe made two more), and the main pass draws the film's hole,
  the darkening, the dim and the menu's glass with what stands on it as one picture: about a third of the 47 ops the
  sheet over the controls drew. The copy itself (3.6 ms read back on the render thread) and the swap are as before, so
  a frame that carries only a copy should take about 6 to 7 ms of the render thread on the little cores, under the
  8.3 ms of 120 Hz, against 10 at the median before; the window is still damaged whole (#87). The position's ticks
  draw nothing while a menu is up (the times are away), and nowhere change what a screen reader reads (#88): the times
  are drawn, and the scrub bar says the position, to the 10 seconds while the film plays.

## Amendment: the player's Sources (2026-12-03)
The owner approved a mock of switching sources while watching (`mock-sources`: the bar, the panel, the panel scrolled).
- **The phone's options bar** is Episodes, Subtitles, Audio, Speed, Sources (`RemixIcon.Layers`), Next and More. Fit is
  More's "Picture" row, saying the one set ("Fit"), and opens the panel it did. Where the buttons don't all fit (a font
  scale of 1.3, where the bar with Fit already lost More), each stands without what it is set to ("English", "Atmos",
  "1×"), so none is lost; at the mock's size nothing changes.
- **The Sources panel** is the player's own (the side panel in landscape, the sheet upright), its name set as the other
  panels' (22/26, where the mock drew 18/22) with "Who Is Alive? · 6 found" under it, and the rows exactly the title
  page's (`SourcesBody`). The release playing is in the pick's raised card, "PLAYING NOW" and an 18 dp tick at the line's
  end. A placeholder's badges and size are at 45 % and its name at 60 %, as the mock has them; what it is said to be is
  never dimmed.
- **Contrast.** On the film's lighter glass the mock's .55 words (a name, a unit, the service, a count) would be 3.7:1
  over a white frame, so they are the sheet's quiet ink there, secondary, as every panel's are (`SheetInk`): 5.1:1 on the
  glass, at least 4.6:1 in the card, where the sheen has gone down. The chosen resolution's count is primary on its lit
  pill. `ContrastTest` pins them. On the pages' own sheets nothing changes.
- **TV** has the title page's side panel and rows over the dimmed film, the one playing with the same eyebrow and tick;
  its bottom row's "Choose another release" is now "Sources".
