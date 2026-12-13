# Tower Defense Core (`tdcore`)

> **Players:** the game guide is in [`docs/`](docs/README.md). This README is for developers.

Custom mod for the tower defense modpack. Minecraft **1.21.1**, **NeoForge 21.1.268**, Java 21.

This covers **Milestone 1: Foundation**, **Milestone 2: Waves** and **Milestone 3: Classes and compat** from the design doc.

**Milestone 1**

- **Heart of the Village** (Core block) with 200 HP (shown in the round panel at the top left), and a status message on right-click.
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
- **Path Lens** tool: shows each Portal's route to the Core as particles while held; use it to read route lengths.
  Routes aren't drawn: `LaneRoutes` runs one long path search per Portal (refreshed every 2 s), so walls bend them.
  Mobs walk a point 10 steps ahead along the route, then the Core. A mob that stops making progress (or whose path ends short at
  a wall) breaks the block in its way, braced against knockback, so walls slow a lane but can't seal the Core. Near
  a buried Core it digs toward it, including straight down. Melee wave mobs never take a target they can't reach.
- **Scaling** (config): count = ⌊c₀·(1 + 0.15r)·(1 + 0.5(p − 1))⌋, health ×(1 + 0.08r), damage ×(1 + 0.05r).
- **Wave modifiers** from round 5: Armored, Swift, Warded, Regenerating, Sappers, Splitting (weighted pool).
- **Wave JSON** in `data/<ns>/td_waves/`: hand-written rounds 1–10 plus one template per tier for every other round.
  Reloads with `/reload`.
- **Rewards**: a loot table per tier goes to every player in the Core's dimension. Coins are announced only (see limits).
- **HUD** (top left): round, countdown or monsters left, modifiers and Core HP, synced from the server.
- **`/td`** commands: `status` for everyone. For ops: `start`, `round <n>`, `prep <seconds>`, `killwave`, `reset`, `spawnrole <role> [round]`.

**Milestone 3**

- **Classes are data**: `data/<ns>/td_classes/*.json` (see below). Shipped: Recruit, Militia, Shieldbearer, Archer, Cleric,
  plus Apprentice Mage (needs Ars Nouveau) and Engineer (needs Create). A class whose `requires_mod` is missing is skipped.
- **Compat API** (`api/TdApi`): registries for stat types, unit resources, attacks, training requirements and (0.4.0)
  enemy behaviours. A
  compat module registers into them; it loads only if its mod is installed.
- **One resource per class**: mana (Mage), arrows and healing potions (Archer and Cleric, refilled from chests
  within 3 blocks of the post), rotational charge (Engineer). Shown on right-click.
- **Barracks Board**: every bed within 8 blocks houses one unit. A new unit is a **Recruit**; hand it a class
  kit near a board with a free bed (sword: Militia; sword + shield: Shieldbearer; bow: Archer; brewing stand: Cleric;
  spell book: Mage; wrench: Engineer). The items go into its hands and stay there, enchantments and all.
- **Command Sceptre**: use it on a unit to select it, then on a block to move that unit's post.

**0.4.0: enemy roles**

- **Enemy roles are data**: `data/<ns>/td_enemy_roles/*.json` (see below). Shipped: Runner, Digger, Brute, Captain,
  Warp Mage, Sniper, Shaman, Demolisher, Hexer. Player guide: [docs/enemies.md](docs/enemies.md).
- A wave group can set `"role"`; mobs without one may be **promoted** to a random unlocked role that fits their
  type: chance = min(max, perRound·(r − from + 1)), config `roles.promotionFromRound` 3, `promotionPerRound` 0.03,
  `promotionMax` 0.4.
- Role gear follows the round's **gear tier** (wood/leather 1–4, stone/chainmail 5–9, iron 10–19, diamond 20–29,
  netherite 30+), never drops, and the role name shows on hover. The HUD and the round message list the round's roles.
- **Behaviours** are a registry (`tdcore:enemy_behavior`): `dig`, `warp`, `tank`, `rush`, `heal_aura`, `buff_aura`,
  `demolish`, `backline`, `drain`. Hooks: spawn, goals, tick, lane patience, lane blocked, dig time, incoming damage.
- Explosions never break the Core or a Spawn Portal.
- **Ars Nouveau**: the Mage casts a real Ars spell (projectile, harm, amplify) with itself as the caster; Ars takes the
  cost from the unit's own mana, so a mage with no mana can't cast.
- **Create**: the **Turret**, a kinetic block driven by a shaft from below (4 stress units per RPM). An Engineer posted
  within 3 blocks mans it; it fires nuggets from its inventory (load by hand or hopper) at monsters within 16 blocks.
  Fire rate grows with RPM and the Engineer's `work_speed`; each shot spends 1 charge, refilled by the spinning Turret.
  Shots are `TurretShot` entities (the ammo item, no gravity) that travel at `projectile_speed` and can miss. The
  Turret's stats (`damage`, `range`, `projectile_speed`, `fire_rate`, `spread`, `aim_prediction`) live on its own
  `StatSheet`, ready for upgrades.
