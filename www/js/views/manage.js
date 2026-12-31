/* ניהול (only the network's admin): everyone in the network, blocking, freezing and deleting a person, and all of premium:
   how many hearts are needed, what comes with the check, who is close, and cancelling hearts. */
(function () {
  'use strict';
  const T = window.T;
  let part = 'people', q = '';
  const EX = [['check', 'וי כחול ליד השם'], ['frame', 'מסגרת זהב סביב התמונה'], ['stickers', 'מדבקות מיוחדות'], ['colors', 'רקעים מיוחדים לסטטוס'], ['pins', '10 צ\'אטים נעוצים במקום 3']];
  const P = () => T.vip.data();
  const others = () => T.D.people().filter((x) => !x.me);
  const hearts = (id) => (P().c || {})[id] || 0;

  const state = (x) => (x.ban ? '<span class="tag red">חסום</span>' : '') + (x.frz ? '<span class="tag">מוקפא</span>' : '');
  const peopleHtml = () => {
    const l = others().filter((x) => !q || x.n.indexOf(q) >= 0).sort((a, b) => a.n.localeCompare(b.n, 'he'));
    return '<p class="small muted">לוחצים על אדם כדי לחסום, להקפיא או למחוק.</p><div class="list">' + (l.map((x) => '<button class="row" data-act="mnPerson" data-id="' + x.id + '" data-k="m' + x.id + '">' + T.pic(x, 's') +
      '<span class="grow"><span class="t1"><bdi>' + T.esc(x.n) + '</bdi>' + T.tick(x.id) + ' ' + state(x) + '</span><span class="t2">' + T.esc((x.c ? x.c + ' · ' : '') + (x.t ? 'פעילות ' + T.ago(x.t) : '')) + '</span></span></button>').join('') || '<p class="small muted" style="padding:14px">לא נמצא</p>') + '</div>';
  };
  const premiumHtml = () => {
    const p = P(), l = others().filter((x) => !q || x.n.indexOf(q) >= 0).sort((a, b) => hearts(b.id) - hearts(a.id) || a.n.localeCompare(b.n, 'he'));
    return '<div class="card"><h2>כמה לייקים צריך</h2><div class="sp-from"><button class="btn soft small" data-act="mnNeed" data-n="-10" data-k="n-">−10</button><b id="mn-need">' + p.need + '</b><button class="btn soft small" data-act="mnNeed" data-n="10" data-k="n+">+10</button>' +
      '<button class="btn soft small" data-act="mnNeedSet">מספר אחר</button></div><p class="small muted">נספרים לבבות על סטטוסים, מגרסה 1.9 והלאה. לב שהגיע באיחור נספר גם הוא. אצלך הכל פתוח תמיד.</p></div>' +
      '<div class="section-title">מה מקבלים</div><div class="list">' + EX.map((e) => '<button class="row" data-act="mnEx" data-x="' + e[0] + '" data-k="x-' + e[0] + '"><span class="grow"><span class="t1">' + e[1] + '</span></span><span class="switch' + (p.ex[e[0]] !== false ? ' on' : '') + '"></span></button>').join('') + '</div>' +
      '<div class="section-title">מי קרוב</div><div class="list">' + l.map((x) => {
        const n = hearts(x.id), pc = Math.min(100, Math.round(n / p.need * 100)), given = p.give && p.give[x.id], taken = p.take && p.take[x.id];
        return '<button class="row" data-act="mnHearts" data-id="' + x.id + '" data-k="h' + x.id + '">' + T.pic(x, 's') + '<span class="grow"><span class="t1"><bdi>' + T.esc(x.n) + '</bdi>' + T.tick(x.id) + (given ? ' <span class="tag green">נתת ידנית</span>' : taken ? ' <span class="tag red">ביטלת</span>' : '') + '</span>' +
          '<span class="pbar"><i style="width:' + pc + '%"></i></span><span class="t2">' + n + ' מתוך ' + p.need + ' לייקים</span></span></button>';
      }).join('') + '</div>';
  };

  T.V.manage = {
    title: 'ניהול',
    notabs: true,
    render: () => {
      if (!T.D.isAdmin()) return '<div class="empty">רק מנהל הרשת נכנס לכאן</div>';
      return '<div class="page"><div class="seg"><button class="' + (part === 'people' ? 'on' : '') + '" data-act="mnPart" data-p="people" data-k="mp">' + T.ic('people') + 'אנשים</button>' +
        '<button class="' + (part === 'premium' ? 'on' : '') + '" data-act="mnPart" data-p="premium" data-k="mq">' + T.ic('star') + 'פרימיום</button></div>' +
        '<input class="input" id="mn-q" type="search" placeholder="חיפוש שם" value="' + T.esc(q) + '"><div id="mn-body" class="mn-body">' + (part === 'people' ? peopleHtml() : premiumHtml()) + '</div></div>';
    },
    mount: (root) => { const i = T.$('#mn-q', root); if (i) i.addEventListener('input', () => { q = i.value.trim(); T.$('#mn-body', root).innerHTML = part === 'people' ? peopleHtml() : premiumHtml(); T.loadPhotos(root); }); }
  };
  T.A.mnPart = (el) => { part = el.getAttribute('data-p'); T.R.render(false); };

  const run = (method, args, ok) => T.N.call(method, args).then(() => T.D.loadView()).then(() => { if (ok) T.toast(ok); T.R.refresh(); }, (e) => T.toast('לא הצליח: ' + T.why(e)));

  // ---------- one person ----------
  T.manageItems = (x) => [
    { label: x.ban ? 'ביטול החסימה' : 'חסימה', ic: 'ban', act: () => (x.ban ? T.confirm({ title: 'לבטל את החסימה של ' + x.n + '?', ok: 'ביטול חסימה' })
      : T.confirm({ title: 'לחסום את ' + x.n + '?', text: 'ההודעות שלו יוסתרו אצל כולם, והטלפון שלו לא יוכל להתחבר לרשת. אפשר לבטל.', ok: 'חסימה', danger: true })).then((y) => { if (y) run('ban', { u: x.id, on: !x.ban }, x.ban ? 'החסימה בוטלה' : 'נחסם'); }) },
    { label: x.frz ? 'ביטול ההקפאה' : 'הקפאה (עבר לחשבון חדש)', ic: 'freeze', act: () => (x.frz ? T.confirm({ title: 'לבטל את ההקפאה של ' + x.n + '?', text: 'אפשר יהיה שוב לכתוב לו, והוא יוכל לכתוב.', ok: 'ביטול הקפאה' }).then((y) => { if (y) run('freeze', { u: x.id, to: '', on: false }, 'ההקפאה בוטלה'); }) : freeze(x)) },
    { label: 'מחיקה מהרשת', ic: 'trash', danger: true, act: () => wipe(x) }
  ];
  T.A.mnPerson = (el) => { const x = T.D.person(el.getAttribute('data-id')); T.menu(x.n, [{ label: 'פרטים', ic: 'user', act: () => T.R.go('person', { id: x.id }) }].concat(T.manageItems(x))); };

  /** Which account he has now: from a list of everyone. */
  const freeze = (x) => {
    const l = others().filter((p) => p.id !== x.id && !p.ban && !p.frz).sort((a, b) => a.n.localeCompare(b.n, 'he'));
    T.sheet('<h2>' + T.ic('freeze') + ' הקפאת ' + T.esc(x.n) + '</h2><p class="small muted">הצ\'אט הישן נשאר לקריאה, אי אפשר לכתוב בו, והוא נעלם מאנשי הקשר ומרשימות הקבוצות. מה החשבון החדש?</p>' +
      '<div class="wa-list" style="max-height:46vh;overflow-y:auto;border-radius:12px">' + l.map((p) => '<button class="wa-row" data-act="frzTo" data-id="' + p.id + '">' + T.pic(p, 's') + '<span class="body"><span class="name"><bdi>' + T.esc(p.n) + '</bdi></span><span class="sub">' + T.esc((p.c ? p.c + ' · ' : '') + 'פעילות ' + T.ago(p.t)) + '</span></span></button>').join('') + '</div>' +
      '<button class="btn soft" data-act="frzTo" data-id="">אין לו חשבון חדש</button><button class="btn plain" data-act="sheetNo">ביטול</button>');
    T.loadPhotos(T.$('#layer'));
    T.A.sheetNo = () => T.closeSheet();
    T.A.frzTo = (el) => {
      const to = el.getAttribute('data-id');
      T.closeSheet();
      T.confirm({ title: 'להקפיא את ' + x.n + '?', text: (to ? 'בצ\'אט הישן יופיע כפתור לחשבון החדש: ' + T.D.name(to) + (T.D.person(to).c ? ' (' + T.D.person(to).c + ')' : '') + '. ' : '') + 'אפשר לבטל בכל רגע.', ok: 'הקפאה' }).then((y) => { if (y) run('freeze', { u: x.id, to, on: true }, 'הוקפא'); });
    };
  };
  const wipe = (x) => T.confirm({ title: 'למחוק את ' + x.n + ' מהרשת?', text: 'כל ההודעות, הסטטוסים והצ\'אטים איתו יימחקו אצל כולם, והוא לא יוכל לחזור עם החשבון הזה. אם רק עבר לחשבון חדש, עדיף הקפאה.', ok: 'מחיקה', danger: true })
    .then((y) => y && T.confirm({ title: 'בטוח? אי אפשר לבטל את זה.', ok: 'כן, למחוק את ' + x.n, danger: true })).then((y) => {
      if (!y) return;
      T.N.call('wipe', { u: x.id }).then(() => T.D.loadView()).then(() => { T.toast('נמחק. המחיקה עוברת לכולם בבלוטות\''); if (T.R.cur().v === 'person') T.R.back(); else T.R.refresh(); }, (e) => T.toast('לא הצליח: ' + T.why(e)));
    });

  // ---------- premium ----------
  const set = (need, ex) => run('premiumSet', { need, ex: Object.assign({}, P().ex, ex) });
  let wait = null, want = 0;
  T.A.mnNeed = (el) => { // several taps go out together
    want = Math.max(1, (wait ? want : P().need) + +el.getAttribute('data-n'));
    T.$('#mn-need').textContent = want;
    clearTimeout(wait);
    wait = setTimeout(() => { wait = null; set(want, {}); }, 900);
  };
  T.A.mnNeedSet = () => {
    T.sheet('<h2>כמה לייקים צריך</h2><input class="input" id="mn-n" type="tel" inputmode="numeric" maxlength="5" value="' + P().need + '" data-enter="mnNeedOk"><div class="row-btns"><button class="btn" data-act="mnNeedOk">שמירה</button><button class="btn plain" data-act="sheetNo">ביטול</button></div>');
    T.A.sheetNo = () => T.closeSheet();
    T.A.mnNeedOk = () => { const n = parseInt(T.$('#mn-n').value, 10); if (!(n > 0)) return; T.closeSheet(); set(n, {}); };
  };
  T.A.mnEx = (el) => { const x = el.getAttribute('data-x'), o = {}; o[x] = P().ex[x] === false; set(P().need, o); };

  /** One person's hearts: from whom, giving or taking the check by hand, and cancelling hearts. */
  T.A.mnHearts = (el) => {
    const x = T.D.person(el.getAttribute('data-id'));
    T.N.call('premiumFrom', { u: x.id }).then((r) => {
      const from = (r && r.from) || {}, p = P(), given = p.give && p.give[x.id], taken = p.take && p.take[x.id];
      T.sheet('<h2>' + T.esc(x.n) + ' · ' + hearts(x.id) + ' מתוך ' + p.need + '</h2><div class="wa-head" style="padding:0">ממי הגיעו (חודשיים אחרונים)</div>' +
        '<div class="wa-list" style="max-height:38vh;overflow-y:auto;border-radius:12px">' + (Object.keys(from).sort((a, b) => from[b] - from[a]).map((u) => '<div class="wa-row" style="cursor:default;min-height:52px">' + T.pic(T.D.person(u), 's') +
          '<span class="body"><span class="name"><bdi>' + T.esc(T.D.name(u)) + '</bdi></span><span class="sub">' + T.plural(from[u], 'לייק אחד', 'לייקים') + '</span></span><button class="btn small danger" data-act="mnCancel" data-by="' + u + '">ביטול</button></div>').join('') || '<p class="small muted" style="padding:10px 14px">אין</p>') + '</div>' +
        (given || taken ? '<button class="menu-item" data-act="mnMark" data-h="0">' + T.ic('undo') + 'לחזור למצב לפי הלייקים</button>' : '') +
        (T.vip.is(x.id) ? '<button class="menu-item danger" data-act="mnMark" data-h="-1">' + T.ic('x') + 'לקחת את הווי הכחול</button>' : '<button class="menu-item" data-act="mnMark" data-h="1">' + T.ic('star') + 'לתת וי כחול עכשיו</button>') +
        (hearts(x.id) ? '<button class="menu-item danger" data-act="mnCancel" data-by="">' + T.ic('trash') + 'לאפס את כל הלייקים שלו</button>' : '') + '<button class="btn plain" data-act="sheetNo">סגירה</button>');
      T.loadPhotos(T.$('#layer'));
      T.A.sheetNo = () => T.closeSheet();
      T.A.mnMark = (b) => { T.closeSheet(); run('premiumMark', { u: x.id, how: +b.getAttribute('data-h') }, 'עודכן אצל כולם בקרוב'); };
      T.A.mnCancel = (b) => {
        const by = b.getAttribute('data-by');
        T.closeSheet();
        T.confirm({ title: by ? 'לבטל את הלייקים של ' + T.D.name(by) + ' ל' + x.n + '?' : 'לאפס את כל הלייקים של ' + x.n + '?', text: 'הם לא ייספרו יותר. אי אפשר להחזיר אותם.', ok: 'ביטול לייקים', danger: true, cancel: 'חזרה' }).then((y) => { if (y) run('premiumCancel', { u: x.id, by }, 'בוטלו'); });
      };
    }, (e) => T.toast(T.why(e)));
  };
})();
