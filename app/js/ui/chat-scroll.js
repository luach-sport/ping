/* Where a chat stands: stays at the last message (also while pictures load or the keyboard opens), opens at the
   "new messages" line after a while away, and shows the round ⌄ button with how many new ones are below. */
(function () {
  'use strict';
  const T = window.T;
  const NEAR = 60;
  let box = null, btn = null, seen = {}, mode = 'end', byHand = false;
  const heights = {}; // of pictures already shown, so drawing the chat again doesn't make it jump

  const gap = () => box.scrollHeight - box.scrollTop - box.clientHeight;
  const line = () => T.$('.new-line', box);

  /** Puts the chat where it should be: the end, or the "new messages" line. Anywhere else is the user's choice. */
  const settle = () => {
    if (!box || !document.body.contains(box)) return;
    if (mode === 'line') { const l = line(); if (l) box.scrollTop = l.offsetTop - box.offsetTop - 8; else mode = 'end'; }
    if (mode === 'end') box.scrollTop = box.scrollHeight;
    button();
  };

  /** New messages that are still below the screen. What was on the screen once is no longer new. */
  const button = () => {
    const end = gap() < NEAR, bottom = box.scrollTop + box.clientHeight;
    let n = 0;
    T.$$('.msg.in', box).forEach((m) => {
      const k = m.getAttribute('data-k');
      if (seen[k]) return;
      if (end || m.offsetTop - box.offsetTop + Math.min(m.offsetHeight, 40) <= bottom) seen[k] = true; else n++;
    });
    btn.hidden = end;
    T.$('.n', btn).textContent = n > 99 ? '99+' : n || '';
    T.$('.n', btn).hidden = !n;
  };

  const C = T.chatScroll = {
    html: '<button class="down" data-act="chatDown" aria-label="להודעה האחרונה" hidden>' + T.ic('down') + '<span class="n" hidden></span></button>',

    /** A chat was opened. atLine: there are messages since the last visit. */
    open: (root, atLine) => {
      box = T.$('#msgs', root);
      btn = T.$('.down', root);
      seen = {};
      mode = atLine ? 'line' : 'end';
      byHand = false;
      const hand = () => { byHand = true; };
      ['touchmove', 'wheel', 'mousedown'].forEach((e) => box.addEventListener(e, hand, { passive: true }));
      root.firstElementChild.addEventListener('keydown', (e) => { if (e.key === 'ArrowUp' || e.key === 'ArrowDown') byHand = true; });
      box.addEventListener('scroll', () => {
        if (byHand) mode = gap() < NEAR ? 'end' : 'free';
        button();
      }, { passive: true });
      // a picture finished loading: the chat grew
      box.addEventListener('load', (e) => {
        const p = e.target.closest ? e.target.closest('.photo') : null;
        if (p) { p.style.minHeight = ''; heights[p.getAttribute('data-img')] = p.offsetHeight; }
        settle();
      }, true);
    },

    /** Draws the messages. toEnd: go to the last one (I just wrote). */
    draw: (html, toEnd) => {
      const was = box.scrollTop;
      if (toEnd) { mode = 'end'; byHand = false; }
      else if (mode === 'line' && box.firstChild && gap() < NEAR) mode = 'end'; // all of it is on the screen: follow new ones
      box.innerHTML = html;
      T.$$('.photo', box).forEach((p) => { const h = heights[p.getAttribute('data-img')]; if (h) p.style.minHeight = h + 'px'; });
      if (mode === 'free') { box.scrollTop = was; button(); } else settle();
    },

    /** Opens the chat at one message (from the search), marked for a moment. */
    goTo: (k) => {
      const m = box && T.$('.msg[data-k="' + k + '"]', box);
      if (!m) return false;
      mode = 'free';
      box.scrollTop = Math.max(0, m.offsetTop - box.offsetTop - box.clientHeight / 3);
      m.classList.add('hl');
      button();
      return true;
    },

    /** These messages were here before: they don't count on the button. */
    old: (keys) => keys.forEach((k) => { seen[k] = true; }),
    settle
  };

  T.A.chatDown = () => {
    mode = 'end';
    byHand = false;
    C.settle();
    if (document.documentElement.classList.contains('kbd')) { const ta = T.$('#chat-text'); if (ta) ta.focus(); }
  };
  // the keyboard opened or closed, or the phone was turned
  window.addEventListener('resize', () => { if (box) settle(); });
})();
