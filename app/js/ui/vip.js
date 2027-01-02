/* The blue check ("אושיית רשת") and what comes with it: who has it, the ✓ next to the name, and the gold frame.
   Who has it is decided on the admin's phone (Premium.java). */
(function () {
  'use strict';
  const T = window.T;
  const P = () => (T.D.view && T.D.view.premium) || { need: 100, ex: {}, v: [], mine: 0 };
  const V = T.vip = {
    data: P,
    is: (id) => P().v.indexOf(id) >= 0,
    /** This extra is switched on by the admin, and I have the check. */
    has: (x) => !!T.D.view && P().ex[x] !== false && V.is(T.D.view.me),
    frame: (id) => P().ex.frame !== false && V.is(id)
  };
  /** The check itself: a blue circle, so nobody takes it for ✓✓. */
  T.tickMark = () => '<svg class="vip" viewBox="0 0 24 24" role="img" aria-label="אושיית רשת"><circle cx="12" cy="12" r="11"/><path d="m7 12.5 3.500 3.500L17 8.500"/></svg>'.replace(/\.500/g, '.5');
  T.tick = (id) => (P().ex.check !== false && V.is(id) ? T.tickMark() : '');
})();
