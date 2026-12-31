#!/usr/bin/env python3
"""Ping's own sticker pack: an original penguin (blue and gold, like the icon) in small SVG files.
Some move (SMIL animation, works inside <img>). Run: python3 scripts/make-stickers.py"""
import os
OUT = os.path.join(os.path.dirname(__file__), '..', 'www', 'stickers')
NAVY, BLUE, GOLD, BEAK = '#14335E', '#1F4E8C', '#E8B94A', '#F29A2E'

def penguin(eyes='open', mouth='', left='', right='', extra='', tilt=0, belly=''):
    """A round penguin in a 200x200 box. left/right: flipper transforms; extra: things drawn on top."""
    e = {
        'open': '<circle cx="84" cy="78" r="9" fill="#fff"/><circle cx="116" cy="78" r="9" fill="#fff"/><circle cx="86" cy="79" r="5" fill="#111"/><circle cx="114" cy="79" r="5" fill="#111"/><circle cx="88" cy="77" r="1.8" fill="#fff"/><circle cx="116" cy="77" r="1.8" fill="#fff"/>',
        'happy': '<path d="M75 80q9-10 18 0M107 80q9-10 18 0" stroke="#111" stroke-width="4.5" fill="none" stroke-linecap="round"/>',
        'closed': '<path d="M75 79q9 7 18 0M107 79q9 7 18 0" stroke="#111" stroke-width="4" fill="none" stroke-linecap="round"/>',
        'wow': '<circle cx="84" cy="76" r="11" fill="#fff"/><circle cx="116" cy="76" r="11" fill="#fff"/><circle cx="84" cy="76" r="5" fill="#111"/><circle cx="116" cy="76" r="5" fill="#111"/>',
        'hearts': '<path d="M84 86l-9-9a5.5 5.5 0 0 1 9-6 5.5 5.5 0 0 1 9 6z" fill="#E0245E"/><path d="M116 86l-9-9a5.5 5.5 0 0 1 9-6 5.5 5.5 0 0 1 9 6z" fill="#E0245E"/>',
        'sad': '<circle cx="84" cy="80" r="8" fill="#fff"/><circle cx="116" cy="80" r="8" fill="#fff"/><circle cx="84" cy="82" r="4.5" fill="#111"/><circle cx="116" cy="82" r="4.5" fill="#111"/><path d="M73 68l18 5M127 68l-18 5" stroke="#111" stroke-width="3.5" stroke-linecap="round"/>',
    }[eyes]
    m = mouth or '<path d="M91 92l9 9 9-9z" fill="%s"/>' % BEAK
    return ('<g transform="rotate(%d 100 110)">' % tilt +
        '<ellipse cx="72" cy="184" rx="15" ry="7" fill="%s"/><ellipse cx="128" cy="184" rx="15" ry="7" fill="%s"/>' % (BEAK, BEAK) +
        '<g transform="%s"><path d="M46 104q-22 30-10 54 16-6 22-32z" fill="%s"/></g>' % (left, NAVY) +
        '<g transform="%s"><path d="M154 104q22 30 10 54-16-6-22-32z" fill="%s"/></g>' % (right, NAVY) +
        '<ellipse cx="100" cy="118" rx="58" ry="66" fill="%s"/>' % BLUE +
        '<ellipse cx="100" cy="128" rx="40" ry="50" fill="#fff"/>' + belly +
        '<path d="M76 58q24-26 48 0q-24 6-48 0z" fill="%s"/><path d="M84 54q16-12 32 0" stroke="%s" stroke-width="2" fill="none" opacity=".6"/>' % (GOLD, NAVY) +  # a kippah
        e + m + '<circle cx="70" cy="98" r="6" fill="#F7A8B8" opacity=".6"/><circle cx="130" cy="98" r="6" fill="#F7A8B8" opacity=".6"/>' +
        extra + '</g>')

def svg(body, w=200, h=200):
    return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 %d %d" width="%d" height="%d">%s</svg>' % (w, h, w, h, body)

def label(text, y=30, size=30, fill=GOLD, stroke=NAVY):
    return ('<text x="100" y="%d" text-anchor="middle" font-family="Rubik,Heebo,Arial,sans-serif" font-weight="800" font-size="%d" fill="%s" stroke="%s" stroke-width="5" paint-order="stroke" direction="rtl">%s</text>' % (y, size, fill, stroke, text))

HEART = '<path d="M100 172l-22-21a13 13 0 0 1 22-14 13 13 0 0 1 22 14z" fill="#E0245E"/>'
S = {}
# moving ones: the flipper waves
S['penguin-wave'] = ('שלום', svg(penguin('happy').replace(
    '<g transform=""><path d="M154 104',
    '<g><animateTransform attributeName="transform" type="rotate" values="-75 150 106;-35 150 106;-75 150 106" dur="0.7s" repeatCount="indefinite"/><path d="M154 104')))
S['penguin-heart'] = ('לב', svg(penguin('hearts', left='rotate(25 50 106)', right='rotate(-25 150 106)',
    extra='<g>' + HEART.replace('/>', '><animateTransform attributeName="transform" type="scale" additive="sum" values="1;1.12;1" dur="0.9s" repeatCount="indefinite"/></path>') + '</g>')))
