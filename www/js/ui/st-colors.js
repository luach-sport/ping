/* The colours behind a text status: eight for everyone, and eight more for whoever has the blue check. */
(function () {
  'use strict';
  const T = window.T;
  T.ST_COLORS = ['#1F4E8C', '#2E7D5B', '#8C3B1F', '#6B3F8C', '#B5651D', '#1F7A8C', '#8C1F4E', '#3B3B3B'];
  T.ST_GRADS = [['#0F2027', '#2C7DA0'], ['#7A2E8C', '#F0803C'], ['#0B486B', '#3BA776'], ['#1A1A2E', '#E8B94A'], ['#8E0E3A', '#E45A84'], ['#1D2671', '#C33764'], ['#134E5E', '#71B280'], ['#232526', '#6B7C93']];
  const at = (i) => { const n = T.ST_COLORS.length, k = Math.max(0, i || 0) % (n + T.ST_GRADS.length); return k < n ? { c: T.ST_COLORS[k] } : { g: T.ST_GRADS[k - n] }; };
  T.stBg = (i) => { const b = at(i); return b.c || 'linear-gradient(160deg,' + b.g[0] + ',' + b.g[1] + ')'; };
  T.paintBg = (g, i, w, h) => {
    const b = at(i);
    if (b.c) g.fillStyle = b.c;
    else { const x = g.createLinearGradient(w * 0.2, 0, w * 0.8, h); x.addColorStop(0, b.g[0]); x.addColorStop(1, b.g[1]); g.fillStyle = x; }
    g.fillRect(0, 0, w, h);
  };
  /** How many backgrounds I can choose from. */
  T.myBgs = () => T.ST_COLORS.length + (T.vip && T.vip.has('colors') ? T.ST_GRADS.length : 0);
})();
