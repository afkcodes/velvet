# 0002 AIOStreams on the home server is the only backend

Status: Accepted (2026-11-22)

## Context
AIOStreams already merges, filters, sorts and de-duplicates results from Usenet, indexers, Easynews,
TorBox and torrent add-ons. Usenet video passes through whichever machine runs it (a 4K remux is
40–70 GB), so a VPS would burn its traffic allowance. Indian ISPs block some torrent and metadata
sites (seen: nyaa.si, TorrentGalaxy, api.themoviedb.org).

## Decision
- No custom server. AIOStreams v2.38.1 (pinned) runs in Docker on the owner's home server
  (Ubuntu Server 24.04 LTS), reached over Tailscale with `tailscale serve` HTTPS.
- Blocked lookups go through gluetun (ProtonVPN, WireGuard, Singapore) via AIOStreams'
  `ADDON_PROXY` / `ADDON_PROXY_CONFIG`; video never does.
- Watch progress syncs through AIOStreams' built-in Jellyfin-compatible server.
- Files: `infra/` (compose, env examples, `netcheck.py`, README).

## Consequences
- Away from home, Usenet is limited by home upload; the app ranks TorBox and Easynews first then.
- The VPS is no longer needed.
- Stream filters and sorting are configured in AIOStreams, not duplicated in the app.
