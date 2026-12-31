// The regular app's scripts for Chrome 30: Babel rewrites the language, core-js adds the functions that are missing.
import { createRequire } from 'node:module';
import { transformAsync } from '@babel/core';
import { build } from 'esbuild';

const require = createRequire(import.meta.url);
const HERE = new URL('..', import.meta.url).pathname;

/** 'color:var(--green)' in a string → 'color:' + T.cv('--green'): the look is known only on the phone. */
const cssVars = ({ types: t }) => ({
  visitor: {
    StringLiteral(path) {
      if (!/var\(--[\w-]+\)/.test(path.node.value) || path.parentPath.isObjectProperty({ key: path.node })) return;
      const parts = path.node.value.split(/var\((--[\w-]+)\)/);
      let e = t.stringLiteral(parts[0]);
      for (let i = 1; i < parts.length; i += 2) {
        e = t.binaryExpression('+', e, t.callExpression(t.memberExpression(t.memberExpression(t.identifier('window'), t.identifier('T')), t.identifier('cv')), [t.stringLiteral(parts[i])]));
        if (parts[i + 1]) e = t.binaryExpression('+', e, t.stringLiteral(parts[i + 1]));
      }
      path.replaceWith(t.parenthesizedExpression(e));
      path.skip();
    }
  }
});

/** files: [{name, text}] in order. Returns one script. */
export async function script(files) {
  const need = new Set();
  let all = '';
  for (const f of files) {
    const first = await transformAsync(f.text, {
      cwd: HERE, configFile: false, babelrc: false, filename: f.name, sourceType: 'script', compact: false,
      presets: [[require.resolve('@babel/preset-env'), { targets: { chrome: '30' }, modules: false, useBuiltIns: 'usage', corejs: '3.40' }]]
    });
    const code = first.code.replace(/^(?:import "([^"]+)";|require\("([^"]+)"\);)\s*$/gm, (_, a, b) => { need.add(a || b); return ''; });
    const second = await transformAsync(code, { cwd: HERE, configFile: false, babelrc: false, filename: f.name, sourceType: 'script', compact: false, plugins: [cssVars] });
    all += '/* ' + f.name + ' */\n' + second.code.trim() + '\n';
  }
  need.add('core-js/modules/es.promise.js');
  const poly = await build({
    stdin: { contents: [...need].map((m) => 'import ' + JSON.stringify(m) + ';').join('\n'), resolveDir: HERE },
    bundle: true, format: 'iife', minify: true, target: 'es5', write: false
  });
  const small = await build({ stdin: { contents: all }, minifyWhitespace: true, minifySyntax: false, target: 'es5', charset: 'utf8', write: false });
  return { poly: poly.outputFiles[0].text, app: small.outputFiles[0].text, needed: need.size };
}
