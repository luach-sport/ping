/* Voice messages: a tap on the mic records (up to a minute), then send or cancel. Works on keypad phones too (no holding).
   Playing: ui/player.js. */
(function () {
  'use strict';
  const T = window.T;
  let timer = null, started = 0;

  const bar = (on) => {
    const b = T.$('.chat-wrap > .bar');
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
    }, (e) => T.toast('לא נשלח: ' + T.why(e)));
  };

  T.A.voiceStart = () => {
    if (T.$('#rec-bar')) return;
    T.N.call('voiceStart').then(() => { started = Date.now(); bar(true); timer = setInterval(tick, 250); },
      () => T.toast('צריך לאשר מיקרופון כדי להקליט'));
  };
  T.A.voiceSend = () => stop(true);
  T.A.voiceCancel = () => { stop(false); T.toast('ההקלטה נמחקה'); };

  /** A voice message or a sound file: play, a wave that can be tapped, jumping 5 seconds, and whether it was listened to. */
  T.voiceHtml = (m) => {
    const k = T.esc(m.k), heard = m.mine && m.hrd && m.hrd.length;
    return '<span class="voice" data-k="' + k + '" data-s="' + m.vo + '">' + (m.nm ? '<span class="vname" dir="auto">' + T.ic('music') + T.esc(m.nm) + '</span>' : '') +
      '<span class="vrow"><button class="vplay" data-act="voicePlay" data-k="' + k + '" aria-label="ניגון">' + T.ic('play') + '</button>' +
      '<span class="vwave" data-act="voiceSeek" data-k="' + k + '">' + T.waveHtml(m.wv) + '</span>' + (m.nm ? '' : '<span class="vmic' + (heard ? ' heard' : '') + '" title="' + (heard ? 'האזינו' : '') + '">' + T.ic('mic') + '</span>') + '</span>' +
      '<span class="vrow2"><span class="vlen">' + T.playTime(m.vo) + '</span>' + (heard ? '<span class="vheard">האזינו' + (m.hrd.length > 1 ? ' ' + m.hrd.length : '') + '</span>' : '') +
      '<span class="vjump"><button data-act="voiceBy" data-n="-5" aria-label="5 שניות אחורה">' + T.ic('fwd10') + '</button><button data-act="voiceBy" data-n="5" aria-label="5 שניות קדימה">' + T.ic('back10') + '</button></span></span></span>';
  };

  const play = (k, part) => T.D.image(k).then((url) => {
    if (!url) { T.toast('ההקלטה עוד לא הגיעה'); return null; }
    const m = T.chatItem(k) || {};
    return T.player.play(k, url.split('base64,')[1], { s: m.vo, first: () => { if (part) T.player.to(part); if (!m.mine) T.N.call('heard', { k }).catch(() => null); } })
      .catch(() => T.toast('לא הצלחתי לנגן'));
  });
  T.A.voicePlay = (el) => {
    if (T.justSwiped && T.justSwiped()) return;
    if (el.closest('.viewer-st')) { T.A.stPause(); return; } // a sound status: the whole status stops and goes on
    const k = el.getAttribute('data-k');
    if (T.player.is(k)) { if (T.player.playing()) T.player.pause(); else T.player.resume(); return; }
    play(k);
  };
  T.A.voiceSeek = (el, e) => {
    if (T.justSwiped && T.justSwiped()) return;
    const k = el.getAttribute('data-k'), part = T.wavePart(el, e);
    if (T.player.is(k)) T.player.to(part); else play(k, part);
  };
  T.A.voiceBy = (el) => T.player.by(+el.getAttribute('data-n'));

  /** Out to the phone's Downloads/Ping. */
  T.saveFile = (k, name) => T.N.call('saveFile', { k, name }).then((r) => T.toast(r && r.ok ? 'נשמר בהורדות (תיקיית Ping)' : 'לא הצלחתי לשמור'), () => T.toast('לא הצלחתי לשמור'));
  T.voiceSave = (m) => T.saveFile(m.k, (m.nm || 'הקלטה ' + T.dayName(m.t).replace(/\//g, '-') + ' ' + T.clock(m.t).replace(':', '-')) + '.m4a');
})();
