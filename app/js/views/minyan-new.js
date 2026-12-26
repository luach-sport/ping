/* "חסר לי מניין": which prayer, where, when, how many are missing. Quick buttons, so it works with keys too. */
(function () {
  'use strict';
  const T = window.T;
  const PRAYERS = ['שחרית', 'מנחה', 'מעריב', 'אחר'];
  let tf = '', need = 3, w = 0;

  const roundUp = (t, m) => Math.ceil(t / (m * 60000)) * m * 60000;
  const guess = () => { const h = new Date().getHours(); return h < 11 ? 'שחרית' : h < 18 ? 'מנחה' : 'מעריב'; };

  T.V.minyanNew = {
    title: 'חסר לי מניין',
    notabs: true,
    render: () => {
      tf = guess(); need = 3; w = roundUp(Date.now() + 10 * 60000, 5);
      return '<div class="page">' +
        '<div class="field"><label>איזו תפילה?</label><div class="chips" id="mn-tf">' + PRAYERS.map((p) => '<button class="chip' + (p === tf ? ' on' : '') + '" data-act="mnTf" data-p="' + p + '">' + p + '</button>').join('') + '</div></div>' +
        '<div class="field"><label for="mn-pl">איפה?</label><input class="input" id="mn-pl" maxlength="60" placeholder="לדוגמה: בית המדרש הקטן, חדר 12" value="' + T.esc(T.prefs.get('mnPlace', '')) + '"></div>' +
        '<div class="field"><label>מתי?</label><div class="chips" id="mn-w">' +
        [['עכשיו', 0], ['בעוד 10 דק\'', 10], ['בעוד חצי שעה', 30], ['בעוד שעה', 60]].map((c) => '<button class="chip" data-act="mnWhen" data-m="' + c[1] + '">' + c[0] + '</button>').join('') +
        '</div><input class="input" id="mn-time" type="time" value="' + T.clock(w) + '"></div>' +
        '<div class="field"><label>כמה חסרים?</label><div class="stepper-row"><button class="btn plain small" data-act="mnNeed" data-d="-1" aria-label="פחות">−</button>' +
        '<b id="mn-need">' + need + '</b><button class="btn plain small" data-act="mnNeed" data-d="1" aria-label="יותר">+</button></div></div>' +
        '<div class="field"><label for="mn-x">הערה (לא חובה)</label><input class="input" id="mn-x" maxlength="200" placeholder="לדוגמה: יש חיוב, מי שבא שיגיע 5 דקות לפני"></div>' +
        '<button class="btn" data-act="mnSend">' + T.ic('send') + 'שליחה לכל הישיבה</button>' +
        '<p class="hint">כולם מקבלים התראה, ורואים כמה עוד חסרים. כשמגיעים ל-10 כתוב "יש מניין".</p></div>';
    }
  };

  T.A.mnTf = (el) => { tf = el.getAttribute('data-p'); T.$$('#mn-tf .chip').forEach((c) => c.classList.toggle('on', c === el)); };
  T.A.mnWhen = (el) => { const m = +el.getAttribute('data-m'); w = m ? roundUp(Date.now() + m * 60000, 5) : Date.now(); T.$('#mn-time').value = T.clock(w); };
  T.A.mnNeed = (el) => { need = Math.max(1, Math.min(9, need + +el.getAttribute('data-d'))); T.$('#mn-need').textContent = need; };
  T.A.mnSend = (el) => {
    const pl = T.$('#mn-pl').value.trim();
    if (!pl) { T.toast('צריך לכתוב איפה'); T.$('#mn-pl').focus(); return; }
    const t = (T.$('#mn-time').value || '').split(':');
    if (t.length === 2) {
      const d = new Date(); d.setHours(+t[0], +t[1], 0, 0);
      if (d.getTime() < Date.now() - 3 * 3600000) d.setDate(d.getDate() + 1); // a time that already passed long ago = tomorrow
      w = d.getTime();
    }
    T.prefs.set('mnPlace', pl);
    el.disabled = true;
    T.N.call('minyan', { tf: tf === 'אחר' ? '' : tf, pl, w, need, x: T.$('#mn-x').value.trim() }).then(() => T.D.loadView()).then(() => {
      T.toast('נשלח לכל הישיבה');
      T.R.back();
    }, (e) => { el.disabled = false; T.toast('לא נשלח: ' + (e && e.message ? e.message : e)); });
  };
})();
