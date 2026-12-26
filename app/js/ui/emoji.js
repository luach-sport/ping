/* Emoji: every emoji there is, in groups (tabs on top, the ones I used last first). A phone only shows what it can draw
   (Android 6 has fewer than Android 14), so nobody gets empty squares. Used in the chat, in reactions and in status replies. */
(function () {
  'use strict';
  const T = window.T;
  T.QUICK = ['👍', '❤️', '😂', '😮', '😢', '🙏'];
  const RECENT = 'emRecent';

  /** How new an emoji this phone can draw: 'a' (Android 6) … 'i' (the newest). In the browser: all. */
  const level = () => {
    const s = (T.D && T.D.env && T.D.env.sdk) || 0;
    if (!s) return 'i';
    return s <= 23 ? 'a' : s <= 25 ? 'b' : s <= 27 ? 'c' : s === 28 ? 'd' : s === 29 ? 'e' : s <= 32 ? 'f' : s === 33 ? 'g' : s <= 35 ? 'h' : 'i';
  };
  const groups = {}; // made once per phone: [name, icon, [emoji…]]
  const group = (i) => {
    if (groups[i]) return groups[i];
    const g = T.EMOJI_GROUPS[i], top = level();
    const list = g[2].split(' ').filter((x) => x.slice(-1) <= top).map((x) => x.slice(0, -1));
    groups[i] = [g[0], g[1], list];
    return groups[i];
  };
  const recent = () => T.prefs.get(RECENT, []);
  const used = (e) => {
    const r = recent().filter((x) => x !== e);
    r.unshift(e);
    T.prefs.set(RECENT, r.slice(0, 32));
  };
  // what was picked from any panel goes first next time
  document.addEventListener('click', (ev) => {
    const b = ev.target && ev.target.closest ? ev.target.closest('.emoji-box .em') : null;
    if (b) used(b.getAttribute('data-e'));
  }, true);

  const cells = (act, list) => list.map((e) => '<button class="em" data-act="' + act + '" data-e="' + e + '">' + e + '</button>').join('');
  const body = (act, tab, box) => {
    if (tab === 's') return T.stickerGrid(box ? box.getAttribute('data-sk') : '');
    const list = tab === 'r' ? recent() : group(+tab)[2];
    return list.length ? cells(act, list) : '<p class="small muted em-none">עוד לא בחרת אימוג\'י</p>';
  };

  /** The panel: group tabs and a grid of buttons that call `act` with data-e. stickerAct: also Ping's stickers (in a chat). */
  T.emojiGrid = (act, stickerAct) => {
    const start = recent().length ? 'r' : '0';
    let tabs = (stickerAct ? '<button class="em-tab" data-act="emTab" data-t="s" aria-label="מדבקות">🐧</button>' : '') +
      '<button class="em-tab' + (start === 'r' ? ' on' : '') + '" data-act="emTab" data-t="r" aria-label="אחרונים">🕘</button>';
    for (let i = 0; i < T.EMOJI_GROUPS.length; i++) {
      tabs += '<button class="em-tab' + (start === String(i) ? ' on' : '') + '" data-act="emTab" data-t="' + i + '" aria-label="' + T.esc(T.EMOJI_GROUPS[i][0]) + '">' + T.EMOJI_GROUPS[i][1] + '</button>';
    }
    return '<div class="emoji-box" data-for="' + act + '" data-sk="' + (stickerAct || '') + '"><div class="em-tabs">' + tabs + '</div><div class="emoji-grid">' + body(act, start) + '</div></div>';
  };
  T.A.emTab = (el) => {
    const box = el.closest('.emoji-box');
    if (!box) return;
    T.$$('.em-tab', box).forEach((b) => b.classList.toggle('on', b === el));
    const grid = T.$('.emoji-grid', box);
    const t = el.getAttribute('data-t');
    grid.classList.toggle('stickers', t === 's');
    grid.innerHTML = body(box.getAttribute('data-for'), t, box);
    grid.scrollTop = 0;
  };

  /** Puts text into a textarea where the cursor is. */
  T.insertAt = (ta, text) => {
    const a = ta.selectionStart == null ? ta.value.length : ta.selectionStart, b = ta.selectionEnd == null ? a : ta.selectionEnd;
    ta.value = ta.value.slice(0, a) + text + ta.value.slice(b);
    const p = a + text.length;
    try { ta.setSelectionRange(p, p); } catch (e) { /* old WebView */ }
    ta.dispatchEvent(new Event('input'));
  };
})();
