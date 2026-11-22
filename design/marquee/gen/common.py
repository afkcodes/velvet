"""Shared data and pieces for the Velvet direction mockups."""

IDS = dict(dune="tt15239678", bear="tt14452776", severance="tt11280740", shogun="tt2788316",
           andor="tt9253284", tlou="tt3581920", succession="tt7660850", oppenheimer="tt15398776",
           poorthings="tt14230458", pastlives="tt13238346", batman="tt1877830", kotfm="tt5537002",
           br2049="tt1856101", arrival="tt2543164", anatomy="tt17009710", zone="tt7160372")

NAMES = dict(dune="Dune: Part Two", bear="The Bear", severance="Severance", shogun="Shōgun",
             andor="Andor", tlou="The Last of Us", succession="Succession", oppenheimer="Oppenheimer",
             poorthings="Poor Things", pastlives="Past Lives", batman="The Batman",
             kotfm="Killers of the Flower Moon", br2049="Blade Runner 2049", arrival="Arrival",
             anatomy="Anatomy of a Fall", zone="The Zone of Interest")

YEARS = dict(oppenheimer=2023, poorthings=2023, batman=2022, kotfm=2023, br2049=2017, arrival=2016,
             anatomy=2023, zone=2023, pastlives=2023, andor=2022, tlou=2023, succession=2018,
             shogun=2024, severance=2022, bear=2022, dune=2024)

def poster(k): return f"img/poster-{IDS[k]}.jpg"
def bg(k): return f"img/background-{IDS[k]}.jpg"
def logo(k): return f"img/logo-{IDS[k]}.png"

# Continue watching: key, episode line, time left, progress, the title's own colour (style D)
CONTINUE = [
    ("bear", "S3 · E4 · Violet", "18 min left", 0.42, "#7fb2e5"),
    ("severance", "S2 · E3 · Who Is Alive?", "31 min left", 0.35, "#7fd6c8"),
    ("shogun", "S1 · E6 · Ladies of the Willow World", "12 min left", 0.82, "#e86a55"),
    ("pastlives", "Movie", "1 h 2 min left", 0.41, "#e2a9b8"),
]
MOVIES = ["oppenheimer", "poorthings", "batman", "kotfm", "br2049", "arrival", "anatomy", "zone"]
SERIES = ["andor", "tlou", "succession", "shogun", "severance", "bear"]

DUNE_DESC = ("Paul Atreides unites with Chani and the Fremen while on a path of revenge against "
             "the conspirators who destroyed his family.")
PAST_DESC = ("Nora and Hae Sung, two deeply connected childhood friends, are wrested apart when "
             "Nora's family emigrates from South Korea. Twenty years later they meet again for one week in New York.")

