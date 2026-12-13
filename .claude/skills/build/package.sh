#!/usr/bin/env bash
# Packages a tdcore test build:
#   ../tdcore-builds/<version>/mods/      tdcore jar + the compat mods the tests run with
#   ../tdcore-builds/<version>/docs/      player guide
#   ../tdcore-builds/<version>/README.txt what's inside, what's new
#   ../tdcore-builds/tdcore-<version>.zip
# Usage: package.sh <notes-file>   (run from anywhere; the jar must already be built)
set -euo pipefail

REPO="$(cd "$(dirname "$0")/../../.." && pwd)"
OUT_ROOT="$(dirname "$REPO")/tdcore-builds"
NOTES_FILE="${1:-}"

prop() { grep -E "^$1=" "$REPO/gradle.properties" | head -1 | cut -d= -f2- | tr -d '[:space:]'; }
VERSION="$(prop mod_version)"
MC="$(prop minecraft_version)"
NEO="$(prop neo_version)"
JAR="$REPO/build/libs/tdcore-$VERSION.jar"

[ -f "$JAR" ] || { echo "Missing $JAR: run ./gradlew build first" >&2; exit 1; }
JAR_VERSION="$(unzip -p "$JAR" META-INF/neoforge.mods.toml | grep -E '^version *=' | head -1 | sed -E 's/.*"(.*)".*/\1/')"
[ "$JAR_VERSION" = "$VERSION" ] || { echo "Jar says version $JAR_VERSION, gradle.properties says $VERSION" >&2; exit 1; }

# Compat jars: the exact versions build.gradle puts in dev/test runs, from the Gradle cache.
CACHE="$HOME/.gradle/caches/modules-2/files-2.1"
find_jar() { # group artifact version
    find "$CACHE/$1/$2/$3" -name "$2-$3.jar" 2>/dev/null | head -1
}
declare -A COMPAT=(
    [ars_nouveau]="com.hollingsworth.ars_nouveau ars_nouveau-1.21.1 $(prop ars_version)"
    [geckolib]="software.bernie.geckolib geckolib-neoforge-1.21.1 $(prop geckolib_version)"
    [curios]="top.theillusivec4.curios curios-neoforge $(prop curios_version)"
    [create]="com.simibubi.create create-1.21.1 $(prop create_version)"
)

DIR="$OUT_ROOT/$VERSION"
rm -rf "$DIR" && mkdir -p "$DIR/mods"
cp "$JAR" "$DIR/mods/"
for name in ars_nouveau geckolib curios create; do
    read -r group artifact version <<< "${COMPAT[$name]}"
    found="$(find_jar "$group" "$artifact" "$version")"
    [ -n "$found" ] || { echo "Missing $name $version in the Gradle cache: run ./gradlew runGameTestServer once" >&2; exit 1; }
    cp "$found" "$DIR/mods/"
done
cp -r "$REPO/docs" "$DIR/docs"

{
    echo "tdcore $VERSION - test build"
    echo "Minecraft $MC, NeoForge $NEO or newer (older NeoForge will refuse to load Curios)."
    echo
    if [ -n "$NOTES_FILE" ] && [ -f "$NOTES_FILE" ]; then
        echo "What's new:"
        sed 's/^/  /' "$NOTES_FILE"
        echo
    fi
    echo "mods/ holds everything for a full test. Copy all of it into your instance's mods folder."
    for f in "$DIR"/mods/*.jar; do
        b="$(basename "$f")"
        case "$b" in
            tdcore-*) role="the mod (required)" ;;
            ars_nouveau-*) role="optional: Apprentice Mage" ;;
            geckolib-*|curios-*) role="needed by Ars Nouveau" ;;
            create-*) role="optional: Engineer and Turret" ;;
            *) role="" ;;
        esac
        printf '  %-42s %s\n' "$b" "$role"
    done
    echo
    echo "Without Ars Nouveau and Create, tdcore still runs: the Mage, Engineer and Turret just don't exist."
    echo "Player guide: docs/README.md (in this folder)."
} > "$DIR/README.txt"

rm -f "$OUT_ROOT/tdcore-$VERSION.zip"
(cd "$OUT_ROOT" && python3 -I -c "import shutil, sys; shutil.make_archive('tdcore-' + sys.argv[1], 'zip', '.', sys.argv[1])" "$VERSION")

echo "Packaged $OUT_ROOT/tdcore-$VERSION.zip"
ls -1 "$DIR/mods"
