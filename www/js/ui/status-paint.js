/* Draws a status like a real screenshot of it: the bars on top, the picture, name and time, and all of the text – smaller
   when it is long, and over several pictures when it is very long. For saving, and for the "סטטוס" group.
   T.statusShots(item, owner, {i, n}) → Promise of canvases. */
(function () {
  'use strict';
  const T = window.T;
  const W = 720, H = 1280, TOP = 150, SMALL = 24;

  const load = (url) => new Promise((res) => { if (!url) { res(null); return; } const im = new Image(); im.onload = () => res(im); im.onerror = () => res(null); im.src = url; });
  const picOf = (k) => (k ? T.D.image(k).then(load, () => null) : Promise.resolve(null));

  const sheet = () => {
    const c = document.createElement('canvas');
    c.width = W; c.height = H;
    return c;
  };

  /** What is above the status on the screen: bars, back arrow, profile picture, name and time. */
  const head = (g, it, p, face, pos) => {
    const n = Math.max(1, Math.min(30, pos.n || 1)), at = pos.i || 0, gap = 6, w = (W - 32 - gap * (n - 1)) / n;
    const shade = g.createLinearGradient(0, 0, 0, TOP + 30);
    shade.addColorStop(0, 'rgba(0,0,0,0.45)'); shade.addColorStop(1, 'rgba(0,0,0,0)');
    g.fillStyle = shade; g.fillRect(0, 0, W, TOP + 30);
    for (let i = 0; i < n; i++) { g.fillStyle = i <= at ? '#fff' : 'rgba(255,255,255,0.35)'; g.fillRect(W - 16 - (i + 1) * w - i * gap, 16, w, 6); }
    const cy = 82, r = 38, cx = W - 100;
    g.strokeStyle = '#fff'; g.lineWidth = 5; g.lineCap = 'round'; g.lineJoin = 'round';
    g.beginPath(); g.moveTo(W - 42, cy - 14); g.lineTo(W - 28, cy); g.lineTo(W - 42, cy + 14); g.stroke(); // the back arrow
    g.save();
    g.beginPath(); g.arc(cx, cy, r, 0, Math.PI * 2); g.closePath(); g.clip();
    if (face) {
      const s = Math.min(face.naturalWidth, face.naturalHeight);
      g.drawImage(face, (face.naturalWidth - s) / 2, (face.naturalHeight - s) / 2, s, s, cx - r, cy - r, r * 2, r * 2);
    } else {
      g.fillStyle = T.color(p.id); g.fillRect(cx - r, cy - r, r * 2, r * 2);
      T.canvasFont(g, 30, 700); g.fillStyle = '#fff'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText(T.initials(p.n), cx, cy + 2);
    }
    g.restore();
    g.textAlign = 'right'; g.textBaseline = 'middle'; g.fillStyle = '#fff';
    try { g.direction = 'rtl'; } catch (e) { /* old WebView */ }
    T.canvasFont(g, 32, 700);
    let name = p.n || 'בחור שעוד לא נרשם';
    while (name.length > 3 && g.measureText(name).width > W - 260) name = name.slice(0, -2);
    g.fillText(name, cx - r - 18, cy - 16);
    if (T.vip && T.vip.is(p.id)) tick(g, cx - r - 18 - g.measureText(name).width - 26, cy - 16);
    T.canvasFont(g, 24, 400); g.fillStyle = 'rgba(255,255,255,0.85)';
    const d = new Date(it.t);
    g.fillText(T.dayName(it.t) + ' ' + d.getDate() + '/' + (d.getMonth() + 1) + ' ' + T.clock(it.t), cx - r - 18, cy + 20);
    g.fillStyle = '#fff';
    [-10, 0, 10].forEach((y) => { g.beginPath(); g.arc(34, cy + y, 3.6, 0, 7); g.fill(); }); // ⋮
  };
  const tick = (g, x, y) => {
    g.fillStyle = '#1F8FFF'; g.beginPath(); g.arc(x, y, 14, 0, 7); g.fill();
    g.strokeStyle = '#fff'; g.lineWidth = 4; g.beginPath(); g.moveTo(x - 6, y); g.lineTo(x - 1, y + 5); g.lineTo(x + 7, y - 5); g.stroke();
  };

  /** Which one of several pictures this is. */
  const pageNo = (g, i, n) => {
    if (n < 2) return;
    T.canvasFont(g, 24, 700); g.textAlign = 'center'; g.textBaseline = 'middle';
    const t = (i + 1) + ' / ' + n;
    try { g.direction = 'ltr'; } catch (e) { /* old WebView */ }
    g.fillStyle = 'rgba(0,0,0,0.45)'; g.fillRect(W / 2 - 60, H - 48, 120, 36);
    g.fillStyle = '#fff'; g.fillText(t, W / 2, H - 30);
  };

  const wave = (g, it, y) => {
    const w = it.wv || '4334543345433454334543345433454334543345', bw = 560 / w.length;
    g.fillStyle = '#fff';
    for (let i = 0; i < w.length; i++) { const h = 14 + +w.charAt(i) * 16; g.fillRect(W - 80 - (i + 1) * bw + 3, y - h / 2, bw - 6, h); }
    T.canvasFont(g, 30, 600); g.textAlign = 'center'; g.textBaseline = 'middle';
    g.fillText('🎵 ' + (it.nm ? it.nm.slice(0, 34) + ' · ' : '') + T.playTime(it.vo), W / 2, y + 130);
  };

  T.statusShots = (it, a, pos) => {
    const p = T.D.person(a), px = 46 * T.sty.size(it.sty);
    return Promise.all([it.img ? picOf(it.k) : null, picOf(p.ph)]).then((r) => {
      const im = r[0], face = r[1], out = [];
      const page = (paint) => { const c = sheet(), g = c.getContext('2d'); paint(g); head(g, it, p, face, pos || {}); out.push([c, g]); };
      const dark = it.img;
      const bg = (g) => { if (dark) { g.fillStyle = '#000'; g.fillRect(0, 0, W, H); } else T.paintBg(g, it.bg, W, H); };
      const probe = sheet().getContext('2d');

      if (it.img) {
        // the picture, and what is written under it; the text gets up to a third of the height
        const box = { x: 40, y: 0, w: W - 80, h: 400 }, f = it.x ? T.fitText(probe, it.x, null, box, 34, SMALL) : null;
        const first = f ? (f.ok ? f.lines : f.lines.slice(0, f.per)) : [], capH = f ? first.length * f.px * 1.36 + 48 : 0;
        page((g) => {
          bg(g);
          if (im) {
            const k = Math.min(W / im.naturalWidth, (H - (capH > 180 ? capH : 0)) / im.naturalHeight), w = im.naturalWidth * k, h = im.naturalHeight * k;
            g.drawImage(im, (W - w) / 2, (H - (capH > 180 ? capH : 0) - h) / 2, w, h);
          }
          if (f) { g.fillStyle = 'rgba(0,0,0,0.6)'; g.fillRect(0, H - capH, W, capH); T.paintLines(g, first, f.px, null, { x: 40, y: H - capH + 18, w: W - 80, h: capH - 36 }); }
        });
        if (f && !f.ok) rest(f.lines.slice(f.per), f.px, null);
      } else {
        const y = TOP + 10, box = { x: 44, y, w: W - 88, h: H - y - 70 };
        if (it.vo) { box.y = 760; box.h = H - 760 - 70; }
        const f = it.x ? T.fitText(probe, it.x, it.sty, box, px, SMALL) : { ok: true, lines: [], px };
        page((g) => { bg(g); if (it.vo) wave(g, it, 520); T.paintLines(g, f.ok ? f.lines : f.lines.slice(0, f.per), f.px, it.sty, box); });
        if (!f.ok) rest(f.lines.slice(f.per), f.px, it.sty);
      }

      function rest(lines, size, sty) {
        const box = { x: 44, y: TOP + 10, w: W - 88, h: H - TOP - 80 }, per = Math.floor(box.h / (size * 1.36));
        for (let i = 0; i < lines.length; i += per) page((g) => { bg(g); T.paintLines(g, lines.slice(i, i + per), size, Object.assign({}, sty, { v: 1 }), box); });
      }
      out.forEach((o, i) => pageNo(o[1], i, out.length));
      return out.map((o) => o[0]);
    });
  };
})();
