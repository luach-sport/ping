"""Draws פינג's icon (an original little penguin calling out, with broadcast waves) in every size Android and the app need.
Run once from the repo root: python3 scripts/make-icons.py  (needs: pip install cairocffi)."""
import math
import os
import cairocffi as cairo

BLUE = (0x1F / 255, 0x4E / 255, 0x8C / 255)
BLUE_D = (0x14 / 255, 0x33 / 255, 0x5E / 255)
NAVY = (0x0F / 255, 0x1E / 255, 0x36 / 255)
WHITE = (1, 1, 1)
CREAM = (0xF6 / 255, 0xEE / 255, 0xDC / 255)
GOLD = (0xE8 / 255, 0xB9 / 255, 0x4A / 255)
GOLD_D = (0xC9 / 255, 0x93 / 255, 0x24 / 255)


def ellipse(cr, cx, cy, rx, ry):
    cr.save(); cr.translate(cx, cy); cr.scale(rx, ry); cr.arc(0, 0, 1, 0, 2 * math.pi); cr.restore()


def rounded(cr, s, round_=False):
    if round_:
        cr.arc(s / 2, s / 2, s / 2, 0, 2 * math.pi)
        return
    r = s * 0.22
    cr.new_sub_path()
    cr.arc(s - r, r, r, -math.pi / 2, 0); cr.arc(s - r, s - r, r, 0, math.pi / 2)
    cr.arc(r, s - r, r, math.pi / 2, math.pi); cr.arc(r, r, r, math.pi, 3 * math.pi / 2)
    cr.close_path()


def penguin(cr, u, mono=None):
    """The penguin in a 100x100 box (u = one unit). mono = one colour for everything (notification icon)."""
    navy, cream, gold, gold_d, flip, eye = (NAVY, CREAM, GOLD, GOLD_D, BLUE_D, WHITE) if mono is None else (mono,) * 6
    cr.save(); cr.translate(42 * u, 60 * u); cr.rotate(math.radians(-8))
    cr.set_source_rgb(*navy); ellipse(cr, 0, 0, 20 * u, 30 * u); cr.fill()
    if mono is None:
        cr.set_source_rgb(*cream); ellipse(cr, 7 * u, 6 * u, 11 * u, 22 * u); cr.fill()
    cr.restore()
    cr.set_source_rgb(*navy); ellipse(cr, 47 * u, 33 * u, 14 * u, 13 * u); cr.fill()
    if mono is None:
        cr.set_source_rgb(*cream); ellipse(cr, 53 * u, 36 * u, 7 * u, 7.5 * u); cr.fill()
        cr.set_source_rgb(*navy); ellipse(cr, 53 * u, 32 * u, 2.4 * u, 2.8 * u); cr.fill()
        cr.set_source_rgb(*eye); ellipse(cr, 53.8 * u, 31.2 * u, 0.8 * u, 0.8 * u); cr.fill()
    else:
        cr.set_operator(cairo.OPERATOR_CLEAR); ellipse(cr, 53 * u, 32 * u, 2.6 * u, 3 * u); cr.fill(); cr.set_operator(cairo.OPERATOR_OVER)
    cr.set_source_rgb(*gold)
    cr.move_to(59 * u, 33 * u); cr.line_to(70 * u, 31 * u); cr.line_to(60 * u, 36 * u); cr.close_path(); cr.fill()
    cr.set_source_rgb(*gold_d)
    cr.move_to(60 * u, 37 * u); cr.line_to(69 * u, 38.5 * u); cr.line_to(59.5 * u, 39.5 * u); cr.close_path(); cr.fill()
    if mono is None:
        cr.set_source_rgb(*flip)
        cr.save(); cr.translate(36 * u, 62 * u); cr.rotate(math.radians(15)); ellipse(cr, 0, 0, 5 * u, 14 * u); cr.fill(); cr.restore()
    cr.set_source_rgb(*gold)
    ellipse(cr, 40 * u, 89 * u, 7 * u, 2.6 * u); cr.fill(); ellipse(cr, 52 * u, 88.5 * u, 6 * u, 2.4 * u); cr.fill()
    cr.set_source_rgb(*gold); cr.set_line_width(3.2 * u if mono is None else 5 * u); cr.set_line_cap(cairo.LINE_CAP_ROUND)
    for r in (7, 13, 19):
        cr.arc(70 * u, 35 * u, r * u, math.radians(-45), math.radians(45)); cr.stroke()


def full_icon(size, round_=False):
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, size, size)
    cr = cairo.Context(surf)
    rounded(cr, size, round_)
    cr.clip()
    g = cairo.LinearGradient(0, 0, 0, size)
    g.add_color_stop_rgb(0, *BLUE); g.add_color_stop_rgb(1, *BLUE_D)
    cr.set_source(g); cr.paint()
    penguin(cr, size / 100)
    return surf


def foreground(size):
    """Adaptive icon layer: 108dp with the art in the middle 66dp."""
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, size, size)
    cr = cairo.Context(surf)
    k = size * 0.70
    cr.translate((size - k) / 2, (size - k) / 2)
    penguin(cr, k / 100)
    return surf


def status(size):
    """Notification icon: white on transparent only."""
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, size, size)
    cr = cairo.Context(surf)
    cr.translate(-size * 0.06, -size * 0.02)
    penguin(cr, size * 1.06 / 100, mono=(1, 1, 1))
    return surf


def save(surf, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    surf.write_to_png(path)


dens = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}
for d, f in dens.items():
    save(full_icon(int(48 * f)), f'android-res/mipmap-{d}/ic_launcher.png')
    save(full_icon(int(48 * f), True), f'android-res/mipmap-{d}/ic_launcher_round.png')
    save(foreground(int(108 * f)), f'android-res/mipmap-{d}/ic_launcher_foreground.png')
    save(status(int(24 * f)), f'android-res/drawable-{d}/ic_stat_ping.png')
save(full_icon(192), 'www/icon.png')
save(full_icon(512), 'www/icon-512.png')
print('icons done')
