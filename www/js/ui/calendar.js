/* The calendar of the "מידע" tab, by Hebrew months. A tap shows a day, holding it (or the button) adds an event. Everyone
   gets the events, and each phone alerts by itself in the morning of the day (Morning.java). */
(function () {
  'use strict';
  const T = window.T;
  let at = null, day = ''; // the month shown {y, m}, and the chosen day "2026-12-31"
  const DAYS = ['א', 'ב', 'ג', 'ד', 'ה', 'ו', 'ש'], GREG = ['ינואר', 'פברואר', 'מרץ', 'אפריל', 'מאי', 'יוני', 'יולי', 'אוגוסט', 'ספטמבר', 'אוקטובר', 'נובמבר', 'דצמבר'];
  const WEEK = ['ראשון', 'שני', 'שלישי', 'רביעי', 'חמישי', 'שישי', 'שבת'];
  const of = (d) => T.D.info().cal.filter((e) => e.d === d).sort((a, b) => a.t - b.t);

  T.calHtml = () => {
    const now = new Date(), today = T.isoDay(now);
    if (!at) { const h = T.heb.of(now); at = { y: h.y, m: h.m }; }
    if (!day) day = today;
    const mo = T.heb.month(at.y, at.m), first = mo.days[0], last = mo.days[mo.days.length - 1];
    at = { y: mo.y, m: mo.m };
    const greg = first.getMonth() === last.getMonth() ? GREG[first.getMonth()] + ' ' + last.getFullYear()
      : GREG[first.getMonth()] + (first.getFullYear() !== last.getFullYear() ? ' ' + first.getFullYear() : '') + ' – ' + GREG[last.getMonth()] + ' ' + last.getFullYear();
    let cells = '';
    for (let i = 0; i < first.getDay(); i++) cells += '<span></span>';
    mo.days.forEach((d, i) => {
      const iso = T.isoDay(d), n = of(iso).length;
      cells += '<button class="cd' + (iso === today ? ' today' : '') + (iso === day ? ' on' : '') + (d.getDay() === 6 ? ' shabbat' : '') + '" data-act="calDay" data-d="' + iso + '" data-k="d' + iso + '" aria-label="' +
        T.esc(T.heb.letters(i + 1) + ' ב' + mo.name + ', ' + d.getDate() + '/' + (d.getMonth() + 1) + (n ? ', ' + T.plural(n, 'אירוע אחד', 'אירועים') : '')) + '"><b>' + T.heb.letters(i + 1, true) + '</b><small>' + d.getDate() + '</small>' + (n ? '<i></i>' : '') + '</button>';
    });
    const later = T.D.info().cal.filter((e) => e.d >= today && e.d !== day).sort((a, b) => (a.d < b.d ? -1 : a.d > b.d ? 1 : a.t - b.t)).slice(0, 12);
    return '<div class="card cal"><div class="cal-top"><button class="tbx" data-act="calMove" data-n="-1" data-k="cal-prev" aria-label="החודש הקודם">' + T.ic('back') + '</button>' +
      '<button class="cal-name" data-act="calToday" data-k="cal-now"><b>' + T.esc(mo.name + ' ' + T.heb.year(mo.y)) + '</b><small>' + T.esc(greg) + '</small></button>' +
      '<button class="tbx flip" data-act="calMove" data-n="1" data-k="cal-next" aria-label="החודש הבא">' + T.ic('back') + '</button></div>' +
      '<div class="cal-grid heads">' + DAYS.map((d) => '<span>' + d + '</span>').join('') + '</div><div class="cal-grid">' + cells + '</div></div>' +
      dayHtml(day, today) +
      (later.length ? '<div class="section-title">בקרוב</div><div class="list">' + later.map((e) => '<button class="row" data-act="calGo" data-d="' + e.d + '"><span class="cal-chip"><b>' + T.heb.letters(T.heb.of(T.fromIso(e.d)).d) + '</b><small>' + T.esc(T.heb.of(T.fromIso(e.d)).name) + '</small></span>' +
        '<span class="grow"><span class="t1" dir="auto">' + T.esc(e.x) + '</span><span class="t2">' + T.esc('יום ' + WEEK[T.fromIso(e.d).getDay()] + ', ' + T.fromIso(e.d).getDate() + '/' + (T.fromIso(e.d).getMonth() + 1)) + '</span></span></button>').join('') + '</div>' : '');
  };

  const dayHtml = (d, today) => {
    const l = of(d), x = T.fromIso(d);
    return '<div class="card"><h2>' + (d === today ? 'היום, ' : '') + 'יום ' + WEEK[x.getDay()] + ', ' + T.esc(T.heb.text(x, true)) + '</h2><p class="small muted">' + x.getDate() + '/' + (x.getMonth() + 1) + '/' + x.getFullYear() + '</p>' +
      (l.length ? l.map((e) => '<div class="ev"><p dir="auto">' + T.esc(e.x) + '</p><div class="ev-by"><small>' + T.esc(e.mine ? 'הוספת' : 'הוסיף: ' + T.D.name(e.a)) + '</small>' +
        (e.mine || T.D.isAdmin() ? '<button class="btn small danger" data-act="calDel" data-e="' + T.esc(e.k) + '">' + T.ic('trash') + 'מחיקה</button>' : '') + '</div></div>').join('') : '<p class="small muted" style="padding:6px 0">אין אירועים ביום הזה.</p>') +
      (T.canAddInfo() ? '<button class="btn soft" data-act="calAdd" data-k="cal-add">' + T.ic('plus') + 'הוספת אירוע ליום הזה</button>' : '') + '</div>';
  };

  T.A.calMove = (el) => { at = { y: at.y, m: at.m + +el.getAttribute('data-n') }; T.R.render(false); refocus(el); };
  T.A.calToday = () => { at = null; day = T.isoDay(new Date()); T.R.render(false); };
  T.A.calDay = (el) => { if (Date.now() - held < 700) return; day = el.getAttribute('data-d'); T.R.render(false); refocus(el); };
  T.A.calGo = (el) => { day = el.getAttribute('data-d'); const h = T.heb.of(T.fromIso(day)); at = { y: h.y, m: h.m }; T.R.render(true); };
  const refocus = (el) => { if (!document.documentElement.classList.contains('kbd')) return; const b = T.$('[data-k="' + el.getAttribute('data-k') + '"]'); if (b) b.focus(); };

  T.A.calAdd = () => {
    const d = day, x = T.fromIso(d);
    T.sheet('<h2>' + T.ic('calendar') + ' אירוע ב' + 'יום ' + WEEK[x.getDay()] + ', ' + T.esc(T.heb.text(x, true)) + '</h2><textarea class="input" id="ev-x" rows="3" maxlength="500" dir="auto" placeholder="לדוגמה: סיום מסכת אחרי מעריב"></textarea>' +
      '<p class="small muted">כולם ברשת יראו את זה, ובבוקר של אותו יום תקפוץ להם התראה.</p><div class="row-btns"><button class="btn" data-act="evOk">הוספה</button><button class="btn plain" data-act="sheetNo">ביטול</button></div>');
    const t = T.$('#ev-x'); setTimeout(() => t.focus(), 50);
    T.A.sheetNo = () => T.closeSheet();
    T.A.evOk = () => {
      const v = t.value.trim();
      if (!v) { t.focus(); return; }
      T.N.call('event', { d, x: v }).then(() => T.D.loadView()).then(() => { T.closeSheet(); T.toast('נוסף ללוח השנה'); T.R.render(false); }, (e) => T.toast('לא נוסף: ' + T.why(e)));
    };
  };
  T.A.calDel = (el) => {
    const k = el.getAttribute('data-e');
    T.confirm({ title: 'למחוק את האירוע?', text: 'הוא יימחק אצל כולם.', ok: 'מחיקה', danger: true }).then((y) => { if (y) T.N.call('del', { k }).then(() => T.D.loadView()).then(() => T.R.render(false), (e) => T.toast(T.why(e))); });
  };

  // holding a date adds an event to it
  let hold = null, held = 0;
  T.calMount = (root) => {
    const grid = T.$$('.cal-grid', root)[1];
    if (!grid) return;
    const add = (b) => { held = Date.now(); if (!T.canAddInfo()) return; try { if (navigator.vibrate) navigator.vibrate(15); } catch (e) { /* no vibration */ } day = b.getAttribute('data-d'); T.R.render(false); T.A.calAdd(); };
    grid.addEventListener('touchstart', (e) => { const b = e.target.closest('.cd'); clearTimeout(hold); if (b) hold = setTimeout(() => add(b), 480); }, { passive: true });
    ['touchend', 'touchmove', 'touchcancel'].forEach((n) => grid.addEventListener(n, () => clearTimeout(hold), { passive: true }));
    grid.addEventListener('contextmenu', (e) => { const b = e.target.closest('.cd'); if (!b) return; e.preventDefault(); clearTimeout(hold); if (Date.now() - held > 700) add(b); });
  };
})();
