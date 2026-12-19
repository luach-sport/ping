// The screenshots on פינג's site, taken by the Itzko site kit (kit/lib/shots.mjs in luach-sport/itzko).
// The app runs in a browser there, with the stand-in for Android in www/js/link/sim.js: a pretend yeshiva
// network with example names (?fresh = before joining, ?admin = this phone is the network's admin).

const go = (v, p) => `T.closeSheet(); T.R.go('chats', {}, { root: true }); ${v ? `T.R.go(${JSON.stringify(v)}, ${JSON.stringify(p || {})}${v === 'board' || v === 'updates' || v === 'contacts' || v === 'settings' ? ', { root: true }' : ''});` : ''}`;
const view = (v, p) => new Function(go(v, p));
// Opens the app again as another kind of phone (the kit runs `set` before `run`, so the screen is chosen here).
const open = (q, v) => async (page, arg) => {
  await page.goto(arg.base + '/app/index.html' + q);
  await page.evaluate(() => { localStorage.setItem('ping.theme', 'light'); });
  await page.waitForTimeout(900);
  if (v) await page.evaluate(go(v));
};

export async function prepare(page, { base }) {
  await page.evaluate(() => { localStorage.setItem('ping.theme', 'light'); });
  await page.reload();
  await page.waitForTimeout(1200);
  return { base };
}

export const reset = () => { if (window.T && T.closeSheet) T.closeSheet(); window.scrollTo(0, 0); };

export const SCENES = [
  { name: 'home', set: view('') },
  { name: 'chat', set: view('chat', { id: 'main' }), wait: 900 },
  { name: 'dm', set: view('chat', { id: 'a1000000000000000000000000000000' }), wait: 900 },
  { name: 'group', set: view('groupInfo', { id: 'g:aa11bb22cc33dd44' }) },
  { name: 'board', set: view('board') },
  { name: 'minyan', set: () => { T.closeSheet(); T.R.go('board', {}, { root: true }); const c = document.querySelector('.minyan'); if (c) document.querySelector('.view, main, body').scrollTop = 0; }, scroll: '.minyan' },
  { name: 'minyan-new', set: () => { T.R.go('minyanNew'); setTimeout(() => { const i = document.querySelector('#mn-pl'); if (i) i.value = 'בית המדרש הקטן'; }, 50); } },
  { name: 'status', set: view('updates') },
  { name: 'contacts', set: view('contacts') },
  { name: 'net', set: view('net') },
  { name: 'settings', set: view('settings') },
  { name: 'update', run: open('?upd', 'update') },
  { name: 'invite', run: open('?admin', 'invite') },
  { name: 'board-edit', set: view('boardEdit') },
  { name: 'welcome', run: open('?fresh'), wait: 900 }
];
