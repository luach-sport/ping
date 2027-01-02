/* Styled text: its colour, a colour behind the words, size, bold, side and height. For statuses, and for writing on a
   picture. Over Bluetooth only a few digits pass (Style.java): c, m, z, h, v, b. */
(function () {
  'use strict';
  const T = window.T;
  const S = T.sty = {
    INKS: ['#FFFFFF', '#111111', '#FFD54A', '#FF5A4F', '#5CE08A', '#6FC3FF', '#FF8FD0', '#FFA24C', '#B79CFF', '#C9CED6'],
    MARKS: ['', '#111111', '#FFFFFF', '#E8B94A', '#D93A2F', '#1D7A45', '#1F6FD1', '#D0408F', '#6B3F8C', 'rgba(0,0,0,0.45)'],
    SIZES: [0.7, 0.85, 1, 1.35, 1.8],
    size: (s) => S.SIZES[s && s.z != null ? s.z : 2] || 1,
    /** Only what isn't the usual, or null. */
    clean: (s) => {
      const o = {};
      if (!s) return null;
      ['c', 'm', 'h', 'v', 'b'].forEach((k) => { if (s[k]) o[k] = s[k]; });
      if (s.z != null && s.z !== 2) o.z = s.z;
      return Object.keys(o).length ? o : null;
    },
    /** For the element that holds the text. */
    css: (s) => {
      const x = s || {};
      return 'color:' + (S.INKS[x.c || 0] || '#fff') + ';text-align:' + (x.h === 1 ? 'right' : x.h === 2 ? 'left' : 'center') + ';font-weight:' + (x.b ? 800 : 500) + ';';
    },
    /** The text, with the colour behind the words. */
    html: (text, s) => (s && s.m ? '<span class="mk" style="background:' + S.MARKS[s.m] + '">' + T.esc(text) + '</span>' : T.esc(text)),
    place: (s) => (s && s.v === 1 ? 'flex-start' : s && s.v === 2 ? 'flex-end' : 'center')
  };

  let cur = null, change = null, open = '';
  const dots = (list, act, on) => list.map((c, i) => '<button class="dot' + (i === on ? ' on' : '') + (c ? '' : ' none') + '" data-act="' + act + '" data-i="' + i + '" style="background:' + (c || 'transparent') + '" aria-label="' +
    (act === 'tsInk' ? 'צבע ' : c ? 'רקע ' : 'בלי רקע ') + (c ? i + 1 : '') + '"></button>').join('');
  const bar = () => {
    const s = cur, b = (act, inner, label, on) => '<button class="ts-b' + (on ? ' on' : '') + '" data-act="' + act + '" aria-label="' + label + '">' + inner + '</button>';
    return '<div class="ts-row">' +
      b('tsOpen" data-w="ink', '<i class="ts-c" style="background:' + S.INKS[s.c || 0] + '"></i>', 'צבע הטקסט', open === 'ink') +
      b('tsOpen" data-w="mark', '<i class="ts-m" style="background:' + (S.MARKS[s.m || 0] || 'transparent') + '">א</i>', 'צבע מאחורי המילים', open === 'mark') +
      b('tsBig', 'א+', 'להגדיל') + b('tsSmall', '<small>א−</small>', 'להקטין') +
      b('tsBold', '<b>B</b>', 'מודגש', s.b) +
      b('tsSide', T.ic(s.h === 1 ? 'alignR' : s.h === 2 ? 'alignL' : 'alignC'), 'צד: ' + (s.h === 1 ? 'ימין' : s.h === 2 ? 'שמאל' : 'אמצע')) +
      b('tsPlace', T.ic(s.v === 1 ? 'atTop' : s.v === 2 ? 'atEnd' : 'atMid'), 'גובה: ' + (s.v === 1 ? 'למעלה' : s.v === 2 ? 'למטה' : 'אמצע')) + '</div>' +
      (open === 'ink' ? '<div class="ts-row dots">' + dots(S.INKS, 'tsInk', s.c || 0) + '</div>' : open === 'mark' ? '<div class="ts-row dots">' + dots(S.MARKS, 'tsMark', s.m || 0) + '</div>' : '');
  };

  /** The tools. sty is changed in place, and onChange is called after each change. */
  S.tools = (sty, onChange) => { cur = sty; change = onChange; open = ''; return '<div class="ts-bar" id="ts-bar">' + bar() + '</div>'; };
  const done = (act) => {
    const box = T.$('#ts-bar');
    if (box) { box.innerHTML = bar(); if (document.documentElement.classList.contains('kbd')) { const b = T.$('[data-act="' + act + '"]', box); if (b) b.focus(); } }
    if (change) change(cur);
  };
  T.A.tsOpen = (el) => { const w = el.getAttribute('data-w'); open = open === w ? '' : w; done('tsOpen'); };
  T.A.tsInk = (el) => { cur.c = +el.getAttribute('data-i'); done('tsInk'); };
  T.A.tsMark = (el) => {
    cur.m = +el.getAttribute('data-i');
    if (cur.m === 2 && !cur.c) cur.c = 1; // white on white can't be read
    if (cur.m === 1 && cur.c === 1) cur.c = 0;
    done('tsMark');
  };
  T.A.tsBig = () => { cur.z = Math.min(4, (cur.z == null ? 2 : cur.z) + 1); done('tsBig'); };
  T.A.tsSmall = () => { cur.z = Math.max(0, (cur.z == null ? 2 : cur.z) - 1); done('tsSmall'); };
  T.A.tsBold = () => { cur.b = cur.b ? 0 : 1; done('tsBold'); };
  T.A.tsSide = () => { cur.h = ((cur.h || 0) + 1) % 3; done('tsSide'); };
  T.A.tsPlace = () => { cur.v = ((cur.v || 0) + 1) % 3; done('tsPlace'); };
})();
