/* Bringing friends in: Lite itself for another old phone, and – from the admin – the join code.
   (Replaces the regular app's invitation screen.) */
(function () {
  'use strict';
  const T = window.T;
  T.V.invite = {
    title: 'הזמנת חברים',
    render: () => {
      const s = T.D.state || {}, u = s.update || {};
      return '<div class="page"><div class="card"><h2>1. איזו אפליקציה?</h2><p class="small muted">לחבר עם <b>אנדרואיד 6 ומעלה</b> מתאימה פינג הרגילה. הוא מקבל אותה מטלפון שכבר יש בו פינג הרגילה, או מהאתר.</p>' +
        '<p class="small muted">לחבר עם <b>אנדרואיד 4.4</b> שולחים מכאן את לייט בבלוטות\'. אצלו: מאשרים את הקובץ, פותחים, ומאשרים "מקורות לא ידועים".</p></div>' +
        '<button class="btn" data-act="shareApp">' + T.ic('share') + 'שליחת פינג לייט' + (u.shareName ? ' ' + T.esc(u.shareName) : '') + '</button>' +
        (s.code ? '<div class="card"><h2>2. קוד ההצטרפות</h2><p class="small muted">אותו קוד לפינג הרגילה וללייט. נותנים אותו רק לבחורי הישיבה.</p></div><div class="code-box">' + T.esc(s.code) + '</div>' +
          (s.netId ? '<p class="hint center">אחרי שהחבר מצטרף, אצלו ב"מצב הרשת" צריך להופיע <b>מספר הרשת ' + T.esc(s.netId) + '</b>.</p>' : '')
          : '<div class="card"><h2>2. קוד ההצטרפות</h2><p class="small muted">את הקוד החבר מקבל ממנהל הרשת. רק למנהל יש אותו.</p></div>') +
        '<p class="hint center">שתי האפליקציות נמצאות גם באתר:<br><b dir="ltr">' + T.SITE_SHORT + '</b></p></div>';
    }
  };
  T.A.shareApp = () => T.N.call('shareApp').then((r) => { if (r && r.ok === false) T.toast('לא הצלחתי לפתוח את השיתוף'); }, (e) => T.toast(T.why(e)));
})();
