"""Marquee: every state of the player, phone (landscape 915x412) and TV (960x540)."""
from a_kit import *
from a_more import PLAYER_CSS

FONTS_P = FONTS_MONO

SHEET_CSS = """
.dim{position:absolute;inset:0;background:rgba(0,0,0,.5)}
.sheet{position:absolute;top:0;right:0;bottom:0;background:#141416;border-radius:22px 0 0 22px;box-shadow:-24px 0 60px rgba(0,0,0,.55);display:flex;flex-direction:column}
.sheet .hd{display:flex;align-items:center;justify-content:space-between;padding:20px 22px 6px}
.sheet .hd h2{font-size:18px;font-weight:600;letter-spacing:-.015em}
.sheet .hd .x{width:36px;height:36px;border-radius:18px;background:rgba(245,245,247,.1);display:grid;place-items:center}
.cols{display:flex;gap:18px;padding:4px 22px 18px;flex:1;min-height:0}
.col{flex:1;min-width:0;display:flex;flex-direction:column}
.col .eyebrow{margin:10px 0 6px}
.opt2{display:flex;align-items:center;gap:10px;padding:9px 10px;margin:0 -10px;border-radius:12px}
.opt2 .t{flex:1;min-width:0}
.opt2 b{display:block;font-size:14.5px;font-weight:500}
.opt2 span{display:block;font-size:12px;color:var(--fg2);margin-top:1px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.opt2 .ck{color:var(--fg);flex:none}
.opt2.on b{font-weight:600}
.opt2.f{background:rgba(245,245,247,.1);transform:scale(1.02)}
.src{display:inline-block;font-size:10px;font-weight:600;letter-spacing:.04em;padding:1px 6px;border-radius:4px;background:rgba(245,245,247,.1);color:var(--fg2);margin-left:6px;vertical-align:1px}
.more{font-size:13px;color:var(--fg2);display:flex;align-items:center;justify-content:space-between;padding:12px 0 0;border-top:1px solid var(--line);margin-top:auto}
"""

def frame_css(w, h):
    return PLAYER_CSS + SHEET_CSS + f"\nbody{{width:{w}px;height:{h}px;overflow:hidden}}\n"

def page_p(title, css, body, w, h):
    html = page(title, FONTS_P, css, body, tv=True)
    return html.replace("width:960px;height:540px;overflow:hidden", f"width:{w}px;height:{h}px;overflow:hidden").replace('content="width=960"', f'content="width={w}"')

VIDEO = f'<img class="v" src="{bg("pastlives")}" alt="">'
SUB = '<div class="subline">Twenty-four years, and you still sound the same.</div>'
SUB_CSS = ".subline{position:absolute;left:0;right:0;text-align:center;font-size:21px;font-weight:500;color:#fff;text-shadow:0 1px 2px rgba(0,0,0,.9),0 0 12px rgba(0,0,0,.6)}"

def topbar(extra_cls=""):
    return (f'<div class="tl {extra_cls}"><span class="ib">{icon("back",22,2)}</span><div><h1>Past Lives</h1><p>1080p · HDR10 · 5.1</p></div></div>'
            f'<div class="tr"><span class="ib">{icon("lock",20)}</span><span class="ib">{icon("cast",20)}</span><span class="ib">{icon("dots",20)}</span></div>')

def bottom(time="0:46:10", left="−1:00:12", pos=43, buf=58, audio="Original <span>5.1</span>", sub="English <span>Korean dialogue</span>"):
    return (f'<div class="bot"><div class="track"><span class="buf" style="width:{buf}%"></span><span class="pos" style="width:{pos}%"></span><span class="th" style="left:{pos}%"></span></div>'
            f'<div class="times"><b>{time}</b><span>{left}</span></div>'
            f'<div class="opts"><div class="l"><span class="opt">{icon("audio",18)}{audio}</span><span class="opt">{icon("cc",18)}{sub}</span><span class="opt">{icon("layers",18)}Releases</span></div>'
            f'<span class="ends">Ends at <b>22:56</b></span></div></div>')

PHONE = """
.tl{left:28px;top:20px}.tr{right:28px;top:20px}
.mid{top:168px}
.bot{left:28px;right:28px;bottom:20px}
.subline{bottom:118px}
"""

AUDIO = [("Original", "Korean and English · DTS-HD MA 5.1", True), ("Original", "Korean and English · AC-3 5.1", False),
         ("English", "Audio description · AAC 2.0", False)]