S['penguin-laugh'] = ('חחח', svg(penguin('happy', mouth='<path d="M86 92q14 22 28 0z" fill="%s"/><path d="M90 93q10 6 20 0" fill="#C0392B"/>' % BEAK, tilt=0,
    extra='<circle cx="66" cy="88" r="5" fill="#5BC0EB"><animate attributeName="cy" values="86;104;86" dur="1s" repeatCount="indefinite"/></circle><circle cx="134" cy="88" r="5" fill="#5BC0EB"><animate attributeName="cy" values="86;104;86" dur="1s" repeatCount="indefinite"/></circle>' + label('חחח', 28))))
S['penguin-sleep'] = ('לילה טוב', svg(penguin('closed', mouth='<ellipse cx="100" cy="96" rx="6" ry="4" fill="%s"/>' % BEAK,
    extra='<text x="150" y="50" font-family="Arial" font-weight="800" font-size="26" fill="%s">Z<animate attributeName="opacity" values="0;1;0" dur="2s" repeatCount="indefinite"/></text><text x="166" y="30" font-family="Arial" font-weight="800" font-size="18" fill="%s">z<animate attributeName="opacity" values="0;0;1;0" dur="2s" repeatCount="indefinite"/></text>' % (GOLD, GOLD))))
S['penguin-party'] = ('מזל טוב', svg(penguin('happy', left='rotate(40 50 106)', right='rotate(-40 150 106)',
    extra=''.join('<rect x="%d" y="0" width="8" height="12" fill="%s" transform="rotate(%d %d 6)"><animate attributeName="y" values="-10;200" dur="%ss" begin="%ss" repeatCount="indefinite"/></rect>' % (x, c, r, x, d, b)
        for x, c, r, d, b in [(30, '#E0245E', 20, 1.8, 0), (60, GOLD, -30, 2.2, .4), (150, '#2E7D5B', 40, 2, .2), (175, GOLD, 10, 1.6, .8), (100, '#5BC0EB', -15, 2.4, 1.1)]) + label('מזל טוב!', 30, 32))))
S['penguin-yes'] = ('יישר כח', svg(penguin('happy', right='rotate(-120 150 106)',
    extra='<g transform="translate(160 40)"><circle r="16" fill="%s"/><path d="M-7 0l5 6 10-12" stroke="#fff" stroke-width="4" fill="none" stroke-linecap="round"/><animateTransform attributeName="transform" type="scale" additive="sum" values="1;1.15;1" dur="1s" repeatCount="indefinite"/></g>' % '#2E7D5B') + label('יישר כח', 192, 28)))
# still ones
S['penguin-book'] = ('לומד', svg(penguin('closed', left='rotate(30 50 106)', right='rotate(-30 150 106)',
    extra='<g transform="translate(100 140)"><path d="M-42 -16l42 8 42-8v34l-42 8-42-8z" fill="#8C3B1F"/><path d="M-38 -12l38 7v30l-38-7z" fill="#F6EEDC"/><path d="M38 -12l-38 7v30l38-7z" fill="#F6EEDC"/><path d="M0 -5v31" stroke="#8C3B1F" stroke-width="2"/></g>')))
S['penguin-wow'] = ('וואו', svg(penguin('wow', mouth='<ellipse cx="100" cy="100" rx="8" ry="10" fill="%s"/>' % BEAK) + label('וואו', 28)))
S['penguin-sad'] = ('עצוב', svg(penguin('sad', mouth='<path d="M91 100l9-7 9 7z" fill="%s"/>' % BEAK, extra='<path d="M118 88q4 10 0 14q-4-4 0-14z" fill="#5BC0EB"/>')))
S['penguin-think'] = ('חושב', svg(penguin('open', right='rotate(-100 150 106)', extra='<text x="158" y="52" font-family="Arial" font-weight="800" font-size="40" fill="%s">?</text>' % GOLD)))
S['penguin-love'] = ('אוהב', svg(penguin('hearts') + label('❤', 34, 30, '#E0245E', '#fff')))
S['penguin-ok'] = ('בסדר', svg(penguin('happy', right='rotate(-110 150 106)', extra='<text x="150" y="58" font-family="Arial" font-weight="800" font-size="34" fill="%s">👍</text>' % GOLD)))
# words, with a small penguin
for sid, word in [('word-amen', 'אמן'), ('word-thanks', 'תודה'), ('word-luck', 'בהצלחה'), ('word-shavua', 'שבוע טוב'), ('word-lechaim', 'לחיים'), ('word-bseder', 'סגרנו')]:
    S[sid] = (word, svg('<g transform="translate(60 60) scale(.6)">' + penguin('happy') + '</g>' + label(word, 52, 40 if len(word) < 6 else 34)))

