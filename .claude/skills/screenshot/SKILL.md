---
name: screenshot
description: See tdcore running in the real Minecraft client and check it visually - launch the dev client headless on a virtual display (Xvfb), load a scene world built by a datapack, take PNG screenshots, type chat commands, click buttons, and read game state back from the log. Use to confirm how something looks or behaves in game (models, held items, armor, particles, name tags, HUD, GUIs, projectiles), when the user asks for screenshots, or after a visual change that game tests can't see.
---

# See the game: headless client, screenshots, chat commands

Game tests (`./gradlew runGameTestServer`) prove logic. They can't show what a player sees: renderers, held items,
armor, particles, name tags, the HUD. For that, run the real client on a virtual display and screenshot it.

Everything here runs without root and without a monitor. Scripts live in `.claude/skills/screenshot/scripts/`
(call it `$K` below). Write screenshots and logs to your scratchpad, never into the repo.

## 1. Build a scene world

Scenes are worlds with a small datapack, so every launch is reproducible:

```bash
./gradlew runGameTestServer -PnoCompat   # only once, if run/gametestserver/gametestworld doesn't exist yet
$K/new-world.sh look                      # makes run/saves/look; prints the datapack function folder
```

The world is a copy of the game test world (flat, already upgraded to this mod version), so no create-world
screens. `run/` is gitignored. Then edit the two functions it printed the path of:

- `setup.mcfunction` runs once: clears an area around (0, 100, 0), sets noon with no daylight cycle, and summons
  the subjects. Change the summons to what you need to see. Tips:
  - `NoAI:1b` keeps a subject still; `Rotation:[0f,0f]` makes it face south (+z), toward camera 0.
  - Units: `summon tdcore:unit x 100 z {NoAI:1b,TdUnit:{DataVersion:2,Class:"tdcore:archer",Level:5},HandItems:[{id:"minecraft:bow",count:1},{}]}`.
  - Wave mobs with a role: `execute positioned x 100 z rotated 0 0 run td spawnrole tdcore:digger 12`, then
    `data merge` NoAI onto them as the template does.
  - Zombies and skeletons burn at noon: give `fire_resistance` (template does), or they die mid-shoot.
  - Blocks: `setblock` (block entity NBT works, for example a Turret with ammo).
- `tick.mcfunction` holds the camera and empties the player's hands. Each preset is `tp @a x y z yaw pitch`; pick one at run time with
  `/scoreboard players set #cam look <n>`. Add presets as needed. It keeps the player in **creative**: in
  spectator, name tags on hover don't render.

To rebuild the scene while the client runs: edit the functions, then chat `/reload` and
`/scoreboard players set #setup look 0`.

## 2. Start the display and the client

```bash
XPID=$($K/xvfb.sh 99)                                   # first run downloads Xvfb into ~/.cache/tdcore-xvfb
CPID=$($K/client.sh look <scratchpad>/client.log 99)    # returns once the player has joined (1-2 minutes)
```

`client.sh` takes 2–4 minutes. Run it with a long timeout (or in the background), and don't start a second copy.
It runs `./gradlew runClient -PquickPlay=look` (the `quickPlay` property in `build.gradle` opens a save
directly) with Ars Nouveau and Create loaded as usual. It fails fast on a crash; on a timeout, take a screenshot,
because a confirm screen is probably open (see Pitfalls).

Remember both pids. You stop exactly those, nothing else.

## 3. Look, act, read back

```bash
python3 $K/shot.py <scratchpad>/s1.png 99         # then open the PNG with the Read tool and look at it
python3 $K/chat.py "/scoreboard players set #cam look 1" "/time set night"
python3 $K/click.py 798 411 99                    # left-click at screenshot pixel (x, y)
```

- The screen is 1280×720. The game window is 854×480, drawn from (213, 120) to (1067, 600), so its center (the
  crosshair) is at (640, 360).
- `chat.py` types any printable ASCII, so selectors work: `"/data get entity @e[type=zombie,limit=1,sort=nearest] CustomName"`.
- **Read state from the log**: chat output lands in the client log as `[CHAT] ...` lines.
  `grep CHAT <log> | tail -1` after a `/data get`, `/execute if entity`, or `/td status` gives exact values that
  a picture can't (names, NBT, health, scores).
- Give the game a moment after a command before you screenshot: `python3 -c "import time; time.sleep(3)"` (plain
  `sleep` may be blocked in your shell).
- Hover checks (name tags, block outlines) need the crosshair on the target within about 3 blocks. Aim with a
  camera preset: lower the pitch until the subject's body sits at the screen center.
- When the user asks to see the result, show them the PNG path (the full scratchpad path) and say what it shows.

## 4. Stop

```bash
kill $CPID $XPID
pgrep -fa "Xvfb|quickPlay" | cut -c1-120   # should list nothing of yours
```

Killing the Gradle launcher also ends the game JVM. Kill by pid only: `pkill -f java` or `pkill -f gradle` can hit
the Gradle daemon, other sessions, or the shell you run in (that once killed the agent's own shell, exit 144).

## Pitfalls seen so far

- **"Downgrading a world is not supported" screen**: the game test world was last saved by the old 1.21.11 port.
  `client.sh` clicks *I know what I'm doing!* (798, 411) by itself after 2 minutes. If you still don't join,
  take a screenshot and click the button you see.
- **Wrong colors or a skewed screenshot**: Xvfb at 24-bit packs 3 bytes per pixel in BGR order and pads each row.
  `shot.py` handles both; don't replace it with a 4-bytes-per-pixel converter.
- **Display already in use**: another Xvfb holds :99. Use another number for every script, or stop yours.
- **Nothing renders / black window**: the client is still loading. Wait for `client.sh` to return before the
  first screenshot.
- **Entities wander off or despawn**: use `NoAI:1b`, and `forceload` (the template does) for anything far from
  the player.
- **Item looks wrong edge-on**: shields and off-hand items need the humanoid hand transform. That's a renderer
  bug to fix in code, not a camera problem. Try a second camera angle before deciding.
