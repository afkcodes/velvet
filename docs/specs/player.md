# Player spec

The owner's bar: the player is as feature-rich as the best players there are, with the best possible
picture and sound on the Fire TV and the phone. This is the complete list. Each feature says how
Velvet does it and when: **P2** = phase 2 M6 (needed for the gates; the phone is tested first, then the Fire TV), **P3** = phase 3 (everyday use),
**P4** = phase 4 (polish and advanced playback); "built" marks a row that is in the app. Decisions: ADR 0011 (our own
engine on Media3; native modules where Media3 stops). The player's look follows the design system in
`:core:designsystem`.

## Engine

| Feature | How | Phase |
| --- | --- | --- |
| `PlayerController` API: the only way features talk to playback (state as a `StateFlow`, commands as functions) | `:core:playback` | P2 |
| Media3 ExoPlayer engine with hardware decoders, renderers chosen per device capability | Media3 | P2 |
| Containers: MKV, MP4/MOV, TS/M2TS, WebM, AVI, FLV | Media3 extractors | P2 |
| HLS (`.m3u8`) and DASH (`.mpd`) links, which some add-ons serve; any other streaming kind (Smooth Streaming, RTSP) ends on "Can't play this release" with Choose another, never a crash | Media3's HLS and DASH modules; the controller checks the link's kind before the player sees it | P2 · built |
| ClearKey: a stream whose `behaviorHints.clearKey` gives a `keyId` and `key` (16 bytes each, in hex; a key id also as a UUID) plays decrypted, its license answered on the device with no network call. A key that isn't 16 bytes of hex is dropped when the stream is read, and the release then fails like any unplayable one, never a crash. One key per stream; the keys are secrets (redacted in logs, never stored) | `behaviorHints.clearKey` (a Velvet extension, not in the Stremio protocol) → `ClearKeyInfo`; `ClearKeyDrmProvider` with Media3's `LocalMediaDrmCallback` | P2 · built |
| A video that shows no picture within 6 s of playing with its data buffered fails as "Can't play this release" (Choose another) instead of waiting forever; pausing, buffering, audio-only media and a closed surface never trip it | `PlayerStateMachine` first-frame watchdog | P2 · built |
| Video codecs: H.264, HEVC 8/10-bit, VP9, AV1 (hardware where present), MPEG-2, VC-1 where the device decodes it | Media3 + device decoders | P2 |
| Software AV1 when the device has no hardware decoder | Media3 AV1 extension (libgav1/dav1d), built from source | P4 |
| mpv fallback engine for files ExoPlayer can't play (odd codecs, anime typesetting), behind the same `PlayerController` | Own JNI module over libmpv (LGPL build) | P4 |
| Hand off to an external player as the last resort | Intent with the stream URL and headers | P4 |

## Picture

