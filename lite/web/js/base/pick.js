/* Choosing a picture and the camera go through Android (LitePlugin.java): <input type=file> does nothing in the
   WebView of Android 4.4. Same answers as ui/image.js. */
(function () {
  'use strict';
  const T = window.T;
  if (!T.isNative()) return;
  T.pickImage = (asPhoto, camera, raw) => T.N.call(camera ? 'liteCamera' : 'litePicture').then((r) => {
    if (!r || !r.b64) return null;
    if (r.gif && !asPhoto) return { b64: r.b64, url: 'data:image/gif;base64,' + r.b64, gif: true };
    const url = 'data:image/' + (r.gif ? 'gif' : 'jpeg') + ';base64,' + r.b64;
    if (raw) return { url };
    return T.shrinkData(url, asPhoto).then((s) => { if (!s) T.toast('לא הצלחתי לפתוח את התמונה'); return s; });
  }, (e) => { T.toast(e.message === 'no app' || e.message === 'no camera' ? 'אין בטלפון אפליקציה מתאימה' : 'לא הצלחתי לפתוח את התמונה'); return null; });
  T.pickRaw = (camera) => T.pickImage(false, camera, true);

  /** ui/… asks the browser to copy; here Android does. */
  try { Object.defineProperty(navigator, 'clipboard', { value: { writeText: (x) => T.N.call('copyText', { x }) } }); } catch (e) { /* the browser's own */ }
})();
