/* לוח: the admin's board (times of the day, the schedule, announcements) and "missing for a minyan". */
(function () {
  'use strict';
  const T = window.T;

  /** "13:30 · בעוד 20 דק'" / "13:30 · התחיל לפני 5 דק'" */
  const when = (w) => {
    const min = Math.round((w - Date.now()) / 60000);
    const rel = min > 90 ? T.dayName(w) === 'היום' ? '' : T.dayName(w) : min > 0 ? 'בעוד ' + (min === 1 ? 'דקה' : min + ' דק\'') : min > -2 ? 'עכשיו' : 'התחיל לפני ' + (-min) + ' דק\'';
    return T.clock(w) + (rel ? ' · ' + rel : '');
  };

  /** Ten little seats: full ones are the people coming. */
  const seats = (m) => {
    const total = Math.max(m.need, m.joined.length);
    let h = '';
    for (let i = 0; i < total; i++) h += '<span class="seat' + (i < m.joined.length ? ' on' : '') + '"></span>';
    return '<span class="seats">' + h + '</span>';
  };

  const minyanCard = (m) => {
    const full = m.left === 0;
    const names = m.joined.map((u) => (u === T.D.view.me ? 'אתה' : T.D.name(u))).join(', ');
    return '<div class="card minyan' + (full ? ' full' : '') + '">' +
      '<div class="mn-head"><span class="mn-tf">' + T.esc(m.tf || 'מניין') + '</span><span class="mn-left">' + (full ? '✓ יש מניין!' : 'חסרים ' + m.left) + '</span></div>' +
      '<div class="mn-line">' + T.ic('pinplace') + '<span>' + T.esc(m.pl) + '</span></div>' +
      '<div class="mn-line">' + T.ic('clock') + '<span>' + T.esc(when(m.w)) + '</span></div>' +
      (m.x ? '<div class="mn-note" dir="auto">' + T.esc(m.x) + '</div>' : '') +
      seats(m) +
      '<div class="small muted">' + T.esc((m.mine ? 'ביקשת' : T.D.name(m.a) + ' ביקש') + (names ? ' · באים: ' + names : ' · עוד אף אחד לא הצטרף')) + '</div>' +
      '<div class="row-btns">' +
      (m.mine ? '' : m.in ? '<button class="btn plain small" data-act="mnJoin" data-k="' + m.k + '" data-on="0">' + T.ic('x') + 'לא אוכל לבוא</button>'
        : '<button class="btn small" data-act="mnJoin" data-k="' + m.k + '" data-on="1">' + T.ic('check') + 'אני בא</button>') +
      (m.mine ? '<button class="btn danger small" data-act="mnCancel" data-k="' + m.k + '">ביטול הבקשה</button>' : '') +
      '</div></div>';
  };

  T.V.board = {
    title: 'לוח',
    tab: 'board',
    top: () => T.tabTop(),
    render: () => {
      const ex = T.D.extra(), admin = T.D.isAdmin(), banned = T.D.view && T.D.view.banned;
      const ms = ex.minyans.slice().sort((a, b) => a.w - b.w);
      let html = T.netBar() + '<div class="page" style="padding-bottom:90px">';
      html += '<div class="section-title" style="display:flex;align-items:center;gap:6px">' + T.ic('board') + ' לוח המודעות' +
        (ex.board ? '<span class="faint" style="font-weight:400">· עודכן ' + T.esc(T.ago(ex.board.t)) + '</span>' : '') + '</div>';
      if (ex.board && ex.board.s && ex.board.s.length) {
        html += ex.board.s.map((s) => '<div class="card"><h2>' + T.esc(s.ti) + '</h2><div class="board-text" dir="auto">' + T.esc(s.x) + '</div></div>').join('');
      } else {
        html += '<div class="card"><p class="small muted">' + (admin ? 'עוד אין כלום בלוח. כאן כותבים זמני תפילות, סדרים והודעות, וזה מגיע לכל הישיבה.' : 'מנהל הרשת עוד לא כתב כלום בלוח.') + '</p></div>';
      }
      if (admin) html += '<button class="btn soft" data-act="go" data-v="boardEdit">' + T.ic('pencil') + (ex.board ? 'עריכת הלוח' : 'כתיבת הלוח') + '</button>';
      html += '<div class="section-title" style="display:flex;align-items:center;gap:6px;margin-top:8px">' + T.ic('people') + ' חסרים למניין</div>';
      if (!banned) html += '<button class="btn gold" data-act="go" data-v="minyanNew">' + T.ic('plus') + 'חסר לי מניין</button>';
      html += ms.length ? ms.map(minyanCard).join('') : '<div class="card"><p class="small muted">כרגע אף אחד לא מחפש מניין. צריך מניין? לוחצים "חסר לי מניין", וכל מי שברשת מקבל התראה.</p></div>';
      return html + '</div>';
    }
  };

  T.A.mnJoin = (el) => {
    const on = el.getAttribute('data-on') === '1';
    el.disabled = true;
    T.N.call('joinMinyan', { k: el.getAttribute('data-k'), on }).then(() => T.D.loadView()).then(() => {
      T.toast(on ? 'נרשמת. כולם יראו שאתה בא' : 'בוטל');
      T.R.refresh();
    }, () => { el.disabled = false; T.toast('לא הצליח'); });
  };
  T.A.mnCancel = (el) => T.confirm({ title: 'לבטל את הבקשה?', text: 'המניין יימחק מהלוח אצל כולם.', ok: 'ביטול הבקשה', danger: true }).then((y) => {
    if (y) T.N.call('del', { k: el.getAttribute('data-k') }).then(() => T.D.loadView()).then(() => T.R.refresh());
  });
})();
