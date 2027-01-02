/* What this phone remembers for the screens only (theme, what was already read). The messages live in Android. */
(function () {
  'use strict';
  const T = window.T;
  /** On a shared phone every account has its own ("ping.u.<id>."); the first account goes on with what was there before. */
  const st = () => (T.D && T.D.state) || {};
  const own = () => (st().shared && st().me ? 'ping.u.' + st().me + '.' : 'ping.');
  const first = () => { const l = st().accounts || []; return !!l[0] && l[0].id === st().me; };
  const get = (k, d) => {
    try {
      let v = localStorage.getItem(own() + k);
      if (v == null && own() !== 'ping.' && first()) v = localStorage.getItem('ping.' + k);
      return v == null ? d : JSON.parse(v);
    } catch (e) { return d; }
  };
  const set = (k, v) => { try { localStorage.setItem(own() + k, JSON.stringify(v)); } catch (e) { /* full or blocked */ } };
  T.prefs = {
    get, set, own,
    /** An account that left this phone, or (keep) the last one when the phone stops being shared: back to the usual place. */
    drop: (id, keep) => {
      try {
        const pre = 'ping.u.' + id + '.', l = [];
        for (let i = 0; i < localStorage.length; i++) { const k = localStorage.key(i); if (k && k.indexOf(pre) === 0) l.push(k); }
        l.forEach((k) => { if (keep) localStorage.setItem('ping.' + k.slice(pre.length), localStorage.getItem(k)); localStorage.removeItem(k); });
      } catch (e) { /* blocked */ }
    },
    theme: () => { try { return localStorage.getItem('ping.theme') || 'system'; } catch (e) { return 'system'; } },
    setTheme: (t) => {
      try { localStorage.setItem('ping.theme', t); } catch (e) { /* ignore */ }
      if (t === 'system') t = window.matchMedia && matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
      document.documentElement.setAttribute('data-theme', t);
    },
    big: () => { try { return localStorage.getItem('ping.big') === '1'; } catch (e) { return false; } },
    setBig: (on) => {
      try { localStorage.setItem('ping.big', on ? '1' : '0'); } catch (e) { /* ignore */ }
      document.documentElement.classList.toggle('big', !!on);
    },
    /** The time of the last message I saw in each conversation ("feed" for the feed). */
    readAt: (k) => get('read.' + k, 0),
    markRead: (k, t) => { if (t > get('read.' + k, 0)) set('read.' + k, t); }
  };
})();
