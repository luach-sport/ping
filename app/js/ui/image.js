/* Choosing a picture: made small (Bluetooth is slow) – up to 720px, JPEG, under ~75KB. */
(function () {
  'use strict';
  const T = window.T;
  const MAX_B64 = 60000; // ~45KB picture: Bluetooth is slow, smaller = arrives sooner

  const shrink = (img) => {
    const W = img.naturalWidth || img.width, H = img.naturalHeight || img.height; // a picture, or a canvas
    let side = 640, q = 0.55, out = '';
    for (let tries = 0; tries < 8; tries++) {
      const k = Math.min(1, side / Math.max(W, H));
      const c = document.createElement('canvas');
      c.width = Math.max(1, Math.round(W * k));
      c.height = Math.max(1, Math.round(H * k));
      const g = c.getContext('2d');
      g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height);
      g.drawImage(img, 0, 0, c.width, c.height);
      out = c.toDataURL('image/jpeg', q).split(',')[1];
      if (out.length <= MAX_B64) return out;
      if (q > 0.42) q -= 0.1; else side = Math.round(side * 0.8);
    }
    return out.length <= MAX_B64 ? out : '';
  };

  /** The canvas of the picture editor, made small: Base64, or ''. */
  T.shrinkCanvas = shrink;

  /** A profile or group photo: the middle square, 320px, under ~22KB (it goes to everyone, and is shown big). */
  const square = (img) => {
    const side = Math.min(img.naturalWidth, img.naturalHeight);
    let size = 320, q = 0.7, out = '';
    for (let t = 0; t < 6; t++) {
      const c = document.createElement('canvas');
      c.width = c.height = size;
      const g = c.getContext('2d');
      g.fillStyle = '#fff'; g.fillRect(0, 0, size, size);
      g.drawImage(img, (img.naturalWidth - side) / 2, (img.naturalHeight - side) / 2, side, side, 0, 0, size, size);
      out = c.toDataURL('image/jpeg', q).split(',')[1];
      if (out.length <= 30000) return out;
      if (q > 0.45) q -= 0.1; else size = Math.round(size * 0.8);
    }
    return out.length <= 30000 ? out : '';
  };

  /** A picture that is already here (shared from another app): made small the same way. Resolves {b64, url} or null. */
  T.shrinkData = (dataUrl, asPhoto) => new Promise((resolve) => {
    const img = new Image();
    img.onload = () => { const b64 = asPhoto ? square(img) : shrink(img); resolve(b64 ? { b64, url: 'data:image/jpeg;base64,' + b64 } : null); };
    img.onerror = () => resolve(null);
    img.src = dataUrl;
  });

  T.GIF_MAX = 80 * 1024;

  /** Opens the phone's picture chooser (camera = take a picture now). Resolves {b64, url} or null. */
  T.pickImage = (asPhoto, camera, raw) => new Promise((resolve) => {
    const inp = document.createElement('input');
    inp.type = 'file';
    inp.accept = 'image/*';
    if (camera) inp.setAttribute('capture', 'environment');
    inp.style.display = 'none';
    document.body.appendChild(inp);
    inp.onchange = () => {
      const f = inp.files && inp.files[0];
      document.body.removeChild(inp);
      if (!f) { resolve(null); return; }
      const r = new FileReader();
      // a small GIF goes as it is (it keeps moving); a big one becomes a still picture
      if (!asPhoto && f.type === 'image/gif') {
        if (f.size <= T.GIF_MAX) {
          r.onload = () => resolve({ b64: String(r.result).split('base64,')[1], url: r.result, gif: true });
          r.readAsDataURL(f);
          return;
        }
        T.toast('ה-GIF גדול מדי לבלוטות\' (עד 80KB), הוא יישלח כתמונה רגילה');
      }
      if (raw) { r.onload = () => resolve({ url: r.result }); r.readAsDataURL(f); return; }
      r.onload = () => {
        const img = new Image();
        img.onload = () => {
          const b64 = asPhoto ? square(img) : shrink(img);
          if (!b64) { T.toast('התמונה גדולה מדי'); resolve(null); return; }
          resolve({ b64, url: 'data:image/jpeg;base64,' + b64 });
        };
        img.onerror = () => { T.toast('לא הצלחתי לפתוח את התמונה'); resolve(null); };
        img.src = r.result;
      };
      r.readAsDataURL(f);
    };
    inp.click();
  });

  /** For the picture editor: {url} as it is, or a small GIF {b64, url, gif}. */
  T.pickRaw = (camera) => T.pickImage(false, camera, true);
})();
