"""Marquee: Search, Library, Settings and the player on phone and TV."""
from a_kit import *

# ---- Search: a query that finds a director and his films ----------------------------------------
SEARCH_PHONE_CSS = PHONE_KIT + """
.field{margin:16px 24px 0;height:50px;border-radius:12px;background:var(--card);display:flex;align-items:center;gap:10px;padding:0 14px;color:var(--fg3);font-size:16px}
.field .q{color:var(--fg);flex:1}
.field .q i{display:inline-block;width:2px;height:20px;background:var(--fg);vertical-align:-4px;margin-left:1px}
.person{display:flex;gap:14px;align-items:center;padding:18px 24px 0}
.person .av{width:52px;height:52px;border-radius:26px;background:var(--card);display:grid;place-items:center;font-weight:600;font-size:17px;color:var(--fg2)}
.person b{display:block;font-size:16px;font-weight:600}
.person span{font-size:13px;color:var(--fg2)}
.top{position:relative;margin:0 24px;height:196px;border-radius:14px;overflow:hidden}
.top img.a{width:100%;height:100%;object-fit:cover;object-position:50% 25%}
.top:after{content:"";position:absolute;inset:0;background:linear-gradient(0deg,rgba(0,0,0,.85),rgba(0,0,0,0) 60%)}
.top .in{position:absolute;left:16px;right:16px;bottom:14px;z-index:1;display:flex;justify-content:space-between;align-items:flex-end}
.top .in img{width:150px;height:50px;object-fit:contain;object-position:left bottom}
.top .in span{font-size:12.5px;color:var(--fg2)}
.grid{display:grid;grid-template-columns:repeat(3,1fr);gap:12px;padding:0 24px}
.grid img{width:100%;aspect-ratio:2/3;object-fit:cover;border-radius:10px}
.grid p{font-size:12.5px;color:var(--fg2);margin-top:6px}
.none{margin:0 24px;font-size:13px;color:var(--fg3)}
"""

def search_phone():
    films = [("dune", "2024"), ("br2049", "2017"), ("arrival", "2016")]
    grid = "".join(f'<div><img src="{poster(k)}" alt="{NAMES[k]}"><p>{y}</p></div>' for k, y in films)
    body = f"""
{STATUS}
<h1 class="page-title">Search</h1>
<div class="field">{icon('search',20)}<span class="q">denis villeneuve<i></i></span>{icon('x',18)}</div>
<div class="person"><span class="av">DV</span><div><b>Denis Villeneuve</b><span>Director · 11 titles on Cinemeta</span></div></div>
<section><div class="sh"><h2>Top result</h2></div><div class="top"><img class="a" src="{bg('dune')}" alt=""><div class="in"><img src="{logo('dune')}" alt="Dune: Part Two"><span>Movie · 2024</span></div></div></section>
<section><div class="sh"><h2>Movies</h2><a>See all 11{icon('chev',16)}</a></div><div class="grid">{grid}</div></section>
<section><div class="sh"><h2>Series</h2></div><p class="none">No series match. Velvet samples has no search.</p></section>
{nav('Search')}
"""
    return page("Velvet A search phone", FONTS, SEARCH_PHONE_CSS, body)

SEARCH_TV_CSS = TV_KIT + """
body{background:var(--bg)}
.kb{position:absolute;left:48px;top:88px;width:300px}
.q{height:48px;border-radius:12px;background:var(--card);display:flex;align-items:center;gap:10px;padding:0 14px;font-size:16px;color:var(--fg)}
.q i{display:inline-block;width:2px;height:20px;background:var(--fg);margin-left:-8px}
.keys{display:grid;grid-template-columns:repeat(6,1fr);gap:6px;margin-top:14px}
.keys span{height:38px;border-radius:8px;display:grid;place-items:center;font-size:15px;font-weight:500;color:var(--fg2)}
.keys span.f{background:var(--fg);color:var(--bg);transform:scale(1.12);box-shadow:0 8px 20px rgba(0,0,0,.5)}
.keys span.w{grid-column:span 3;font-size:13px}
.res{position:absolute;left:390px;top:88px;right:48px}
.res h2{font-size:15px;font-weight:600;margin-bottom:10px}
.person{display:flex;gap:12px;align-items:center;margin-bottom:22px}
.person .av{width:44px;height:44px;border-radius:22px;background:var(--card);display:grid;place-items:center;font-weight:600;color:var(--fg2)}
.person b{display:block;font-size:15px;font-weight:600}
.person span{font-size:12.5px;color:var(--fg2)}
.row{display:flex;gap:14px}
.row img{width:118px;height:177px;border-radius:9px;object-fit:cover}
"""