# the special ones, only for whoever has the blue check: a golden glow behind each
CROWN = '<path d="M66 56l-4-32 20 15 18-23 18 23 20-15-4 32z" fill="%s" stroke="#B98A1E" stroke-width="3" stroke-linejoin="round"/><circle cx="100" cy="42" r="5" fill="#E0245E"/><circle cx="78" cy="46" r="3.5" fill="#5BC0EB"/><circle cx="122" cy="46" r="3.5" fill="#5BC0EB"/>' % GOLD
SHADES = '<path d="M68 70h64v4q-2 18-16 18-12 0-15-14h-2q-3 14-15 14-14 0-16-18z" fill="#111"/><path d="M76 75l8 0M108 75l8 0" stroke="#fff" stroke-width="3" stroke-linecap="round" opacity=".7"/>'
CHECK = '<g transform="translate(%d %d)"><circle r="19" fill="#1F8FFF" stroke="#fff" stroke-width="3"/><path d="M-8 0l6 7 11-13" stroke="#fff" stroke-width="5" fill="none" stroke-linecap="round" stroke-linejoin="round"/>%s</g>'
PULSE = '<animateTransform attributeName="transform" type="scale" additive="sum" values="1;1.15;1" dur="1s" repeatCount="indefinite"/>'
GLOW = '<circle cx="100" cy="106" r="92" fill="%s" opacity=".28"/>' % GOLD
STAR = '<path d="M0-13l4 8.5 9 1-6.7 6 1.8 9L0 7l-8.1 4.5 1.8-9-6.7-6 9-1z" fill="%s">%s</path>'
def stars(at):
    return ''.join('<g transform="translate(%d %d)">%s</g>' % (x, y, STAR % (GOLD, '<animate attributeName="opacity" values="1;.2;1" dur="1.2s" begin="%ss" repeatCount="indefinite"/>' % b)) for x, y, b in at)
V = {}
V['vip-king'] = ('מלך', svg(GLOW + penguin('happy', extra=CROWN + label('מלך!', 192, 32))))
V['vip-cool'] = ('תותח', svg(GLOW + penguin('open', right='rotate(-110 150 106)', extra=SHADES + stars([(26, 40, 0), (172, 46, .5)]) + label('תותח', 192, 32))))
V['vip-check'] = ('אושיית רשת', svg(GLOW + penguin('happy', left='rotate(35 50 106)', extra=CHECK % (156, 48, PULSE) + label('אושיית רשת', 192, 27))))
V['vip-star'] = ('כוכב', svg(GLOW + penguin('wow', left='rotate(40 50 106)', right='rotate(-40 150 106)', extra=stars([(30, 50, 0), (170, 50, .4), (60, 22, .8), (140, 22, .2), (100, 12, .6)]) + label('כוכב!', 192, 32))))
V['vip-fire'] = ('אש', svg(GLOW + '<path d="M100 4q34 42 62 66 34 50-6 106H44Q4 120 38 70q12 6 20 20 6-52 42-86z" fill="#FF7A1A"><animate attributeName="opacity" values="1;.75;1" dur=".6s" repeatCount="indefinite"/></path>' + penguin('happy', extra=label('אש!', 192, 34))))
V['vip-mazal'] = ('מזל טוב', svg(GLOW + penguin('hearts', left='rotate(40 50 106)', right='rotate(-40 150 106)', extra=CROWN + stars([(28, 60, 0), (172, 60, .5)]) + label('מזל טוב!', 192, 30))))
V['vip-talmid'] = ('תלמיד חכם', svg(GLOW + penguin('closed', left='rotate(30 50 106)', right='rotate(-30 150 106)',
    extra='<g transform="translate(100 138)"><path d="M-42 -16l42 8 42-8v34l-42 8-42-8z" fill="#8C3B1F"/><path d="M-38 -12l38 7v30l-38-7z" fill="#F6EEDC"/><path d="M38 -12l-38 7v30l38-7z" fill="#F6EEDC"/></g>' + stars([(40, 30, 0), (160, 30, .5)]) + label('תלמיד חכם', 192, 27))))
V['vip-thanks'] = ('תודה על הלייקים', svg(GLOW + penguin('hearts', left='rotate(25 50 106)', right='rotate(-25 150 106)', extra=HEART + CHECK % (156, 46, '') + label('תודה!', 194, 30))))

os.makedirs(OUT, exist_ok=True)
for f in os.listdir(OUT):
    if f.endswith('.svg'): os.remove(os.path.join(OUT, f))
total = 0
for sid, (name, body) in list(S.items()) + list(V.items()):
    with open(os.path.join(OUT, sid + '.svg'), 'w', encoding='utf-8') as fh: fh.write(body)
    total += len(body.encode())
js = '/* Ping\'s sticker pack (made by scripts/make-stickers.py): only the name goes over Bluetooth. */\nwindow.T.STICKERS = ' + repr([[k, v[0]] for k, v in S.items()]).replace("'", '"') + ';\n/* Only for whoever has the blue check. */\nwindow.T.VIP_STICKERS = ' + repr([[k, v[0]] for k, v in V.items()]).replace("'", '"') + ';\n'
with open(os.path.join(os.path.dirname(__file__), '..', 'www', 'js', 'ui', 'sticker-list.js'), 'w', encoding='utf-8') as fh: fh.write(js)
print(len(S) + len(V), 'stickers,', total // 1024, 'KB')
