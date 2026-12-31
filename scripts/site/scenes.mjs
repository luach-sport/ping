// The screenshots on פינג's site, taken by the Itzko site kit (kit/lib/shots.mjs in luach-sport/itzko).
// The app runs in a browser there, with the stand-in for Android in www/js/link/sim.js: a pretend yeshiva
// network with example names (?fresh = before joining, ?admin = this phone is the network's admin).

const go = (v, p) => `T.closeSheet(); T.R.go('chats', {}, { root: true }); ${v ? `T.R.go(${JSON.stringify(v)}, ${JSON.stringify(p || {})}${v === 'info' || v === 'updates' || v === 'contacts' || v === 'settings' ? ', { root: true }' : ''});` : ''}`;
const view = (v, p) => new Function(go(v, p));
// Opens the app again as another kind of phone (the kit runs `set` before `run`, so the screen is chosen here).
const open = (q, v, then) => async (page, arg) => {
  await page.goto(arg.base + '/app/index.html' + q);
  await page.evaluate(() => { localStorage.setItem('ping.theme', 'light'); });
  await page.waitForTimeout(900);
  if (v) await page.evaluate(go(v));
  if (then) { await page.waitForTimeout(300); await page.evaluate(then); }
};

// A picture (a drawn sunset) in the editor, with words on it.
function editor() {
  const c = document.createElement('canvas'); c.width = 600; c.height = 800;
  const g = c.getContext('2d'), sky = g.createLinearGradient(0, 0, 0, 800);
  [[0, '#24518f'], [0.45, '#e58a4e'], [0.62, '#f7c873'], [0.63, '#2f5f86'], [1, '#163a5c']].forEach((x) => sky.addColorStop(x[0], x[1]));
  g.fillStyle = sky; g.fillRect(0, 0, 600, 800);
  g.fillStyle = '#fff1c4'; g.beginPath(); g.arc(300, 440, 62, 0, 7); g.fill();
  T.closeSheet(); T.R.go('chat', { id: 'g:aa11bb22cc33dd44' });
  void T.editPicture(c.toDataURL('image/jpeg'), { group: true, to: 'אל שיעור ב' });
  setTimeout(() => { T.$('[data-m=text]').click(); const t = T.$('#pe-text'); t.value = 'מזל טוב לחתן!'; t.dispatchEvent(new Event('input')); }, 400);
}
function statusWrite() {
  const r = Math.random; Math.random = () => 0; T.A.stText(); Math.random = r; // always the same background
  const t = T.$('#st-text'); t.value = 'היום סיום מסכת אחרי מעריב, כולם מוזמנים'; T.A.tsBig(); T.A.tsBold(); t.dispatchEvent(new Event('input'));
}

export async function prepare(page, { base }) {
  await page.evaluate(() => { localStorage.setItem('ping.theme', 'light'); });
  await page.reload();
  await page.waitForTimeout(1200);
  return { base };
}

export const reset = () => { if (window.T && T.closeSheet) T.closeSheet(); const l = document.querySelector('#layer'); if (l) l.innerHTML = ''; window.scrollTo(0, 0); };

export const SCENES = [
  { name: 'home', set: view('') },
  { name: 'chat', set: view('chat', { id: 'main' }), wait: 900 },
  { name: 'dm', set: view('chat', { id: 'a1000000000000000000000000000000' }), wait: 900 },
  { name: 'group', set: view('groupInfo', { id: 'g:aa11bb22cc33dd44' }) },
  { name: 'info', set: view('info') },
  { name: 'book', set: view('info', { part: 'book' }) },
  { name: 'editor', set: editor, wait: 900 },
  { name: 'status', set: view('updates') },
  { name: 'status-write', set: statusWrite },
  { name: 'contacts', set: view('contacts') },
  { name: 'net', set: view('net') },
  { name: 'settings', set: view('settings') },
  { name: 'update', run: open('?upd', 'update') },
  { name: 'invite', run: open('?admin', 'invite') },
  { name: 'manage', run: open('?admin', 'manage') },
  { name: 'premium', run: open('?admin', 'manage', "T.$('[data-k=mq]').click()"), wait: 700 },
  { name: 'bot', run: open('', 'bot', "T.$('[data-k=b1]').click()"), wait: 700 },
  { name: 'backup', run: open('?held', 'backup') },
  { name: 'lock', run: open('?locked') },
  { name: 'welcome', run: open('?fresh'), wait: 900 }
];