def search_tv():
    keys = "".join(f'<span class="{"f" if k == "e" else ""}">{k}</span>' for k in "abcdefghijklmnopqrstuvwxyz1234567890")
    keys += f'<span class="w">space</span><span class="w">{icon("delete",18)}</span>'
    row = "".join(f'<img src="{poster(k)}" alt="">' for k in ["dune", "br2049", "arrival", "zone"][:3])
    body = f"""
{tnav('Search')}
<div class="kb"><div class="q">{icon('search',19)}<span>denis villenev</span><i></i></div><div class="keys">{keys}</div></div>
<div class="res"><div class="person"><span class="av">DV</span><div><b>Denis Villeneuve</b><span>Director · 11 titles</span></div></div>
<h2>Movies</h2><div class="row">{row}</div></div>
"""
    return page("Velvet A search TV", FONTS, SEARCH_TV_CSS, body, tv=True)

# ---- Library ------------------------------------------------------------------------------------
LIB = [("severance", "New episode", 0.4), ("bear", None, 0.42), ("shogun", None, 0.82), ("pastlives", None, 0.41),
       ("dune", None, 0), ("andor", "Season 2", 0), ("tlou", None, 0), ("poorthings", None, 0),
       ("arrival", "watched", 1), ("succession", "watched", 1), ("anatomy", None, 0), ("zone", None, 0)]

LIB_PHONE_CSS = PHONE_KIT + """
.lt{display:flex;gap:8px;padding:16px 24px 0}
.meta{display:flex;justify-content:space-between;padding:20px 24px 12px;font-size:13px;color:var(--fg2)}
.meta span{display:flex;align-items:center;gap:6px}
.grid{display:grid;grid-template-columns:repeat(3,1fr);gap:18px 12px;padding:0 24px}
.it .im{position:relative;aspect-ratio:2/3;border-radius:10px;overflow:hidden;background:var(--card)}
.it img{width:100%;height:100%;object-fit:cover}
.it .tag{position:absolute;left:6px;top:6px;font-size:10.5px;font-weight:600;padding:3px 7px;border-radius:5px;background:var(--fg);color:var(--bg)}
.it .seen{position:absolute;right:6px;top:6px}
.it .prog{left:8px;right:8px;bottom:8px}
.it p{font-size:12.5px;color:var(--fg2);margin-top:6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
"""

def lib_item(k, tag, p):
    over = ""
    if tag == "watched": over = f'<span class="seen">{icon("check-f",20)}</span>'
    elif tag: over = f'<span class="tag">{tag}</span>'
    if 0 < p < 1: over += f'<div class="prog"><i style="width:{p*100:.0f}%"></i></div>'
    return f'<div class="it"><div class="im"><img src="{poster(k)}" alt="">{over}</div><p>{NAMES[k]}</p></div>'

def library_phone():
    body = f"""
{STATUS}
<h1 class="page-title">Library</h1>
<div class="lt"><span class="pill on">Watchlist <em>12</em></span><span class="pill">Continue <em>4</em></span><span class="pill">Watched <em>38</em></span></div>
<div class="meta"><span>Movies and series</span><span>{icon('sort',16)}Recently added</span></div>
<div class="grid">{''.join(lib_item(*x) for x in LIB)}</div>
{nav('Library')}
"""
    return page("Velvet A library phone", FONTS, LIB_PHONE_CSS, body)

