/* Writing Hebrew text on a canvas: breaking it into lines, colours, a colour behind the words, and where it stands. */
(function () {
  'use strict';
  const T = window.T;
  const FONT = 'px Rubik, sans-serif';
  const LINE = 1.36;

  T.canvasFont = (g, px, weight) => { g.font = (weight || 500) + ' ' + px + FONT; };

  /** The lines of a text for this width (the canvas's font is already set). A word wider than the line is broken. */
  T.wrapText = (g, text, max) => {
    const out = [];
    String(text || '').split('\n').forEach((para) => {
      let line = '';
      para.split(' ').forEach((word) => {
        let w = word;
        const t = line ? line + ' ' + w : w;
        if (g.measureText(t).width <= max) { line = t; return; }
        if (line) { out.push(line); line = ''; }
        while (g.measureText(w).width > max && w.length > 1) {
          let n = Math.max(1, Math.floor(w.length * max / g.measureText(w).width));
          while (n > 1 && g.measureText(w.slice(0, n)).width > max) n--;
          out.push(w.slice(0, n));
          w = w.slice(n);
        }
        line = w;
      });
      out.push(line);
    });
    return out;
  };

  /** Hebrew or English: by the first letter. */
  const side = (g, line) => {
    const m = /[A-Za-z\u0590-\u05FF\u0600-\u06FF]/.exec(line);
    try { g.direction = m && /[A-Za-z]/.test(m[0]) ? 'ltr' : 'rtl'; } catch (e) { /* old WebView */ }
  };

  /**
   * Draws lines inside a box {x, y, w, h}. sty: T.sty's {c, m, h, v, b}; dx, dy = moved from there.
   * Returns where it stands: {x, y, w, h}.
   */
  T.paintLines = (g, lines, px, sty, box, dx, dy) => {
    const s = sty || {}, lh = px * LINE, total = lines.length * lh;
    const x0 = box.x + (dx || 0), y0 = (s.v === 1 ? box.y : s.v === 2 ? box.y + box.h - total : box.y + (box.h - total) / 2) + (dy || 0);
    const at = s.h === 1 ? x0 + box.w : s.h === 2 ? x0 : x0 + box.w / 2;
    const mark = T.sty.MARKS[s.m || 0];
    T.canvasFont(g, px, s.b ? 800 : 500);
    g.textAlign = s.h === 1 ? 'right' : s.h === 2 ? 'left' : 'center';
    g.textBaseline = 'middle';
    let wide = 0;
    lines.forEach((l, i) => {
      const w = g.measureText(l).width, y = y0 + (i + 0.5) * lh;
      wide = Math.max(wide, w);
      if (mark && l.trim()) {
        const left = s.h === 1 ? at - w : s.h === 2 ? at : at - w / 2;
        g.fillStyle = mark;
        g.fillRect(left - px * 0.25, y - lh / 2, w + px * 0.5, lh + 0.5);
      }
    });
    g.fillStyle = T.sty.INKS[s.c || 0];
    if (box.shadow && !mark) { g.shadowColor = 'rgba(0,0,0,0.55)'; g.shadowBlur = px * 0.18; }
    lines.forEach((l, i) => { side(g, l); g.fillText(l, at, y0 + (i + 0.5) * lh); });
    g.shadowColor = 'transparent'; g.shadowBlur = 0;
    return { x: s.h === 1 ? at - wide : s.h === 2 ? at : at - wide / 2, y: y0, w: wide, h: total };
  };

  /** The biggest size (from px down to min) in which the whole text fits the box; ok = it fits. */
  T.fitText = (g, text, sty, box, px, min) => {
    let size = px, lines = [];
    const n = (text || '').length;
    if (n > 2500) size = Math.min(size, min + 4); // surely small: no need to try them all
    for (;;) {
      T.canvasFont(g, size, sty && sty.b ? 800 : 500);
      lines = T.wrapText(g, text, box.w);
      if (lines.length * size * LINE <= box.h) return { px: size, lines, ok: true };
      if (size <= min) return { px: size, lines, ok: false, per: Math.max(1, Math.floor(box.h / (size * LINE))) };
      size = Math.max(min, Math.round(size * 0.9));
    }
  };
})();