SUBS = [("Off", None, None, False), ("English", "Korean dialogue only · forced", None, True), ("English", "Full", None, False),
        ("English SDH", "For the deaf and hard of hearing", None, False), ("Korean", "Full", None, False),
        ("Spanish", "Full", "OPENSUBTITLES", False)]

def opt_row(title, detail, on, src=None, focus=False):
    d = f'<span>{detail}{f"<i class=src>{src}</i>" if src else ""}</span>' if detail or src else ""
    d = d.replace("<i class=src>", '<i class="src" style="font-style:normal">').replace("</i>", "</i>")
    ck = f'<span class="ck">{icon("check",20,2.2)}</span>' if on else ""
    return f'<div class="opt2{" on" if on else ""}{" f" if focus else ""}"><div class="t"><b>{title}</b>{d}</div>{ck}</div>'

# ---- 1 controls with a subtitle -------------------------------------------------------------------
def controls_phone():
    body = f"""{VIDEO}<div class="sc"></div>{topbar()}
<div class="mid"><span class="skip">{icon('rw',30,1.7)}<b>10</b></span><span class="pp">{icon('pause',34)}</span><span class="skip">{icon('ff',30,1.7)}<b>10</b></span></div>
{SUB}{bottom()}"""
    return page_p("Player controls", frame_css(915, 412) + PHONE + SUB_CSS, body, 915, 412)

# ---- 2 audio and subtitles -----------------------------------------------------------------------
def tracks_phone():
    audio = "".join(opt_row(t, d, on) for t, d, on in AUDIO)
    subs = "".join(opt_row(t, d, on, s) for t, d, s, on in SUBS[:5])
    body = f"""{VIDEO}<div class="dim"></div>
<div class="sheet" style="width:560px"><div class="hd"><h2>Audio and subtitles</h2><span class="x">{icon('x',18,2)}</span></div>
<div class="cols"><div class="col"><span class="eyebrow">Audio</span>{audio}<div class="more"><span>Audio delay</span><span>0 ms ›</span></div></div>
<div class="col"><span class="eyebrow">Subtitles</span>{subs}<div class="more"><span>Size and timing</span><span>›</span></div></div></div></div>"""
    return page_p("Audio and subtitles", frame_css(915, 412) + PHONE, body, 915, 412)

# ---- 3 more menu ---------------------------------------------------------------------------------
MENU_CSS = """
.menu{position:absolute;right:28px;top:72px;width:300px;background:#141416;border-radius:18px;box-shadow:0 24px 60px rgba(0,0,0,.6);padding:8px}
.mi{display:flex;align-items:center;gap:12px;padding:11px 12px;border-radius:12px;font-size:14.5px;font-weight:500}
.mi .ic{color:var(--fg2);display:grid;place-items:center}
.mi .val{margin-left:auto;font-size:13.5px;color:var(--fg2);font-weight:400;display:flex;align-items:center;gap:2px}
.mi + .mi{border-top:1px solid var(--line)}
.speeds{display:flex;gap:6px;padding:4px 12px 12px}
.speeds span{flex:1;height:32px;border-radius:9px;background:rgba(245,245,247,.08);display:grid;place-items:center;font-size:13px;font-weight:500;color:var(--fg2)}
.speeds span.on{background:var(--fg);color:var(--bg)}
.tg{width:40px;height:24px;border-radius:12px;background:rgba(245,245,247,.2);position:relative}
.tg:after{content:"";position:absolute;left:3px;top:3px;width:18px;height:18px;border-radius:9px;background:var(--fg)}
"""

def more_phone():
    body = f"""{VIDEO}<div class="sc"></div><div class="dim" style="background:rgba(0,0,0,.35)"></div>{topbar()}
<div class="menu">
 <div class="mi"><span class="ic">{icon('play',18)}</span>Playback speed<span class="val">1×</span></div>
 <div class="speeds"><span>0.5</span><span>0.75</span><span class="on">1×</span><span>1.25</span><span>1.5</span><span>2</span></div>
 <div class="mi"><span class="ic">{icon('layers',18)}</span>Picture<span class="val">Fit{icon('chev',15)}</span></div>
 <div class="mi"><span class="ic">{icon('info',18)}</span>Playback info<span class="val"><span class="tg"></span></span></div>
 <div class="mi"><span class="ic">{icon('lock',18)}</span>Sleep timer<span class="val">Off{icon('chev',15)}</span></div>
</div>{bottom()}"""
    return page_p("More", frame_css(915, 412) + PHONE + MENU_CSS, body, 915, 412)

