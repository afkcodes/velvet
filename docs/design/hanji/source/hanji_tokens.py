"""hanji's colour maths, ported 1:1 from packages/tokens/src (palette.ts, color.ts, css.ts)."""
def ph(h): h = h.lstrip('#'); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))
def th(c): return '#' + ''.join(f'{max(0, min(255, round(v))):02x}' for v in c)
def blend(b, o, t): b, o = ph(b), ph(o); return th(tuple(b[i] + (o[i] - b[i]) * t for i in range(3)))
def lum(h): r, g, b = ph(h); return (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255
def lin(v): v /= 255; return v / 12.92 if v <= .03928 else ((v + .055) / 1.055) ** 2.4
def rl(h): r, g, b = ph(h) if isinstance(h, str) else h; return .2126 * lin(r) + .7152 * lin(g) + .0722 * lin(b)
def cr(a, b): A, B = rl(a), rl(b); return (max(A, B) + .05) / (min(A, B) + .05)
def readable(color, grounds, soft=.14, mn=4.5):
    tints = [x for g in grounds for x in (g, blend(g, color, soft))]
    target = '#ffffff' if all(lum(g) < .5 for g in grounds) else '#000000'
    ok = lambda c: all(cr(c, t) >= mn for t in tints)
    if ok(color): return color
    for i in range(1, 51):
        c = blend(color, target, i * .02)
        if ok(c): return c
    return target
import math
def oklab(h):
    r, g, b = (lin(v) for v in ph(h))
    l = (0.4122214708*r + 0.5363325363*g + 0.0514459929*b) ** (1/3); m = (0.2119034982*r + 0.6806995451*g + 0.1073969566*b) ** (1/3); s = (0.0883024619*r + 0.2817188376*g + 0.6299787005*b) ** (1/3)
    return (0.2104542553*l + 0.793617785*m - 0.0040720468*s, 1.9779984951*l - 2.428592205*m + 0.4505937099*s, 0.0259040371*l + 0.7827717662*m - 0.808675766*s)
def dE(x, y): p, q = oklab(x), oklab(y); return math.dist(p, q)
PAPERS = {'paper': '#f0ece3', 'ink': '#000000', 'charcoal': '#111114'}
FG = {'paper': '#16130f', 'ink': '#f4f2ef', 'charcoal': '#f1efec'}
ACCENTS = {'iris': ('#5a45c9', '#8e7bf0'), 'violet': ('#8b33c4', '#c083e8'), 'rose': ('#c81e56', '#f5789f'), 'scarlet': ('#b81f18', '#ff5a52'),
           'ember': ('#c4441a', '#ff7a4d'), 'amber': ('#9a6b00', '#f5c044'), 'lime': ('#5c7a00', '#b8d94a'), 'moss': ('#237a46', '#6fcf97'),
           'teal': ('#0f7f76', '#4fd1c5'), 'azure': ('#0a6e93', '#62c4e8'), 'cobalt': ('#2848c9', '#7e9bff'), 'mono': ('#2a2622', '#e8e6e2')}
STATUS = {'success': ACCENTS['moss'], 'warning': ACCENTS['amber'], 'info': ACCENTS['azure']}
DANGER = ('#c4321f', '#ff6b5e')
def text_ramp(ramp, soft=.14):
    return readable(ramp[0], [PAPERS['paper']], soft), readable(ramp[1], [PAPERS['charcoal'], PAPERS['ink']], soft)
def tone(paper): return 0 if paper == 'paper' else 1
