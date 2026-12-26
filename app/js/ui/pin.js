/* A pinned message on top of a chat: the admins pin in a group or in the yeshiva's chat, both people in a private chat.
   A tap on the bar goes to the message. */
(function () {
  'use strict';
  const T = window.T;

  T.mayPin = (chat) => {
    const v = T.D.view;
    if (!v || v.banned) return false;
    if (chat === 'main') return T.D.isAdmin();
    if (chat.indexOf('g:') === 0) { const g = T.D.group(chat); return !!g && (g.ad || []).indexOf(v.me) >= 0; }
    return true;
  };

  T.pinBar = (chat, items) => {
    const box = T.$('#pin-bar');
    if (!box) return;
    const m = items.filter((x) => x.pin && !x.del)[0];
    box.innerHTML = m ? '<button class="pin-bar" data-act="toPinned" data-k="' + T.esc(m.k) + '">' + T.ic('pinmsg') + '<span class="pt" dir="auto">' +
      T.esc(m.x || (m.sk ? '🐧 מדבקה' : m.vo ? '🎤 הודעה קולית' : m.img ? '📷 תמונה' : '')) + '</span></button>' : '';
  };
  T.A.toPinned = (el) => { if (!T.chatScroll.goTo(el.getAttribute('data-k'))) T.toast('ההודעה הנעוצה ישנה מדי להצגה'); };

  T.pinMsg = (m, on) => {
    const chat = T.R.cur().p.id;
    T.N.call('pin', { chat, k: on ? m.k : '' }).then(() => { T.toast(on ? 'ההודעה נעוצה למעלה' : 'הנעיצה בוטלה'); T.R.refresh(); }, () => T.toast('לא הצלחתי'));
  };
})();
