"""Marquee's shared parts for every screen: tokens, the bottom bar, the TV top bar, buttons."""
from common import *
from style_a import TOKENS, FONTS

FONTS_MONO = FONTS + "&family=DM+Mono:wght@400;500"

KIT = TOKENS + """
.round{width:40px;height:40px;border-radius:50%;background:rgba(14,14,16,.6);display:grid;place-items:center}
.play{height:52px;border-radius:12px;background:var(--fg);color:var(--bg);font-weight:600;font-size:16px;display:flex;align-items:center;justify-content:center;gap:9px}
.sec{height:52px;border-radius:12px;background:rgba(245,245,247,.14);font-weight:500;font-size:15px;display:flex;align-items:center;justify-content:center;gap:8px}
.pill{height:34px;padding:0 15px;border-radius:17px;background:rgba(245,245,247,.1);display:inline-flex;align-items:center;gap:6px;font-size:14px;font-weight:500;color:var(--fg2);white-space:nowrap}
.pill.on{background:var(--fg);color:var(--bg)}
.pill em{font-style:normal;opacity:.6;font-weight:500}
.eyebrow{font-size:11px;font-weight:600;letter-spacing:.1em;text-transform:uppercase;color:var(--fg3)}
.facts{font-size:13.5px;color:var(--fg2);display:flex;gap:7px;align-items:center;flex-wrap:wrap}
.facts .sep{opacity:.5}
.chips{display:flex;gap:6px;flex-wrap:wrap}
.chips b{font-size:11px;font-weight:600;letter-spacing:.02em;padding:3px 7px;border-radius:5px;background:rgba(245,245,247,.1);color:var(--fg2)}
.chips b.hi{background:rgba(245,245,247,.9);color:var(--bg)}
.ok{color:#6fd39a}
.warn{color:#f2bf5e}
.mono{font-family:'DM Mono',ui-monospace,monospace}
/* A dark title logo is drawn as a light silhouette, so it reads on the dark ground. */
.logo.dark{filter:brightness(0) invert(.96)}
"""

PHONE_KIT = KIT + """
body{padding-bottom:110px}
.title-bar{padding:6px 24px 0}
.page-title{font-size:34px;font-weight:600;letter-spacing:-.035em;line-height:1.1;padding:14px 24px 0}
section{padding-top:30px}
.sh{display:flex;align-items:baseline;justify-content:space-between;padding:0 24px 12px}
.sh h2{font-size:20px;font-weight:600;letter-spacing:-.02em}
.sh a,.sh span{font-size:13.5px;color:var(--fg2);display:flex;align-items:center;gap:2px}
nav{position:fixed;left:0;bottom:0;width:412px;background:rgba(14,14,16,.98);border-top:1px solid var(--line);padding:9px 12px 26px;display:flex;color:var(--fg3);z-index:5}
nav a{flex:1;display:flex;flex-direction:column;align-items:center;gap:4px;font-size:11px;font-weight:500}
nav a.on{color:var(--fg)}
"""

def nav(active):
    items = [("Home", "home"), ("Search", "search"), ("Library", "library"), ("Settings", "settings")]
    out = []
    for label, ic in items:
        on = label == active
        glyph = icon("home-f" if (on and ic == "home") else ic, 24, 2.1 if on else 1.8)
        out.append(f'<a class="{"on" if on else ""}">{glyph}{label}</a>')
    return "<nav>" + "".join(out) + '<div class="gh"></div></nav>'

TV_KIT = KIT + """
.tnav{position:absolute;top:24px;left:48px;right:48px;display:flex;align-items:center;font-size:15px;font-weight:500;color:var(--fg2);z-index:3}
.tnav .brand{font-size:20px;font-weight:600;letter-spacing:-.03em;color:var(--fg);margin-right:auto}
.tnav .tabs{position:absolute;left:0;right:0;display:flex;justify-content:center;gap:30px;pointer-events:none}
.tnav .on{color:var(--fg)}
.focus{transform:scale(1.07);box-shadow:0 14px 34px rgba(0,0,0,.55)}
"""

def tnav(active):
    tabs = "".join(f'<span class="{"on" if t == active else ""}">{t}</span>' for t in ["Home", "Movies", "Series", "Library"])
    s = "on" if active == "Search" else ""
    return f'<div class="tnav"><span class="brand">Velvet</span><div class="tabs">{tabs}</div><span class="{s}">{icon("search",20)}</span><span style="margin-left:22px">{icon("settings",20)}</span></div>'
