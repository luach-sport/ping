/* Stands where Capacitor stands in the regular app: PingCap (used by link/bridge.js) over Bridge.java. */
(function () {
  'use strict';
  const N = window.PingNative;
  window.PingCap = null;
  if (!N) return; // in a browser: link/sim.js plays the phone
  const waiting = {}, listeners = {};
  let id = 0;
  const call = (method, args) => new Promise((resolve, reject) => {
    waiting[++id] = { resolve, reject };
    N.call(id, method, JSON.stringify(args || {}));
  });
  const fire = (event, data) => (listeners[event] || []).forEach((cb) => { try { cb(data); } catch (e) { console.warn(e); } });
  const addListener = (event, cb) => { (listeners[event] = listeners[event] || []).push(cb); };

  /** Called by Bridge.java. */
  window.PingLite = {
    answer: (n, ok, v) => { const w = waiting[n]; if (!w) return; delete waiting[n]; if (ok) w.resolve(v); else w.reject(new Error(v)); },
    event: fire,
    back: () => fire('backButton', {}),
    shown: (on) => { if (on) fire('resume', {}); },
    /** The keypad's menu key: the ⋮ of this screen, if it has one. */
    menu: () => { const b = document.querySelector('#top [data-act$="Menu"]'); if (b) b.click(); }
  };
  const ping = { addListener };
  JSON.parse(N.methods()).forEach((m) => { ping[m] = (args) => call(m, args); });
  window.PingCap = {
    Capacitor: { isNativePlatform: () => true },
    registerPlugin: () => ping,
    App: { addListener, minimizeApp: () => call('toBack') }
  };
})();
