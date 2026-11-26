# Upcoming features

What comes after the phone build. Proposed 2026-11-26 by the architect; the owner chooses the order. Each item
gets its own spec or plan, and its own PR(s), when it starts. Update this file as items start and land.

## Where things stand

Merged and on the owner's phone (2026-11-25): expired debrid link recovery, device-aware Play, Dolby Vision
profile 7 → 8.1 with libdovi (confirmed on a UHD Blu-ray remux: 0 RPUs failed), 8K releases ranked behind
what the device plays, a dead logo link showing the title's name, and the full stats for nerds.

## 1. The TV build (next)

Every main screen already has a TV layout, written alongside the phone's, but none has run on a TV, and the
TV side is much thinner than the phone's:

| Area | TV UI files | Phone UI files |
| --- | --- | --- |
| Player | 2 | 24 |
| Settings | 1 | 13 |
| Setup (adding add-ons) | none | none (shared) |

### Setting up from the phone (first TV feature)

Typing a long add-on link with a remote is miserable. The TV shows a QR code; the phone opens it, the owner
pastes the links there, and they appear on the TV. Links stay secrets end to end (encrypted at rest, redacted
in logs, never in the QR code itself).

### How TV is tested

Real devices only: the owner's Fire TV Stick 4K Max (per the phase 2 plan), never an emulator.

Owner, once:

1. Fire TV: Settings → My Fire TV → About, click the device name 7 times; Developer options appear.
2. Developer options → ADB debugging on.
3. Send the IP from Settings → My Fire TV → About → Network.
4. When the TV asks "Allow debugging?", choose Always allow.

Architect:

- Install a separate test copy (`codes.afk.velvet.profile`); touch nothing else on the TV.
- Drive it from the Mac with key events (arrows, OK, long-press OK, Back) and walk every screen: focus
  placement and restore, nothing clipped or trapped, Back always works, frame timing.
- Playback set: Dolby Vision web releases (8.1) and remuxes (7 → 8.1), HDR10+, Atmos (E-AC-3 JOC and
  TrueHD) and DTS passed through to the sound system, frame-rate matching for 23.976 films, and SRT, ASS
  and PGS subtitles.

Owner, at the end: a couch check with the real remote, and what the TV and sound system themselves show
("Dolby Vision", "Atmos"), which the architect can't see.

Still needed from the owner: the Fire TV's generation, the TV model (does it show Dolby Vision and HDR10+?),
and the sound setup (TV speakers, soundbar or receiver; Atmos?).

## 2. Features, ranked by how much the owner would notice them

The architect's recommendation: the TV build now, with **Never stall** and **Instant start** alongside it.

| # | Feature | What the owner would notice | Size |
| --- | --- | --- | --- |
| 1 | **Never stall** | Play picks a release the connection can sustain: Velvet now measures each release's bitrate and the download speed (the 55 GB Obsession remux needed more than the Wi-Fi gave). If a film still keeps stalling, Velvet moves to a lighter release at the same second, reusing the expired-link recovery. | Medium |
| 2 | **Instant start** | The likely release's link is ready while the title page is read, so Play starts in about a second. Playback begins on a short buffer that grows, and if the first release doesn't answer quickly, the next one takes over. | Medium |
| 3 | **Continue on any device** | Progress, watchlist and history synced between phone and TV (Trakt, or AIOStreams' Jellyfin-compatible server forwarding to it). Stop on the phone, carry on from the same second on the TV. | Medium |
| 4 | **Instant next episode** | During the credits, the next episode's link and first seconds are fetched, so the next one starts at once. | Small |
| 5 | **Storage-backed buffer** | More of the film kept on the device, so skipping back is instant and short Wi-Fi drops don't stall. | Small |
| 6 | **Sound** | Night mode (quiet loud scenes), dialogue boost, and the audio language remembered per show. | Small |
| 7 | **Subtitles** | Picked by language automatically, subtitles matched to the exact file so they're in sync, and size and background settings. | Medium |
| 8 | **TV home screen row** | Continue Watching on the Fire TV home screen. | Small |
| 9 | **New episodes** | A calendar, and a notification when a watched show gets a new episode. | Medium |
| 10 | **Downloads** | Save a film to the phone for flights. | Large |

## Also open

- The player's open and close frames (141 ms and about 80 ms when last measured).
- Test the Indian Cinema and Access Bollywood add-ons.
- The owner's real-AIOStreams shakedown and the home server setup (when the owner is at home).
- Whether to commit `infra/cricfy-addon/` (without `node_modules` and `.wrangler`): the owner's call.