LIB_TV_CSS = TV_KIT + """
body{background:var(--bg)}
.lt{position:absolute;left:48px;top:84px;display:flex;gap:8px}
.grid{position:absolute;left:48px;top:140px;right:48px;display:grid;grid-template-columns:repeat(6,1fr);gap:22px 18px}
.it .im{position:relative;aspect-ratio:2/3;border-radius:10px;overflow:hidden}
.it img{width:100%;height:100%;object-fit:cover}
.it .tag{position:absolute;left:6px;top:6px;font-size:10px;font-weight:600;padding:3px 7px;border-radius:5px;background:var(--fg);color:var(--bg)}
.it .seen{position:absolute;right:6px;top:6px}
.it .prog{left:8px;right:8px;bottom:8px}
.it p{font-size:12.5px;color:var(--fg2);margin-top:6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.it.f .im{transform:scale(1.08);box-shadow:0 16px 36px rgba(0,0,0,.6)}
.it.f p{color:var(--fg);margin-top:12px}
"""

def library_tv():
    items = []
    for i, x in enumerate(LIB):
        h = lib_item(*x)
        if i == 0: h = h.replace('<div class="it">', '<div class="it f">', 1)
        items.append(h)
    body = f"""
{tnav('Library')}
<div class="lt"><span class="pill on">Watchlist <em>12</em></span><span class="pill">Continue <em>4</em></span><span class="pill">Watched <em>38</em></span></div>
<div class="grid">{''.join(items)}</div>
"""
    return page("Velvet A library TV", FONTS, LIB_TV_CSS, body, tv=True)

# ---- Settings -----------------------------------------------------------------------------------
SET_PHONE_CSS = PHONE_KIT + """
.grp{padding:26px 24px 0}
.grp .eyebrow{display:block;margin:0 4px 10px}
.box{border-radius:14px;background:var(--card);overflow:hidden}
.r{display:flex;align-items:center;gap:12px;min-height:56px;padding:10px 16px;border-top:1px solid var(--line)}
.r:first-child{border-top:0}
.r .tile{width:34px;height:34px;border-radius:9px;display:grid;place-items:center;font-size:14px;font-weight:600;flex:none}
.r .t{flex:1;min-width:0}
.r .t b{display:block;font-size:15px;font-weight:500}
.r .t span{font-size:12.5px;color:var(--fg2)}
.r .v{font-size:14px;color:var(--fg2);display:flex;align-items:center;gap:4px}
.r .v .dot{width:7px;height:7px;border-radius:4px;background:#6fd39a}
.tg{width:44px;height:26px;border-radius:13px;background:rgba(245,245,247,.2);position:relative}
.tg:after{content:"";position:absolute;left:3px;top:3px;width:20px;height:20px;border-radius:10px;background:var(--fg)}
.tg.on{background:#f5f5f7}
.tg.on:after{left:21px;background:var(--bg)}
.add{color:var(--fg);font-weight:500;font-size:15px;gap:10px}
"""

def r(title, sub=None, value=None, tile=None, toggle=None, chev=True):
    t = f'<span class="tile" style="background:{tile[1]};color:{tile[2]}">{tile[0]}</span>' if tile else ""
    s = f'<span>{sub}</span>' if sub else ""
    if toggle is not None: v = f'<span class="tg{" on" if toggle else ""}"></span>'
    else: v = f'<span class="v">{value or ""}{icon("chev",16) if chev else ""}</span>'
    return f'<div class="r">{t}<div class="t"><b>{title}</b>{s}</div>{v}</div>'

def settings_phone():
    addons = (r("Cinemeta", "Catalogs and details", "On", ("C", "#2a2a2e", "#f5f5f7")) +
              r("AIOStreams", "Streams · Real-Debrid", '<span class="dot"></span>Connected', ("AI", "#f5f5f7", "#0e0e10")) +
              r("Velvet samples", "Test catalog on this computer", "On", ("V", "#2a2a2e", "#f5f5f7")) +
              f'<div class="r add">{icon("plus",20,2)}Add an add-on</div>')
    play = (r("Preferred quality", value="4K") + r("Audio language", value="English") +
            r("Subtitles", value="English, when needed") + r("Match the film's frame rate", "Plays films at their own 24 frames a second", toggle=True) +
            r("Resume where I left off", toggle=True))
    about = r("Version", value="0.1.0 · debug", chev=False) + r("Open-source licences")
    body = f"""
{STATUS}
<h1 class="page-title">Settings</h1>
<div class="grp"><span class="eyebrow">Add-ons</span><div class="box">{addons}</div></div>
<div class="grp"><span class="eyebrow">Playback</span><div class="box">{play}</div></div>
<div class="grp"><span class="eyebrow">About</span><div class="box">{about}</div></div>
{nav('Settings')}
"""
    return page("Velvet A settings phone", FONTS, SET_PHONE_CSS, body)

