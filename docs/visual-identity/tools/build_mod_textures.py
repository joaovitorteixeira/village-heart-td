"""Draws the Village Heart textures that ship inside the mod, from scratch, using only the brand palette.

Nothing here reads a vanilla texture, so the output can live in the repository and the jar.
Usage: python3 build_mod_textures.py <repo root>
"""
import json
import math
import os
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import png  # noqa: E402

ROOT = sys.argv[1]
ASSETS = ROOT + '/src/main/resources/assets/tdcore/textures/'
HERE = os.path.dirname(os.path.abspath(__file__))
CLEAR = (0, 0, 0, 0)


def hexc(c):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def blank(w, h, c=CLEAR):
    return [[c] * w for _ in range(h)]


def noise(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return (n ^ (n >> 16)) / 0xFFFFFFFF


def save(px, path, mcmeta=None):
    full = ASSETS + path + '.png'
    os.makedirs(os.path.dirname(full), exist_ok=True)
    png.write(full, px)
    if mcmeta:
        json.dump(mcmeta, open(full + '.mcmeta', 'w'), indent=2)


# ---- Blocks drawn earlier by hand (docs/visual-identity/textures) ----
for name in ['heart_core', 'barracks_board', 'turret']:
    os.makedirs(ASSETS + 'block', exist_ok=True)
    shutil.copy(HERE + '/../textures/%s.png' % name, ASSETS + 'block/%s.png' % name)

# ---- Spawn Portal: a rough dark-stone arch around a swirling violet void ----
portal = blank(16, 16)
STONE = [hexc(c) for c in ['#0B0A16', '#15122A', '#1E1838', '#2A2244']]
VOID = [hexc(c) for c in ['#0B0714', '#1A0D33', '#2A1650', '#4B2391']]
for y in range(16):
    for x in range(16):
        portal[y][x] = STONE[int(noise(x, y, 3) * 3.99)]
for y in range(3, 16):
    for x in range(3, 13):
        cx, cy = 7.5, 9.0
        inside = (y >= 7 and 4 <= x <= 11) or (math.hypot(x - cx, (y - 7) * 1.1) <= 4.3 and y < 7)
        if not inside or (y == 15):
            continue
        r = math.hypot(x - cx, y - cy) / 7
        a = math.atan2(y - cy, x - cx)
        swirl = math.sin(a * 2 + r * 9)
        edge = abs(x - cx) > 3.2 or y < 5
        c = VOID[3] if edge else VOID[2] if swirl > 0.55 else VOID[1] if swirl > -0.2 else VOID[0]
        portal[y][x] = c
for (x, y) in [(6, 8), (9, 11)]:
    portal[y][x] = hexc('#E4D4FF')
for x in range(2, 14):
    portal[15][x] = hexc('#3A2E5C') if noise(x, 1, 9) > 0.4 else STONE[2]
save(portal, 'block/spawn_portal')

# ---- Portal rift: an animated swirling tear, drawn by the Spawn Portal renderer (16 frames, stretched to an oval) ----
RIFT_N, RIFT_FRAMES = 32, 16
VOIDC = [hexc(c) for c in ['#07060E', '#15122A', '#2A1650', '#4B2391', '#7B3FE4']]
RIMC = [hexc(c) for c in ['#7B3FE4', '#A57BFF', '#C9A6FF', '#E4D4FF']]
rift = []
for f in range(RIFT_FRAMES):
    ph = 2 * math.pi * f / RIFT_FRAMES
    fr_ = blank(RIFT_N, RIFT_N)
    c0 = (RIFT_N - 1) / 2
    for y in range(RIFT_N):
        for x in range(RIFT_N):
            dx, dy = (x - c0) / (RIFT_N / 2), (y - c0) / (RIFT_N / 2)
            d = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            edge = 0.97 - 0.07 * (0.5 + 0.5 * math.sin(7 * a + ph * 2)) - 0.04 * (0.5 + 0.5 * math.sin(13 * a - ph * 3))
            if d > edge:
                continue
            if d > edge - 0.11:
                k = int((0.5 + 0.5 * math.sin(5 * a - ph * 2)) * 3.99)
                fr_[y][x] = RIMC[k]
                continue
            sw = math.sin(3 * a + 9 * d - ph)
            if d < 0.22:
                c = VOIDC[0]
            elif sw > 0.6:
                c = VOIDC[3] if d > 0.5 else VOIDC[2]
            elif sw > 0.0:
                c = VOIDC[2] if d > 0.4 else VOIDC[1]
            elif sw > -0.5:
                c = VOIDC[1]
            else:
                c = VOIDC[0]
            fr_[y][x] = c
    # Sparks drawn inward along three spiral arms.
    for arm in range(3):
        t = ((f / RIFT_FRAMES) + arm / 3) % 1.0
        r = 0.85 * (1 - t) + 0.1
        a = arm * 2 * math.pi / 3 + ph + 4 * (1 - t)
        sx, sy = int(round(c0 + math.cos(a) * r * RIFT_N / 2)), int(round(c0 + math.sin(a) * r * RIFT_N / 2))
        if 0 <= sx < RIFT_N and 0 <= sy < RIFT_N and fr_[sy][sx][3]:
            fr_[sy][sx] = hexc('#3FE0D0') if arm != 1 else hexc('#FFE08A')
    rift.extend(fr_)
save(rift, 'block/portal_rift', {'animation': {'frametime': 2, 'interpolate': True}})

# ---- Portal glow: a soft violet halo behind the rift ----
glow = blank(32, 32)
for y in range(32):
    for x in range(32):
        d = math.hypot((x - 15.5) / 16, (y - 15.5) / 16)
        if d < 1:
            al = int(150 * (1 - d) ** 1.6)
            if al > 4:
                glow[y][x] = (123, 63, 228, al)
save(glow, 'block/portal_glow')

# ---- Command Sceptre: a gold shaft with an amethyst orb that holds a small heart ----
sc = blank(16, 16)
SHAFT = [hexc(c) for c in ['#8A6320', '#E3B341', '#FFE08A']]
for y in range(7, 15):
    for k in range(3):
        x = 15 - y + k - 1
        if 0 <= x < 16 and not (y == 14 and k == 2):
            sc[y][x] = SHAFT[k]
sc[14][1] = hexc('#4B2391')
sc[15][1] = hexc('#7B3FE4')
sc[15][2] = hexc('#4B2391')
orb = ['..vvv..', '.vvvvv.', 'vRRvRRv', 'vRhRRRv', 'vvRRRvv', '.vvRvd.', '..ddd..']
OC = {'R': '#E2445C', 'h': '#FF8FA3', 'v': '#5B2DB0', 'd': '#3E1C7A'}
for j, row in enumerate(orb):
    for i, ch in enumerate(row):
        if ch != '.':
            sc[1 + j][7 + i] = hexc(OC[ch])
sc[2][8] = hexc('#A57BFF')
save(sc, 'item/command_sceptre')

# ---- Path Lens: a gold-rimmed magnifying glass over a violet lens with a glowing cyan trail ----
ln = blank(16, 16)
RIM = [hexc(c) for c in ['#8A6320', '#E3B341', '#FFE08A']]
GLASS = [hexc(c) for c in ['#2A1650', '#4B2391', '#5B2DB0']]
cx, cy = 6.0, 6.0
for y in range(16):
    for x in range(16):
        d = math.hypot(x - cx, y - cy)
        if d <= 3.7:
            ln[y][x] = GLASS[2] if (x + y) < 10 else GLASS[1] if (x + y) < 14 else GLASS[0]
        elif d <= 5.2:
            # Lit from the top left: bright rim there, dark at the bottom right.
            light = (cx - x) + (cy - y)
            ln[y][x] = RIM[2] if light > 3 else RIM[1] if light > -3 else RIM[0]
# The trail seen through the lens: a dotted cyan path curving to a small heart.
for (x, y) in [(4, 8), (5, 7), (6, 7), (7, 6)]:
    ln[y][x] = hexc('#3FE0D0')
ln[5][8] = hexc('#E2445C')
ln[4][8] = hexc('#FF8FA3')
ln[5][9] = hexc('#E2445C')
# Glint on the glass.
ln[3][4] = hexc('#E4D4FF')
ln[4][3] = hexc('#A57BFF')
# Handle: a dark wooden grip with a gold collar, toward the bottom right.
HANDLE = [hexc(c) for c in ['#2A1B10', '#5C3A1E', '#8B5A2B']]
for t in range(5):
    x, y = 10 + t, 10 + t
    if x < 16 and y < 16:
        ln[y][x] = HANDLE[1]
        if y + 1 < 16:
            ln[y + 1][x] = HANDLE[0]
        if x + 1 < 16:
            ln[y][x + 1] = HANDLE[2] if t > 0 else RIM[1]
ln[10][10] = RIM[1]
ln[11][10] = RIM[0]
ln[10][11] = RIM[2]
save(ln, 'item/path_lens')
if os.path.exists(ASSETS + 'item/route_chalk.png'):
    os.remove(ASSETS + 'item/route_chalk.png')

# ---- GUI frame: 9-slice, 32x32 with an 8 px border ----
N = 32
fr = blank(N, N, hexc('#15122A'))
OUT, GOLD, GOLDD, VIO, INNER = hexc('#07060E'), hexc('#E3B341'), hexc('#8A6320'), hexc('#7B3FE4'), hexc('#1E1838')
for i in range(N):
    for (x, y) in [(i, 0), (i, N - 1), (0, i), (N - 1, i)]:
        fr[y][x] = OUT
    for (x, y) in [(i, 1), (1, i)]:
        if 1 <= i <= N - 2:
            fr[y][x] = INNER
    for (x, y) in [(i, N - 2), (N - 2, i)]:
        if 1 <= i <= N - 2:
            fr[y][x] = OUT
for i in range(3, N - 3):
    for (x, y) in [(i, 3), (3, i)]:
        fr[y][x] = GOLD
    for (x, y) in [(i, N - 4), (N - 4, i)]:
        fr[y][x] = GOLDD
    for (x, y) in [(i, 5), (5, i), (i, N - 6), (N - 6, i)]:
        if 5 <= i <= N - 6:
            fr[y][x] = VIO
for (cx, cy) in [(3, 3), (N - 4, 3), (3, N - 4), (N - 4, N - 4)]:
    for dy in range(-2, 3):
        for dx in range(-2, 3):
            if abs(dx) + abs(dy) <= 3:
                fr[cy + dy][cx + dx] = GOLD if abs(dx) + abs(dy) == 3 or max(abs(dx), abs(dy)) == 2 else hexc('#A57BFF')
    fr[cy - 1][cx - 1] = hexc('#E4D4FF')
    fr[cy][cx] = hexc('#7B3FE4')
    fr[cy + 1][cx + 1] = hexc('#4B2391')
save(fr, 'gui/sprites/frame', {'gui': {'scaling': {'type': 'nine_slice', 'width': N, 'height': N, 'border': 8}}})

# ---- Bars: an empty track and three fills (heart, monsters, experience), 9-slice 16x5 ----
def bar(cols):
    b = blank(16, 5)
    for x in range(16):
        b[0][x] = hexc(cols[2])
        for y in (1, 2, 3):
            b[y][x] = hexc(cols[1])
        b[4][x] = hexc(cols[0])
        b[1][x] = hexc(cols[3]) if cols[3] else b[1][x]
    return b


meta = {'gui': {'scaling': {'type': 'nine_slice', 'width': 16, 'height': 5, 'border': 1}}}
save(bar(['#07060E', '#0E0C1A', '#07060E', '#1A1630']), 'gui/sprites/bar_track', meta)
save(bar(['#5A1026', '#E2445C', '#8E1E3A', '#FF8FA3']), 'gui/sprites/bar_heart', meta)
save(bar(['#13574F', '#2BB5A8', '#13574F', '#3FE0D0']), 'gui/sprites/bar_monsters', meta)
save(bar(['#6B4A1A', '#E3B341', '#6B4A1A', '#FFE08A']), 'gui/sprites/bar_xp', meta)

# ---- Round seal: a gold coin with a violet centre, 24x24 ----
seal = blank(24, 24)
for y in range(24):
    for x in range(24):
        d = math.hypot(x - 11.5, y - 11.5)
        if d <= 11.5:
            seal[y][x] = OUT if d > 10.7 else GOLD if d > 9.2 else GOLDD if d > 8.4 else hexc('#2A1650') if d > 7.4 else hexc('#4B2391')
for (x, y) in [(5, 5), (6, 4), (4, 6)]:
    seal[y][x] = hexc('#FFE08A')
save(seal, 'gui/sprites/seal')
print('ok')

# ---- Pencil, 9x9: marks the unit's name as editable ----
pen = blank(9, 9)
for i in range(6):
    pen[7 - i][1 + i] = hexc('#E3B341')
    pen[8 - i][1 + i] = hexc('#8A6320')
for (x, y) in [(7, 1), (7, 0), (8, 1)]:
    pen[y][x] = hexc('#FF8FA3')
pen[8][0] = hexc('#2A1650')
save(pen, 'gui/sprites/pencil')

# ---- Guide book item: a violet cover with a gold heart on it ----
gb = blank(16, 16)
for y in range(2, 15):
    for x in range(3, 14):
        gb[y][x] = hexc('#4B2391')
for y in range(2, 15):
    gb[y][3] = hexc('#2A1650')
    gb[y][4] = hexc('#7B3FE4')
    gb[y][13] = hexc('#2A1650')
for x in range(3, 14):
    gb[2][x] = hexc('#2A1650')
    gb[14][x] = hexc('#2A1650')
for x in range(5, 13):
    gb[13][x] = hexc('#F4F2EC')
gb[13][12] = hexc('#D8D5CC')
heart = ['.GG.GG.', 'GRRGRRG', 'GRhRRRG', '.GRRRG.', '..GRG..', '...G...']
for j, row in enumerate(heart):
    for i, c in enumerate(row):
        if c != '.':
            gb[4 + j][6 + i] = hexc({'G': '#E3B341', 'R': '#E2445C', 'h': '#FF8FA3'}[c])
for (x, y) in [(5, 3), (12, 3), (5, 12), (12, 12)]:
    gb[y][x] = hexc('#E3B341')
save(gb, 'item/guide_book')
print('extra ok')
