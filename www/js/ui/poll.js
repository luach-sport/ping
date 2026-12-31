/* A poll inside a chat message: the question, the answers with how many chose each, a tap votes. */
(function () {
  'use strict';
  const T = window.T;

  const mine = (m) => { const v = (m.votes || []).filter((x) => x.u === T.D.view.me)[0]; return v ? v.c : []; };

  const picked = {}; // poll → what I marked and haven't sent yet: a vote is final, so it takes a second tap

  /** Before I vote: only the answers (and how many voted). After I vote, or in my own poll: how many chose each one, in percent, like WhatsApp. */
  T.pollHtml = (m) => {
    const votes = m.votes || [], voted = mine(m), my = voted.length ? voted : picked[m.k] || [], counts = m.po.map(() => 0);
    votes.forEach((v) => v.c.forEach((i) => { if (i < counts.length) counts[i]++; }));
    const can = T.canReact(T.R.cur().p.id), show = voted.length > 0 || m.mine || !can;
    const total = votes.length;
    return '<span class="poll' + (show ? ' shown' : '') + '"><b class="pq" dir="auto">' + T.ic('poll') + T.esc(m.pq || '') + '</b><small class="muted">' + (m.pm ? 'אפשר לבחור כמה תשובות' : 'בחירה של תשובה אחת') + '</small>' +
      m.po.map((o, i) => {
        const pc = total ? Math.round(counts[i] / total * 100) : 0;
        return '<button class="po' + (my.indexOf(i) >= 0 ? ' on' : '') + '"' + (can ? ' data-act="pollPick"' : '') + ' data-k="' + T.esc(m.k) + '" data-i="' + i + '">' +
          '<span class="box">' + (my.indexOf(i) >= 0 ? T.ic('check') : '') + '</span><span class="ot" dir="auto">' + T.esc(o) + '</span>' +
          (show ? '<span class="n">' + counts[i] + ' · ' + pc + '%</span><span class="bar"><i style="width:' + pc + '%"></i></span>' : '<span class="n"></span>') + '</button>';
      }).join('') +
      (can && !voted.length ? (my.length ? '<button class="btn small po-go" data-act="pollVote" data-k="' + T.esc(m.k) + '">' + T.ic('check') + 'הצבעה</button>' : '') + '<small class="muted">אי אפשר לשנות אחרי שמצביעים</small>' : '') +
      '<button class="po-who" data-act="pollWho" data-k="' + T.esc(m.k) + '">' + (total ? T.plural(total, 'הצביע אחד', 'הצביעו') + (show ? ' · מי הצביע ולמה' : ' · הצביעו כדי לראות תוצאות') : 'עוד אין הצבעות') + '</button></span>';
  };

  T.A.pollPick = (el) => {
    if (T.justSwiped && T.justSwiped()) return;
    const m = T.chatItem(el.getAttribute('data-k')), i = +el.getAttribute('data-i');
    if (!m) return;
    if (mine(m).length) { T.toast('כבר הצבעת, ואי אפשר לשנות'); return; }
    const my = picked[m.k] || [];
    picked[m.k] = my.indexOf(i) >= 0 ? my.filter((x) => x !== i) : m.pm ? my.concat([i]) : [i];
    const box = el.closest('.poll'), at = document.activeElement === el;
    box.insertAdjacentHTML('afterend', T.pollHtml(m));
    const now = box.nextElementSibling;
    box.remove();
    if (at) T.$('[data-i="' + i + '"]', now).focus();
    if (now.getBoundingClientRect().bottom > window.innerHeight - 70) now.scrollIntoView({ block: 'end' });
  };
  T.A.pollVote = (el) => {
    const m = T.chatItem(el.getAttribute('data-k')), c = m && picked[m.k];
    if (!c || !c.length) return;
    el.disabled = true;
    T.N.call('vote', { k: m.k, c }).then(() => { delete picked[m.k]; T.R.refresh(); }, (e) => { el.disabled = false; T.toast('לא הצלחתי להצביע: ' + T.why(e)); });
  };

  T.A.pollWho = (el) => {
    const m = T.chatItem(el.getAttribute('data-k'));
    if (!m) return;
    if (!mine(m).length && !m.mine && T.canReact(T.R.cur().p.id)) { T.toast('קודם מצביעים, ואז רואים מי הצביע ולמה'); return; }
    const votes = m.votes || [];
    T.sheet('<h2 dir="auto">' + T.esc(m.pq || 'סקר') + '</h2><div style="max-height:58vh;overflow-y:auto">' + m.po.map((o, i) => {
      const who = votes.filter((v) => v.c.indexOf(i) >= 0);
      return '<div class="wa-head" dir="auto">' + T.esc(o) + ' · ' + who.length + (votes.length ? ' (' + Math.round(who.length / votes.length * 100) + '%)' : '') + '</div>' + (who.length ? who.map((v) => '<div class="wa-row" style="cursor:default;min-height:48px">' + T.pic(T.D.person(v.u), 's') +
        '<span class="body"><span class="name"><bdi>' + T.esc(v.u === T.D.view.me ? 'אתה' : T.D.name(v.u)) + '</bdi></span></span></div>').join('') : '<p class="small muted" style="padding:0 12px">אף אחד</p>');
    }).join('') + '</div><button class="btn plain" data-act="sheetNo">סגירה</button>');
    T.loadPhotos(T.$('#layer'));
    T.A.sheetNo = () => T.closeSheet();
  };

  /** Writing a new poll (in a group). */
  T.pollNew = (chat) => {
    const opt = (i) => '<input class="input po-in" maxlength="80" placeholder="תשובה ' + (i + 1) + '" dir="auto">';
    T.sheet('<h2>' + T.ic('poll') + ' סקר חדש</h2><input class="input" id="po-q" maxlength="300" placeholder="השאלה" dir="auto">' +
      '<div id="po-opts">' + opt(0) + opt(1) + '</div><button class="btn plain small" data-act="pollMore">' + T.ic('plus') + 'עוד תשובה</button>' +
      '<div class="chips" id="po-kind"><button class="chip on" data-act="pollKind" data-m="0">תשובה אחת</button><button class="chip" data-act="pollKind" data-m="1">כמה תשובות</button></div>' +
      '<div class="row-btns"><button class="btn" data-act="pollSend">שליחה</button><button class="btn plain" data-act="sheetNo">ביטול</button></div>');
    T.A.sheetNo = () => T.closeSheet();
    let multi = false;
    T.A.pollKind = (el) => { multi = el.getAttribute('data-m') === '1'; T.$$('#po-kind .chip').forEach((c) => c.classList.toggle('on', c === el)); };
    T.A.pollMore = () => {
      const box = T.$('#po-opts'), n = T.$$('.po-in', box).length;
      if (n >= 10) { T.toast('עד 10 תשובות'); return; }
      box.insertAdjacentHTML('beforeend', opt(n));
      T.$$('.po-in', box)[n].focus();
    };
    T.A.pollSend = () => {
      const q = T.$('#po-q').value.trim(), po = T.$$('.po-in').map((x) => x.value.trim()).filter((x) => x);
      if (!q) { T.toast('צריך לכתוב שאלה'); T.$('#po-q').focus(); return; }
      if (po.length < 2) { T.toast('צריך לפחות 2 תשובות'); return; }
      T.N.call('poll', { chat, x: q, po, pm: multi }).then(() => { T.closeSheet(); T.R.refresh(); }, () => T.toast('לא נשלח'));
    };
  };
})();