SET_TV_CSS = TV_KIT + SET_PHONE_CSS.replace(PHONE_KIT, "") + """
body{background:var(--bg)}
.cats{position:absolute;left:48px;top:96px;width:230px;display:flex;flex-direction:column;gap:4px}
.cats span{height:44px;border-radius:10px;padding:0 16px;display:flex;align-items:center;font-size:15px;font-weight:500;color:var(--fg2)}
.cats span.on{background:var(--fg);color:var(--bg);transform:scale(1.04);transform-origin:left center;box-shadow:0 10px 26px rgba(0,0,0,.5)}
.pane{position:absolute;left:320px;top:96px;right:48px}
.pane .eyebrow{display:block;margin:0 4px 10px}
"""

def settings_tv():
    play = (r("Preferred quality", value="4K") + r("Audio language", value="English") +
            r("Audio to the receiver", "Dolby Atmos, DTS:X and TrueHD sent untouched", value="Auto") +
            r("Match the film's frame rate", "Switches the TV to 24 Hz for films", toggle=True) +
            r("Subtitles", value="English, when needed"))
    body = f"""
<div class="tnav"><span class="brand">Velvet</span><div class="tabs"><span>Home</span><span>Movies</span><span>Series</span><span>Library</span></div><span>{icon('search',20)}</span><span class="on" style="margin-left:22px">{icon('settings',20)}</span></div>
<div class="cats"><span>Add-ons</span><span class="on">Playback</span><span>Subtitles</span><span>Accounts</span><span>About</span></div>
<div class="pane"><span class="eyebrow">Playback</span><div class="box">{play}</div></div>
"""
    return page("Velvet A settings TV", FONTS, SET_TV_CSS, body, tv=True)

# ---- The player ---------------------------------------------------------------------------------
PLAYER_CSS = KIT + """
body{background:#000}
.v{position:absolute;inset:0;width:100%;height:100%;object-fit:cover}
.sc{position:absolute;inset:0;background:linear-gradient(180deg,rgba(0,0,0,.7) 0,rgba(0,0,0,0) 28%,rgba(0,0,0,.08) 44%,rgba(0,0,0,.78) 76%,rgba(0,0,0,.9) 100%)}
.tl{position:absolute;display:flex;align-items:center;gap:14px}
.tl h1{font-size:17px;font-weight:600;letter-spacing:-.01em}
.tl p{font-size:12.5px;color:var(--fg2);margin-top:1px}
.tr{position:absolute;display:flex;gap:10px}
.ib{width:44px;height:44px;border-radius:22px;background:rgba(0,0,0,.42);display:grid;place-items:center;color:var(--fg)}
.mid{position:absolute;left:0;right:0;display:flex;justify-content:center;align-items:center;gap:56px}
.skip{position:relative;width:56px;height:56px;border-radius:28px;background:rgba(0,0,0,.5);display:grid;place-items:center}
.skip b{position:absolute;font-size:10px;font-weight:600;top:20px}
.pp{width:76px;height:76px;border-radius:38px;background:rgba(0,0,0,.5);display:grid;place-items:center}
.bot{position:absolute;display:flex;flex-direction:column;gap:10px}
.times{display:flex;justify-content:space-between;font-size:13px;color:var(--fg2);font-variant-numeric:tabular-nums}
.times b{color:var(--fg);font-weight:600}
.track{position:relative;height:4px;border-radius:2px;background:rgba(255,255,255,.22)}
.track .buf{position:absolute;left:0;top:0;bottom:0;width:58%;border-radius:2px;background:rgba(255,255,255,.36)}
.track .pos{position:absolute;left:0;top:0;bottom:0;width:43%;border-radius:2px;background:#fff}
.track .th{position:absolute;left:43%;top:50%;width:14px;height:14px;margin:-7px 0 0 -7px;border-radius:7px;background:#fff;box-shadow:0 2px 8px rgba(0,0,0,.5)}
.opts{display:flex;justify-content:space-between;align-items:center}
.opts .l{display:flex;gap:8px}
.opt{height:34px;padding:0 13px;border-radius:17px;background:rgba(0,0,0,.42);display:flex;align-items:center;gap:7px;font-size:13px;font-weight:500}
.opt span{color:var(--fg2);font-weight:400}
.ends{font-size:13px;color:var(--fg2)}
.ends b{color:var(--fg);font-weight:600}
"""

