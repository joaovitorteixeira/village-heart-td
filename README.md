# Tower Defense Core (`tdcore`)

Custom mod for the tower defense modpack. Minecraft **1.21.11**, **NeoForge 21.11.48**, Java 21.

This covers **Milestone 1: Foundation** and **Milestone 2: Waves** from the design doc.

**Milestone 1**

- **Heart of the Village** (Core block) with 200 HP, a boss bar for nearby players, and a status message on right-click.
  Monsters within 32 blocks with nothing to fight walk to it, and monsters touching it damage it every second.
  At 0 HP it breaks and the server announces it.
- **Villager unit** entity with its own **stat sheet**: base + flat + percent modifiers, times morale.
  Final values are pushed into vanilla attributes (health, armor, damage, speed, follow range).
- **Militia** class: iron sword, guards a 12-block radius around its post (where it was spawned), returns to the post when idle,
  attack speed from its stat, gains XP from kills and levels up to 10.
- Units are saved with their class, level, XP, post and modifiers.

**Milestone 2**

- **Wave Director** (`WaveDirector`, world SavedData): Preparation countdown, Combat, Reward, Defeat. Saved mid-round,
  so a restart resumes the same wave, queue and live mobs.
- **One Core per world.** Placing it starts the run. It can't be mined once round 1 starts.
  Sneak + use it with an empty hand is the **Start button** (skips the rest of Preparation).
- **Spawn Portal** block: where monsters enter. Not within `portalMinDistance` (24) of the Core.
  Portals open in placement order at rounds 1, 6, 11 and 21. With no open Portal, mobs come from a ring around the Core.
- **Path Marker** tool: draws a Portal's lane of waypoints, shown with particles while held.
  Mobs path waypoint to waypoint, then to the Core. A mob that stops making progress breaks the block in its way,
  so walls slow a lane but can't seal the Core.
- **Scaling** (config): count = ⌊c₀·(1 + 0.15r)·(1 + 0.5(p − 1))⌋, health ×(1 + 0.08r), damage ×(1 + 0.05r).
- **Wave modifiers** from round 5: Armored, Swift, Warded, Regenerating, Sappers, Splitting (weighted pool).
- **Wave JSON** in `data/<ns>/td_waves/`: hand-written rounds 1–10 plus one template per tier for every other round.
  Reloads with `/reload`.
- **Rewards**: a loot table per tier goes to every player in the Core's dimension. Coins are announced only (see limits).
- **HUD** (top left): round, countdown or monsters left, modifiers and Core HP, synced from the server.
- **`/td`** commands: `status` for everyone. For ops: `start`, `round <n>`, `prep <seconds>`, `killwave`, `reset`.

## Run it

```bash
./gradlew runClient      # first run downloads Minecraft + NeoForge, takes a few minutes
./gradlew build          # jar in build/libs/
```

Or open the folder in IntelliJ IDEA as a Gradle project and use the generated run configurations.
The wrapper uses Gradle 9.1.0 and ModDevGradle 2.0.148. If Gradle complains about the version, change
`distributionUrl` in `gradle/wrapper/gradle-wrapper.properties`.

Building needs a full **JDK 21** (with `javac`), not only a Java runtime: NeoForge recompiles Minecraft during setup
and fails with `release version 21 not supported` on a JRE.

## Play a run

1. Creative world, **Tower Defense** tab. Place the **Heart of the Village**. Round 1 starts in 10 minutes.
2. Walk at least 24 blocks away and place a **Spawn Portal**.
3. Hold the **Path Marker**, use it on the Portal, then on the ground along the route you want. Keep waypoints
   under 32 blocks apart. Sneak + use in the air removes the last one.
4. Place some **Militia** along the lane and near the Heart, then `/gamemode survival`.
5. Sneak + use the Heart (or `/td start`) to begin. `/td prep 30` shortens a later Preparation.

## Wave JSON

```json
{
  "rounds": [7],
  "groups": [
    { "entity": "minecraft:zombie", "count": 12, "burst": 4, "interval_ticks": 100 },
    { "entity": "minecraft:witch", "count": 2, "delay_ticks": 600 }
  ],
  "modifier_rolls": 1,
  "reward": { "coins": 40, "loot_table": "tdcore:rewards/tier2" }
}
```

`count` is the base count c₀ before scaling. `burst` (default 1) mobs spawn every `interval_ticks` (default 100),
starting after `delay_ticks` (default 0). A template uses `"template_tier": 1..4` instead of `rounds`.
Look-up order for round r: its own file, then the template for its tier, then a built-in 6-zombie wave.