- **Looks**: units wear their class's villager profession (`"profession"` in the class JSON) with a level badge, hold
  their main-hand item in crossed arms and their off-hand item (shield) at their side.
- **Shieldbearer**: sword and shield. `block_chance` blocks frontal hits; `taunt_radius` pulls monsters onto it.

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

## Test builds

The mod version is `mod_version` in `gradle.properties`; the build writes it into `neoforge.mods.toml`, so
Minecraft's Mods list shows it. To hand out a build, use the Claude Code skill in `.claude/skills/build/` (`/build`):
it bumps the version, builds, runs the game tests with and without the compat mods, and runs
`.claude/skills/build/package.sh` to put the jar, the compat jars and the player docs into
`../tdcore-builds/<version>/` and a zip.

## Play a run

1. Creative world, **Tower Defense** tab. Place the **Heart of the Village**. Round 1 starts in 10 minutes.
2. Walk at least 24 blocks away and place a **Spawn Portal**.
3. Hold the **Path Lens** to see the route monsters will take. Build walls to bend it.
4. Place a **Barracks Board** with a few beds around it, spawn **Recruits** with the egg, and right-click them with
   kit items (a sword for Militia, a bow for Archer...). Once trained, move them to the lane with the **Command Sceptre**.
   Then `/gamemode survival`.
5. Sneak + use the Heart (or `/td start`) to begin. `/td prep 30` shortens a later Preparation.

## Wave JSON

```json
{
  "rounds": [7],
  "groups": [
    { "entity": "minecraft:zombie", "count": 12, "burst": 4, "interval_ticks": 100 },
    { "entity": "minecraft:witch", "count": 2, "delay_ticks": 600 },
    { "role": "tdcore:digger", "count": 3, "delay_ticks": 200 }
  ],
  "modifier_rolls": 1,
  "reward": { "coins": 40, "loot_table": "tdcore:rewards/tier2" }
}
```

`count` is the base count c₀ before scaling. `burst` (default 1) mobs spawn every `interval_ticks` (default 100),
starting after `delay_ticks` (default 0). A template uses `"template_tier": 1..4` instead of `rounds`.
Look-up order for round r: its own file, then the template for its tier, then a built-in 6-zombie wave.
A group needs an `entity`, a `role`, or both: with only a role, the role's `entity` is used. Roles a group sets
ignore the role's `unlock_round`.

## Enemy role JSON

```json
{
  "entity": "minecraft:zombie",
  "applies_to": ["minecraft:zombie", "minecraft:husk", "minecraft:vindicator"],
  "unlock_round": 4,
  "weight": 8,
  "name_color": "dark_red",
  "attributes": [
    { "attribute": "minecraft:generic.max_health", "amount": 2.0, "operation": "add_multiplied_total" },
    { "attribute": "minecraft:generic.knockback_resistance", "amount": 1.0, "operation": "add_value" }
  ],
  "equipment": {
    "mainhand": ["minecraft:wooden_sword", "minecraft:stone_sword", "minecraft:iron_sword", "minecraft:diamond_sword", "minecraft:netherite_sword"],
    "offhand": ["minecraft:shield"]
  },
  "remove_goals": [],
  "behaviors": [{ "type": "tdcore:tank", "block_chance": 0.5, "taunt_radius": 8 }]
}
```

`entity` is the default mob for wave groups that only name the role. `applies_to` (ids or `#tags`) and
`unlock_round` limit random promotion; `weight` 0 means the role is never given at random. Equipment lists are
indexed by gear tier 0–4; a shorter list repeats its last item, and `minecraft:air` empties the slot. The operation
defaults to `add_multiplied_base`. `remove_goals` drops vanilla AI goals by class name (the Warp Mage removes
`EvokerSummonSpellGoal` and `EvokerWololoSpellGoal`). A role whose `requires_mod` is missing is skipped. Block tag
`tdcore:demolish_targets` (the Turret) sets what Demolishers go for.

## Class JSON

```json
{
  "requires_mod": "ars_nouveau",
  "training": { "items": { "mainhand": ["ars_nouveau:novice_spell_book", "ars_nouveau:apprentice_spell_book", "ars_nouveau:archmage_spell_book", "ars_nouveau:creative_spell_book"] }, "coins": 120, "ticks": 2400 },
  "resource": { "type": "tdcore:mana", "max": 100, "regen": 2.0 },
  "attack": { "type": "tdcore:ars_spell", "spell": ["projectile", "harm", "amplify"], "cooldown_ticks": 30 },
  "base_stats": {
    "max_health": 20, "armor": 2, "damage": 1, "range": 16, "spell_power": 0,
    "movement_speed": 0.3, "health_regen": 0.2
  },
  "per_level": { "max_health": 1, "max_mana": 8, "spell_power": 0.03 },
  "equipment": { "mainhand": "ars_nouveau:novice_spell_book" },
  "promotes_to": [ { "class": "tdcore:arcanist", "level": 10 } ],
  "profession": "minecraft:librarian"
}
```

