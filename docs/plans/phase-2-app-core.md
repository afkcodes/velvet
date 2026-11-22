# Phase 2 plan: app core

Goal: the app runs on the Fire TV and the phone, browses catalogs from the owner's add-ons, and
plays a 4K Dolby Vision release with Atmos through Velvet's own Media3 engine.

**Test order (owner, 2026-11-22):** the phone first. The app is used daily on the POCO F4 (Android 17) for
two weeks before any Fire TV testing.

**Phone gate:** on the POCO, browse the owner's catalogs, open a title, choose a stream and play it: HDR where
the phone supports it, correct audio and subtitle tracks, resume, smooth playback, the phone player
essentials of `docs/specs/player.md`.

**Fire TV gate** (after the two weeks): a 4K Dolby Vision (profile 5 or 8.1) file with DD+ Atmos or TrueHD
Atmos plays on the Fire TV Stick 4K Max, the TV shows Dolby Vision and the receiver shows Atmos.

Each milestone ends green on `./gradlew check`, is committed on its own, and is reported with what
was and wasn't verified.

| # | Milestone | Modules | Done when |
| --- | --- | --- | --- |
| M1 | Build foundation | `build-logic`, `:app`, `:core:common` | Wrapper and version catalog; convention plugins; every quality gate from ADR 0010 runs in `check` (ktfmt, detekt + Compose rules, Lint and Kotlin warnings as errors, explicit API, module-graph and file-size checks, StrictMode in debug); the app installs and opens on the POCO phone (wireless adb) and the Fire TV |
| M2 | Add-on client | `:core:model`, `:core:network`, `:core:addons` | Manifest parsing and routing, catalog/meta/stream/subtitles calls, AIOStreams Search API, URL redaction; recorded fixtures and MockWebServer tests for every case in the `stremio-addon-protocol` skill |
| M3 | Data | `:core:database`, `:core:datastore`, `:core:data`, `:core:testing` | Hilt; Room cache for manifests, catalogs, library and progress; DataStore preferences; Tink-encrypted secrets; repositories with fakes and tests |
| M4 | Design system | `:core:designsystem` | Tokens, Mona Sans, Phosphor outline/fill icons, Projector focus style behind `FocusStyle`, pills, cards, fog glass with the Fire OS fallback; Roborazzi screenshots for TV and phone |
| M4b | Loupe and Depth | `:core:designsystem` | The prototype's other two focus styles behind `FocusStyle`, switchable in `VelvetTheme`; `TvCardRow` (focus restore, pinned scroll or Loupe glide, unclipped reach) for every screen; motion tests: no overshoot, Loupe settles in about 400 ms |
| M5 | Screens | `:core:navigation`, `:core:ui`, `:feature:setup`, `:feature:home`, `:feature:detail`, `:feature:search`, `:feature:library` | Navigation 3 on TV and phone; add the AIOStreams link; home rows, detail with seasons, search, library; D-pad journeys tested; stability gate on screen composables |
| M6 | Player | M6a `:core:playback` (engine, started early: it needs only the model); M6b `:feature:streams`, `:feature:player` after M5 | Every **P2** feature in `docs/specs/player.md` (Media3 engine, capabilities, passthrough, frame-rate matching, track choice, subtitles, resume and progress, MediaSession, stats overlay); a basic stream list; **the gate above on the Fire TV** |
| M7 | Baseline | `:benchmark` | Macrobenchmarks for cold start, row scroll and focus moves; baseline profile; numbers recorded against the budgets |

Progress: M1 done (`f635d71`). M2 done (`0354eac`), reviewed: two log-redaction fixes (proxy header values,
Tailscale hosts) made before merge. M4 done, reviewed: no code changes required; decisions logged in
DESIGN.md v0.12 and below. M3 done (PR #2, `1465395`), reviewed: logged store resets,
redacted stored secrets, and the build race fixed at its causes (spotless and KSP ordering). M6a done
(PR #3, `8a562ff`), reviewed: near-rate frame-rate fallback and honest unsupported-format errors added;
`PlayerSurface` and the subtitle cue stream move to M6b. M4b done (PR #4, `54f4cde`), reviewed: no card crosses the
48 dp edge; decisions in DESIGN.md v0.13. M5 runs as M5a (shell, setup, home) then M5b (detail, search,
library, settings with the focus-style choice).
M5a (shell, setup, first Home) done; its v0.14-v0.17 phone Home redesign and a port of Uta's frost were
rejected by the owner on the device and not merged. The owner chose **Marquee** (DESIGN.md v0.19, ADR 0013;
mockups in `design/marquee/`); the remaining UI is rebuilt to it as MQ1 (foundation and Home), then in
parallel MQ2 (Detail and the Home to Detail to Streams to Player flow), MQ3 (Streams and Player restyled,
best release for this screen) and MQ4 (Search, Library with a watchlist, Settings). M6b done (PR #6,
`f6605cd`), reviewed and walked on the POCO: Sintel played from the samples add-on, seek, Back, Continue
watching kept "15 min left"; HDR, Dolby Vision, frame-rate switching and MediaSession still need the TV.
MQ1 done (PR #7, `ab382cf`): tertiary text raised to 48 % for AA, a status-bar shade for scrolled phone pages.
The player's every state is designed (`design/marquee/p-*`).
MQ4 done (PR #8, `8ad7ec5`). On 2026-11-22 the owner had `design/` (DESIGN.md, the Marquee mockups, the old
prototype, the brand sources) and every design artifact deleted (ADR 0014); the design is being redone, and the
references above to `design/` are history.

Decided in the M2 review, for later milestones:

- M3 repositories: meta from the first eligible add-on that answers; subtitles from all eligible add-ons, merged
  by language; cache freshness from `cacheMaxAge`/`staleRevalidate`/`staleError`; `countryWhitelist` applied
  with the device country.
- M5 screens (from the M4 review): images passed to `TvCard` and `FogGlass` must be drawable in software (the
  halo and the Fire OS fog fallback draw them into a small software bitmap), so Coil requests for them use
  `allowHardware(false)` or a separate small software thumbnail; rows leave `FocusStyle.reach` of unclipped
  padding around cards (LazyRow clips the cross axis); the design system's test helpers move to `:core:testing`.
- Phase 3 (stream picker): the text-parsing fallback when the AIOStreams Search API fails; how AIOStreams
  torrent results are shown.

Order after M5a (phone first): three agents in parallel — Detail with the stream list (`:feature:detail`,
`:feature:streams`), the player screen (M6b, phone first), and Search, Library and Settings. Benchmarks (M7)
and the Fire TV gate follow the two weeks of phone use.

Open points carried into the phase:

- App name and application ID: `codes.afk.velvet` until the name is final.
- The full stream picker (tiers, sources, device fit) is phase 3; M6 ships the simplest list that
  can play the gate file.
- detekt 2 is in alpha; it is the version built for Kotlin 2.4 (ADR 0010 update). Move to the
  stable 2.0 release when it ships.
