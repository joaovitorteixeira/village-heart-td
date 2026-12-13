"""Screenshot of an X display as PNG: python3 shot.py <out.png> [display]. Uses xwd, no other dependency."""
import struct, subprocess, sys, zlib

out = sys.argv[1]
display = ':' + (sys.argv[2] if len(sys.argv) > 2 else '99')
data = subprocess.run(['xwd', '-root', '-silent', '-display', display], capture_output=True, check=True).stdout
h = struct.unpack('>25I', data[:100])
header_size, width, height = h[0], h[4], h[5]
bits_per_pixel, bytes_per_line, ncolors = h[11], h[12], h[19]
step = bits_per_pixel // 8          # 24-bit Xvfb packs 3 bytes per pixel; 32-bit has 4
off = header_size + ncolors * 12
rows = []
for y in range(height):
    line = data[off + y * bytes_per_line: off + y * bytes_per_line + width * step]  # rows are padded: use bytes_per_line
    row = bytearray(b'\x00')
    for x in range(width):
        b, g, r = line[x * step], line[x * step + 1], line[x * step + 2]  # pixels are BGR
        row += bytes((r, g, b))
    rows.append(bytes(row))

def chunk(t, d):
    return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)

png = (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 2, 0, 0, 0))
       + chunk(b'IDAT', zlib.compress(b''.join(rows), 6)) + chunk(b'IEND', b''))
open(out, 'wb').write(png)
