/* Pictures out to the phone's gallery (Pictures/Ping), and in: choosing between the camera and the gallery. */
(function () {
  'use strict';
  const T = window.T;

  /** what: {b64} a picture I have here, or {k} the picture of a message/status/profile. */
  T.saveImage = (what) => T.N.call('saveImage', { b64: what.b64 || '', k: what.k || '', name: what.name || 'ping' })
    .then((r) => T.toast(r && r.ok ? 'נשמר בגלריה (תיקיית Ping)' : 'לא הצלחתי לשמור'), () => T.toast('לא הצלחתי לשמור'));

  /** Camera or gallery, then the picture made small (T.pickImage). Resolves {b64, url} or null. */
  T.pickFrom = (asPhoto) => new Promise((resolve) => {
    T.menu('הוספת תמונה', [
      { label: 'צילום במצלמה', ic: 'camera', act: () => T.pickImage(asPhoto, true).then(resolve) },
      { label: 'בחירה מהגלריה', ic: 'image', act: () => T.pickImage(asPhoto, false).then(resolve) }
    ], '', () => resolve(null)); // closed without choosing
  });
})();
