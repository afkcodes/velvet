# Architecture decision records

One file per decision: context, decision, consequences. Status is Accepted, Superseded by NNNN, or
Proposed. To change a decision, write a new ADR that supersedes the old one; never edit history.

| ADR | Decision | Status |
| --- | --- | --- |
| [0001](0001-native-android-one-apk.md) | Native Kotlin + Jetpack Compose, one APK for TV and phone | Accepted |
| [0002](0002-aiostreams-home-backend.md) | AIOStreams on the home server is the only backend; ProtonVPN for blocked lookups | Accepted |
| [0003](0003-stremio-addon-client.md) | The app speaks the Stremio add-on protocol itself | Accepted |
| [0004](0004-reuse-aiostreams-playback.md) | Reuse AIOStreams' native playback modules (private AGPL fork) | Superseded by 0011 |
| [0005](0005-modules-and-build-logic.md) | Module structure and convention plugins | Accepted |
| [0006](0006-di-navigation-persistence.md) | Hilt, Navigation 3, Room, DataStore and Tink | Accepted |
| [0007](0007-testing-stack.md) | Testing stack: JUnit4, Turbine, Robolectric, Roborazzi, Macrobenchmark | Accepted |
| [0008](0008-velvet-design-system.md) | Velvet design system rules | Accepted; its look superseded by 0015 |
| [0009](0009-agent-first-workflow.md) | Agent-first workflow: AGENTS.md, shared skills, guard hooks | Accepted |
| [0010](0010-quality-gates.md) | Quality gates in the build: thresholds, warnings as errors, module graph, stability | Accepted |
| [0011](0011-own-playback-engine.md) | Velvet's own playback engine on Media3; latest stable toolchain; FFmpeg audio decoding now (amended 2026-11-23); Dolby Vision profile 7 to 8.1 with libdovi now (amended 2026-11-25) | Accepted |
| [0012](0012-frost-stage-flight-from-uta.md) | Frost material, Room ground, page stage and flight transitions ported from Uta | Superseded by 0013 |
| [0013](0013-marquee-visual-direction.md) | Marquee visual direction: graphite, Figtree, full-bleed art, no glass or blur | Superseded by 0015 |
| [0014](0014-design-removed.md) | Design spec, mockups and design pages removed; design being redone | Accepted |
| [0015](0015-uta-sibling-design.md) | Velvet as Uta's video sibling: Uta's tokens, Remix icons line at rest and fill when active, frost on chrome and buttons, the Home room | Superseded by 0020 |
| [0016](0016-motion-and-page-stage-from-uta.md) | Uta's motion on the phone: its springs and curves, one pressable, the tab bar, the page stage with a stack per tab and the back gesture, content arriving | Accepted |
| [0017](0017-backup-and-release-signing.md) | An encrypted backup (PBKDF2 and AES-256-GCM, a versioned JSON payload, restored as one transaction) and release builds signed with the owner's own key from outside the repository | Accepted |
| [0018](0018-intro-timings.md) | Intro and recap timings for files without chapters from TheIntroDB, by IMDb id: no key, cached on the device, never blocking, the file's chapters win, the viewer decides | Accepted |
| [0019](0019-cast-from-tmdb.md) | Cast and person pages from TMDB with the owner's own token: kept as add-on links are, in a header and never a URL, answers kept seven days, no token no cast | Accepted |
| [0020](0020-hanji-design.md) | Velvet in Hanji, the owner's design system: three papers and twelve accents, Figtree and DM Mono, Hanji icons, TV focus in the exact accent with a glow from the title's picture (no ring since its 2026-12-07 amendment), no frost, built for the Sony's speed | Accepted |
