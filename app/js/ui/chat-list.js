/* Pinning and deleting chats, on this phone only. Hold a chat in the list (or, on a keypad phone, from the chat's
   info page): pin it under the yeshiva's chat, or delete it. A deleted chat comes back when a new message arrives,
   with only the new messages – like WhatsApp. The messages themselves still pass on to others through this phone. */
(function () {
  'use strict';
  const T = window.T;
  const maxPins = () => (T.vip.has('pins') ? 10 : 3);

  const pins = () => T.prefs.get('pins', []);
  const cleared = (id) => T.prefs.get('cleared', {})[id] || 0;

  const muted = () => T.prefs.get('muted', []);

  const L = T.chatList = {
    pinned: (id) => id === 'main' || pins().indexOf(id) >= 0,
    /** No notifications from this chat (a tag still comes through). */
    muted: (id) => muted().indexOf(id) >= 0,
    /** Messages up to this time were deleted from this phone's screens (0 = none). */
    cleared,
    /** Order for the list: the yeshiva's chat, then pinned ones (newest pin first), then the rest by time; deleted ones hidden. */
    order: (rows) => {
      const p = pins();
      const shown = rows.filter((c) => c.main || (c.t || 0) > cleared(c.id));
      const main = shown.filter((c) => c.main);
      const top = p.map((id) => shown.filter((c) => c.id === id)[0]).filter((c) => c && !c.main);
      const rest = shown.filter((c) => !c.main && p.indexOf(c.id) < 0).sort((a, b) => (b.t || b.created || 0) - (a.t || a.created || 0));
      return main.concat(top, rest);
    }
  };

  const setPin = (id, on) => {
    let p = pins().filter((x) => x !== id);
    if (on) {
      if (p.length >= maxPins()) { T.toast('אפשר להצמיד עד ' + maxPins() + ' צ\'אטים' + (maxPins() < 10 ? '. לאושיות רשת: 10' : '')); return false; }
      p = [id].concat(p);
    }
    T.prefs.set('pins', p);
    T.toast(on ? 'הצ\'אט הוצמד למעלה' : 'ההצמדה בוטלה');
    T.R.refresh();
    return true;
  };

  const setMute = (id, on) => {
    const m = muted().filter((x) => x !== id);
    if (on) m.push(id);
    T.prefs.set('muted', m);
    T.N.call('mute', { chats: m }).catch(() => null);
    T.toast(on ? 'ההתראות של הצ\'אט הושתקו. תיוג שלך עדיין יגיע' : 'ההתראות חזרו');
    T.R.refresh();
  };
  T.A.clMute = (el) => { const id = el.getAttribute('data-id'); setMute(id, !L.muted(id)); };

  const remove = (id) => {
    const name = T.D.chatTitle(id), group = id.indexOf('g:') === 0;
    T.confirm({
      title: group ? 'למחוק את הצ\'אט של ' + name + '?' : 'למחוק את הצ\'אט עם ' + name + '?',
      text: 'ההודעות יימחקו רק מהטלפון שלך.' + (group ? ' אתה נשאר בקבוצה.' : '') + ' אם תגיע הודעה חדשה, הצ\'אט יחזור עם ההודעות החדשות בלבד.',
      ok: 'מחיקה', danger: true
    }).then((yes) => {
      if (!yes) return;
      const now = Date.now(), c = T.prefs.get('cleared', {});
      c[id] = now;
      T.prefs.set('cleared', c);
      T.prefs.set('pins', pins().filter((x) => x !== id));
      T.N.call('read', { chat: id, upTo: now }).catch(() => null).then(() => T.D.loadView()).then(() => {
        T.toast('הצ\'אט נמחק');
        if (T.R.cur().v !== 'chats') T.R.go('chats', {}, { root: true }); else T.R.refresh();
      });
    });
  };

  /** The menu of one chat (holding it in the list). */
  L.menu = (id) => {
    const quiet = L.muted(id);
    const mute = { label: quiet ? 'ביטול ההשתקה' : 'השתקת התראות', ic: quiet ? 'bell' : 'mute', act: () => setMute(id, !quiet) };
    if (id === 'main') { T.menu(T.D.chatTitle(id), [mute]); return; } // the yeshiva's chat is always on top
    const on = L.pinned(id);
    T.menu(T.D.chatTitle(id), [
      { label: on ? 'ביטול הצמדה' : 'הצמדה למעלה', ic: 'pin', act: () => setPin(id, !on) },
      mute,
      { label: 'מחיקת הצ\'אט', ic: 'trash', danger: true, act: () => remove(id) }
    ]);
  };

  /** The same two, as buttons on the chat's info page (keypad phones can't hold). */
  L.buttons = (id) => {
    const quiet = L.muted(id);
    const mute = '<button class="menu-item" data-act="clMute" data-id="' + T.esc(id) + '">' + T.ic(quiet ? 'bell' : 'mute') + (quiet ? 'ביטול ההשתקה' : 'השתקת התראות') + '</button>';
    if (id === 'main') return '<div class="info-block" style="padding:0">' + mute + '</div>';
    if (!T.D.chatRow(id)) return '';
    const on = L.pinned(id);
    return '<div class="info-block" style="padding:0">' +
      '<button class="menu-item" data-act="clPin" data-id="' + T.esc(id) + '">' + T.ic('pin') + (on ? 'ביטול הצמדה' : 'הצמדת הצ\'אט למעלה') + '</button>' + mute +
      '<button class="menu-item danger" data-act="clDel" data-id="' + T.esc(id) + '">' + T.ic('trash') + 'מחיקת הצ\'אט</button></div>';
  };
  T.A.clPin = (el) => { const id = el.getAttribute('data-id'); setPin(id, !L.pinned(id)); };
  T.A.clDel = (el) => remove(el.getAttribute('data-id'));

  // ---------- holding a chat in the list ----------
  let hold = null, held = 0;
  const row = (e) => (e.target.closest ? e.target.closest('.wa-list .wa-row[data-act="openChat"]') : null);
  document.addEventListener('touchstart', (e) => {
    const r = row(e);
    clearTimeout(hold);
    if (!r || !T.$('.wa-list') || T.R.cur().v !== 'chats') return;
    const x0 = e.touches[0].clientX, y0 = e.touches[0].clientY;
    const moved = (m) => { if (Math.abs(m.touches[0].clientX - x0) > 10 || Math.abs(m.touches[0].clientY - y0) > 10) { clearTimeout(hold); document.removeEventListener('touchmove', moved); } };
    document.addEventListener('touchmove', moved, { passive: true });
    hold = setTimeout(() => {
      document.removeEventListener('touchmove', moved);
      held = Date.now();
      try { if (navigator.vibrate) navigator.vibrate(15); } catch (err) { /* no vibration */ }
      L.menu(r.getAttribute('data-id'));
    }, 480);
  }, { passive: true });
  document.addEventListener('touchend', () => clearTimeout(hold), { passive: true });
  document.addEventListener('touchcancel', () => clearTimeout(hold), { passive: true });
  // the tap that ends a hold must not open the chat; a long press may also come as "contextmenu"
  document.addEventListener('click', (e) => { if (Date.now() - held < 700 && row(e)) { e.stopPropagation(); e.preventDefault(); } }, true);
  document.addEventListener('contextmenu', (e) => {
    const r = row(e);
    if (!r) return;
    e.preventDefault();
    if (Date.now() - held < 700) return;
    held = Date.now();
    L.menu(r.getAttribute('data-id'));
  });
})();