`training.items` is the kit by slot (`mainhand`, `offhand`); each entry is an item id, a `#tag`, or a list. The
handed-over items stay in the unit's hands (the class `equipment` only fills empty slots). The class whose whole kit
the unit holds trains; with several, the biggest kit wins. `"item"` is short for a main-hand kit.

Attacks: `tdcore:melee`, `tdcore:arrow`, `tdcore:healing_potion`, `tdcore:ars_spell`. Resources: `tdcore:mana`,
`tdcore:arrows`, `tdcore:healing_potions`, `tdcore:rotational_charge`. A bare stat name is a `tdcore` stat; regen
is per second. `promotes_to` is read but promotions aren't implemented yet.

## Config

`world/serverconfig/tdcore-server.toml`, created on first start. It holds every number above, plus
`pauseWhenEmpty` (the timer freezes with nobody online), `maxLiveMobs` (60, extra mobs wait in the queue),
`mobsBreakBlocks`, the role promotion numbers, and `defeatMode`: `END_RUN` (default) or `RESTART_ROUND`, where the Heart comes back at 50% HP.

## Tests

```bash
./gradlew runGameTestServer             # headless; exits non-zero if any test fails
./gradlew runGameTestServer -PnoCompat   # same, without Ars Nouveau and Create
```

Dev and test runs include Ars Nouveau, Create, Curios and GeckoLib. In the jar they're optional dependencies.
Without them, the compat tests pass as skipped.

The game tests live in `src/test` and never ship in the jar. Each runs alone in an empty arena
(`data/tdcore/structure/arena.nbt` 21×6×21, `arena_large.nbt` 31×8×31) and builds its own floor.

| Test | Checks |
| --- | --- |
| `militiadefendscorefromzombie` | **M1 gate**: the zombie dies, the Core keeps over half its HP, the Militia lives and returns to its post |
| `undefendedcoretakesdamage` | With no defenders a zombie walks to the Core and damages it |
| `corebreaksatzerohealth` | The Core block breaks at 0 HP |
| `unitstatssurvivesaveandload` | Class, level, modifiers and morale survive a save and reload with the same final stats |
| `tenroundsplayendtoend` | **M2 gate**: rounds 1–10 from the shipped JSON each spawn their scaled count at the Portal, roll modifiers from round 5, clear and move on (mobs are killed as they appear) |
| `mobwalksroutearoundwall` | The route goes through the one gap in a wall, and a wave mob walks it to the Core without breaking the wall |
| `mobsbreakthroughwalls` | A plank wall across the arena gets holed, and the mob reaches the Core |
| `placementandlockrules` | One Core per world, Portal minimum distance, Portal unlock rounds, Core locks at round 1 |
| `routefollowswalls` | A wall makes the route longer, and a sealed Core gives a route that stops short (mobs will dig) |
| `scalingandmodifiers` | Count and health formulas, Armored and Swift, tier boundaries, tier template fallback |
| `newheartafterdefeatmovesportalrule` | After a defeat a new Heart can be placed elsewhere, and Portal distance is measured from it |
| `defeatendsrunandclearswave` | END_RUN: wave mobs removed, the run ends, a new Core starts a new run |
| `defeatrestartsroundwhenconfigured` | RESTART_ROUND: the Core comes back at half HP and the lost round is next |
| `directorsurvivessaveandload` | A mid-round save keeps state, round, queue, live mobs, modifiers, Portals and the Core |
| `hudpayloadroundtrip` | The HUD packet encodes and decodes unchanged |
| `magecastsarsspellfromitsownmana` | **M3 gate**: a mage with mana for one cast hits a zombie with a real Ars spell and ends at 0 mana |
| `magewithoutmanadoesnotcast` | No mana, no spell |
| `archershootsarrowsfromitssupplychest` | An Archer with an empty quiver takes arrows from a chest near its post and shoots |
| `clerichealsahurtunit` | A Cleric hits a hurt Militia with one healing potion |
| `recruittrainsintoarcheratbarracks` | Bow on a Recruit at a one-bed Barracks: it trains into an Archer living there, and a second Recruit is refused |
| `engineermansacreateturret` | A creative motor spins a Turret, a posted Engineer mans it, it fires a nugget into a zombie |
| `unmannedturretdoesnotfire` | No Engineer, no shots |
| `batonmovesaunitspost` | Sceptre: select a unit, click a block, the post moves |
| `unitsweartheirclass` | Classes wear their profession outfit and hold their items; the badge follows the level |
| `shieldbearerblocksfromthefront` | With a shield, front hits get blocked, back hits never; no shield, no blocks |
| `shieldbearertauntsmonsters` | A zombie attacking a Militia turns on a nearby Shieldbearer |
| `turretshottravelsandcanmiss` | A Turret shot takes time to arrive and misses a target that moved out of its path |
| `turretupgradesarestatmodifiers` | A fire-rate modifier shortens the interval and survives a save |
| `roledataandpromotionrules` | All 9 roles load; gear tier bands; promotion chance, cap and unlock rounds; wave groups need an entity or a role |
| `rolegearfollowsround` | Digger pickaxe by round, Brute diamond gear, 3× health and no knockback, hover-only name, gear never drops |
| `wavefilerolessurvivesaveload` | Round 6 lists its roles; roles and queued role groups survive a save and load |
| `diggerusestoolspeed` | Iron-tier Digger breaks stone in ≤10 ticks, swaps to an axe for planks, gets no speed-up on obsidian |
| `diggerbreaksstonewall` | A Digger tunnels a stone wall and hits the Core |
| `warpmagecrossessealedwall` | With block breaking off, a Warp Mage teleports past an obsidian wall |
| `warpchannelisinterruptedbydamage` | Damage while channeling cancels the warp |
| `bruteblocksfrontalarrows` | Some frontal arrows blocked, every arrow from behind lands |
| `runnerignoresunits` | A Runner passes a unit without targeting it and is much faster than a zombie |
| `captainbuffsnearbymobs` | Wave mobs near a Captain get Speed and Strength |
| `shamanhealswavemobs` | A hurt zombie near a Shaman heals |
| `hexerdrainsmana` | A Mage (or Engineer) near a Hexer loses resource (skipped without Ars and Create) |
| `demolisherbreakswallnotcore` | A Demolisher holes a wall beside the Core; the Core and Portal survive |
| `mobkeepsdiggingwhileshotfrombehindwall` | A zombie shot from behind a wall ignores the unreachable archer, braces and holes the wall |
| `mobsdigdowntoburiedcore` | A Heart buried under dirt gets dug out from above and damaged |
| `sniperpicksbackline` | A Sniper targets a far Cleric over a near Militia |
| `classesloadfromjson` | Shipped classes load, a class for a missing mod is skipped, JSON stats apply, class and ammo survive a save |

