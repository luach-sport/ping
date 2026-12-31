/* Light or dark, usual or big text: each is a finished CSS file here (build/css.mjs), and this picks the right one. */
(function () {
  'use strict';
  const T = window.T;
  const name = () => (document.documentElement.getAttribute('data-theme') === 'dark' ? 'dark' : 'light') + (T.prefs.big() ? '-big' : '');
  /** A colour of the look that is on now, for drawings and small bits of style. */
  T.cv = (v) => window.PING_LOOKS[name()][v];
  const put = () => { const l = document.getElementById('look'), h = 'css/' + name() + '.css'; if (l.getAttribute('href') !== h) l.setAttribute('href', h); };
  ['setTheme', 'setBig'].forEach((f) => { const was = T.prefs[f]; T.prefs[f] = (x) => { was(x); put(); }; });
  put();
})();