| Feature | How | Phase |
| --- | --- | --- |
| HDR10, HDR10+, HLG passed to the display | Media3 + `Display.HdrCapabilities` | P2 |
| Dolby Vision profiles 5 and 8.1 in hardware; 8.1 falls back to HDR10 on non-DV screens | Media3 `MediaCodecSelector` per device | P2 |
| A Dolby Vision stream no decoder here plays plays its HEVC base layer as HDR10 instead of showing nothing: profile 7 where it isn't converted (row below: no decoder takes profile 8, the screen shows no Dolby Vision, libdovi doesn't load here, or it kept failing), profile 8 where no decoder takes it; never profile 5, which has no base layer. The stats say so: "Dolby Vision 7 → HDR10 base layer" | `VideoRenderer` + `DolbyVisionFallback` in `:core:playback` | P2 · built |
| Dolby Vision profile 7 (UHD Blu-ray remux) plays as Dolby Vision where a decoder takes profile 8 but not 7 (the POCO F4's): every frame's RPU converted to 8.1 while playing (dovi_tool's mode 2), the enhancement layer left out, the decoder told profile 8; on a screen that shows Dolby Vision. A frame whose RPU fails plays without it; 24 failures in a row, or a sample that can't be read, send the track to its base layer from the next key frame. The stats say "Dolby Vision 7 → 8.1 (converted)" and the converter, "libdovi 3.4.0" | Velvet's JNI bridge over libdovi (`third_party/libdovi`, ADR 0011); `Profile7TrackOutput` between Media3's extractors and the sample queue, `Profile7Conversion` decides per track | P2 · built (moved from P4) |
| Play picks a release by what this device plays: after "ready to play" and before the preferred quality, releases that won't play here (a codec or height the hardware lacks, Dolby Vision 5 with no decoder) go behind those that do. A release whose name leaves out its codec won't play only where no codec plays its height: an 8K upscale (4320p or 8K) on a device whose decoders stop at 4K, as the POCO's do; where a decoder says it takes 8K, 8K is the tallest height like any other, and a preference for 4K puts it next above 4K. Releases that play reduced (Dolby Vision 7 as its HDR10 base layer where it isn't converted, Dolby Vision 8.1 on a screen without it, HDR on an SDR screen) never outrank resolution: among releases of the same height only, they go behind those that play as made, and the add-ons' order decides everything else, so a 4K remux shown as HDR10 still comes before a 1080p SDR release listed after it. It only orders: with nothing that plays, Play still picks the first, and the player's errors and Choose another are unchanged. A release's Dolby Vision profile is inferred from its name (DV on a disc remux is 7; on a web release 5, or 8 when HDR10 is named; an explicit P7, P8, P5, FEL or MEL wins), a guess the screens never present as fact. Atmos and DTS:X decoded to their bed do not count as reduced: it is what every phone does and the bed is the best sound the release has. HDR10+ shown as HDR10 counts as made. Profile 7 counts as Dolby Vision where it is converted (a decoder takes profile 8 and libdovi loads, rows above), as `dolbyVisionPlayback` decides with the player's own route | `ReleaseFit` and `ReleaseTraits` in `:core:addons`, `PlaybackCapabilities` in `:core:model`, `DevicePlaybackCapabilities` in `:core:playback` | P2 · built |
| Play fits the connection (S1): while a title plays the player measures the download speed the connection sustains (the bytes over the time the network is busy for the title, the player's loads and the storage buffer's read-ahead alike, in 10-second windows, each video's first 3 s left out; a full buffer, and loading from the storage buffer, are not counted; only a file measures it: an HLS or DASH stream, and anything live, downloads at its own pace and is never counted) and Velvet keeps a moving average per kind of network (Wi-Fi, mobile data, wired; a new sample moves it a fifth of the way; no network name, so no permission), on the device. A release's bitrate is the Search API's, else its size (`videoSize`, else "55.46 GB" in its text) over the runtime (the meta's: a movie's, a series' typical episode's); unknown when either is missing. It fits when it needs at most 75 % of the usual speed, and an unknown bitrate fits. Speed never lowers quality beyond what this device can show and the connection forces: with the speed unknown, or every release fitting, the order is exactly as above; within each run of releases equally ready and playable, when the first fits it keeps its place and only those that don't fit move last. When the first doesn't fit, the fitting releases come first, ordered to keep what this screen shows of it: the preferred quality with heights above the screen's counting as the screen's (a fitting 1080p loses nothing a 4K release would show a 1080 × 2400 phone; a 4K TV keeps 4K), then its dynamic range as the device shows it (Dolby Vision, HDR10+, HDR10, SDR), then its height, each kept when at least the first's, then the first's edition where names say (Extended, Director's Cut, IMAX, Unrated), the viewer's audio language, then one no taller than the screen before one taller (a 1080p phone takes a fitting 1080p over a 2160p that shows it the same picture for more battery and heat; a 4K TV is unchanged), and the highest bitrate (a better encode of the same height beats a starved one). When nothing fits, nearness first: those at or under the full speed (little headroom, but they play), kept as the fitting ones are; then those over it in steps of 15 % of the speed, the nearest step first and, within a step, the first's dynamic range kept, then the smaller overshoot (S2's buffer absorbs a little). So a Dolby Vision release at twice the speed never beats an HDR10 one 10 % over, and within about 15 % the Dolby Vision one still wins; never simply the smallest. Sources says it under the status line of a release that needs more than the connection's full speed: "May stall: needs about 60 Mb/s, this connection gives about 25"; one between 75 % and 100 % of it is only ranked after those with headroom, with no line | `SustainedSpeedMeter` and `PlayerController.sustainedSpeed` in `:core:playback`; `ConnectionSpeedRepository` and `ViewingLoader` in `:core:data`; `bitrateOf`, `fitsConnection` and `FitOrder` (`ConnectionOrder.kt`) in `:core:addons`; `PlaybackCapabilities.screenHeight` | P3 · built |
| Frame-rate matching: switch the display to the content's rate (23.976/24/25/29.97/30/50/59.94/60) and back on exit; optional resolution matching | `Surface.setFrameRate` (Android 11+), preferred display mode on Fire OS 7 | P2 |
| Tunneled playback where it improves A/V sync on the TV, with a setting to turn it off | Media3 tunneling | P3 |
| Zoom and aspect modes: fit, fill, crop to 2.39:1, 16:9 stretch, original; remembered per title | `PlayerSurface` + content scale | P3 |
| HDR-to-SDR tone mapping on screens without HDR (phone) | Platform/codec tone mapping; Media3 effects if needed | P3 |

## Sound

| Feature | How | Phase |
| --- | --- | --- |
| Bitstream passthrough to the receiver: AC-3, E-AC-3 and E-AC-3 JOC (Atmos), TrueHD (incl. Atmos), DTS, DTS-HD, DTS:X | Media3 `AudioCapabilities`; per-format support from the device | P2 |
| Passthrough setting: auto (default) or off (decode to PCM) | `PlayerController` option | P3 |
| Decode formats the device can't pass through or decode to multichannel PCM: AC-3, E-AC-3 (Atmos as its bed), TrueHD, DTS and DTS-HD on phones, which have no Dolby or DTS decoders, and on a TV without them | Media3's FFmpeg audio decoder built from source (`third_party/ffmpeg`, LGPL), tried after the device's decoders and passthrough | P2 (moved from P4: ADR 0011, amended 2026-11-23) |
| Never silent without saying so: when no audio track can play here, the player says "No sound: this release's audio (DTS:X) can't play here." with "Choose another" (the title's sources), and the stats show it | `PlayerState.unplayableAudio` + player notice | P2 |
| Audio track choice with clear labels: language, codec, channels, Atmos badge, commentary detected and listed last | Media3 tracks + label rules | P2 |
| Audio delay (A/V sync) adjustment in 10 ms steps, remembered per device | Audio sink offset | P3 |
| Night mode: compressed dynamics for quiet listening (PCM paths) | `DynamicsProcessing` | P4 |
| Stereo downmix for phone speakers and headphones | Media3 / platform | P2 |

## Subtitles

| Feature | How | Phase |
| --- | --- | --- |
| Embedded text and image subtitles: SRT/SubRip, WebVTT, TTML, SSA/ASS (basic), PGS, VobSub, DVB, CEA-608/708 | Media3 text renderers | P2 |
| External subtitles from add-ons (OpenSubtitles and others), merged by language | `SubtitleRepository` + side-loaded tracks | P2 |
| Fully styled ASS/SSA (karaoke, typesetting, fonts in MKV attachments) | Own native module over libass | P4 |
| Subtitle style: size (Small, Medium, Large, Huge: 1, 1.2, 1.45 and 1.75 times the base; Large by default), colour (white, warm white, yellow, cyan, green), edge (shadow by default, outline, a box of 40, 60 or 80 % black, none), height on screen (low, standard, raised), keeping clear of the controls; Figtree semibold. ASS/SSA keep their own colours, box and place, and take only the size | Settings › Subtitle style (a live preview drawn by the player's own renderer); one renderer, `Subtitles` in `:core:ui` | P3 · built |
| Subtitle delay adjustment, remembered per title | Track offset | P3 |
| Defaults: preferred languages, forced subtitles shown automatically, remembered choice per title | Track selection rules | P3 |
| Dual subtitles (two languages at once) | Second text track view | P4 |

## Transport and navigation

| Feature | How | Phase |
| --- | --- | --- |
| Play/pause, seek ±10 s (configurable), long-press to scan faster, scrub bar with time | Velvet controls (TV: D-pad; phone: touch) | P2 |
| Resume from the saved position, with "Start over" | `ProgressRepository` | P2 |
| Progress saved every 10 s and on pause/stop; marked watched at 90 % | `ProgressRepository` | P2 |
| Playback speed 0.5×–2× | Media3 `PlaybackParameters` | P3 |
| Auto-next with the same release (`bingeGroup`), up-next card at the credits, "Still watching?" after a few episodes | `StreamRepository` + player | P3 |
| Preload the next episode's stream before the credits | Media3 preload | P3 |
| Skip intro and skip recap, where the timings are known: the skip pill while the playhead is in such a part (and the controls are away), to the part's end; never skipped by itself | From the file's chapters named in English, whole words, any case: intro, opening, opening credits, OP; recap, previously (credits chapters feed up-next). For a kind the chapters do not name, from TheIntroDB by the episode's IMDb id, season and number (series episodes only, asked beside playback, 3 s, cached on the device; ADR 0018): the file wins wherever both exist, and a part that is empty, inverted or beyond the video is dropped. Settings › Playback › "Find intro timings online" turns the lookup off | P3 · built (chapters, #36; online timings, #34) |
| Chapters list and chapter skip | Container chapters (Media3 where exposed; mpv engine otherwise) | P4 |
| Seek preview thumbnails on the scrub bar | Generated on device at low resolution while playing | P4 |
| Frame step while paused | Seek by one frame | P4 |
| Sleep timer (end of episode, 15/30/60 min) | Player + timer | P3 |

## Streaming and resilience

| Feature | How | Phase |
| --- | --- | --- |
| Request headers from the add-on (`proxyHeaders`) sent with every request | Media3 `DataSource` headers | P2 |
| Buffering tuned for 4K remuxes (large forward buffer within Fire TV memory limits) and a clear buffering indicator with percentage | `LoadControl` | P2 |
| Storage buffer: a file's media (never HLS, DASH or ClearKey) is read through a cache on the device's storage, the least recently used out first; Settings › Playback › "Buffer on storage" sets 1, 2 (default) or 4 GB and says what it holds, with Clear, which waits while a film plays. A read-ahead downloads up to 20 minutes of the media ahead of where the player reads (the file's size over its length, else the tracks' measured bitrate; 400 MB when neither is known), within three quarters of the budget, 32 MiB at a time after the piece the player reads; it works while the player is ready, playing or paused, waits while it buffers (so the start is as fast as without it), follows seeks keeping what it fetched, makes room by dropping what was watched longest ago, and stops when the title closes. A release is stored under its identity (add-on, file name and size, info hash when known), so an expired link's recovery reads what was downloaded; a bare link under the link without its query. A cache that fails is passed by on the player's retry. The stats: "48 s in memory (112 MB) · 9 min on storage (1.2 GB)" and the storage buffer's size | `MediaStorage`, `StorageReads`, `ReadAhead` in `:core:playback` (Media3's `SimpleCache`, `CacheDataSource`, `CacheWriter`) | P3 · built (S2) |
| Retry and reconnect on network drops without losing position | Media3 error handling + retry policy | P2 |
| Expired debrid link: re-resolve the stream and continue at the same position | When playback fails with a refused link (`PlaybackError.SourceUnavailable`: 401, 403, 404, 410...) and only then: once, the same release is prepared again at the same second (a `/resolve/` link redirects to a fresh debrid link on each open); if that is refused too, `ReleaseFinder.again` asks the add-ons for the video again and plays the same release (same add-on first; same `bingeGroup` and file name, or same release name and size) from its fresh link at the same second; with no match, or a second refusal, the usual failure screen. The audio and subtitle choices and the speed are kept, the screen shows its buffering indicator throughout, and nothing is saved at a recovering error. Never more than one retry and one re-fetch per failure; playing five seconds clears the count. `LinkRecoveryModel` in the player feature | P3 · built |
| Step down before a stall (S4): while a film plays, when the connection can't keep up with its release, move to a lighter release of the same video at the same second before the viewer sees a stall | Detection (`StallWatch`, pure, fed by the engine's diagnostics about once a second and `PlayerController.sustainedSpeed`): the download rate over the last 20 seconds (the speed sustained while the network is busy for the film, measured on files only, so a full buffer's idle time never reads as slow) below the release's bitrate (S1's; else the tracks' declared or measured bitrates) while the buffer ahead (the player's, then what the storage buffer holds, S2) is under 20 s, or two stalls within 3 minutes. Never in the first 15 s after a start (the engine's first frame of new media) or a seek (the playhead jumping, or a refill that counted no stall), while paused, more than once per 2 minutes, for HLS, DASH or live, or with the bitrate unknown. Choosing (`lighterRelease` in `:core:addons`, through `ReleaseFinder.lighterThan`, which asks the add-ons again): lighter by at least one of S1's 15 % steps (a known bitrate at most 85 % of the one playing: on the POCO a stereo release 9 % lighter than the 5.1 one cost a re-buffer and stalled the same), never a step up (a stated height at most the playing one's), in the language heard (the selected track's; a release that names none counts), ready or not known to need a download, playable here; S1's `FitOrder` at the speed measured now keeps most of the release playing: the fitting ones first, then nearness. Nothing lighter: nothing happens. Acting, by Settings › Playback › "When the connection can't keep up": Switch automatically (default) prepares it at the same second through #54's path (`SameSecond`, the viewer's tracks kept) and says "Switched to 1080p to keep playing" in Skip's pill on the phone (in the middle, while the controls are away) and on its glass on TV, for 4 s in view; Ask shows "Switch to 1080p to keep playing" in the same pill (TV: a button over the controls, Up from them reaches it), for 20 s in view; Never watches nothing. Below 720p it always asks. Each step is logged without a link, and the stats' Network says "Stepped down: 2160p → 1080p (connection)", or, when the height stays, the bitrates: "Stepped down: 1080p, 3.5 → 2.6 Mb/s (connection)". The Settings row says the choice in a word: Switch, Ask or Never | P3 · built |
| Clear error states with what to do next (try another release, open the picker) | Player UI + `DomainError` | P2 |

## System integration

| Feature | How | Phase |
| --- | --- | --- |
| MediaSession: Fire TV remote and media keys, Bluetooth controls, "Now playing" on Android TV | Media3 session | P2 |
| Audio focus and becoming-noisy handling (pause when headphones unplug) | Media3 | P2 |
| Keep the screen on while playing | Window flag | P2 |
| Phone: landscape, full screen (system bars hidden), tap to show controls, lock controls | Activity setup + Velvet controls | P2 (phone first) |
| Phone: Picture-in-Picture: the top row's button, and going home while the film plays; in the window the film at its shape with its subtitles, play/pause and ±10 s; back to full screen brings the controls; closing it stops, saves and leaves the player | Platform PiP on the one activity (`setAutoEnterEnabled` from Android 12, `onUserLeaveHint` before) | P3 · built |
| Phone gestures: double-tap seek, swipe for brightness and volume | Velvet controls | P2 (phone first) |
| Phone gesture: pinch to zoom | Velvet controls | P3 |
| Cast to a Chromecast | Media3 Cast | P4 (optional) |

## Information

| Feature | How | Phase |
| --- | --- | --- |
| Stats overlay ("stats for nerds"), in sections, each row only when known. **Video:** codec in words with profile, level and the codec string ("HEVC Main 10 · Level 5.1 · hvc1.2.4.L153.B0"); size, pixel shape when not square, and the size it is drawn at with the fit ("3840 × 2160 · shown 1920 × 1080 (Fit)"); frame rate and display mode; bit depth; colour ("BT.2020 · PQ · Limited"); HDR10 metadata (mastering light, MaxCLL, MaxFALL); what the screen shows of the picture ("Dolby Vision 7 → 8.1 (converted)"); Dolby Vision profile and level; the profile 7 converter with frames converted and RPUs failed; bitrate as declared by the container or measured from the samples (recent 10 s, average, peak second), saying which; decoder with hardware or software and its start time; frames shown, dropped (most in a row) and skipped. **Audio:** the track (language, title, "1 of 6"), codec in words with Atmos named, channels and layout, sample rate, PCM bit depth, bitrate (kb/s, declared or measured); its way out ("E-AC-3 5.1 → FFmpeg → stereo", "TrueHD 7.1 → sent to the receiver as TrueHD"); decoder (FFmpeg or platform); how the output was opened (encoding, rate, channels, passthrough, offload, tunneled); the output device (speaker, wired, Bluetooth, USB, HDMI, Android 13+); underruns. **Subtitles:** the track (label, embedded or add-on, "3 of 24") or Off; the subtitle and audio delays when set. **Source:** file name (two lines at most), add-on, the link's host only (never its path or query), container, size, length, track counts. **Network:** download speed now and average, the speed the network in use usually sustains ("Usual speed: 25 Mb/s (Wi-Fi)", once measured), bytes downloaded by the player and its read-ahead, buffer ahead (seconds and memory, and the minutes and bytes the storage buffer holds after it), stalls after the first frame (count and time), time to the first frame. **Display & device:** screen mode and HDR formats, frame-rate matching, playback speed, the storage buffer's size out of its budget, device, Android and Media3 versions. Phone: the frost card scrolls inside itself (a drag never changes a level or seeks); TV: Up from the buttons focuses it, Up and Down scroll it | `PlayerController` diagnostics | P2 (needed to verify the gate) |
| Media info panel: file name, size, release, source, add-on | Stream metadata | P3 |

## Testing the player

- Unit tests for track labelling, selection rules, capability detection, frame-rate choice and
  progress rules on the JVM (fakes for the engine).
- On the Fire TV (the gate): a Dolby Vision profile 8.1 or 5 file, an E-AC-3 JOC Atmos and a TrueHD
  Atmos file, a 23.976 fps file (display switches and back), SRT, PGS and ASS subtitles; the stats
  overlay shows what actually happened. On the POCO: HDR on the phone screen, PiP from phase 3, and AC-3 or E-AC-3
  sound through FFmpeg (an AudioTrack for Velvet in `adb shell dumpsys audio`) while AAC stays on the platform decoder.
