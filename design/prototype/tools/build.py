"""Builds index.html from src.html by inlining the dataset.

Dataset = real Cinemeta metadata (design/prototype/data/) + accent colours sampled from each
title's artwork (data/palette.json) + logo luminance (dark logos are rendered as white silhouettes).

usage: python3 -I tools/build.py [data-dir]   (default: design/prototype/data)
"""
import json, os, sys, re

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
S = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "data")
META = os.path.join(S, "meta")

palette = json.load(open(os.path.join(S, "palette.json")))
logo_lum = json.load(open(os.path.join(HERE, "logo_luminance.json")))
focal = {  # horizontal focal point of each backdrop, for portrait crops on the phone
    "tt33764258": 40, "tt33043892": 50, "tt5875444": 72, "tt12042730": 30, "tt22084616": 52,
    "tt11280740": 50, "tt16358384": 70, "tt21906238": 50, "tt31510819": 62, "tt17491088": 55,
    "tt37287335": 62, "tt0111161": 40, "tt13210838": 52, "tt9813792": 60, "tt0903747": 60,
    "tt10986410": 72, "tt27995113": 55, "tt21285562": 45, "tt7526136": 30, "tt26598805": 40,
}

def load(i):
    p = os.path.join(META, i + ".json")
    if not os.path.exists(p):
        return None
    return json.load(open(p))["meta"]

def runtime_min(m):
    r = (m.get("runtime") or "").strip()
    mm = re.match(r"(\d+)", r)
    return int(mm.group(1)) if mm else None

ids = ("tt33764258 tt12042730 tt22084616 tt37287335 tt15047880 tt23289160 tt0111161 tt7526136 "
       "tt21285562 tt32261958 tt14173636 tt26657236 tt31510819 tt33043892 tt5875444 tt17491088 "
       "tt27995113 tt13210838 tt10986410 tt9813792 tt21906238 tt26598805 tt0903747 tt11280740 "
       "tt16358384 tt8014982 tt11540908 tt23148340").split()

titles = {}
for i in ids:
    m = load(i)
    if not m:
        continue
    pal = palette.get(i + "-bg") or palette.get(i + "-poster") or {}
    has_bg = os.path.exists(os.path.join(ROOT, "img", i + "-bg.jpg"))
    lum = logo_lum.get(i)
    titles[i] = {
        "id": i,
        "type": m.get("type"),
        "name": m.get("name"),
        "year": m.get("releaseInfo") or m.get("year"),
        "rating": m.get("imdbRating"),
        "runtime": runtime_min(m),
        "genres": (m.get("genres") or [])[:3],
        "plot": m.get("description") or "",
        "cast": (m.get("cast") or [])[:3],
        "director": (m.get("director") or [])[:1],
        "bg": has_bg,
        "logo": lum is not None,
        "logoMono": lum is not None and lum < 0.33,
        "tint": pal.get("accent", "#e8e8ea"),
        "deep": pal.get("deep", "#2a2a2e"),
        "fx": focal.get(i, 50),
    }

def episodes(i, seasons):
    m = load(i)
    out = {}
    for v in m.get("videos") or []:
        s, e = v.get("season"), v.get("episode")
        if s not in seasons:
            continue
        still = os.path.exists(os.path.join(ROOT, "img", f"{i}-s{s}e{e}.jpg"))
        out.setdefault(s, []).append({
            "s": s, "e": e, "name": v.get("name") or v.get("title"),
            "date": (v.get("released") or "")[:10],
            "plot": v.get("overview") or v.get("description") or "",
            "still": still,
        })
    for s in out:
        out[s].sort(key=lambda x: x["e"])
    return out

TODAY = "2026-11-22"
eps = {"tt33043892": episodes("tt33043892", {1, 2})}
for i, t in titles.items():
    if t["type"] != "series" or i in eps:
        continue
    m = load(i)
    vids = [v for v in (m.get("videos") or []) if (v.get("season") or 0) > 0]
    aired = [v for v in vids if (v.get("released") or "9999")[:10] <= TODAY]
    if not aired:
        continue
    cur = max(v["season"] for v in aired)
    want = {cur} | ({cur + 1} if any(v["season"] == cur + 1 for v in vids) else set())
    e = episodes(i, want)
    for s in e:
        for x in e[s]:
            x["plot"] = x["plot"][:160]
    eps[i] = e
def one(i, s, e):
    for v in load(i).get("videos") or []:
        if v.get("season") == s and v.get("episode") == e:
            return {"s": s, "e": e, "name": v.get("name"), "date": (v.get("released") or "")[:10],
                    "plot": v.get("overview") or ""}
cw_eps = {
    "tt5875444": [one("tt5875444", 6, 4), one("tt5875444", 6, 5)],
    "tt11280740": [one("tt11280740", 2, 5)],
    "tt16358384": [one("tt16358384", 4, 6)],
    "tt21906238": [one("tt21906238", 2, 10)],
}

search = {}
for t in ("series", "movie"):
    d = json.load(open(os.path.join(S, f"search_{t}.json")))
    keep = []
    for m in d["metas"]:
        if not m.get("name", "").lower().startswith("dexter"):
            continue
        if not os.path.exists(os.path.join(ROOT, "img", m["id"] + "-poster.webp")):
            continue
        keep.append({"id": m["id"], "name": m["name"], "year": m.get("releaseInfo") or m.get("year"), "type": t})
    search[t] = keep

data = {"titles": titles, "eps": eps, "cwEps": cw_eps, "search": search}
src = open(os.path.join(ROOT, "src.html")).read()
out = src.replace("/*@DATA@*/{}", json.dumps(data, ensure_ascii=False, separators=(",", ":")))
open(os.path.join(ROOT, "index.html"), "w").write(out)
print("index.html", len(out) // 1024, "KB;", len(titles), "titles")

# local preview with the skeleton the Artifact host adds at publish time
open(os.path.join(ROOT, "_preview.html"), "w").write(
    '<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">'
    '<style>:root{padding-top:env(safe-area-inset-top);padding-bottom:env(safe-area-inset-bottom)}body{margin:0}img{max-width:100%}[hidden]{display:none!important}</style>'
    '</head><body>' + out + '</body></html>')
