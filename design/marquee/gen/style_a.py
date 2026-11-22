"""Style A, Marquee: Apple TV-like. Full-bleed key art, title logo, solid white Play, landscape stills."""
from common import *

FONTS = "family=Figtree:wght@400;500;600"
TOKENS = """
:root{--bg:#0e0e10;--fg:#f5f5f7;--fg2:rgba(245,245,247,.68);--fg3:rgba(245,245,247,.48);--line:rgba(255,255,255,.08);--card:#1b1b1e}
body{background:var(--bg);color:var(--fg);font-family:'Figtree',system-ui,sans-serif}
.badges{display:flex;gap:6px}
.badges b{font-size:10px;font-weight:600;letter-spacing:.06em;padding:3px 6px;border-radius:4px;border:1px solid rgba(245,245,247,.38);color:var(--fg2)}
.prog{position:absolute;left:10px;right:10px;bottom:10px;height:3px;border-radius:2px;background:rgba(255,255,255,.28)}
.prog i{display:block;height:100%;border-radius:2px;background:#fff}
"""

PHONE_CSS = TOKENS + """
body{padding-bottom:110px}
.hero{position:relative;height:560px;overflow:hidden}
.hero .art{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;object-position:64% 28%}
.hero:after{content:"";position:absolute;inset:0;background:linear-gradient(180deg,rgba(14,14,16,.62) 0,rgba(14,14,16,0) 15%,rgba(14,14,16,0) 40%,rgba(14,14,16,.7) 68%,var(--bg) 98%)}
.top{position:absolute;top:0;left:0;right:0;z-index:2}
.bar{display:flex;align-items:center;justify-content:space-between;padding:6px 20px 0 24px}
.brand{font-weight:600;font-size:21px;letter-spacing:-.03em}
.round{width:40px;height:40px;border-radius:50%;background:rgba(14,14,16,.5);display:grid;place-items:center}
.hc{position:absolute;left:24px;right:24px;bottom:22px;z-index:2;display:flex;flex-direction:column;gap:12px}
.eyebrow{font-size:11px;font-weight:600;letter-spacing:.1em;text-transform:uppercase;color:var(--fg2)}
.logo{width:236px;height:92px;object-fit:contain;object-position:left bottom}
.facts{font-size:13.5px;color:var(--fg2);display:flex;gap:7px;align-items:center;flex-wrap:wrap}
.facts .sep{opacity:.5}
.actions{display:flex;gap:10px;margin-top:6px}
.play{flex:1;height:52px;border-radius:12px;background:var(--fg);color:var(--bg);font-weight:600;font-size:16px;display:flex;align-items:center;justify-content:center;gap:9px}
.sq{width:52px;height:52px;border-radius:12px;background:rgba(245,245,247,.14);display:grid;place-items:center}
.pages{display:flex;gap:6px;justify-content:center;margin-top:8px}
.pages i{width:6px;height:6px;border-radius:3px;background:rgba(255,255,255,.28)}
.pages i.on{width:22px;background:rgba(255,255,255,.9)}
section{padding-top:30px}
.hero + section{padding-top:6px}
.sh{display:flex;align-items:baseline;justify-content:space-between;padding:0 24px 12px}
.sh h2{font-size:20px;font-weight:600;letter-spacing:-.02em}
.sh a{font-size:13.5px;color:var(--fg2);display:flex;align-items:center;gap:2px}
.row{display:flex;gap:12px;overflow:hidden;padding:0 24px}
.still{flex:none;width:256px}
.still .im{position:relative;height:144px;border-radius:10px;overflow:hidden;background:var(--card)}
.im img{width:100%;height:100%;object-fit:cover}
.still h3{font-size:15px;font-weight:600;margin-top:10px;letter-spacing:-.01em}
.still p{font-size:12.5px;color:var(--fg2);margin-top:3px}
.poster{flex:none;width:128px;height:192px;border-radius:10px;overflow:hidden;background:var(--card)}
.poster img{width:100%;height:100%;object-fit:cover}
nav{position:fixed;left:0;bottom:0;width:412px;background:rgba(14,14,16,.98);border-top:1px solid var(--line);padding:9px 12px 26px;display:flex;color:var(--fg3)}
nav a{flex:1;display:flex;flex-direction:column;align-items:center;gap:4px;font-size:11px;font-weight:500}
nav a.on{color:var(--fg)}
"""