## Layout

```
dev.jvthecoder.tdcore
 ├─ TdCore            mod entry, config and attribute registration
 ├─ config/           TdConfig (server config)
 ├─ registry/         blocks, items, data components, block entities, entities, creative tab
 ├─ core/             CoreBlock, CoreBlockEntity
 ├─ api/              TdApi registries; UnitResource, UnitAttack, TrainingRequirement, EnemyBehavior
 ├─ stat/             StatType, StatModifier, StatSheet
 ├─ unit/             UnitEntity, UnitClass, UnitClasses, CommandBatonItem, UnitEvents,
 │                    attack/, resource/, goal/
 ├─ barracks/         BarracksBlock, Training
 ├─ compat/           Compat; arsnouveau/ (ArsSpellAttack, UnitSpellCaster), create/ (Turret, charge)
 ├─ wave/             WaveDirector, WaveDefinition(s), WaveMobs, WaveModifier, SpawnPortalBlock,
 │                    PathMarkerItem, WaveEvents, TdCommands, goal/FollowLaneGoal,
 │                    role/ (EnemyRole(s), GearTier, EntityMatcher, behavior/)
 ├─ net/              WaveHudPayload, TdNetwork
 └─ client/           renderer, wave HUD (client only)
```

## Known limits (on purpose, for later milestones)

- Rounds 5 and 10 are boss rounds in the design doc. Until bosses arrive (milestone 5), they use an elite escort
  (Vindicators, and a Ravager in round 10) and drop no Tier Sigil.
- Coins don't exist yet (milestone 4): round rewards only announce their coin amount, and the Start button pays no bonus.
- Splitting spawns 2 silverfish per death, which can triple a wave (round 9: 59 mobs becomes 177). Tune in playtests.
- The HUD and lane particles are compiled and their packet is tested, but they have only been seen in-game if you ran the client.
- Training costs no coins yet (milestone 4): it consumes the item and only announces the coin price.
- Promotions (Marksman, Arcanist) are named in the JSON but not implemented.
- The Turret is a plain cube with Create casing textures and no turning model. Turret upgrades are planned:
  its stats are already a `StatSheet`, so an upgrade will be a `StatModifier` (saved with the block).
- Units are placed with the spawn egg as Recruits (or as their class in tests); there's no Recruit recruitment
  economy yet.
- Core and Portal use vanilla textures (crying obsidian, respawn anchor) as placeholders.
