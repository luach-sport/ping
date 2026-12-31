/* סטטוס: my status and the others' from the last 24 hours (new ones first, with a coloured ring). */
(function () {
  'use strict';
  const T = window.T;
  const ago = (items) => T.ago(items.reduce((m, i) => Math.max(m, i.t), 0));

  T.V.updates = {
    title: 'סטטוס',
    tab: 'updates',
    top: () => T.tabTop(),
    render: () => {
      const me = T.D.me(), mine = T.D.myStatuses();
      const others = T.D.statusOrder();
      const fresh = others.filter((s) => s.items.some((i) => !T.D.statusSeen(i.k)));
      const seen = others.filter((s) => fresh.indexOf(s) < 0);
      const row = (s) => '<button class="wa-row" data-act="stOpen" data-a="' + s.a + '" data-k="st' + s.a + '">' + T.stRing(s.items, T.pic(T.D.person(s.a))) +
        '<span class="body"><span class="name"><bdi>' + T.esc(T.D.name(s.a)) + '</bdi>' + T.tick(s.a) + '</span><span class="sub">' + T.esc(ago(s.items)) + '</span></span></button>';
      let html = T.netBar() + '<div class="wa-list list-pad">' +
        '<button class="wa-row" data-act="' + (mine.length ? 'stMine' : 'stNewMenu') + '" data-k="st-me"><span style="position:relative;display:flex">' +
        (mine.length ? T.stRing(mine, T.pic(me), true) : T.pic(me)) + '<span class="add-badge">' + T.ic('plus') + '</span></span>' +
        '<span class="body"><span class="name">הסטטוס שלי</span><span class="sub">' + (mine.length ? T.esc(T.plural(mine.length, 'עדכון אחד', 'עדכונים') + ' · ' + ago(mine)) : 'לחיצה להוספה. אחרי 24 שעות עובר לקבוצה "סטטוס"') + '</span></span></button>';
      if (fresh.length) html += '<div class="wa-head">עדכונים אחרונים</div>' + fresh.map(row).join('');
      if (seen.length) html += '<div class="wa-head">עדכונים שנצפו</div>' + seen.map(row).join('');
      if (!others.length) html += '<div class="empty">' + T.ic('status', 'big-i') + '<span class="small">כשבחורים יעלו סטטוס, הוא יופיע כאן ל-24 שעות.</span></div>';
      if (T.D.oldStatuses().length) html += '<button class="wa-row" data-act="go" data-v="archive" data-k="st-old"><span class="ic-round">' + T.ic('clock') + '</span><span class="body"><span class="name">סטטוסים מהשבוע</span><span class="sub">הקבוצה "סטטוס": כל מה שעברו לו 24 שעות</span></span></button>';
      html += '</div>';
      if (!(T.D.view && T.D.view.banned)) {
        html += '<button class="fab second" data-act="stText" aria-label="סטטוס טקסט">' + T.ic('pencil') + '</button>' +
          '<button class="fab" data-act="stPhoto" aria-label="סטטוס עם תמונה או שמע">' + T.ic('camera') + '</button>';
      }
      return html;
    }
  };

  T.A.stOpen = (el) => {
    const a = el.getAttribute('data-a');
    T.showStatuses(T.D.statusOrder().map((s) => s.a), a);
  };
  T.A.stMine = () => T.showStatuses([T.D.view.me], T.D.view.me);
  T.A.stNewMenu = () => T.menu('סטטוס חדש', [
    { label: 'טקסט על רקע צבעוני', ic: 'pencil', act: () => T.A.stText() },
    { label: 'תמונה או שמע', ic: 'camera', act: () => T.A.stPhoto() }
  ]);
})();
