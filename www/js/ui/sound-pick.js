/* A sound file from the phone (a song, a recording), up to a minute: chosen, and if it is longer – from where. The phone
   makes it small (AudioFile.java). T.pickSound() → {i, s, wv, nm} or null. */
(function () {
  'use strict';
  const T = window.T;
  T.pickSound = () => T.N.call('pickAudio').then((f) => {
    if (!f || !f.nm && !f.ms) return null;
    const secs = Math.floor((f.ms || 0) / 1000);
    if (secs <= 61) return cut(f, 0);
    return new Promise((resolve) => {
      let went = false;
      const last = Math.max(0, secs - 60);
      T.sheet('<h2>' + T.ic('music') + ' ' + T.esc(f.nm) + '</h2><p class="small muted">הקובץ באורך ' + T.playTime(secs) + '. בבלוטות\' עוברת עד דקה אחת. מאיפה להתחיל?</p>' +
        '<div class="sp-from"><button class="btn soft small" data-act="spBy" data-n="-10" aria-label="10 שניות אחורה">−10</button><b id="sp-t" dir="ltr"></b><button class="btn soft small" data-act="spBy" data-n="10" aria-label="10 שניות קדימה">+10</button></div>' +
        '<input type="range" id="sp-r" min="0" max="' + last + '" value="0" step="1" aria-label="נקודת ההתחלה">' +
        '<div class="row-btns"><button class="btn" data-act="spOk">המשך</button><button class="btn plain" data-act="sheetNo">ביטול</button></div>', () => { if (!went) resolve(null); });
      const r = T.$('#sp-r'), show = () => { T.$('#sp-t').textContent = T.playTime(+r.value) + ' – ' + T.playTime(Math.min(secs, +r.value + 60)); };
      r.addEventListener('input', show);
      show();
      T.A.spBy = (el) => { r.value = +r.value + +el.getAttribute('data-n'); show(); };
      T.A.sheetNo = () => T.closeSheet();
      T.A.spOk = () => { went = true; const from = +r.value * 1000; T.closeSheet(); cut(f, from).then(resolve); };
    });
  }, (e) => { T.toast(T.why(e)); return null; });

  const cut = (f, from) => {
    T.sheet('<h2>' + T.ic('music') + ' מכין את השמע…</h2><p class="small muted">מקטין אותו כדי שיעבור בבלוטות\'. זה לוקח כמה שניות.</p>');
    return T.N.call('cutAudio', { from }).then((r) => { T.closeSheet(); return { i: r.i, s: r.s, wv: r.wv || '', nm: f.nm }; }, (e) => { T.closeSheet(); T.toast('לא הצליח: ' + T.why(e)); return null; });
  };
})();
