/* Sound: the old WebView can't play what it holds in memory, so Android's own player does it (Sound.java).
   This looks like the browser's Audio, as ui/player.js uses it. */
(function () {
  'use strict';
  const T = window.T;
  if (!T.isNative()) return;
  let last = 0;
  const live = {};
  function LiteAudio(src) {
    this.id = ++last;
    this.b64 = String(src).split('base64,')[1] || '';
    this.duration = NaN;
    this.paused = true;
    this.pos = 0; // seconds, up to the moment it last stopped or jumped
    this.since = 0;
    this.ready = null;
  }
  LiteAudio.prototype = {
    now() { return Math.min(this.duration || 0, this.pos + (this.paused ? 0 : (Date.now() - this.since) / 1000)); },
    load() {
      if (!this.ready) this.ready = T.N.call('soundLoad', { id: this.id, b64: this.b64 }).then((r) => { this.duration = r.ms / 1000; this.b64 = ''; });
      return this.ready;
    },
    play() {
      this.paused = false;
      return this.load().then(() => {
        if (this.paused) return null; // stopped meanwhile
        return T.N.call('soundPlay', { id: this.id }).then(() => {
          live[this.id] = this;
          this.since = Date.now();
          clearInterval(this.timer);
          this.timer = setInterval(() => { if (this.ontimeupdate) this.ontimeupdate(); }, 250);
        });
      }, (e) => { this.paused = true; throw e; });
    },
    pause() {
      if (this.paused) return;
      this.pos = this.now();
      this.paused = true;
      clearInterval(this.timer);
      T.N.call('soundPause', { id: this.id }).catch(() => null);
    },
    done() {
      clearInterval(this.timer);
      this.paused = true;
      this.pos = 0;
      if (this.onended) this.onended();
    }
  };
  Object.defineProperty(LiteAudio.prototype, 'currentTime', {
    get() { return this.now(); },
    set(s) { this.pos = s; this.since = Date.now(); T.N.call('soundSeek', { id: this.id, ms: Math.round(s * 1000) }).catch(() => null); }
  });
  T.N.on('soundEnd', (r) => { const a = live[r.id]; delete live[r.id]; if (a) a.done(); });
  window.Audio = LiteAudio;
})();