def icon(name, size=22, sw=1.8, fill=False):
    paths = {
        "home": '<path d="M3.5 10.2 12 3.5l8.5 6.7V20a.8.8 0 0 1-.8.8H15v-6.3H9v6.3H4.3a.8.8 0 0 1-.8-.8z"/>',
        "home-f": '<path fill="currentColor" stroke="none" d="M3.5 10.2 12 3.5l8.5 6.7V20a.8.8 0 0 1-.8.8H15v-6.3H9v6.3H4.3a.8.8 0 0 1-.8-.8z"/>',
        "search": '<circle cx="11" cy="11" r="6.5"/><path d="m20 20-4.2-4.2"/>',
        "library": '<rect x="3.5" y="8" width="17" height="12.5" rx="2"/><path d="M6.5 5h11M9 2.5h6"/>',
        "settings": '<path d="M4 7h9M17 7h3M4 17h3M11 17h9"/><circle cx="15" cy="7" r="2.2"/><circle cx="9" cy="17" r="2.2"/>',
        "play": '<path fill="currentColor" stroke="none" d="M7.5 4.6v14.8a1 1 0 0 0 1.5.86l12.3-7.4a1 1 0 0 0 0-1.72L9 3.74a1 1 0 0 0-1.5.86z"/>',
        "plus": '<path d="M12 5v14M5 12h14"/>',
        "info": '<circle cx="12" cy="12" r="8.5"/><path d="M12 11v5.2M12 7.8v.1"/>',
        "chev": '<path d="m9.5 6 6 6-6 6"/>',
        "chevd": '<path d="m6 9.5 6 6 6-6"/>',
        "film": '<rect x="3.5" y="4.5" width="17" height="15" rx="2"/><path d="M7.5 4.5v15M16.5 4.5v15M3.5 9.5h4M3.5 14.5h4M16.5 9.5h4M16.5 14.5h4"/>',
        "cast": '<path d="M3.5 8V6.5a2 2 0 0 1 2-2h13a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H14"/><path d="M3.5 12a8 8 0 0 1 8 8M3.5 16a4 4 0 0 1 4 4M3.5 19.8v.2"/>',
        "dots": '<circle cx="12" cy="5.5" r="1.2" fill="currentColor"/><circle cx="12" cy="12" r="1.2" fill="currentColor"/><circle cx="12" cy="18.5" r="1.2" fill="currentColor"/>',
        "check": '<path d="m5 12.5 4.5 4.5L19 7.5"/>',
        "back": '<path d="m14.5 5.5-6.5 6.5 6.5 6.5"/>',
        "x": '<path d="m6.5 6.5 11 11M17.5 6.5l-11 11"/>',
        "cc": '<rect x="3" y="5.5" width="18" height="13" rx="2.5"/><path d="M10.5 10.2a2.2 2.2 0 1 0 0 3.6M17 10.2a2.2 2.2 0 1 0 0 3.6"/>',
        "audio": '<path d="M4 9.5h3.5L12 5.5v13l-4.5-4H4z"/><path d="M15.5 9a4 4 0 0 1 0 6M18 6.5a7.5 7.5 0 0 1 0 11"/>',
        "pause": '<rect x="6.5" y="5" width="3.6" height="14" rx="1.2" fill="currentColor" stroke="none"/><rect x="13.9" y="5" width="3.6" height="14" rx="1.2" fill="currentColor" stroke="none"/>',
        "rw": '<path d="M4.5 12a7.5 7.5 0 1 0 2.2-5.3"/><path d="M4.5 4.5v3.2h3.2"/>',
        "ff": '<path d="M19.5 12a7.5 7.5 0 1 1-2.2-5.3"/><path d="M19.5 4.5v3.2h-3.2"/>',
        "lock": '<rect x="5" y="10.5" width="14" height="10" rx="2"/><path d="M8.5 10.5V7.8a3.5 3.5 0 0 1 7 0v2.7"/>',
        "bolt": '<path fill="currentColor" stroke="none" d="M13.2 2.8 5.5 13.2h5.3l-1 8 7.7-10.4h-5.3z"/>',
        "layers": '<path d="m12 4 8.5 4.5L12 13 3.5 8.5z"/><path d="m3.5 12.5 8.5 4.5 8.5-4.5"/><path d="m3.5 16.5 8.5 4.5 8.5-4.5"/>',
        "check-c": '<circle cx="12" cy="12" r="8.5"/><path d="m8.3 12.3 2.5 2.5 5-5"/>',
        "check-f": '<circle cx="12" cy="12" r="9" fill="currentColor" stroke="none"/><path d="m8.3 12.3 2.5 2.5 5-5" stroke="#0e0e10"/>',
        "sort": '<path d="M7 5v14M4 16l3 3 3-3M17 19V5M14 8l3-3 3 3"/>',
        "user": '<circle cx="12" cy="8.5" r="3.8"/><path d="M4.8 20a7.2 7.2 0 0 1 14.4 0"/>',
        "delete": '<path d="M9 5.5h10.5a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H9l-5.5-6.5z"/><path d="m12 9.5 4 5M16 9.5l-4 5"/>',
    }
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" '
            f'stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">{paths[name]}</svg>')

STATUS = ('<div class="sb"><span class="sbt">21:10</span><span class="sbi">'
          '<svg width="17" height="11" viewBox="0 0 17 11"><rect x="0" y="7" width="3" height="4" rx="1" fill="currentColor"/>'
          '<rect x="4.5" y="5" width="3" height="6" rx="1" fill="currentColor"/><rect x="9" y="2.5" width="3" height="8.5" rx="1" fill="currentColor"/>'
          '<rect x="13.5" y="0" width="3" height="11" rx="1" fill="currentColor"/></svg>'
          '<svg width="15" height="11" viewBox="0 0 15 11"><path d="M7.5 10.5 0.8 3.8a9.5 9.5 0 0 1 13.4 0z" fill="currentColor"/></svg>'
          '<svg width="25" height="12" viewBox="0 0 25 12"><rect x=".5" y=".5" width="21" height="11" rx="3" fill="none" stroke="currentColor" opacity=".5"/>'
          '<rect x="2" y="2" width="15" height="8" rx="1.6" fill="currentColor"/><rect x="22.5" y="4" width="2" height="4" rx="1" fill="currentColor" opacity=".5"/></svg>'
          '</span></div>')

STATUS_CSS = """
.sb{height:36px;display:flex;align-items:center;justify-content:space-between;padding:0 24px 0 26px;font-size:14px;font-weight:600;letter-spacing:.01em}
.sbi{display:flex;gap:6px;align-items:center}
.gh{position:absolute;bottom:8px;left:50%;width:110px;height:4px;margin-left:-55px;border-radius:2px;background:currentColor;opacity:.55}
"""

def page(title, fonts, css, body, tv=False):
    size = "width:960px;height:540px;overflow:hidden" if tv else "width:412px;min-height:915px"
    return f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width={960 if tv else 412}">
<title>{title}</title>
<link rel="preconnect" href="https://fonts.googleapis.com"><link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?{fonts}&display=swap">
<style>
*{{box-sizing:border-box;margin:0;padding:0}}
html{{color-scheme:dark}}
body{{{size};position:relative;-webkit-font-smoothing:antialiased;text-rendering:optimizeLegibility}}
img{{display:block}}
a{{color:inherit;text-decoration:none}}
::-webkit-scrollbar{{display:none}}
{STATUS_CSS if not tv else ''}
{css}
</style></head><body>
{body}
</body></html>"""
