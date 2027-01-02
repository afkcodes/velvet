# Architecture

Velvet is one Android app (one APK) with a TV layout and a phone layout, written in Kotlin with
Jetpack Compose. It has no server of its own: it talks to AIOStreams on the owner's home server and
to any other Stremio add-on by HTTP. Playback is Velvet's own engine on Media3, with native
libraries where Media3 stops (ADR 0011).

Read this before adding a module, a class that crosses layers, or a dependency. Decisions and their
reasons are in `docs/adr/`. The look is Hanji, the owner's design system (ADR 0020; the move from ADR 0015's look is under way).

## System context

```
Fire TV / phone (Velvet)
  ├─ HTTPS over Tailscale ─► AIOStreams (home server) ─► Usenet, indexers, TorBox, torrent add-ons
  │                                                    └─ blocked lookups via ProtonVPN (gluetun)
  ├─ HTTPS ─► other Stremio add-ons (Cinemeta, OpenSubtitles, …)
  ├─ HTTPS ─► TorBox / Easynews (video plays direct)
  └─ HTTPS ─► TMDB, for the cast, only with the viewer's own token (ADR 0019)
```

Infrastructure lives in `infra/` (compose, env examples, `netcheck.py`). The app never assumes a
specific add-on except AIOStreams' Search API, which is optional.

## Layers

Google's recommended architecture, strictly one direction:

```
UI (Compose)  →  ViewModel  →  Repository  →  Data source (network, Room, DataStore, player engine)
     ▲               │
     └── UiState ◄───┘   (one immutable StateFlow per screen; events go in as function calls)
```

- **UI layer**: stateless composables that render a `UiState` and call `onX` lambdas. No repository,
  network, database or player calls from composables. TV and phone layouts are separate composables
  over the same ViewModel and `UiState`.
- **ViewModel**: owns screen state, combines repository flows, exposes `StateFlow<UiState>`
  (`stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)`), and one-off effects
  as part of state (consumed and cleared), not as channels the UI can miss.
- **Domain logic**: lives in repositories or small pure functions in `core` modules. A use-case
  class is added only when the same logic is needed by two ViewModels.
- **Data layer**: repositories are the single source of truth. Remote data is cached in Room and
  exposed as `Flow`; screens render cached data first, then refresh.

## Modules

