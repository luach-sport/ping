/* Watching statuses full screen: bars on top, 5 seconds each, tap left for the next and right for the previous.
   Each person from the oldest to the newest, starting at the first one not seen; then straight to the next person who has
   new ones, and it closes when nothing new is left. Older ones: by going back.
   A long text gets smaller, and if it still doesn't fit: "עוד". */
(function () {
  'use strict';
  const T = window.T;
  let order = [], ai = 0, ii = 0, timer = null, watched = [], trail = [], shown = null;
  const SHOW = 5000;
  let startedAt = 0, left = SHOW, paused = false, held = 0;

  /** Oldest first. What is on the screen stays the same list, also if something arrives meanwhile. */
  const fetch = (a) => {
    const l = a === T.D.view.me ? T.D.myStatuses() : (T.D.otherStatuses().filter((x) => x.a === a)[0] || { items: [] }).items;
    return l.slice().sort((x, y) => x.t - y.t);
  };
  const itemsOf = (a) => {
    if (!shown || shown.a !== a) shown = { a, l: fetch(a) };
    return shown.l;
  };
  const firstNew = (l) => { for (let i = 0; i < l.length; i++) if (!T.D.statusSeen(l[i].k)) return i; return -1; };
  /** Text size by length, so a long status fits a small screen. */
  const size = (x) => { const n = (x || '').length + ((x || '').split('\n').length - 1) * 30; return n > 500 ? ' xs' : n > 260 ? ' s' : n > 110 ? ' m' : ''; };

  const show = () => {
    clearTimeout(timer);
    T.player.stop();
    const a = order[ai], items = itemsOf(a), it = items[ii];
    if (!it) { T.closeSheet(); return; }
    T.D.markStatusSeen(it.k);
    const mine = a === T.D.view.me;
    if (!mine && watched.indexOf(it.k) < 0) watched.push(it.k);
    const views = mine ? (it.views || []) : null;
    const z = T.sty.size(it.sty), px = (it.x || '').length > 260 && z > 1 ? 1 : z; // a long text isn't made bigger
    const text = it.x ? '<div class="txt' + size(it.x) + '" dir="auto" style="' + T.sty.css(it.sty) + '"><span style="font-size:' + px + 'em">' + T.sty.html(it.x, it.sty) + '</span></div>' : '';
    const stage = it.img ? '<img id="st-img" alt="">' : it.vo ? '<div class="st-sound">' + T.voiceHtml({ k: it.k, vo: it.vo, wv: it.wv, nm: it.nm || 'הקלטה' }) + text + '</div>' : text;
    T.$('#layer').innerHTML = '<div class="viewer-st" style="background:' + (it.img ? '#000' : T.stBg(it.bg)) + '">' +
      '<div class="bars">' + items.map((x, i) => '<span class="' + (i < ii ? 'done' : i === ii ? 'now' : '') + '"><i></i></span>').join('') + '</div>' +
      '<div class="head"><button data-act="stClose" aria-label="סגירה">' + T.ic('back') + '</button>' + T.picView(T.D.person(a), 's') +
      '<span class="t"><b><bdi>' + T.esc(mine ? 'הסטטוס שלי' : T.D.name(a)) + '</bdi>' + T.tick(a) + '</b><span>' + T.esc(T.ago(it.t)) + '</span></span>' +
      '<button data-act="stPause" id="st-pause" aria-label="עצירה">' + T.ic('pause') + '</button>' +
      '<button data-act="stMore" aria-label="עוד פעולות">' + T.ic('more') + '</button>' +
      (mine ? '<button data-act="stDel" aria-label="מחיקה">' + T.ic('trash') + '</button>' : '') + '</div>' +
      '<div class="stage" style="align-items:' + (it.img || it.vo ? 'center' : T.sty.place(it.sty)) + '">' + stage + '<button class="tap prev" data-act="stPrev" aria-label="הקודם"></button><button class="tap next" data-act="stNext" aria-label="הבא"></button></div>' +
      (it.img && it.x ? '<div class="cap" dir="auto">' + T.esc(it.x) + '</div>' : '') +
      (views ? '<button class="views" data-act="stViews">' + T.ic('eye') + (views.length ? T.plural(views.length, 'צפייה אחת', 'צפיות') : 'עוד אין צפיות') +
        (it.lk ? ' · ❤️ ' + it.lk : '') + '</button>' : '') +
      (!mine && !(T.D.view && T.D.view.banned) ? '<div id="st-em" hidden></div><div class="st-reply"><button class="em-btn" data-act="stEmoji" aria-label="אימוג\'י">' + T.ic('smile') + '</button>' +
        '<input id="st-ans" placeholder="תשובה…" autocomplete="off">' +
        '<button class="like' + (it.liked ? ' on' : '') + '" data-act="stLike" aria-label="' + (it.liked ? 'ביטול הלב' : 'לב') + '">' + T.ic('heart') + (it.lk ? '<small>' + it.lk + '</small>' : '') + '</button>' +
        '<button data-act="stSend" aria-label="שליחת תשובה">' + T.ic('send') + '</button></div>' : '') + '</div>';
    T.loadPhotos(T.$('#layer'));
    if (it.img) T.D.image(it.k).then((u) => { const im = T.$('#st-img'); if (im && u) im.src = u; });
    // still too long for this screen: cut it, with "עוד" that opens all of it
    T.$$('#layer .stage .txt, #layer .cap').forEach((el) => {
      if (el.scrollHeight <= el.clientHeight + 4 && !(el.classList.contains('cap') && el.scrollHeight > 110)) return;
      el.classList.add('cut');
      el.insertAdjacentHTML('afterend', '<button class="st-more" data-act="stAll">עוד ▾</button>');
    });
    paused = false; left = SHOW;
    const line = T.$('#layer .bars .now i');
    if (it.vo) { // a sound: as long as it is
      if (line) line.style.animationDuration = it.vo + 's';
      left = it.vo * 1000 + 400;
      T.D.image(it.k).then((u) => { if (u && shown && itemsOf(order[ai])[ii] === it) return T.player.play(it.k, u.split('base64,')[1], { s: it.vo }); return null; }).catch(() => null);
    }
    run();
    hooks();
    if (document.documentElement.classList.contains('kbd')) { const b = T.$('#layer .tap.next'); if (b) b.focus(); }
  };

  // ---------- stopping and going on: hold the picture, tap the button, or start typing an answer ----------
  const run = () => { clearTimeout(timer); startedAt = Date.now(); timer = setTimeout(next, left); };
  const pause = () => {
    if (paused) return;
    paused = true; clearTimeout(timer); T.player.pause(); left = Math.max(300, left - (Date.now() - startedAt));
    const v = T.$('#layer .viewer-st'); if (v) v.classList.add('paused');
    const b = T.$('#st-pause'); if (b) { b.innerHTML = T.ic('play'); b.setAttribute('aria-label', 'המשך'); }
  };
  const resume = () => {
    if (!paused) return;
    paused = false;
    const v = T.$('#layer .viewer-st'); if (v) v.classList.remove('paused');
    const b = T.$('#st-pause'); if (b) { b.innerHTML = T.ic('pause'); b.setAttribute('aria-label', 'עצירה'); }
    T.player.resume();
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

  const go = (to, at) => { ai = to; ii = at; shown = null; show(); };
  const next = () => {
    if (ii + 1 < itemsOf(order[ai]).length) { ii++; show(); return; }
    // the next person who has something I didn't see (also ones that are above in the list)
    for (let s = 1; s < order.length; s++) {
      const j = (ai + s) % order.length, at = firstNew(fetch(order[j]));
      if (at >= 0) { trail.push(ai); go(j, at); return; }
    }
    T.closeSheet();
  };
  const prev = () => {
    if (ii > 0) { ii--; show(); return; }
    const back = trail.length ? trail.pop() : ai > 0 ? ai - 1 : -1;
    if (back >= 0) go(back, Math.max(0, fetch(order[back]).length - 1)); else show();
  };

  /** list: the people whose statuses to go through; start: whom to begin with (from the first new one). k: one status of theirs. */
  T.showStatuses = (list, start, k) => {
    order = list;
    ai = Math.max(0, list.indexOf(start));
    shown = null; trail = [];
    const items = itemsOf(order[ai]);
    ii = Math.max(0, k ? items.map((x) => x.k).indexOf(k) : start === T.D.view.me ? 0 : firstNew(items));
    watched = [];
    T.sheet('', () => {
      clearTimeout(timer);
      T.player.stop();
      if (watched.length) T.N.call('statusSeen', { keys: watched }); // the authors see that I watched (only them)
      watched = [];
      T.R.refresh();
    });
    show();
  };

  /** One status from an answer to it in a chat; if its day is over, from the "סטטוס" group. */
  T.openStatus = (a, k) => {
    if (fetch(a).some((x) => x.k === k)) { T.showStatuses([a], a, k); return; }
    const old = T.D.oldStatuses().filter((x) => x.k === k)[0];
    if (old) T.openOld(old); else T.toast('הסטטוס כבר לא קיים: הוא נמחק, או שעבר לו הזמן');
  };

  /** A panel over the status (the status waits under it, and closing goes back to it). */
  const panel = (html) => {
    pause();
    const v = T.$('#layer .viewer-st');
    if (!v) return;
    const old = T.$('.st-panel', v); if (old) old.remove();
    v.insertAdjacentHTML('beforeend', '<div class="st-panel">' + html + '<button class="btn plain" data-act="stPanelClose">סגירה</button></div>');
    T.loadPhotos(v);
    const b = T.$('.st-panel .btn, .st-panel button', v); if (b && document.documentElement.classList.contains('kbd')) b.focus();
  };
  T.A.stPanelClose = () => { const p = T.$('#layer .st-panel'); if (p) p.remove(); resume(); };
  T.A.stAll = () => { const it = itemsOf(order[ai])[ii]; if (it) panel('<div class="st-alltext" dir="auto">' + T.esc(it.x) + '</div>'); };
  T.A.stMore = () => {
    const it = itemsOf(order[ai])[ii];
    if (!it) return;
    panel('<h2>פעולות</h2>' + (it.x ? '<button class="menu-item" data-act="stCopy">' + T.ic('copy') + 'העתקת הטקסט</button>' : '') +
      '<button class="menu-item" data-act="stSave">' + T.ic('download') + 'שמירה בגלריה</button>');
  };
  T.A.stCopy = () => { const it = itemsOf(order[ai])[ii]; if (it) T.copyText(it.x); T.A.stPanelClose(); };

  /** Who watched my status, newest first (over the status: closing goes back to it). */
  T.A.stViews = () => {
    const it = itemsOf(order[ai])[ii];
    const likers = it.likers || [], vs = (it.views || []).slice().sort((x, y) => y.t - x.t);
    likers.forEach((u) => { if (!vs.some((v) => v.u === u)) vs.unshift({ u, t: 0 }); }); // a heart came before the "watched"
    const list = vs.length ? vs.map((v) => '<div class="wa-row" style="cursor:default;min-height:56px">' + T.pic(T.D.person(v.u), 's') +
      '<span class="body"><span class="name"><bdi>' + T.esc(T.D.name(v.u)) + '</bdi></span><span class="sub">' + T.esc(v.t ? T.ago(v.t) : '') + '</span></span>' +
      (likers.indexOf(v.u) >= 0 ? '<span class="react-big" aria-label="שלח לב">❤️</span>' : '') + '</div>').join('')
      : '<p class="small muted">עוד אף אחד לא צפה. צפיות מגיעות בבלוטות\' כמו הודעות, אז הן יכולות להגיע באיחור.</p>';
    panel('<h2>' + T.ic('eye') + ' ' + (vs.length ? T.plural(vs.length, 'צפייה אחת', 'צפיות') : 'צפיות') + (likers.length ? ' · ❤️ ' + likers.length : '') + '</h2><div class="wa-list" style="max-height:55vh;overflow-y:auto;border-radius:12px">' + list + '</div>');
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
  /** One tap sends it. If something is already written, it goes into the text. */
  T.A.stEm = (el) => {
    const ans = T.$('#st-ans'), e = el.getAttribute('data-e');
    if (!ans) return;
    if (ans.value.trim()) { T.insertAt(ans, e); return; }
    answer(e).then((ok) => { if (ok) fly(e); });
  };
  /** The emoji goes up over the status: it was sent. */
  const fly = (e) => {
    const v = T.$('#layer .viewer-st');
    if (!v) return;
    v.insertAdjacentHTML('beforeend', '<span class="st-fly" aria-hidden="true">' + e + '</span>');
    setTimeout(() => { const f = T.$('.st-fly', v); if (f) f.remove(); }, 1200);
  };
  T.A.stSave = () => {
    const a = order[ai], it = itemsOf(a)[ii];
    if (!it) return;
    if (!it.img) { T.A.stPanelClose(); T.saveShot(it, a, { i: ii, n: itemsOf(a).length }); return; }
    panel('<h2>שמירה בגלריה</h2><button class="menu-item" data-act="stSaveAs" data-full="1">' + T.ic('user') + 'צילום של כל הסטטוס</button>' +
      '<button class="menu-item" data-act="stSaveAs" data-full="0">' + T.ic('image') + 'רק התמונה</button>');
  };
  T.A.stSaveAs = (el) => {
    const a = order[ai], it = itemsOf(a)[ii];
    T.A.stPanelClose();
    if (!it) return;
    if (el.getAttribute('data-full') === '1') T.saveShot(it, a, { i: ii, n: itemsOf(a).length }); else T.savePlain(it);
  };

  T.A.stNext = () => { if (!wasHold()) next(); };
  T.A.stPrev = () => { if (!wasHold()) prev(); };
  T.A.stClose = () => T.closeSheet();
  T.A.stPause = () => { if (paused) resume(); else pause(); };
  /** An answer to a status goes to its owner as a private message, with the status shown above it (like WhatsApp). */
  const answer = (x) => {
    const ans = T.$('#st-ans'), a = order[ai], it = itemsOf(a)[ii];
    if (!it || !T.fits(x)) return Promise.resolve(false);
    const em = T.$('#st-em'); if (em) em.hidden = true;
    return T.N.call('send', { chat: a, x, i: '', q: it.k, mn: [] }).then(() => {
      T.toast('נשלח ל' + T.D.name(a) + ' בפרטי');
      if (ans) { ans.value = ''; ans.blur(); }
      resume();
      return true;
    }, (e) => { T.toast('לא נשלח: ' + T.why(e)); return false; });
  };
  T.A.stSend = () => {
    const ans = T.$('#st-ans'), x = ans ? ans.value.trim() : '';
    if (!x) { if (ans) ans.focus(); return; }
    answer(x);
  };
  T.A.stDel = () => {
    clearTimeout(timer);
    const it = itemsOf(order[ai])[ii];
    T.closeSheet();
    T.confirm({ title: 'למחוק את הסטטוס?', text: 'הוא יימחק גם אצל מי שכבר קיבל אותו, כשהמחיקה תגיע אליו.', ok: 'מחיקה', danger: true })
      .then((y) => { if (y) T.N.call('del', { k: it.k }).then(() => T.D.loadView()).then(() => T.R.refresh()); });
  };
})();
