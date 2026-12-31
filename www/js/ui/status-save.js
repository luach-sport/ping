/* Saving a status to the gallery: like a screenshot of it (ui/status-paint.js), or only the picture / the text on its colour. */
(function () {
  'use strict';
  const T = window.T;

  const jpg = (c) => c.toDataURL('image/jpeg', 0.9).split(',')[1];
  const saveAll = (list) => {
    let ok = 0;
    const next = (i) => (i >= list.length ? Promise.resolve() : T.N.call('saveImage', { b64: list[i], k: '', name: list.length > 1 ? 'status-' + (i + 1) : 'status' })
      .then((r) => { if (r && r.ok) ok++; return next(i + 1); }));
    return next(0).then(() => T.toast(ok === list.length ? (ok > 1 ? ok + ' תמונות נשמרו בגלריה (תיקיית Ping)' : 'נשמר בגלריה (תיקיית Ping)') : 'לא הצלחתי לשמור'), () => T.toast('לא הצלחתי לשמור'));
  };

  /** Everything on the screen, with all of the text. pos: {i, n} which of the person's statuses it is. */
  T.saveShot = (it, a, pos) => T.statusShots(it, a, pos).then((cs) => saveAll(cs.map(jpg)));

  /** Only the picture as it came. */
  T.savePlain = (it) => T.saveImage({ k: it.k, name: 'status' });

  T.saveStatus = (it, a, pos) => { if (it.img) T.menu('שמירה בגלריה', [
    { label: 'צילום של כל הסטטוס', ic: 'user', act: () => T.saveShot(it, a, pos) },
    { label: 'רק התמונה', ic: 'image', act: () => T.savePlain(it) }
  ]); else T.saveShot(it, a, pos); };
})();
