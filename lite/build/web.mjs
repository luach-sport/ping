// lite/out/www: the regular app's screens (www/), rewritten for the WebView of Android 4.4, with Lite's own files.
// node build/web.mjs [--sim] (--sim: also the pretend phone, to look at it in a browser)
import { readFileSync, writeFileSync, mkdirSync, cpSync, existsSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { looks } from './css.mjs';
import { script } from './js.mjs';
import { emoji } from './emoji.mjs';
import { WORDS } from './words.mjs';

const lite = join(dirname(fileURLToPath(import.meta.url)), '..'), www = join(lite, '..', 'www'), out = join(lite, 'out', 'www');
const sim = process.argv.includes('--sim');
const read = (p) => readFileSync(p, 'utf8');
mkdirSync(join(out, 'css'), { recursive: true });

const page = read(join(www, 'index.html'));
// ---------- CSS ----------
const sheets = [...page.matchAll(/<link rel="stylesheet" href="(css\/[\w-]+\.css)">/g)].map((m) => m[1]);
let css = sheets.map((f) => read(join(www, f))).join('\n').replace(/@font-face \{[\s\S]*?\}/, '');
const made = await looks(css + '\n' + read(join(lite, 'web', 'css', 'lite.css')) + '\n' + read(join(lite, 'web', 'css', 'lite-fix.css')));
for (const [n, t] of Object.entries(made.css)) writeFileSync(join(out, 'css', n + '.css'), t);

// ---------- scripts ----------
const order = [...page.matchAll(/<script src="(js\/[\w/-]+\.js)"><\/script>/g)].map((m) => m[1]);
const files = [];
const mine = (f) => files.push({ name: 'lite/' + f, text: read(join(lite, 'web', 'js', f)) });
const used = new Set();
for (const f of order) {
  if (f === 'js/version.js') {
    files.push({ name: 'version', text: 'window.PING_VERSION = ' + JSON.stringify({ version: process.env.LITE_VERSION || '1.0', build: process.env.LITE_CODE || 'dev' }) + ';\nwindow.PING_LOOKS = ' + JSON.stringify(made.vars) + ';' });
    continue;
  }
  if (!sim && /js\/link\/sim/.test(f)) continue;
  if (f === 'js/link/bridge.js') mine('base/native.js');
  if (f === 'js/app/main.js') { mine('base/sound.js'); mine('base/pick.js'); mine('views/lite.js'); }
  const own = join(lite, 'web', f);
  let text = read(existsSync(own) ? own : join(www, f));
  if (f === 'js/ui/emoji-data.js') text = emoji(text);
  for (const [a, b] of WORDS[f] || []) {
    if (!text.includes(a)) { console.error('words: not found in ' + f + ': ' + a); process.exit(1); }
    text = text.split(a).join(b);
    used.add(f);
  }
  files.push({ name: f, text });
  if (f === 'js/core/prefs.js') mine('base/look.js');
}
for (const f of Object.keys(WORDS)) if (!used.has(f)) { console.error('words: no file ' + f); process.exit(1); }
const js = await script(files);
writeFileSync(join(out, 'app.js'), js.poly + '\n' + read(join(lite, 'web', 'js', 'base', 'dom.js')) + '\n' + js.app);

// ---------- the page and its pictures ----------
cpSync(join(www, 'stickers'), join(out, 'stickers'), { recursive: true });
cpSync(join(lite, 'web', 'fonts'), join(out, 'fonts'), { recursive: true });
cpSync(join(lite, 'web', 'icon.png'), join(out, 'icon.png'));
cpSync(join(lite, 'web', 'index.html'), join(out, 'index.html'));
console.log('screens for Android 4.4: ' + files.length + ' scripts, ' + sheets.length + ' styles, ' + js.needed + ' missing functions added, app.js ' + Math.round(js.app.length / 1024) + 'KB + ' + Math.round(js.poly.length / 1024) + 'KB');
