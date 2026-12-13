---
name: build
description: Make a tdcore test build for the user to try in Minecraft - bump the mod version, build, run every game test with and without the compat mods, check the jar's version, package the jar with Ars Nouveau/Create/Curios/GeckoLib and the player docs into tdcore-builds/<version> plus a zip, and give the scp command to copy it to Windows. Use when the user asks for a new build, a test build, a release, a jar, or "something to test".
---

# Build a tdcore test build

The repo is `tdcore/` (this skill lives in `tdcore/.claude/skills/build/`). Builds go to `../tdcore-builds/`, next
to the repo, outside git. The user tests on a Windows machine and copies the zip over with scp.

## 1. Pick the version

The version lives in one place: `mod_version` in `gradle.properties`. The build copies it into
`neoforge.mods.toml` (the version Minecraft shows) and the jar name, so never edit those by hand.

- If the user named a version, use it.
- Otherwise bump the **patch** number (0.3.2 → 0.3.3). Bump the **minor** (0.3.x → 0.4.0) only when a milestone is
  finished; ask if unsure.
- A version that already has a folder in `../tdcore-builds/` was handed out: always bump past it.

Also update the version line in `docs/README.md` ("It describes version **x.y.z**").

## 2. Build

```bash
cd tdcore && ./gradlew clean build --console=plain 2>&1 | grep -E "warning|error|BUILD"
```

Fix any compile warning or error before going on.

## 3. Run every game test, both ways

```bash
./gradlew runGameTestServer --console=plain 2>&1 | grep -E "required tests|failed at"
./gradlew runGameTestServer -PnoCompat --console=plain 2>&1 | grep -E "required tests|failed at"
```

Both must print `All N required tests passed`. The second run has no Ars Nouveau or Create, and proves tdcore alone
still loads. If a test fails, stop and fix it (or tell the user) before packaging; don't ship a failing build. If a
failure looks random, rerun it a few times and say so in the report instead of hiding it.

## 4. Write release notes and package

Write 3–8 short player-facing lines about what changed since the last build (look at `git log` and the previous
`../tdcore-builds/*/README.txt`) into a temp file in your scratchpad, then:

```bash
.claude/skills/build/package.sh <notes-file>
```

The script refuses to package if the jar's `neoforge.mods.toml` version doesn't match `gradle.properties`, or if a
compat jar is missing from the Gradle cache. It produces:

- `../tdcore-builds/<version>/mods/`: tdcore plus the exact Ars Nouveau, GeckoLib, Curios and Create jars the tests
  ran with,
- `../tdcore-builds/<version>/docs/`: the player guide,
- `../tdcore-builds/<version>/README.txt`: versions, notes, what each jar is for,
- `../tdcore-builds/tdcore-<version>.zip`.

## 5. Report

Tell the user:

- the version and that Minecraft's Mods list will show it,
- test results for both runs (counts, and any flaky rerun),
- the zip path and the command to copy it from their Windows PowerShell, using this machine's LAN IP and user:

  ```bash
  echo "scp $(whoami)@$(hostname -I | awk '{print $1}'):<zip path> \$HOME\\Downloads\\"
  ```

- what to try in game for the changes in this build.

Don't commit or push unless the user asks. When they do, the version bump goes in the same commit.
