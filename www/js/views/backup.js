/* גיבוי החשבון: a password, and this phone's account goes – locked – to everyone in the network. After deleting the
   app or on a new phone: "החזרת החשבון שלי" with the join code and this password brings back the same account. */
(function () {
  'use strict';
  const T = window.T;
  const MIN = 6;

  T.backupLine = () => {
    const t = T.D.view && T.D.view.backupAt;
    return t ? 'נשמר ' + T.dayName(t) + ' ב-' + T.clock(t) : 'עוד אין גיבוי';
  };

  T.V.backup = {
    title: 'גיבוי החשבון',
    notabs: true,
    render: () => {
      const t = T.D.view && T.D.view.backupAt;
      return '<div class="page">' +
        '<div class="card"><h2>' + T.ic('shield') + ' למה צריך?</h2><p class="small muted">החשבון שלך שמור רק בטלפון הזה. אם מוחקים את האפליקציה או עוברים לטלפון חדש, בלי גיבוי נכנסים כמו בחור חדש, ' +
        'והצ\'אטים הישנים לא חוזרים.</p><p class="small muted">הגיבוי נשמר מוצפן אצל החברים ברשת. כדי להחזיר את החשבון: "החזרת החשבון שלי", קוד ההצטרפות, והסיסמה שבוחרים כאן.</p></div>' +
        (t ? '<div class="banner info">' + T.ic('check') + ' יש גיבוי: ' + T.esc(T.backupLine()) + '. אפשר לשמור שוב עם סיסמה חדשה.</div>' : '') +
        T.backupWhere() +
        '<div class="field"><label for="bk-p1">סיסמה (לפחות ' + MIN + ' תווים)</label><input class="input" id="bk-p1" type="password" maxlength="60" autocomplete="new-password"></div>' +
        '<div class="field"><label for="bk-p2">שוב את אותה סיסמה</label><input class="input" id="bk-p2" type="password" maxlength="60" autocomplete="new-password" data-enter="bkSave"></div>' +
        '<p class="hint">בלי הסיסמה אי אפשר להחזיר את החשבון, ואף אחד לא יכול לשחזר אותה. בוחרים משהו שזוכרים ושאחרים לא ינחשו. לא שם ולא תאריך לידה.</p>' +
        '<div class="error hidden" id="bk-err" role="alert"></div>' +
        '<button class="btn" data-act="bkSave">' + T.ic('shield') + (t ? 'גיבוי חדש אצל החברים' : 'גיבוי אצל החברים') + '</button>' +
        '<button class="btn soft" data-act="bkFile">' + T.ic('download') + 'גיבוי לקובץ בטלפון</button>' +
        '<p class="hint">הקובץ נשמר בהורדות (תיקיית Ping), נעול באותה סיסמה, עם החשבון והצ\'אטים. מי שמוצא אותו לא יכול לפתוח בלי הסיסמה. כדאי לעשות את שניהם.</p></div>';
    }
  };

  const err = (t) => { const e = T.$('#bk-err'); e.textContent = t; e.classList.remove('hidden'); };

  const word = () => {
    const p1 = T.$('#bk-p1').value.trim(), p2 = T.$('#bk-p2').value.trim();
    if (p1.length < MIN) { err('הסיסמה צריכה להיות לפחות ' + MIN + ' תווים'); T.$('#bk-p1').focus(); return ''; }
    if (p1 !== p2) { err('הסיסמאות לא זהות'); T.$('#bk-p2').focus(); return ''; }
    return p1;
  };
  T.A.bkFile = (el) => {
    const p = word();
    if (!p) return;
    el.disabled = true;
    T.N.call('backupFile', { password: p }).then((r) => {
      el.disabled = false;
      if (!r || !r.ok) { err('לא הצלחתי לשמור את הקובץ'); return; }
      T.confirm({ title: 'הקובץ נשמר', text: 'בהורדות, תיקיית Ping: ' + (r.name || '') + '. אם מחליפים טלפון, מעבירים אותו לטלפון החדש. להחזרה: "החזרת החשבון שלי" ואז "מקובץ בטלפון".', ok: 'הבנתי', cancel: '' });
    }, (e) => { el.disabled = false; err('לא נשמר: ' + T.why(e)); });
  };

  T.A.bkSave = () => {
    const p1 = word();
    if (!p1) return;
    const btn = T.$('[data-act="bkSave"].btn');
    btn.disabled = true;
    btn.textContent = 'שומר… (כמה שניות)';
    T.N.call('backup', { password: p1 }).then(() => T.D.loadView()).then(() => {
      T.R.back();
      T.confirm({ title: 'הגיבוי נשמר', text: 'הוא יעבור לחברים כשתהיה ליד הטלפון שלהם, ובמסך הצ\'אטים יהיה כתוב אצל מי הוא כבר נמצא. עד אז לא מוחקים את האפליקציה. תזכור את הסיסמה: בלעדיה אי אפשר להחזיר את החשבון.', ok: 'הבנתי', cancel: '' });
    }, (e) => {
      btn.disabled = false;
      btn.textContent = 'גיבוי אצל החברים';
      err('לא הצליח: ' + T.why(e));
    });
  };

  // ---------- a reminder in the chat list, until there is a backup (or the user closes it) ----------
  T.backupHint = () => {
    const v = T.D.view;
    if (v && v.backupAt) return T.backupStrip();
    if (!v || T.D.me().frz || T.prefs.get('bkHint', 0) > Date.now()) return '';
    return '<div class="banner info" style="margin:8px">' + T.ic('shield') + ' כדאי לשמור גיבוי לחשבון. כך אם תמחק את האפליקציה או תחליף טלפון, הצ\'אטים יחזרו.' +
      '<div class="row-btns" style="margin-top:8px"><button class="btn small" data-act="go" data-v="backup">גיבוי</button><button class="btn small plain" data-act="bkLater">אחר כך</button></div></div>';
  };
  T.A.bkLater = () => { T.prefs.set('bkHint', Date.now() + 7 * 24 * 3600e3); T.R.refresh(); };

  // ---------- waiting for the backup, after "החזרת החשבון שלי" ----------
  T.restoringPanel = () => {
    const s = T.D.state || {};
    const met = s.syncs || 0;
    return '<div class="page"><div class="center" style="padding:18px 0 6px"><img src="icon.png" alt="" style="width:72px;height:72px;border-radius:18px"></div>' +
      '<h2 class="center">מחפש את הגיבוי שלך…</h2>' +
      '<p class="center muted">צריך להיות ליד טלפון של חבר מהרשת, עם פינג פועל. ברגע שהגיבוי מגיע, החשבון חוזר לבד.</p>' +
      '<p class="center small faint">' + (met ? 'נפגשת עם ' + (met === 1 ? 'טלפון אחד' : met + ' טלפונים') + ', והגיבוי עוד לא נמצא.' : 'עוד לא נפגשת עם אף טלפון.') + '</p>' +
      (met >= 3 ? '<div class="banner warn">עדיין לא נמצא? ייתכן שהסיסמה או הקוד לא נכונים, או שהגיבוי עוד לא הגיע לחברים שפגשת.</div>' : '') +
      '<button class="btn soft" data-act="go" data-v="net">' + T.ic('signal') + 'מצב הרשת</button>' +
      '<button class="btn plain" data-act="restoreCancel">ביטול ונסיון מחדש</button></div>';
  };
  T.A.restoreCancel = () => T.confirm({ title: 'לבטל את החזרת החשבון?', text: 'אפשר לנסות שוב עם סיסמה אחרת, או להצטרף כבחור חדש.', ok: 'ביטול', danger: true, cancel: 'להמשיך לחפש' }).then((y) => {
    if (!y) return;
    T.N.call('leave').then((s) => { T.D.state = s; T.D.view = null; T.R.go('welcome', {}, { root: true }); });
  });

  /** The account came back: say so once. */
  let was = false;
  T.restoreWatch = () => {
    const now = !!(T.D.state && T.D.state.restoring);
    if (was && !now) T.confirm({ title: 'החשבון שלך חזר', text: 'אותו שם, אותם צ\'אטים וקבוצות. ההודעות הישנות ממשיכות להגיע מהחברים.', ok: 'מעולה', cancel: '' });
    was = now;
  };
})();
