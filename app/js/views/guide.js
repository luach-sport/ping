/* What the phone must allow so the network works in the background: Bluetooth, permission, location (old Android),
   battery and – on Xiaomi phones – "Autostart". One button opens them one after another; the list only shows what is
   done. Shown after joining, and from the network screen. */
(function () {
  'use strict';
  const T = window.T;

  const steps = () => {
    const e = T.D.env || {}, list = [];
    list.push({ id: 'perms', done: !!e.perms, title: e.sdk >= 31 ? 'אישור לחפש טלפונים בסביבה' : 'אישור "מיקום" לבלוטות\'',
      text: e.sdk >= 31 ? 'אנדרואיד שואל אם מותר לאפליקציה למצוא מכשירים קרובים ולהתחבר אליהם. בוחרים "אישור".'
        : 'בגרסה הזאת של אנדרואיד, חיפוש בלוטות\' נחשב "מיקום". פינג לא משתמש במיקום שלך בכלל. בוחרים "אישור" או "בזמן השימוש".',
      btn: 'אישור', act: 'gPerms' });
    list.push({ id: 'bt', done: e.btOn !== false, title: 'בלוטות\' דלוק', text: 'בלי בלוטות\' הטלפון לא מקבל ולא מעביר הודעות.', btn: 'הדלקה', act: 'gBt' });
    if (e.locationNeeded) list.push({ id: 'loc', done: e.locationOn !== false, title: 'מיקום דלוק', text: 'באנדרואיד 11 ומטה, בלי "מיקום" דלוק הטלפון לא רואה טלפונים אחרים בבלוטות\'. מדליקים ב"הגדרות" או בתפריט שיורד מלמעלה.', btn: 'פתיחת ההגדרה', act: 'gLoc' });
    list.push({ id: 'bat', done: !!e.batteryFree, title: 'סוללה: בלי הגבלה', text: 'כדי שאנדרואיד לא יעצור את פינג כשהמסך כבוי. בוחרים "אפשר" או "ללא הגבלות".', btn: 'פתיחה', act: 'gBat' });
    if (e.xiaomi) {
      list.push({ id: 'auto', done: !!T.prefs.get('autostart', false), title: 'שיאומי: הפעלה אוטומטית',
        text: 'בטלפוני שיאומי חייבים לאשר "הפעלה אוטומטית" (Autostart), אחרת הטלפון סוגר את פינג ברקע. במסך שנפתח מחפשים את פינג ומדליקים את המתג. אם נפתח מסך אחר: "חיסכון בסוללה" ← "ללא הגבלות".',
        btn: 'פתיחה', act: 'gAuto', manual: true });
      list.push({ id: 'float', done: !!T.prefs.get('floatNotif', false), title: 'שיאומי: התראות קופצות',
        text: 'בשיאומי ההתראות לא קופצות למעלה עד שמדליקים את זה. במסך שנפתח: "הודעות חדשות" ← מדליקים "התראות צפות" (Floating) ו"מסך נעילה".',
        btn: 'פתיחה', act: 'gNotif', manual: true, doneAct: 'gNotifDone' });
    }
    return list;
  };

  T.V.guide = {
    title: 'הגדרות הטלפון',
    notabs: true,
    render: (p) => {
      const list = steps(), left = list.filter((s) => !s.done).length;
      return '<div class="page">' +
        (left ? '<p class="muted">' + (p.first ? 'כמעט סיימנו. ' : '') + 'לוחצים על הכפתור ומאשרים כל חלון שנפתח. זה הכל.</p>' +
          '<button class="btn" data-act="gAll">' + T.ic('check') + (!Object.keys(tried).length ? 'אישור הכל' : (left === 1 ? 'המשך (נשאר אישור אחד)' : 'המשך (נשארו ' + left + ' אישורים)')) + '</button>' : '') +
        '<div class="list">' + list.map((s, i) => '<div class="check' + (s.done ? ' done' : '') + '"><span class="mark">' + (s.done ? T.ic('check') : (i + 1)) + '</span>' +
          '<div class="body"><b>' + T.esc(s.title) + '</b>' + (s.done ? '' : '<span class="small muted">' + T.esc(s.text) + '</span>') +
          (s.done || !s.manual ? '' : '<div class="row-btns"><button class="btn small" data-act="' + s.act + '">' + T.esc(s.btn) + '</button>' +
            '<button class="btn small plain" data-act="' + (s.doneAct || 'gAutoDone') + '">הדלקתי</button></div>') +
          '</div></div>').join('') + '</div>' +
        '<button class="btn plain" data-act="gTestNotif">' + T.ic('bell') + 'התראת ניסיון</button>' +
        '<button class="btn' + (left ? ' plain' : '') + '" data-act="gDone">' + (left ? 'אחר כך' : p.first ? 'הכל מוכן, לצ\'אטים' : 'הכל מוכן') + '</button>' +
        '</div>';
    }
  };

  // "אישור הכל": opens the first thing that isn't approved yet; when the user comes back, the next one (each once)
  let all = false, tried = {}, timer = 0;
  const onGuide = () => { const c = T.R.cur(); return !!c && c.v === 'guide'; };
  const next = () => T.D.loadEnv().then(() => {
    T.R.refresh();
    if (!all) return;
    const s = onGuide() ? steps().filter((x) => !x.done && !tried[x.id])[0] : null;
    if (!s) { all = false; return; }
    tried[s.id] = true;
    T.A[s.act]();
  });
  const later = () => { clearTimeout(timer); timer = setTimeout(next, 600); };
  T.onResume(() => { if (all) later(); });
  T.A.gAll = () => { all = true; tried = {}; next(); };
  /** A settings screen opened: go on when the user is back (resume); if it couldn't open, go on now. */
  const after = (r) => { if (!all || !T.isNative() || (r && r.ok === false)) later(); };
  T.A.gPerms = () => T.N.call('requestPerms').then((e) => { T.D.env = e || T.D.env; return T.N.call('run', { on: true }); }).then((s) => { T.D.state = s; later(); });
  T.A.gBt = () => T.N.call('enableBt').then(after);
  T.A.gLoc = () => T.N.call('openLocation').then(after);
  T.A.gBat = () => T.N.call('openBattery').then(after);
  T.A.gAuto = () => T.N.call('openAutostart').then(after);
  T.A.gAutoDone = () => { T.prefs.set('autostart', true); T.R.refresh(); };
  T.A.gNotif = () => T.N.call('openNotifSettings').then(after);
  T.A.gNotifDone = () => { T.prefs.set('floatNotif', true); T.R.refresh(); };
  /** A notification in 4 seconds: press Home (or lock the phone) and see whether it pops up. */
  T.A.gTestNotif = () => T.N.call('testNotif').then(() => T.toast('בעוד 4 שניות תגיע התראת ניסיון. אפשר ללחוץ "בית" ולראות אם היא קופצת'));
  T.A.gDone = () => {
    T.N.call('run', { on: true }).then((s) => { T.D.state = s; });
    if (T.R.cur().p.first) T.R.go('chats', {}, { root: true }); else T.R.back();
  };
})();
