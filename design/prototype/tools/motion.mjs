// Records the focused card's x position on every animation frame after pressing → in a row,
// in real time, and reports reversals, overshoot and late movement (the "jump").
// usage: node tools/motion.mjs [lens|light|depth]
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
const mode = process.argv[2] || 'lens';
const dir = path.dirname(path.dirname(fileURLToPath(import.meta.url)));
const port = 9333 + Math.floor(Math.random() * 400);
const chrome = spawn('/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', ['--headless=new', '--disable-gpu', `--remote-debugging-port=${port}`, '--allow-file-access-from-files', '--window-size=1990,1180', '--user-data-dir=' + path.join(process.env.TMPDIR || '/tmp', 'velvet-motion-' + port), 'about:blank'], { stdio: 'ignore' });
const sleep = ms => new Promise(r => setTimeout(r, ms));
let ws;
try {
  let list;
  for (let i = 0; i < 50 && !list; i++) { await sleep(150); try { list = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json(); } catch {} }
  const page = list.find(t => t.type === 'page');
  ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise(r => ws.onopen = r);
  let id = 0; const pending = new Map();
  ws.onmessage = e => { const m = JSON.parse(e.data); if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); } };
  const send = (method, params = {}) => new Promise(r => { const i = ++id; pending.set(i, r); ws.send(JSON.stringify({ id: i, method, params })); });
  await send('Page.navigate', { url: 'file://' + path.join(dir, '_preview.html') + '#tv-home' });
  await sleep(3500);
  const expr = `(async () => {
    setFx('${mode}');
    const row = document.querySelectorAll('.rows .row')[1];
    setFocus(row.querySelector('.track > *'), true);
    await new Promise(r => setTimeout(r, 900));
    const out = [];
    for (let step = 0; step < 4; step++) {
      tvKey('ArrowRight');
      const el = cur, card = el.classList.contains('card') ? el : el.querySelector('.card');
      const t0 = performance.now(), xs = [];
      await new Promise(done => { const tick = () => { const t = performance.now() - t0; xs.push([Math.round(t), card.getBoundingClientRect().left / tvScale]); if (t < 1100) requestAnimationFrame(tick); else done(); }; requestAnimationFrame(tick); });
      out.push(xs);
    }
    return JSON.stringify(out);
  })()`;
  const res = await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true });
  const steps = JSON.parse(res.result.result.value);
  steps.forEach((xs, i) => {
    const end = xs[xs.length - 1][1], start = xs[0][1];
    let reversals = 0, lastSign = 0, overshoot = 0, late = 0, settle = 0;
    for (let k = 1; k < xs.length; k++) {
      const d = xs[k][1] - xs[k - 1][1];
      if (Math.abs(d) > 0.3) { const sg = Math.sign(d); if (lastSign && sg !== lastSign) reversals++; lastSign = sg; }
      if (Math.abs(xs[k][1] - end) > 1) settle = xs[k][0];
      if (xs[k][0] > 600) late = Math.max(late, Math.abs(xs[k][1] - xs[k - 1][1]));
    }
    const travelDir = Math.sign(end - start) || 1;
    for (const [, x] of xs) overshoot = Math.max(overshoot, (x - end) * -travelDir * -1 > 0 ? Math.abs(x - end) * ((x - end) * travelDir > 0 ? 1 : 0) : 0);
    console.log(`step ${i + 1}: ${Math.round(start)} -> ${Math.round(end)}px | direction reversals ${reversals} | overshoot ${overshoot.toFixed(1)}px | settles at ${settle}ms | movement after 600ms ${late.toFixed(1)}px/frame`);
  });
} finally { try { ws && ws.close(); } catch {} chrome.kill('SIGKILL'); }
