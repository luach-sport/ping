/* Playing sound: one at a time, with a wave that shows where it is; a tap on the wave jumps there.
   Used by voice messages, sound files and sound statuses. */
(function () {
  'use strict';
  const T = window.T;
  let now = null; // {k, a}

  const time = (s) => Math.floor(s / 60) + ':' + ('0' + Math.floor(s % 60)).slice(-2);
  T.playTime = time;

  /** The wave: 40 bars from the digits (an older message has none: a quiet line of bars). */
  T.waveHtml = (wv) => {
    const w = wv || '4334543345433454334543345433454334543345';
    let h = '';
    for (let i = 0; i < w.length; i++) h += '<i style="height:' + (14 + +w.charAt(i) * 9.5) + '%"></i>';
    return h;
  };

  const boxes = (k) => T.$$('.voice[data-k="' + k + '"]');
  const draw = () => {
    if (!now) return;
    const a = now.a, total = a.duration && isFinite(a.duration) ? a.duration : now.s || 1, part = Math.min(1, a.currentTime / total);
    boxes(now.k).forEach((b) => {
      const bars = T.$$('.vwave i', b), on = Math.round(part * bars.length);
      bars.forEach((x, i) => x.classList.toggle('on', i < on));
      const l = T.$('.vlen', b); if (l) l.textContent = time(a.currentTime) + ' / ' + time(total);
      const p = T.$('.vplay', b); if (p) { p.innerHTML = T.ic(a.paused ? 'play' : 'pause'); p.setAttribute('aria-label', a.paused ? 'ניגון' : 'עצירה'); }
      b.classList.add('loaded');
    });
  };
  T.playerDraw = draw;

  const stop = () => {
    if (!now) return;
    const k = now.k, s = now.s;
    now.a.onended = now.a.ontimeupdate = now.a.onpause = null;
    now.a.pause();
    now = null;
    boxes(k).forEach((b) => {
      T.$$('.vwave i', b).forEach((x) => x.classList.remove('on'));
      const p = T.$('.vplay', b); if (p) p.innerHTML = T.ic('play');
      const l = T.$('.vlen', b); if (l) l.textContent = time(s || 0);
      b.classList.remove('loaded');
    });
  };

  T.player = {
    is: (k) => !!now && now.k === k,
    playing: () => !!now && !now.a.paused,
    stop,
    pause: () => { if (now) { now.a.pause(); draw(); } },
    resume: () => { if (now) now.a.play().then(draw, () => null); },
    /** b64 = the sound; o: {s: seconds, end: fn, first: fn (it began to play)}. */
    play: (k, b64, o) => {
      stop();
      const a = new Audio('data:audio/mp4;base64,' + b64), me = now = { k, a, s: o && o.s };
      a.ontimeupdate = draw;
      a.onended = () => { if (now === me) stop(); if (o && o.end) o.end(); };
      return a.play().then(() => { draw(); if (o && o.first) o.first(); }, (e) => { if (now === me) stop(); throw e; });
    },
    /** To a part (0–1) of it, or some seconds from where it is. */
    to: (part) => { if (now && now.a.duration) { now.a.currentTime = Math.max(0, Math.min(0.999, part)) * now.a.duration; draw(); } },
    by: (sec) => { if (now && now.a.duration) { now.a.currentTime = Math.max(0, Math.min(now.a.duration - 0.05, now.a.currentTime + sec)); draw(); } }
  };

  /** A tap on the wave: which part of it (it goes from the right). */
  T.wavePart = (el, e) => {
    const r = el.getBoundingClientRect(), x = e && e.clientX ? e.clientX : r.right;
    return Math.max(0, Math.min(1, (r.right - x) / Math.max(1, r.width)));
  };
  // leaving the screen stops the sound
  document.addEventListener('visibilitychange', () => { if (document.hidden && now && !T.isNative()) T.player.pause(); });
})();
