/* The pretend mesh, part two (sim.js): sample data and calls for what 1.9 added. ?locked ?frozen ?vip ?trial */
(function () {
  'use strict';
  const T = window.T, q = location.search, on = (w) => q.indexOf(w) >= 0;
  const WV = '1246897653214689987543212467898765321245';
  const iso = (add) => { const d = new Date(Date.now() + add * 864e5); return d.getFullYear() + '-' + ('0' + (d.getMonth() + 1)).slice(-2) + '-' + ('0' + d.getDate()).slice(-2); };

  /** Three quiet seconds of a tone. */
  T.simWav = () => {
    const n = 8000 * 3, b = new DataView(new ArrayBuffer(44 + n)), w = (o, t) => { for (let i = 0; i < t.length; i++) b.setUint8(o + i, t.charCodeAt(i)); };
    w(0, 'RIFF'); b.setUint32(4, 36 + n, true); w(8, 'WAVEfmt '); b.setUint32(16, 16, true); b.setUint16(20, 1, true); b.setUint16(22, 1, true); b.setUint32(24, 8000, true); b.setUint32(28, 8000, true); b.setUint16(32, 1, true); b.setUint16(34, 8, true); w(36, 'data'); b.setUint32(40, n, true);
    let s = '';
    for (let i = 0; i < n; i++) b.setUint8(44 + i, 128 + 6 * Math.sin(i / 6));
    for (let i = 0; i < 44 + n; i++) s += String.fromCharCode(b.getUint8(i));
    return btoa(s);
  };

  T.simMore = (S, o) => {
    const { me, rav, moshe, avi, david, shimon, id, msg, now, admin } = o;
    const g1 = S.groups[0].id;
    S.holders = on('held') ? { [moshe]: now - 3e6, [shimon]: now - 9e6 } : {};
    if (on('held') || on('bk')) S.backupAt = now - 1e7;
    S.accounts = on('locked') ? [{ id: me, n: 'יוסי כהן' }, { id: id('b7'), n: 'נתנאל כהן' }] : null;
    S.locked = on('locked');
    // a replaced account, with an old chat
    const old = id('a5');
    S.people.push({ id: old, n: 'שמעון רוזן', c: 'שיעור א', ab: '', t: now - 9e8, ph: '', ban: false, frz: true, to: shimon, adm: false, me: false });
    msg(old, old, 'זה הטלפון הישן שלי', 9e8);
    if (on('frozen')) S.people[0].frz = true;
    // sounds, files, who read
    S.msgs.forEach((m) => { if (m.vo) m.wv = WV; if (m.chat === g1 && m.a === me) m.rds = [{ u: moshe, t: now - 5e6 }, { u: shimon, t: now - 4e6 }]; });
    const v = msg(moshe, me, '', 350e3, { vo: 7, wv: WV, got: true, read: true, hrd: [{ u: moshe, t: now - 2e5 }] }); S.images[v.k] = 'voice';
    const s = msg(moshe, moshe, '', 340e3, { vo: 48, wv: WV, nm: 'ניגון שבת.mp3' }); S.images[s.k] = 'voice';
    msg(moshe, moshe, '📄 סיכום פרק ב.pdf', 330e3, { fn: 'סיכום פרק ב.pdf', fs: 83000 });
    msg(moshe, moshe, 'איזה יופי של סטטוס', 320e3, { q: { k: 'gone', a: me, x: 'סטטוס שכבר עבר', img: false, st: true, bg: 2 } });
    const st = (a, x, ago, more) => { const k = a + ':sx' + (S.seq++); S.statuses.push(Object.assign({ a, k, t: now - ago, x, bg: 4, img: false, likers: [] }, more)); return k; };
    st(shimon, 'מבחן על כל הפרק!\nביום חמישי', 6000e3, { sty: { c: 2, m: 1, z: 3, b: 1, v: 1 } });
    S.images[st(avi, 'מאזינים?', 5000e3, { vo: 41, wv: WV, nm: 'ניגון שבת' })] = 'voice';
    st(david, 'טקסט ארוך מאוד: ' + 'הגמרא מביאה שתי שיטות בעניין, והראשונים נחלקו איך לפסוק. '.repeat(20), 4000e3, {});
    S.old = [{ a: shimon, k: shimon + ':o1', t: now - 30 * 36e5, x: 'שבוע טוב לכולם!', bg: 2 }, { a: moshe, k: moshe + ':o2', t: now - 27 * 36e5, x: 'הבוקר בבית המדרש', bg: 0, img: true }, { a: me, k: me + ':o3', t: now - 25 * 36e5, x: 'תודה לכל מי שעזר', bg: 5, sty: { m: 3, c: 1, z: 3 } }];
    S.images[moshe + ':o2'] = 'pic';
    S.book = [{ n: 'מזכירות הישיבה', p: '02-5551234', c: 'צוות' }, { n: 'הרב לוי', p: '050-5550001', c: 'צוות' }, { n: 'מכולת', p: '02-5559876', c: 'שכונה' }, { n: 'מוניות', p: '02-5550000', c: 'שכונה' }];
    S.cal = [{ k: moshe + ':c1', a: moshe, t: now, d: iso(0), x: 'סיום מסכת אחרי מעריב, כולם מוזמנים' }, { k: me + ':c2', a: me, t: now, d: iso(3), x: 'מבחן על פרק ב' }, { k: rav + ':c3', a: rav, t: now, d: iso(9), x: 'יוצאים לשבת ישיבה' }];
    const c = { [moshe]: 112, [shimon]: 74, [avi]: 23, [david]: 4 };
    S.prem = { need: 100, ex: { check: true, frame: true, stickers: true, colors: true, pins: true }, c, give: {}, take: {} };
    S.premium = (full) => {
      const p = S.prem, v = Object.keys(c).filter((u) => (c[u] >= p.need || p.give[u]) && !p.take[u]);
      v.unshift(admin);
      if (on('vip')) v.push(me);
      return Object.assign({ need: p.need, ex: T.copy(p.ex), v, t: now - 36e5, mine: 37 }, full ? T.copy({ c, give: p.give, take: p.take }) : {});
    };
  };

  T.simCall = (m, a, o) => {
    const { S, me, msg, changed, state } = o, ok = () => { changed(); return state(); };
    const mine = (extra, data) => { const x = msg(a.chat, me, '', 0, extra); x.t = x.r = Date.now(); S.images[x.k] = data; return ok(); };
    switch (m) {
      case 'sound': return mine({ vo: a.s, wv: a.wv, nm: a.nm }, a.i);
      case 'soundStatus': { const k = me + ':sy' + (S.seq++); S.statuses.push({ a: me, k, t: Date.now(), x: a.x, bg: a.bg, vo: a.s, wv: a.wv, nm: a.nm, likers: [], views: [] }); S.images[k] = a.i; return ok(); }
      case 'file': return mine({ fn: a.nm, fs: Math.round(a.i.length * 0.75), x: '📄 ' + a.nm }, a.i);
      case 'pickAudio': return { nm: 'ניגון שבת.mp3', ms: 195000 };
      case 'cutAudio': return { i: T.simWav(), s: 3, wv: WV };
      case 'pickFile': return { nm: 'סיכום פרק ב.pdf', size: 61000, i: 'QUJD' };
      case 'book': S.book = a.l; return ok();
      case 'event': S.cal.push({ k: me + ':c' + (S.seq++), a: me, t: Date.now(), d: a.d, x: a.x }); return ok();
      case 'freeze': S.people.forEach((p) => { if (p.id === a.u) { p.frz = a.on; p.to = a.to; } }); return ok();
      case 'wipe': S.people = S.people.filter((p) => p.id !== a.u); S.msgs = S.msgs.filter((x) => x.a !== a.u && x.chat !== a.u); S.statuses = S.statuses.filter((x) => x.a !== a.u); return ok();
      case 'premiumSet': S.prem.need = a.need; S.prem.ex = a.ex; return ok();
      case 'premiumMark': delete S.prem.give[a.u]; delete S.prem.take[a.u]; if (a.how > 0) S.prem.give[a.u] = 1; if (a.how < 0) S.prem.take[a.u] = 1; return ok();
      case 'premiumFrom': { const l = S.people.filter((p) => p.id !== a.u), n = S.prem.c[a.u] || 0, f = {}; if (n) { f[l[1].id] = Math.ceil(n * 0.6); if (n > 1) f[l[2].id] = n - f[l[1].id]; } return { from: f }; }
      case 'premiumCancel': S.prem.c[a.u] = a.by ? Math.floor((S.prem.c[a.u] || 0) * 0.4) : 0; return ok();
      case 'backupFile': return { ok: true, name: 'ping-גיבוי-יוסי.ping' };
      case 'restoreFile': if (a.password === 'wrongone') throw new Error('wrong password'); S.joined = true; return { ok: true };
      case 'sharedOn': S.accounts = [{ id: me, n: S.people[0].n }]; return ok();
      case 'sharedOff': S.accounts = null; return ok();
      case 'accountOpen': if (a.code !== '1234') throw new Error('wrong code'); S.locked = false; return ok();
      case 'accountAdd': S.accounts.push({ id: 'b9' + S.seq++, n: a.name }); S.locked = false; return ok();
      case 'accountLock': S.locked = true; return ok();
      default: return undefined;
    }
  };
})();
