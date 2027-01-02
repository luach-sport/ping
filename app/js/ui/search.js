/* The search line on top of the chats: names of chats and people, and the text of messages in my chats.
   A message found opens its chat at that message. */
(function () {
  'use strict';
  const T = window.T;
  let q = '', found = [], timer = null;

  const mark = (text, needle) => {
    const t = String(text || ''), i = t.toLowerCase().indexOf(needle.toLowerCase());
    if (i < 0) return T.esc(t.slice(0, 90));
    const from = Math.max(0, i - 30);
    return (from ? '…' : '') + T.esc(t.slice(from, i)) + '<mark>' + T.esc(t.slice(i, i + needle.length)) + '</mark>' + T.esc(t.slice(i + needle.length, i + needle.length + 60));
  };

  const results = () => {
    const n = q.trim().toLowerCase();
    if (!n) return '';
    const chats = T.D.chats().filter((c) => T.D.chatTitle(c.id).toLowerCase().indexOf(n) >= 0);
    const inChats = chats.map((c) => c.id);
    const people = T.D.people().filter((p) => !p.me && !p.ban && !p.frz && (p.n || '').toLowerCase().indexOf(n) >= 0 && inChats.indexOf(p.id) < 0);
    let html = '';
    if (chats.length) html += '<div class="wa-head">צ\'אטים</div>' + chats.map((c) => '<button class="wa-row" data-act="openChat" data-id="' + T.esc(c.id) + '">' +
      (c.id === 'main' || c.id.indexOf('g:') === 0 ? T.chatPic(c.id) : T.pic(T.D.person(c.id))) + '<span class="body"><span class="name"><bdi>' + mark(T.D.chatTitle(c.id), n) + '</bdi>' + T.tick(c.id) + '</span></span></button>').join('');
    if (people.length) html += '<div class="wa-head">אנשים</div>' + people.map((p) => '<button class="wa-row" data-act="openChat" data-id="' + T.esc(p.id) + '">' + T.pic(p) +
      '<span class="body"><span class="name"><bdi>' + mark(p.n, n) + '</bdi>' + T.tick(p.id) + '</span><span class="sub">' + T.esc(p.c || '') + '</span></span></button>').join('');
    if (n.length >= 2) {
      html += '<div class="wa-head">הודעות</div>' + (found.length ? found.map((m) => '<button class="wa-row" data-act="openChatAt" data-id="' + T.esc(m.chat) + '" data-k="' + T.esc(m.k) + '">' +
        '<span class="body"><span class="line1"><span class="name"><bdi>' + T.esc(T.D.chatTitle(m.chat)) + '</bdi></span><span class="time">' + T.esc(T.chatTime(m.t)) + '</span></span>' +
        '<span class="line2"><span class="prev" dir="auto">' + T.esc(m.chat.indexOf('g:') === 0 || m.chat === 'main' ? (m.a === T.D.view.me ? 'אני' : T.D.name(m.a)) + ': ' : '') + mark(m.x, n) + '</span></span></span></button>').join('')
        : '<p class="small muted" style="padding:6px 14px">לא נמצאו הודעות</p>');
    } else if (!chats.length && !people.length) html += '<p class="small muted" style="padding:6px 14px">אפשר לחפש שם, או לפחות 2 אותיות מתוך הודעה</p>';
    return html;
  };

  const show = () => {
    const res = T.$('#search-res'), main = T.$('#chat-main'), x = T.$('#search-x');
    if (!res) return;
    res.innerHTML = results();
    T.loadPhotos(res);
    if (main) main.hidden = !!q.trim();
    if (x) x.hidden = !q;
  };

  T.search = {
    box: () => '<div class="search-bar">' + T.ic('search') + '<input id="chat-q" type="search" placeholder="חיפוש שם או הודעה" autocomplete="off" value="' + T.esc(q) + '">' +
      '<button class="x" id="search-x" data-act="searchClear" aria-label="ניקוי החיפוש"' + (q ? '' : ' hidden') + '>' + T.ic('x') + '</button></div><div id="search-res">' + results() + '</div>',
    active: () => !!q.trim(),
    mount: (root) => {
      const inp = T.$('#chat-q', root);
      if (!inp) return;
      inp.addEventListener('input', () => {
        q = inp.value;
        show();
        clearTimeout(timer);
        const now = q.trim();
        if (now.length < 2) { found = []; show(); return; }
        timer = setTimeout(() => T.N.call('search', { q: now }).then((r) => { if (q.trim() === now) { found = (r && r.items) || []; show(); } }, () => null), 250);
      });
    }
  };
  T.A.searchClear = () => { q = ''; found = []; const i = T.$('#chat-q'); if (i) { i.value = ''; i.blur(); } show(); };
  T.A.openChatAt = (el) => T.R.go('chat', { id: el.getAttribute('data-id'), at: el.getAttribute('data-k') });
})();
