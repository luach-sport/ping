/* Who read my message in a group, and who listened to my voice message. Only the writer gets this (Reads.java). */
(function () {
  'use strict';
  const T = window.T;
  const row = (u, t) => '<div class="wa-row" style="cursor:default;min-height:54px">' + T.pic(T.D.person(u), 's') + '<span class="body"><span class="name"><bdi>' + T.esc(T.D.name(u)) + '</bdi>' + T.tick(u) + '</span>' +
    (t ? '<span class="sub">' + T.esc(T.when(t)) + '</span>' : '') + '</span></div>';
  const sheet = (title, html) => {
    T.sheet('<h2>' + title + '</h2><div class="wa-list" style="max-height:60vh;overflow-y:auto;border-radius:12px">' + html + '</div><button class="btn plain" data-act="sheetNo">סגירה</button>');
    T.loadPhotos(T.$('#layer'));
    T.A.sheetNo = () => T.closeSheet();
  };
  const byTime = (l) => l.slice().sort((a, b) => a.t - b.t);

  T.whoRead = (m, chat) => {
    const g = T.D.group(chat), read = byTime(m.rds || []), ids = read.map((r) => r.u), rest = g ? g.m.filter((u) => u !== T.D.view.me && ids.indexOf(u) < 0 && !T.D.person(u).frz) : [];
    sheet(T.ic('eye') + ' מי קרא', '<div class="wa-head">קראו · ' + read.length + '</div>' + (read.map((r) => row(r.u, r.t)).join('') || '<p class="small muted" style="padding:4px 14px 10px">עוד אף אחד</p>') +
      (rest.length ? '<div class="wa-head">עוד לא · ' + rest.length + '</div>' + rest.map((u) => row(u)).join('') : '') +
      '<p class="small muted" style="padding:8px 14px">רק אתה רואה את זה. הסימון מגיע בבלוטות\' כמו הודעה, אז הוא יכול להתעכב. מי שלא עדכן ל-1.9 לא מופיע.</p>');
  };
  T.whoHeard = (m) => sheet(T.ic('mic') + ' מי האזין', byTime(m.hrd || []).map((r) => row(r.u, r.t)).join('') || '<p class="small muted" style="padding:10px 14px">עוד אף אחד. הסימון מגיע בבלוטות\' כמו הודעה, אז הוא יכול להתעכב.</p>');
})();
