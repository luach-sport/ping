/* Watching statuses full screen: bars on top, 5 seconds each, tap left for the next and right for the previous. */
(function () {
  'use strict';
  const T = window.T;
  let order = [], ai = 0, ii = 0, timer = null, watched = [];
  const SHOW = 5000;
  let startedAt = 0, left = SHOW, paused = false, held = 0;
  T.ST_COLORS = ['#1F4E8C', '#2E7D5B', '#8C3B1F', '#6B3F8C', '#B5651D', '#1F7A8C', '#8C1F4E', '#3B3B3B'];

  const itemsOf = (a) => {
    if (a === T.D.view.me) return T.D.myStatuses();
    const s = T.D.otherStatuses().filter((x) => x.a === a)[0];
    return s ? s.items : [];
  };

  const show = () => {
    clearTimeout(timer);
    const a = order[ai], items = itemsOf(a), it = items[ii];
    if (!it) { T.closeSheet(); return; }
    T.D.markStatusSeen(it.k);
    const mine = a === T.D.view.me;
    if (!mine && watched.indexOf(it.k) < 0) watched.push(it.k);
    const views = mine ? (it.views || []) : null;
    const stage = it.img ? '<img id="st-img" alt="">' : '<div class="txt" dir="auto">' + T.esc(it.x) + '</div>';
    T.$('#layer').innerHTML = '<div class="viewer-st" style="background:' + (it.img ? '#000' : T.ST_COLORS[it.bg % T.ST_COLORS.length]) + '">' +
      '<div class="bars">' + items.map((x, i) => '<span class="' + (i < ii ? 'done' : i === ii ? 'now' : '') + '"><i></i></span>').join('') + '</div>' +
      '<div class="head"><button data-act="stClose" aria-label="סגירה">' + T.ic('back') + '</button>' + T.picView(T.D.person(a), 's') +
      '<span class="t"><b><bdi>' + T.esc(mine ? 'הסטטוס שלי' : T.D.name(a)) + '</bdi></b><span>' + T.esc(T.ago(it.t)) + '</span></span>' +
      '<button data-act="stPause" id="st-pause" aria-label="עצירה">' + T.ic('pause') + '</button>' +
      '<button data-act="stSave" aria-label="שמירה בגלריה">' + T.ic('download') + '</button>' +
      (mine ? '<button data-act="stDel" aria-label="מחיקה">' + T.ic('trash') + '</button>' : '') + '</div>' +
      '<div class="stage">' + stage + '<button class="tap prev" data-act="stPrev" aria-label="הקודם"></button><button class="tap next" data-act="stNext" aria-label="הבא"></button></div>' +
      (it.img && it.x ? '<div class="cap" dir="auto">' + T.esc(it.x) + '</div>' : '') +
      (views ? '<button class="views" data-act="stViews">' + T.ic('eye') + (views.length ? T.plural(views.length, 'צפייה אחת', 'צפיות') : 'עוד אין צפיות') +
        (it.lk ? ' · ❤️ ' + it.lk : '') + '</button>' : '') +
      (!mine && !(T.D.view && T.D.view.banned) ? '<div id="st-em" hidden></div><div class="st-reply"><button class="em-btn" data-act="stEmoji" aria-label="אימוג\'י">' + T.ic('smile') + '</button>' +
        '<input id="st-ans" maxlength="500" placeholder="תשובה…" autocomplete="off">' +
        '<button class="like' + (it.liked ? ' on' : '') + '" data-act="stLike" aria-label="' + (it.liked ? 'ביטול הלב' : 'לב') + '">' + T.ic('heart') + (it.lk ? '<small>' + it.lk + '</small>' : '') + '</button>' +
        '<button data-act="stSend" aria-label="שליחת תשובה">' + T.ic('send') + '</button></div>' : '') + '</div>';
    T.loadPhotos(T.$('#layer'));
    if (it.img) T.D.image(it.k).then((u) => { const im = T.$('#st-img'); if (im && u) im.src = u; });
    paused = false; left = SHOW; run();
    hooks();
    if (document.documentElement.classList.contains('kbd')) { const b = T.$('#layer .tap.next'); if (b) b.focus(); }
  };

  // ---------- stopping and going on: hold the picture, tap the button, or start typing an answer ----------
  const run = () => { clearTimeout(timer); startedAt = Date.now(); timer = setTimeout(next, left); };
  const pause = () => {
    if (paused) return;
    paused = true; clearTimeout(timer); left = Math.max(300, left - (Date.now() - startedAt));
    const v = T.$('#layer .viewer-st'); if (v) v.classList.add('paused');
    const b = T.$('#st-pause'); if (b) { b.innerHTML = T.ic('play'); b.setAttribute('aria-label', 'המשך'); }
  };
  const resume = () => {
    if (!paused) return;
    paused = false;
    const v = T.$('#layer .viewer-st'); if (v) v.classList.remove('paused');
    const b = T.$('#st-pause'); if (b) { b.innerHTML = T.ic('pause'); b.setAttribute('aria-label', 'עצירה'); }
    run();
  };
  const hooks = () => {
    const stage = T.$('#layer .stage'), ans = T.$('#st-ans');
    if (stage) {
      let t = null;
      const down = () => { clearTimeout(t); t = setTimeout(() => { held = Date.now(); pause(); }, 220); };
      const up = () => { clearTimeout(t); if (held && Date.now() - held < 60000) { resume(); held = Date.now(); } };
      stage.addEventListener('touchstart', down, { passive: true });
      stage.addEventListener('touchend', up, { passive: true });
      stage.addEventListener('mousedown', down);
      stage.addEventListener('mouseup', up);
    }
    if (ans) {
      ans.addEventListener('focus', pause);
      ans.addEventListener('blur', () => { if (!ans.value.trim()) resume(); });
      ans.addEventListener('keydown', (e) => { if (e.key === 'Enter') { e.preventDefault(); T.A.stSend(); } });
    }
  };
  /** A tap right after holding only lets go: it doesn't move to the next one. */
  const wasHold = () => { const h = held && Date.now() - held < 400; held = 0; return h; };

  const next = () => {
    const items = itemsOf(order[ai]);
    if (ii + 1 < items.length) ii++;
    else if (ai + 1 < order.length) { ai++; ii = 0; }
    else { T.closeSheet(); return; }
    show();
  };
  const prev = () => {
    if (ii > 0) ii--;
    else if (ai > 0) { ai--; ii = Math.max(0, itemsOf(order[ai]).length - 1); }
    show();
  };

  /** list: the people whose statuses to go through; start: whom to begin with (from their first new one). */
  T.showStatuses = (list, start) => {
    order = list;
    ai = Math.max(0, list.indexOf(start));
    const items = itemsOf(order[ai]);
    ii = Math.max(0, items.findIndex ? items.findIndex((i) => !T.D.statusSeen(i.k)) : 0);
    watched = [];
    T.sheet('', () => {
      clearTimeout(timer);
      if (watched.length) T.N.call('statusSeen', { keys: watched }); // the authors see that I watched (only them)
      watched = [];
      T.R.refresh();
    });
    show();
  };

  /** Who watched my status, newest first. */
  T.A.stViews = () => {
    clearTimeout(timer);
    const it = itemsOf(order[ai])[ii];
    const likers = it.likers || [], vs = (it.views || []).slice().sort((x, y) => y.t - x.t);
    likers.forEach((u) => { if (!vs.some((v) => v.u === u)) vs.unshift({ u, t: 0 }); }); // a heart came before the "watched"
    const list = vs.length ? vs.map((v) => '<div class="wa-row" style="cursor:default;min-height:56px">' + T.pic(T.D.person(v.u), 's') +
      '<span class="body"><span class="name"><bdi>' + T.esc(T.D.name(v.u)) + '</bdi></span><span class="sub">' + T.esc(v.t ? T.ago(v.t) : '') + '</span></span>' +
      (likers.indexOf(v.u) >= 0 ? '<span class="react-big" aria-label="שלח לב">❤️</span>' : '') + '</div>').join('')
      : '<p class="small muted">עוד אף אחד לא צפה. צפיות מגיעות בבלוטות\' כמו הודעות, אז הן יכולות להגיע באיחור.</p>';
    T.sheet('<h2>' + T.ic('eye') + ' ' + (vs.length ? T.plural(vs.length, 'צפייה אחת', 'צפיות') : 'צפיות') + (likers.length ? ' · ❤️ ' + likers.length : '') + '</h2><div class="wa-list" style="max-height:55vh;overflow-y:auto;border-radius:12px">' + list + '</div>' +
      '<button class="btn plain" data-act="sheetNo">סגירה</button>');
    T.A.sheetNo = () => T.closeSheet();
  };

  /** ❤️ on the status (again = take it back). Shows at once; the owner gets it over Bluetooth like a message. */
  T.A.stLike = (el) => {
    const it = itemsOf(order[ai])[ii];
    if (!it) return;
    const on = !it.liked;
    it.liked = on; it.lk = Math.max(0, (it.lk || 0) + (on ? 1 : -1));
    el.classList.toggle('on', on);
    el.innerHTML = T.ic('heart') + (it.lk ? '<small>' + it.lk + '</small>' : '');
    if (on) { el.classList.remove('pop'); void el.offsetWidth; el.classList.add('pop'); }
    T.N.call('like', { k: it.k, on }).then(() => T.D.loadView(), () => T.toast('לא הצלחתי'));
  };
  /** Emoji for the answer (all of them, like in a chat); the status waits while choosing. */
  T.A.stEmoji = () => {
    const box = T.$('#st-em');
    if (!box) return;
    if (!box.hidden) { box.hidden = true; return; }
    pause();
    box.innerHTML = T.emojiGrid('stEm');
    box.hidden = false;
  };
  T.A.stEm = (el) => {
    const ans = T.$('#st-ans');
    if (!ans) return;
    pause();
    T.insertAt(ans, el.getAttribute('data-e'));
  };
  T.A.stSave = () => {
    clearTimeout(timer);
    const a = order[ai], it = itemsOf(a)[ii];
    if (it) T.saveStatus(it, a);
  };

  T.A.stNext = () => { if (!wasHold()) next(); };
  T.A.stPrev = () => { if (!wasHold()) prev(); };
  T.A.stClose = () => T.closeSheet();
  T.A.stPause = () => { if (paused) resume(); else pause(); };
  /** An answer to a status goes to its owner as a private message, with the status shown above it (like WhatsApp). */
  T.A.stSend = () => {
    const ans = T.$('#st-ans'), a = order[ai], it = itemsOf(a)[ii];
    const x = ans ? ans.value.trim() : '';
    if (!x || !it) { if (ans) ans.focus(); return; }
    ans.value = '';
    const em = T.$('#st-em'); if (em) em.hidden = true;
    T.N.call('send', { chat: a, x, i: '', q: it.k, mn: [] }).then(() => {
      T.toast('התשובה נשלחה ל' + T.D.name(a) + ' בפרטי');
      ans.blur(); resume();
    }, () => { ans.value = x; T.toast('לא נשלח'); });
  };
  T.A.stDel = () => {
    clearTimeout(timer);
    const it = itemsOf(order[ai])[ii];
    T.closeSheet();
    T.confirm({ title: 'למחוק את הסטטוס?', text: 'הוא יימחק גם אצל מי שכבר קיבל אותו, כשהמחיקה תגיע אליו.', ok: 'מחיקה', danger: true })
      .then((y) => { if (y) T.N.call('del', { k: it.k }).then(() => T.D.loadView()).then(() => T.R.refresh()); });
  };
})();
