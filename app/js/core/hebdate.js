/* The Hebrew calendar, calculated here (old phones don't all have it). Days are counted from the same start as a
   Gregorian date at noon, so clocks and summer time don't matter. Checked against the phone's own calendar in tests. */
(function () {
  'use strict';
  const T = window.T;
  const leap = (y) => (7 * y + 1) % 19 < 7;
  /** Days from the beginning until 1 Tishrei of the year. */
  const newYear = (y) => {
    const months = Math.floor((235 * y - 234) / 19), parts = 12084 + 13753 * months;
    let d = 29 * months + Math.floor(parts / 25920);
    if ((3 * (d + 1)) % 7 < 3) d++;
    return d;
  };
  const start = (y) => {
    const a = newYear(y - 1), b = newYear(y), c = newYear(y + 1);
    return b + (c - b === 356 ? 2 : b - a === 382 ? 1 : 0);
  };
  const NAMES = ['תשרי', 'חשוון', 'כסלו', 'טבת', 'שבט', 'אדר', 'ניסן', 'אייר', 'סיוון', 'תמוז', 'אב', 'אלול'];
  /** The months of a year from Tishrei: [{n, days}]. */
  const months = (y) => {
    const len = start(y + 1) - start(y), full = len % 10 === 5, short = len % 10 === 3, l = [];
    NAMES.forEach((n, i) => {
      if (i === 5 && leap(y)) { l.push({ n: 'אדר א\'', days: 30 }, { n: 'אדר ב\'', days: 29 }); return; }
      l.push({ n, days: i === 1 ? (full ? 30 : 29) : i === 2 ? (short ? 29 : 30) : i === 0 || i === 4 || i === 6 || i === 8 || i === 10 ? 30 : 29 });
    });
    return l;
  };
  // 1 Tishrei 5787 = 12 September 2026
  const ZERO = Math.round(Date.UTC(2026, 8, 12) / 864e5) - start(5787);
  const dayNo = (d) => Math.round(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 864e5) - ZERO;

  const ONES = ['', 'א', 'ב', 'ג', 'ד', 'ה', 'ו', 'ז', 'ח', 'ט'], TENS = ['', 'י', 'כ', 'ל', 'מ', 'נ', 'ס', 'ע', 'פ', 'צ'], HUND = ['', 'ק', 'ר', 'ש', 'ת', 'תק', 'תר', 'תש', 'תת', 'תתק'];
  /** 15 → ט"ו; plain = without the marks. */
  const letters = (n, plain) => {
    n = n % 1000;
    let s = HUND[Math.floor(n / 100)];
    n = n % 100;
    s += n === 15 ? 'טו' : n === 16 ? 'טז' : TENS[Math.floor(n / 10)] + ONES[n % 10];
    if (plain) return s;
    return s.length === 1 ? s + '\'' : s.slice(0, -1) + '"' + s.slice(-1);
  };

  const H = T.heb = {
    letters,
    /** A Date → {y, m (from Tishrei = 0), d, name}. */
    of: (date) => {
      const n = dayNo(date);
      let y = date.getFullYear() + 3761;
      while (start(y) > n) y--;
      while (start(y + 1) <= n) y++;
      let d = n - start(y), m = 0;
      const ms = months(y);
      while (d >= ms[m].days) { d -= ms[m].days; m++; }
      return { y, m, d: d + 1, name: ms[m].n };
    },
    /** One Hebrew month: {y, m, name, days: [Date]}. m may be before or after the year. */
    month: (y, m) => {
      while (m < 0) { y--; m += months(y).length; }
      while (m >= months(y).length) { m -= months(y).length; y++; }
      const ms = months(y);
      let n = start(y);
      for (let i = 0; i < m; i++) n += ms[i].days;
      const days = [];
      for (let i = 0; i < ms[m].days; i++) { const u = new Date((n + i + ZERO) * 864e5); days.push(new Date(u.getUTCFullYear(), u.getUTCMonth(), u.getUTCDate(), 12)); }
      return { y, m, name: ms[m].n, days };
    },
    year: (y) => letters(y),
    /** ט"ו בשבט תשפ"ז */
    text: (date, noYear) => { const h = H.of(date); return letters(h.d) + ' ב' + h.name + (noYear ? '' : ' ' + letters(h.y)); }
  };
  const pad = (n) => (n < 10 ? '0' : '') + n;
  T.isoDay = (d) => d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate());
  T.fromIso = (s) => { const p = s.split('-'); return new Date(+p[0], +p[1] - 1, +p[2], 12); };
})();
