import io, os, sys
sys.path.insert(0, os.path.dirname(__file__))
import a_player as P
D = sys.argv[1]
def fr(src, w, h, title):
    return f'<div class="fr" data-w="{w}" data-h="{h}"><iframe src="{src}" width="{w}" height="{h}" title="{title}" loading="lazy" scrolling="no"></iframe></div>'
cards = []
for key, title, desc, _fn in P.PHONE_STATES:
    cards.append(f'<article class="st" id="{key}"><div class="st-h"><h2>{title}</h2><p>{desc}</p></div>{fr(f"p-{key}.html", 915, 412, title + " on a phone")}</article>')
tv = []
for key, title, _fn in P.TV_STATES:
    tv.append(f'<article class="st" id="{key}"><div class="st-h"><h2>{title}</h2></div>{fr(f"p-{key}.html", 960, 540, title)}</article>')
head = io.open(os.path.join(os.path.dirname(__file__), "player_head.html")).read()
tail = io.open(os.path.join(os.path.dirname(__file__), "marquee_tail.html")).read().replace("Next: your notes on any screen. Then I update the design spec and build it into the app, phone first.", "Phase 3 items (up next, sleep timer, speed, picture fit, audio delay, subtitle size and timing) appear in the app only when they are built.")
body = '<section class="grid">' + "".join(cards) + '</section><h2 class="band">On the TV</h2><section class="grid tvg">' + "".join(tv) + "</section>"
io.open(os.path.join(D, "player.html"), "w").write(head + body + tail)
print("ok")
