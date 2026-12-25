/* Voice messages: a tap on the mic records (up to a minute), then send or cancel. Works on keypad phones too (no holding).
   Playing: a play button, a bar and the length. */
(function () {
  'use strict';
  const T = window.T;
  let timer = null, started = 0, playing = null;

  const bar = (on) => {
    const b = T.$('.chat-wrap .bar');
    if (!b) return;
    const rec = T.$('#rec-bar');
    if (on) {
      b.style.display = 'none';
      b.insertAdjacentHTML('afterend', '<div class="bar rec" id="rec-bar"><button class="ib" data-act="voiceCancel" aria-label="ביטול">' + T.ic('trash') + '</button>' +
        '<span class="rec-dot"></span><span id="rec-time">0:00</span><span class="rec-hint">מקליט… עד דקה</span>' +
        '<button class="go" data-act="voiceSend" aria-label="שליחת ההקלטה">' + T.ic('send') + '</button></div>');
      const s = T.$('#rec-bar .go'); if (s) s.focus();
    } else { b.style.display = ''; if (rec) rec.remove(); }
  };
  const tick = () => {
    if (!T.$('#rec-bar')) { clearInterval(timer); timer = null; T.N.call('voiceCancel').catch(() => null); return; } // left the chat: thrown away
    const s = Math.floor((Date.now() - started) / 1000), el = T.$('#rec-time');
    if (el) el.textContent = Math.floor(s / 60) + ':' + ('0' + (s % 60)).slice(-2);
    if (s >= 60) T.A.voiceSend(); // a minute: it goes by itself
  };
  const stop = (send) => {
    clearInterval(timer);
    const chat = T.R.cur().p.id;
    bar(false);
    return T.N.call('voiceStop', { chat, send }).then((r) => {
      if (send && !(r && r.sent)) T.toast('ההקלטה קצרה מדי');
      if (r && r.sent) { T.D.loadView(); T.R.refresh(); }
    }, () => T.toast('לא הצלחתי לשלוח את ההקלטה'));
  };

  T.A.voiceStart = () => {
    if (T.$('#rec-bar')) return;
    T.N.call('voiceStart').then(() => { started = Date.now(); bar(true); timer = setInterval(tick, 250); },
      () => T.toast('צריך לאשר מיקרופון כדי להקליט'));
  };
  T.A.voiceSend = () => stop(true);
  T.A.voiceCancel = () => { stop(false); T.toast('ההקלטה נמחקה'); };

  const time = (s) => Math.floor(s / 60) + ':' + ('0' + Math.round(s % 60)).slice(-2);
  T.voiceHtml = (m) => '<span class="voice" data-k="' + T.esc(m.k) + '"><button class="vplay" data-act="voicePlay" data-k="' + T.esc(m.k) + '" aria-label="ניגון">' + T.ic('play') + '</button>' +
    '<span class="vbar"><i></i></span><span class="vlen">' + time(m.vo) + '</span></span>';

  T.A.voicePlay = (el) => {
    if (T.justSwiped && T.justSwiped()) return;
    const k = el.getAttribute('data-k'), box = el.closest('.voice');
    if (playing && playing.k === k) { // pause / go on
      if (playing.a.paused) { playing.a.play(); el.innerHTML = T.ic('pause'); } else { playing.a.pause(); el.innerHTML = T.ic('play'); }
      return;
    }
    if (playing) { playing.a.pause(); const b = T.$('.voice[data-k="' + playing.k + '"] .vplay'); if (b) b.innerHTML = T.ic('play'); }
    T.D.image(k).then((url) => {
      if (!url) { T.toast('ההקלטה עוד לא הגיעה'); return; }
      const a = new Audio('data:audio/mp4;base64,' + url.split('base64,')[1]);
      playing = { k, a };
      a.ontimeupdate = () => { const i = T.$('.voice[data-k="' + k + '"] .vbar i'); if (i && a.duration) i.style.width = (a.currentTime / a.duration * 100) + '%'; };
      a.onended = () => { const b = T.$('.voice[data-k="' + k + '"] .vplay'); if (b) b.innerHTML = T.ic('play'); playing = null; };
      a.play().then(() => { el.innerHTML = T.ic('pause'); }, () => T.toast('לא הצלחתי לנגן'));
    });
    if (box) box.classList.add('loaded');
  };
})();
