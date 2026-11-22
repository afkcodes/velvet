import io, os, sys
sys.path.insert(0, os.path.dirname(__file__))
import style_a, a_detail, a_more
OUT = sys.argv[1]
screens = {
    "home": (style_a.phone, style_a.tv), "detail": (a_detail.detail_phone, a_detail.detail_tv),
    "streams": (a_detail.streams_phone, a_detail.streams_tv), "search": (a_more.search_phone, a_more.search_tv),
    "library": (a_more.library_phone, a_more.library_tv), "settings": (a_more.settings_phone, a_more.settings_tv),
    "player": (a_more.player_phone, a_more.player_tv),
}
for name, (ph, tv) in screens.items():
    io.open(os.path.join(OUT, f"m-{name}-phone.html"), "w").write(ph())
    io.open(os.path.join(OUT, f"m-{name}-tv.html"), "w").write(tv())
print("built", len(screens) * 2)
