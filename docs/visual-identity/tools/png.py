"""Tiny PNG reader/writer (no Pillow). Pixels are (r, g, b, a) tuples, rows top to bottom."""
import struct
import zlib


def read(path):
    """Reads a PNG from a file path or from its raw bytes."""
    data = path if isinstance(path, bytes) else open(path, 'rb').read()
    path = '<bytes>' if isinstance(path, bytes) else path
    assert data[:8] == b'\x89PNG\r\n\x1a\n'
    pos = 8
    idat = b''
    palette, trns = None, None
    while pos < len(data):
        length, kind = struct.unpack('>I4s', data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if kind == b'IHDR':
            w, h, depth, ctype, _, _, interlace = struct.unpack('>IIBBBBB', body)
            assert interlace == 0 and (depth == 8 or ctype in (0, 3)), (path, depth, interlace)
        elif kind == b'PLTE':
            palette = [tuple(body[i:i + 3]) for i in range(0, len(body), 3)]
        elif kind == b'tRNS':
            trns = body
        elif kind == b'IDAT':
            idat += body
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    raw = zlib.decompress(idat)
    stride = (w * channels * depth + 7) // 8
    bpp = max(1, channels * depth // 8)
    rows, prev, i = [], bytearray(stride), 0
    for _ in range(h):
        f = raw[i]
        line = bytearray(raw[i + 1:i + 1 + stride])
        i += 1 + stride
        for x in range(stride):
            a = line[x - bpp] if x >= bpp else 0
            b = prev[x]
            c = prev[x - bpp] if x >= bpp else 0
            if f == 1:
                line[x] = (line[x] + a) & 255
            elif f == 2:
                line[x] = (line[x] + b) & 255
            elif f == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                line[x] = (line[x] + pr) & 255
        rows.append(line if depth == 8 else bytearray((line[(x * depth) // 8] >> (8 - depth - (x * depth) % 8)) & ((1 << depth) - 1) for x in range(w)))
        prev = line
    px = []
    for line in rows:
        row = []
        for x in range(w):
            v = line[x * channels:(x + 1) * channels]
            if ctype == 6:
                row.append(tuple(v))
            elif ctype == 2:
                row.append((v[0], v[1], v[2], 255))
            elif ctype == 4:
                row.append((v[0], v[0], v[0], v[1]))
            elif ctype == 0:
                row.append((v[0], v[0], v[0], 255))
            else:
                r, g, b = palette[v[0]]
                a = trns[v[0]] if trns and v[0] < len(trns) else 255
                row.append((r, g, b, a))
        px.append(row)
    return px


def write(path, px, scale=1):
    h, w = len(px), len(px[0])
    raw = b''
    for row in px:
        line = b''.join(bytes(p) * scale for p in row)
        raw += (b'\x00' + line) * scale

    def chunk(kind, body):
        return struct.pack('>I', len(body)) + kind + body + struct.pack('>I', zlib.crc32(kind + body) & 0xffffffff)

    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n')
        f.write(chunk(b'IHDR', struct.pack('>IIBBBBB', w * scale, h * scale, 8, 6, 0, 0, 0)))
        f.write(chunk(b'IDAT', zlib.compress(raw)))
        f.write(chunk(b'IEND', b''))
