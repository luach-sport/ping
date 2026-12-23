// Makes www/js/ui/emoji-data.js: every emoji by group, each with a letter for how new it is (old phones hide newer ones).
// Run: npm i emojibase-data && node scripts/make-emoji.mjs <path to node_modules>
import fs from 'fs';
import path from 'path';
const mods = process.argv[2] || 'node_modules';
const d = JSON.parse(fs.readFileSync(path.join(mods, 'emojibase-data/en/data.json'), 'utf8'));
const tag = (v) => { v = +v; if (v <= 2) return 'a'; if (v <= 4) return 'b'; if (v <= 5) return 'c'; if (v <= 11) return 'd'; if (v < 12.5) return 'e'; if (v < 13.5) return 'f'; if (v < 14.5) return 'g'; if (v < 15.5) return 'h'; return 'i'; };
const names = ['פרצופים', 'אנשים', '', 'בעלי חיים וטבע', 'אוכל', 'מקומות ונסיעות', 'פעילויות', 'חפצים', 'סמלים', 'דגלים'];
const icons = ['😀', '👋', '', '🐶', '🍎', '🚗', '⚽', '💡', '❤️', '🏁']; // all from Android 6
const out = [];
for (let g = 0; g < 10; g++) {
  if (g === 2) continue; // skin tones and hair: parts, not emoji
  const l = d.filter((e) => e.group === g).sort((a, b) => a.order - b.order);
  out.push([names[g], icons[g], l.map((e) => e.emoji + tag(e.version)).join(' ')]);
}
fs.writeFileSync(new URL('../www/js/ui/emoji-data.js', import.meta.url),
  '/* Every emoji (Unicode, by group), each with how new it is: a = Android 6 shows it … i = only the newest phones.\n   Made by scripts/make-emoji.mjs from emojibase-data. */\nwindow.T.EMOJI_GROUPS = ' + JSON.stringify(out) + ';\n');
