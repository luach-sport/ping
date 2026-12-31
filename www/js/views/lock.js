/* The door of a shared phone: who are you, and your code. Nothing of any account is shown here. */
(function () {
  'use strict';
  const T = window.T;
  const enter = (s) => { T.closeSheet(); T.D.state = s || T.D.state; T.D.images = {}; return T.D.loadAll().then(() => T.R.go('chats', {}, { root: true })); };
  T.accountEnter = enter;

  T.V.lock = {
    title: 'פינג · טלפון משותף',
    notabs: true,
    render: () => '<div class="page"><div class="center" style="padding:10px 0 0"><img src="icon.png" alt="" style="width:64px;height:64px;margin:0 auto 8px;border-radius:16px"></div><h2 class="center">מי נכנס?</h2>' +
      '<div class="list">' + ((T.D.state && T.D.state.accounts) || []).map((a) => '<button class="row" data-act="lkWho" data-id="' + T.esc(a.id) + '" data-k="lk' + T.esc(a.id) + '">' + T.pic({ id: a.id, n: a.n }, 's') + '<span class="grow"><span class="t1"><bdi>' + T.esc(a.n || 'בלי שם') + '</bdi></span></span>' + T.ic('lock') + '</button>').join('') + '</div>' +
      '<button class="btn plain" data-act="lkNew">' + T.ic('userplus') + 'אני חדש בטלפון הזה</button>' +
      '<p class="hint center">גם כשאף אחד לא בפנים, הטלפון ממשיך להעביר הודעות של כולם ולהודיע "הודעה חדשה" בלי להראות מה כתוב.</p></div>',
    refresh: () => {}
  };

  T.A.lkWho = (el) => {
    const id = el.getAttribute('data-id'), a = (T.D.state.accounts || []).filter((x) => x.id === id)[0] || {};
    T.sheet('<h2>' + T.ic('lock') + ' ' + T.esc(a.n || '') + '</h2><div class="field"><label for="lk-c">הקוד שלך</label><input class="input code" id="lk-c" type="password" maxlength="30" autocomplete="off" data-enter="lkGo"></div>' +
      '<div class="error hidden" id="lk-e" role="alert"></div><div class="row-btns"><button class="btn" data-act="lkGo">כניסה</button><button class="btn plain" data-act="sheetNo">ביטול</button></div><p class="hint">שכחת את הקוד? אפשר להיכנס שוב עם "אני חדש בטלפון הזה" וסיסמת הגיבוי, אם שמרת גיבוי.</p>');
    setTimeout(() => { const i = T.$('#lk-c'); if (i) i.focus(); }, 50);
    T.A.sheetNo = () => T.closeSheet();
    T.A.lkGo = () => {
      const c = T.$('#lk-c'), b = T.$('#layer .btn[data-act="lkGo"]');
      if (!c.value.trim()) { c.focus(); return; }
      b.disabled = true;
      T.N.call('accountOpen', { id, code: c.value.trim() }).then(enter, (e) => { b.disabled = false; const x = T.$('#lk-e'); x.textContent = T.why(e); x.classList.remove('hidden'); c.value = ''; c.focus(); });
    };
  };

  /** Another person on this phone: a new account, or the one from their backup. */
  T.A.lkNew = () => {
    let old = false;
    const draw = () => {
      T.sheet('<h2>' + T.ic('userplus') + ' עוד אדם בטלפון הזה</h2><div class="seg"><button class="' + (old ? '' : 'on') + '" data-act="lkKind" data-o="">חשבון חדש</button><button class="' + (old ? 'on' : '') + '" data-act="lkKind" data-o="1">יש לי גיבוי</button></div>' +
        (old ? '<div class="field"><label for="lk-p">סיסמת הגיבוי</label><input class="input" id="lk-p" type="password" maxlength="60" autocomplete="off"></div>'
          : '<div class="field"><label for="lk-n">שם ושם משפחה</label><input class="input" id="lk-n" maxlength="40"></div><div class="field"><label for="lk-s">שיעור / תפקיד (לא חובה)</label><input class="input" id="lk-s" maxlength="40"></div>') +
        '<div class="field"><label for="lk-1">קוד אישי, לפחות 4 תווים</label><input class="input" id="lk-1" type="password" maxlength="30" autocomplete="new-password"></div><div class="field"><label for="lk-2">שוב את הקוד</label><input class="input" id="lk-2" type="password" maxlength="30" autocomplete="new-password" data-enter="lkAdd"></div>' +
        '<div class="error hidden" id="lk-e" role="alert"></div><button class="btn" data-act="lkAdd">' + (old ? 'החזרת החשבון' : 'פתיחת החשבון') + '</button><button class="btn plain" data-act="sheetNo">ביטול</button>');
      T.A.sheetNo = () => T.closeSheet();
    };
    T.A.lkKind = (el) => { old = !!el.getAttribute('data-o'); draw(); };
    T.A.lkAdd = () => {
      const say = (t) => { const x = T.$('#lk-e'); x.textContent = t; x.classList.remove('hidden'); };
      const v = (i) => { const f = T.$(i); return f ? f.value.trim() : ''; }, code = v('#lk-1');
      if (!old && !v('#lk-n')) { say('צריך לכתוב שם'); return; }
      if (old && v('#lk-p').length < 6) { say('סיסמת הגיבוי היא לפחות 6 תווים'); return; }
      if (code.length < 4) { say('הקוד צריך להיות לפחות 4 תווים'); return; }
      if (code !== v('#lk-2')) { say('שני הקודים לא זהים'); return; }
      const b = T.$('#layer .btn[data-act="lkAdd"]');
      b.disabled = true;
      (old ? T.N.call('accountAddOld', { password: v('#lk-p'), code }) : T.N.call('accountAdd', { name: v('#lk-n'), shiur: v('#lk-s'), code })).then(enter, (e) => { b.disabled = false; say(T.why(e)); });
    };
    draw();
  };
})();