| Module | Kind | Owns | May depend on |
| --- | --- | --- | --- |
| `:app` | Android app | `Application` (the graph, StrictMode, Coil's image loader and the system tracer, `SystemTracer`, nothing else), `MainActivity`, Hilt root, the `Logger` and image-loader bindings (its requests traced, `ImageTracing`), form-factor switch, the `TvApp` and `PhoneApp` Nav3 hosts and the one place that says which destinations exist (`TvDestinations`, `PhoneDestinations`), baseline profile consumer | everything below |
| `:feature:home` `:feature:detail` `:feature:player` `:feature:search` `:feature:library` `:feature:settings` `:feature:setup` | Android library | One screen family each: ViewModel, `ui/tv/`, `ui/phone/`, previews, screenshot tests | `:core:*` (never another feature); ViewModels are `internal`, a feature's public API is its route composables and the callbacks they take |
| `:core:navigation` | Android library | `@Serializable` Nav3 keys for every destination (strings only: a stream link never rides in a key; `Backup` is the Backup page, on the phone and TV) and `NavKeysConfiguration`, the explicit list of keys the back stack is saved with (no reflection, so R8 can't break it); the phone's page stage (ADR 0016: `PageStage`, `StageState`, `TabStacks` with a stack per tab, `rememberStageEntries`, the back gesture, `stageChrome` for the tab roots' chrome), which drives the cover flights (`CoverFlights`: a page pushed takes the card's picture into its hero, a pop flies it home, a tab change or a finger on the back gesture lands it) and provides each page its `FlightPage` and its lifecycle (`rememberPageLifecycle`: held at created while the page is out of view, so what it collects stops and it asks the window for no frame) | `:core:model`, `:core:designsystem` |
| `:core:designsystem` | Android library | Hanji's foundation (ADR 0020), what screens move to: its colour maths (`ColorMath`, ported from hanji-web's `packages/tokens`) and palette (`Paper`: Ink and Charcoal, both dark, ADR 0020 as amended 2026-12-08; `Accent`, each its one dark-paper stop), `VelvetColorScheme` (Hanji's roles and Velvet's over a picture, made once per paper and accent and provided by `VelvetTheme(formFactor, paper, accent)`), `VelvetType` (the mocks' phone and TV roles in Figtree and DM Mono), `VelvetRadius` and Hanji's `VelvetShapes` and `VelvetSpacing` steps, its components (`hanji/`: `PillButton`, `CircleButton`, `TvPillButton`, `TvCircleButton`, `QualityTag`, `StatusPill`, `SegmentedChoice` and `TvSegmentedChoice` (the one choice of a few, measured apart for the phone and the TV by `SegmentsSize`; on the phone laid out 48 dp for a finger and, given a `PickerSheet`, the `PickerPill` where its segments do not fit), `PickerPill`, `ProgressBar`, `PageDots`, `SectionHeader`, `PaperChoiceCard`, `TvPaperChoiceCard`, `AccentPicker`, `TvAccentPicker`, `SeekBar`, and `TvFocusRow` (a row of a TV list or panel, `TvRowFocus.Fill` for words: the exact accent's fill, its words and `RowGlyph`s turning to `onAccentFocus` through `TvRowInks`; `TvRowFocus.Raise` for rich content: the lighter surface, its main words in the accent) and `TvFocusCircle` (a round picture that grows, a cast member); over a picture or the film, `overFill` (the scrim at 60 % and its hairline that a control carries), `PictureText` (free words with the soft shadow under their letters), `TimePill` (a time drawn in its own dark pill, never composed) and `inkLift` (the ink button standing out of the film)) and the one TV focus (ADR 0020, amended 2026-12-07: no ring; `focus/`: `tvFocus`, a `Modifier.Node` that grows a control and fills it with the exact accent (or lifts rich content onto the lighter surface) under a glow of its title's colour, `TvFocusProgress.ink` for words that turn with it, `TitleTint` (`rememberTitleTint`, `ProvideTitleTint`) taken off the main thread by Velvet's own `VividColor` and kept by link; `TvCard`'s `CardFocus`: 1.08, the Projector light and its name's ink, `TvCardScope.nameInk`, `CardLightReach`; `TvCard`'s art drawn with no clip, `cardArt`); words laid out and drawn into a picture off the main thread (`PreparedText`, `TextPreparer`: TV Home's hero); Uta's tokens until no screen uses them (ADR 0015: Ink, Bone and the chrome's colours, Figtree laid out as CSS lays lines, DM Mono, shapes, motion), Hanji's icons (ADR 0020: `VelvetGlyph` drawn by `VelvetIcon`, the outline at rest and the solid when active, the path data generated from a pinned hanji-web commit by `tools/generate-hanji-icons.py`; the Velvet mark and the TMDB logo), the frost (`frost/`: `Backdrop` and `backdropSource`, the one blur mechanism, which can also record what it does not draw (`shown = false`: the player's copy of its video, ADR 0015) and be blurred once for all the glass over it (`shared = true`: the player's film, where each piece of glass then draws its part of one blur); `frostGlass` on chrome and buttons; `StatusBarStrip`; `rememberGlassLive` and the solid stand-in below Android 12; the Home `Room`, its bake and grain), `FlowingBlurArt` (a hero's art sharp at the top and softer and darker down, five blur bands baked once into a picture; ADR 0015) and `HeroArtAlignment` (where a hero, and every tile cut from a backdrop, anchors its art), the cover flights (`flight/`, Uta's, ADR 0016: `CoverFlights` and the `FlightDeck` that flies a card's own drawing into a title page's hero and back, cross-fading it into the hero's look on the way so it lands as exactly the hero, and home as exactly the card, `rememberCoverOrigin` for a card's picture (`rememberLateCoverOrigin` for one that learns its page only after the tap, a person's film), `rememberCoverTarget`, `FlightBed` and `FlightBedLayer` for the hero (the bed on the page behind its list, never inside anything that scrolls, which would cut the flyer at its edges), `LocalFlightPage` from the stage; pure geometry in `FlightMath`), the one sheet (`SheetHost`, `SheetState` and its `showOver` for a choice made from a sheet that is up, `LocalSheet`, `SheetContent` with a head and either action rows or a body of its own, `SheetHead`, `SheetTitle` and `SheetChoices` for a setting's choices; as tall as what is on it, up to three quarters of the window, standing on the keyboard while one is up; Hanji's Sheet, ADR 0020: the paper's `surface2` with a hairline, 8 dp in from the window's sides and foot, Hanji's large corners, a grab, over black at 55 %, no glass) and the TV's side panel (`TvSidePanel`: 430 dp of `surface2` from the right over the same dim), Uta's `Spinner`, Uta's TV focus lift for the controls not yet moved (`tvFocusLift`: scale 1.07, soft shadow, white 10 % row fill), art shades (`artShade`, and `artShades`: several painted as one pass over only the part they darken; `bakeShadedArt`: art and its shades baked into one opaque bitmap), and the motion (`motion/`, ADR 0016: Uta's `Feels`, `Css`, `PressScale`, `Poses`, `Arrives`, `RowsArrive`, `PageParts`, `rememberReducedMotion`), the one phone pressable (`pressable`, `rowPress`), the phone pages' parts (`PageGlow` and `followPage`, `PageTopBar`, `EmptyState`, `Placeholder`, `GlassChip`, `GlassTag`, `ChoiceChip`, the grouped rows `GroupCard`, `GroupRow` (with a control under its label, `below`: the mock's `.srow.col`), `GroupValue`, `GroupSwitch`, `Swatch` (a colour's sample, on a row's value and a sheet's choice), `ActionPill`, `GlassPillButton`, `GlassBadge`, `ArtTile`, `posterShadow`, `LinkKeyboard`, `PassphraseField` with `PassphraseReveal` and `PassphraseMatched` (a passphrase on a sheet), `cssLineBox`), and the components for TV and phone: buttons (`PlayPill` and its busy state, and its `Wide` size and glyph for a sheet's one action, `GlassCircleButton`, `GlassCapsuleButton`), pills, the switch, the phone's `TabBar`, quality badges, fact chips, stills and posters, section header, page title, page dots, text fields, `PhonePressable`, `TvListRow`, `SoftArt` (art blurred into light, laid out small: the player's start), the subtitle inks (`VelvetColors.subtitle…`) and their type (`VelvetTypography.player.cue`, what is left of the player's Uta type), and `VelvetGlyph.toBitmap` (a glyph for what the platform draws itself: the picture-in-picture window's buttons) | nothing app-specific |
| `:core:ui` | Android library | Components that know domain models: the words of quality badges (`qualityBadges` for a title, `releaseBadges` for one release, `Resolution.label`, `releaseLine` and `ReleaseSource.label` for the line of what Play picks) and file sizes (`fileSizeOf`), one way for Home and the title page; the phone's tiles (`PhoneArtTile` in rows, `PhoneGridArtTile` in grids, `PhoneTopArtTile` for Search's top result: a title's backdrop cut as its title page's hero cuts it, `HeroArtAlignment`, with its logo at the foot, baked with its shadow and dark silhouette by the image loader, `CardLogo`; ADR 0015's tiles), the TV's tiles (`TvPosterCard`: a title's backdrop cut as the phone's tiles are, its logo at the foot) and continue-watching stills, every TV card's picture cut where it is decoded (`rememberCardArtwork`, `CardCut`: cropped, its corners rounded, its foot's shade (`FootShade`) and hairline in it, in graphics memory, so `TvCard` draws it with no clip, in one draw), the logo (a light silhouette when dark), the facts line, the TV top bar (`TvTopBar`) and the phone's tab bar (`PhoneTabBar`: Hanji's bar on the paper with a hairline over it, and `tabBarClearance` for the pages under it), the hero logo (`HeroLogo`), the phone title page's hero look (`rememberHeroLook`: the art cut as Home's tiles cut it with its top shade and its foot fading into the stage baked into one opaque picture, `bakeShadedArt`, off the main thread and moved into graphics memory, the art read as a finger lands on a card, `rememberHeroLookPrewarm`, and kept for the latest titles), the room pictures (`rememberRoomPictures`: the art baked by an image-loader transformation, cached by the loader), a TV's backdrops (`backdropPixels`, the one decision of their size, by what the device can do: 720p on a 32-bit, low-memory or under-2.5 GB one; `rememberBakedBackdrop`: a TV stage's backdrop baked with its shades (`BackdropLook`, `bakeStage`) by an image-loader transformation off the main thread into graphics memory once focus rests on a title, the latest few kept), `TvRows` (a screen's stack of `TvCardRow`s: the focused row pinned where the mock's rows stand, the rows above it faded, the row under it laid out past the screen's foot so Down lands on the card it remembers, but not drawn, Up to the hero, saved with the screen); how artwork is decoded (`rememberArtwork`) and what is learned from it (`ArtworkAnalysis`: dark logos); `continueCardOf`, the one continue-watching card of Home and the Library; `CardMenuSheet`, a card's long-press menu as the shared sheet on every page with cards; a list of sources, one for the title page and the player (`sources/`: `sourcesContentOf` makes it of the ranked `Release`s, with what `SourceMarks` says of them, Play's pick or the one playing, the connection's speed, a clip seen in place of the video; `SourcesBody` is its sheet on the phone and `TvSourcesPanel` its side panel on TV; `serviceName` spells a service; no link is in it); the one subtitle renderer (`Subtitles`, with `SubtitleLine` and a styled file's `FileLook`: the player's text cues and the subtitle style page's preview alike, in the viewer's `SubtitleStyle`; `videoFrame`, the picture shown whole in its box). Quality tiers and the bitrate bar arrive with phase 3 | `:core:designsystem`, `:core:addons`, `:core:model` |
| `:core:data` | Android library | Repositories (add-ons, catalogs, meta, streams, subtitles, watchlist, progress, search, preferences): public interfaces with `internal` default implementations bound by Hilt; cache freshness rules. `ReleasePicker` (every Play button's one way to start: the first release `rankReleases` puts first, as soon as one has arrived, handed to `ChosenStreamHolder`, marked with when the start was asked for, `StartMarks`), `StartLookups` (what a start looks up besides its release, the add-ons' subtitles for its file and what the video is, asked ahead by every start and answered from memory: the subtitle repository keeps answers 10 minutes and shares requests under way), `playbackRequestOf` (the one `PlaybackRequest` mapping, for the player and the warm-up), `ChosenStreamHolder` (the release about to play, in memory only: a stream link never rides in a navigation key, and after process death the player finds nothing and sends the viewer to the title's page), `VideoInfoLoader` (a video's title, poster and episode from the cached meta, for the player and the app's play buttons), `mergeSubtitles`, `NewEpisodeChecker` (a series has a "new episode" only when a released episode follows the last one watched) and the language helpers that turn the viewer's choices into the codes the player prefers. `WatchlistRepository` is the hook Home's hero and Detail call to add or remove a title. `ProgressRepository.titleProgress` follows every video of one title the viewer played (the title page's episodes and Resume); `CatalogRepository.titlesInGenre` asks the first catalog of a type that takes a genre through its `genre` extra (the title page's "More Drama"; not cached). `MetaRepository.summary` is what a card or a hero reads of a title (`MetaSummary`: its detail without the people and the episodes, with the seasons counted and the one video asked about picked out), read without decoding the episodes: from memory for the whole app (`SummaryMemory`: the last 300 titles for 30 minutes, "nobody has it" for a minute; callers asking at once share one request, given up when none of them waits any more), else the cache while it is fresh or stale, else the add-ons; `MetaRepository.meta` reads the same cache whole for a title's page. `TitleArtRepository.withArt` gives titles the backdrop and logo their art cards show: their own (catalogs list them as `MetaPreview.background` and `logo`), else what is known of the title's detail, else the detail asked for (the first twelve titles of a list lacking art, four at a time, so a list emitted again asks nobody again); Search, See all, the title page's "More" and the Library use it, and the phone's Home asks it about the tiles on screen (`knownArt`, `artOf`). `StreamResults.ranked` is `rankReleases` over a stream request's results, for the `Viewing` that `ViewingLoader` reads (the preferred quality and audio languages, the title's own audio language standing alone when the viewer picked one by hand in it (`PlayerChoicesRepository`), and as `Viewing.titleLanguage` when it isn't Settings', the connection's usual speed, and the title's runtime from its cached meta: a movie's own, a series' typical episode's); `ReleasePicker`, `ReleaseFinder` and the title page's sources all read it there. `ConnectionSpeedRepository` keeps the speed the device usually sustains over each kind of network (`NetworkMonitor.transport`: Wi-Fi, mobile data or wired, never a network's name) as a moving average (a new sample moves it a fifth of the way) in `ConnectionSpeedStore`, learned from the player's samples (`PlayerController.sustainedSpeed`); unknown until first measured. `HostConnectionsRepository` keeps how many connections at once each host served fastest (parallel downloading) in `HostConnectionsStore`, the newest 100 hosts, failures logged, never thrown. `SearchRepository` turns what is typed into merged results (debounced, a new query cancels the old one) with a line per add-on: searched, "cannot search" (no search catalog) or "did not answer"; it searches titles only, because Cinemeta answers a director's name with plain titles and no person. `QualityRepository` gives Home's hero badges the best a video is offered in on this device (`summarizeQuality` over every add-on's streams, leaving out releases that won't play here, waited for at most 20 s, plus whether any add-on has a subtitle for it); answers are kept in memory (the last few dozen videos) and in `QualityStore` (plain JSON `quality.json`, keyed `type:videoId`, never a link; the last 200 videos, the one stored longest ago dropped), so a cold start has the badges at once: an answer under 24 hours old is returned with no request, an older one is returned and asked for again in the background; callers asking about the same video at once share one request. `IntroTimingsRepository` gives the player the intro and recap of a series episode for files without chapters (ADR 0018): TheIntroDB through `IntroTimingsSource` (`IntroTimingsClient` in `:core:network`: the IMDb id, season and episode over HTTPS, the User-Agent `Velvet`, no cookies, a 3 s call), kept in `IntroTimingsStore` (plain JSON `intro_timings.json`, keyed `imdbId:season:episode`, the newest 300; 7 days with timings, 1 day without, failures not kept), nothing for a movie or while Settings › Playback › "Find intro timings online" is off, and "none" on any failure. `BackupRepository` makes and restores a backup (ADR 0017, see "Backup" below): `DeviceBackup` reads and writes every part, `BackupFile` locks it (`BackupCipher`) and goes through the system's document picker (`BackupDocuments`), or, on a device with none (`DocumentPicker`: no activity, or only Android TV's stub), through Velvet's own folder on shared storage (`BackupPlaces`, `BackupRepository.place`), the payload's JSON is its own (`BackupData`). Sync and home-network detection arrive with the features that need them | `:core:addons`, `:core:database`, `:core:datastore`, `:core:network`, `:core:model`, `:core:common` |
| `:core:addons` | JVM library | `AddonClient` (manifest, catalog, meta, streams, subtitles; parallel stream fan-out; a meta comes as `MetaJson`: the add-on's `meta` object cut to the members Velvet reads, so nothing else it sends, such as links to its own address, is kept, and read as far as the caller needs: `summary` steps over the episodes with `JsonSpans`, `detail` reads all of it), manifest routing (`serving`), stream filtering, `AiostreamsSearchClient`; what releases offer (`resolutionOf`, `qualityOf`, `summarizeQuality`: resolution, HDR format and audio from the Search API's details, else from release-name conventions in the stream's own text, the one parser Home and the title page share; the file name's height before the name's and description's, as an add-on's formatted name can carry AIOStreams' rounding; a release's own 8K wins over the details, which round 4320p down to 2160p; the summary leaves out releases that won't play on the device, `fitOf`); whether a release is ready to play and through which service, its size and its file's name (`availabilityOf`, `sizeOf`, `releaseNameOf`: the Search API, else the add-ons' conventions such as `[RD+]`, `[TB download]`, `[RD⚡]` and "💾 24.6 GB"; never the link; cache signs are one vocabulary of services and signs, `CacheSigns.kt`, read only where they can't be part of a release's name); `releaseSourceOf` (how a release was made, as its name says: remux, BluRay, WEB-DL, WEBRip; asked of what Play picks alone) and `traitsOf` (a release's codec, resolution, dynamic range and Dolby Vision profile; the profile is inferred from the source and the other tags unless the name states it, and never shown as fact) and `fitOf` (how it plays on a `PlaybackCapabilities`: as made, reduced or won't play; a codec the name leaves out counts as any the device decodes at its height); `rankReleases`, the one order of a video's releases (ready, then unknown, then not cached; then whether it plays here at all, `PlaybackFit.WontPlay` last; then, for a title watched in a language the viewer picked by hand that isn't Settings' (`Viewing.titleLanguage`), the releases whose text names it (`SpokenLanguage` in `AudioLanguages.kt`: its English name, three-letter codes and flag), never one that may need a download; then the preferred quality, `distanceFrom`; then the add-ons' order and each one's own; a release that plays reduced moves behind as-made ones of its own height only, never across heights; then, once the connection's speed is known, fitted to it, `ConnectionOrder.kt`: a release fits when its bitrate, the Search API's or its size over the runtime (`bitrateOf`), is at most 75 % of the speed (`fitsConnection`; unknown fits), and when the first of a run doesn't fit, the fitting ones that keep most of what this screen shows of it come first, by the preferred quality with heights above the screen's counted as the screen's, the dynamic range as the device shows it, the height, the edition, the audio language, one no taller than the screen before one taller, and the highest bitrate; speed never lowers quality beyond what the device can show and the connection forces, never moves a release across readiness, and never reorders releases of unknown readiness from an add-on that plays through a debrid service, `Described.mayNeedDownload`); `StreamReader`, which reads each stream's words once for ranking, the quality summed up and the step down (a request's snapshots share one, so an add-on's answer costs only its own streams and the Search API's details only AIOStreams' own; `readAhead` reads an answer in chunks on every core); its patterns and tables are parts built on first use (`ReadingParts`, traced `streams.init part=…`), which `warmUpReading` builds ahead of a title's first read, with a made-up read and ranking that has the platform load its own tables and the device's decoders; `Screened`, the release patterns behind cheap tests that every match passes, so most of a stream's words are never searched; `lighterRelease` (`StepDown.kt`), the release the player steps down to mid-film, chosen by the same `FitOrder` kept around the release playing at the speed measured now, lighter, never taller, in the language heard, never one that may need a download: Play starts the first (`ReleasePicker`), the title page's sources show the same list, and the player can take the next best; protocol DTOs are internal | `:core:network`, `:core:model`, `:core:common` |
| `:core:network` | JVM library | `createHttpClient` (the one OkHttp client), `HttpFetcher` (JSON GET, every failure mapped to `DomainError` in one place), `velvetJson`, URL redaction (`redact`: a link's host alone, by `:core:common`'s rule); `TmdbClient` (the cast and the people, ADR 0019), on a client of its own that keeps answers a week and never the token, and goes to TMDB's second host when the first can't be reached, `TmdbHosts` | `:core:common` |
| `:core:database` | Android library | Room database behind `VelvetDatabase` and its typed stores (manifests, catalog pages, meta, watchlist, watch progress, and `LibraryStore`: the watchlist and progress whole, read and replaced in one transaction for a backup); entities, DAOs and the cached JSON are `internal`, except a title's detail, which `MetaStore` keeps as its add-on wrote it (`MetaJson`'s text, tagged with its form, so a row an older Velvet wrote reads as missing) and never decodes; exported schemas in `schemas/`; migrations (version 2 replaced the unused `library` table with `watchlist`; each migration is tested against the exported schemas) | `:core:model`, `:core:common` |
| `:core:datastore` | Android library | The secrets: the installed add-on list (URLs), the AIOStreams account and the TMDB token, encrypted with Tink AES-256-GCM (keyset wrapped by an Android Keystore key) in DataStore. Beside them two plain JSON stores for what is not secret: the viewer's choices (`PreferencesStore`: playback, appearance (paper and accent; a stored `Paper`, the light paper removed on 2026-12-08, reads as Ink), subtitle style) and their recent searches; when the last backup was made (`LastBackupStore`); the connection's usual speed per kind of network (`ConnectionSpeedStore`, `connection_speed.json`) and how many connections at once each host served fastest (`HostConnectionsStore`, `host_connections.json`, by host, a Tailscale host as `tailnet`, never a link), which are about this device and never in a backup. Its disk work runs on the injected `@IoDispatcher`, and a store that had to be reset because it was unreadable logs one warning (no secret in it) | `:core:model`, `:core:common` |
| `:core:playback` | Android library | `PlayerController` API and Velvet's Media3 engine (see "Playback" below): device capabilities (HDR, Dolby Vision, passthrough), frame-rate matching, track labels (each with a short name and badge for a list) and defaults (with the subtitles picked in a title, `PlaybackRequest.pickedSubtitles`), decoded sound in float from the decoder to the AudioTrack through Velvet's stage in front of Media3's sink (`ShapingSink`: night mode, dialogue boost, Velvet's own mix down to stereo or 7.1 into 5.1, and the speed; `SoundShapingProcessor`, Media3's side of the pure `SoundShaper`; `MixFollowingSink` decides the mix and follows the output), MediaSession, diagnostics and the connection's sustained speed (`SustainedSpeedMeter`); `PlayerSurface` (the video on Velvet's own `SurfaceView`, on TV and phone alike, laid out by the picture fit (`FramePlacement`; `FittedFrame` lays a preview's made-up frame the same way), and in Fit with the bars in a film's frame taken off the screen (`PlayerController.pictureArea`, see "Picture" below); nothing is copied of the picture: the controls over it carry their own dark, ADR 0020) and the subtitle cue stream (`PlayerController.cues`: text and bitmap cues the screen draws itself; text from an ASS/SSA track keeps its colours, its box and its file's place and size, `OwnLook`); the picture's shape (`PlayerState.videoAspectRatio`); Dolby Vision profile 7 made into 8.1 between Media3's extractors and the sample queue (`Profile7TrackOutput`, libdovi); `PlayerControllerFactory`, the Hilt seam that makes a controller for a player screen; Instant start (`StartWarmer` and its `StorageWarmer`, the redirect memory `RedirectMemory` and `RedirectingSource`, the start's timeline `StartTrace`; see "Instant start" below); the storage buffer (`MediaStorage` and each player's `ReadAhead`; Settings sees it as `StorageBuffer`, and its budget comes from `StorageBudget`, bound by `:app`) and parallel downloading (`ParallelDownloads`, `ConnectionProbe`; the viewer's choice and each host's connections come from `ParallelDownloadsMemory`, bound by `:app` to `PreferencesRepository` and `HostConnectionsRepository`); FFmpeg's and libdovi's licence notices in its assets |  Media3 (exoplayer, session, ui-compose; the storage buffer's cache classes come from media3-datasource and media3-database, which exoplayer brings), Media3's FFmpeg audio decoder (an AAR built by `third_party/ffmpeg`, runtime only), Velvet's libdovi bridge (an AAR built by `third_party/libdovi`), `:core:model`, `:core:common` |
| `:core:model` | JVM library | Plain data types shared everywhere: add-on manifest, meta (with writers and the trailer's YouTube id), streams, Search API results, whether a release can start at once (`ReleaseAvailability`), the one rule for a watched video (`WatchProgress.isWatched`, from 90 %) and where a player resumes one (`resumeAtMs`), what to play (`PlaybackRequest`, with `ReleaseIdentity` and the start's `StartLead`: plain data the data layer builds and the player plays), a card's long-press menu (`CardSubject`, `CardMenu`, `CardAction`), how the viewer wants subtitles to look (`SubtitleStyle`), the quality a video is offered in (`QualitySummary` with its best-first `Resolution`, `DynamicRange` and `AudioFormat`: facts, never display words), and when the last backup was made (`LastBackup`) and where this device keeps its backups (`BackupPlace`, `FolderBackup`), the secret-carrying `AddonUrl` and `AiostreamsAccount` (their `toString` prints nothing; hosts can identify the owner's network) | nothing |
| `:core:common` | JVM library | `Outcome` and `DomainError` (with `BackupFault`, why a backup does not open), the tracing facade (`Tracing.kt`: `traced`, `tracedAsync` and `Flow.tracedUntil` over the `Tracer` the app installs, nowhere until then; ENGINEERING_STANDARDS.md, "Tracing on a device"), the `Logger` facade and the one rule for a host in a log line (`redactedHost`: a Tailscale host, `*.ts.net` or 100.64.0.0/10, prints as `tailnet`), dispatcher qualifiers (`@IoDispatcher`, `@DefaultDispatcher`) and the Hilt module that provides them and the `Clock` | nothing |
| `:core:testing` | Android library | A fake for every repository interface and store, `FakeLogger`, `FixedClock`, `MainDispatcherRule`, model builders (fixtures of recorded add-on responses stay with `:core:addons`); the Roborazzi/Robolectric base classes (`TvScreenshotTest`, `PhoneScreenshotTest`, and `PocoScreenshotTest`: the POCO's size, insets and live glass, where the phone's pages are measured), `Pixels` and `Track`; `frameCost` (what a frame of a view paints, how many times over the screen, and through how many offscreen buffers: the cost a slow television GPU pays; a whole-screen fill of one colour counts as the frame's clear) and `installFakeArtworkTelling` (each picture asked for); `installFakeArtwork`, which makes every Coil image a made-up picture; `FakePlayerController` and its factory | the modules it fakes |
| `:benchmark` | test | Macrobenchmarks and the baseline profile generator | `:app` |
| `build-logic/` | included build | Convention plugins: `velvet.android.application`, `velvet.android.library`, `velvet.android.feature`, `velvet.compose`, `velvet.jvm.library`, `velvet.serialization`, `velvet.hilt`, `velvet.room`, `velvet.quality` | — |

Rules:

- `:core:model`, `:core:common`, `:core:network` and `:core:addons` are pure JVM: no Android types,
  so their tests run on the JVM without Robolectric.
- Features never depend on each other; they navigate with keys from `:core:navigation`.
- Only `:core:playback` imports Media3 or the native player modules; features and the rest of core
  see the `PlayerController` API only. Native code is built from pinned sources by a script in
  `third_party/` and committed as an AAR in a local Maven folder, so the app's build needs no NDK.
  FFmpeg's audio decoder came first and libdovi second (ADR 0011, amended 2026-11-23 and 2026-11-25); libass
  and libmpv arrive in phase 4, each with its own ADR. The module-graph check keeps Media3 and these modules
  (`androidx.media3`, `codes.afk.velvet.thirdparty`) to `:core:playback`.
- New modules need an ADR; new dependencies go through `gradle/libs.versions.toml` only.

## Form factors

One APK. At start, `MainActivity` reads `UiModeManager` (and `FEATURE_LEANBACK`) once and hosts
either `TvApp` or `PhoneApp`. Both share ViewModels, repositories and navigation keys; each feature
provides `ui/tv/` and `ui/phone/` composables. TV is D-pad first: every action works with the arrows,
OK, long-press OK and Back. The phone is touch first and adapts to tablets through window size
classes.

## Navigation

Jetpack Navigation 3. Destinations are `@Serializable` keys in `:core:navigation`; back stacks are app-owned state
(`rememberNavBackStack` with `NavKeysConfiguration`). The TV has one; the phone has one per tab (`TabStacks`, ADR 0016). The app starts it at `Setup` when no add-on is installed and at `Home`
otherwise. The TV has a `NavDisplay`; the phone has Uta's page stage (`PageStage`, ADR 0016), which keeps each tab's pages, scroll and ViewModels (a page out of view stays composed, its lifecycle held at created so that it changes nothing while it can't be seen: on a phone playing a film, one frame of Home under the player turned the display from the film's rate to 60 Hz), moves pages on Uta's springs and follows the back gesture with the finger; the phone's pages are portrait and only the player turns to landscape, asked for by the app from the page on top (`PhoneOrientation`), the player cross-fading in and out as the screen turns. Features do not know the keys: a route composable takes the callbacks it needs (`HomeNavigation`) and the app
maps them to keys, registers an entry only once its screen exists, and lists only built pages in the navigation (a page that is not
built is hidden, not dead). On the phone, See all (`SeeAll`, pushed from a Home row's "See all" or a title page's "More <genre>", on that genre), the Add-ons page (`AddonsPage`, pushed over Settings from its one Add-ons row, which sums them up: every add-on, holding one to move or remove it, and Add an add-on; its own narrow `AddonsViewModel` lists them as Settings does through `AddonList` and does not ask them again, as Settings has just done), an add-on's own page (`AddonPage`, pushed over the Add-ons page from an add-on's row), the Backup page (`Backup`, from Settings' About group; a restore ends at Home), the subtitle style (`SubtitleStylePage`, pushed over Settings from its Subtitles group) and Appearance (`AppearancePage`, the paper and the accent, pushed over Settings from its Appearance group, with Settings' own ViewModel) are registered; on TV only the Backup page is (`Backup`, from the last row of Settings' About, focus coming back to that row on Back, and from Setup's "Restore from a backup"), so its Home and title page show no "See all" and Settings' add-on rows keep their choices. Every poster and card opens a title's page (`Detail`, with the picture that was tapped, which its hero shows until
the title's own art comes; on the phone the card's picture flies into the hero and home again on Back, ADR 0016); Play buttons and Continue Watching go straight to the player with the release
`ReleasePicker` chooses, and with none the title's page opens. On the phone the page keeps the tab bar of the tab it was
opened on (`StageMetadata.keepsTabBar`, ADR 0016); See all keeps it too, and its grid ends clear of it (Settings and an
add-on's page still hide it). Its sources are the shared sheet on the phone (`LocalSheet`) and a
side panel on TV; a player with nothing to play (the process was restarted) goes back to the title's page under it and opens its sources for that
video (`Detail.sources`). So does a series' episode: its row ends in a Sources circle (a long press on the row, or of OK on TV, does the same) and `DetailActions.onSourcesOf(videoId)` makes the page's one `SourcesUi` (its `videoId` and subject, "S2 · E3 · Title") that episode's until the sheet closes (`onSourcesOf(null)`); the Sources button always lists what Play would start. The ViewModel keeps one releases flow for the shown video (`flatMapLatest`), so moving between episodes never leaves a request open behind it. There is no separate stream list. The TV's top bar is drawn by each screen over its own artwork; the
phone's tab bar belongs to `PhoneApp`, which records the pages into a `Backdrop` for it and floats it over them as the chrome of the tab roots (`stageChrome`): it goes under with its root when a page is pushed over it, and it is there only with at least two tabs (`showsTabBar`). Back is handled with the NavigationEvent library: a screen with something to undo
(Home: the Movies or Series tab, then focus below the first row) handles it first, and the app leaves when one screen is left. See
the `navigation-3` and `navigation-event` skills.

Home, Search and Library are the phone's tabs, each with its own stack: choosing another tab shows its stack as it was, choosing the tab
you are on takes it back to its root, a page opens on the tab it was asked from (Settings on Home), and Back pops the tab, then goes to
Home, then leaves (Uta's rule). On TV, choosing a top-level page replaces the one back stack with Home and the page. The tab bar offers Home, Search and Library; Settings opens from Home's top row (ADR 0015) and shows no tab bar. On TV the three new
screens are registered but not yet in Home's top bar (Home's bar cannot open them until MQ1's Home lands). Settings adds an
add-on through the Setup screen, as the first run does; the viewer's appearance (paper and accent, ADR 0020) is read in the app
(`AppViewModel.appearance`, null until the stored choice is read) and fed to the theme at the root.

## Data flow examples

- **Home**: `HomeViewModel` combines `ProgressRepository.continueWatching()` and
  `CatalogRepository.homeRows(near)`. Once it has something to show, it asks `ReadingWarmUp` to warm reading streams
  up two seconds later, once in the process, on the default dispatcher (`streams.warmUp`), so the first title opened
  doesn't pay for it. `CatalogRepository` emits every row at once from the cache (a catalog with
  nothing it may show is a row waiting for its titles, drawn as a skeleton), then calls `AddonClient.catalog` only for
  the catalogs near the viewer (`catalogsNear`: within two rows of the focused row on TV, of the rows on screen on the
  phone, nearest first) whose cache is due by the add-on's own freshness, at most two at a time (`MAX_CATALOGS_REFRESHING`),
  each once per showing of Home; it writes the answers to Room and emits again as each lands. A catalog further away
  is not asked about until the viewer comes near it, and coming back within an add-on's `cacheMaxAge` asks nobody.
  `CatalogStore` watches the pages' headers and reads only a page written anew (its rowid is its version), the rows
  of catalogs that did not change stay the very same objects (`RowMemo`), and so do their screen forms (`RowUis`), so
  one row landing reads, rebuilds and recomposes only that row. Failures are part of the emitted state, so a slow or
  broken add-on shows as a missing row plus a reason, never as an empty screen. The phone's hero pager holds the
  first titles of the first two rows in turn ("#1 in Popular Movies", "#1 in Popular Series", ...), five in all; a
  title being watched keeps its place and its Play resumes; with no catalog it holds what is being watched. The TV's
  hero rests on the first thing to continue, else #1 of the first row. When the phone's hero
  pager settles on a page it calls `onHeroShown`; the ViewModel then asks `QualityRepository` (once per hero, in the
  background) about the video Play would start (the resumed video, a movie, a series' first episode) and the hero's
  quality badges ("4K", "Dolby Vision", "Atmos", "CC") join it when the answer lands. A title that leaves the pager
  stops being asked about, and the asking stops with the screen's state.
  The ViewModel is made for one layout (`HomeLayout`) and asks only for what it shows. On TV the hero shows at once what is known of the focused card; what is not is asked for once focus has rested 300 ms, and the cards beside it at 400 ms, so a step to one shows it whole; a focus that moves on gives its requests up. TV cards show posters, so the TV asks nothing for card art and holds no pager. On the phone a tile lacking its art asks for it once it has stayed on screen 300 ms (`onArtShown`), never a whole row. Heroes and continue-watching cards read titles' summaries (`TitleDetails`), never their episodes. Each part of the state (the add-ons, the rows, the cards) keeps its last value while a title's page is over Home, so coming back shows Home as it was at once, with no loading state, while the parts start again behind it (the catalogs refreshed when due) and change only what changed.
- **Detail** (the title page, the Title mocks; phone and TV layouts in `feature/detail/ui`): `DetailViewModel` combines `TitleLoader` (`MetaRepository.meta`, cached first; whether the
  logo is dark, looked at after the page shows; `titlesInGenre` for a movie's "More <first genre>" without the title itself),
  `ProgressRepository.titleProgress` and `WatchlistRepository` (My List). The meta and the progress decide what Play plays
  (`playTargetOf`): a movie itself, resuming where the viewer stopped; for a series the episode the viewer was last in, else
  the next one out and not watched after a finished one, else the first one out (specials never decide). Before the
  page's first state, `QualityRepository.known` (nothing asked) says whether that video is already known to carry no
  quality badges, so the hero lays its words out with or without the badges' row from the start. While the page is
  shown, `TitleSources` asks `StreamRepository.streams` for that video (and `SubtitleRepository` for the CC badge) and ranks
  the releases with `StreamResults.ranked` off the main thread; the badges are `summarizeQuality` of them (releases that won't play here left out), and the sources
  (filters All and each resolution offered, with counts, none when only one is) are exactly that ranked list. Play hands the
  first release (the row marked "Play picks this") to `ChosenStreamHolder` through `ReleasePicker` and the page opens the
  player through a one-off `Starting.Open` in its state; pressed before any release has arrived it waits for the first
  (the pill's glyph a spinner, "Still looking…" after 8 s), and with none once every add-on has answered it says "Nothing
  to play" and offers Try again. "⋯" offers the trailer, Start over, the marks and Remove from Continue Watching
  (`TitleMarks` over `CardActions`). An episode starts the same way with its own ranked
  releases, and the player resumes each video from its own saved position. Rows say the release's tags, size, file name and
  a status ("Ready" with its service, "Downloads first" with the add-on) or, when nothing says, "From <add-on>"; one seen to
  be a clip says "Not the real film · 2:00 clip" in amber, its facts dimmed. On the phone, under Play, "Play picks" says
  what Play plays ("2160p · Dolby Vision · Atmos", ready, "REMUX 74.6 GB") and how many sources there are, and raises
  them (ADR 0020, the phone title mock); no link or
  add-on address reaches the state.
- **Play**: `ReleasePicker` (Home's Play and Continue Watching, the long-press Play and Resume, the title page) gets
  `StreamRepository.streams(type, videoId)`, which collects
  `AddonClient.streamsFromAddons` (routed with `serving`, in parallel, a snapshot per answering
  add-on, AIOStreams first, other add-ons below; streams restricted to other countries than the device's
  are dropped) and joins the `AiostreamsSearchClient` details when they arrive (every snapshot of the request carries one
  `StreamReader`, and each answer is read ahead on every core before its snapshot goes out, so ranking a snapshot reads
  nothing), ranks them (`rankReleases`) and puts the first
  in `ChosenStreamHolder`, marked with when the start was asked for and its release chosen (`StartMarks`), and asks
  `StartLookups` for its subtitles and what the video is at once; the app then navigates to `Player` (type, video id and
  title only). A Resume (`ReleasePicker.resume`, the title page's Resume) puts in the release the video last played on
  instead, when the add-ons still offer it, it plays here, it is not known to need a download and it is no placeholder
  seen (`resumeMatchOf`, told as `ReleaseFinder.again` tells a release); the player keeps that release per video as it saves progress
  (`PlayerChoices.releases`, `PlayedRelease`: never a link, the last 200 videos). The player's "Choose another"
  is its own Sources panel. `PlayerViewModel`
  takes it from the holder, reads the saved position from `ProgressRepository`, takes the add-ons' subtitles from
  `StartLookups` (from memory when asked ahead, else waiting up to two seconds; what the video is never holds it up),
  hands a `PlaybackRequest` to `PlayerController`, and writes progress every ten seconds while playing and on pause, error, end and
  exit (a video counts as watched from 90 %); syncing to AIOStreams' Jellyfin-compatible server is phase 3.
- **Warming Play** (Instant start): the title page's `DetailViewModel`, once the viewer has stayed 2 s and Play's release
  is decided, has `PlayWarming` look up its subtitles and info and, when it qualifies, get its start ready
  (`StartWarmer`) from where Play starts; a release found refused or silent is passed over by Play (`playPick`), the
  sources keeping their order and marking the pick. The work runs while the page's state is collected. At the up-next's
  preload point `UpNextModel` does the same for the next episode, beside the episode playing, and the controls' Next
  plays the release it found.
- **Auto-next**: the next episode's stream with the same `behaviorHints.bingeGroup` is resolved
  before the credits; without a match the best release plays (the same ranking as Play), so auto-next never stops
  at a picker.

## Browsing pages (state and logic)

- **See all** is Home's own: `feature/home/seeall` (route key `SeeAll`, carrying the add-on's key, type and catalog id). `CatalogRepository.info` gives a
  catalog's genres (the manifest's `genre` extra) and whether it pages; `CatalogRepository.page(catalog, genre, skip)` fetches one page straight from the
  add-on (not cached; Home's rows keep their cache). The grid asks for the next page when it shows one of its last titles.
- **Long-press menus** are shared through the data layer, because features never depend on each other: `CardActions` works out the menu of a card
  (Play or Resume, Go to the title, Play the next episode, Mark watched or unwatched, My List, Remove from Continue Watching) and does the edits;
  `CardMenuHost` holds one screen's open menu; `CardMenuControls` is what every screen's actions interface extends. `ProgressRepository.latest` and
  `forget` serve it; forgetting a video is both "mark unwatched" and "remove from Continue Watching" (no schema change). The menu's types
  (`CardSubject`, `CardMenu`, `CardAction`, `VideoUnderWay`) are plain data in `:core:model`, so `:core:ui` can draw them: the menu's head says the
  video under way (its episode, the episode's name from the cached meta, the time left and how far in) and shows the still the card showed
  (`CardSubject.still`), else the poster. On the phone a long press on a card of Home, Search, the Library (My List included: its menu offers the
  removal) or See all raises `CardMenuSheet` (`:core:ui`), the shared sheet over the page; choosing a row is `onMenuAction`, any other way down is
  `onDismissMenu`. TV keeps its own long presses for now.
- **Browse** (Search with nothing typed): `CatalogRepository.browse` gives up to eight genres of the first movie catalog that lists its genres
  (`search.html`'s order first), each with the backdrop of the first title the catalog lists in it that no earlier genre took, so a film leading
  several genres does not repeat (`MetaPreview.background`, as Cinemeta sends it, else the poster). A genre's page is kept in the catalog cache for a day under the catalog's id and the genre (`top/genre=Action`, which no home
  row reads); a tile opens See all on that catalog and genre (`SearchNavigation.onBrowse`, the phone only).
- **Add-on pages**: `AddonRepository.installed` lists every add-on (on or off), `addons` only those switched on, `setEnabled`, `check` and `health`.
  `AddonClient` reports every call to an `AddonCallObserver` by add-on key; `AddonHealthRecorder` batches them into `AddonHealthStore`, a plain-JSON
  DataStore file with a week of calls per add-on (at most 200). The link is shown only through `AddonUrl.masked()`.
- **Offline**: `NetworkMonitor.isOnline` (ConnectivityManager). Offline, `CatalogRepository.homeRows` asks nobody and shows whatever is cached, however
  old, with `HomeRows.isOffline`; coming back online refreshes. Home's Retry collects the rows again.
- **Did you mean**: `didYouMean` (pure) over the recent searches and the titles met (cached rows, watchlist, watched); `SearchRepository.suggestions`.
- **The phone's pages** (to the owner's mocks, measured on the POCO): each stands flat on the paper (ADR 0020: no glow, no frost), its large title in Hanji's `display`; a page opened over another has Back, Hanji's secondary circle, in a bar of the paper that marks its foot with a hairline once the page has scrolled (`PageTopBar`), and a tab's root has the paper behind the clock (`StatusBarGround`). Settings is one lazy list of Hanji's settings rows under their labels (`GroupHead`, `GroupRow`), its add-ons' state as status pills; on TV its sections are `TvSideTab`s and Appearance is a pane of papers and accents. Search's top result carries its length and whether it is in My List; the Library shows Continue Watching (the cards Home makes, `continueCardOf` in `:core:ui`) over My List, which tags a series with a new episode; Setup's wall is the posters already on the device (My List, then what was watched), none on the first run. On the first run Setup also has Settings (Home's circle, `GlassCapsuleButton`) and "Restore from a backup" (on TV a button under Add), which opens `Backup(restore = true)` straight on the file picker, or on the list of Velvet's folder where there is no picker; both come through `SetupNavigation`, wired in the app, and are absent from a Setup opened over a page to add one more add-on (`Setup(another = true)`). The app follows whether add-ons exist (`AppViewModel.hasAddons`, `AppNavigator.followAddons`): the first add-on arriving while a page is over the first Setup (Settings, Backup) takes the app to Home; removing the last one later leaves the viewer where they are, and the next start opens on Setup.

- **Backup** (ADR 0017): `BackupViewModel` takes a passphrase as a `CharArray` (never state) with the document the
  system's picker gave (`ACTION_CREATE_DOCUMENT`, `ACTION_OPEN_DOCUMENT`: no storage permission) and hands both to
  `BackupRepository`, which wipes the passphrase. Saving reads every part (`DeviceBackup`: the add-ons in their order with
  their links, the TMDB token, preferences, player choices, recent searches, the watchlist and progress, add-on health), writes the
  versioned JSON payload locked with PBKDF2-HMAC-SHA256 and AES-256-GCM (`BackupFile`, `BackupCipher`, off the main
  thread) and remembers when (`LastBackupStore`). Restoring reads and opens the whole file first (a wrong passphrase, a
  damaged file or a newer version changes nothing), then writes the database's two tables in one transaction and each
  store in turn, putting back what was there should the device fail; it forgets the caches of add-ons it dropped, asks
  for the restored ones' manifests, and the app goes home. The caches and the quality store are not in a backup.
  On a device with no document picker (most TVs: `BackupRepository.place` is `BackupPlace.Folder`), backups live in
  Velvet's own folder, `Context.getExternalFilesDir("backups")` (no permission): saving writes a new file there
  (`newInFolder`, numbered rather than written over) and the page names the folder; restoring lists it (`inFolder`, the
  newest first) for the viewer to choose one. A file there is handed over as a `file://` document and read and written by
  the same `BackupDocuments` calls as a picked one, so saving and restoring stay one path. The TV's page is Settings' look
  (`BackupTvScreen`, dialogs for the passphrase and the folder, `TvPassphraseField`).

## Data layer

- **Cached first.** Repositories expose Flows that emit what is on the device and then refresh behind
  it; Room is the single source, refreshing only writes to it. One-shot operations return `Outcome` and
  never throw; local storage failures are `DomainError.Storage`.
- **Freshness.** A cached catalog page or meta carries the `cacheMaxAge`, `staleRevalidate` and
  `staleError` its add-on sent (defaults in `CachePolicy` when it sent none). Fresh: shown, nobody is
  asked. Stale but within `staleRevalidate`: shown while a new answer is fetched. Expired: not shown
  until the new answer arrives, or shown only if fetching fails within `staleError`.
- **Parallel, partial.** Many add-ons are asked at once (at most 8) with a timeout each; rows and
  snapshots are emitted as answers arrive and failures are data in the emitted state.
- **Meta and subtitles.** Meta comes from the first add-on (user order) that has the title; subtitles
  from every eligible add-on, merged by language.
- **Secrets.** `AddonUrl`, `AiostreamsAccount` and `TmdbToken` print nothing. The URL and the token are stored
  only in the encrypted DataStore; everything else refers to an add-on by `AddonKey`, and to the token by whether
  there is one (`TmdbKeyRepository.hasKey`).
- **Cast** (ADR 0019). `CastRepository` finds TMDB's number for a title by its IMDb id and asks for its cast, a
  person, or the IMDb id of a film of theirs. Without a token it asks nothing and nobody is in anything.
- **Fakes.** Every repository interface and every secret store has a fake in `:core:testing`;
  repository tests use real in-memory Room, a real `AddonClient` against MockWebServer, a fixed clock
  and those fakes.

## Playback

`:core:playback` is the only module that sees Media3. Features get `PlayerController` (an interface, made by the
`PlayerControllerFactory` Hilt gives them), `StorageBuffer` (Settings' view of the storage buffer) and a few plain types;
no Media3 type is public.

- **API.** `state` (status, duration, audio and subtitle options), `progress` (position, buffer, duration, about
  4 Hz while collected, so a progress bar doesn't recompose the screen), `diagnostics` (the stats overlay, about
  1 Hz while collected) and `pictureArea` (the part of the frame a film's picture fills, see "Picture") are `StateFlow`s; `currentPositionMs()` is a cheap read for anything else. Commands: `prepare`,
  `play`, `pause`, `seekTo`, `seekBy`, `selectAudioTrack`, `selectSubtitleTrack`, `retry`, `release`. Main thread only;
  the controller's coroutines run in the scope the caller passes (main dispatcher).
- **Engine** (`ExoPlayerController`, built by `ExoPlayers`): hardware decoders first with decoder fallback (Media3
  plays Dolby Vision 8.x as its HDR10 base layer on screens without Dolby Vision), Media3's audio sink does bitstream
  passthrough from the device's `AudioCapabilities`, and what the device can neither decode nor pass through (AC-3,
  E-AC-3, TrueHD and DTS on phones) is decoded by Media3's FFmpeg audio renderer, which `ExoPlayers.renderersFactory`
  puts after the device's renderers (`EXTENSION_RENDERER_MODE_ON`) and which writes to the same delayed sink. When no
  audio track can play at all, `PlayerState.unplayableAudio` names the formats.
- **Sound shaping, in float.** The sink (`TunedRenderersFactory.buildAudioSink`) is `DelayedAudioSink` over
  `MixFollowingSink` over `ShapingSink`, Velvet's stage, over Media3's `DefaultAudioSink` with float output on and an
  empty chain (`NoProcessing`), which then only writes float to its output. Media3's sink can't shape float itself:
  with float output off it rounds everything to 16 bits before its processors (`ToInt16PcmAudioProcessor` truncates
  24- and 32-bit sound and clamps float's overshoot) and has decoders give 16 bits; with it on it skips its processors,
  speed included, for float and 24-bit sound. So decoded sound stays in float from the decoder to the AudioTrack: the
  stage reports every linear PCM as the inner sink takes float, so `MediaCodecAudioRenderer` asks MediaCodec for float,
  which `DeviceAudioRenderer` keeps for Codec2 decoders only (`asksDecoderForFloat`, Android 10+): an OMX decoder gives
  16 bits, and asked for float it gets ACodec's converter, whose float is those 16 bits widened (the stage reads them as
  exactly) and which Android 9 drops at the decoder's first change of format while its buffers need it, a native crash
  (a Bravia's MediaTek Dolby decoders, which mix 5.1 to stereo as they start). FFmpeg's renderer sees the sink through
  `FloatDecodingSink`, which takes no 16 bits, so FFmpeg decodes every codec to float (left alone it keeps AC-3 at 16
  bits, and FFmpeg's AC-3 overshoots full scale). A decoder that changes its output mid-stream (channels, encoding)
  configures the sink again, and the stage plays the old format out to its last frame before the new one. The
  stage (`ShapingSink`, the face; `SoundStage`, configurations; `DecodedStream` and `FilmClock`, the stream and its
  clock; `StageFlow`, the processors and the handing over) runs Media3's trimming and channel mapping, then
  `SoundShapingProcessor` (any linear PCM read exactly as float, `PcmReading`), then Media3's Sonic on float away from
  normal speed (`Stretch`), and hands the float to the inner sink; a bitstream passed through goes straight to it,
  untouched. The processor runs dialogue boost (`DialogueBoost`: the centre channel, else the voice band of what left
  and right share, else a gentle lift in mono), night mode's compressor (`NightCompressor`, linked across channels,
  -24 dBFS, 4:1, 5 ms and 250 ms, 6 dB of makeup), Velvet's mix into fewer channels when there is one (`Downmix`) and
  one look-ahead peak limiter at -1 dBFS for all of them (`LookAheadLimiter`, 4 ms); a sample over full scale (only a
  float decoder gives one) goes to -1 dBFS whatever is on, and nothing is clamped before the limiter. The DSP is pure
  Kotlin over float samples (`SoundShaper`), tested on the JVM with made-up signals, and the stage is tested driving
  Media3's own sink to the AudioTrack. Media3 asks whether a processor is active only when the sink is configured, so
  it stays active and reads `PlaybackTuning` (set by `PlayerController.adjust`) for every buffer: each switch ramps over
  50 ms, and with both off, no mix and the limiter at rest the samples pass through bit for bit.
- **The route out.** The inner sink's output is Media3's own AudioTrack output through `RoutedOutputs`, which opens
  the AudioTrack in the encoding the layout's route takes (`PcmRoute`, `SoundRoutes`). Android's audio policy sends PCM
  of two channels or fewer to its mixer, but looks first for a direct output for more, so float could lose a direct
  route a 16-bit sink had (a TV whose HDMI takes 16-bit 5.1 directly, and whose mixer may be stereo). For more than two
  channels, `AudioTrack.isDirectPlaybackSupported` (Android 10+) picks the first encoding a direct route takes: float,
  then 32- and 24-bit (Android 12+), then 16-bit; with none, the mixer has it anyway, so float; before Android 10,
  16-bit, as before. Stereo, and anything mixed to stereo, is always float. When the route takes integers, the float
  the sink writes is quantized as the very last step (`PcmQuantizer`): exact where a sample is on the encoding's grid
  (a 16-bit source with nothing done to it reaches a 16-bit route bit for bit, a 24-bit one a 24- or 32-bit route),
  else TPDF dither of ±1 LSB, then rounding. The sink itself can't write 24- or 32-bit integers (float output on turns
  them into float), which is why the encoding is chosen where the AudioTrack opens. The route is chosen at each
  configuration and followed with the mix (`MixFollowingSink`, `OutputChooser`): when it moves, the sink is configured
  again and the output, asked whether it can be reused, says no. The stats read the route the output opened with
  (`SoundRoutes.opened`), and the log says it per configuration ("goes out as 16-bit, 6 ch, direct: ...").
- **Time through the stage.** The limiter's look-ahead holds 4 ms back without delaying anything: frame `k` out is
  frame `k` in, the first frames after a start come out once the frames after them are in, and the last ones at the end
  of the stream or before a new configuration (the stage drains what it holds into the inner sink first; only a flush
  drops it). So at normal speed the inner sink's clock is the film's and its position is the film's, as without the
  stage. Away from normal speed the inner sink plays the stretched sound at its own pace and `SpeedTimeline` maps its
  clock back to the film's, run by run (Sonic's own measure in the run open, the counts of a closed run). A jump in the
  film's time (`FilmClock`: announced by the renderer and over a millisecond, else over 200 ms) is drained and passed
  on as a jump of the inner sink's clock, so Media3's sink re-syncs and tells the renderer as it always does. The CPU,
  measured on the JVM: under 5 ms per second of 7.1 at 48 kHz with everything on, nothing allocated per buffer at
  normal speed. A bitstream passed through to a receiver never reaches the stage; `PlayerState.audioPassthrough` says so
  (`AudioOutputWatch`, from the output's encoding as it opens, the rule the stats use, `passesThrough`), and the
  player's switches then say why they can't act.
- **Velvet's mix down.** `MixFollowingSink` decides for each configuration whether Velvet mixes down and to what
  (`mixDownChannels`, pure: to stereo for a layout `Downmix` knows on an output that takes two channels; 7.1 to 5.1 on
  one that takes six or seven, where Android's fold adds side and back at full gain; never for a bitstream, a Dolby
  stream the device's own decoder plays, or a layout the system's spatializer renders there) from `SystemOutput` (the
  device's channel counts through `PlaybackAudio.outputDevice`, the spatializer by Media3's `SpatializerWrapper` rule)
  and keeps it in `MixDown` (`EngineParts.mix`), which the processor reads as the sink configures it and the stats read
  as "mixed by Velvet". `DeviceAudioRenderer`, Media3's device audio renderer, marks the configurations of a Dolby
  stream it decodes. While a multichannel film plays the sink reads the output again at most once a second, between
  buffers, and configures itself again with the same format when the decision changes (headphones in, a USB headset,
  the spatializer on), which Media3 doesn't do on a routing change; the old layout plays out to its last frame first.
  Tunneling off, redirects followed, audio focus and becoming-noisy handled. `BufferPolicy` sizes the buffer from the
  app's heap; `RetryPolicy` retries a dropped connection in place for about half a minute, so the position survives,
  and gives up at once on a dead link.
- **Dolby Vision** (`DolbyVisionFallback.route`, one decision for every stream): a stream a Dolby Vision decoder here
  takes plays as it is; profile 7 where a decoder takes profile 8 at its level and the screen shows Dolby Vision is
  converted to 8.1 while it plays; anything else with an HEVC base layer plays that layer as HDR10 (`VideoRenderer`
  tells the decoder it is plain HEVC, everywhere Media3 asks about the format). The conversion sits between Media3's
  extractors and the sample queue: `ExoPlayers.extractorsFactory` (`PlayerExtractorsFactory`) decorates every extractor
  so that its video tracks write to a `Profile7TrackOutput`, and every audio and video track through a
  `MeteredTrackOutput` (subtitle tracks write to the player's own output). For a track
  `Profile7Conversion` converts, each sample (Annex B, as Media3's extractors write H.265) is gathered whole, its
  enhancement layer (UNSPEC63 and layers above 0) left out and its RPU (UNSPEC62) converted by libdovi
  (`third_party/libdovi`, loaded only the first time a track needs it), and the format says `dvhe.08` and carries a
  `ConvertedToProfile81` mark the stats read. A frame whose RPU fails plays without one; 24 failures in a row, or a
  sample that can't be read, send the track back to its base layer at the next key frame (the original format, on a
  new decoder), and nothing more is converted for that player.
- **Chapters** reach the player on the tracks' formats, as Media3's `Chapter` metadata entries: Media3's MP4 extractors
  put Nero and QuickTime chapters there, and Matroska is read by `MatroskaChapterExtractor`, Media3's Matroska extractor
  whose Chapters element goes to Velvet's `MatroskaChapterReader` (the default edition, else the first; no hidden,
  disabled or nested atoms; each name in the device's language, else its first) and is handed back to Media3's own
  chapter list through the hooks it keeps for subclasses. `ChapterReadingExtractorsFactory` puts it in place of Media3's
  Matroska extractor, set up as Media3 sets up its own, under `PlayerExtractorsFactory`'s decoration, so the profile 7
  conversion and the meters are unchanged. `chaptersOf` turns the formats' entries into `PlayerState.chapters` (time
  order, one per start, none at or past the end), cleared as soon as other media is prepared.
- **Frame rate** reaches the player on the video track's format, which is where the diagnostics read it and
  `FrameRateMatcher` is called with it. Media3 sets it for MP4, never for Matroska (#151): `MatroskaChapterExtractor`
  gives a video track's format the rate its DefaultDuration declares as the track is read, and for a Matroska or WebM
  video without one, `FrameRateTrackOutput` (the last of `PlayerExtractorsFactory`'s decorations, so it sees what the
  decoder gets) holds the samples' metadata back while `FrameRateEstimate` reads their times, about two seconds of
  them, then sends the format again with the rate and the samples after it. Either way the first sample the decoder
  reads carries the rate, so the display is matched before the first frame. A rate is told only when exactly one of the
  nominal rates `DisplayModeChooser` knows fits every frame; otherwise the samples go on with none.
- **Diagnostics** (the stats for nerds) cost nothing while nobody collects them but a few counts kept as things happen:
  `DiagnosticsCollector`'s analytics listeners (formats, decoders, the audio output and its underruns, bandwidth, the
  time to the first frame and the stalls after it) and `EngineParts`, the pieces `ExoPlayers.create` builds the player
  with: the buffer's allocator, a `DownloadMeter` on the HTTP data source (bytes received), the `TrackMeters` (each
  audio and video track's bitrate, from the bytes and media times of the samples that reach the sample queue, the
  converted size for profile 7; one locked add per sample) and the profile 7 conversion's counts. While collected, the
  controller reads the player once a second (`EngineReadings`: buffer, tracks, the video decoder's counters, the
  picture's size, how `PlayerSurface` lays it out and its part of the frame) and the collector builds one `PlaybackDiagnostics` from it. The
  stream link is never kept: only its host, a Tailscale host as `tailnet`. Codec strings, colour and HDR metadata are read into words by pure mappings
  (`CodecStrings`, `VideoDetailsMapping`, `TrackMapping`). The stats' download speed "now" is what the `DownloadMeter` counted over the last few seconds of snapshots
  (`RecentRate`: the player's loads and its read-ahead's, every connection); the average is the player's own loads, from
  its bandwidth meter. `PlayerController.sustainedSpeed` samples what the connection sustains, only
  while collected (the player's ViewModel hands each sample to `ConnectionSpeedRepository`): the `DownloadMeter`'s bytes over
  the time the network is busy for the title (`EngineParts.networkBusy`: the read-ahead downloading, or the player
  loading through an open network transfer, never from the storage buffer), read at each change of loading, the
  player's or the read-ahead's, and each second, one sample per 10 s of it, each video's first 3 s left out
  (`SustainedSpeedMeter`, pure).
- **Picture** (fill the screen without cropping). A film encoded with black bars in its frame (a 2.39:1 film stored at
  16:9) has a picture smaller than its frame, and `PictureAreaWatch` finds it from a handful of small copies of the frame:
  `SurfaceSampler` copies the surface's own buffer (`PixelCopy`, so nothing drawn over the video is in it) into one
  192 x 108 bitmap on the process's sampling thread, never the main one, and `BarMeter` (pure) measures the uniform black
  bands at each edge there, skipping a copy that shows too little to judge (a fade, a dark scene, a title on black) and
  saying whether the picture starts sharply where each band ends. A round of copies starts at each video's first frame,
  after each seek and when the frame changes shape: one as it starts, then one every 10 s of playback (the playhead, not
  the clock, so a paused frame is copied once) for 2 minutes, until `BarsConsensus` (pure) settles: three sharp copies
  agreeing (within 1.5 % of the frame) with the smallest bars any copy saw. Once settled, a later round can only make the
  bars smaller, at once when one copy sees picture inside them; a new video starts unknown; a picture the platform will
  not copy (protected content) leaves it unknown. `PlayerController.pictureArea` holds the result as fractions of the
  frame (`PictureArea`, null while unknown). `PlayerSurface`'s Fit (`FramePlacement`) fits that part, not the frame, to
  the screen: the largest zoom (never under the fit, `pictureZoom`) that keeps the whole picture inside, centred
  (`pictureShift`), applied in the surface's layer and eased on the spring the screen passes (the player: `Feels.Nav`),
  read only while drawing. On the POCO's 20:9 screen a scope film fills the width; on a 16:9 screen, or for a frame
  with no bars, nothing changes. The other fits lay out the whole frame as before. Subtitles keep their place on the
  frame as Fit lays it without the zoom, so lines in a bar stay on the screen.
- **State** comes from one place: `PlayerStateMachine` rebuilds `PlayerState` from the player after every batch of
  events; `StatusMapping`, `PlaybackErrors`, `TrackLabeler` and `TrackDefaults` are pure and tested on the JVM.
- **Storage buffer** (S2). A file's media is read through Media3's `SimpleCache`, one per process (`MediaStorage`, in
  `cacheDir/media` with `StandaloneDatabaseProvider` and `LeastRecentlyUsedCacheEvictor`, opened on the IO dispatcher
  the first time a player or Settings needs it; its budget, 1, 2 or 4 GB, comes from the viewer's choice through
  `StorageBudget`, which `:app` binds to `PreferencesRepository`). The data path: `DefaultMediaSourceFactory` →
  `StorageReads`, which sends a request keyed by `StorageKeys` (a file, never HLS, DASH, ClearKey or a subtitle file)
  through `PieceReads` → `CacheDataSource` (`FLAG_IGNORE_CACHE_ON_ERROR`: a cache that fails is passed by on the
  player's retry) → `StreamHeaders` → `DefaultHttpDataSource` (the `DownloadMeter`), and everything else straight to
  the network as before. Files are cut into pieces of about 4 s of the media (`ReadAheadPlan.pieceBytesFor`: 2 to 32
  MiB, 32 MiB while the rate is unknown), one size a file, which the read-ahead works out from the file's length and the
  player's duration and tells the player through `ReadCursor`: Media3's cache lets one reader write a stretch at a time,
  so the player reads one piece at a time (its first read of a new file is the usual single request, which tells the
  file's length) and publishes what it holds and where it reads (`ReadCursor`, `Claim`, which carries the size). Its
  open request never reaches past the piece it claims: Media3 locks the stretch a request holds open and reads a locked
  stretch from the network without storing it, so a read-ahead piece inside it would be downloaded and lost. When the
  size becomes known and the piece being read was cut larger (a file read at its end first, as an MP4 with its index
  last or Matroska seeking to its cues, has its first pieces cut before then), or the first read is still open to the
  end, the player closes the request where it reads and opens it again to the size's next piece; the read-ahead
  follows only a claim cut at the file's known size, so that new claim is what lets it start. The player also claims a
  piece before it opens it and waits (2 s at most) for the read-ahead to let go of it (`ReadCursor.awaitReleased`):
  until the writer stops, Media3 keeps the stretch locked, and the player would fetch all of it again over its one
  connection.
  `ReadAhead`, one per player, fetches the pieces after the player's into the cache (`PieceWriter`: Media3's
  `CacheWriter`, non-blocking, on the IO dispatcher) up to 20 minutes of the media ahead (the file's size over its
  length, else the tracks' measured bitrate; 400 MB when neither is known), within three quarters of the budget. It
  goes on through a re-buffer, as the next pieces are wanted within seconds, and steps aside only while the player
  first buffers after a start or a seek (a claim that doesn't go on from the last), so that start is as fast as without
  it, and not even then on a host settled on several connections (`Pacing`);
  it gives up a piece the player reaches or a seek leaves out (keeping what came), makes room within the budget by
  dropping what the player passed longest ago (so the least-recently-used rule never takes what is ahead), backs off
  after a failure, stops at a refused link (the player's link recovery brings a new one) and stops when the title
  closes. While it downloads, `EngineParts.readAhead` says so, and over how many connections, and its bytes count in
  the `DownloadMeter`, so the connection's sustained speed (S1) is measured from its downloads too (over several
  connections, their sum: what the connection delivers to Velvet); what is read back from storage never counts.
- **Parallel downloading** (S3). The read-ahead runs up to four connections at once, each a worker taking the next
  piece no other has (`ReadAheadPlan.nextPiece` leaves out the pieces in flight, and `makeRoom` counts what they still
  bring against the budget), so pieces in flight never overlap each other or the player's claim; a worker gives up its
  piece when the player reaches it, a seek leaves it out, or fewer connections are wanted. The workers' bookkeeping runs
  one step at a time (the IO dispatcher limited to one), so what they share needs no lock; their downloads run beside it
  (`PieceWriter`, which also reports the bytes each read brings). How many is per host, the link's host before any
  redirect as `redactedHost` gives it, so every Tailscale host shares one `tailnet` entry (`ParallelDownloads`, a
  singleton): one while the viewer has it off (Settings › Playback › Parallel
  downloading) or for a host that refused more this run; the host's best when measured within a week (remembered for
  the process, and on the device through `ParallelDownloadsMemory`, which `:app` binds to `HostConnectionsRepository`);
  else a probe (`ConnectionProbe`, pure) tries 1, 2 and 4 connections for 15 seconds of downloading each, counting only
  the time they are all busy, and keeps the fewest within a tenth of the fastest. A busy answer (429, 503), or a refusal
  while another connection is open, drops the host to one for the run and backs off; a refusal with none other open stops
  every worker, as before. A failure backs off all of them (2 s, doubling to 30 s). While a probe measures,
  `NetworkDiagnostics.measuringConnections` says so, and the player's step down (S4's `StallWatch`) waits: nothing
  settles and stalls don't count until 15 s after. A release is stored under its identity (`ReleaseIdentity`: the add-on's key, file name,
  size, info hash when known; hashed), so a recovered link reads what the expired one downloaded; a bare link under the
  link without its query (hashed too). Players hold the storage buffer while open (`acquire`/`release`): Clear and a
  new budget wait until none is.
- **Requests.** `PlaybackRequest` (plain data in `:core:model`, with `ReleaseIdentity`) carries the link, the add-on's
  request headers, the start position, external subtitles, preferred languages (the audio language picked in the title
  first), the subtitles picked in the title (`pickedSubtitles`), what names the release apart from its link and what the
  start took before prepare (`StartLead`). `:core:data`'s `playbackRequestOf` builds it from a `ChosenStream` and the
  title's `TitleChoices`, the one mapping for the player and the warm-up, so both file a release under one storage key
  (which reads neither the languages nor the subtitles).
  `StreamHeaders` adds the headers to every request to the stream's host only, never to the hosts subtitles come from.
- **Instant start.** Every open of a link, the player's, its read-ahead's and the warm-up's, goes through
  `RedirectingSource` over Media3's HTTP source: once a link has redirected, `RedirectMemory` (in memory, for the
  process, an hour at most, never stored or logged) sends later opens straight to where it led until that fails to open,
  and then the link is opened again, once; the source reports the link as its URI, so Media3's cache index never records
  a redirect's target. An open is logged with its time to headers and its route, by host, when its route for that link changes (`RedirectMemory.routeChanged`), not for every piece. `StartTrace` follows a start
  (prepare, the first open and first byte of the media, tracks, first frame) and, with the request's `StartLead`, makes
  the `StartTimeline` the stats show and logs it in one line; the controller takes a start that sends no byte within
  8 s as a refused link (`AnswerWatch`), for the player's link recovery. `StartWarmer` (`StorageWarmer`, one for the
  process, bound in `PlaybackModule`) gets a start ready in the storage buffer before the player opens it: a dry run of
  the start with the player's extractors (`StartDryRun` over `BundledExtractorsAdapter`; `MediaExtractorCompat` lives in
  `media3-inspector`, which Velvet doesn't have) through `CacheDataSource`, reading the header, the index and about 5 s
  of media from the start position under the release's key; one at a time, waiting while a player is open and stopping
  when one opens unless it runs beside the player (the next episode), and stopping when the player prepares that media.
  Its callers decide what may be warmed (`Release.opensWithoutFetching`, `StartWarmer.keeps`) and how deep
  (`NetworkMonitor.isMetered`: the link, header and index only).
- **Playback capabilities.** `PlaybackCapabilities` (in `:core:model`, so `:core:data` and `:core:addons` stay free of Media3) answers per release trait how this device plays it: a Dolby Vision profile (as Dolby Vision, as its base layer, or not), whether the screen shows Dolby Vision, HDR10+ or HDR10, whether the hardware decodes a codec at a height (software counts up to Full HD), and how many lines the screen shows (`screenHeight`: the short side of its largest mode, so a phone's 1080 × 2400 panel is 1080 and a TV sending 1080p to a 4K panel is 2160). `DevicePlaybackCapabilities` implements it in `:core:playback` from `DolbyVisionFallback.decodersOf`, `HardwareFirstSelector`'s decoders and the display's HDR types and modes, each read the first time it is asked (ranking runs off the main thread) and once for the app (Hilt `@Singleton`); a TV's HDMI changing is ignored. How a Dolby Vision profile plays is one function, `dolbyVisionPlayback`, which asks the player's own route (`DolbyVisionFallback.route`): profile 7 plays as Dolby Vision where a decoder takes profile 8 and libdovi loads (it is converted while it plays), whether libdovi loads being asked only then. Audio is not asked: see the interface. `rankReleases` is the only consumer.
- **Capabilities and display.** `DeviceCapabilitiesReader` probes the display, the codec list and the audio output;
  `FrameRateMatcher` (called by the player screen with its window) asks for the display mode that suits the video
  (`DisplayModeChooser`: its rate, and its resolution when it is taller than the current mode) and restores it on exit.
- **Player screen** (`:feature:player`). The ViewModel owns a controller made by `PlayerControllerFactory` and releases it in
  `onCleared`; one immutable `PlayerUiState` (status, panels, lock, controls, track pickers, stats) comes out as a `StateFlow`, while
  position, buffer and subtitle cues reach the screen through a separate `PlayerLive` so nothing recomposes per frame: the scrub bar
  reads the position in its draw lambda. Phone: landscape, bars hidden and screen kept on, the display held at the video's frame rate through `FrameRateMatcher` only while nothing is drawn over the film and given back to the phone's own rate while anything is (`OverFilm`, which each layer that comes and goes through `Appearing`, the sheet and the picture-in-picture window count themselves into; so the controls draw as fast as other apps' while they are used), tap, double-tap, swipe and pinch gestures (pure
  functions in `Gestures.kt` and `Pinch.kt`; the pinch holds the picture between Fit and Fill through
  `PictureZoom`, which the surface's placement reads while it measures), a lock. TV: the remote's keys are mapped in `TvKeys.kt` and the display is matched to the video's
  frame rate through `FrameRateMatcher`. Subtitles are drawn by `:core:ui`'s `Subtitles` in the viewer's style (`PlayerUiState.subtitleStyle`, from the preferences), the same renderer the style page's preview uses.
- **The phone's player screen** (`ui/phone/`, the Hanji mocks `phone-player` at 915 x 412 dp and `phone-upright` at 412 x 915,
  ADR 0020). `phoneLookOf` decides from the state, in one place, what is over the film: the controls, the moment that holds the
  middle (starting over the title's blurred art, resume, a failed release with the next one ready, "still watching?", no
  sound: a release whose audio can't play here, with Choose another or Keep watching), the up-next card and the credits, and
  the buffer's disc. The controls (`PhoneControls`) stand sideways over light scrims (`PlayerScrims`), the options a row of
  pills (`OptionsBar`, an episode's Episodes and Next as circles), and upright on the black around the film, the options
  five labelled controls (`UprightOptions`); the seek bar is the foundation's `SeekBar` with each time in a `TimePill`
  (`PhoneScrubber`, `SeekReads`). Every control over the film carries its own dark (`overFill`): nothing reads, copies or
  blurs the film. Every menu is on the player's own sheet (ADR 0015, amended 2026-11-28): the screen hosts a `SheetHost` over
  the film, provided as `LocalSheet` (`GlassStyle.SheetOverFilm`, with no backdrop: its solid ground): a panel at the right
  in landscape (`SheetPlacement.Side`), the sheet from the foot upright; `FollowPanel` keeps it showing what
  `PlayerUiState.panel` says (a panel opened from another takes its place with the way back to `panelFrom`, a closed one
  puts it away, a sheet put away by the viewer closes its panel), with Speed, Sources, More, Fit, Sleep, Chapters, the delays,
  About, Subtitles & Audio and Episodes built from the sheet's parts; while one is up the controls step away
  (`PhoneLook.controls`); the controls and the moments fade on `Feels.Fade`; everything that moves comes and goes through
  `Appearing`, faded at an alpha with no offscreen buffer (`fading`, `CompositingStrategy.ModulateAlpha`).
- **The TV's player screen** (`ui/tv/`, the Hanji mock `tv-player` at 960 x 540 dp). Over light scrims the title and its line
  in `PictureText`, and the deck: the chapter's chip (`TvChapterChip`), the seek row (`TvSeekRow`: the `SeekBar` between two
  `TimePill`s) and one row of Hanji's TV buttons (`TvBottomRow`), focus taking the colour of the title's picture
  (`PlayerUiState.art`, `ProvideTitleTint`). The controls fade with no offscreen buffer; the panels (`Panels.kt`) are Hanji's
  surface with `TvListRow`s (room left in their lists for the focused row's ring), and the waits, notes, offers and the failure stand over the deck (`TvOverlays.kt`). A frame of it is
  held to its cost (`PlayerTvFrameCostTest`, `PlayerPhoneFrameCostTest`).
- **Picture-in-picture** (the phone). The app's one activity supports it; the player alone asks for it and gives it back as it
  leaves (`PictureInPictureWindow`, `PictureInPictureEffects`): the top row's button enters it, and going home while the film plays
  does too (`setAutoEnterEnabled` from Android 12, `onUserLeaveHint` before). The window takes the picture's shape, grows from where
  the picture stands, and has three `RemoteAction`s (back 10 s, play or pause, forward 10 s) that a receiver registered for the
  player's life (not exported) hands to the transport. In the window the screen draws the film and its subtitles, scaled with the
  window, and nothing else: no chrome, no moment, no glass and so no copy of the film (`PlayerUiState.pip`, `phoneLookOf`). Back on
  the full screen the controls show; closed, the activity was stopped first (the stop pauses and saves, finishing the save even if
  the screen goes), and the player leaves.
- **Player moments**. Models in `:feature:player` each own part of one `Local` state: `PlayerSession` starts videos (the chosen release, another release after a failure or a placeholder, the next episode, a picked episode) and offers the saved place paused instead of resuming, names what plays for the top row (`headlineOf`) and what the release is (`aboutOf`: badges, file name, size, service and add-on, never the link); `PlaceholderModel` looks at each file opened, as soon as its length is known (`PlayerState.file` and `durationMs`, the pure `isPlaceholder`), and when it is a clip an add-on gave in place of the video, discards it (`PlayerController.discard`), keeps it in `Placeholders` (`:core:data`, in memory, for the process) and has `PlayerSession.beginFound` start the next best release at the place the viewer wanted; `PlayingVideo.placeholder` keeps the saver, the remembered release and up-next away from a clip; `SourcesModel` lists the releases of what plays while the Sources panel is open (`ReleaseFinder.offered`, asked as it opens; a list the viewer has touched stays as it is until it opens again) and plays the one chosen by `SameSecond.swap` (`SwapReason.ByHand`), or from where the film was wanted when what plays is a placeholder; `FailureModel` words a failure in one sentence and keeps the next best release ready (`ReleaseFinder`, which ranks with `rankReleases`); audio that can't play here is worded the same way as `soundNotice` ("No sound: this release's audio (DTS:X) can't play here.", with Choose another), straight from the engine's `unplayableAudio`, and the stats say it too; `UpNextModel` names the next episode as soon as the series' episodes are known (the controls' Next) and finds its release (same `bingeGroup`, else the best) before the credits (the add-on's hint, the container's last credits chapter, else the last 40 s), counts down 10 s and asks "still watching?" after three episodes with no touch; `EpisodesModel`, `TuningModel` (speed per session, picture fit and subtitle delay per title, audio delay, night mode and dialogue boost per device, kept in `PlayerChoicesStore`; and the sleep timer, `SleepTimer`) and `GestureModel`; `PickMemory` remembers for the title the language of an audio track and the subtitles (a language, or off) the viewer picks by hand in the pickers, never what the defaults chose, and `PlayerSession` starts each video of the title with them (the audio language ahead of Settings', the subtitles as `PlaybackRequest.pickedSubtitles`); `SkipModel` offers Skip intro and Skip recap while the playhead is in a part to skip (`mergedSkipWindows`: the chapters named so, `skipWindowsOf`, and for a kind they do not name what `IntroTimingsRepository` says of the episode, asked once for each video beside playback, never skipping by itself; ADR 0018), looking at the playhead twice a second only while there is such a part; `ChapterModel` lists the engine's chapters
for the screens (`ChapterUi`) and follows which one the playhead is in, twice a second only while there are chapters,
and `TransportModel` jumps to a chapter, the next or the previous; `StepDownModel` steps down before a stall (S4): `StallWatch` reads the engine's diagnostics, only while the film plays or waits for data and Settings allows it, and the sustained-speed samples the ViewModel hands on, and when the connection can't keep up `ReleaseFinder.lighterThan` chooses a lighter release (`lighterRelease`), which plays at the same second or is offered as a pill, as Settings says. Both mid-film moves to other media, a refused link's and a step down's, go through `SameSecond`, which marks the second and the tracks and puts them back. `PlaybackAdjustments` reach the engine through `PlayerController.adjust`: the audio delay moves the sink's clock, the subtitle delay the text renderer's, night mode and dialogue boost switch the sink's `SoundShapingProcessor`.
- **MediaSession** (media3-session) lives and dies with the controller; there is no background service.
- **Secrets.** Links and header values never reach a log, an error or the session's metadata.

## Cross-cutting

| Concern | Decision |
| --- | --- |
| DI | Hilt, with KSP. Constructor injection everywhere; one Hilt module per core library that has bindings (`velvet.hilt` convention; pure JVM modules use `hilt-core`). The application provides only the `Logger`, the `@AppVersion` string and the `@TmdbCacheFolder`; `:core:data`'s graph test builds a whole component and fails the build on a missing binding |
| Concurrency | Coroutines and Flow. Dispatchers are injected (`@IoDispatcher`, `@DefaultDispatcher`); no `GlobalScope`; every network call has a timeout |
| Errors | Data sources throw at the edges; repositories map to `Outcome<T>` with typed `DomainError`; ViewModels turn errors into explicit `UiState` states. `CancellationException` is always rethrown |
| Networking | OkHttp 5 + kotlinx.serialization. One client, per-host timeouts, a redacting logger (manifest URLs carry configuration secrets). The client loads the TLS stack when built, so consumers take it lazily (`HttpFetcher` reads it on its IO dispatcher, Coil on its own) and Hilt never builds it on the main thread; likewise the DataStore files are located by DataStore on its IO scope, never while a store is injected |
| Compose stability | The compiler writes a report for each feature's debug build; `checkScreenStability` (in `check`) fails a composable that takes a `...UiState` and is not skippable or has an unstable parameter. `config/compose/stability.conf` declares our immutable model types stable |
| Persistence | Room (non-secret only) for the manifest, catalog and meta caches, the watchlist and watch progress; add-ons are keyed there by `AddonKey` (SHA-256 of the URL), never by URL. Secrets (add-on URLs, AIOStreams login, TMDB token) live only in `:core:datastore`, encrypted with Tink. The non-secret preferences and the recent searches are plain DataStore JSON files |
| Images | Coil 3: one `ImageLoader` on the app's one OkHttp client, with a disk cache, fitted to the device by `ArtworkBudget` (`:core:ui`): half the cores decode at once (at most four), twice the cores read the disk cache or the network, and the memory cache is in two parts, row pictures (15 % of the memory class) and screen-filling ones (two pictures the size of the screen), so a backdrop never pushes a row's posters out. Every request (`artworkRequest`) is decoded for the size it is drawn at and never enlarged (pictures cut to fill their box, logos fitted inside it), kept in memory under that size, and decoded into graphics memory (hardware bitmaps). Only what reads pixels is decoded in software, small, by its own request: Projector's light reads a 7 x 10 copy of a card's picture (`HaloArt`, loaded when the card is first lit), a logo's trimming and darkness, a room's picture and the phone title page's baked hero. A logo's darkness (mean luminance) is read in the decoder from a 128 px copy that is never cached or drawn, and only for logos a hero shows |
| Playback | `PlayerController` interface in `:core:playback`; Velvet's own Media3 ExoPlayer engine (hardware Dolby Vision and HDR, passthrough, FFmpeg audio decoding where the device has no decoder, frame-rate matching, MediaSession; tunneling in phase 3); Dolby Vision profile 7 converted to 8.1 by our own bridge over libdovi; libass and an mpv fallback as our own native modules in phase 4 |
| Logging | `Logger` facade in `:core:common`; no third-party crash or analytics services; secrets never logged |
| Tracing | The tracing facade in `:core:common` names Velvet's work in the system trace: add-on requests and their decoding, the streams read and ranked, the caches, the stores, the artwork, the player's start and the title page's and Home's stages. The app installs the system tracer at start; labels never carry anything of the viewer's (ENGINEERING_STANDARDS.md, "Tracing on a device") |
| Security | Minimal exported components; validated intents; no cleartext traffic except hosts the owner adds; see the security skills |

## Open items

- The TV setup page (a small LAN HTTP server on the TV for pasting links from the phone): library
  choice pending, ADR required.
- Hanji (ADR 0020): the screens move one by one onto the foundation in `:core:designsystem`; until a screen has moved it
  keeps Uta's tokens and components, which go once no screen uses them (the list is in the `velvet-design-system`
  skill). Both papers are dark (ADR 0020, amended 2026-12-08), so the system bars are light-on-dark everywhere.
