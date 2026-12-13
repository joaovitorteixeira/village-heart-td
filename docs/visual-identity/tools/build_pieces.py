"""Chalk, standard, portal, emblem, UI frame and slot, built from vanilla textures with Village Heart details."""
import json
import math
import sys

import os
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import png  # noqa: E402

# Usage: python3 build_pieces.py <minecraft-1.21.1-client.jar> <output folder>
# Vanilla textures are read straight from the jar, so no Mojang art is kept in this repository.
JAR = zipfile.ZipFile(sys.argv[1])
OUT = sys.argv[2]
os.makedirs(OUT, exist_ok=True)


def _vanilla(name):
    return png.read(JAR.read('assets/minecraft/textures/' + name + '.png'))
T = lambda n: [list(r) for r in _vanilla(n)]  # noqa: E731


def hexc(c, a=255):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def lum(p):
    return (0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]) / 255


def mix(p, q, t):
    return tuple(int(p[i] * (1 - t) + q[i] * t) for i in range(3)) + (255,)


def ramp(colors, gain=1.15):
    cs = [hexc(c) for c in colors]
    return lambda p: cs[int(min(0.999, lum(p) * gain) * len(cs))][:3] + (p[3],)


VIOLET = ramp(['#4B2391', '#7B3FE4', '#A57BFF', '#E4D4FF'])
CYAN = ramp(['#1B6E6A', '#2BB5A8', '#3FE0D0', '#C9FFF8'])
CLEAR = (0, 0, 0, 0)


def blank(w, h):
    return [[CLEAR] * w for _ in range(h)]


S = {}

# ---- Chalk: the vanilla stick's middle, recoloured with vanilla calcite, a cyan worn tip and dust. ----
stick, calcite = T('item/stick'), T('block/calcite')
chalk = blank(16, 16)
for y in range(16):
    for x in range(16):
        p = stick[y][x]
        if p[3] and 5 <= y <= 12:
            c = calcite[y][x]
            shade = 0.8 + 0.45 * lum(p)
            chalk[y][x] = tuple(min(255, int(v * shade)) for v in c[:3]) + (255,)
            if y <= 6:
                chalk[y][x] = CYAN(p)
S['chalk'] = chalk

