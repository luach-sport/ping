// The regular app's CSS for the WebView of Android 4.4 (Chrome 30), which knows no variables, no "gap" and no grid:
// one finished file for every look (light/dark, usual/big text), with every variable already replaced.
import postcss from 'postcss';
import autoprefixer from 'autoprefixer';

const VAR = /var\((--[\w-]+)\)/g;

/** The variables of :root, by look: {root, dark, big}. */
function variables(css) {
  const v = { root: {}, dark: {}, big: {} };
  css.walkRules((r) => {
    const to = r.selector === ':root' ? v.root : r.selector === ':root[data-theme="dark"]' ? v.dark : r.selector === ':root.big' ? v.big : null;
    if (to) r.walkDecls(/^--/, (d) => { to[d.prop] = d.value; d.remove(); });
  });
  return v;
}

const RTL = { 'inset-inline-start': 'right', 'inset-inline-end': 'left', 'margin-inline-start': 'margin-right', 'margin-inline-end': 'margin-left', 'padding-inline-start': 'padding-right', 'padding-inline-end': 'padding-left' };

/** "gap" between flex items → a margin on every item but the first (the whole app is right to left). */
function gaps(css) {
  css.walkRules((r) => {
    const get = (p) => { let x; r.walkDecls(p, (d) => { x = d.value; }); return x; };
    const gap = get('gap');
    if (!gap) return;
    const grid = /grid/.test(get('display') || '');
    r.walkDecls('gap', (d) => d.remove());
    if (grid) return;
    const px = gap.split(' ').pop(), row = gap.split(' ')[0];
    const column = /column/.test(get('flex-direction') || '') || r.selectors.some((s) => columns.has(s));
    const each = (tail) => r.selectors.map((s) => s + ' > ' + tail).join(', ');
    if (get('flex-wrap') === 'wrap') { r.after(postcss.rule({ selector: each('*') }).append({ prop: 'margin', value: '0 0 ' + row + ' ' + px })); return; }
    r.after(postcss.rule({ selector: each('* + *') }).append({ prop: column ? 'margin-top' : 'margin-right', value: column ? row : px }));
  });
}
const columns = new Set();

function old(css) {
  css.walkDecls((d) => {
    if (RTL[d.prop]) d.prop = RTL[d.prop];
    if (d.prop === 'text-align' && d.value === 'start') d.value = 'right';
    if (d.prop === 'overflow-wrap') { d.prop = 'word-wrap'; d.value = 'break-word'; }
    if (d.prop === 'inset' || d.prop === 'color-scheme' || d.prop === 'font-display') d.remove();
  });
  // one unknown part makes the old engine drop the whole rule
  css.walkRules((r) => {
    const ok = r.selectors.filter((s) => !/:placeholder-shown/.test(s));
    if (!ok.length) r.remove(); else if (ok.length !== r.selectors.length) r.selectors = ok;
  });
}

/** Everything that depends on the look goes in; text = all the CSS files one after another. */
export async function looks(text) {
  const base = postcss.parse(text), v = variables(base);
  base.walkRules((r) => { if (r.nodes.some((d) => d.prop === 'flex-direction' && /column/.test(d.value))) r.selectors.forEach((s) => columns.add(s)); });
  base.walkRules((r) => { if (/\.nogap/.test(r.selector)) r.remove(); });
  gaps(base);
  old(base);
  const out = {}, vars = {};
  for (const [name, on] of Object.entries({ light: [], dark: ['dark'], 'light-big': ['big'], 'dark-big': ['dark', 'big'] })) {
    const now = Object.assign({}, v.root, ...on.map((k) => v[k]));
    const css = base.clone();
    css.walkDecls((d) => {
      d.value = d.value.replace(VAR, (_, n) => { if (!now[n]) throw new Error('no variable ' + n); return now[n]; });
    });
    css.walkRules((r) => { if (!r.nodes.length) r.remove(); });
    out[name] = (await postcss([autoprefixer({ overrideBrowserslist: ['Chrome 30'], grid: false })]).process(css, { from: undefined })).css;
    vars[name] = now;
  }
  return { css: out, vars };
}
