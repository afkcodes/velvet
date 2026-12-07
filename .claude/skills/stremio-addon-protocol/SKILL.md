---
name: stremio-addon-protocol
description: How Velvet talks to Stremio add-ons and AIOStreams - manifest fetch and routing (resources, types, idPrefixes), catalog/meta/stream/subtitles URLs and extra args, stream object fields and behaviorHints, ranking and grouping into quality tiers, the AIOStreams Search API, bingeGroup auto-next, secret handling for manifest URLs, and testing with recorded fixtures. Use when working in :core:addons, :core:network, StreamRepository/CatalogRepository, ReleasePicker, the title page's sources, or anything that parses add-on responses.
---

# Stremio add-on protocol in Velvet

Code lives in `:core:addons` (pure JVM, OkHttp + kotlinx.serialization) and is used by
repositories in `:core:data`. Decision record: `docs/adr/0003-stremio-addon-client.md`.

## Add-ons and manifests

- An add-on is a base URL ending in `/manifest.json`. The base (everything before
  `/manifest.json`) usually **embeds configuration and credentials** (AIOStreams encodes the user's
  config in the path). Treat the whole URL as a secret: store encrypted, log only the host
  (`redact(url)` in `:core:network`), never put it in screenshots, crash text or test fixtures.
- Manifest fields used: `id`, `version`, `name`, `resources`, `types`, `idPrefixes`, `catalogs`
  (`type`, `id`, `name`, `extra` with `name`, `isRequired`, `options`), `behaviorHints`
  (`configurable`, `configurationRequired`).
- `resources` items are either a string (`"stream"`) or an object
  (`{ "name": "stream", "types": ["movie","series"], "idPrefixes": ["tt"] }`) that overrides the
  manifest-level `types` and `idPrefixes`. Parse both shapes.
- Cache manifests in Room; refresh on app start and when the user opens Add-ons.

## Routing

For a request `(resource, type, id)`, an add-on is eligible when it lists the resource, the type
is in that resource's `types` (or the manifest's), and the id starts with one of its `idPrefixes`
(or it declares none). User order decides priority.

| Resource | Rule |
| --- | --- |
| catalog | Only the add-on and catalog id the row was configured with |
| meta | First eligible add-on in order that returns a meta; Cinemeta for `tt` ids by default |
| stream | All eligible add-ons in parallel; AIOStreams results first, others below |
| subtitles | All eligible add-ons in parallel, merged by language |

## URLs

```
{base}/catalog/{type}/{catalogId}.json
{base}/catalog/{type}/{catalogId}/{extra}.json        extra = search=dune&skip=100 (URL-encoded values, joined by &)
{base}/meta/{type}/{id}.json
{base}/stream/{type}/{videoId}.json                     movie: tt1160419   episode: tt0903747:1:1
{base}/subtitles/{type}/{videoId}/{extra}.json          extra = videoHash=…&videoSize=…&filename=…
```

Responses: `{ metas: [...] }`, `{ meta: {...} }`, `{ streams: [...] }`, `{ subtitles: [...] }`,
optionally with `cacheMaxAge`, `staleRevalidate`, `staleError` (seconds) which set Room cache
freshness.

A `meta` is kept as `MetaJson`: the add-on's object cut to the members `MetaDto` reads (nothing
else, so no add-on link or stream is cached), stored as text. Read it in two depths: `summary()`
for cards and heroes steps over `videos` with `JsonSpans` (a series' episodes are the bulk of its
detail: never decode them for Home), `detail()` for the title page reads all of it. A member
`MetaDto` starts reading must be added to the kept list in `MetaReading.kt`, or it is dropped.

## Stream objects

Exactly one source field: `url` (HTTP, playable), `infoHash` (+ `fileIdx`, `sources`: raw
torrent), `ytId`, or `externalUrl` (opens elsewhere). Plus `name`, `title`/`description`,
`subtitles`, and `behaviorHints`:

| Hint | Use |
| --- | --- |
| `bingeGroup` | Same-release identity for auto-next |
| `filename`, `videoSize`, `videoHash` | Display, subtitle matching, and size when the Search API is absent |
| `proxyHeaders.request` / `.response` | Headers the player must send; pass to `PlaybackRequest` |
| `notWebReady` | Ignore (we are native) |
| `countryWhitelist` | Hide when the device country isn't listed |

Velvet plays `url` streams only. Hide `infoHash` streams from add-ons outside AIOStreams (torrent
add-ons belong inside AIOStreams with Service Wrap); show `externalUrl` as "Open in…" only.

## AIOStreams specifics

