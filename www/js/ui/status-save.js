/* A status as a picture for the gallery: "clean" (only the picture or the text on its colour) or "full" (with the name,
   the time and the caption, like on the screen). */
(function () {
  'use strict';
  const T = window.T;
  const W = 720, H = 1280;

  const lines = (g, text, max) => {
    const out = [];
    String(text || '').split('\n').forEach((para) => {
      let line = '';
      para.split(' ').forEach((w) => {
        const t = line ? line + ' ' + w : w;
        if (g.measureText(t).width > max && line) { out.push(line); line = w; } else line = t;
      });
      out.push(line);
    });
    return out;
  };
  const write = (g, text, y, size, max, weight) => {
    g.font = (weight || 'normal') + ' ' + size + 'px Rubik, sans-serif';
    const ls = lines(g, text, max);
    ls.forEach((l, i) => g.fillText(l, W / 2, y + i * size * 1.35));
    return ls.length * size * 1.35;
  };
  const load = (url) => new Promise((res) => { const im = new Image(); im.onload = () => res(im); im.onerror = () => res(null); im.src = url; });

  /** it: the status item; a: its owner. Resolves the JPEG as Base64 (or ''). */
  T.statusImage = (it, a, full) => (it.img ? T.D.image(it.k) : Promise.resolve('')).then((url) => {
    if (it.img && !full) return url ? url.split('base64,')[1] : ''; // the picture itself, as it came
    return (url ? load(url) : Promise.resolve(null)).then((im) => {
      const c = document.createElement('canvas');
      c.width = W; c.height = H;
      const g = c.getContext('2d');
      g.fillStyle = it.img ? '#000' : T.ST_COLORS[(it.bg || 0) % T.ST_COLORS.length];
      g.fillRect(0, 0, W, H);
      try { g.direction = 'rtl'; } catch (e) { /* old WebView */ }
      g.textAlign = 'center';
      g.textBaseline = 'middle';
      g.fillStyle = '#fff';
      if (im) {
        const k = Math.min(W / im.naturalWidth, H / im.naturalHeight);
        const w = im.naturalWidth * k, h = im.naturalHeight * k;
        g.drawImage(im, (W - w) / 2, (H - h) / 2, w, h);
      } else {
        g.font = '52px Rubik, sans-serif';
        const n = lines(g, it.x, W - 120).length;
        write(g, it.x, H / 2 - (n - 1) * 52 * 1.35 / 2, 52, W - 120);
      }
      if (full) {
        const grad = g.createLinearGradient(0, 0, 0, 200);
        grad.addColorStop(0, 'rgba(0,0,0,0.55)'); grad.addColorStop(1, 'rgba(0,0,0,0)');
        g.fillStyle = grad; g.fillRect(0, 0, W, 200);
        g.fillStyle = '#fff';
        write(g, a === T.D.view.me ? T.D.name(a) || 'הסטטוס שלי' : T.D.name(a), 64, 34, W - 80, 'bold');
        g.fillStyle = 'rgba(255,255,255,0.85)';
        write(g, T.dayName(it.t) + ' ' + T.clock(it.t), 110, 26, W - 80);
        if (it.img && it.x) {
          g.font = '30px Rubik, sans-serif';
          const n = lines(g, it.x, W - 100).length, h = n * 30 * 1.35 + 40;
          g.fillStyle = 'rgba(0,0,0,0.55)'; g.fillRect(0, H - h, W, h);
          g.fillStyle = '#fff';
          write(g, it.x, H - h + 20 + 30 * 1.35 / 2, 30, W - 100);
        }
      }
      return c.toDataURL('image/jpeg', 0.88).split(',')[1];
    });
  });

  T.saveStatus = (it, a) => T.menu('שמירת הסטטוס בגלריה', [
    { label: it.img ? 'רק התמונה' : 'רק הטקסט על הרקע', ic: 'image', act: () => T.statusImage(it, a, false).then((b64) => T.saveImage({ b64, name: 'status' })) },
    { label: 'עם השם, השעה והכיתוב', ic: 'user', act: () => T.statusImage(it, a, true).then((b64) => T.saveImage({ b64, name: 'status' })) }
  ]);
})();
