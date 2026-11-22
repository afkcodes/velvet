# Velvet samples (development add-on)

A static Stremio add-on that lets Velvet be tested end to end on a real device without a debrid account
or the home server. Its catalog lists three titles that Cinemeta knows (so Detail shows real artwork), and
its streams point at openly licensed Blender films on download.blender.org:

| Title | Stream | Tests |
| --- | --- | --- |
| Sintel (tt1727587) | 1080p MKV, H.264, AC-3, 1.2 GB | MKV, embedded subtitle tracks, seeking a large file |
| Tears of Steel (tt2285752) | 720p MOV, 372 MB, English and Spanish SRT | MOV, external subtitles from the add-on |
| Big Buck Bunny (tt1254207) | a link that returns 404 | the player's "source unavailable" error |

Run `tools/dev-addon/serve.sh [adb-serial]`, then add `http://127.0.0.1:7070/manifest.json` in Velvet's
setup (with Cinemeta for the artwork). `adb reverse` carries the traffic, and only debug builds allow
cleartext, and only to 127.0.0.1 and localhost (`app/src/debug/res/xml/network_security_config.xml`).
Release builds never reach it. The Blender films are © Blender Foundation, licensed CC BY.
