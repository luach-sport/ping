/* The "סטטוס" group: every status, five minutes before its 24 hours end, stays here for a week – drawn on this phone like a
   screenshot, so nothing more passes over Bluetooth. Only to look: no answers, no hearts. Deleted by its owner = gone. */
(function () {
  'use strict';
  const T = window.T;
  T.D.oldStatuses = () => ((T.D.view && T.D.view.old) || []).slice().sort((a, b) => a.t - b.t);
  const shots = {}; // key → the pictures (small), already drawn
  let sig = '';

  /** The row in the chats list, or null. */
  T.archiveRow = () => {
    const l = T.D.oldStatuses();
    if (!l.length) return null;
    const last = l[l.length - 1], seen = T.prefs.get('oldSeen', 0), n = l.filter((x) => x.t > seen && x.a !== T.D.view.me).length;
    return { t: last.t + 864e5, html: '<button class="wa-row' + (n ? ' unread' : '') + '" data-act="go" data-v="archive" data-k="c-archive"><span class="pic" style="background-color:#6B3F8C">' + T.ic('status') + '</span>' +
      '<span class="body"><span class="line1"><span class="name">סטטוס</span><span class="time">' + T.esc(T.chatTime(last.t + 864e5)) + '</span></span>' +
      '<span class="line2"><span class="prev"><span dir="auto">' + T.esc(T.D.name(last.a) + ': ' + (last.img ? '📷 ' : last.vo ? '🎵 ' : '') + (last.x || (last.img ? 'תמונה' : last.nm || 'שמע')).split('\n')[0].slice(0, 60)) + '</span></span>' +
      (n ? '<span class="count">' + (n > 99 ? '99+' : n) + '</span>' : '') + '</span></span></button>' };
  };

  const small = (c) => { const s = document.createElement('canvas'); s.width = 432; s.height = 768; s.getContext('2d').drawImage(c, 0, 0, 432, 768); return s.toDataURL('image/jpeg', 0.82); };
  const drawn = (it) => (shots[it.k] ? Promise.resolve(shots[it.k]) : T.statusShots(it, it.a, { i: 0, n: 1 }).then((cs) => (shots[it.k] = cs.map(small))));

  const html = () => {
    let day = '', out = '<div class="sys-chip">סטטוסים שעברו להם 24 שעות נשארים כאן שבוע. רק צופים: אין תגובות ואין לייקים.</div>';
    T.D.oldStatuses().forEach((it) => {
      const d = T.dayName(it.t);
      if (d !== day) { out += '<div class="day-chip">' + T.esc(d) + '</div>'; day = d; }
      const mine = it.a === T.D.view.me;
      out += '<div class="msg first ' + (mine ? 'out' : 'in') + ' old-st"><span class="who" style="color:' + T.color(it.a) + '"><bdi>' + T.esc(T.D.name(it.a)) + '</bdi>' + T.tick(it.a) + '</span>' +
        '<button class="shot" data-act="oldOpen" data-k="' + T.esc(it.k) + '" aria-label="הסטטוס של ' + T.esc(T.D.name(it.a)) + '"><span class="wait">טוען…</span></button><span class="meta">' + T.clock(it.t) + '</span></div>';
    });
    return out;
  };
  /** Draws them one after another, from the newest, so an old phone doesn't stop. */
  const fill = (root) => {
    const slots = T.$$('.shot', root).filter((b) => !b.getAttribute('data-done')).reverse();
    const next = () => {
      const b = slots.shift();
      if (!b || !document.body.contains(b)) return;
      b.setAttribute('data-done', '1');
      const it = T.D.oldStatuses().filter((x) => x.k === b.getAttribute('data-k'))[0];
      if (!it) { next(); return; }
      const box = T.$('#msgs'), fromEnd = box ? box.scrollHeight - box.scrollTop : 0;
      drawn(it).then((l) => {
        b.innerHTML = '<img alt="" src="' + l[0] + '">' + (l.length > 1 ? '<span class="more">עוד ' + (l.length === 2 ? 'תמונה' : (l.length - 1) + ' תמונות') + '</span>' : '');
        if (box) box.scrollTop = box.scrollHeight - fromEnd;
        setTimeout(next, 10);
      }, next);
    };
    next();
  };

  const seen = () => { const l = T.D.oldStatuses(); if (l.length) T.prefs.set('oldSeen', l[l.length - 1].t); };
  T.V.archive = {
    title: 'סטטוס',
    notabs: true,
    fill: true,
    render: () => '<div class="chat-wrap"><div class="msgs-wrap"><div class="msgs" id="msgs">' + html() + '</div></div><div class="bar-note">קבוצה לצפייה בלבד</div></div>',
    mount: (root) => { sig = T.D.oldStatuses().map((x) => x.k).join(); const b = T.$('#msgs', root); b.scrollTop = b.scrollHeight; fill(root); seen(); },
    refresh: () => { if (sig !== T.D.oldStatuses().map((x) => x.k).join()) T.R.render(false); }
  };

  /** Full screen: its pictures one after another, saving, and playing if it is a sound. */
  T.openOld = (it) => T.statusShots(it, it.a, { i: 0, n: 1 }).then((cs) => cs.map((c) => c.toDataURL('image/jpeg', 0.9))).then((l) => {
    let i = 0;
    const show = () => {
      T.$('#old-img').src = l[i];
      T.$('#old-n').textContent = l.length > 1 ? (i + 1) + ' מתוך ' + l.length : '';
    };
    T.full('once-view', '<img id="old-img" alt=""><div class="once-bar"><span id="old-n"></span>' + (it.vo ? '<button class="btn small soft" data-act="oldPlay">' + T.ic('play') + 'ניגון</button>' : '') +
      (l.length > 1 ? '<button class="btn small soft" data-act="oldPrev">הקודם</button><button class="btn small soft" data-act="oldNext">הבא</button>' : '') +
      '<button class="btn small soft" data-act="oldSave">' + T.ic('download') + 'שמירה</button><button class="btn small" data-act="sheetNo">סגירה</button></div>', () => T.player.stop());
    T.A.sheetNo = () => T.closeSheet();
    T.A.oldNext = () => { i = Math.min(l.length - 1, i + 1); show(); };
    T.A.oldPrev = () => { i = Math.max(0, i - 1); show(); };
    T.A.oldSave = () => T.saveShot(it, it.a, { i: 0, n: 1 });
    T.A.oldPlay = () => T.D.image(it.k).then((u) => (u ? T.player.play(it.k, u.split('base64,')[1], { s: it.vo }) : null)).catch(() => T.toast('לא הצלחתי לנגן'));
    show();
  });
  T.A.oldOpen = (el) => { const it = T.D.oldStatuses().filter((x) => x.k === el.getAttribute('data-k'))[0]; if (it) T.openOld(it); };
})();
