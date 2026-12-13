#!/usr/bin/env bash
# Launches the dev client straight into run/saves/<world> on display :<n>, waits until the player has joined,
# and prints the pid of the Gradle launcher process (killing it ends the game). The log goes to <log>.
set -euo pipefail
WORLD="${1:?usage: client.sh <world> <log-file> [display]}"
LOG="${2:?usage: client.sh <world> <log-file> [display]}"
DISPLAY_NUM="${3:-99}"
REPO="$(cd "$(dirname "$0")/../../../.." && pwd)"
cd "$REPO"
DISPLAY=":$DISPLAY_NUM" nohup ./gradlew runClient -PquickPlay="$WORLD" --console=plain > "$LOG" 2>&1 &
PID=$!
HERE="$(cd "$(dirname "$0")" && pwd)"
for i in $(seq 1 200); do
  # The game test world can carry a newer version stamp (an older 1.21.11 port), which opens a "Downgrading a
  # world" prompt. After 2 minutes without joining, click its "I know what I'm doing!" button once; on any other
  # screen that click does nothing.
  if [ "$i" = 60 ]; then python3 "$HERE/click.py" 798 411 "$DISPLAY_NUM"; fi
  if grep -q "joined the game" "$LOG"; then echo "$PID"; exit 0; fi
  if grep -qE "BUILD FAILED|Exception in thread \"main\"|Crash report saved" "$LOG"; then
    echo "Client failed to start, see $LOG" >&2; exit 1
  fi
  python3 -c "import time; time.sleep(2)"
done
echo "Timed out waiting for the world to load, see $LOG (a confirm screen may be open: take a screenshot)" >&2
exit 1
