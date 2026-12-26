/* Drafts: what I started writing in a chat stays there when I leave it (only on this phone), and the chats list shows "טיוטה:". */
(function () {
  'use strict';
  const T = window.T;
  let timer = null, pending = null;
  const all = () => T.prefs.get('drafts', {});
  const save = () => {
    if (!pending) return;
    const d = all();
    if (pending.x.trim()) d[pending.id] = pending.x.slice(0, 2000); else delete d[pending.id];
    T.prefs.set('drafts', d);
    pending = null;
  };
  T.draft = {
    get: (id) => (pending && pending.id === id ? pending.x : all()[id]) || '',
    set: (id, x) => { pending = { id, x }; clearTimeout(timer); timer = setTimeout(save, 400); if (!x) save(); },
    now: save
  };
  // leaving the app or the screen: save at once
  document.addEventListener('visibilitychange', save);
  window.addEventListener('pagehide', save);
})();
