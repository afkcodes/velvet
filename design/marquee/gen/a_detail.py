"""Marquee: Detail (a series, Severance) and the stream list (Dune: Part Two) on phone and TV."""
from a_kit import *

EPISODES = [
    (1, "Hello, Ms. Cobel", "57 min", "17 Jan 2025", "Mark returns to a severed floor that has changed while he was away.", 1.0),
    (2, "Goodbye, Mrs. Selvig", "49 min", "24 Jan 2025", "Questions about the reintegration grow louder outside Lumon.", 1.0),
    (3, "Who Is Alive?", "52 min", "31 Jan 2025", "The team looks for a missing colleague, and Helly finds a clue.", 0.4),
    (4, "Woe's Hollow", "51 min", "7 Feb 2025", "An outing tests the team's trust in one another.", 0.0),
    (5, "Trojan's Horse", "46 min", "14 Feb 2025", "Mark and Helly face the fallout of the retreat.", 0.0),
    (6, "Attila", "58 min", "21 Feb 2025", "Old loyalties are tested on both sides of the severance.", 0.0),
]
def ep(n): return f"img/ep-tt11280740-2-{n}.jpg"

SEV_DESC = ("Mark leads a team of office workers whose memories have been surgically divided between their "
            "work and personal lives. When a mysterious colleague appears outside of work, it begins a journey "
            "to discover the truth about their jobs.")

DETAIL_PHONE_CSS = PHONE_KIT + """
.hero{position:relative;height:520px;overflow:hidden}
.hero .art{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;object-position:50% 25%}
.hero:after{content:"";position:absolute;inset:0;background:linear-gradient(180deg,rgba(14,14,16,.6) 0,rgba(14,14,16,0) 16%,rgba(14,14,16,0) 38%,rgba(14,14,16,.75) 70%,var(--bg) 100%)}
.top{position:absolute;top:0;left:0;right:0;z-index:2}
.bar{display:flex;justify-content:space-between;padding:6px 20px 0}
.hc{position:absolute;left:24px;right:24px;bottom:18px;z-index:2;display:flex;flex-direction:column;gap:12px}
.logo{width:236px;height:80px;object-fit:contain;object-position:left bottom}
.main{padding:0 24px;display:flex;flex-direction:column;gap:14px}
.play{width:100%;flex-direction:column;gap:0;height:58px}
.play .l{display:flex;gap:9px;align-items:center}
.play small{font-size:12px;font-weight:500;opacity:.6;margin-top:1px}
.acts{display:flex;justify-content:space-around;padding:4px 8px}
.acts a{display:flex;flex-direction:column;align-items:center;gap:6px;font-size:12px;color:var(--fg2);font-weight:500}
.acts a span{width:48px;height:48px;border-radius:24px;background:rgba(245,245,247,.1);display:grid;place-items:center;color:var(--fg)}
.desc{font-size:14.5px;line-height:1.55;color:var(--fg2)}
.desc b{color:var(--fg);font-weight:600}
.seasons{display:flex;gap:8px;padding:0 24px 14px}
.eps{display:flex;flex-direction:column;padding:0 24px}
.ep{display:flex;gap:14px;padding:12px 0;border-top:1px solid var(--line)}
.ep:first-child{border-top:0;padding-top:0}
.ep .im{position:relative;flex:none;width:138px;height:78px;border-radius:8px;overflow:hidden;background:var(--card)}
.ep .im img{width:100%;height:100%;object-fit:cover}
.ep .im .prog{left:8px;right:8px;bottom:7px}
.ep .im .seen{position:absolute;right:6px;top:6px;color:#fff}
.ep .t{min-width:0}
.ep h3{font-size:15px;font-weight:600;letter-spacing:-.01em}
.ep h3 span{color:var(--fg3);font-weight:500;margin-right:4px}
.ep p{font-size:12.5px;color:var(--fg2);margin-top:2px}
.ep .d{font-size:13px;line-height:1.45;color:var(--fg2);margin-top:6px;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.cast{display:flex;gap:10px;overflow:hidden;padding:0 24px}
.cast div{flex:none;padding:12px 14px;border-radius:12px;background:var(--card);min-width:128px}
.cast b{display:block;font-size:14px;font-weight:600}
.cast span{font-size:12.5px;color:var(--fg2)}
.info{display:grid;grid-template-columns:1fr 1fr;gap:16px 20px;padding:0 24px}
.info dt{font-size:12px;color:var(--fg3)}
.info dd{font-size:14px;margin-top:2px}
"""

