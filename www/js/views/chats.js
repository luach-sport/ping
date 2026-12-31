/* צ'אטים: the yeshiva's chat (pinned), groups and private chats, newest first – like any chat app. */
(function () {
  'use strict';
  const T = window.T;

  T.tabTop = () => T.netDot() + '<button class="tb" data-act="topMenu" aria-label="תפריט">' + T.ic('more') + '</button>';
  T.A.topMenu = () => T.menu('', [
    { label: 'קבוצה חדשה', ic: 'group', act: () => T.R.go('newGroup') },
    { label: 'הזמנת חברים', ic: 'share', act: () => T.R.go('invite') },
    { label: 'מצב הרשת', ic: 'signal', act: () => T.R.go('net') },
    T.D.isAdmin() ? { label: 'ניהול', ic: 'crown', act: () => T.R.go('manage') } : null,
    { label: 'הגדרות', ic: 'gear', act: () => T.R.go('settings', {}, { root: true }) }
  ].filter(Boolean));

  /** "אני: ✓✓ טקסט" / "משה: טקסט" / "📷 תמונה" / "🚫 ההודעה נמחקה" */
  T.preview = (c, isGroup) => {
    if (!c.t) return '<span>' + (isGroup ? 'קבוצה חדשה. אפשר לכתוב' : 'עוד אין הודעות') + '</span>';
    let who = '';
    if (c.mine) who = isGroup ? 'אני: ' : '';
    else if (isGroup) who = T.D.name(c.from) + ': ';
    const ticks = c.mine && !isGroup ? T.ticks(c) : '';
    const body = c.del ? '🚫 ההודעה נמחקה' : (c.img ? '📷 ' : '') + (c.x || (c.img ? 'תמונה' : ''));
    return ticks + '<span dir="auto" style="overflow:hidden;text-overflow:ellipsis">' + T.esc(who + body) + '</span>';
  };

  T.chatTime = (t) => {
    if (!t) return '';
    const d = T.dayName(t);
    return d === 'היום' ? T.clock(t) : d;
  };

  /** The two chats that only live on this phone, among the others by time: "אושיית רשת" and "סטטוס". */
  const withOwn = (rows) => {
    [T.botRow(), T.archiveRow()].forEach((o) => {
      if (!o) return;
      let i = 0;
      while (i < rows.length && (rows[i].top || rows[i].t > o.t)) i++;
      rows.splice(i, 0, o);
    });
    return rows.map((r) => r.html).join('');
  };

  /** A trial version says so, so nobody takes it for the real one. */
  T.trialNote = () => (T.D.state && T.D.state.trial ? '<div class="trial-note">גרסת ניסיון 1.9. לא עוברת לטלפונים אחרים</div>' : '');

  T.V.chats = {
    title: "פינג",
    tab: 'chats',
    top: () => T.tabTop(),
    render: () => {
      const v = T.D.view;
      T.restoreWatch();
      if (T.D.state && T.D.state.restoring) return T.netBar() + T.restoringPanel();
      let html = T.trialNote() + T.updBanner() + T.netBar() + T.backupHint();
      if (v && v.banned) html += '<div class="banner" style="margin:8px">מנהל הרשת חסם את החשבון הזה. אפשר לקרוא, אבל לא לשלוח.</div>';
      else if (v && T.D.me().frz) html += '<div class="banner" style="margin:8px">' + T.frozenMine() + '</div>';
      html += T.search.box() + '<div id="chat-main"' + (T.search.active() ? ' hidden' : '') + '><div class="wa-list list-pad">' + withOwn(T.D.chats().map((c) => {
        const group = !!c.group || !!c.main;
        return { t: c.t || c.created || 0, top: T.chatList.pinned(c.id), html: '<button class="wa-row' + (c.unread ? ' unread' : '') + '" data-act="openChat" data-id="' + T.esc(c.id) + '" data-k="c' + T.esc(c.id) + '">' +
          (c.id === 'main' || c.id.indexOf('g:') === 0 ? T.chatPic(c.id) : T.picOrRing(T.D.person(c.id))) + '<span class="body"><span class="line1"><span class="name"><bdi>' + T.esc(T.D.chatTitle(c.id)) + '</bdi>' + T.tick(c.id) + '</span><span class="time">' + T.esc(T.chatTime(c.t)) + '</span></span>' +
          '<span class="line2"><span class="prev">' + (T.draft.get(c.id) ? '<span class="draft">טיוטה:</span> <span dir="auto">' + T.esc(T.draft.get(c.id).split('\n')[0].slice(0, 60)) + '</span>' : T.preview(c, group)) + '</span>' +
          (T.chatList.muted(c.id) ? T.ic('mute', 'pin') : '') + (T.chatList.pinned(c.id) ? T.ic('pin', 'pin') : '') + (c.at && c.unread ? '<span class="count" title="תייגו אותך">@</span>' : '') + (c.unread ? '<span class="count">' + (c.unread > 99 ? '99+' : c.unread) + '</span>' : '') + '</span></span></button>' };
      })) + '</div></div>';
      if (!(v && v.banned)) html += '<button class="fab" data-act="go" data-v="contacts" data-p=\'{"pick":true}\' aria-label="צ\'אט חדש">' + T.ic('chat') + '</button>';
      return html;
    },
    mount: (root) => T.search.mount(root)
  };
  T.A.openChat = (el) => T.R.go('chat', { id: el.getAttribute('data-id') });
})();
