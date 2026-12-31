/* One chat (the yeshiva, a group or a person): bubbles, replies, pictures and the writing bar. */
(function () {
  'use strict';
  const T = window.T;
  let items = [], sig = '', pic = null, quote = null, editing = null, tagged = [];
  let fresh = 0, lineAt = ''; // messages since the last visit, and the first of them (the "new messages" line is above it)

  T.chatSub = (id) => {
    if (id === 'main') return T.plural(T.D.people().filter((x) => !x.frz).length, 'משתתף אחד', 'משתתפים') + ' · כל הישיבה';
    if (id.indexOf('g:') === 0) {
      const g = T.D.group(id);
      return g ? g.m.filter((m) => !T.D.person(m).frz).map((m) => (m === T.D.view.me ? 'אני' : T.D.person(m).n || '…')).join(', ') : '';
    }
    const p = T.D.person(id);
    if (p.frz) return 'החשבון הזה הוחלף';
    return p.t ? 'פעילות אחרונה ' + T.ago(p.t) : (p.c || '');
  };

  const onlyAdmins = (id) => { const g = id.indexOf('g:') === 0 ? T.D.group(id) : null; return !!g && g.w === 'ad' && (g.ad || []).indexOf(T.D.view.me) < 0; };
  const canWrite = (id) => {
    const v = T.D.view;
    if (!v || v.banned || T.D.me().frz) return false;
    if (id.indexOf('g:') === 0) return !!T.D.group(id) && !onlyAdmins(id);
    return id === 'main' || !T.D.person(id).frz;
  };
  T.canWriteIn = canWrite;
  /** Reacting and voting: also in a group where only the admins write. */
  T.canReact = (id) => { const v = T.D.view; return !!v && !v.banned && !T.D.me().frz && (id === 'main' || (id.indexOf('g:') === 0 ? !!T.D.group(id) : !T.D.person(id).frz)); };

  const quoteHtml = (q) => q.st
    ? '<span class="quote st" data-act="toStatus" data-q="' + T.esc(q.k || '') + '" data-a="' + T.esc(q.a) + '"><b>' + T.esc(q.a === T.D.view.me ? 'הסטטוס שלך' : 'הסטטוס של ' + T.D.name(q.a)) + '</b><span dir="auto">' + T.esc((q.img ? '📷 ' : '') + (q.x || (q.img ? 'תמונה' : ''))) + '</span>' +
      (q.img ? '' : '<i style="background:' + T.stBg(q.bg) + '"></i>') + '</span>'
    : '<span class="quote" data-act="toQuote" data-q="' + T.esc(q.k || '') + '"><b>' + T.esc(T.D.name(q.a)) + '</b><span dir="auto">' + T.esc((q.img ? '📷 ' : '') + (q.x || (q.img ? 'תמונה' : ''))) + '</span></span>';

  /** A tap on the quote goes to the message it quotes (a tap on my text opens the usual menu). */
  T.A.toQuote = (el) => {
    if (T.justSwiped()) return;
    const k = el.getAttribute('data-q');
    if (!k || !T.chatScroll.goTo(k)) T.toast('ההודעה המקורית כבר לא שמורה בטלפון');
  };

  /** The quoted status opens; from there, back to the chat. */
  T.A.toStatus = (el) => { if (!T.justSwiped()) T.openStatus(el.getAttribute('data-a'), el.getAttribute('data-q')); };

  /** A long message shows its start, with "קרא עוד" (opened ones stay open). */
  const LONG = 600, open = {};
  const isLong = (m) => !open[m.k] && m.x && (m.x.length > LONG || m.x.split('\n').length > 14);
  T.A.readMore = (el) => {
    const k = el.getAttribute('data-k');
    open[k] = true;
    const b = el.closest('.msg'), m = T.chatItem(k);
    const t = b && T.$('.txt', b);
    if (t && m) { t.classList.remove('long'); t.innerHTML = textHtml(m); }
    el.remove();
  };

  /** The emoji under a message: each one with how many, mine marked. A tap adds the same one (or takes mine back);
      holding one shows who reacted (also "מי הגיב" in the message's menu, for keypad phones). */
  const reactHtml = (m) => {
    if (!m.rx || !m.rx.length) return '';
    const by = {}, me = T.D.view.me;
    m.rx.forEach((r) => { (by[r.e] = by[r.e] || []).push(r.u); });
    return '<span class="reacts">' + Object.keys(by).map((e) => '<button class="rx-chip' + (by[e].indexOf(me) >= 0 ? ' mine' : '') + '" data-act="rxTap" data-k="' + T.esc(m.k) + '" data-e="' + e + '" aria-label="' +
      T.esc((by[e].indexOf(me) >= 0 ? 'ביטול ' : 'גם אני ') + e) + '">' + e + (by[e].length > 1 ? '<small>' + by[e].length + '</small>' : '') + '</button>').join('') + '</span>';
  };
  T.A.rxTap = (el) => {
    if (T.justSwiped()) return;
    const k = el.getAttribute('data-k'), e = el.getAttribute('data-e'), m = T.chatItem(k);
    if (!m || !T.canReact(T.R.cur().p.id)) { T.A.reactWho(el); return; } // can't react here: only see who
    const mine = (m.rx || []).filter((r) => r.u === T.D.view.me)[0];
    T.react(k, mine && mine.e === e ? '' : e);
  };

  /** The text of a message, with "@name" of tagged people highlighted (me more strongly). */
  /** The start of a long text: about 400 letters or 9 lines, ending at a word. */
  const cut = (x) => {
    let t = x.split('\n').slice(0, 9).join('\n');
    if (t.length > 400) t = t.slice(0, 400);
    const sp = t.lastIndexOf(' ');
    return sp > 300 ? t.slice(0, sp) : t;
  };
  const textHtml = (m) => {
    let h = T.esc(m.x);
    (m.mn || []).forEach((uid) => {
      const n = T.D.person(uid).n;
      if (!n) return;
      const at = T.esc('@' + n);
      h = h.split(at).join('<span class="at' + (T.D.view && uid === T.D.view.me ? ' me' : '') + '">' + at + '</span>');
    });
    return h;
  };

  const bubbles = (id) => {
    const isGroup = id === 'main' || id.indexOf('g:') === 0;
    let html = '', day = '', prev = null;
    if (id.indexOf('g:') === 0) { const g = T.D.group(id); if (g) html += '<div class="sys-chip">' + (g.by === T.D.view.me ? 'יצרת את הקבוצה' : T.esc(T.D.name(g.by)) + ' יצר את הקבוצה') + '. ההודעות מוצפנות ורק חברי הקבוצה קוראים אותן.</div>'; }
    else if (id !== 'main') html += '<div class="sys-chip">🔒 ההודעות מוצפנות. הן עוברות דרך טלפונים אחרים, אבל רק ' + T.esc(T.D.name(id)) + ' יכול לקרוא אותן.</div>';
    else html += '<div class="sys-chip">הקבוצה של כל הישיבה. כל מה שנכתב כאן מגיע לכולם.</div>';
    items.forEach((m) => {
      const d = T.dayName(m.t);
      if (d !== day) { html += '<div class="day-chip">' + T.esc(d) + '</div>'; day = d; prev = null; }
      if (m.k === lineAt) { html += '<div class="new-line"><span>' + (fresh === 1 ? 'הודעה חדשה' : fresh + ' הודעות חדשות') + '</span></div>'; prev = null; }
      const first = !prev || prev.a !== m.a;
      const who = isGroup && !m.mine && first ? '<span class="who" style="color:' + T.color(m.a) + '"><bdi>' + T.esc(T.D.name(m.a)) + '</bdi>' + T.tick(m.a) + '</span>' : '';
      const meta = '<span class="meta">' + (m.ed && !m.del ? 'נערכה · ' : '') + T.clock(m.t) + (m.mine && !isGroup && !m.del ? ' ' + T.ticks(m) : '') + (m.mine && m.rds && m.rds.length && !m.del ? ' <span class="rds" title="קראו">' + T.ic('eye') + m.rds.length + '</span>' : '') + '</span>';
      const body = m.del ? '<span class="deleted">🚫 ' + (m.mine ? 'מחקת את ההודעה' : 'ההודעה נמחקה') + '</span>'
        : m.once ? T.onceHtml(m) : m.sk ? (m.fw ? '<span class="fw">' + T.ic('forward') + 'הועברה</span>' : '') + T.stickerHtml(m.sk)
        : (m.fw ? '<span class="fw">' + T.ic('forward') + 'הועברה</span>' : '') + (m.q ? quoteHtml(m.q) : '') + (m.vo ? T.voiceHtml(m) : '') + (m.fn ? T.fileHtml(m) : '') + (m.img ? T.imgSlot(m.k) : '') + (m.po ? T.pollHtml(m) : m.x && !(m.fn && m.x === '📄 ' + m.fn) ? (isLong(m) ? '<span class="txt long" dir="auto">' + textHtml(Object.assign({}, m, { x: cut(m.x) })) + '…</span><button class="read-more" data-act="readMore" data-k="' + T.esc(m.k) + '">קרא עוד</button>'
          : '<span class="txt" dir="auto">' + textHtml(m) + '</span>') : '');
      html += '<div class="msg ' + (m.mine ? 'out' : 'in') + (first ? ' first' : '') + (m.sk && !m.del ? ' stk' : '') + (m.pin ? ' pinned' : '') + (m.rx && m.rx.length && !m.del ? ' has-rx' : '') + '" tabindex="0" data-act="msgMenu" data-k="' + T.esc(m.k) + '">' + who + body + meta + (m.del ? '' : reactHtml(m)) + '</div>';
      prev = m;
    });
    return html;
  };

  /** The chat was just opened: where the messages since the last visit begin. */
  // the line goes above the first message that got here since the last visit, also one that came late and went higher up
  const findLine = () => {
    const l = items.filter((m) => !m.mine && !m.del);
    const nw = l.filter((m) => m.nw);
    lineAt = fresh && nw.length ? nw[0].k : '';
    fresh = lineAt ? nw.length : 0;
    T.chatScroll.old(l.filter((m) => !m.nw).map((m) => m.k));
  };

  const load = (id, toBottom, opened) => T.N.call('chat', { chat: id, max: T.R.cur().p.at ? 3000 : 400 }).then((r) => {
    if (T.R.cur().p.id !== id) return;
    const gone = T.chatList.cleared(id); // deleted from this phone: only what came after
    items = ((r && r.items) || []).filter((m) => !gone || (m.r || m.t) > gone);
    const s = JSON.stringify(items.map((m) => [m.k, m.got, m.read, m.del, m.x, m.rx, m.votes, m.pin, m.opened, m.ed, m.rds && m.rds.length, m.hrd && m.hrd.length]));
    const box = T.$('#msgs');
    if (!box) return;
    if (s !== sig || toBottom) {
      sig = s;
      if (opened) findLine();
      T.chatScroll.draw(bubbles(id), toBottom);
      T.loadImages(box);
      T.playerDraw();
      T.pinBar(id, items);
      const at = T.R.cur().p.at;
      if (opened && at && !T.chatScroll.goTo(at)) T.toast('ההודעה כבר לא שמורה בטלפון');
    }
    // read up to the last one that got here (not the newest by time: one that came late counts too)
    const upTo = items.reduce((a, m) => m.mine ? a : Math.max(a, m.r || m.t), 0);
    const row = T.D.chatRow(id);
    if (upTo && (!row || row.unread)) T.N.call('read', { chat: id, upTo: upTo }).then(() => T.D.loadView()).then(() => T.R.chrome());
  });

  const replyBox = () => {
    const box = T.$('#reply');
    if (!box) return;
    replyHtml(box);
    T.chatScroll.settle();
  };
  const replyHtml = (box) => {
    if (!quote && !pic && !editing) { box.innerHTML = ''; return; }
    if (editing) { box.innerHTML = '<div class="reply-box"><div class="q"><b>' + T.ic('pencil') + ' עריכת הודעה</b><span dir="auto">' + T.esc(editing.x) + '</span></div><button class="x" data-act="chatClear" aria-label="ביטול">' + T.ic('x') + '</button></div>'; return; }
    box.innerHTML = '<div class="reply-box">' + (quote ? '<div class="q"><b>' + T.esc(T.D.name(quote.a)) + '</b><span dir="auto">' + T.esc(quote.x || (quote.img ? '📷 תמונה' : '')) + '</span></div>' : '<div class="q"><b>תמונה מצורפת</b><span>אפשר להוסיף טקסט ולשלוח</span></div>') +
      (pic ? '<img src="' + pic.url + '" alt="">' : '') + '<button class="x" data-act="chatClear" aria-label="ביטול">' + T.ic('x') + '</button></div>';
  };

  T.V.chat = {
    notabs: true,
    fill: true,
    header: (p) => '<button class="chat-top" data-act="chatInfo">' + T.chatPic(p.id, 's') + '<span class="t"><b><bdi>' + T.esc(T.D.chatTitle(p.id)) + '</bdi>' + T.tick(p.id) + '</b><span>' + T.esc(T.chatSub(p.id)) + '</span></span></button>',
    render: (p) => {
      sig = ''; pic = null; quote = null;
      return '<div class="chat-wrap"><div id="pin-bar"></div><div class="msgs-wrap"><div class="msgs" id="msgs"></div>' + T.chatScroll.html + '</div><div id="mention"></div><div id="reply"></div>' +
        (canWrite(p.id) ? '<div id="emoji-panel" hidden></div><div class="bar"><div class="field-pill"><button class="ib" data-act="chatEmoji" aria-label="אימוג\'י">' + T.ic('smile') + '</button>' +
          '<textarea id="chat-text" rows="1" dir="auto" placeholder="הודעה"></textarea>' +
          '<button class="ib" data-act="chatPic" aria-label="צירוף">' + T.ic('clip') + '</button><button class="ib" data-act="voiceStart" aria-label="הודעה קולית">' + T.ic('mic') + '</button></div>' +
          '<button class="go" data-act="chatSend" aria-label="שליחה">' + T.ic('send') + '</button></div>'
          : '<div class="bar-note">' + (T.D.view && T.D.view.banned ? 'החשבון חסום, אי אפשר לשלוח' : T.D.me().frz ? T.frozenMine() : p.id !== 'main' && p.id.indexOf('g:') !== 0 && T.D.person(p.id).frz ? T.frozenNote(p.id) : onlyAdmins(p.id) ? 'רק מנהלי הקבוצה שולחים הודעות' : 'אתה כבר לא בקבוצה הזאת') + '</div>') + '</div>';
    },
    mount: (root, p) => {
      editing = null; tagged = [];
      const row = T.D.chatRow(p.id);
      fresh = (row && row.unread) || 0; lineAt = '';
      T.chatScroll.open(root, fresh > 0);
      load(p.id, false, true);
      const ta = T.$('#chat-text', root);
      if (ta) {
        const d = T.draft.get(p.id); // what I started writing here last time
        if (d) { ta.value = d; ta.style.height = Math.min(120, ta.scrollHeight) + 'px'; }
        ta.addEventListener('input', () => {
          ta.style.height = 'auto'; ta.style.height = Math.min(120, ta.scrollHeight) + 'px';
          T.chatScroll.settle();
          mentionCheck(p.id, ta);
          if (!editing) T.draft.set(p.id, ta.value);
        });
      }
      swipe(T.$('#msgs', root));
    },
    refresh: (root, p) => load(p.id, false)
  };

  // ---------- @ tagging ----------
  /** Who can be tagged here: everyone in the yeshiva's chat, the members in a group, nobody in a private chat. */
  const taggable = (id) => {
    const me = T.D.view ? T.D.view.me : '';
    if (id === 'main') return T.D.people().filter((x) => !x.me && !x.ban && !x.frz && x.n);
    if (id.indexOf('g:') === 0) { const g = T.D.group(id); return g ? g.m.filter((u) => u !== me).map((u) => T.D.person(u)).filter((x) => x.n && !x.frz) : []; }
    return [];
  };
  let mentionAt = -1;
  const mentionCheck = (id, ta) => {
    const upto = ta.value.slice(0, ta.selectionStart || ta.value.length);
    const mt = /(^|\s)@([^\s@]*)$/.exec(upto);
    if (!mt) { mentionBox(null); return; }
    mentionAt = upto.length - mt[2].length - 1;
    const q = mt[2];
    const l = taggable(id).filter((x) => !q || x.n.indexOf(q) >= 0 || (x.c || '').indexOf(q) >= 0).slice(0, 6);
    mentionBox(l.length ? l : null);
  };
  const mentionBox = (l) => {
    const box = T.$('#mention');
    if (!box) return;
    box.innerHTML = l ? '<div class="mention-box">' + l.map((x) => '<button class="wa-row" data-act="mentionPick" data-id="' + x.id + '">' + T.pic(x, 's') +
      '<span class="body"><span class="name"><bdi>' + T.esc(x.n) + '</bdi></span><span class="sub">' + T.esc(x.c || '') + '</span></span></button>').join('') + '</div>' : '';
    if (l) T.loadPhotos(box);
  };
  T.A.mentionPick = (el) => {
    const ta = T.$('#chat-text'), p = T.D.person(el.getAttribute('data-id'));
    if (!ta || mentionAt < 0) return;
    const caret = ta.selectionStart || ta.value.length;
    ta.value = ta.value.slice(0, mentionAt) + '@' + p.n + ' ' + ta.value.slice(caret);
    tagged.push({ id: p.id, n: p.n });
    mentionBox(null);
    ta.focus();
    const pos = mentionAt + p.n.length + 2;
    try { ta.setSelectionRange(pos, pos); } catch (e) { /* old WebView */ }
  };

  // ---------- swipe a message to the side to answer it ----------
  const swipe = (box) => {
    if (!box) return;
    let el = null, x0 = 0, y0 = 0, dx = 0, sideways = false, hold = null;
    box.addEventListener('touchstart', (e) => {
      el = e.target.closest ? e.target.closest('.msg') : null;
      if (!el) return;
      x0 = e.touches[0].clientX; y0 = e.touches[0].clientY; dx = 0; sideways = false;
      el.style.transition = 'none';
      // Holding a message (a picture too) opens its menu, like in WhatsApp; a short tap on a picture still opens it.
      // Holding an emoji under it shows who reacted.
      const target = el, chip = e.target.closest('.rx-chip');
      clearTimeout(hold);
      hold = setTimeout(() => {
        hold = null;
        if (sideways) return;
        swiped = Date.now() + 400; // the tap that ends this hold must not open the picture as well
        try { if (navigator.vibrate) navigator.vibrate(15); } catch (err) { /* no vibration */ }
        if (chip) T.A.reactWho(chip); else T.msgMenuFor(target);
      }, 480);
    }, { passive: true });
    box.addEventListener('touchmove', (e) => {
      if (!el) return;
      const mx = e.touches[0].clientX - x0, my = e.touches[0].clientY - y0;
      if (Math.abs(mx) > 10 || Math.abs(my) > 10) { clearTimeout(hold); hold = null; }
      if (!sideways && Math.abs(mx) > 12 && Math.abs(mx) > Math.abs(my) * 1.5) sideways = true;
      if (!sideways) return;
      dx = Math.max(-80, Math.min(80, mx));
      el.style.transform = 'translateX(' + dx + 'px)';
      el.classList.toggle('swipe-ok', Math.abs(dx) > 55);
    }, { passive: true });
    box.addEventListener('touchend', () => {
      clearTimeout(hold); hold = null;
      if (!el) return;
      const target = el;
      target.style.transition = 'transform .18s';
      target.style.transform = '';
      target.classList.remove('swipe-ok');
      if (sideways && Math.abs(dx) > 55 && T.$('#chat-text')) {
        const m = T.chatItem(target.getAttribute('data-k'));
        if (m && !m.del) { T.chatReply({ k: m.k, a: m.a, x: m.x, img: m.img }); swiped = Date.now(); }
      }
      el = null;
    }, { passive: true });
  };
  let swiped = 0;
  T.justSwiped = () => Date.now() - swiped < 400;

  // ---------- emoji ----------
  T.A.chatEmoji = () => {
    const panel = T.$('#emoji-panel');
    if (!panel) return;
    if (!panel.hidden) { panel.hidden = true; T.chatScroll.settle(); return; }
    panel.innerHTML = T.emojiGrid('chatEm', T.canWriteIn(T.R.cur().p.id) ? 'chatSticker' : '');
    panel.hidden = false;
    T.chatScroll.settle();
    const first = T.$('.em', panel);
    if (first && document.documentElement.classList.contains('kbd')) first.focus();
  };
  T.A.chatEm = (el) => { const ta = T.$('#chat-text'); if (ta) T.insertAt(ta, el.getAttribute('data-e')); };

  T.A.chatInfo = () => {
    const id = T.R.cur().p.id;
    if (id === 'main' || id.indexOf('g:') === 0) T.R.go('groupInfo', { id }); else T.R.go('person', { id });
  };
  /** Who reacted to a message, and with what. */
  T.A.reactWho = (el) => {
    const m = T.chatItem(el.getAttribute('data-k'));
    if (!m || !m.rx) return;
    const me = T.D.view.me;
    T.sheet('<h2>תגובות</h2><div class="wa-list" style="max-height:55vh;overflow-y:auto">' + m.rx.slice().sort((a, b) => b.t - a.t).map((r) =>
      '<div class="wa-row" style="cursor:default;min-height:56px">' + T.pic(T.D.person(r.u), 's') + '<span class="body"><span class="name"><bdi>' +
      T.esc(r.u === me ? 'אתה' : T.D.name(r.u)) + '</bdi></span>' + (r.u === me ? '<span class="sub">לחיצה על האימוג\'י מבטלת</span>' : '') + '</span>' +
      (r.u === me ? '<button class="react-big" data-act="reactOff" data-k="' + T.esc(m.k) + '">' + r.e + '</button>' : '<span class="react-big">' + r.e + '</span>') + '</div>').join('') + '</div>' +
      '<button class="btn plain" data-act="sheetNo">סגירה</button>');
    T.A.sheetNo = () => T.closeSheet();
  };
  T.A.reactOff = (el) => { T.closeSheet(); T.react(el.getAttribute('data-k'), ''); };
  /** Sends a reaction ("" = take mine away) and shows it at once. */
  T.react = (k, e) => T.N.call('react', { k, e }).then(() => { sig = ''; const id = T.R.cur().p.id; if (id) load(id, false); }, () => T.toast('לא הצלחתי'));

  T.A.chatPic = () => {
    const id = T.R.cur().p.id, reload = () => { fresh = 0; lineAt = ''; if (T.R.cur().p.id === id) load(id, true); T.D.loadView(); };
    T.menu('צירוף', [
      { label: 'צילום במצלמה', ic: 'camera', act: () => T.pickRaw(true).then((p) => picture(id, p)) },
      { label: 'תמונה מהגלריה', ic: 'image', act: () => T.pickRaw(false).then((p) => picture(id, p)) },
      { label: 'קובץ שמע, עד דקה', ic: 'music', act: () => T.sendSound(id).then(reload) },
      { label: 'מסמך, עד 100KB', ic: 'file', act: () => T.sendFile(id).then(reload) },
      { label: 'סקר', ic: 'poll', act: () => T.pollNew(id) }
    ]);
  };
  /** A picture: worked on, with words and "opens once", and sent from there. */
  const picture = (id, p, x) => {
    if (!p) return;
    if (p.gif) { pic = p; replyBox(); return; } // a moving picture goes as it is
    const g = id === 'main' || id.indexOf('g:') === 0, q = quote;
    T.editPicture(p.url, { x: x || '', group: g, to: 'אל ' + T.D.chatTitle(id) }).then((r) => {
      if (!r) return;
      (r.once ? T.N.call('once', { chat: id, i: r.b64 }) : T.N.call('send', { chat: id, x: r.x, i: r.b64, q: q ? q.k : '', mn: [] })).then(() => {
        if (quote === q) { quote = null; replyBox(); }
        fresh = 0; lineAt = '';
        if (T.R.cur().p.id === id) load(id, true);
        T.D.loadView();
      }, (e) => T.toast('לא נשלח: ' + T.why(e)));
    });
  };

  /** Something shared from another app: the picture opens in the editor, or the text typed, ready to send. */
  T.chatPrefill = (p, x) => {
    const ta = T.$('#chat-text');
    if (!ta) return;
    if (p) { picture(T.R.cur().p.id, p, x); return; }
    if (x) T.insertAt(ta, x);
    ta.focus();
  };
  T.A.chatClear = () => {
    if (editing) { const ta = T.$('#chat-text'); if (ta) ta.value = ''; }
    pic = null; quote = null; editing = null; replyBox();
  };

  /** From the message menu: answer this message. */
  T.chatReply = (m) => { editing = null; quote = m; replyBox(); const ta = T.$('#chat-text'); if (ta) ta.focus(); };

  /** From the message menu: change the text of my message. */
  T.chatEdit = (m) => {
    quote = null; pic = null; editing = { k: m.k, x: m.x };
    replyBox();
    const ta = T.$('#chat-text');
    if (ta) { ta.value = m.x; ta.focus(); ta.style.height = 'auto'; ta.style.height = Math.min(120, ta.scrollHeight) + 'px'; }
  };
  T.chatItem = (k) => items.filter((m) => m.k === k)[0];

  T.A.chatSend = (el) => {
    const ta = T.$('#chat-text'), id = T.R.cur().p.id;
    const x = ta.value.trim();
    if (!x && !pic) return;
    if (!T.fits(x)) return;
    el.disabled = true;
    const mn = tagged.filter((t) => x.indexOf('@' + t.n) >= 0).map((t) => t.id).filter((v, i, a) => a.indexOf(v) === i);
    const call = editing ? T.N.call('edit', { k: editing.k, x }) : pic && pic.gif ? T.N.call('gif', { chat: id, i: pic.b64, x })
      : T.N.call('send', { chat: id, x, i: pic ? pic.b64 : '', q: quote ? quote.k : '', mn });
    call.then(() => {
      el.disabled = false;
      ta.value = ''; ta.style.height = 'auto';
      T.draft.set(id, '');
      pic = null; quote = null; editing = null; tagged = []; replyBox(); mentionBox(null);
      const ep = T.$('#emoji-panel'); if (ep) ep.hidden = true;
      fresh = 0; lineAt = '';
      load(id, true);
      T.D.loadView();
    }, (e) => { el.disabled = false; T.toast('לא נשלח: ' + T.why(e)); });
  };
})();
