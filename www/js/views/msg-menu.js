/* Tapping a message: reply, copy, delete for everyone. */
(function () {
  'use strict';
  const T = window.T;
  T.A.msgMenu = (el) => {
    if (T.justSwiped && T.justSwiped()) return; // that was a swipe to answer (or a hold), not a tap
    T.msgMenuFor(el);
  };
  /** The menu of one message (from a tap, holding it, or the picture viewer): reactions on top, then the actions. */
  T.msgMenuFor = (el) => {
    const m = T.chatItem(el.getAttribute('data-k'));
    if (!m || m.del) return;
    const id = T.R.cur().p.id, items = [];
    if (T.$('#chat-text')) items.push({ label: 'תשובה', ic: 'reply', act: () => T.chatReply({ k: m.k, a: m.a, x: m.x || (m.vo ? '🎤 הודעה קולית' : m.fn ? '📄 ' + m.fn : ''), img: m.img }) });
    if (m.x && !m.once && !(m.fn && m.x === '📄 ' + m.fn)) items.push({ label: 'העתקה', ic: 'copy', act: () => copy(m.x) });
    if (m.img) items.push({ label: 'שמירה בגלריה', ic: 'download', act: () => T.saveImage({ k: m.k, name: 'ping' }) });
    if (m.fn) items.push({ label: 'פתיחת המסמך', ic: 'eye', act: () => T.openFile(m) }, { label: 'שמירה בהורדות', ic: 'download', act: () => T.saveFile(m.k, m.fn) });
    if (m.vo) items.push({ label: 'שמירה בהורדות', ic: 'download', act: () => T.voiceSave(m) });
    if (m.mine && m.rds) items.push({ label: 'מי קרא (' + m.rds.length + ')', ic: 'eye', act: () => T.whoRead(m, id) });
    if (m.mine && m.vo && m.hrd) items.push({ label: 'מי האזין (' + m.hrd.length + ')', ic: 'mic', act: () => T.whoHeard(m) });
    if (!m.once && !m.po) items.push({ label: 'העברה', ic: 'forward', act: () => T.forwardMsg(m) });
    if (T.mayPin(id)) items.push({ label: m.pin ? 'ביטול נעיצה' : 'נעיצה למעלה', ic: 'pinmsg', act: () => T.pinMsg(m, !m.pin) });
    if (m.rx && m.rx.length) items.push({ label: 'מי הגיב', ic: 'smile', act: () => T.A.reactWho(el) });
    if (m.mine && m.x && !m.sk && !m.vo && !m.po && !m.fn && T.$('#chat-text')) items.push({ label: 'עריכה', ic: 'pencil', act: () => T.chatEdit(m) });
    if (!m.mine && id !== m.a) items.push({ label: T.pre('הודעה פרטית ל', T.D.name(m.a)), ic: 'chat', act: () => T.R.go('chat', { id: m.a }) });
    if (m.mine || (T.D.isAdmin() && id === 'main')) {
      items.push({ label: m.mine ? 'מחיקה אצל כולם' : 'מחיקה (מנהל)', ic: 'trash', danger: true, act: () => {
        T.confirm({ title: 'למחוק את ההודעה?', text: 'היא תימחק אצל כל מי שבטווח, ואצל האחרים כשהמחיקה תגיע אליהם.', ok: 'מחיקה', danger: true })
          .then((y) => { if (y) T.N.call('del', { k: m.k }).then(() => T.R.refresh(), () => T.toast('לא הצלחתי למחוק')); });
      } });
    }
    const when = T.dayName(m.t) + ' ' + T.clock(m.t) + (m.mine && id.indexOf('g:') < 0 && id !== 'main' ? (m.read ? ' · נקרא' : m.got ? ' · נמסר' : ' · בדרך') : '');
    const myRx = (m.rx || []).filter((r) => r.u === T.D.view.me)[0];
    const top = T.canReact(id) ? '<div class="react-row">' + T.QUICK.map((e) => '<button class="em' + (myRx && myRx.e === e ? ' on' : '') + '" data-act="reactPick" data-e="' + e + '" aria-label="תגובה ' + e + '">' + e + '</button>').join('') +
      '<button class="em more" data-act="reactMore" aria-label="עוד אימוג\'י">' + T.ic('plus') + '</button></div>' : '';
    T.menu(when, items, top);
    T.A.reactPick = (b) => { const e = b.getAttribute('data-e'); T.closeSheet(); T.react(m.k, myRx && myRx.e === e ? '' : e); };
    T.A.reactMore = () => {
      T.sheet('<h2>תגובה</h2>' + T.emojiGrid('reactAny') + '<button class="btn plain" data-act="sheetNo">סגירה</button>');
      T.A.reactAny = (b) => { T.closeSheet(); T.react(m.k, b.getAttribute('data-e')); };
      T.A.sheetNo = () => T.closeSheet();
    };
  };
  const copy = T.copyText = (text) => {
    try {
      if (navigator.clipboard && navigator.clipboard.writeText) { navigator.clipboard.writeText(text).then(() => T.toast('הועתק')); return; }
    } catch (e) { /* older WebViews */ }
    const ta = document.createElement('textarea');
    ta.value = text; document.body.appendChild(ta); ta.select();
    try { document.execCommand('copy'); T.toast('הועתק'); } catch (e) { T.toast('לא הצלחתי להעתיק'); }
    document.body.removeChild(ta);
  };
})();
