/* After joining, and from the settings. Android 4.4 asks for everything when the app is installed, so only the
   Bluetooth switch is left here, and a way to try a notification. (Replaces the regular app's guide.) */
(function () {
  'use strict';
  const T = window.T;
  T.V.guide = {
    title: 'הגדרות הטלפון',
    notabs: true,
    render: (p) => {
      const e = T.D.env || {}, on = e.btOn !== false, none = e.bt === false || e.ble === false;
      const step = (done, n, title, text, btn) => '<div class="check' + (done ? ' done' : '') + '"><span class="mark">' + (done ? T.ic('check') : n) + '</span><div class="body"><b>' + title + '</b><span class="small muted">' + text + '</span>' + (btn || '') + '</div></div>';
      return '<div class="page">' +
        (none ? '<div class="banner warn">בטלפון הזה אין בלוטות\' מהסוג שפינג צריכה (בלוטות\' 4). אפשר להסתכל באפליקציה, אבל הודעות לא יעברו.</div>' : '') +
        '<div class="list">' +
        step(on && !none, 1, 'בלוטות\' דלוק', on ? 'בלי בלוטות\' הודעות לא עוברות, אז משאירים אותו דלוק.' : 'בלי בלוטות\' הטלפון לא מקבל ולא מעביר הודעות.', on || none ? '' : '<button class="btn small" data-act="gBt">הדלקה</button>') +
        step(false, 2, 'לא לסגור את פינג', 'יש התראה קבועה "פינג לייט פעיל". משאירים אותה, ולא סוגרים את פינג מרשימת האפליקציות הפתוחות.') +
        step(false, 3, 'צריך חבר עם פינג הרגילה', 'שני טלפונים עם לייט לא מעבירים הודעות זה לזה. עומדים ליד מי שיש לו פינג הרגילה.') +
        '</div>' +
        '<button class="btn plain" data-act="go" data-v="lite">' + T.ic('info') + 'מה יש ומה אין בלייט</button>' +
        '<button class="btn plain" data-act="gTestNotif">' + T.ic('bell') + 'התראת ניסיון</button>' +
        '<button class="btn" data-act="gDone">' + (p.first ? 'לצ\'אטים' : 'סיום') + '</button></div>';
    }
  };
  T.A.gBt = () => T.N.call('enableBt').then(() => setTimeout(() => T.D.loadEnv().then(() => T.R.refresh()), 1500));
  T.A.gTestNotif = () => T.N.call('testNotif').then(() => T.toast('בעוד 4 שניות תגיע התראת ניסיון'));
  T.A.gDone = () => {
    T.N.call('run', { on: true }).then((s) => { T.D.state = s; });
    if (T.R.cur().p.first) T.R.go('chats', {}, { root: true }); else T.R.back();
  };
})();