- Its streams arrive already filtered, sorted and de-duplicated by the owner's AIOStreams config.
  **Keep its order** within its section; don't re-sort by our own rules.
- The **Search API** (`GET {aiostreamsBase}/api/v1/search?type=…&id=…`, Basic auth with the user
  UUID and password) returns structured fields: resolution, quality, encode, visual tags (DV, HDR10,
  HDR10+), audio tags (Atmos, TrueHD, DTS-HD), size, bitrate, seeders, service, cached, indexer,
  release group. Prefer it; fall back to parsing `name`/`description` text with tested regexes only
  when it fails.
- Progress sync uses AIOStreams' Jellyfin-compatible media server (watch state both ways), which can
  forward plays to Trakt.

## Ranking, tiers and device fit

- One order of a video's releases: `rankReleases` in `:core:addons` (`StreamResults.ranked` in
  `:core:data`). A stated size too small to be a video of that runtime goes last of all
  (`isTooSmallFor`). Then ready to play first, then unknown, then not cached; then whether it plays
  here (`fitOf`); then those that state a size before those that state none; then, for a title the
  viewer watches in a language they picked by hand that isn't
  Settings' (`Viewing.titleLanguage`), the releases that name it (`SpokenLanguage`; never one that
  may need a download); then the viewer's preferred quality (`distanceFrom`); then the add-ons' order
  and each add-on's own (AIOStreams' sort stands). Once the connection's usual speed is known
  (`ConnectionSpeedRepository`, read with the runtime through `ViewingLoader` into a `Viewing`), the
  order is fitted to it (`ConnectionOrder.kt`): a release fits when its bitrate (`bitrateOf`: the
  Search API's, else size over runtime) is at most 75 % of the speed, and speed never lowers quality
  beyond what the device can show and the connection forces. Speed never moves a release across
  readiness, so a known uncached release is never picked over a ready one for being smaller, and
  never puts one that states no size before one that does. When
  nothing says whether a release is ready but its add-on plays through a debrid service (another of
  its releases, or the Search API, names one; Easynews streams every file, so it doesn't count), speed
  never reorders those releases (`Described.mayNeedDownload`): such add-ons list the ready ones
  first, and moving a smaller one ahead could start one the service must download first, which
  doesn't play. A plain add-on's releases, whose readiness is unknown too, are fitted as any.
  Every Play button starts the first through `ReleasePicker` (`:core:data`), the title page's
  sources show the same list (its first row is the pick by construction), and a failed release
  falls to the next. Never re-rank in a feature. There is no separate stream list. Stepping down mid-film
  (S4) chooses with `lighterRelease`, S1's `FitOrder` kept around the release playing; it never takes
  a release that isn't known ready from a debrid add-on.
- Each stream's words are read once (`StreamReader`): every snapshot of one `StreamRepository.streams`
  request carries the same reader, and `StreamResults.ranked`, `.summary` and `lighterRelease` use it, so
  a new answer costs only its own streams. The repository reads each answer ahead on every core
  (`readAhead`) before its snapshot goes out. Rank and sum up through `StreamResults`, never with a fresh
  reader per snapshot; a new regex goes into the one reading (`readingOf`), not into a ranking step, and
  behind a screen (`Screened`: text every match must contain, never two letters one character can stand
  for when case is folded) that `ScreenedTest` holds to the expression. A pattern never repeats a group
  without a bound (signs side by side are read up to 6), every search of a text uses one matcher
  (`Screened.findAll`: Kotlin's `findAll` makes one per match, and each copies the text into ICU on
  Android), and reading reads at most a stream's first 2 KB and last 512 characters of description
  (`forReading`); `ReadingScaleTest` holds every search to linear time on hard 16 KB texts. A pattern
  or table of reading is a part (`by part("name") { … }`, built on first use and traced as
  `streams.init part=name`), never a plain top-level value: `warmUpReading`, run by `ReadingWarmUp`
  after Home's first content, builds every part, and `ReadingWarmUpTest` fails on a pattern built as its
  file loads. Large answers (3 add-ons x 400
  streams) cost about 18 ms per 1,000 streams on one JVM thread for the title page's rankings, about a
  third of that read ahead on 4 (`RankingCostTest`, report in `core/addons/build/reports/ranking-cost.txt`);
  the golden file `fixtures/golden-ranking.txt` pins the order, Play's pick, the summary and the step down.
- Some links open a short placeholder clip ("not available", "downloading") instead of the video.
  `isPlaceholder` (`:core:addons`) tells one once the file is open, only by strong signs, so that a
  real video is never taken for one. The player leaves it for the next release, and `Placeholders`
  (`:core:data`, in memory) keeps anything that picks by itself from picking it again.
- A row that says nothing about its cache reads "From <add-on>", with no glyph.
- Cached or not, the service, size and file name come from the Search API, else the add-ons'
  conventions: `availabilityOf`, `sizeOf` ("💾 24.6 GB"), `releaseNameOf`. Never from the link.
- Cache signs (`CacheSigns.kt`) are one vocabulary, not a regex per add-on: a service by its code or
  name, and signs beside it (`+`, ⚡, ⏳, ⬇️, ❌, 🎫, 🎟️; "Instant", "Cached", "Ready", "Download",
  "Uncached", "Not Ready"), written with or without brackets, emoji style or text style. The forms in
  the wild, all recorded in `fixtures/aiostreams-formatted-streams.json` and
  `fixtures/debrid-addons-streams.json`:

  | Add-on | Ready | Must fetch first |
  | --- | --- | --- |
  | Torrentio, KnightCrawler, Peerflix; AIOStreams' Torrentio layout | `[TB+] Torrentio` | `[TB download] Torrentio` |
  | Comet | `[TB⚡] Comet 1080p` | `[TB⬇️] Comet 1080p` |
  | MediaFusion | `MediaFusion 🧲 TRB ⚡️ 1080P` | `MediaFusion 🧲 TRB ⏳ 1080P` |
  | StremThru Torz; Jackettio | `⚡️ [TB]`; `[TB+] Jackettio` | `[TB]` (bare) |
  | AIOStreams Google Drive (default), Light Google Drive | `[TB⚡]`, `[TB☁️⚡]` | `[TB⏳]`, `[TB☁️⏳]` |
  | AIOStreams TorBox layout | `Torrentio (Instant TB) (2160p)` | `Torrentio (TB) (2160p)` |
  | AIOStreams Prism (Debrid starter template), in the description | `⚡Ready (TB)` | `❌ Not Ready (TB)` |
  | AIOStreams Minimalistic Google Drive, Tamtaro (no service) | `✨ 4K 🎫`, `4K ⚡` | `🧿1080p 🎟️`, `4K ⏳` |

  Only where the sign can't be part of a release's name: a code only in a tag or right before an
  emoji sign ("TB" is terabytes, "DL" ends "WEB-DL", "EN" is English); a word only beside a service
  ("Instant Family" is a film); an emoji alone only in the stream's name; "+" only by a code in a
  tag ("Easynews+" is an add-on). A bare code tag in the name is not ready; in the description it
  says nothing. Never ☁️ (AIOStreams' library, others' not ready) or 🚀 (AIOStreams' 1080p). A new
  form goes into the vocabulary with its recorded string, not a new regex.
- Group into tiers in the ViewModel's mapper, not in the UI: Reference (2160p remux / DV / lossless
  audio), 4K, 1080p, Smaller. Within a tier keep the add-on order.
- Annotate each release with `DeviceCapabilities` from `:core:playback`: will this device play DV
  P7 (converted), passthrough TrueHD Atmos, or fall back to DTS core / HDR10? Show it on the row.
- Uncached debrid results are `warn` ("Download first").
- A release that needs more than the connection's full speed says so under its status line: "May
  stall: needs about 60 Mb/s, this connection gives about 25" (`SourceStall`); one within the speed
  but without the 75 % headroom is only ranked later, with no line.

## Auto-next

Before the credits, resolve the next episode's streams and pick the one whose
`behaviorHints.bingeGroup` equals the current stream's. No match: open the picker at the end
instead of guessing. Never auto-play a different release silently.

## Requests

- One OkHttp client; per-add-on timeout (default 8 s for streams, 5 s for catalogs and meta).
- Parallel with `coroutineScope { addons.map { async { withTimeoutOrNull(…) { fetch(it) } } } }`;
  emit partial results as they arrive; an add-on that fails shows as "No answer from X" without
  blocking others.
- Errors map to `DomainError` (`Timeout`, `Network`, `Http(code)`, `Parse`, `Unauthorized`).

## Tests

- Recorded, **scrubbed** JSON fixtures in `core/addons/src/test/resources/fixtures/` (manifest
  variants, catalog page, meta with episodes, streams from AIOStreams and Torrentio-style text,
  Search API response). Scrub every config path, token and hash before committing.
- MockWebServer for URL building, timeouts, partial failure and header handling.
- Required cases: both `resources` shapes; idPrefix routing; extra-args encoding; episode ids;
  bingeGroup match and no-match; `infoHash` filtering; Search API failure fallback; redaction.
