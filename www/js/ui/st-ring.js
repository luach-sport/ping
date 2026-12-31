/* The ring around a picture when the person has a status: one piece for each status, green = not seen yet, grey = seen.
   In the status list, the chats list and the contacts; a tap on the ring opens the status, from the first one not seen. */
(function () {
  'use strict';
  const T = window.T;
  const R = 23, C = 25;

  const point = (deg) => { const a = (deg - 90) * Math.PI / 180; return (C + R * Math.cos(a)).toFixed(2) + ' ' + (C + R * Math.sin(a)).toFixed(2); };

  /** items: the person's statuses (oldest first). mine: my own statuses (always in the brand colour). */
  T.stRing = (items, inner, mine) => {
    const n = items.length;
    let svg = '';
    if (n === 1) svg = '<circle cx="25" cy="25" r="23" class="' + (mine || !T.D.statusSeen(items[0].k) ? 'new' : 'old') + '"/>';
    else {
      const gap = n > 12 ? 3 : 7, step = 360 / n;
      for (let i = 0; i < n; i++) {
        const a = i * step + gap / 2, b = (i + 1) * step - gap / 2;
        svg += '<path d="M' + point(a) + ' A23 23 0 ' + (b - a > 180 ? 1 : 0) + ' 1 ' + point(b) + '" class="' + (mine || !T.D.statusSeen(items[i].k) ? 'new' : 'old') + '"/>';
      }
    }
    return '<span class="sring' + (mine ? ' mine' : '') + '"><svg viewBox="0 0 50 50" aria-hidden="true">' + svg + '</svg>' + inner + '</span>';
  };

  /** The people with a status, in the order the status screen shows them: with new ones first, and by who posted last. */
  T.D.statusOrder = () => {
    const newest = (s) => s.items.reduce((m, i) => Math.max(m, i.t), 0);
    const all = T.D.otherStatuses().slice().sort((a, b) => newest(b) - newest(a));
    const fresh = all.filter((s) => s.items.some((i) => !T.D.statusSeen(i.k)));
    return fresh.concat(all.filter((s) => fresh.indexOf(s) < 0));
  };

  /** A person's picture for a list: with the ring (a tap opens the status) if they have one. */
  T.picOrRing = (p, size) => {
    const s = T.D.otherStatuses().filter((x) => x.a === p.id)[0];
    if (!s || !s.items.length) return T.picView(p, size);
    return '<span class="ring-tap" data-act="stFrom" data-a="' + T.esc(p.id) + '" aria-label="הסטטוס של ' + T.esc(p.n || '') + '">' + T.stRing(s.items, T.pic(p, size)) + '</span>';
  };
  T.A.stFrom = (el) => {
    const a = el.getAttribute('data-a');
    T.showStatuses(T.D.statusOrder().map((s) => s.a), a);
  };
})();