def phone():
    stills = "".join(
        f'<div class="still"><div class="im"><img src="{bg(k)}" alt=""><div class="prog"><i style="width:{p*100:.0f}%"></i></div></div>'
        f'<h3>{NAMES[k]}</h3><p>{ep} · {left}</p></div>' for k, ep, left, p, _ in CONTINUE)
    posters = "".join(f'<div class="poster"><img src="{poster(k)}" alt="{NAMES[k]}"></div>' for k in MOVIES)
    series = "".join(f'<div class="poster"><img src="{poster(k)}" alt="{NAMES[k]}"></div>' for k in SERIES)
    body = f"""
<div class="hero"><img class="art" src="{bg('dune')}" alt="">
 <div class="top">{STATUS}<div class="bar"><span class="brand">Velvet</span><span class="round">{icon('cast',20)}</span></div></div>
 <div class="hc">
  <span class="eyebrow">Most popular on Cinemeta</span>
  <img class="logo" src="{logo('dune')}" alt="Dune: Part Two">
  <div class="facts"><span>2024</span><span class="sep">·</span><span>2 h 46 min</span><span class="sep">·</span><span>Sci-fi</span><span class="sep">·</span><span>IMDb 8.5</span></div>
  <div class="badges"><b>4K</b><b>DOLBY VISION</b><b>ATMOS</b></div>
  <div class="actions"><a class="sq">{icon('info',22)}</a><a class="play">{icon('play',18)}Play</a><a class="sq">{icon('plus',22,2)}</a></div>
  <div class="pages"><i class="on"></i><i></i><i></i><i></i><i></i></div>
 </div>
</div>
<section><div class="sh"><h2>Continue Watching</h2></div><div class="row">{stills}</div></section>
<section><div class="sh"><h2>Popular Movies</h2><a>See all{icon('chev',16)}</a></div><div class="row">{posters}</div></section>
<section><div class="sh"><h2>Popular Series</h2><a>See all{icon('chev',16)}</a></div><div class="row">{series}</div></section>
<nav><a class="on">{icon('home-f',24)}Home</a><a>{icon('search',24)}Search</a><a>{icon('library',24)}Library</a><a>{icon('settings',24)}Settings</a><div class="gh"></div></nav>
"""
    return page("Velvet A phone", FONTS, PHONE_CSS, body)

TV_CSS = TOKENS + """
.art{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;object-position:70% 25%}
.shade{position:absolute;inset:0;background:linear-gradient(90deg,var(--bg) 0,rgba(14,14,16,.82) 30%,rgba(14,14,16,0) 62%),linear-gradient(0deg,var(--bg) 0,rgba(14,14,16,.6) 24%,rgba(14,14,16,0) 46%),linear-gradient(180deg,rgba(14,14,16,.6) 0,rgba(14,14,16,0) 20%)}
.tnav{position:absolute;top:24px;left:48px;right:48px;display:flex;align-items:center;font-size:15px;font-weight:500;color:var(--fg2)}
.tnav .brand{font-size:20px;font-weight:600;letter-spacing:-.03em;color:var(--fg);margin-right:auto}
.tabs{position:absolute;left:0;right:0;display:flex;justify-content:center;gap:30px}
.tabs .on{color:var(--fg)}
.hc{position:absolute;left:48px;top:84px;width:400px;display:flex;flex-direction:column;gap:12px}
.eyebrow{font-size:11px;font-weight:600;letter-spacing:.1em;text-transform:uppercase;color:var(--fg2)}
.logo{width:300px;height:96px;object-fit:contain;object-position:left bottom}
.facts{font-size:14px;color:var(--fg2);display:flex;gap:7px;align-items:center}
.facts .badges{margin-left:6px}
.desc{font-size:14.5px;line-height:1.5;color:var(--fg2);max-width:380px}
.actions{display:flex;gap:12px;margin-top:6px;align-items:center}
.play{height:46px;padding:0 26px;border-radius:12px;background:var(--fg);color:var(--bg);font-weight:600;font-size:15px;display:flex;align-items:center;gap:8px;transform:scale(1.07);transform-origin:left center;box-shadow:0 14px 34px rgba(0,0,0,.55)}
.sec{height:46px;padding:0 20px;margin-left:10px;border-radius:12px;background:rgba(245,245,247,.14);font-weight:500;font-size:15px;display:flex;align-items:center;gap:8px}
.tvrow{position:absolute;left:48px;top:408px;right:0}
.tvrow h2{font-size:15px;font-weight:600;margin-bottom:10px}
.cards{display:flex;gap:14px}
.card{flex:none;width:220px;height:124px;border-radius:9px;overflow:hidden;position:relative;background:var(--card)}
.card img{width:100%;height:100%;object-fit:cover}
"""

def tv():
    cards = "".join(
        f'<div class="card"><img src="{bg(k)}" alt=""><div class="prog"><i style="width:{p*100:.0f}%"></i></div></div>'
        for k, _ep, _left, p, _c in CONTINUE)
    body = f"""
<img class="art" src="{bg('dune')}" alt=""><div class="shade"></div>
<div class="tnav"><span class="brand">Velvet</span><div class="tabs"><span class="on">Home</span><span>Movies</span><span>Series</span><span>Library</span></div><span>{icon('search',20)}</span></div>
<div class="hc">
 <span class="eyebrow">Most popular on Cinemeta</span>
 <img class="logo" src="{logo('dune')}" alt="Dune: Part Two">
 <div class="facts"><span>2024</span><span>·</span><span>2 h 46 min</span><span>·</span><span>IMDb 8.5</span><span class="badges"><b>4K</b><b>DOLBY VISION</b><b>ATMOS</b></span></div>
 <p class="desc">{DUNE_DESC}</p>
 <div class="actions"><a class="play">{icon('play',17)}Play</a><a class="sec">{icon('plus',18,2)}Watchlist</a></div>
</div>
<div class="tvrow"><h2>Continue Watching</h2><div class="cards">{cards}</div></div>
"""
    return page("Velvet A TV", FONTS, TV_CSS, body, tv=True)
