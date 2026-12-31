// The regular app's Java (android-native/), made to compile against Android 4.4. Files in lite/java/own replace a file
// of the same name. Every change below must be found, so a change in the regular app can't slip by unnoticed.
import { readFileSync, writeFileSync, readdirSync, mkdirSync } from 'node:fs'; // the output folder should be a new one
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const lite = join(dirname(fileURLToPath(import.meta.url)), '..'), from = join(lite, '..', 'android-native');
const out = join(process.argv[2] || join(lite, 'out', 'java'), 'com', 'luachsport', 'ping');
mkdirSync(out, { recursive: true });

/** Blocks of newer Android: "if (Build.VERSION.SDK_INT >= 29) { … }" and what is inside. */
const block = (n, indent) => new RegExp('\\n {' + indent + '}if \\(Build\\.VERSION\\.SDK_INT >= ' + n + '[^\\n]*\\{\\n[\\s\\S]*?\\n {' + indent + '}\\}(?=\\n)');
const NO_FLAG = [/ \| PendingIntent\.FLAG_IMMUTABLE|PendingIntent\.FLAG_IMMUTABLE \| /g, ''];

const CHANGES = {
  'U.java': [
    ['new GCMParameterSpec(128, iv)', 'Gcm.spec(iv)'],
    ['new GCMParameterSpec(128, data, 0, 12)', 'Gcm.spec(data)'],
    ['import javax.crypto.spec.GCMParameterSpec;\n', '']
  ],
  'Morning.java': [['setAndAllowWhileIdle', 'setExact'], NO_FLAG],
  'MainActivity.java': [
    ['MeshPlugin.class', 'LitePlugin.class'],
    ['u != null && "content".equals(u.getScheme()) && !String.valueOf(u.getAuthority()).startsWith(getPackageName())', 'FileOut.allowed(this, u)']
  ],
  'MeshService.java': [
    ['if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);', 'c.startService(i);'],
    [/if \(Build\.VERSION\.SDK_INT >= 29\) startForeground\([^\n]*\n\s*else /, ''],
    ['import android.content.pm.ServiceInfo;\n', ''],
    ['title = "פינג פעיל"', 'title = "פינג לייט פעיל"']
  ],
  'Gallery.java': [[block(29, 12), '']],
  'FileOut.java': [
    [block(29, 12), ''],
    // the galleries and file managers of 4.4 often answer with a plain path
    ['return u != null && "content".equals(u.getScheme()) && !String.valueOf(u.getAuthority()).startsWith(c.getPackageName());',
      `if (u == null) return false;
        if ("content".equals(u.getScheme())) return !String.valueOf(u.getAuthority()).startsWith(c.getPackageName());
        if (!"file".equals(u.getScheme()) || u.getPath() == null) return false;
        try {
            String path = new File(u.getPath()).getCanonicalPath();
            return !path.startsWith(new File(c.getApplicationInfo().dataDir).getCanonicalPath()) && !path.startsWith("/data/");
        } catch (java.io.IOException e) { return false; }`]
  ],
  'Voice.java': [['Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(c) : new MediaRecorder()', 'new MediaRecorder()']],
  'AudioFile.java': [
    ['ex.readSampleData(dec.getInputBuffer(i), 0)', 'ex.readSampleData((ByteBuffer) dec.getInputBuffers()[i].clear(), 0)'],
    ['dec.getOutputBuffer(o)', '(ByteBuffer) dec.getOutputBuffers()[o].clear()'],
    ['enc.getInputBuffer(i)', 'enc.getInputBuffers()[i]'],
    ['enc.getOutputBuffer(o)', '(ByteBuffer) enc.getOutputBuffers()[o].clear()'],
    [/MediaFormat\.MIMETYPE_AUDIO_AAC/g, '"audio/mp4a-latm"']
  ],
  'Alerts.java': [
    [/        if \(Build\.VERSION\.SDK_INT < 26\) return;\n[\s\S]*?\n    \}\n/, '    }\n'],
    ['Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, ch) : new Notification.Builder(c)', 'new Notification.Builder(c)'],
    ['.setColor(0xFF1F4E8C)', ''],
    [/ *if \((CH_NEW\.equals\(ch\)|Build\.VERSION\.SDK_INT >= 21)\) b\.setCategory[^\n]*\n/g, ''],
    ['b.addAction(new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_stat_ping), "סימון כנקרא", readPi).build());', 'b.addAction(R.drawable.ic_stat_ping, "סימון כנקרא", readPi);'],
    [block(24, 8), ''],
    [/import android\.(app\.NotificationChannel|app\.RemoteInput|graphics\.drawable\.Icon);\n/g, ''],
    ['התראת ניסיון מפינג', 'התראת ניסיון מפינג לייט'],
    ['. אם זה קפץ למעלה, הכל מוכן.', '.'],
    NO_FLAG
  ]
};
/** Not for Lite: sharing versions of the regular app between phones. */
const SKIP = ['UpdateFiles.java', 'BackupFileTest.java'];

const own = readdirSync(join(lite, 'java', 'own'));
for (const f of readdirSync(from).filter((x) => x.endsWith('.java') && !own.includes(x) && !SKIP.includes(x))) {
  let t = readFileSync(join(from, f), 'utf8');
  for (const [a, b] of CHANGES[f] || []) {
    const n = t.replace(a, typeof b === 'string' ? () => b : b);
    if (n === t) { console.error('adapt: not found in ' + f + ': ' + a); process.exit(1); }
    t = n;
  }
  if (f === 'Trial.java' && process.env.PING_TRIAL === '1') t = t.replace('ON = false', 'ON = true');
  writeFileSync(join(out, f), t);
}
for (const f of own) writeFileSync(join(out, f), readFileSync(join(lite, 'java', 'own', f)));
console.log('java for Android 4.4: ' + readdirSync(out).length + ' files');
