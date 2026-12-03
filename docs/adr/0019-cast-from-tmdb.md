# 0019 Cast and person pages from TMDB

Status: Accepted (2026-12-03). The owner chose TMDB as the source, with their own free account.

## Context
The owner wants to see who is in a film, with photos, and to open a person and see what else they were in. Add-ons do
not give this: Cinemeta sends a few names, with no photos, no characters and no person behind a name.

TMDB (themoviedb.org) has all of it, is free for personal use, and can be asked by IMDb id, which is what Velvet's
titles go by.

## Decision

**What is asked, and when**

| When | Calls |
| --- | --- |
| A token is saved in Settings | `authentication` |
| A title page opens | `find/{imdb id}`, then `movie/{id}/credits` or `tv/{id}/aggregate_credits` |
| The player's Cast panel opens | `find/{imdb id}`, then the film's credits or `tv/{id}/season/{s}/episode/{e}/credits` |
| A person's page opens | `person/{id}` with `combined_credits` |
| A poster on a person's page is tapped | `movie/{id}/external_ids` or `tv/{id}/external_ids` |

Nothing else is asked, and nothing at all without a token. Pictures come from `image.tmdb.org` through Coil, at 185 px
(cast), 632 px tall (a person's page) and 342 px (posters).

**Two hosts.** The documented one, `api.themoviedb.org`, is asked first. `api.tmdb.org` is asked only when the first
can't be reached: refused, reset, timed out, or its name not found. Any HTTP answer is final. A bad certificate is
final too, as something that isn't TMDB answered. The host that answered is asked first until the app closes, or until
it can't be reached either (`TmdbHosts`).

What was seen from the owner's Mac, asking each host for `/3/configuration` without a token (401 is the right answer):

| When (2026-12-03) | `api.themoviedb.org` | `api.tmdb.org` |
| --- | --- | --- |
| 00:40 | reset, 1 of 1 | 401, 1 of 1 |
| 07:47 | 401 once, reset twice, of 3 | 401, 3 of 3 |
| 07:49, IPv4 | 401 on 7 of 15, no answer on 8 | 401, 15 of 15 |
| 07:49, IPv6 | 401 on 11 of 15, no answer on 4 | 401, 15 of 15 |

So the documented host is not blocked there, but it often fails. TMDB does not document the second host. Its
certificate is `*.tmdb.org`, the domain TMDB serves its pictures from. It may go away; then only the first is left.

Each host's answers are kept apart, so one answer may be asked for twice in the seven days.

**The token**
- It is TMDB's **API Read Access Token**, which TMDB takes in the `Authorization` header. TMDB takes its other, shorter
  **API key** only in the URL, and Velvet never puts a secret in a URL. Settings says so when the short one is pasted.
- It is kept as an add-on's link is: `TmdbToken` prints nothing, and it is stored only in `tmdb_token.enc`, encrypted
  with Tink under the same Keystore key.
- TMDB is asked whether it takes the token before it is stored.
- It never reaches a screen's state, the saved state, a log line or the answers kept on the device.
- It is in a backup as add-on links are: only inside the locked payload (the optional part `tmdb`, version 1). A backup
  made before this says nothing about a token, and restoring it leaves the token alone. A later one always says: it
  brings its token, or removes the one on the device when it was made without one.
- Redirects are not followed, so it goes to TMDB alone.

**Answers are kept seven days**, at most 10 MB, in the app's cache folder (OkHttp's own cache, on the TMDB client
only). TMDB allows six months. No Room change. `Vary` is taken off every answer: OkHttp writes the request headers it
names beside an answer, and TMDB could name `Authorization`. Removing the token empties the cache.

**No token, no cast.** The title page shows the names the add-on gives, as before (with the Cast row showing, its
"Starring" line steps aside); the player's More has no Cast row;
Settings' "Cast and crew" row says what the token is for.

**A person's films and shows** are the ones they act in, most popular first. Talk shows, the news and appearing as
themself are left out unless there is nothing else: they are so popular that they would fill the first lines.

**The player lists the cast and opens no page.** A person's page would have to open over a paused player, and the
player is built to be the page on top:
- After the app is killed and restored, a player with no release goes "back". That would close the person's page.
- Closing the picture-in-picture window goes "back" too, with the same result.
- It hides the system bars, keeps the screen on and keeps its own brightness for as long as it exists, so the page over it
  would show like that.
- From a person, a viewer can start another film. That would leave two players, each with its own decoder.

Each can be solved in the player's route and the navigator, and needs trying on a device. That is work of its own.

**It is called "Cast".** TMDB does not know who is in a scene, so no words suggest that Velvet does.

## Not used for
Titles, descriptions, artwork, search, catalogs, ratings or recommendations: those stay with the add-ons. No TMDB
account is signed in to, and nothing is written to TMDB.

## Terms
- Personal, non-commercial use, with the owner's own account.
- Settings › Open-source licences carries TMDB's sentence: "This product uses the TMDB API but is not endorsed or
  certified by TMDB."
- TMDB's logo stands under that sentence, 10 dp tall, smaller than Velvet's own mark (28 dp on Home). It is TMDB's
  "short" logo from https://www.themoviedb.org/about/logos-attribution, fetched on 2026-12-03, unmodified: the file's
  one path and its gradient (`TmdbLogo`; a test holds the path to the file's). TMDB's terms ask that the logo
  identifies the use of its data and is less prominent than the app's own; its FAQ asks that it isn't recoloured,
  stretched, flipped or rotated.
- Kept answers are deleted when the token is removed in Settings, as the terms ask when use ends.

## Consequences
- TMDB learns which titles' pages are opened, from which network address, and that it is the owner's account. Removing
  the token ends that.
- An outage or a block costs the cast alone. The title page falls back to the add-on's names.
- A title with no IMDb id, such as some anime add-ons', has no cast. A film on a person's page with no IMDb id can't be
  opened, and says so.