def detail_phone():
    eps = []
    for n, title, rt, date, d, p in EPISODES:
        over = ""
        if p >= 1: over = f'<span class="seen">{icon("check-f",20)}</span>'
        elif p > 0: over = f'<div class="prog"><i style="width:{p*100:.0f}%"></i></div>'
        eps.append(f'<div class="ep"><div class="im"><img src="{ep(n)}" alt="">{over}</div><div class="t"><h3><span>{n}</span>{title}</h3>'
                   f'<p>{rt} · {date}{" · 31 min left" if 0 < p < 1 else ""}</p><p class="d">{d}</p></div></div>')
    cast = "".join(f'<div><b>{a}</b><span>{r}</span></div>' for a, r in
                   [("Adam Scott", "Mark S."), ("Britt Lower", "Helly R."), ("Zach Cherry", "Dylan G."), ("John Turturro", "Irving B.")])
    body = f"""
<div class="hero"><img class="art" src="{bg('severance')}" alt="">
 <div class="top">{STATUS}<div class="bar"><span class="round">{icon('back',22,2)}</span><span class="round">{icon('cast',20)}</span></div></div>
 <div class="hc"><img class="logo dark" src="{logo('severance')}" alt="Severance">
  <div class="facts"><span>2022</span><span class="sep">·</span><span>2 seasons</span><span class="sep">·</span><span>Thriller, Sci-fi</span><span class="sep">·</span><span>IMDb 8.7</span></div>
  <div class="badges"><b>4K</b><b>DOLBY VISION</b><b>5.1</b></div></div>
</div>
<div class="main">
 <a class="play"><span class="l">{icon('play',17)}Resume S2 · E3</span><small>31 min left</small></a>
 <div class="acts"><a><span>{icon('check',22,2.2)}</span>In watchlist</a><a><span>{icon('film',22)}</span>Trailer</a><a><span>{icon('layers',22)}</span>Releases</a></div>
 <p class="desc">{SEV_DESC}</p>
</div>
<section><div class="sh"><h2>Episodes</h2><span>6 of 10 out</span></div>
 <div class="seasons"><span class="pill">Season 1</span><span class="pill on">Season 2</span></div>
 <div class="eps">{''.join(eps)}</div></section>
<section><div class="sh"><h2>Cast</h2></div><div class="cast">{cast}</div></section>
<section><div class="sh"><h2>About</h2></div><dl class="info"><div><dt>Created by</dt><dd>Dan Erickson</dd></div><div><dt>First aired</dt><dd>18 Feb 2022</dd></div><div><dt>Rating</dt><dd>TV-MA</dd></div><div><dt>Episodes</dt><dd>19, about 50 min</dd></div></dl></section>
{nav('Home')}
"""
    return page("Velvet A detail phone", FONTS, DETAIL_PHONE_CSS, body)

