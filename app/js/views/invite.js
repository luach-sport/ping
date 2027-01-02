/* Bringing friends in: the app itself (sent over Bluetooth) and – from the admin – the join code. */
(function () {
  'use strict';
  const T = window.T;
  T.V.invite = {
    title: 'הזמנת חברים',
    render: () => {
      const s = T.D.state || {}, u = s.update || {};
      let html = '<div class="page">';
      html += '<div class="card"><h2>1. שליחת האפליקציה</h2><p class="small muted">אין אינטרנט? שולחים את פינג ישר מהטלפון שלך בבלוטות\'. בטלפון של החבר: מאשרים לקבל את הקובץ, פותחים אותו ומאשרים "התקנה ממקור לא ידוע".</p></div>' +
        '<button class="btn" data-act="shareApp">' + T.ic('share') + 'שליחת פינג' + (u.shareName ? ' ' + T.esc(u.shareName) : '') + ' בבלוטות\'</button>' +
        (u.shareName ? '<p class="hint" style="text-align:center">נשלחת הגרסה הכי חדשה שיש בטלפון שלך. הקובץ נקרא <b dir="ltr">ping-' + T.esc(u.shareName) + '.apk</b></p>' : '');
      if (s.code) {
        html += '<div class="card"><h2>2. קוד ההצטרפות</h2><p class="small muted">בלי הקוד אי אפשר להיכנס לרשת. נותנים אותו רק לבחורי הישיבה.</p></div>' +
          '<div class="code-box">' + T.esc(s.code) + '</div>' +
          (s.netId ? '<p class="hint" style="text-align:center">אחרי שהחבר מצטרף, אצלו ב"מצב הרשת" צריך להופיע <b>מספר הרשת ' + T.esc(s.netId) + '</b>. מספר אחר = טעות בקוד: יוצאים מהרשת ומצטרפים שוב.</p>' : '');
      } else {
        html += '<div class="card"><h2>2. קוד ההצטרפות</h2><p class="small muted">את הקוד החבר מקבל ממנהל הרשת. רק למנהל יש אותו.</p></div>';
      }
      html += '<p class="hint" style="text-align:center">יש לחבר אינטרנט? אפשר להוריד גם מהאתר:<br><b dir="ltr">' + T.SITE_SHORT + '</b></p>';
      return html + '</div>';
    }
  };
  T.A.shareApp = () => T.N.call('shareApp').then((r) => { if (r && r.ok === false) T.toast('לא הצלחתי לפתוח את השיתוף'); }, (e) => T.toast(T.why(e)));
})();