# ---- 4 releases mid-film -------------------------------------------------------------------------
REL_CSS = """
.rl{padding:2px 22px 16px;display:flex;flex-direction:column;gap:4px}
.rr{display:flex;gap:12px;align-items:center;padding:11px 12px;margin:0 -12px;border-radius:12px}
.rr .t{flex:1;min-width:0;display:flex;flex-direction:column;gap:6px}
.rr .rel{font-size:12px;color:var(--fg2);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.rr .s{font-size:12.5px;color:var(--fg2);text-align:right;flex:none}
.rr.cur{background:rgba(245,245,247,.08)}
.rr.cur .rel{color:var(--fg)}
.now{font-size:10.5px;font-weight:600;letter-spacing:.06em;text-transform:uppercase;color:var(--bg);background:var(--fg);padding:2px 7px;border-radius:5px}
.note{font-size:12.5px;color:var(--fg2);padding:0 22px 16px}
"""

def releases_phone():
    rows = [
        ("Past.Lives.2023.1080p.BluRay.DTS-HD.MA.5.1.x264-SPHD", ["1080p", "HDR10", "DTS-HD MA 5.1"], "13.9 GB", True),
        ("Past.Lives.2023.2160p.WEB-DL.DV.HDR10.DDP5.1.H265-FLUX", ["2160p", "Dolby Vision", "DD+ 5.1"], "16.2 GB", False),
        ("Past.Lives.2023.1080p.WEB-DL.DDP5.1.H264-NTb", ["1080p", "DD+ 5.1"], "6.4 GB", False),
    ]
    html = ""
    for name, ch, size, cur in rows:
        chips = "".join(f'<b>{c}</b>' for c in ch)
        tag = '<span class="now">Playing</span>' if cur else f'<span class="ok">{icon("bolt",12)}</span> Instant'
        html += (f'<div class="rr{" cur" if cur else ""}"><div class="t"><span class="rel mono">{name}</span><div class="chips">{chips}</div></div>'
                 f'<div class="s">{tag}<br>{size}</div></div>')
    body = f"""{VIDEO}<div class="dim"></div>
<div class="sheet" style="width:520px"><div class="hd"><h2>Releases</h2><span class="x">{icon('x',18,2)}</span></div>
<p class="note">Switching keeps your place at 46:10.</p><div class="rl">{html}</div></div>"""
    return page_p("Releases", frame_css(915, 412) + PHONE + REL_CSS, body, 915, 412)

# ---- 5 playback info -----------------------------------------------------------------------------
INFO_CSS = """
.info{position:absolute;left:28px;top:24px;width:420px;background:rgba(10,10,12,.86);border-radius:16px;padding:14px 16px;display:flex;flex-direction:column;gap:7px}
.info .hd2{display:flex;justify-content:space-between;align-items:center;margin-bottom:2px}
.info .hd2 b{font-size:13px;font-weight:600}
.kv{display:grid;grid-template-columns:96px 1fr;gap:10px;font-size:12px;align-items:baseline}
.kv dt{color:var(--fg3)}
.kv dd{color:var(--fg);font-family:'DM Mono',ui-monospace,monospace;font-size:11.5px}
.kv dd em{font-style:normal;color:var(--fg2)}
.spark{display:flex;align-items:center;gap:10px}
.spark svg{flex:none}
.bufbar{height:5px;border-radius:3px;background:rgba(245,245,247,.14);width:120px;overflow:hidden}
.bufbar i{display:block;height:100%;width:64%;background:#6fd39a}
"""