PLAYER_PHONE_CSS = PLAYER_CSS + """
body{width:915px;height:412px;overflow:hidden}
.tl{left:28px;top:20px}.tr{right:28px;top:20px}
.mid{top:168px}
.bot{left:28px;right:28px;bottom:20px}
"""

def player_bits(tv=False):
    return f"""
<div class="mid"><span class="skip">{icon('rw',30,1.7)}<b>10</b></span><span class="pp{' focus' if tv else ''}">{icon('pause',34)}</span><span class="skip">{icon('ff',30,1.7)}<b>10</b></span></div>
<div class="bot"><div class="track"><span class="buf"></span><span class="pos"></span><span class="th"></span></div>
<div class="times"><b>0:46:10</b><span>−1:00:12</span></div>
<div class="opts"><div class="l"><span class="opt">{icon('audio',18)}English <span>5.1</span></span><span class="opt">{icon('cc',18)}English <span>SDH</span></span><span class="opt">{icon('layers',18)}Releases</span></div>
<span class="ends">Ends at <b>22:56</b></span></div></div>"""

def player_phone():
    body = f"""
<img class="v" src="{bg('pastlives')}" alt=""><div class="sc"></div>
<div class="tl"><span class="ib">{icon('back',22,2)}</span><div><h1>Past Lives</h1><p>1080p · HDR10 · 5.1</p></div></div>
<div class="tr"><span class="ib">{icon('lock',20)}</span><span class="ib">{icon('cast',20)}</span></div>
{player_bits()}
"""
    return page("Velvet A player phone", FONTS, PLAYER_PHONE_CSS, body, tv=True).replace("width:960px;height:540px;overflow:hidden", "width:915px;height:412px;overflow:hidden").replace('content="width=960"', 'content="width=915"')

PLAYER_TV_CSS = PLAYER_CSS + """
.tl{left:48px;top:32px}
.mid{display:none}
.bot{left:48px;right:48px;bottom:36px;gap:12px}
.ctl{display:flex;align-items:center;gap:14px}
.ctl .pp{width:56px;height:56px;border-radius:28px;background:var(--fg);color:var(--bg)}
.ctl .focus{transform:scale(1.1);box-shadow:0 12px 30px rgba(0,0,0,.6)}
.ctl .track{flex:1}
.ttl{font-size:24px;font-weight:600;letter-spacing:-.02em}
.sub{font-size:13.5px;color:var(--fg2)}
"""

def player_tv():
    body = f"""
<img class="v" src="{bg('pastlives')}" alt=""><div class="sc"></div>
<div class="bot"><div><div class="ttl">Past Lives</div><div class="sub">2023 · 1080p · HDR10 · 5.1 to your receiver</div></div>
<div class="ctl"><span class="pp focus">{icon('pause',24)}</span><div class="track"><span class="buf"></span><span class="pos"></span><span class="th"></span></div></div>
<div class="times"><b>0:46:10</b><span>−1:00:12</span></div>
<div class="opts"><div class="l"><span class="opt">{icon('audio',18)}Korean <span>DTS-HD MA 5.1</span></span><span class="opt">{icon('cc',18)}English <span>Forced + full</span></span><span class="opt">{icon('layers',18)}Releases</span><span class="opt">{icon('info',18)}Playback info</span></div>
<span class="ends">Ends at <b>22:56</b></span></div></div>
"""
    return page("Velvet A player TV", FONTS, PLAYER_TV_CSS, body, tv=True)
