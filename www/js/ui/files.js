/* Documents (PDF, Word…) and sound files in a chat: choosing, sending, opening and saving. Small ones only: Bluetooth is slow. */
(function () {
  'use strict';
  const T = window.T;
  const kb = (n) => Math.max(1, Math.round((n || 0) / 1024)) + 'KB';

  T.fileHtml = (m) => '<button class="file" data-act="fileOpen" data-k="' + T.esc(m.k) + '">' + T.ic('file') + '<span class="fb"><b dir="auto">' + T.esc(m.fn) + '</b><small>' + kb(m.fs) + ' · לחיצה לפתיחה</small></span></button>';
  T.openFile = (m) => T.N.call('openFile', { k: m.k, name: m.fn }).then((r) => {
    if (r && r.ok) return;
    T.confirm({ title: 'אי אפשר לפתוח כאן', text: 'או שהקובץ עוד לא הגיע במלואו, או שאין בטלפון אפליקציה שפותחת אותו. אפשר לשמור אותו בהורדות.', ok: 'שמירה' }).then((y) => { if (y) T.saveFile(m.k, m.fn); });
  }, () => T.toast('לא הצלחתי לפתוח'));
  T.A.fileOpen = (el) => { if (T.justSwiped && T.justSwiped()) return; const m = T.chatItem(el.getAttribute('data-k')); if (m) T.openFile(m); };

  /** Asks before it goes out: what, how heavy, and where. */
  const ask = (html, go) => new Promise((resolve) => {
    let ok = false;
    T.sheet(html + '<div class="row-btns"><button class="btn" data-act="fileGo">שליחה</button><button class="btn plain" data-act="sheetNo">ביטול</button></div>', () => { T.player.stop(); if (!ok) resolve(); });
    T.A.sheetNo = () => T.closeSheet();
    T.A.fileGo = () => { ok = true; T.closeSheet(); go().then(resolve, (e) => { T.toast('לא נשלח: ' + T.why(e)); resolve(); }); };
  });

  T.sendFile = (chat) => T.N.call('pickFile').then((f) => {
    if (!f || !f.i) return null;
    return ask('<h2>' + T.ic('file') + ' שליחת מסמך</h2><div class="file as-card">' + T.ic('file') + '<span class="fb"><b dir="auto">' + T.esc(f.nm) + '</b><small>' + kb(f.size) + ' · אל ' + T.esc(T.D.chatTitle(chat)) + '</small></span></div>',
      () => T.N.call('file', { chat, i: f.i, nm: f.nm, x: '' }));
  }, (e) => T.toast(T.why(e)));

  T.sendSound = (chat) => T.pickSound().then((r) => {
    if (!r) return null;
    T.D.images.new = 'data:audio/mp4;base64,' + r.i;
    return ask('<h2>' + T.ic('music') + ' שליחת שמע</h2><div class="as-card">' + T.voiceHtml({ k: 'new', vo: r.s, wv: r.wv, nm: r.nm || 'שמע' }) + '</div><p class="small muted">אל ' + T.esc(T.D.chatTitle(chat)) + '</p>',
      () => T.N.call('sound', { chat, i: r.i, s: r.s, wv: r.wv, nm: r.nm }));
  });
})();
