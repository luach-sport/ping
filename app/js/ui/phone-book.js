/* The yeshiva's phone book: only the network's admin adds. Everyone can dial, copy, and add to the phone's own contacts. */
(function () {
  'use strict';
  const T = window.T;
  let q = '';
  const all = () => T.D.info().book.map((x, i) => Object.assign({ i }, x));
  const list = () => all().filter((x) => !q || (x.n + ' ' + x.c + ' ' + x.p).indexOf(q) >= 0).sort((a, b) => (a.c || 'תתת').localeCompare(b.c || 'תתת', 'he') || a.n.localeCompare(b.n, 'he'));
  const rows = () => {
    const l = list();
    if (!l.length) return '<div class="empty">' + T.ic('book', 'big-i') + '<span class="small">' + (q ? 'לא נמצא' : T.D.isAdmin() ? 'האלפון ריק. מוסיפים כאן את המספרים שכולם צריכים.' : 'האלפון עוד ריק. מנהל הרשת מוסיף אליו מספרים.') + '</span></div>';
    let cat = null, html = '';
    l.forEach((x) => {
      if ((x.c || '') !== cat) { cat = x.c || ''; html += (html ? '</div>' : '') + '<div class="section-title">' + T.esc(cat || 'כללי') + '</div><div class="list">'; }
      html += '<div class="pb-row"><button class="row" data-act="pbOpen" data-i="' + x.i + '"><span class="grow"><span class="t1" dir="auto">' + T.esc(x.n) + '</span><span class="t2"><bdi dir="ltr">' + T.esc(x.p) + '</bdi></span></span></button>' +
        '<button class="pb-call" data-act="pbDial" data-i="' + x.i + '" aria-label="חיוג אל ' + T.esc(x.n) + '">' + T.ic('phone') + '</button></div>';
    });
    return html + '</div>';
  };

  T.bookHtml = () => (T.D.isAdmin() ? '<button class="btn" data-act="pbNew" data-k="pb-new">' + T.ic('plus') + 'הוספת מספר</button>' : '') +
    (T.D.info().book.length ? '<input class="input" id="pb-q" type="search" placeholder="חיפוש שם או מספר" value="' + T.esc(q) + '">' : '') + '<div id="pb-list" class="pb-list">' + rows() + '</div>' +
    (T.D.info().book.length ? '<button class="btn plain" data-act="pbAll">' + T.ic('userplus') + 'שמירת כולם באנשי הקשר של הטלפון</button>' : '');
  T.bookMount = (root) => { const i = T.$('#pb-q', root); if (i) i.addEventListener('input', () => { q = i.value.trim(); T.$('#pb-list', root).innerHTML = rows(); }); };

  const at = (el) => T.D.info().book[+el.getAttribute('data-i')];
  const did = (r, no) => { if (!r || r.ok === false) T.toast(no); };
  T.A.pbDial = (el) => { const x = at(el); if (x) T.N.call('dial', { p: x.p }).then((r) => did(r, 'אין בטלפון הזה חייגן'), () => T.toast('לא הצלחתי')); };
  T.A.pbOpen = (el) => {
    const x = at(el), i = +el.getAttribute('data-i');
    if (!x) return;
    const items = [
      { label: 'חיוג', ic: 'phone', act: () => T.A.pbDial(el) },
      { label: 'העתקת המספר', ic: 'copy', act: () => T.copyText(x.p) },
      { label: 'שמירה באנשי הקשר', ic: 'userplus', act: () => T.N.call('addContact', { n: x.n, p: x.p }).then((r) => did(r, 'אין בטלפון הזה אנשי קשר'), () => T.toast('לא הצלחתי')) }
    ];
    if (T.D.isAdmin()) {
      items.push({ label: 'עריכה', ic: 'pencil', act: () => form(x, i) });
      items.push({ label: 'מחיקה מהאלפון', ic: 'trash', danger: true, act: () => T.confirm({ title: 'למחוק את ' + x.n + '?', text: 'המספר יימחק מהאלפון של כולם.', ok: 'מחיקה', danger: true }).then((y) => { if (y) save(T.D.info().book.filter((z, j) => j !== i), 'נמחק'); }) });
    }
    T.menu(x.n + ' · ' + x.p, items);
  };
  T.A.pbAll = () => T.N.call('addContacts').then((r) => did(r, 'אין בטלפון הזה אפליקציה שמוסיפה אנשי קשר מקובץ'), () => T.toast('לא הצלחתי'));

  const save = (l, ok) => T.N.call('book', { l }).then(() => T.D.loadView()).then(() => { T.closeSheet(); T.toast(ok); T.R.render(false); }, (e) => T.toast('לא נשמר: ' + T.why(e)));
  T.A.pbNew = () => form(null, -1);
  const form = (x, i) => {
    const cats = {};
    T.D.info().book.forEach((z) => { if (z.c) cats[z.c] = 1; });
    T.sheet('<h2>' + (x ? 'עריכת מספר' : 'מספר חדש באלפון') + '</h2>' +
      '<div class="field"><label for="pb-n">שם</label><input class="input" id="pb-n" maxlength="60" dir="auto" value="' + T.esc(x ? x.n : '') + '" placeholder="לדוגמה: מזכירות הישיבה"></div>' +
      '<div class="field"><label for="pb-p">מספר</label><input class="input" id="pb-p" type="tel" maxlength="24" dir="ltr" value="' + T.esc(x ? x.p : '') + '"></div>' +
      '<div class="field"><label for="pb-c">קבוצה (לא חובה)</label><input class="input" id="pb-c" maxlength="30" dir="auto" value="' + T.esc(x ? x.c : '') + '" placeholder="לדוגמה: צוות" data-enter="pbOk"></div>' +
      (Object.keys(cats).length ? '<div class="chips">' + Object.keys(cats).slice(0, 8).map((c) => '<button class="chip" data-act="pbCat">' + T.esc(c) + '</button>').join('') + '</div>' : '') +
      '<div class="row-btns"><button class="btn" data-act="pbOk">שמירה</button><button class="btn plain" data-act="sheetNo">ביטול</button></div>');
    T.A.sheetNo = () => T.closeSheet();
    T.A.pbCat = (el) => { T.$('#pb-c').value = el.textContent; };
    T.A.pbOk = () => {
      const n = T.$('#pb-n').value.trim(), p = T.$('#pb-p').value.replace(/[^0-9+*#-]/g, ''), c = T.$('#pb-c').value.trim();
      if (!n) { T.toast('צריך לכתוב שם'); return; }
      if (p.length < 2) { T.toast('צריך לכתוב מספר'); return; }
      const l = T.D.info().book.slice();
      if (i >= 0) l[i] = { n, p, c }; else l.push({ n, p, c });
      save(l, i >= 0 ? 'נשמר' : 'נוסף לאלפון');
    };
  };
})();
