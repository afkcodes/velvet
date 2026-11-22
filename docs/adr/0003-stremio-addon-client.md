# 0003 The app speaks the Stremio add-on protocol itself

Status: Accepted (2026-11-22)

## Context
AIOStreams is itself a Stremio add-on, so the app needs a protocol client anyway. Catalogs, metadata
and subtitles may come from other add-ons (Cinemeta, Kitsu, OpenSubtitles).

## Decision
`:core:addons` implements manifest, catalog, meta, stream and subtitles calls with manifest-based
routing (resources, types, idPrefixes), parallel requests with per-add-on timeouts, meta from the
first add-on in order that answers, AIOStreams streams first. AIOStreams' Search API
(`/api/v1/search`) adds structured details (resolution, codecs, HDR, audio, size, cached).
`behaviorHints.bingeGroup` drives "same release" auto-next. Raw `infoHash` streams from add-ons
outside AIOStreams are hidden; torrent add-ons belong inside AIOStreams with Service Wrap.

## Consequences
- The client is pure JVM and fully unit-tested with recorded fixtures.
- No Stremio account or Stremio servers are used.
