/* טלפון משותף (off unless someone turns it on): several people on one phone, each with an account and a code. */
(function () {
  'use strict';
  const T = window.T;
  const st = () => T.D.state || {};

  T.V.shared = {
    title: 'טלפון משותף',
    notabs: true,
    render: () => {
      if (!st().shared) {
        return '<div class="page"><div class="card"><h2>' + T.ic('people') + ' כמה אנשים, טלפון אחד</h2><p class="small muted">לכל אחד חשבון משלו וקוד משלו. אף אחד לא רואה את הצ\'אטים של השני. כשמגיעה הודעה למי שלא בפנים, כתוב רק "הודעה חדשה למשה", בלי מה כתוב.</p>' +
          '<p class="small muted">אתה בחשבון הראשון. בוחרים קוד, ואחר כך כל אחד מוסיף את עצמו.</p></div>' + codes('shOn') +
          '<p class="hint">שוכחים את הקוד? רק גיבוי מחזיר את החשבון. כדאי לשמור גיבוי לפני שמפעילים.</p><button class="btn" data-act="shOn">' + T.ic('lock') + 'הפעלה</button></div>';
      }
      const l = st().accounts || [], row = (act, ic, t1, t2, cls) => '<button class="row' + (cls || '') + '" data-act="' + act + '" data-k="' + act + '"><span class="ic-box">' + T.ic(ic) + '</span><span class="grow"><span class="t1">' + t1 + '</span><span class="t2">' + t2 + '</span></span></button>';
      return '<div class="page"><button class="btn" data-act="shLock">' + T.ic('lock') + 'נעילה והחלפת אדם</button><p class="hint center">הטלפון ננעל גם לבד, כשתי דקות אחרי שיוצאים מפינג.</p>' +
        '<div class="section-title">בטלפון הזה</div><div class="list">' + l.map((a) => '<div class="row" style="cursor:default">' + T.pic({ id: a.id, n: a.n }, 's') + '<span class="grow"><span class="t1"><bdi>' + T.esc(a.n) + '</bdi></span></span>' + (a.id === st().me ? '<span class="tag green">בפנים</span>' : '') + '</div>').join('') + '</div>' +
        '<div class="list">' + row('shCode', 'key', 'החלפת הקוד שלי', 'רק של החשבון שלך') +
        (l.length > 1 ? row('shRemove', 'trash', 'הסרת החשבון שלי מהטלפון', 'שאר האנשים נשארים', ' danger') : row('shOff', 'x', 'כיבוי הטלפון המשותף', 'החשבון שלך נשאר, בלי קוד')) + '</div></div>';
    }
  };
  const codes = (act) => '<div class="field"><label for="sh-1">קוד אישי, לפחות 4 תווים</label><input class="input" id="sh-1" type="password" maxlength="30" autocomplete="new-password"></div>' +
    '<div class="field"><label for="sh-2">שוב את הקוד</label><input class="input" id="sh-2" type="password" maxlength="30" autocomplete="new-password" data-enter="' + act + '"></div>';
  const code = () => {
    const a = T.$('#sh-1').value.trim();
    if (a.length < 4) { T.toast('הקוד צריך להיות לפחות 4 תווים'); return ''; }
    if (a !== T.$('#sh-2').value.trim()) { T.toast('שני הקודים לא זהים'); return ''; }
    return a;
  };
  const done = (text) => (s) => { T.D.state = s && s.joined != null ? s : T.D.state; T.D.loadAll().then(() => { T.closeSheet(); if (text) T.toast(text); if (!T.D.door()) T.R.render(true); }); };
  const no = (e) => T.toast(T.why(e));

  T.A.shOn = () => { const c = code(); if (c) T.N.call('sharedOn', { code: c }).then(done('הופעל. עכשיו נועלים, ומי שרוצה מוסיף את עצמו'), no); };
  T.A.shLock = () => T.N.call('accountLock').then(done(''), no);
  T.A.shCode = () => {
    T.sheet('<h2>החלפת הקוד שלי</h2>' + codes('shCodeOk') + '<div class="row-btns"><button class="btn" data-act="shCodeOk">שמירה</button><button class="btn plain" data-act="sheetNo">ביטול</button></div>');
    T.A.sheetNo = () => T.closeSheet();
    T.A.shCodeOk = () => { const c = code(); if (c) T.N.call('accountCode', { code: c }).then(done('הקוד הוחלף'), no); };
  };
  T.A.shOff = () => T.confirm({ title: 'לכבות את הטלפון המשותף?', text: 'פינג ייפתח שוב ישר בחשבון שלך, בלי קוד.', ok: 'כיבוי' }).then((y) => {
    if (!y) return;
    const id = st().me;
    T.N.call('sharedOff').then((s) => { T.prefs.drop(id, true); done('כבוי')(s); }, no);
  });
  T.A.shRemove = () => T.confirm({ title: 'להסיר את החשבון שלך מהטלפון?', text: T.D.view && T.D.view.backupAt ? 'אפשר יהיה להחזיר אותו עם סיסמת הגיבוי.' : 'אין לך גיבוי! בלי גיבוי אי אפשר להחזיר את החשבון. כדאי לשמור גיבוי קודם.', ok: 'הסרה', danger: true }).then((y) => {
    if (!y) return;
    const id = st().me;
    T.N.call('accountRemove').then((s) => { T.prefs.drop(id); done('החשבון הוסר מהטלפון')(s); }, no);
  });
})();