def info_phone():
    pts = [14, 18, 16, 22, 26, 21, 19, 24, 30, 27, 23, 20, 25, 28, 22, 18, 21, 26, 24, 19]
    lo, hi = min(pts), max(pts)
    path = " ".join(f"{'M' if i == 0 else 'L'}{i*6:.0f},{20 - (p - lo) / (hi - lo) * 16:.1f}" for i, p in enumerate(pts))
    spark = f'<svg width="114" height="22" viewBox="0 0 114 22"><path d="{path}" fill="none" stroke="#f5f5f7" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round"/></svg>'
    body = f"""{VIDEO}
<div class="info"><div class="hd2"><b>Playback info</b><span class="ok" style="font-size:12px">● Smooth</span></div>
<dl class="kv"><dt>Video</dt><dd>H.264 High · 1920×1036 · 23.976 fps</dd>
<dt>Picture</dt><dd>HDR10 <em>· shown as HDR on this screen</em></dd>
<dt>Audio</dt><dd>DTS-HD MA 5.1 <em>· decoded, stereo out</em></dd>
<dt>Decoder</dt><dd>c2.qti.avc.decoder <em>· hardware</em></dd>
<dt>Bitrate</dt><dd class="spark">{spark}<span>31.4 Mb/s <em>· avg 28.9</em></span></dd>
<dt>Buffer</dt><dd class="spark"><span class="bufbar"><i></i></span><span>38 s ahead</span></dd>
<dt>Network</dt><dd>94 Mb/s <em>· Real-Debrid</em></dd>
<dt>Frames</dt><dd>0 dropped of 66,412</dd></dl></div>{SUB}"""
    return page_p("Playback info", frame_css(915, 412) + PHONE + INFO_CSS + SUB_CSS + ".subline{bottom:40px}", body, 915, 412)

# ---- 6 resume at start ---------------------------------------------------------------------------
RESUME_CSS = """
.resume{position:absolute;left:28px;bottom:28px;display:flex;align-items:center;gap:12px}
.resume .play{height:52px;padding:0 22px}
.resume .play small{font-weight:500;opacity:.6;margin-left:6px}
.resume .sec{height:52px;padding:0 20px}
.count{position:absolute;left:28px;bottom:20px;width:260px;height:2px;border-radius:1px;background:rgba(245,245,247,.2)}
.count i{display:block;width:62%;height:100%;background:var(--fg)}
.rtl{position:absolute;left:28px;bottom:96px}
.rtl h1{font-size:24px;font-weight:600;letter-spacing:-.02em}
.rtl p{font-size:13px;color:var(--fg2);margin-top:2px}
"""

def resume_phone():
    body = f"""{VIDEO}<div class="sc"></div>
<div class="rtl"><h1>Past Lives</h1><p>You stopped at 46:10 · 1 h left</p></div>
<div class="resume"><a class="play">{icon('play',17)}Resume<small>from 46:10</small></a><a class="sec">{icon('rw',18)}Start over</a></div>
<div class="count"><i></i></div>"""
    return page_p("Resume", frame_css(915, 412) + PHONE + RESUME_CSS, body, 915, 412)

# ---- 7 buffering ---------------------------------------------------------------------------------
BUF_CSS = """
.ring{position:absolute;left:50%;top:50%;transform:translate(-50%,-56%);display:flex;flex-direction:column;align-items:center;gap:10px}
.ring .pc{position:relative;width:76px;height:76px;border-radius:38px;background:rgba(0,0,0,.5);display:grid;place-items:center;font-size:17px;font-weight:600;font-variant-numeric:tabular-nums}
.ring svg{position:absolute;inset:0}
.ring p{font-size:13px;color:var(--fg2);text-shadow:0 1px 4px rgba(0,0,0,.8)}
"""

def buffering_phone():
    r = 34; c = 2 * 3.14159 * r
    ring = (f'<svg width="76" height="76" viewBox="0 0 76 76"><circle cx="38" cy="38" r="{r}" fill="none" stroke="rgba(245,245,247,.18)" stroke-width="3"/>'
            f'<circle cx="38" cy="38" r="{r}" fill="none" stroke="#f5f5f7" stroke-width="3" stroke-linecap="round" stroke-dasharray="{c*0.42:.1f} {c:.1f}" transform="rotate(-90 38 38)"/></svg>')
    body = f"""{VIDEO}<div class="sc"></div><div class="dim" style="background:rgba(0,0,0,.3)"></div>{topbar()}
<div class="ring"><span class="pc">{ring}42%</span><p>Loading at 18 Mb/s · this release needs about 31</p></div>{bottom(buf=44)}"""
    return page_p("Buffering", frame_css(915, 412) + PHONE + BUF_CSS, body, 915, 412)

# ---- 8 error -------------------------------------------------------------------------------------
ERR_CSS = """
.err{position:absolute;left:50%;top:50%;transform:translate(-50%,-50%);width:430px;display:flex;flex-direction:column;align-items:center;text-align:center;gap:10px}
.err .ic{width:52px;height:52px;border-radius:26px;background:rgba(242,191,94,.16);color:#f2bf5e;display:grid;place-items:center;margin-bottom:4px}
.err h2{font-size:20px;font-weight:600;letter-spacing:-.015em}
.err p{font-size:13.5px;line-height:1.5;color:var(--fg2)}
.err .row{display:flex;gap:10px;margin-top:8px}
.err .play,.err .sec{height:48px;padding:0 20px;font-size:15px}
"""

