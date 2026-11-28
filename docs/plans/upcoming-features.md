# Upcoming features

What comes after the phone build. Proposed 2026-11-26 by the architect; the owner chooses the order. Each item
gets its own spec or plan, and its own PR(s), when it starts. Update this file as items start and land.

## Where things stand

Merged and on the owner's phone (2026-11-25): expired debrid link recovery, device-aware Play, Dolby Vision
profile 7 → 8.1 with libdovi (confirmed on a UHD Blu-ray remux: 0 RPUs failed), 8K releases ranked behind
what the device plays, a dead logo link showing the title's name, and the full stats for nerds.

## In progress: the slow-network pack (chosen 2026-11-26)

Goal: smooth playback on slower connections. The owner chose all four parts; the architect decided the design
below. Order: S1 and S2 in parallel, then S3 (needs S2) and S4 (needs S1).

### S1. Fit the connection (built)

- **Speed.** A sustained download speed per transport (Wi-Fi, cellular, wired), learned while playing: the network
  rate over 10-second windows while the player is loading, ignoring each session's first 3 seconds, as a moving
  average (a new sample moves it a fifth of the way). Kept in DataStore. Unknown until first measured; while unknown,
  ranking is as today.
- **A release's bitrate.** The Search API's when it gives one, else its size (`behaviorHints.videoSize`, else the size
  in its name or description, such as "55.46 GB") over the runtime (the meta's runtime: a movie's, else the series'
  typical one; add-ons give episodes none of their own). Unknown when either is missing.
- **Fits** when the bitrate is at most 75 % of the speed; an unknown bitrate fits. Ranking: availability, then
  won't-play, then fits, then the rest as today, by the owner's direction (2026-11-26) "fit should be based on device
  and video so that it does not make the viewing experience worse". Speed never lowers quality beyond what this device
  can show and the connection forces:
  1. **Never worse than needed.** With the speed unknown, or every release fitting, the order is exactly today's. When
     the first release fits it keeps its place, and the fitting ones keep the usual order (preferred quality, as-made
     over reduced, the rest); speed only takes candidates away.
  2. **Device-aware.** When the first doesn't fit, the fitting ones are ordered to keep what this screen shows of it
     (`PlaybackCapabilities.screenHeight`): heights above the screen's count as the screen's (a 1080 × 2400 phone gets
     a fitting 1080p as readily as a 4K; a 4K TV keeps 4K), and the dynamic range counts as the device shows it
     (Dolby Vision, HDR10+, HDR10, SDR): a fitting release that keeps it comes before one that loses it.
  3. **Video-aware.** Then the first's edition where names say (Extended, Director's Cut, IMAX, Unrated), the viewer's
     audio language, then one no taller than the screen before one taller (the architect's review of #70: on a 1080p
     phone a 2160p release shows what a 1080p one does, for more battery and heat; a 4K TV is unchanged), then the
     highest bitrate: a better encode of the same height beats a starved one.
  4. **When nothing fits.** Nearness first (the architect's review of #68): those at or under the full speed, kept as
     in 2 and 3; then those over it in steps of 15 % of the speed, the nearest step first and, within a step, the
     first's dynamic range kept, then the smaller overshoot (S2's storage buffer absorbs a little). A Dolby Vision
     release at twice the speed never beats an HDR10 one 10 % over; within about 15 % the Dolby Vision one wins. Never
     simply the lowest bitrate.
- **Sources** says it under the status line of a release that needs more than the full speed: "May stall: needs about
  60 Mb/s, this connection gives about 25". Between 75 % and 100 % of the speed there is no line ("needs 21, gives 25"
  would confuse); ranking still puts such a release after those with headroom.
- **Stats** (Network) shows the remembered speed: "Usual speed: 25 Mb/s (Wi-Fi)".

### S2. Bigger buffer on storage, read ahead (built)

Built 2026-11-26 as designed below; how it works is in `docs/ARCHITECTURE.md` ("Storage buffer") and
`docs/specs/player.md`. Reworked 2026-11-27 with S3 after the device test on a host that caps each connection: pieces
are about 4 s of the media (2 to 32 MiB, 32 MiB while the rate is unknown), so the player's own piece, which comes
over one connection, is a few seconds; a re-buffer no longer stops the read-ahead (it steps aside only while the
player first buffers after a start or a seek); and the player claims a piece before it opens it, so it reads from
storage what the read-ahead brought of it rather than fetch it all again.

- **Cache.** The player reads through Media3's `SimpleCache` (`CacheDataSource`) in the app's cache directory, least
  recently used first out, 2 GB by default. Settings: 1, 2 or 4 GB, and Clear.
- **Read-ahead.** A job downloads ahead of the read position into the cache, up to 20 minutes ahead or the budget.
  It keeps going while paused and through a re-buffer, and stops when the title closes.
