/* A new status: text with colours and size on a background, a picture (worked on in ui/pic-edit.js), or a sound. */
(function () {
  'use strict';
  const T = window.T;
  let bg = 0, sty = {}, sound = null;
  const WHERE = 'נעלם אחרי 24 שעות, ואז נשאר עוד שבוע בקבוצה "סטטוס"';

  const send = (method, args) => T.N.call(method, args).then(() => {
    T.closeSheet();
    T.toast('הסטטוס עלה. אחרי 24 שעות הוא יעבור לקבוצה "סטטוס" לשבוע');
    return T.D.loadView().then(() => T.R.refresh());
  }, (e) => T.toast('לא עלה: ' + T.why(e)));

  const show = () => {
    const w = T.$('#stw'), ta = T.$('#st-text');
    if (!w || !ta) return;
    w.style.background = T.stBg(bg);
    const n = ta.value.length;
    T.growShow('st-text', sty, (n > 500 ? 0.95 : n > 260 ? 1.1 : n > 110 ? 1.3 : 1.6) * T.sty.size(sty));
    T.$('.stw-box', w).style.justifyContent = T.sty.place(sty);
  };

  T.A.stText = () => {
    bg = Math.floor(Math.random() * T.ST_COLORS.length); sty = {}; sound = null;
    write('מה רוצים לשתף?');
  };
  const write = (hint) => {
    T.full('st-write', '<div class="row-top"><button class="icon" data-act="stCancel" aria-label="ביטול">' + T.ic('x') + '</button><span class="grow"></span>' +
      '<button class="icon" data-act="stColor" aria-label="רקע אחר">' + T.ic('palette') + '</button></div>' +
      (sound ? '<div class="stw-sound">' + T.voiceHtml({ k: 'new', vo: sound.s, wv: sound.wv, nm: sound.nm || 'הקלטה' }) + '</div>' : '') +
      '<div class="stw-box">' + T.growBox('st-text', hint) + '</div>' + (sound ? '' : T.sty.tools(sty, show)) +
      '<div class="row-bottom"><span class="small" style="opacity:.85">' + WHERE + '</span><button class="go" data-act="stSendText" aria-label="העלאה">' + T.ic('send') + '</button></div>', () => T.player.stop()).id = 'stw';
    const ta = T.$('#st-text');
    ta.addEventListener('input', show);
    T.$('.stw-box').addEventListener('click', (e) => { if (e.target === e.currentTarget) ta.focus(); });
    show();
    if (!sound) setTimeout(() => ta.focus(), 60);
  };
  T.A.stColor = () => { bg = (bg + 1) % T.myBgs(); show(); };
  T.A.stCancel = () => T.closeSheet();
  T.A.stSendText = () => {
    const x = T.$('#st-text').value.trim();
    if (!x && !sound) { T.toast('צריך לכתוב משהו'); return; }
    if (!T.fits(x)) return;
    if (sound) send('soundStatus', { x, i: sound.i, s: sound.s, wv: sound.wv, nm: sound.nm, bg });
    else send('status', { x, i: '', bg, sty: T.sty.clean(sty) || {} });
  };

  /** A sound file, up to a minute. */
  T.A.stSound = () => T.pickSound().then((r) => {
    if (!r) return;
    sound = r; sty = {}; bg = Math.floor(Math.random() * T.ST_COLORS.length);
    T.D.images.new = 'data:audio/mp4;base64,' + r.i; // to listen before it goes up
    write('אפשר להוסיף כמה מילים…');
  });

  T.A.stPhoto = () => T.menu('סטטוס חדש', [
    { label: 'צילום במצלמה', ic: 'camera', act: () => photo(true) },
    { label: 'תמונה מהגלריה', ic: 'image', act: () => photo(false) },
    { label: 'שמע, עד דקה', ic: 'music', act: () => T.A.stSound() }
  ]);
  const photo = (camera) => T.pickRaw(camera).then((p) => { if (p) T.statusWithPicture(p, ''); });

  /** p: {url}. The picture editor, and from it up to the status. */
  T.statusWithPicture = (p, x) => T.editPicture(p.url, { x: x || '', status: true, note: WHERE }).then((r) => {
    if (r) send('status', { x: r.x, i: r.b64, bg: 0 });
  });
})();