# ---- Standard: an upright pole in the stick's colours, a violet cloth from the vanilla banner base, a heart. ----
banner = T('entity/banner/base')
wood = sorted({stick[y][x] for y in range(16) for x in range(16) if stick[y][x][3]}, key=lum)
light, mid, dark = wood[-1], wood[len(wood) // 2], wood[0]
gold = [p for p in T('item/gold_nugget')[6] if p[3]]
std = blank(16, 16)
for y in range(1, 16):
    std[y][3], std[y][4] = mid, (light if y % 3 else dark)
for x in range(3, 14):
    std[2][x] = dark if x in (3, 13) else mid
std[0][3] = std[0][4] = std[1][3] = std[1][4] = hexc('#E3B341')
std[0][4] = hexc('#FFE08A')
std[2][13] = hexc('#B8862B')
for y in range(3, 13):
    for x in range(6, 14):
        if y == 12 and x in (9, 10):
            continue  # swallowtail
        if y == 11 and x in (9, 10) and False:
            continue
        cloth = banner[1 + (y - 3) * 3][1 + (x - 6) * 2]
        std[y][x] = ramp(['#2A1650', '#4B2391', '#7B3FE4', '#A57BFF'], 0.6)(cloth)
    std[y][6] = hexc('#B8862B')  # gold hem on the pole side
mini = ['.R.R.', 'RhRRR', 'RRRRr', '.RRr.', '..r..']
cols = {'R': '#E2445C', 'h': '#FF8FA3', 'r': '#8E1E3A'}
for j, row in enumerate(mini):
    for i, ch in enumerate(row):
        if ch != '.':
            std[5 + j][8 + i] = hexc(cols[ch])
S['standard'] = std


# ---- Sceptre: the vanilla stick recoloured with the vanilla gold nugget's own colours, a reliquary head. ----
nug = sorted({p for row in T('item/gold_nugget') for p in row if p[3]}, key=lum)
GOLDV = lambda p: nug[min(len(nug) - 1, int(lum(p) * 1.4 * len(nug)))]  # noqa: E731
sc = blank(16, 16)
for y in range(16):
    for x in range(16):
        if stick[y][x][3]:
            sc[y][x] = GOLDV(stick[y][x])
# The orb sits on the stick's own axis (x + y = 16), so the sceptre stays straight.
orb = ['..vvv..', '.vvvvv.', 'vRRvRRv', 'vRhRRRv', 'vvRRRvv', '.vvRvd.', '..ddd..']
hc = {'R': '#E2445C', 'h': '#FF8FA3', 'v': '#5B2DB0', 'd': '#3E1C7A'}
for j, row in enumerate(orb):
    for i, ch in enumerate(row):
        if ch != '.':
            sc[1 + j][9 + i] = hexc(hc[ch])
        elif j in (0, 6) or i in (0, 6):
            if 1 + j < 16 and sc[1 + j][9 + i][3] and (1 + j) + (9 + i) < 16:
                pass
for y in range(0, 8):
    for x in range(9, 16):
        inside_orb = orb[y - 1][x - 9] != '.' if 1 <= y <= 7 else False
        if not inside_orb and x + y < 18 and y < 5:
            sc[y][x] = CLEAR
S['sceptre'] = sc

# ---- Portal: a jagged arch cut into vanilla crying obsidian, a swirling void inside. ----
obs = T('block/crying_obsidian')
spans = {2: (7, 8), 3: (6, 9), 4: (5, 10), 5: (5, 11), 6: (4, 11), 7: (3, 11), 8: (4, 12), 9: (4, 12),
         10: (3, 12), 11: (3, 12), 12: (4, 12), 13: (3, 12), 14: (3, 13), 15: (2, 13)}
inside = lambda x, y: y in spans and spans[y][0] <= x <= spans[y][1]  # noqa: E731
portal = [[p for p in row] for row in obs]
cx, cy = 7.8, 9.5
for y in range(16):
    for x in range(16):
        if inside(x, y):
            dx, dy = (x - cx) / 4.2, (y - cy) / 6.2
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            edge = not all(inside(x + ox, y + oy) for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge:
                c = '#4B2391'
            elif r > 0.75:
                c = '#2A1650'
            elif r > 0.45:
                c = '#1A0D33'
            else:
                c = '#0B0714'
            if not edge and math.sin(a * 2 + r * 7) > 0.7 and r > 0.2:
                c = '#A57BFF' if r > 0.55 else '#7B3FE4'
            if (x, y) in ((8, 8), (6, 12)):
                c = '#E4D4FF'
            portal[y][x] = hexc(c)
        elif any(inside(x + ox, y + oy) for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            portal[y][x] = mix(portal[y][x], hexc('#05040A'), 0.7)
S['portal'] = portal

# ---- Emblem: 32x32. Gold ring, deepslate disc, violet aura, the vanilla heart at 2x. ----
deep = T('block/polished_deepslate')
cont = T('gui/sprites/hud/heart/container')
cont = [[(42, 22, 80, p[3]) if p[3] and lum(p) < 0.12 else p for p in row] for row in cont]
full = T('gui/sprites/hud/heart/full')
heart = [[full[y][x] if full[y][x][3] else cont[y][x] for x in range(9)] for y in range(9)]
em = blank(32, 32)
for y in range(32):
    for x in range(32):
        r = math.hypot(x - 15.5, y - 15.5)
        if r <= 15.6:
            if r > 14.2:
                em[y][x] = hexc('#6B4A1A')
            elif r > 12.6:
                em[y][x] = hexc('#FFE08A') if (x + y) % 5 == 0 else (hexc('#E3B341') if y < 16 else hexc('#B8862B'))
            elif r > 11.8:
                em[y][x] = hexc('#12141C')
            else:
                base = mix(deep[y % 16][x % 16], hexc('#15122A'), 0.55)
                if r > 9.2:
                    base = mix(base, hexc('#7B3FE4'), 0.45)
                em[y][x] = base
for (gx, gy, c) in [(15, 0, '#3FE0D0'), (15, 29, '#3FE0D0'), (0, 15, '#A57BFF'), (29, 15, '#A57BFF')]:
    for j in range(3):
        for i in range(2 if gx == 15 else 3):
            em[gy + j][gx + i] = hexc(c) if (i, j) != (0, 0) else hexc('#E4D4FF' if c == '#A57BFF' else '#C9FFF8')
for y in range(9):
    for x in range(9):
        p = heart[y][x]
        if p[3]:
            for j in range(2):
                for i in range(2):
                    em[7 + y * 2 + j][7 + x * 2 + i] = p
S['emblem'] = em

# ---- Slot: the vanilla slot, recoloured into the violet steel of the brand. ----
slot = T('gui/sprites/container/slot')
S['slot'] = [[ramp(['#0B0A16', '#1E1838', '#2A1650', '#5A4A8A'], 1.0)(p) if p[3] else p for p in row] for row in slot]

# ---- UI frame: 9-slice, 36x36, slices of 12. Blackstone band, gold trims, amethyst corner gems. ----
bb = T('block/polished_blackstone_bricks')
tiles = T('block/deepslate_tiles')
amy = T('block/amethyst_cluster')
F = blank(36, 36)
for y in range(36):
    for x in range(36):
        d = min(x, y, 35 - x, 35 - y)
        if d == 0:
            c = hexc('#05040A')
        elif d <= 5:
            c = mix(bb[y % 16][x % 16], hexc('#1A1430'), 0.25)
        elif d == 6:
            c = hexc('#E3B341') if (x + y) % 2 else hexc('#B8862B')
        elif d == 7:
            c = hexc('#05040A')
        elif d == 8:
            c = hexc('#2A1650')
        else:
            c = mix(tiles[y % 16][x % 16], hexc('#15122A'), 0.86)
        F[y][x] = c
gem = ['.GGGGG.', 'GyGGGgG', 'GGqxpgG', 'GGpqpgG', 'GGppvgG', 'GgggggG', '.GGGGG.']
gc = {'G': '#E3B341', 'y': '#FFE08A', 'g': '#8A6320', 'q': '#A57BFF', 'x': '#E4D4FF', 'p': '#7B3FE4', 'v': '#4B2391'}
for (ox, oy) in [(0, 0), (29, 0), (0, 29), (29, 29)]:
    for j, row in enumerate(gem):
        for i, ch in enumerate(row):
            if ch != '.':
                F[oy + j][ox + i] = hexc(gc[ch])
png.write(OUT + '/frame.png', F)
png.write(OUT + '/frame_preview.png', F, 8)


def css(p):
    if p[3] == 0:
        return 'transparent'
    if p[3] == 255:
        return '#%02x%02x%02x' % p[:3]
    return 'rgba(%d,%d,%d,%.2f)' % (p[0], p[1], p[2], p[3] / 255)


json.dump({k: {'w': len(v[0]), 'h': len(v), 'px': [css(p) for row in v for p in row]} for k, v in S.items()},
          open(OUT + '/pieces.json', 'w'), separators=(',', ':'))
keys = list(S)
cell = 200
sheet = [[(20, 22, 31, 255)] * (cell * len(keys)) for _ in range(cell)]
for i, k in enumerate(keys):
    v = S[k]
    sc = 180 // max(len(v), len(v[0]))
    for y, row in enumerate(v):
        for x, p in enumerate(row):
            if p[3]:
                for dy in range(sc):
                    for dx in range(sc):
                        sheet[10 + y * sc + dy][i * cell + 10 + x * sc + dx] = p
png.write(OUT + '/pieces_preview.png', sheet)
print(keys)