DETAIL_TV_CSS = TV_KIT + """
.art{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;object-position:60% 25%}
.shade{position:absolute;inset:0;background:linear-gradient(90deg,var(--bg) 0,rgba(14,14,16,.85) 32%,rgba(14,14,16,0) 66%),linear-gradient(0deg,var(--bg) 0,rgba(14,14,16,.75) 30%,rgba(14,14,16,0) 52%)}
.hc{position:absolute;left:48px;top:64px;width:420px;display:flex;flex-direction:column;gap:12px}
.logo{width:280px;height:84px;object-fit:contain;object-position:left bottom}
.desc{font-size:14px;line-height:1.5;color:var(--fg2);display:-webkit-box;-webkit-line-clamp:3;-webkit-box-orient:vertical;overflow:hidden}
.btns{display:flex;gap:10px;margin-top:4px;align-items:center}
.btns .play{height:46px;padding:0 22px;font-size:15px;transform-origin:left center;margin-right:10px;white-space:nowrap}
.btns .play small{font-weight:500;opacity:.6;font-size:13px}
.btns .ic{width:46px;height:46px;border-radius:23px;background:rgba(245,245,247,.14);display:grid;place-items:center}
.eprow{position:absolute;left:48px;top:356px;right:0}
.eprow .hd{display:flex;gap:22px;font-size:14.5px;font-weight:500;color:var(--fg3);margin-bottom:12px}
.eprow .hd .on{color:var(--fg)}
.cards{display:flex;gap:14px}
.card{flex:none;width:216px}
.card .im{position:relative;height:122px;border-radius:9px;overflow:hidden}
.card .im img{width:100%;height:100%;object-fit:cover}
.card .im .seen{position:absolute;right:8px;top:8px}
.card h3{font-size:13.5px;font-weight:600;margin-top:8px}
.card h3 span{color:var(--fg3);margin-right:4px}
"""

def detail_tv():
    cards = []
    for n, title, rt, date, d, p in EPISODES[:5]:
        over = ""
        if p >= 1: over = f'<span class="seen">{icon("check-f",20)}</span>'
        elif p > 0: over = f'<div class="prog"><i style="width:{p*100:.0f}%"></i></div>'
        cards.append(f'<div class="card"><div class="im"><img src="{ep(n)}" alt="">{over}</div><h3><span>E{n}</span>{title}</h3></div>')
    body = f"""
<img class="art" src="{bg('severance')}" alt=""><div class="shade"></div>
{tnav('Series')}
<div class="hc"><img class="logo dark" src="{logo('severance')}" alt="Severance">
 <div class="facts"><span>2022</span><span class="sep">·</span><span>2 seasons</span><span class="sep">·</span><span>Thriller, Sci-fi</span><span class="sep">·</span><span>IMDb 8.7</span><span class="badges" style="margin-left:6px"><b>4K</b><b>DOLBY VISION</b></span></div>
 <p class="desc">{SEV_DESC}</p>
 <div class="btns"><a class="play focus">{icon('play',16)}Resume S2 · E3 <small>31 min left</small></a><a class="ic">{icon('check',20,2.2)}</a><a class="ic">{icon('film',20)}</a><a class="ic">{icon('layers',20)}</a></div>
</div>
<div class="eprow"><div class="hd"><span>Season 1</span><span class="on">Season 2</span><span>Cast</span><span>About</span></div><div class="cards">{''.join(cards)}</div></div>
"""
    return page("Velvet A detail TV", FONTS, DETAIL_TV_CSS, body, tv=True)

# ---- The stream list -------------------------------------------------------------------------
BEST = ("Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.TrueHD.Atmos.7.1-FGT",
        ["2160p", "Dolby Vision", "HDR10", "TrueHD Atmos", "62.4 GB"], "AIOStreams · Real-Debrid")