def error_phone():
    warn = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M12 4 2.8 19.5h18.4z"/><path d="M12 10v4.2M12 17v.1"/></svg>'
    body = f"""{VIDEO}<div class="dim" style="background:rgba(14,14,16,.86)"></div>
<div class="tl" style="left:28px;top:20px"><span class="ib">{icon('back',22,2)}</span></div>
<div class="err"><span class="ic">{warn}</span><h2>This release stopped working</h2>
<p>The link from AIOStreams no longer answers (error 404). Your place at 46:10 is saved. Another release will pick up from there.</p>
<div class="row"><a class="play">{icon('layers',18)}Choose another release</a><a class="sec">Try again</a></div></div>"""
    return page_p("Error", frame_css(915, 412) + ERR_CSS, body, 915, 412)

# ---- 9 locked ------------------------------------------------------------------------------------
LOCK_CSS = """
.lk{position:absolute;left:50%;bottom:26px;transform:translateX(-50%);height:40px;padding:0 16px;border-radius:20px;background:rgba(0,0,0,.6);display:flex;align-items:center;gap:8px;font-size:13.5px;font-weight:500}
.lk span{color:var(--fg2);font-weight:400}
"""

def locked_phone():
    body = f"""{VIDEO}{SUB}<div class="lk">{icon('lock',17)}Screen locked <span>· hold to unlock</span></div>"""
    return page_p("Locked", frame_css(915, 412) + PHONE + LOCK_CSS + SUB_CSS + ".subline{bottom:84px}", body, 915, 412)

# ---- 10 up next (phase 3) ------------------------------------------------------------------------
UP_CSS = """
.up{position:absolute;right:28px;bottom:28px;width:330px;background:#141416;border-radius:18px;box-shadow:0 24px 60px rgba(0,0,0,.6);overflow:hidden}
.up .im{position:relative;height:150px}
.up .im img{width:100%;height:100%;object-fit:cover}
.up .im .cd{position:absolute;inset:0;display:grid;place-items:center;background:rgba(0,0,0,.28)}
.up .in{padding:12px 14px 14px;display:flex;flex-direction:column;gap:10px}
.up .eyebrow{color:var(--fg2)}
.up h3{font-size:15px;font-weight:600}
.up p{font-size:12.5px;color:var(--fg2)}
.up .row{display:flex;gap:8px}
.up .play{flex:1;height:42px;font-size:14.5px}
.up .sec{height:42px;padding:0 16px;font-size:14.5px}
.credits{position:absolute;left:28px;bottom:28px;font-size:13px;color:var(--fg2)}
"""

def upnext_phone():
    r = 26; c = 2 * 3.14159 * r
    ring = (f'<svg width="64" height="64" viewBox="0 0 64 64"><circle cx="32" cy="32" r="{r}" fill="rgba(0,0,0,.45)" stroke="rgba(245,245,247,.25)" stroke-width="3"/>'
            f'<circle cx="32" cy="32" r="{r}" fill="none" stroke="#f5f5f7" stroke-width="3" stroke-linecap="round" stroke-dasharray="{c*0.65:.1f} {c:.1f}" transform="rotate(-90 32 32)"/>'
            f'<text x="32" y="38" text-anchor="middle" font-family="DM Sans" font-size="17" font-weight="600" fill="#f5f5f7">8</text></svg>')
    body = f"""<img class="v" src="{ep(3)}" alt=""><div class="sc"></div>
<div class="credits">Credits · Severance S2 · E3</div>
<div class="up"><div class="im"><img src="{ep(4)}" alt=""><div class="cd">{ring}</div></div>
<div class="in"><span class="eyebrow">Up next · same release</span><h3>4 · Woe's Hollow</h3><p>51 min · 2160p Dolby Vision, same release group</p>
<div class="row"><a class="play">{icon('play',15)}Play now</a><a class="sec">Not now</a></div></div></div>"""
    return page_p("Up next", frame_css(915, 412) + PHONE + UP_CSS, body, 915, 412)

def ep(n): return f"img/ep-tt11280740-2-{n}.jpg"

