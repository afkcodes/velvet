# Marquee mockups (DESIGN.md v0.19)

The approved design for every screen, on phone (412 dp) and TV (960 x 540 dp). Published at
https://claude.ai/artifact/ARXkBAvTMzVjdqZprv3uPc.

- `marquee.html`: every screen side by side; `m-<screen>-phone.html` and `m-<screen>-tv.html` are
  each screen at its true size. Run `./fetch-art.sh` once to download the Cinemeta artwork they use.
- `gen/`: the Python that writes those files. The CSS in `gen/style_a.py` (Home), `gen/a_kit.py`
  (shared parts), `gen/a_detail.py` (Detail, Streams) and `gen/a_more.py` (Search, Library,
  Settings, Player) is the source of every value: sizes, colours, radii, spacing. Rebuild with
  `python3 -I gen/build_a.py .` and `python3 -I gen/marquee_page.py .`.

The player in every state (controls, audio and subtitles, more, releases, playback info, resume,
buffering, error, locked, up next; phone landscape 915 x 412 and TV) is `player.html` and `p-*.html`,
published at https://claude.ai/artifact/H5W2xt3uup7MyxuA6hnVoP; values in `gen/a_player.py`. Rebuild
with `python3 -I gen/build_player.py .` and `python3 -I gen/player_page.py .`.

CSS px here are dp in the app (phone 412 dp wide; TV 960 x 540 dp).