UHD = [
    ("Dune.Part.Two.2024.2160p.WEB-DL.DV.HDR10+.DDP5.1.Atmos.H265-FLUX", ["2160p", "DV", "HDR10+", "DD+ Atmos"], "24.1 GB", "cached"),
    ("Dune.Part.Two.2024.2160p.MA.WEB-DL.HDR10.DDP5.1.H265-NTb", ["2160p", "HDR10", "DD+ 5.1"], "18.7 GB", "cached"),
    ("Dune.Part.Two.2024.2160p.BluRay.x265.10bit.SDR.DTS-HD.MA.7.1", ["2160p", "SDR", "DTS-HD MA"], "41.9 GB", "uncached"),
]
FHD = [
    ("Dune.Part.Two.2024.1080p.BluRay.x264.DTS-HD.MA.7.1-SPHD", ["1080p", "DTS-HD MA 7.1"], "14.2 GB", "cached"),
    ("Dune.Part.Two.2024.1080p.WEB-DL.DDP5.1.Atmos.H264-FLUX", ["1080p", "DD+ Atmos"], "8.3 GB", "cached"),
]

STREAMS_PHONE_CSS = PHONE_KIT + """
.head{display:flex;gap:14px;align-items:center;padding:10px 20px 0}
.head img{width:46px;height:69px;border-radius:6px;object-fit:cover}
.head .t h1{font-size:20px;font-weight:600;letter-spacing:-.02em}
.head .t p{font-size:13px;color:var(--fg2);margin-top:2px}
.filters{display:flex;gap:8px;padding:18px 20px 0;overflow:hidden}
.best{margin:18px 20px 0;padding:16px;border-radius:16px;background:var(--card);display:flex;flex-direction:column;gap:12px}
.best .why{font-size:13px;line-height:1.45;color:var(--fg2)}
.best .why b{color:var(--fg);font-weight:600}
.rel{font-size:12.5px;line-height:1.45;color:var(--fg);word-break:break-all}
.src{font-size:12.5px;color:var(--fg2);display:flex;gap:6px;align-items:center}
.list{padding:0 20px}
.row{display:flex;gap:12px;align-items:center;padding:14px 0;border-top:1px solid var(--line)}
.row:first-child{border-top:0;padding-top:0}
.row .t{flex:1;min-width:0;display:flex;flex-direction:column;gap:7px}
.row .rel{display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;color:var(--fg2)}
.row .r{flex:none;display:flex;flex-direction:column;align-items:flex-end;gap:6px;font-size:12.5px;color:var(--fg2)}
.row .r .pl{width:36px;height:36px;border-radius:18px;background:rgba(245,245,247,.1);display:grid;place-items:center;color:var(--fg)}
.row.dim .rel,.row.dim .chips{opacity:.55}
.fail{margin:4px 20px 0;padding:12px 14px;border-radius:12px;border:1px solid var(--line);display:flex;justify-content:space-between;align-items:center;font-size:13px;color:var(--fg2)}
.fail a{color:var(--fg);font-weight:600}
"""

def stream_row(name, chips, size, state):
    ch = "".join(f'<b>{c}</b>' for c in chips)
    st = (f'<span class="ok">{icon("bolt",13)}</span>Instant' if state == "cached" else '<span class="warn">●</span>Not cached, starts slower')
    return (f'<div class="row{" dim" if state != "cached" else ""}"><div class="t"><span class="rel mono">{name}</span><div class="chips">{ch}</div>'
            f'<span class="src">{st}</span></div><div class="r"><span>{size}</span><span class="pl">{icon("play",15)}</span></div></div>')

