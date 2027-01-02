/* Name, shiur, and the code (joining) or the yeshiva's name (opening a network). */
(function () {
  'use strict';
  const T = window.T;
  T.V.setup = {
    title: (p) => (p.mode === 'create' ? 'פתיחת רשת חדשה' : p.mode === 'restore' ? 'החזרת החשבון שלי' : 'הצטרפות לרשת'),
    notabs: true,
    render: (p) => {
      const create = p.mode === 'create';
      if (p.mode === 'restore') return restoreForm();
      return '<div class="page">' +
        (create ? '<p class="muted">מי שפותח את הרשת הוא המנהל: הוא מקבל את הקוד שמחלקים לבחורים, ויכול למחוק פוסטים ולחסום.</p>'
          : '<p class="muted">מקלידים את 12 הספרות שקיבלתם ממנהל הרשת.</p>') +
        (create ? '<div class="field"><label for="f-net">שם הישיבה</label><input class="input" id="f-net" maxlength="60" placeholder="לדוגמה: ישיבת אור התורה"></div>'
          : '<div class="field"><label for="f-code">קוד הצטרפות</label><input class="input code" id="f-code" type="tel" inputmode="numeric" maxlength="16" placeholder="0000-0000-0000" autocomplete="off"></div>') +
        '<div class="field"><label for="f-name">השם שלך</label><input class="input" id="f-name" maxlength="40" placeholder="שם ושם משפחה"></div>' +
        '<div class="field"><label for="f-shiur">שיעור / תפקיד (לא חובה)</label><input class="input" id="f-shiur" maxlength="40" placeholder="לדוגמה: שיעור ב" data-enter="setupGo"></div>' +
        '<div class="error hidden" id="f-err" role="alert"></div>' +
        '<button class="btn" data-act="setupGo">' + (create ? 'פתיחת הרשת' : 'הצטרפות') + '</button>' +
        '</div>';
    }
  };

  let file = false; // the backup is in a file, or at the friends
  T.A.setupFrom = (el) => { file = !!el.getAttribute('data-f'); T.R.render(true); };
  const from = () => '<div class="seg"><button class="' + (file ? '' : 'on') + '" data-act="setupFrom" data-f="" data-k="r1">' + T.ic('people') + 'מהחברים</button><button class="' + (file ? 'on' : '') + '" data-act="setupFrom" data-f="1" data-k="r2">' + T.ic('file') + 'מקובץ בטלפון</button></div>';
  const restoreForm = () => (file ? '<div class="page">' + from() + '<p class="muted">כותבים את סיסמת הגיבוי, ואז בוחרים את הקובץ. הוא בהורדות, בתיקיית Ping, והשם שלו מתחיל ב-ping.</p>' +
    '<div class="field"><label for="f-pass">סיסמת הגיבוי</label><input class="input" id="f-pass" type="password" maxlength="60" autocomplete="current-password" data-enter="setupGo"></div><div class="error hidden" id="f-err" role="alert"></div>' +
    '<button class="btn" data-act="setupGo">' + T.ic('file') + 'בחירת הקובץ</button><p class="hint">אם החשבון עדיין פעיל בטלפון אחר, הוא יפסיק לעבוד שם.</p></div>' : '<div class="page">' + from() + '<p class="muted">שמרת גיבוי לפני שמחקת את האפליקציה או החלפת טלפון? מקלידים את קוד ההצטרפות של הרשת ואת הסיסמה של הגיבוי.</p>' +
    '<div class="field"><label for="f-code">קוד הצטרפות</label><input class="input code" id="f-code" type="tel" inputmode="numeric" maxlength="16" placeholder="0000-0000-0000" autocomplete="off"></div>' +
    '<div class="field"><label for="f-pass">סיסמת הגיבוי</label><input class="input" id="f-pass" type="password" maxlength="60" autocomplete="current-password" data-enter="setupGo"></div>' +
    '<div class="error hidden" id="f-err" role="alert"></div>' +
    '<button class="btn" data-act="setupGo">החזרת החשבון</button>' +
    '<p class="hint">אם החשבון עדיין פעיל בטלפון אחר, הוא יפסיק לעבוד שם. החשבון עובד בטלפון אחד בכל פעם.</p></div>');

  const err = (t) => { const e = T.$('#f-err'); e.textContent = t; e.classList.remove('hidden'); };

  T.A.setupGo = (el) => {
    const p = T.R.cur().p, create = p.mode === 'create';
    if (p.mode === 'restore') { restoreGo(); return; }
    const name = T.$('#f-name').value.trim(), shiur = T.$('#f-shiur').value.trim();
    if (!name) { err('צריך לכתוב שם'); T.$('#f-name').focus(); return; }
    let args;
    if (create) {
      const netName = T.$('#f-net').value.trim();
      if (!netName) { err('צריך לכתוב את שם הישיבה'); T.$('#f-net').focus(); return; }
      args = { netName, name, shiur };
    } else {
      const code = T.$('#f-code').value.replace(/[^0-9]/g, '');
      if (code.length !== 12) { err('הקוד צריך להיות 12 ספרות'); T.$('#f-code').focus(); return; }
      args = { code, name, shiur };
    }
    const btn = T.$('[data-act="setupGo"].btn');
    btn.disabled = true;
    const label = btn.textContent;
    btn.textContent = create ? 'פותח את הרשת…' : 'מצטרף…';
    T.N.call(create ? 'create' : 'join', args).then((s) => {
      T.D.state = s;
      return T.D.loadAll();
    }).then(() => {
      T.R.go('guide', { first: true }, { root: true });
    }, (e) => {
      btn.disabled = false;
      btn.textContent = label;
      err('משהו לא הצליח: ' + T.why(e));
    });
  };
  const fileGo = () => {
    const password = T.$('#f-pass').value.trim(), btn = T.$('[data-act="setupGo"].btn');
    if (password.length < 6) { err('סיסמת הגיבוי היא לפחות 6 תווים'); return; }
    btn.disabled = true;
    T.N.call('restoreFile', { password }).then((r) => {
      btn.disabled = false;
      if (!r || !r.ok) return null; // nothing was chosen
      return T.D.loadAll().then(() => T.R.go('guide', { first: true }, { root: true }));
    }).catch((e) => { btn.disabled = false; err(T.why(e)); });
  };
  const restoreGo = () => {
    if (file) { fileGo(); return; }
    const code = T.$('#f-code').value.replace(/[^0-9]/g, ''), password = T.$('#f-pass').value.trim();
    if (code.length !== 12) { err('הקוד צריך להיות 12 ספרות'); T.$('#f-code').focus(); return; }
    if (password.length < 6) { err('סיסמת הגיבוי היא לפחות 6 תווים'); T.$('#f-pass').focus(); return; }
    const btn = T.$('[data-act="setupGo"].btn');
    btn.disabled = true;
    btn.textContent = 'מכין… (כמה שניות)';
    T.N.call('restore', { code, password }).then((s) => { T.D.state = s; return T.D.loadAll(); })
      .then(() => T.R.go('guide', { first: true }, { root: true }), (e) => {
        btn.disabled = false;
        btn.textContent = 'החזרת החשבון';
        err('משהו לא הצליח: ' + T.why(e));
      });
  };
})();
