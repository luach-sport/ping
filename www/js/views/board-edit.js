/* The admin writes the board: sections of a title and text. Starts with the usual ones. */
(function () {
  'use strict';
  const T = window.T;
  let secs = [];
  const TEMPLATE = [
    { ti: 'זמני תפילות', x: 'שחרית: \nמנחה: \nמעריב: ' },
    { ti: 'סדרי היום', x: 'סדר א: \nסדר ב: \nסדר ג: ' },
    { ti: 'הודעות', x: '' }
  ];

  const sectionHtml = (s, i) => '<div class="card" style="display:flex;flex-direction:column;gap:8px">' +
    '<input class="input" data-sec="' + i + '" data-f="ti" maxlength="60" placeholder="כותרת" value="' + T.esc(s.ti) + '">' +
    '<textarea class="input" data-sec="' + i + '" data-f="x" maxlength="1500" rows="4" placeholder="מה כתוב בלוח">' + T.esc(s.x) + '</textarea>' +
    '<button class="btn danger small" data-act="beDel" data-i="' + i + '">' + T.ic('trash') + 'מחיקת החלק</button></div>';

  const draw = () => { T.$('#be-list').innerHTML = secs.map(sectionHtml).join(''); };
  const collect = () => T.$$('[data-sec]').forEach((el) => { secs[+el.getAttribute('data-sec')][el.getAttribute('data-f')] = el.value; });

  T.V.boardEdit = {
    title: 'עריכת הלוח',
    notabs: true,
    render: () => {
      const b = T.D.extra().board;
      secs = b && b.s && b.s.length ? T.copy(b.s) : T.copy(TEMPLATE);
      return '<div class="page"><p class="small muted">מה שכותבים כאן מגיע לכל הישיבה, וכולם מקבלים התראה שהלוח עודכן.</p>' +
        '<div id="be-list" style="display:flex;flex-direction:column;gap:10px">' + secs.map(sectionHtml).join('') + '</div>' +
        '<button class="btn plain" data-act="beAdd">' + T.ic('plus') + 'עוד חלק</button>' +
        '<button class="btn" data-act="beSave">' + T.ic('check') + 'פרסום הלוח</button></div>';
    }
  };
  T.A.beAdd = () => { collect(); secs.push({ ti: '', x: '' }); draw(); };
  T.A.beDel = (el) => { collect(); secs.splice(+el.getAttribute('data-i'), 1); draw(); };
  T.A.beSave = (el) => {
    collect();
    const s = secs.map((x) => ({ ti: x.ti.trim(), x: x.x.replace(/\s+$/, '') })).filter((x) => x.ti || x.x);
    el.disabled = true;
    T.N.call('board', { s }).then(() => T.D.loadView()).then(() => { T.toast('הלוח פורסם לכל הישיבה'); T.R.back(); },
      (e) => { el.disabled = false; T.toast('לא פורסם: ' + (e && e.message ? e.message : e)); });
  };
})();
