/* Working on a picture before it is sent or goes up as a status: crop and turn, draw with a finger, and write on it with
   colours. In every chat also "חד-פעמית" (opens once).
   T.editPicture(url, {x, status, once, note, to}) → {b64, url, x, once} or null. */
(function () {
  'use strict';
  const T = window.T;
  const MAX = 1000, STEPS = 6;
  let base = null, g = null, over = null, undo = [], mode = '', opt = {}, once = false, done = null;
  let color = 3, thick = 1, sty = {}, moved = { x: 0, y: 0 }, crop = null, ratio = 0;

  const copy = (c) => { const n = document.createElement('canvas'); n.width = c.width; n.height = c.height; n.getContext('2d').drawImage(c, 0, 0); return n; };
  const keep = () => { undo.push(copy(base)); if (undo.length > STEPS) undo.shift(); };
  const put = (c) => { base.width = over.width = c.width; base.height = over.height = c.height; g.drawImage(c, 0, 0); fit(); };

  /** The picture as big as the place it has, in its own proportions. */
  const fit = () => {
    const s = T.$('#pe-stage'), b = T.$('#pe-box');
    if (!s || !b) return;
    const k = Math.min(s.clientWidth / base.width, s.clientHeight / base.height);
    b.style.width = Math.max(1, Math.floor(base.width * k)) + 'px'; b.style.height = Math.max(1, Math.floor(base.height * k)) + 'px';
  };
  const point = (e) => {
    const t = e.touches && e.touches[0] ? e.touches[0] : e.changedTouches && e.changedTouches[0] ? e.changedTouches[0] : e, r = over.getBoundingClientRect();
    return { x: (t.clientX - r.left) * base.width / r.width, y: (t.clientY - r.top) * base.height / r.height };
  };
  const wipe = () => over.getContext('2d').clearRect(0, 0, over.width, over.height);

  // ---------- the tools under the picture ----------
  const btn = (act, ic, label, on) => '<button class="pe-b' + (on ? ' on' : '') + '" data-act="' + act + '">' + T.ic(ic) + '<small>' + label + '</small></button>';
  const tools = () => {
    const box = T.$('#pe-tools');
    if (!box) return;
    if (mode === 'crop') {
      box.innerHTML = '<div class="pe-row">' + btn('peRatio" data-r="0', 'crop', 'חופשי', !ratio) + btn('peRatio" data-r="1', 'plus', 'ריבוע', ratio === 1) + btn('peRatio" data-r="0.75', 'phone', 'לאורך', ratio === 0.75) +
        btn('peRatio" data-r="1.333', 'image', 'לרוחב', ratio === 1.333) + btn('peTurn', 'rotate', 'סיבוב') + '</div><div class="pe-ok"><button class="btn small plain" data-act="peStop">ביטול</button><button class="btn small" data-act="peCropOk">חיתוך</button></div>';
    } else if (mode === 'pen') {
      box.innerHTML = '<div class="ts-row dots">' + T.sty.INKS.map((c, i) => '<button class="dot' + (i === color ? ' on' : '') + '" data-act="peInk" data-i="' + i + '" style="background:' + c + '" aria-label="צבע ' + (i + 1) + '"></button>').join('') + '</div>' +
        '<div class="pe-ok">' + [0, 1, 2].map((i) => '<button class="pe-w' + (i === thick ? ' on' : '') + '" data-act="peThick" data-i="' + i + '" aria-label="עובי ' + (i + 1) + '"><i style="width:' + (6 + i * 6) + 'px;height:' + (6 + i * 6) + 'px"></i></button>').join('') +
        '<span class="grow small">מציירים עם האצבע על התמונה</span><button class="btn small" data-act="peStop">סיום</button></div>';
    } else if (mode === 'text') {
      box.innerHTML = '<textarea id="pe-text" class="input" rows="2" dir="auto" placeholder="מה לכתוב על התמונה?"></textarea>' + T.sty.tools(sty, words) +
        '<div class="pe-ok"><span class="grow small">גוררים את הכיתוב למקום שלו</span><button class="btn small plain" data-act="peStop">ביטול</button><button class="btn small" data-act="peTextOk">סיום</button></div>';
      const t = T.$('#pe-text');
      t.addEventListener('input', words);
      setTimeout(() => t.focus(), 40);
    } else {
      box.innerHTML = '<div class="pe-row">' + btn('peMode" data-m="crop', 'crop', 'חיתוך') + btn('peMode" data-m="pen', 'brush', 'ציור') + btn('peMode" data-m="text', 'letter', 'טקסט') + btn('peUndo', 'undo', 'ביטול צעד') +
        (opt.status ? '' : btn('peOnce', 'fire', 'חד-פעמית', once)) + '</div>' + (once ? '<p class="small pe-note">כל מי שיקבל יפתח אותה פעם אחת. בלי כיתוב ובלי צילום מסך' + (opt.group ? '. מי שעוד לא עדכן ל-1.9 יראה תמונה רגילה' : '') + '</p>' : opt.note ? '<p class="small pe-note">' + T.esc(opt.note) + '</p>' : '') +
        '<div class="pe-send">' + (once ? '<span class="grow"></span>' : '<textarea id="pe-cap" class="input" rows="1" dir="auto" placeholder="הוספת כיתוב…"></textarea>') + '<button class="go" data-act="peSend" aria-label="' + (opt.status ? 'העלאה' : 'שליחה') + '">' + T.ic('send') + '</button></div>';
      const c = T.$('#pe-cap');
      if (c) { c.value = opt.x || ''; c.addEventListener('input', () => { opt.x = c.value; }); }
    }
    if (document.documentElement.classList.contains('kbd') && mode !== 'text') { const b = T.$('button', box); if (b) b.focus(); }
    setTimeout(fit, 0);
  };
  const setMode = (m) => {
    mode = m; crop = null; ratio = 0; moved = { x: 0, y: 0 };
    wipe();
    if (m === 'text') sty = { m: 1, v: 2 };
    if (m === 'crop') { crop = { x: 0, y: 0, w: base.width, h: base.height }; frame(); }
    tools();
  };
  T.A.peMode = (el) => setMode(el.getAttribute('data-m'));
  T.A.peStop = () => setMode('');
  T.A.peUndo = () => { if (undo.length) put(undo.pop()); else T.toast('אין מה לבטל'); };
  T.A.peOnce = () => { once = !once; tools(); };

  // ---------- crop ----------
  const frame = () => {
    const o = over.getContext('2d'), c = crop, s = Math.max(base.width, base.height) / 28;
    wipe();
    o.fillStyle = 'rgba(0,0,0,0.55)'; o.fillRect(0, 0, over.width, over.height);
    o.clearRect(c.x, c.y, c.w, c.h);
    o.strokeStyle = '#fff'; o.lineWidth = Math.max(2, s / 8); o.strokeRect(c.x, c.y, c.w, c.h);
    o.fillStyle = '#E8B94A';
    [[c.x, c.y], [c.x + c.w, c.y], [c.x, c.y + c.h], [c.x + c.w, c.y + c.h]].forEach((p) => o.fillRect(Math.max(0, Math.min(over.width - s, p[0] - s / 2)), Math.max(0, Math.min(over.height - s, p[1] - s / 2)), s, s));
  };
  T.A.peRatio = (el) => {
    ratio = +el.getAttribute('data-r');
    const W = base.width, H = base.height;
    let w = W, h = H;
    if (ratio) { if (W / H > ratio) w = H * ratio; else h = W / ratio; }
    crop = { x: (W - w) / 2, y: (H - h) / 2, w, h };
    frame(); tools();
  };
  T.A.peTurn = () => {
    keep();
    const c = document.createElement('canvas'); c.width = base.height; c.height = base.width;
    const x = c.getContext('2d'); x.translate(c.width, 0); x.rotate(Math.PI / 2); x.drawImage(base, 0, 0);
    put(c); setMode('crop');
  };
  T.A.peCropOk = () => {
    const c = crop, n = document.createElement('canvas');
    n.width = Math.max(1, Math.round(c.w)); n.height = Math.max(1, Math.round(c.h));
    n.getContext('2d').drawImage(base, c.x, c.y, c.w, c.h, 0, 0, n.width, n.height);
    keep(); put(n); setMode('');
  };

  // ---------- drawing ----------
  T.A.peInk = (el) => { color = +el.getAttribute('data-i'); tools(); };
  T.A.peThick = (el) => { thick = +el.getAttribute('data-i'); tools(); };

  // ---------- words ----------
  const words = () => {
    const t = T.$('#pe-text'), o = over.getContext('2d');
    wipe();
    if (!t || !t.value.trim()) return;
    paint(o, t.value.replace(/\s+$/, ''));
  };
  const paint = (o, text) => {
    const pad = base.width * 0.05, box = { x: pad, y: pad, w: base.width - pad * 2, h: base.height - pad * 2, shadow: true };
    const f = T.fitText(o, text, sty, box, Math.max(12, Math.round(base.width / 13 * T.sty.size(sty))), Math.max(10, Math.round(base.width / 45)));
    T.paintLines(o, f.lines, f.px, sty, box, moved.x, moved.y);
  };
  T.A.peTextOk = () => {
    const t = T.$('#pe-text').value.replace(/\s+$/, '');
    if (t.trim()) { keep(); paint(g, t); }
    setMode('');
  };

  // ---------- the finger (or a mouse) on the picture ----------
  const hand = (stage) => {
    let on = null;
    const down = (e) => {
      if (!mode) return;
      const p = point(e);
      if (mode === 'pen') {
        keep();
        on = { p };
        g.strokeStyle = g.fillStyle = T.sty.INKS[color]; g.lineCap = 'round'; g.lineJoin = 'round'; g.lineWidth = Math.max(base.width, base.height) / 170 * (1 + thick * 1.6);
        g.beginPath(); g.arc(p.x, p.y, g.lineWidth / 2, 0, 7); g.fill();
      } else if (mode === 'text') { on = { p, m: { x: moved.x, y: moved.y } }; }
      else if (mode === 'crop') {
        const c = crop, near = Math.max(base.width, base.height) / 9;
        const corner = [[0, 0], [1, 0], [0, 1], [1, 1]].map((k) => ({ k, d: Math.hypot(p.x - c.x - k[0] * c.w, p.y - c.y - k[1] * c.h) })).sort((a, b) => a.d - b.d)[0];
        on = { p, c: Object.assign({}, c), k: corner.d < near ? corner.k : null };
      }
      e.preventDefault();
    };
    const move = (e) => {
      if (!on) return;
      const p = point(e), dx = p.x - on.p.x, dy = p.y - on.p.y;
      if (mode === 'pen') { g.beginPath(); g.moveTo(on.p.x, on.p.y); g.lineTo(p.x, p.y); g.stroke(); on.p = p; }
      else if (mode === 'text') { moved = { x: on.m.x + dx, y: on.m.y + dy }; words(); }
      else if (mode === 'crop') {
        const c = on.c, W = base.width, H = base.height, min = 40;
        if (!on.k) crop = { x: Math.max(0, Math.min(W - c.w, c.x + dx)), y: Math.max(0, Math.min(H - c.h, c.y + dy)), w: c.w, h: c.h };
        else {
          const ax = on.k[0] ? c.x : c.x + c.w, ay = on.k[1] ? c.y : c.y + c.h; // the corner that stays
          let w = Math.max(min, Math.min(on.k[0] ? W - ax : ax, c.w + (on.k[0] ? dx : -dx))), h = Math.max(min, Math.min(on.k[1] ? H - ay : ay, c.h + (on.k[1] ? dy : -dy)));
          if (ratio) { if (w / h > ratio) w = h * ratio; else h = w / ratio; }
          crop = { x: on.k[0] ? ax : ax - w, y: on.k[1] ? ay : ay - h, w, h };
        }
        frame();
      }
      if (e.cancelable) e.preventDefault();
    };
    const up = () => { on = null; };
    stage.addEventListener('touchstart', down, { passive: false }); stage.addEventListener('touchmove', move, { passive: false }); stage.addEventListener('touchend', up); stage.addEventListener('touchcancel', up);
    stage.addEventListener('mousedown', down); stage.addEventListener('mousemove', move); stage.addEventListener('mouseup', up); stage.addEventListener('mouseleave', up);
  };

  T.editPicture = (url, o) => new Promise((resolve) => {
    const im = new Image();
    im.onerror = () => { T.toast('לא הצלחתי לפתוח את התמונה'); resolve(null); };
    im.onload = () => {
      opt = Object.assign({ x: '' }, o); once = !!opt.once; undo = []; mode = '';
      let out = null;
      done = (r) => { out = r; T.closeSheet(); };
      T.full('pic-edit', '<div class="pe-top"><button class="icon" data-act="peClose" aria-label="ביטול">' + T.ic('x') + '</button><b class="grow">' + T.esc(opt.to || (opt.status ? 'סטטוס חדש' : 'שליחת תמונה')) + '</b></div>' +
        '<div class="pe-stage" id="pe-stage"><div id="pe-box"><canvas id="pe-base"></canvas><canvas id="pe-over"></canvas></div></div><div id="pe-tools"></div>', () => { window.removeEventListener('resize', fit); resolve(out); base = over = g = null; undo = []; });
      base = T.$('#pe-base'); over = T.$('#pe-over'); g = base.getContext('2d');
      const k = Math.min(1, MAX / Math.max(im.naturalWidth, im.naturalHeight));
      base.width = over.width = Math.max(1, Math.round(im.naturalWidth * k)); base.height = over.height = Math.max(1, Math.round(im.naturalHeight * k));
      g.fillStyle = '#fff'; g.fillRect(0, 0, base.width, base.height);
      g.drawImage(im, 0, 0, base.width, base.height);
      window.addEventListener('resize', fit);
      hand(T.$('#pe-box'));
      tools();
      fit();
    };
    im.src = url;
  });
  T.A.peClose = () => T.closeSheet();
  T.A.peSend = (el) => {
    const x = once ? '' : (opt.x || '').trim();
    if (!T.fits(x)) return;
    el.disabled = true;
    const b64 = T.shrinkCanvas(base);
    if (!b64) { el.disabled = false; T.toast('התמונה גדולה מדי'); return; }
    done({ b64, url: 'data:image/jpeg;base64,' + b64, x, once });
  };
})();