# ---- TV: audio and subtitles, playback info, error --------------------------------------------
TV = """
.tl{left:48px;top:32px}
.bot{left:48px;right:48px;bottom:36px}
"""

def tracks_tv():
    audio = "".join(opt_row(t, d, on) for t, d, on in AUDIO)
    subs = "".join(opt_row(t, d, on, s, focus=(i == 1)) for i, (t, d, s, on) in enumerate(SUBS))
    body = f"""{VIDEO}<div class="dim"></div>
<div class="sheet" style="width:600px"><div class="hd" style="padding:28px 28px 6px"><h2 style="font-size:20px">Audio and subtitles</h2></div>
<div class="cols" style="padding:4px 28px 24px;gap:24px"><div class="col"><span class="eyebrow">Audio</span>{audio}<div class="more"><span>Audio delay</span><span>0 ms ›</span></div></div>
<div class="col"><span class="eyebrow">Subtitles</span>{subs}</div></div></div>"""
    return page_p("Audio and subtitles TV", frame_css(960, 540) + TV, body, 960, 540)

def info_tv():
    body = info_phone().split("<body>")[1].split("</body>")[0]
    css = frame_css(960, 540) + TV + INFO_CSS + ".info{left:48px;top:40px;width:440px}" + SUB_CSS + ".subline{bottom:56px;font-size:24px}"
    body = body.replace("1080p · HDR10 · 5.1", "1080p · HDR10 · 5.1 to your receiver").replace("DTS-HD MA 5.1 <em>· decoded, stereo out</em>", "DTS-HD MA 5.1 <em>· sent untouched to the receiver</em>").replace("shown as HDR on this screen", "the TV switched to HDR10").replace("c2.qti.avc.decoder", "OMX.amlogic.avc.decoder.awesome").replace("94 Mb/s", "212 Mb/s")
    body = body.replace('<dt>Frames</dt>', '<dt>Display</dt><dd>1920×1080 @ 23.976 Hz <em>· matched</em></dd><dt>Frames</dt>')
    return page_p("Playback info TV", css, body, 960, 540)

def error_tv():
    body = error_phone().split("<body>")[1].split("</body>")[0].replace('<a class="play">', '<a class="play focus">')
    return page_p("Error TV", frame_css(960, 540) + ERR_CSS + ".err{width:480px}", body, 960, 540)

PHONE_STATES = [
    ("controls", "Playing", "Controls appear on a tap over a dark shade: back, title and format, lock, cast and more; skip back, pause, skip forward; the scrub bar with what is buffered; time played and left; audio and subtitles named in full; Releases; when it ends. Subtitles sit above the controls while they show.", controls_phone),
    ("tracks", "Audio and subtitles", "One sheet for both, from the right, the film still visible beside it. Every choice says what it is in words (Original, Korean and English, DTS-HD MA 5.1; English, Korean dialogue only, forced) and where it came from when an add-on supplied it. One tick per column.", tracks_phone),
    ("more", "More", "A short menu from the top right: speed as one row of choices, picture fit, playback info, sleep timer. Nothing that does not work yet appears in the app.", more_phone),
    ("releases", "Releases while watching", "Switch to another release without leaving: the current one is marked Playing, the others show their facts and size, and switching keeps your place.", releases_phone),
    ("info", "Playback info", "For checking what really plays: codec, resolution and frame rate, HDR and how the screen shows it, audio and whether it is decoded or sent to the receiver, the decoder, bitrate with a live line, buffer ahead, network speed and dropped frames.", info_phone),
    ("resume", "Resume", "Opening a started film offers Resume from where you stopped, with Start over beside it; a line under them counts down, then it resumes on its own.", resume_phone),
    ("buffering", "Buffering", "A ring that fills with the percentage, never a spinner, and an honest line when the connection is the reason.", buffering_phone),
    ("error", "When a release fails", "Says what happened in plain words, that your place is saved, and offers the next step first: choose another release, or try again.", error_phone),
    ("locked", "Locked", "Touches do nothing; one quiet pill says how to unlock. Subtitles keep showing.", locked_phone),
    ("upnext", "Up next (phase 3)", "At the credits of an episode: the next one from the same release group, a countdown on its still, Play now or Not now.", upnext_phone),
]
TV_STATES = [("tracks-tv", "Audio and subtitles on TV", tracks_tv), ("info-tv", "Playback info on TV", info_tv), ("error-tv", "A failed release on TV", error_tv)]
