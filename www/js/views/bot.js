/* "אושיית רשת": a chat with Ping itself about the likes and the blue check. It answers on this phone, nothing passes over
   Bluetooth. Writing "לייקים" or "מידע", or the buttons (keypad phones). */
(function () {
  'use strict';
  const T = window.T;
  const WHAT = { check: 'וי כחול ליד השם, שכולם רואים', frame: 'מסגרת זהב סביב תמונת הפרופיל', stickers: 'מדבקות פינגווין מיוחדות', colors: '8 רקעים מיוחדים לסטטוס', pins: 'אפשר לנעוץ 10 צ\'אטים במקום 3' };
  const P = () => T.vip.data();
  const said = () => T.prefs.get('bot', []);
  const say = (l) => { T.prefs.set('bot', said().concat(l).slice(-40)); };

  const face = (size) => '<span class="pic' + (size ? ' ' + size : '') + '" style="background:#1F4E8C url(icon.png) center/cover" aria-hidden="true"></span>';
  T.botRow = () => {
    const l = said(), last = l[l.length - 1];
    let since = T.prefs.get('botAt', 0); // it "came" the first time this phone opened 1.9
    if (!since) { since = Date.now(); T.prefs.set('botAt', since); }
    return { t: last ? last.t : since, html: '<button class="wa-row" data-act="go" data-v="bot" data-k="c-bot">' + face() + '<span class="body"><span class="line1"><span class="name">אושיית רשת' + T.tickMark() + '</span><span class="time">' + T.esc(last ? T.chatTime(last.t) : '') + '</span></span>' +
      '<span class="line2"><span class="prev">' + (T.vip.is(T.D.view.me) ? 'יש לך וי כחול!' : P().mine + ' מתוך ' + P().need + ' לייקים') + '</span></span></span></button>' };
  };

  const likes = () => {
    const p = P(), n = p.mine, pc = Math.min(100, Math.round(n / p.need * 100)), mine = T.vip.is(T.D.view.me);
    return (mine ? '<b>יש לך וי כחול!</b> ' + (T.D.isAdmin() ? 'אתה מנהל הרשת, אז הכל פתוח אצלך תמיד.' : 'יש לך ' + n + ' לייקים.') : 'יש לך <b>' + n + '</b> מתוך <b>' + p.need + '</b> לייקים.') +
      '<span class="pbar"><i style="width:' + (mine ? 100 : pc) + '%"></i></span>' + (mine ? '' : n >= p.need ? 'הגעת ליעד! הווי יגיע ברגע שהטלפון של המנהל יעדכן.' : 'נשארו עוד <b>' + (p.need - n) + '</b>.') +
      '<small>' + (p.t ? 'נכון ל' + T.dayName(p.t) + ' ' + T.clock(p.t) + '. ' : '') + 'סופרים לבבות על הסטטוסים שלך. הטלפון של המנהל סופר ומעדכן את כולם, אז זה יכול להתעכב כמה שעות.</small>';
  };
  const info = () => {
    const p = P(), l = Object.keys(WHAT).filter((k) => p.ex[k] !== false);
    return 'מי שמגיע ל-<b>' + p.need + '</b> לייקים על הסטטוסים שלו נהיה <b>אושיית רשת</b> ומקבל:<ul>' + l.map((k) => '<li>' + WHAT[k] + '</li>').join('') + '</ul>איך מקבלים? מעלים סטטוסים, וכל לב שמקבלים נספר. לב לעצמך לא נספר.';
  };
  const hello = 'שלום! כאן רואים כמה לייקים יש לך עד הווי הכחול. לוחצים על כפתור, או כותבים "לייקים" או "מידע".';
  const answer = (q) => (q === 'likes' ? likes() : q === 'info' ? info() : 'אני מכיר שתי מילים: <b>לייקים</b> ו<b>מידע</b>.');

  const html = () => '<div class="sys-chip">הצ\'אט הזה עובד בתוך הטלפון שלך. שום דבר לא נשלח ברשת.</div>' +
    '<div class="msg in first"><span class="txt">' + T.esc(hello) + '</span></div>' + said().map((m) => '<div class="msg out first"><span class="txt" dir="auto">' + T.esc(m.x) + '</span><span class="meta">' + T.clock(m.t) + '</span></div><div class="msg in first bot-a">' + answer(m.q) + '</div>').join('');

  T.V.bot = {
    notabs: true,
    fill: true,
    header: () => '<span class="chat-top">' + face('s') + '<span class="t"><b>אושיית רשת' + T.tickMark() + '</b><span>עונה מיד</span></span></span>',
    render: () => '<div class="chat-wrap"><div class="msgs-wrap"><div class="msgs" id="msgs">' + html() + '</div></div><div class="bot-btns"><button class="btn soft small" data-act="botAsk" data-q="likes" data-k="b1">' + T.ic('heart') + 'לייקים</button><button class="btn soft small" data-act="botAsk" data-q="info" data-k="b2">' + T.ic('info') + 'מידע</button></div>' +
      '<div class="bar"><div class="field-pill"><textarea id="bot-x" rows="1" dir="auto" placeholder="לייקים / מידע"></textarea></div><button class="go" data-act="botSend" aria-label="שליחה">' + T.ic('send') + '</button></div></div>',
    mount: (root) => { const b = T.$('#msgs', root); b.scrollTop = b.scrollHeight; }
  };
  const ask = (x, q) => { say([{ x, q, t: Date.now() }]); const b = T.$('#msgs'); b.innerHTML = html(); b.scrollTop = b.scrollHeight; };
  T.A.botAsk = (el) => { const q = el.getAttribute('data-q'); ask(q === 'likes' ? 'לייקים' : 'מידע', q); };
  T.A.botSend = () => {
    const t = T.$('#bot-x'), x = t.value.trim().slice(0, 200);
    if (!x) return;
    t.value = '';
    ask(x, /לייק|לב/.test(x) ? 'likes' : /מידע|מה|איך/.test(x) ? 'info' : '');
  };
})();
