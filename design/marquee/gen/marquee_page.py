import io, sys, os, json
D = sys.argv[1]
NO_SCROLL = ' scrolling="no"'
screens = [
 ("home", "Home", "The film is the screen: full-bleed key art with its title logo, one white Play, quality badges. What you are watching sits first as landscape stills with time left; catalogs follow as posters without captions.", 412, 915, 960, 540),
 ("detail", "Detail", "Opens on the same art. One action dominates (Resume S2 · E3, with time left); watchlist, trailer and releases sit as round buttons. Seasons are pills; episodes show the still, progress or a watched tick, and a two-line summary.", 412, 915, 960, 540),
 ("streams", "Stream list", "Velvet picks the best release for this screen and says why (Dolby Vision here, Atmos to stereo on the phone, to the receiver on the TV). The rest group by quality with the release name in mono, the facts as chips, Instant or not cached, and the size. An add-on that did not answer gets a Try again.", 412, 915, 960, 540),
 ("search", "Search", "Search finds people as well as titles: a director surfaces his films. The top result is a still with its logo; movies and series follow, and an add-on that cannot search says so. On TV a key grid sits beside the results.", 412, 915, 960, 540),
 ("library", "Library", "Watchlist, Continue and Watched as pills with counts. Posters carry only what matters: a New episode tag, progress, or a watched tick.", 412, 915, 960, 540),
 ("settings", "Settings", "Grouped lists on solid cards: add-ons with their state (AIOStreams connected), playback choices in plain words, toggles where there are two states. On TV the groups become a list on the left.", 412, 915, 960, 540),
 ("player", "Player", "Controls float on a shade over the picture, never on glass. Time played and time left, a scrub bar with the buffer, audio and subtitle choices named in full, Releases to switch mid-film, and when it will end.", 915, 412, 960, 540),
]
def frame(src, w, h, title):
    extra = "" if h > w else NO_SCROLL
    return f'<div class="fr" data-w="{w}" data-h="{h}"><iframe src="{src}" width="{w}" height="{h}" title="{title}" loading="lazy"{extra}></iframe></div>'
secs = []
for key, name, desc, pw, ph, tw, th in screens:
    cols = f"minmax(0,{pw}fr) minmax(0,{tw}fr)"
    kind = " · landscape" if pw > ph else " · scrolls"
    secs.append(f"""
  <section class="scr" id="{key}">
    <div class="sh"><h2>{name}</h2><p>{desc}</p></div>
    <div class="frames" style="grid-template-columns:{cols}">
      <div>{frame(f"m-{key}-phone.html", pw, ph, name + " on a phone")}<div class="cap">Phone{kind}</div></div>
      <div>{frame(f"m-{key}-tv.html", tw, th, name + " on a TV")}<div class="cap">TV · focus shown by size and shadow</div></div>
    </div>
  </section>""")
head = io.open(os.path.join(os.path.dirname(__file__), "marquee_head.html")).read()
tail = io.open(os.path.join(os.path.dirname(__file__), "marquee_tail.html")).read()
io.open(D + "/marquee.html", "w").write(head + "".join(secs) + tail)
files = [f for f in sorted(os.listdir(D)) if f.startswith("m-") and f.endswith(".html")]
imgs = ["img/" + f for f in sorted(os.listdir(D + "/img"))] if os.path.isdir(D + "/img") else []
print(json.dumps([{"path": p} for p in files + imgs]))
