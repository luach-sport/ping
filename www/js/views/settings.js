/* Settings: my profile, the network, inviting, look, leaving, and the credit. */
(function () {
  'use strict';
  const T = window.T;
  const themeName = { system: 'כמו בטלפון', light: 'בהיר', dark: 'כהה' };
  T.V.settings = {
    title: 'הגדרות',
    tab: 'settings',
    top: () => T.netDot(),
    render: () => {
      const me = T.D.me(), s = T.D.state || {}, v = window.PING_VERSION || {};
      const row = (act, ic, t1, t2, extra, cls) => '<button class="row' + (cls ? ' ' + cls : '') + '" data-act="' + act + '" data-k="s-' + act + (extra && extra.v ? extra.v : '') + '"' + (extra && extra.v ? ' data-v="' + extra.v + '"' : '') + '>' +
        '<span class="ic-box">' + T.ic(ic) + '</span><span class="grow"><span class="t1">' + t1 + '</span>' + (t2 ? '<span class="t2">' + t2 + '</span>' : '') + '</span>' + (extra && extra.side ? extra.side : '') + '</button>';
      return '<div class="page">' +
        '<div class="list"><button class="row" data-act="go" data-v="profileEdit" data-k="s-me" style="min-height:76px">' + T.pic(me) + '<span class="grow"><span class="t1"><bdi>' + T.esc(me.n || 'בלי שם') + '</bdi>' + T.tick(me.id) +
        (T.D.isAdmin() ? ' <span class="tag gold">מנהל</span>' : '') + '</span><span class="t2" dir="auto">' + T.esc(me.ab || me.c || 'לחיצה לעריכה') + '</span></span></button></div>' +
        (T.D.isAdmin() ? '<div class="list">' + row('go', 'crown', 'ניהול', 'מחיקה, הקפאה וחסימה של אנשים, ופרימיום', { v: 'manage' }) + '</div>' : '') +
        '<div class="section-title">הרשת' + (T.D.view && T.D.view.netName ? ' · ' + T.esc(T.D.view.netName) : '') + '</div><div class="list">' +
        row('go', 'signal', 'מצב הרשת', T.esc(T.netLine().text), { v: 'net' }) +
        row('go', 'share', 'הזמנת חברים', T.D.isAdmin() ? 'שליחת האפליקציה וקוד ההצטרפות' : 'שליחת האפליקציה בבלוטות\'', { v: 'invite' }) +
        row('go', 'shield', 'הגדרות הטלפון', 'בלוטות\', סוללה, הפעלה אוטומטית', { v: 'guide' }) +
        '</div>' +
        '<div class="list">' + row('go', 'key', 'גיבוי החשבון', T.esc(T.backupLine()), { v: 'backup' }) +
        row('go', 'lock', 'טלפון משותף', s.shared ? 'פעיל. ' + T.plural((s.accounts || []).length, 'חשבון אחד', 'חשבונות') : 'כבוי. כמה אנשים בטלפון אחד', { v: 'shared' }) + '</div>' +
        '<div class="list">' + row('go', 'down', 'עדכון האפליקציה' + (T.updLine().ready ? ' <span class="tag green">חדש</span>' : ''), T.esc(T.updLine().text), { v: 'update' }) + '</div>' +
        '<div class="list">' + row('go', 'info', 'איך פינג עובד', 'הסבר מלא: איך הודעות עוברות, כמה זמן, פרטיות ועוד', { v: 'how' }) +
        row('openSite', 'globe', 'אתר ההסבר', 'כל המסכים עם צילומים, הורדה ושאלות') + '</div>' +
        '<div class="section-title">תצוגה</div><div class="list">' +
        row('theme', 'moon', 'מראה', themeName[T.prefs.theme()] || '') +
        row('bigText', 'text', 'טקסט גדול', 'נוח במסכים קטנים', { side: '<span class="switch' + (T.prefs.big() ? ' on' : '') + '"></span>' }) +
        '</div>' +
        '<div class="list">' + row('leave', 'out', 'יציאה מהרשת', 'מוחק את כל ההודעות מהטלפון הזה', null, 'danger') + '</div>' +
        '<div class="credit"><img src="icon.png" alt="" width="44" height="44"><span class="n">פינג · גרסה ' + T.esc(v.version || '1.0') + (v.build && v.build !== 'dev' ? ' (בנייה ' + T.esc(v.build) + ')' : '') + '</span>' +
        '<span class="by">פותח על ידי <b>Itzko</b></span><span class="site" dir="ltr">' + T.SITE_SHORT + '</span></div>' +
        '</div>';
    }
  };
  T.A.theme = () => T.menu('מראה', ['system', 'light', 'dark'].map((t) => ({ label: themeName[t], ic: 'moon', act: () => { T.prefs.setTheme(t); T.R.render(false); } })));
  /** Opens the site; kosher phones often have no browser, so then the address is shown to open elsewhere. */
  T.A.openSite = () => T.N.call('openUrl', { url: T.SITE_URL }).then((r) => {
    if (r && r.ok === false) T.alertSite();
  }, () => T.alertSite());
  T.alertSite = () => T.confirm({ title: 'אתר ההסבר של פינג', text: 'בטלפון הזה אין דפדפן. אפשר לפתוח את האתר בכל טלפון או מחשב עם אינטרנט: ' + T.SITE_SHORT, ok: 'הבנתי', cancel: '' });
  T.A.bigText = () => { T.prefs.setBig(!T.prefs.big()); T.R.render(false); };
  T.A.leave = () => {
    T.confirm({ title: 'לצאת מהרשת?', text: 'כל ההודעות יימחקו מהטלפון הזה.' + (T.D.state.shared ? ' זה מוציא את כל החשבונות שבטלפון המשותף, לא רק אותך!' : '') + (T.D.view && T.D.view.backupAt && T.holders().length ? '' : ' הגיבוי שלך לא נמצא אצל אף חבר!') + ' כדי לחזור תצטרכו שוב את קוד ההצטרפות, ותופיעו כאדם חדש.' + (T.D.isAdmin() ? ' שימו לב: אתם המנהל. בלי הטלפון הזה לא יהיה מי שימחק ויחסום.' : ''), ok: 'יציאה', danger: true })
      .then((y) => y && T.confirm({ title: 'בטוח? אי אפשר לבטל את זה.', ok: 'כן, לצאת', danger: true }))
      .then((y) => {
        if (!y) return;
        T.N.call('leave').then((s) => { T.D.state = s; T.D.view = null; T.R.go('welcome', {}, { root: true }); });
      });
  };
})();
