#!/usr/bin/env bash
# Starts a virtual X display (:99 by default) for the Minecraft client. No root needed: on first use the
# Debian xvfb package is downloaded and unpacked into ~/.cache/tdcore-xvfb. Prints the Xvfb pid.
set -euo pipefail
DISPLAY_NUM="${1:-99}"
CACHE="$HOME/.cache/tdcore-xvfb"
BIN="$CACHE/root/usr/bin/Xvfb"
if [ ! -x "$BIN" ]; then
  mkdir -p "$CACHE" && cd "$CACHE"
  apt-get download xvfb >/dev/null
  dpkg -x xvfb_*.deb root
fi
if [ -e "/tmp/.X11-unix/X$DISPLAY_NUM" ]; then
  echo "Display :$DISPLAY_NUM already exists (another Xvfb?). Pick another number or stop that one by its pid." >&2
  exit 1
fi
nohup "$BIN" ":$DISPLAY_NUM" -screen 0 1280x720x24 -nolisten tcp > "$CACHE/xvfb-$DISPLAY_NUM.log" 2>&1 &
echo $!