## Config

`world/serverconfig/tdcore-server.toml`, created on first start. It holds every number above, plus
`pauseWhenEmpty` (the timer freezes with nobody online), `maxLiveMobs` (60, extra mobs wait in the queue),
`mobsBreakBlocks`, and `defeatMode`: `END_RUN` (default) or `RESTART_ROUND`, where the Heart comes back at 50% HP.

## Tests

```bash
./gradlew runGameTestServer   # headless; exits non-zero if any test fails
```

The game tests live in `src/test` and never ship in the jar. `TdGameTests` registers them (since 1.21.5 a test
is a registry entry, not an annotation); add new tests to its list. Each runs alone, at midnight, in an empty arena
(`data/tdcore/structure/arena.nbt` 21×6×21, `arena_large.nbt` 31×8×31) and builds its own floor.

| Test | Checks |
| --- | --- |
| `militia_defends_core_from_zombie` | **M1 gate**: the zombie dies, the Core keeps over half its HP, the Militia lives and returns to its post |
| `undefended_core_takes_damage` | With no defenders a zombie walks to the Core and damages it |
| `core_breaks_at_zero_health` | The Core block breaks at 0 HP |
| `unit_stats_survive_save_and_load` | Class, level, modifiers and morale survive a save and reload with the same final stats |
| `ten_rounds_play_end_to_end` | **M2 gate**: rounds 1–10 from the shipped JSON each spawn their scaled count at the Portal, roll modifiers from round 5, clear and move on (mobs are killed as they appear) |
| `mob_follows_lane_then_hits_core` | A wave mob walks both waypoints in order before it reaches and damages the Core |
| `mobs_break_through_walls` | A plank wall across the arena gets holed, and the mob reaches the Core |
| `placement_and_lock_rules` | One Core per world, Portal minimum distance, Portal unlock rounds, Core locks at round 1 |
| `path_marker_selects_portal_and_adds_waypoints` | Clicking the Portal with the Path Marker selects it, ground clicks add waypoints, sneak-click clears the lane |
| `scaling_and_modifiers` | Count and health formulas, Armored and Swift, tier boundaries, tier template fallback |
| `defeat_ends_run_and_clears_wave` | END_RUN: wave mobs removed, the run ends, a new Core starts a new run |
| `defeat_restarts_round_when_configured` | RESTART_ROUND: the Core comes back at half HP and the lost round is next |
| `director_survives_save_and_load` | A mid-round save keeps state, round, queue, live mobs, modifiers, lanes and the Core |
| `hud_payload_round_trip` | The HUD packet encodes and decodes unchanged |

## Layout

```
dev.jvthecoder.tdcore
 ├─ TdCore            mod entry, config and attribute registration
 ├─ config/           TdConfig (server config)
 ├─ registry/         blocks, items, data components, block entities, entities, creative tab
 ├─ core/             CoreBlock, CoreBlockEntity
 ├─ stat/             StatType, StatModifier, StatSheet
 ├─ unit/             UnitEntity, UnitClass, UnitClasses, goal/
 ├─ wave/             WaveDirector, WaveDefinition(s), WaveMobs, WaveModifier, SpawnPortalBlock,
 │                    PathMarkerItem, WaveEvents, TdCommands, goal/FollowLaneGoal
 ├─ net/              WaveHudPayload, TdNetwork
 └─ client/           renderer, wave HUD (client only)
```

## Known limits (on purpose, for later milestones)

- Rounds 5 and 10 are boss rounds in the design doc. Until bosses arrive (milestone 5), they use an elite escort
  (Vindicators, and a Ravager in round 10) and drop no Tier Sigil.
- Coins don't exist yet (milestone 4): round rewards only announce their coin amount, and the Start button pays no bonus.
- Splitting spawns 2 silverfish per death, which can triple a wave (round 9: 59 mobs becomes 177). Tune in playtests.
- The HUD, lane particles, unit renderer and item models are compiled (the HUD packet is tested), but nothing client-side
  has been seen in-game since the 1.21.11 port: check them with `./gradlew runClient`.
- Unit classes are in Java (`UnitClasses`); milestone 3 moves them to data pack JSON.
- `StatType` is an enum; milestone 3 turns it into a registry for compat modules.
- The post is the spawn position; Tower blocks come in milestone 3.
- Units look like weaponsmith villagers and don't show their held sword.
- Core and Portal use vanilla textures (crying obsidian, respawn anchor) as placeholders.
