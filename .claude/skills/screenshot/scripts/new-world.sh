#!/usr/bin/env bash
# Creates run/saves/<name>: a copy of the game test world (flat, already upgraded to this mod version) plus the
# "look" datapack from the skill template. Run ./gradlew runGameTestServer once first so the test world exists.
# Overwrites an existing save of the same name.
set -euo pipefail
NAME="${1:?usage: new-world.sh <world-name>}"
SKILL="$(cd "$(dirname "$0")/.." && pwd)"
REPO="$(cd "$SKILL/../../.." && pwd)"
SRC="$REPO/run/gametestserver/gametestworld"
W="$REPO/run/saves/$NAME"
[ -d "$SRC" ] || { echo "No $SRC: run ./gradlew runGameTestServer once first" >&2; exit 1; }
rm -rf "$W"
mkdir -p "$REPO/run/saves"
cp -r "$SRC" "$W"
rm -f "$W/session.lock"
rm -rf "$W/playerdata/"*
P="$W/datapacks/look"
mkdir -p "$P/data/look/function" "$P/data/minecraft/tags/function"
echo '{"pack":{"pack_format":48,"description":"look"}}' > "$P/pack.mcmeta"
echo '{"values":["look:tick"]}' > "$P/data/minecraft/tags/function/tick.json"
cp "$SKILL/template/function/"*.mcfunction "$P/data/look/function/"
echo "$P/data/look/function"
