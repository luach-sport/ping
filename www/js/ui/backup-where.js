/* Where my backup is: the friends whose phones certainly have it (only phones that met this one directly are known). */
(function () {
  'use strict';
  const T = window.T;
  T.holders = () => { const h = (T.D.state && T.D.state.holders) || {}; return Object.keys(h).filter((u) => T.D.person(u).n).sort((a, b) => h[a] - h[b]); };
  const names = (l) => l.slice(0, 3).map((u) => T.D.name(u)).join(', ') + (l.length > 3 ? ' ועוד ' + (l.length - 3) : '');

  /** The strip on the chats list: while the newest backup isn't at anyone, and once when it got to the first friend. */
  T.backupStrip = () => {
    const v = T.D.view;
    if (!v || !v.backupAt) return '';
    const l = T.holders(), seen = T.prefs.get('bkOk', 0) === v.backupSeq;
    if (seen) return '';
    return '<div class="strip ' + (l.length ? 'ok' : 'warn') + '">' + T.ic('shield') + '<button class="grow" data-act="go" data-v="backup" data-k="bk-strip">' + (l.length ? '<b>הגיבוי שלך שמור אצל ' + T.plural(l.length, 'חבר אחד', 'חברים') + ':</b> ' + T.esc(names(l))
      : '<b>הגיבוי שלך עוד לא הגיע לאף אחד.</b> אל תמחק את האפליקציה') + '</button>' + (l.length ? '<button class="x" data-act="bkOk" aria-label="סגירה">' + T.ic('x') + '</button>' : '') + '</div>';
  };
  T.A.bkOk = () => { T.prefs.set('bkOk', T.D.view.backupSeq); T.R.refresh(); };

  /** On the backup screen: everyone who has it. */
  T.backupWhere = () => {
    if (!T.D.view || !T.D.view.backupAt) return '';
    const l = T.holders(), h = T.D.state.holders || {};
    return l.length ? '<div class="card"><h2>' + T.ic('check') + ' הגיבוי נמצא אצל ' + T.plural(l.length, 'חבר אחד', 'חברים') + '</h2><div class="who-has">' + l.map((u) => '<span>' + T.pic(T.D.person(u), 's') + '<span><b><bdi>' + T.esc(T.D.name(u)) + '</bdi></b><small>' + T.esc(T.ago(h[u])) + '</small></span></span>').join('') + '</div>' +
      '<p class="small muted">כאן רק מי שהטלפון שלך פגש ישירות. מהם הוא ממשיך לאחרים.</p></div>'
      : '<div class="banner warn">' + T.ic('shield') + ' <b>הגיבוי עוד לא הגיע לאף אחד. אל תמחק את האפליקציה!</b> צריך לעבור ליד טלפון של חבר עם פינג. מיד כשהוא מגיע, זה יופיע כאן.</div>';
  };
})();
