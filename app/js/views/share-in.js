/* A picture or text shared from the gallery (or another app) into Ping: choose where it goes – a chat, a group, or my status. */
(function () {
  'use strict';
  const T = window.T;
  let incoming = null; // {pic: {b64, url}, x}

  /** Asks Android whether something was shared in; tries again while a big picture is still being read. */
  T.shareIn = (tries) => T.N.call('takeShared').then((r) => {
    if (!r || !T.D.state || !T.D.state.joined) return;
    if (r.wait) { if ((tries || 0) < 20) setTimeout(() => T.shareIn((tries || 0) + 1), 300); return; }
    if (!r.img && !r.x) return;
    const go = (pic) => { incoming = { pic, x: r.x || '' }; choose(); };
    if (r.img) T.shrinkData('data:image/jpeg;base64,' + r.img).then((p) => { if (p) go(p); else T.toast('לא הצלחתי לפתוח את התמונה'); });
    else go(null);
  }, () => {});

  const choose = () => {
    const banned = T.D.view && T.D.view.banned;
    if (banned) { T.toast('החשבון חסום, אי אפשר לשלוח'); incoming = null; return; }
    const rows = T.D.chats().filter((c) => T.canWriteIn(c.id)).map((c) =>
      '<button class="wa-row" data-act="shareTo" data-id="' + T.esc(c.id) + '">' + (c.id === 'main' || c.id.indexOf('g:') === 0 ? T.chatPic(c.id, 's') : T.pic(T.D.person(c.id), 's')) +
      '<span class="body"><span class="name"><bdi>' + T.esc(T.D.chatTitle(c.id)) + '</bdi>' + T.tick(c.id) + '</span></span></button>').join('');
    T.sheet('<h2>לשלוח אל…</h2>' + (incoming.pic ? '<img class="share-prev" src="' + incoming.pic.url + '" alt="">' : '<p class="small muted" dir="auto">' + T.esc(incoming.x.slice(0, 140)) + '</p>') +
      '<div class="wa-list" style="max-height:50vh;overflow-y:auto;border-radius:12px">' +
      (incoming.pic ? '<button class="wa-row" data-act="shareTo" data-id="status"><span class="ic-round">' + T.ic('status') + '</span><span class="body"><span class="name">הסטטוס שלי</span></span></button>' : '') +
      rows + '</div><button class="btn plain" data-act="sheetNo">ביטול</button>', () => { incoming = null; });
    T.loadPhotos(T.$('#layer'));
    T.A.sheetNo = () => T.closeSheet();
  };

  T.A.shareTo = (el) => {
    const to = el.getAttribute('data-id'), it = incoming;
    incoming = null;
    T.closeSheet();
    if (!it) return;
    if (to === 'status') { T.statusWithPicture(it.pic, it.x); return; }
    T.R.go('chats', {}, { root: true });
    T.R.go('chat', { id: to });
    setTimeout(() => T.chatPrefill(it.pic, it.x), 120);
  };
})();