def streams_phone():
    chips = "".join(f'<b class="{"hi" if i == 1 else ""}">{c}</b>' for i, c in enumerate(BEST[1]))
    body = f"""
{STATUS}
<div class="title-bar"><span class="round" style="background:rgba(245,245,247,.1)">{icon('back',22,2)}</span></div>
<div class="head"><img src="{poster('dune')}" alt=""><div class="t"><h1>Dune: Part Two</h1><p>Choose a release · 14 found</p></div></div>
<div class="filters"><span class="pill on">All <em>14</em></span><span class="pill">4K <em>6</em></span><span class="pill">1080p <em>7</em></span><span class="pill">Dolby Vision <em>3</em></span></div>
<div class="best"><span class="eyebrow">Best for this phone</span>
 <span class="rel mono">{BEST[0]}</span><div class="chips">{chips}</div>
 <span class="src"><span class="ok">{icon('bolt',13)}</span>Instant · {BEST[2]}</span>
 <p class="why">Plays in <b>Dolby Vision</b> on this screen. Atmos is mixed down to stereo for the phone's speakers.</p>
 <a class="play">{icon('play',17)}Play this release</a></div>
<section><div class="sh"><h2>4K</h2><span>5 more</span></div><div class="list">{''.join(stream_row(*r) for r in UHD)}</div></section>
<section><div class="sh"><h2>1080p</h2><span>7</span></div><div class="list">{''.join(stream_row(*r) for r in FHD)}</div>
<div class="fail"><span>Torrentio did not answer</span><a>Try again</a></div></section>
{nav('Home')}
"""
    return page("Velvet A streams phone", FONTS_MONO, STREAMS_PHONE_CSS, body)

STREAMS_TV_CSS = TV_KIT + """
.art{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;opacity:.22}
.shade{position:absolute;inset:0;background:linear-gradient(90deg,rgba(14,14,16,.6),var(--bg) 60%)}
.side{position:absolute;left:48px;top:84px;width:220px;display:flex;flex-direction:column;gap:12px}
.side img{width:150px;height:225px;border-radius:10px;object-fit:cover}
.side h1{font-size:22px;font-weight:600;letter-spacing:-.02em}
.side p{font-size:13px;color:var(--fg2);line-height:1.45}
.main{position:absolute;left:300px;top:84px;right:48px;display:flex;flex-direction:column;gap:12px}
.filters{display:flex;gap:8px}
.row{display:flex;gap:16px;align-items:center;padding:12px 16px;border-radius:12px}
.row .t{flex:1;min-width:0;display:flex;flex-direction:column;gap:6px}
.rel{font-size:12.5px;color:var(--fg2);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.row .r{font-size:12.5px;color:var(--fg2);display:flex;align-items:center;gap:10px}
.row.f{background:rgba(245,245,247,.1);transform:scale(1.02);box-shadow:0 12px 30px rgba(0,0,0,.45)}
.row.f .rel{color:var(--fg)}
.eyebrow{margin-bottom:-4px}
.src{font-size:12px;color:var(--fg2);display:flex;gap:6px;align-items:center}
"""

def streams_tv():
    def row(name, chips, size, state, focus=False, hi=None):
        ch = "".join(f'<b class="{"hi" if c == hi else ""}">{c}</b>' for c in chips)
        st = (f'<span class="ok">{icon("bolt",12)}</span>Instant' if state == "cached" else '<span class="warn">●</span>Not cached')
        return (f'<div class="row{" f" if focus else ""}"><div class="t"><span class="rel mono">{name}</span><div class="chips">{ch}</div></div>'
                f'<div class="r"><span class="src">{st}</span><span>{size}</span></div></div>')
    rows = row(BEST[0], BEST[1][:4], "62.4 GB", "cached", True, "Dolby Vision") + "".join(row(*r) for r in UHD[:2]) + row(*FHD[0])
    body = f"""
<img class="art" src="{bg('dune')}" alt=""><div class="shade"></div>
{tnav('Movies')}
<div class="side"><img src="{poster('dune')}" alt=""><h1>Dune: Part Two</h1><p>2024 · 2 h 46 min<br>14 releases from 2 add-ons</p></div>
<div class="main"><div class="filters"><span class="pill on">All <em>14</em></span><span class="pill">4K <em>6</em></span><span class="pill">1080p <em>7</em></span><span class="pill">Dolby Vision <em>3</em></span></div>
<span class="eyebrow">Best for this TV · Dolby Vision and Atmos to your receiver</span>
{rows}</div>
"""
    return page("Velvet A streams TV", FONTS_MONO, STREAMS_TV_CSS, body, tv=True)
