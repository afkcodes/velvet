# 0018 Intro and recap timings from TheIntroDB

Status: Accepted (2026-11-24). Closes [#34](https://github.com/afkcodes/velvet/issues/34). Adds to the skip pill of #36,
which reads the file's own chapters.

## Context
Skip intro and skip recap came only from a file's chapters. Most releases have none, so nothing showed. Three sources
were weighed: a community timing database keyed by the episode's id, an add-on that answers with timings, and detecting
the intro on the device (audio fingerprints across a season). The first needs no server of ours (there is none), no
model and no work on the device, and it is what other players do. Detection is a research project; an add-on that
answers with timings does not exist in the add-on protocol, and AIOStreams has none.

Velvet's ids are IMDb (`tt…:season:episode`), and `api.themoviedb.org` is blocked on the owner's network, so a source
that needs a TMDB id is usable only if it takes IMDb ids too. All three databases below do.

## Research (2026-11-24, from the Mac)
Each was tried on 12 popular series, S1E1, S1E3 and S2E2 (36 episodes): Severance, The Last of Us, Breaking Bad, The
Bear, Stranger Things, Game of Thrones, Friends, The Office, and four Indian series (Sacred Games, Mirzapur, Panchayat,
The Family Man). "Intro" counts episodes with an intro timing.

| | TheIntroDB | IntroDB | SkipDB |
| --- | --- | --- | --- |
| Read | `GET https://api.theintrodb.org/v4/media?imdb_id=tt…&season=&episode=` (v2 and v3 are frozen) | `GET https://api.introdb.app/segments?imdb_id=tt…&season=&episode=` | `GET https://api.skipdb.tv/api/segments?imdb_id=tt…&season=&episode=` |
| Takes IMDb ids | yes, resolved on its side (its own key is TVDB; TMDB also accepted) | yes (its key) | yes (its key) |
| Key for reads | none (an optional end-user key only shows one's own pending submissions) | none | none |
| Rate limit | 30 requests per 10 s, 5,000 a day (sent as `x-ratelimit-*` and `x-usagelimit-*` headers) | not stated | "sensible", not stated |
| Segments | intro, recap, credits, preview | intro, recap, outro, post-credits | intro, recap, outro, preview |
| Terms | MIT-licensed clients, public API with official Jellyfin, Emby, Kodi and Stremio clients; no terms page for the API found | terms at `/docs/terms`, reads anonymous | data ODbL 1.0 with reciprocity ("unless you have explicit permission"), code AGPL |
| Coverage of the 36 episodes | intro 31, recap 6 (one is an empty `0 to 0`) | intro 22 | intro 23 |
| Indian series (12 episodes) | intro 11 | intro 3 (The Family Man only) | intro 0 |
| Reachable | from the Mac; the phone's check is in the PR | yes | yes |

TheIntroDB has the most coverage by a wide margin, and the only one with any for Sacred Games, Mirzapur and Panchayat.
Merging two sources would add at most a handful of episodes (The Bear S1E3 and S2E2, which only the others have) for a
second request, a second privacy surface and a second set of terms; it is not worth it now.

## Decision
- **Source: TheIntroDB, alone.** Reads need no key, no account and no cookie.
- **A lookup sends** the IMDb id, the season and the episode number, over HTTPS (`IntroTimingsClient` in
  `:core:network`). The request carries the User-Agent `Velvet` (the app's name, no version, no device) and nothing
  else: no cookies (OkHttp keeps none), no account, no key. The log line holds the host and the status, as for every call.
- **The lookup runs beside playback.** `PlayerSession` never waits for it. `IntroTimingsRepository.timings(videoId)`
  (`:core:data`) gives up after 3 s and answers "none" on any failure, for a movie, for an id that is not IMDb's, and
  while the setting is off. It does not ask while it holds a fresh answer.
- **Cache: `IntroTimingsStore`** (DataStore JSON `intro_timings.json`, keyed `imdbId:season:episode`, the newest 300
  episodes; no Room change). An answer with timings is trusted for 7 days; "none" (the series unknown to the
  database, or no intro and recap timed) for 1 day, since someone may have added them; a failure is not stored, and an
  answer up to 30 days old stands in while the database cannot be reached.
- **What is read:** the first intro and the first recap the service lists (the one most submissions agree on). A part
  with no start starts at 0; a part with no end ends with the video; one that is empty or ends before it starts, such as
  the recap `0 to 0` the service sends when it knows an episode has none, is dropped. Credits are not read: up-next
  has its own rules.
- **Merging (`mergedSkipWindows`):** the file's own chapters win. For each kind the chapters name (intro, recap), the
  database's part is ignored; it fills only a kind the chapters do not name. A part beyond the end of this video is dropped.
- **The viewer decides.** Online timings show the same pill, "Skip intro" or "Skip recap", and are never skipped by
  themselves: another release's cut may start a few seconds off.
- **Settings › Playback › "Find intro timings online"**, on by default, "Asks TheIntroDB by the episode's IMDb id".
  Stored with the other playback choices, and in the backup as the optional field `PreferencesJson.findIntroTimings`
  (version stays 1; a backup made before it restores it on).

## Consequences
- The service learns that some IP asked about some episode of some series, at the moment it is played, the same as
  every add-on the viewer has installed learns. The setting turns it off for good.
- The service is a community project with no stated terms for the API and no promise to stay; the lookup is optional
  and silent, so a change or an outage costs only the pill for files without chapters. Moving to v5, or to another
  source, touches `IntroTimingsClient` only.
- The rate limit (30 per 10 s) is far above one lookup per episode played, which the cache reduces further.
