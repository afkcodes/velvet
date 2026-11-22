function runVerify() {
  const st = document.createElement('style'); st.textContent = '*,*::before,*::after{transition:none!important;animation-duration:0s!important;animation-delay:0s!important}'; document.head.appendChild(st);
  const TEXT = 'h1,h2,h3,.t1,.t2,.meta,.plot,.cue,.ssum,.sub,.eyebrow,.chip,.tn,.stab,.hep,.hprog,.status,.cast,.conseq,.sphead,.legend,.help,.lb,.hp,.sn,.tier,.srct,.k,.qf,.voice,.sortl,.rm,.sz,.st,.raw,.fit,.btn,.cb,.pchip,.upn,.pinfo,.clock,.ends,.spill-chip,.scrub,.ept,.code,.wait,.steps,.qrbox,.newchip,.val,.adi,.tagx,.rq,.spfoot,.empty-note';
  const R0 = el => el.getBoundingClientRect();
  // visible rect: clipped by any overflow-hidden scroller it sits in
  const R = el => { let r = R0(el); const v = el.closest && el.closest('.vs'); if (v && v !== el) { const c = R0(v); r = { left: Math.max(r.left, c.left), right: Math.min(r.right, c.right), top: Math.max(r.top, c.top), bottom: Math.min(r.bottom, c.bottom) }; r.width = Math.max(0, r.right - r.left); r.height = Math.max(0, r.bottom - r.top); } return r; };
  const ov = (a, b) => { const w = Math.min(a.right, b.right) - Math.max(a.left, b.left), h = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top); return w > 0 && h > 0 ? [w, h] : null; };
  const op = el => { let o = 1, n = el; while (n && n !== document.body) { const cs = getComputedStyle(n); if (cs.display === 'none' || cs.visibility === 'hidden') return 0; o *= +cs.opacity; n = n.parentElement; } return o; };
  const name = el => (el.dataset && (el.dataset.act || el.dataset.pact)) || (el.className && String(el.className).split(' ').slice(0, 2).join('.')) + ':' + (el.textContent || '').trim().slice(0, 24);
  const issues = new Map();
  const parse = c => { const m = c && c.match(/rgba?\(([^)]+)\)/); if (!m) return null; const v = m[1].split(/[ ,\/]+/).filter(Boolean).map(Number); return { r: v[0], g: v[1], b: v[2], a: v.length > 3 ? v[3] : 1 }; };
  const lin = c => { c /= 255; return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4); };
  const L = c => .2126 * lin(c.r) + .7152 * lin(c.g) + .0722 * lin(c.b);
  const over = (fg, bg, a) => ({ r: fg.r * a + bg.r * (1 - a), g: fg.g * a + bg.g * (1 - a), b: fg.b * a + bg.b * (1 - a) });
  const bgOf = el => { let bg = { r: 0, g: 0, b: 0 }; const stack = []; for (let n = el; n && n !== document.body; n = n.parentElement) { const c = parse(getComputedStyle(n).backgroundColor); if (c && c.a > 0) stack.push(c); if (c && c.a >= .99) break; } for (let i = stack.length - 1; i >= 0; i--) bg = over(stack[i], bg, stack[i].a); return bg; };
  const contrast = (root, where) => {
    const seen = new Set(), tw = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
    for (let t = tw.nextNode(); t; t = tw.nextNode()) {
      const el = t.parentElement; if (!el || seen.has(el) || !t.textContent.trim()) continue; seen.add(el);
      if (el.closest('.empty, :disabled, .gone, [hidden], .sb, .halo, .toast:not(.on), .ptoast:not(.on), .k, .code')) continue;
      const r = R0(el); if (r.width < 2 || r.height < 2) continue;
      const o = op(el); if (o < .05) continue;
      const cs = getComputedStyle(el), fg = parse(cs.color); if (!fg) continue;
      const bg = bgOf(el), eff = over(fg, bg, fg.a * o);
      const cr = (Math.max(L(eff), L(bg)) + .05) / (Math.min(L(eff), L(bg)) + .05);
      const px = parseFloat(cs.fontSize), big = px >= (where === 'ph' ? 18 : 24) || el.classList.contains('i') || (parseInt(cs.fontWeight) >= 700 && px >= (where === 'ph' ? 14 : 19));
      if (cr < (big ? 3 : 4.5)) add(`contrast|${where}|${name(el)}`, `contrast ${cr.toFixed(2)}:1 (${big ? 'needs 3' : 'needs 4.5'})`);
    }
  };
  const add = (k, v) => { if (!issues.has(k)) issues.set(k, v); };
  const s = tvScale, tvR = R(tv);
  const modes = ['light', 'lens', 'depth'];
  for (const m of modes) {
    setFx(m);
    JUMPS.tv.forEach(([label, go], ji) => {
      go();
      const scr = document.querySelector('#scr').firstElementChild;
      const fs = [...scr.querySelectorAll('.f')].filter(e => e.offsetParent);
      for (const f of fs) {
        setFocus(f, true);
        const vis = scr.querySelector('.card.lit') || f;
        const r = R(vis);
        // clipping by scrolling containers
        const vs = f.closest('.vs');
        if (vs) { const v = R0(vs); const r = R0(vis); if (r.left < v.left - 1 || r.right > v.right + 1 || (r.top < v.top - 1 && r.bottom > v.top) ) add(`${m}|${label}|clip|${name(f)}`, `clipped by list edge (${Math.round((v.left - r.left) / s)}px L, ${Math.round((r.right - v.right) / s)}px R, ${Math.round((v.top - r.top) / s)}px T)`); }
        // glow and shadow of a lit card must not be cut by any clipping ancestor
        if (vis.classList.contains('card')) {
          const g = R0(vis), pad = 60 * s, G = { left: g.left - pad, right: g.right + pad, top: g.top - pad, bottom: g.bottom + pad };
          for (let a = vis.parentElement; a && a !== tv; a = a.parentElement) {
            const cs = getComputedStyle(a);
            const clips = cs.overflowX !== 'visible' || cs.overflowY !== 'visible' || (cs.maskImage && cs.maskImage !== 'none') || (cs.webkitMaskImage && cs.webkitMaskImage !== 'none');
            if (!clips) continue;
            const ar = R0(a), cut = [];
            if (G.left < ar.left - 2 && ar.left > tvR.left + 2) cut.push('left');
            if (G.right > ar.right + 2 && ar.right < tvR.right - 2) cut.push('right');
            if (G.top < ar.top - 2 && ar.top > tvR.top + 2) cut.push('top');
            if (G.bottom > ar.bottom + 2 && ar.bottom < tvR.bottom - 2) cut.push('bottom');
            if (cut.length) add(`${m}|${label}|glowclip|${name(f)}|${name(a)}`, `glow cut at ${cut.join('+')} by ${name(a)}`);
          }
        }
        // faded margin for rows
        if (f.closest('.rows, .deps') && r.left < tvR.left + 104 * s - 2 && r.right > tvR.left + 120 * s) add(`${m}|${label}|edge|${name(f)}`, `focused item reaches into faded left margin by ${Math.round((tvR.left + 120 * s - r.left) / s)}px`);
        if (r.right > tvR.right + 2 && !f.closest('.track')) add(`${m}|${label}|offscreen|${name(f)}`, 'past right edge of TV');
        if (fs.indexOf(f) % 4 === 0) contrast(scr, 'tv:' + m + ':' + label);
        // overlap with text and other controls
        for (const t of scr.querySelectorAll(TEXT + ',.f')) {
          if (t === f || f.contains(t) || t.contains(f) || vis.contains(t) || t.contains(vis)) continue;
          const tr = R(t); if (tr.width < 2 || tr.height < 2) continue;
          if (tr.right < tvR.left || tr.left > tvR.right) continue;
          const o = ov(r, tr); if (!o || o[0] < 3 * s || o[1] < 3 * s) continue;
          if (op(t) < .2) continue;
          add(`${m}|${label}|overlap|${name(f)}|${name(t)}`, `focused overlaps "${name(t)}" by ${Math.round(o[0] / s)}x${Math.round(o[1] / s)}px`);
        }
      }
    });
  }
  // static text-on-text overlaps, TV and phone
  const staticCheck = (dev) => {
    const list = dev === 'tv' ? JUMPS.tv : JUMPS.ph;
    list.forEach(([label, go]) => {
      go();
      const root = dev === 'tv' ? document.querySelector('#scr') : document.querySelector('#ph');
      const els = [...root.querySelectorAll(TEXT + ',.f,.pcw,.ppost,.pep,.prel,.pres,.pli,.pgi,.pbtn,.p3 button,.ptiers,.psrc,.pconn,.pfield,.pacc,.phc,.pdb .hlogo,.shh')].filter(e => op(e) > .2 && R(e).width > 1);
      for (let i = 0; i < els.length; i++) for (let j = i + 1; j < els.length; j++) {
        const a = els[i], b = els[j]; if (a.contains(b) || b.contains(a)) continue;
        const o = ov(R(a), R(b)); if (!o || o[0] < 3 || o[1] < 3) continue;
        // phone: ignore things under the bottom nav / sheet scrim on purpose
        if (dev === 'ph' && (a.closest('.pnav') || b.closest('.pnav') || a.closest('.sheet') !== b.closest('.sheet'))) continue;
        add(`static|${dev}|${label}|${name(a)}|${name(b)}`, `overlap ${Math.round(o[0])}x${Math.round(o[1])}px`);
      }
      contrast(root, dev === 'tv' ? 'tv:' + label : 'ph');
      if (dev === 'ph') { const pr = R(document.querySelector('#ph')); root.querySelectorAll('*').forEach(e => { const r = R(e); if (r.width > 0 && r.right > pr.right + 1 && !e.closest('.prow,.psrc,.pchips') && op(e) > .2) add(`static|ph|${label}|hscroll|${name(e)}`, `sticks out ${Math.round(r.right - pr.right)}px`); }); }
    });
  };
  staticCheck('tv'); setMode('ph'); staticCheck('ph'); setMode('tv');
  return [...issues.entries()].map(([k, v]) => k + '  ->  ' + v).join('\n') || 'NO ISSUES';
}
