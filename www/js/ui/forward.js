/* Forwarding a message to another chat (marked "הועברה"): text, picture, GIF, sticker or voice. */
(function () {
  'use strict';
  const T = window.T;
  let what = null;

  T.forwardMsg = (m) => {
    what = m;
    const rows = T.D.chats().filter((c) => T.canWriteIn(c.id)).map((c) => '<button class="wa-row" data-act="fwTo" data-id="' + T.esc(c.id) + '">' +
      (c.id === 'main' || c.id.indexOf('g:') === 0 ? T.chatPic(c.id, 's') : T.pic(T.D.person(c.id), 's')) + '<span class="body"><span class="name"><bdi>' + T.esc(T.D.chatTitle(c.id)) + '</bdi>' + T.tick(c.id) + '</span></span></button>').join('');
    T.sheet('<h2>' + T.ic('forward') + ' העברה אל…</h2><div class="wa-list" style="max-height:58vh;overflow-y:auto;border-radius:12px">' + rows + '</div><button class="btn plain" data-act="sheetNo">ביטול</button>');
    T.loadPhotos(T.$('#layer'));
    T.A.sheetNo = () => T.closeSheet();
  };

  T.A.fwTo = (el) => {
    const to = el.getAttribute('data-id'), m = what;
    T.closeSheet();
    if (!m) return;
    const done = () => { T.toast('הועבר אל ' + T.D.chatTitle(to)); T.D.loadView(); };
    const fail = () => T.toast('לא הצלחתי להעביר');
    if (m.sk) { T.N.call('sticker', { chat: to, id: m.sk }).then(done, fail); return; }
    if (m.vo || m.img || m.fn) {
      T.D.image(m.k).then((url) => {
        if (!url) { fail(); return; }
        const b64 = url.split('base64,')[1];
        const call = m.vo ? T.N.call('voiceFwd', { chat: to, i: b64, s: m.vo, wv: m.wv || '', nm: m.nm || '' }) : m.fn ? T.N.call('file', { chat: to, i: b64, nm: m.fn, x: '' }) : m.gif ? T.N.call('gif', { chat: to, i: b64, x: m.x || '' }) : T.N.call('forward', { chat: to, x: m.x || '', i: b64 });
        call.then(done, fail);
      });
      return;
    }
    T.N.call('forward', { chat: to, x: m.x || '', i: '' }).then(done, fail);
  };
})();