- **Cache key.** The release's identity, not its link, because debrid links expire and rotate: add-on, file name
  and size (and info hash when known). A recovered link (#54) then reuses what was downloaded.
- **Stats** show the buffer ahead in time and MB, and the cache's size.

### S3. Parallel downloading (built)

Built 2026-11-26 as designed below; how it works is in `docs/ARCHITECTURE.md` ("Parallel downloading") and
`docs/specs/player.md`. The device test (2026-11-27, Sintel at 3.45 Mb/s through a proxy capping each connection at
1.6 Mb/s) found the probe working but the stalls going on: the player's own 32 MiB piece came over one connection at
half real time, and every re-buffer cancelled the read-ahead. Reworked with S2 (above): small pieces sized to the
media, the read-ahead going on through re-buffers (and not waiting at a start on a host learned at more than one
connection), and S4 waiting while the probe measures (`NetworkDiagnostics.measuringConnections`).

- **In the read-ahead job:** up to 4 workers, each fetching its own next piece (never one in flight or the player's).
- **On only when it measures faster.** In the first minute of reading ahead it tries 1, 2 and 4 connections (about
  15 seconds each, while all are busy) and keeps the fewest within a tenth of the fastest, per host (the link's host
  before redirects), remembered on the device and measured again after a week. 429, 503 or a refused extra connection
  drops the host to one for the run. Settings › Playback › Parallel downloading: Automatic or Off.
- **Stats** show the connections in use beside the speed: "4.1 Mb/s now · 3 connections", "now" being what came from
  the network over the last few seconds, the read-ahead's included.

### S4. Step down before a stall (built)

- **Detect.** While playing: the download rate over the last 20 seconds below the release's bitrate while the buffer
  ahead falls under 20 seconds, or two stalls within 3 minutes.
- **Act.** Switch to the best release that fits the measured speed, ranked by S1 and in the same audio language,
  prepared at the same second through #54's recovery path.
- **Setting:** "When the connection can't keep up": Switch automatically (default), Ask, or Never.
  - Switch automatically shows a short notice: "Switched to 1080p to keep playing".
  - Ask shows a pill to switch.
- **Limits.** It never steps up mid-film, and never below 720p without asking. A release is lighter only by at least
  one of S1's 15 % steps (85 % of the bitrate or less): seen on the POCO, a stereo release 9 % lighter than the 5.1 one
  cost about 10 s of re-buffering, dropped 5.1 and stalled the same.
- **As built.** The download rate is the speed the connection sustains while the network is busy for the film (S1's
  samples, which S2 takes from files only, never HLS, DASH or live), so a size-capped buffer that sits full under 20 s
  of a remux never reads as slow. The buffer ahead is the player's and, after it, what S2's storage holds, so minutes
  stored never step down early. The language kept is the audio track heard. Ask's pill goes after 20 s in view, the
  notice after 4 s; Never watches nothing at all. On a 1080p phone a fitting 1080p is taken over a 2160p that shows the
  same there (S1's screen rule, above). The stats say "Stepped down: 2160p → 1080p (connection)", or with the height
  unchanged the bitrates, "1080p, 3.5 → 2.6 Mb/s (connection)". The Settings row says Switch, Ask or Never. See
  `docs/specs/player.md`.

## Chosen next (2026-11-26)

The owner chose these three after the slow-network pack. Not chosen, so dropped: Bluetooth audio sync, a
year-in-film page, and a home-screen widget. The rule for all of them, as for S1: decisions are made from the
device and the video, and never make viewing worse.

| Feature | What it does |
| --- | --- |
| **Fill the screen without cropping** (built; see `docs/specs/player.md`) | Velvet finds the black bars burned into a film's frame (a 2.39:1 film encoded at 16:9) and zooms just enough to remove them, never into the picture itself. Decided from the device's screen shape and the video's real picture area: on a 20:9 phone a scope film fills the screen; on a 16:9 TV, or for a film with no bars, nothing changes. |
| **Chapters** (built) | Chapter marks from the file (many remuxes have them) on the seek bar, and a way to jump to the next one. As built: Velvet reads Matroska's chapters itself (the default edition, the viewer's language, no hidden, disabled or sub-chapters; Media3 1.11.1 reads them but mixes editions and fails on sub-chapters), MP4's come from Media3; gaps in the seek bar on phone and TV, the chapter's name while scrubbing on the phone, the list on the app's sheet from More (phone) and in the player's panel (TV), next and previous by holding OK on the TV's jumps, and the count in the stats. See `docs/specs/player.md`. |
| **Play on TV from the phone** | Choose a film on the phone and it starts on the Fire TV, with the phone as the remote. Comes with the TV build. |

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
| 2 | **Instant start** (built, to be measured on the phone) | The likely release's link is ready while the title page is read, so Play starts in about a second. Playback begins on a short buffer that grows, and if the first release doesn't answer quickly, the next one takes over. As built: the player prepares at once (subtitles asked for ahead and kept in memory; what the video is never holds it up); a link's redirect is remembered for the process, so the start's later reads, seeks and read-ahead go straight to the file; after 2 s on the title page Play's release is got ready in the storage buffer (link, header, index and ~5 s from where Play starts; only a release that opens without a debrid service fetching it), and one found refused or silent is passed over before the tap; a start silent for 8 s is a refused link; each start's timeline from the tap is in the stats and the log. The start buffer stays 2 s. See `docs/specs/player.md`, "Instant start". | Medium |
| 3 | **Continue on any device** | Progress, watchlist and history synced between phone and TV (Trakt, or AIOStreams' Jellyfin-compatible server forwarding to it). Stop on the phone, carry on from the same second on the TV. | Medium |
| 4 | **Instant next episode** (built, to be measured on the phone) | During the credits, the next episode's link and first seconds are fetched, so the next one starts at once. As built: at the up-next's preload point (2 min before the credits) the next episode's release is got ready beside the episode playing, with its subtitles; the up-next and the controls' Next start it from storage. | Small |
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
