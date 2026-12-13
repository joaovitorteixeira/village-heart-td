"""Vanilla sprites plus small Village Heart details on top. Writes sprites.json and a preview sheet."""
import json
import sys

import os
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import png  # noqa: E402

# Usage: python3 build_sprites.py <minecraft-1.21.1-client.jar> <output folder>
# Vanilla textures are read straight from the jar, so no Mojang art is kept in this repository.
JAR = zipfile.ZipFile(sys.argv[1])
OUT = sys.argv[2]
os.makedirs(OUT, exist_ok=True)


def _vanilla(name):
    return png.read(JAR.read('assets/minecraft/textures/' + name + '.png'))


def load(name):
    return [list(r) for r in _vanilla(name)]


def hexc(c):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def lum(p):
    return (0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]) / 255


def ramp(colors):
    cs = [hexc(c) for c in colors]

    def f(p):
        t = min(0.999, lum(p) * 1.15)
        return cs[int(t * len(cs))][:3] + (p[3],)
    return f


VIOLET = ramp(['#4B2391', '#7B3FE4', '#A57BFF', '#E4D4FF'])
CYAN = ramp(['#1B6E6A', '#2BB5A8', '#3FE0D0', '#C9FFF8'])
GOLD = ramp(['#8A6320', '#B8862B', '#E3B341', '#FFE08A'])


def recolor(px, fn, where):
    for y, row in enumerate(px):
        for x, p in enumerate(row):
            if p[3] > 0 and where(x, y):
                row[x] = fn(p)
    return px


def put(px, x, y, color):
    px[y][x] = hexc(color)
    return px


def over(base, top):
    out = [list(r) for r in base]
    for y, row in enumerate(top):
        for x, p in enumerate(row):
            if p[3] > 0:
                out[y][x] = p
    return out


S = {}

# Hearts: the vanilla container with a violet outline instead of black; vanilla fill on top.
container = load('gui/sprites/hud/heart/container')
container = [[(42, 22, 80, p[3]) if p[3] > 0 and lum(p) < 0.12 else p for p in row] for row in container]
S['heart'] = over(container, load('gui/sprites/hud/heart/full'))
S['heartHalf'] = over(container, load('gui/sprites/hud/heart/half'))
S['heartEmpty'] = container

# Arrow: violet fletching.
S['arrow'] = recolor(load('item/arrow'), VIOLET, lambda x, y: x <= 5 and y >= 11)
S['arrowDim'] = [[(42, 22, 80, 255) if p[3] > 0 else p for p in row] for row in load('item/arrow')]

# Bow: the string glows violet.
S['bow'] = recolor(load('item/bow'), ramp(['#A57BFF', '#C9A6FF', '#E4D4FF']), lambda x, y: x + y in (16, 17) and 5 <= x <= 13 and y >= 4)

# Sword: a violet gem in the pommel.
S['sword'] = put(load('item/iron_sword'), 1, 14, '#A57BFF')

# Feather: a gold quill.
S['feather'] = recolor(load('item/feather'), GOLD, lambda x, y: y >= 13 and x <= 4)

# Chestplate: a gold and violet rune in the middle.
cp = load('item/iron_chestplate')
for (x, y, c) in [(7, 6, '#E3B341'), (8, 6, '#E3B341'), (7, 7, '#7B3FE4'), (8, 7, '#A57BFF'), (7, 8, '#B8862B'), (8, 8, '#B8862B')]:
    put(cp, x, y, c)
S['chest'] = cp

# Boots: cyan energy cuffs.
S['boots'] = recolor(load('item/iron_boots'), CYAN, lambda x, y: y <= 4)

# Ingot: a gold rune mark.
S['ingot'] = put(put(load('item/iron_ingot'), 8, 7, '#E3B341'), 7, 8, '#B8862B')

# Amethyst: one gold spark.
S['shard'] = put(load('item/amethyst_shard'), 12, 3, '#FFE08A')

# Zombie: the face of the vanilla skin, eyes glowing violet.
skin = load('entity/zombie/zombie')
face = [row[8:16] for row in skin[8:16]]
eyes = sorted(((lum(face[4][x]), x) for x in range(8)))[:4]
for _, x in eyes:
    face[4][x] = hexc('#A57BFF')
S['zombie'] = face

# Batons: vanilla rods, details only at the tip and the grip.
rod = load('item/breeze_rod')
recolor(rod, VIOLET, lambda x, y: y <= 2)
recolor(rod, GOLD, lambda x, y: y == 8)
S['baton'] = rod
stick = load('item/stick')
recolor(stick, CYAN, lambda x, y: y <= 3)
S['marker'] = stick

# XP bar: vanilla background with the vanilla progress over the first 60%.
bg = load('gui/sprites/hud/experience_bar_background')
prog = load('gui/sprites/hud/experience_bar_progress')
cut = int(len(bg[0]) * 0.6)
S['xp'] = [[(prog[y][x] if x < cut and prog[y][x][3] > 0 else bg[y][x]) for x in range(len(bg[0]))] for y in range(len(bg))]


def css(p):
    if p[3] == 0:
        return 'transparent'
    if p[3] == 255:
        return '#%02x%02x%02x' % p[:3]
    return 'rgba(%d,%d,%d,%.2f)' % (p[0], p[1], p[2], p[3] / 255)


out = {k: {'w': len(v[0]), 'h': len(v), 'px': [css(p) for row in v for p in row]} for k, v in S.items()}
json.dump(out, open(OUT + '/sprites.json', 'w'), separators=(',', ':'))

# Preview sheet for checking by eye: each sprite at 10x on a dark tile.
tiles = [k for k in S if k != 'xp']
cell = 180
sheet = [[(20, 22, 31, 255)] * (cell * 6) for _ in range(cell * ((len(tiles) + 5) // 6) + 80)]
for i, k in enumerate(tiles):
    v = S[k]
    sc = 160 // max(len(v), len(v[0]))
    ox, oy = (i % 6) * cell + 10, (i // 6) * cell + 10
    for y, row in enumerate(v):
        for x, p in enumerate(row):
            if p[3] > 0:
                for dy in range(sc):
                    for dx in range(sc):
                        sheet[oy + y * sc + dy][ox + x * sc + dx] = p
xp = S['xp']
oy = len(sheet) - 70
for y, row in enumerate(xp):
    for x, p in enumerate(row):
        if p[3] > 0:
            for dy in range(10):
                for dx in range(5):
                    if 10 + x * 5 + dx < len(sheet[0]):
                        sheet[oy + y * 10 + dy][10 + x * 5 + dx] = p
png.write(OUT + '/preview.png', sheet)
print(', '.join(tiles), '+ xp', len(json.dumps(out)) // 1024, 'KB')
