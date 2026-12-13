"""Left-clicks screen pixel (x, y): python3 click.py <x> <y> [display]. Coordinates are in the screenshot."""
import ctypes, sys, time

display = (':' + (sys.argv[3] if len(sys.argv) > 3 else '99')).encode()
x11 = ctypes.cdll.LoadLibrary('libX11.so.6')
xt = ctypes.cdll.LoadLibrary('libXtst.so.6')
x11.XOpenDisplay.restype = ctypes.c_void_p
d = ctypes.c_void_p(x11.XOpenDisplay(display))
xt.XTestFakeMotionEvent(d, -1, int(sys.argv[1]), int(sys.argv[2]), 0); x11.XFlush(d); time.sleep(0.2)
xt.XTestFakeButtonEvent(d, 1, True, 0); x11.XFlush(d); time.sleep(0.1)
xt.XTestFakeButtonEvent(d, 1, False, 0); x11.XFlush(d)
x11.XCloseDisplay(d)
