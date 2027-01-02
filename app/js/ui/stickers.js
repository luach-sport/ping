/* Ping's stickers: drawn in the app (www/stickers), so a sticker message carries only its name over Bluetooth. */
(function () {
  'use strict';
  const T = window.T;
  const all = () => (T.STICKERS || []).concat(T.VIP_STICKERS || []);
  const known = (id) => all().some((s) => s[0] === id);
  T.stickerHtml = (id) => known(id) ? '<img class="sticker" src="stickers/' + id + '.svg" alt="מדבקה">' : '<span class="txt muted">🐧 מדבקה (צריך לעדכן את פינג כדי לראות אותה)</span>';
  /** The special ones are offered only to whoever has the blue check; everyone sees them. */
  T.stickerGrid = (act) => (T.vip.has('stickers') ? all().reverse() : T.STICKERS || []).map((s) => '<button class="stk-btn" data-act="' + act + '" data-id="' + s[0] + '" aria-label="' + T.esc(s[1]) + '"><img src="stickers/' + s[0] + '.svg" alt=""></button>').join('');
  T.A.chatSticker = (el) => {
    const id = T.R.cur().p.id;
    const ep = T.$('#emoji-panel'); if (ep) ep.hidden = true;
    T.N.call('sticker', { chat: id, id: el.getAttribute('data-id') }).then(() => { T.draft.set(id, (T.$('#chat-text') || {}).value || ''); T.R.refresh(); }, () => T.toast('לא נשלח'));
  };
})();
