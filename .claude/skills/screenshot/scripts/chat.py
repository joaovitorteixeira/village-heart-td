"""Types chat lines into the game: python3 chat.py [--display N] "/time set noon" "/reload" ...
Each line opens chat with T, types it with fake key events (XTest), and presses Enter. Needs libX11 and libXtst."""
import ctypes, sys, time

args = sys.argv[1:]
display = b':99'
if args[:1] == ['--display']:
    display = (':' + args[1]).encode()
    args = args[2:]
x11 = ctypes.cdll.LoadLibrary('libX11.so.6')
xt = ctypes.cdll.LoadLibrary('libXtst.so.6')
x11.XOpenDisplay.restype = ctypes.c_void_p
x11.XStringToKeysym.restype = ctypes.c_ulong
d = ctypes.c_void_p(x11.XOpenDisplay(display))
if not d.value:
    sys.exit('Cannot open display ' + display.decode())
shift = x11.XKeysymToKeycode(d, ctypes.c_ulong(x11.XStringToKeysym(b'Shift_L')))

# Character -> (keysym, needs shift) for a US layout.
SYMS = {' ': ('space', False), '/': ('slash', False), '-': ('minus', False), '.': ('period', False),
        ',': ('comma', False), '=': ('equal', False), '[': ('bracketleft', False), ']': ('bracketright', False),
        ';': ('semicolon', False), "'": ('apostrophe', False), '\\': ('backslash', False), '`': ('grave', False),
        ':': ('semicolon', True), '"': ('apostrophe', True), '_': ('minus', True), '+': ('equal', True),
        '{': ('bracketleft', True), '}': ('bracketright', True), '|': ('backslash', True), '~': ('grave', True),
        '<': ('comma', True), '>': ('period', True), '?': ('slash', True), '!': ('1', True), '@': ('2', True),
        '#': ('3', True), '$': ('4', True), '%': ('5', True), '^': ('6', True), '&': ('7', True), '*': ('8', True),
        '(': ('9', True), ')': ('0', True)}

def key(sym, shifted=False):
    code = x11.XKeysymToKeycode(d, ctypes.c_ulong(x11.XStringToKeysym(sym.encode())))
    if shifted:
        xt.XTestFakeKeyEvent(d, shift, True, 0)
    xt.XTestFakeKeyEvent(d, code, True, 0); x11.XFlush(d); time.sleep(0.03)
    xt.XTestFakeKeyEvent(d, code, False, 0)
    if shifted:
        xt.XTestFakeKeyEvent(d, shift, False, 0)
    x11.XFlush(d); time.sleep(0.03)

for line in args:
    key('t'); time.sleep(0.5)
    for ch in line:
        if ch in SYMS:
            key(*SYMS[ch])
        elif ch.isalpha():
            key(ch.lower(), ch.isupper())
        else:
            key(ch)
    time.sleep(0.2); key('Return'); time.sleep(0.5)
x11.XCloseDisplay(d)
