"""Lite's icon: the regular icon with a gold band that says "לייט". Run once: python3 lite/build/icons.py (needs pillow)."""
import os
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
ROOT = os.path.join(HERE, '..')


def icon(size):
    big = Image.open(os.path.join(ROOT, 'www', 'icon-512.png')).convert('RGBA')
    band = Image.new('RGBA', big.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(band)
    d.rectangle((0, 366, 512, 512), fill=(0xE8, 0xB9, 0x4A, 255))
    f = ImageFont.truetype(os.path.join(HERE, 'web', 'fonts', 'Rubik-700.ttf'), 132, layout_engine=ImageFont.Layout.BASIC)
    d.text((256, 436), 'לייט'[::-1], font=f, fill=(0x14, 0x33, 0x5E, 255), anchor='mm')
    out = Image.composite(band, big, band.getchannel('A'))
    out.putalpha(big.getchannel('A'))  # keep the round corners
    return out.resize((size, size), Image.LANCZOS)


for name, k in {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3}.items():
    folder = os.path.join(HERE, 'apk', 'res', 'mipmap-' + name)
    os.makedirs(folder, exist_ok=True)
    icon(int(48 * k)).save(os.path.join(folder, 'ic_launcher.png'))
icon(192).save(os.path.join(HERE, 'web', 'icon.png'))
icon(512).save(os.path.join(HERE, 'web', 'icon-512.png'))
print('icons done')
