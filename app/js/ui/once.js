/* A picture that opens once (private chats): the screen can't be photographed while it is shown, and after closing it is
   erased from this phone. A phone with a changed app, or another camera, could still keep it: the screen says so. */
(function () {
  'use strict';
  const T = window.T;

  T.onceHtml = (m) => {
    if (m.opened) return '<span class="once done">' + T.ic('fire') + 'תמונה חד-פעמית · נפתחה</span>';
    if (m.mine) return '<span class="once">' + T.ic('fire') + 'תמונה חד-פעמית' + (m.read ? ' · נפתחה' : '') + '</span>';
    return '<button class="once open" data-act="onceOpen" data-k="' + T.esc(m.k) + '">' + T.ic('fire') + 'תמונה חד-פעמית · לחיצה לפתיחה</button>';
  };

  T.onceNew = (chat) => T.pickFrom().then((p) => {
    if (!p) return;
    T.sheet('<h2>' + T.ic('fire') + ' תמונה חד-פעמית</h2><img class="share-prev" src="' + p.url + '" alt="">' +
      '<p class="small muted">' + T.esc(T.D.name(chat)) + ' יוכל לפתוח אותה פעם אחת, ואחר כך היא נמחקת. בזמן שהיא פתוחה אי אפשר לצלם את המסך (אבל אפשר לצלם בטלפון אחר).</p>' +
      '<div class="row-btns"><button class="btn" data-act="onceSend">שליחה</button><button class="btn plain" data-act="sheetNo">ביטול</button></div>');
    T.A.sheetNo = () => T.closeSheet();
    T.A.onceSend = () => T.N.call('once', { chat, i: p.b64 }).then(() => { T.closeSheet(); T.R.refresh(); }, () => T.toast('לא נשלח'));
  });

  T.A.onceOpen = (el) => {
    if (T.justSwiped && T.justSwiped()) return;
    const k = el.getAttribute('data-k');
    T.D.image(k).then((url) => {
      if (!url) { T.toast('התמונה עוד לא הגיעה במלואה'); return; }
      T.N.call('secure', { on: true }).catch(() => null);
      T.sheet('');
      T.$('#layer').innerHTML = '<div class="once-view"><img src="' + url + '" alt=""><div class="once-bar">' + T.ic('fire') + 'תמונה חד-פעמית: תימחק כשתסגור' +
        '<button class="btn small" data-act="onceClose">סגירה</button></div></div>';
      const b = T.$('#layer .once-bar .btn'); if (b) b.focus();
    });
  };
  T.A.onceClose = () => {
    T.closeSheet();
    T.N.call('secure', { on: false }).catch(() => null);
    T.N.call('openedOnce', { k: T.onceShown }).then(() => T.R.refresh(), () => T.R.refresh());
  };
  // which one is open (set when opening)
  const open0 = T.A.onceOpen;
  T.A.onceOpen = (el) => { T.onceShown = el.getAttribute('data-k'); open0(el); };
})();
