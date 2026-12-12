# Tower Defense Core (`tdcore`)

Custom mod for the tower defense modpack. Minecraft **1.21.1**, **NeoForge 21.1.256**, Java 21.

This is **Milestone 1: Foundation** from the design doc:

- **Heart of the Village** (Core block) with 200 HP, a boss bar for nearby players, and a status message on right-click.
  Monsters within 32 blocks with nothing to fight walk to it, and monsters touching it damage it every second.
  At 0 HP it breaks and the server announces it.
- **Villager unit** entity with its own **stat sheet**: base + flat + percent modifiers, times morale.
  Final values are pushed into vanilla attributes (health, armor, damage, speed, follow range).
- **Militia** class: iron sword, guards a 12-block radius around its post (where it was spawned), returns to the post when idle,
  attack speed from its stat, gains XP from kills and levels up to 10.
- Units are saved with their class, level, XP, post and modifiers.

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

## Test the milestone gate

"A unit defends the Core from a spawned zombie".

### Automated

```bash
./gradlew runGameTestServer   # headless; exits non-zero if any test fails
```

The game tests live in `src/test` (`MilestoneOneGameTests`) and never ship in the jar. Each one runs in an empty
21×6×21 arena (`data/tdcore/structure/arena.nbt`) and builds its own floor:

| Test | Checks |
| --- | --- |
| `militiadefendscorefromzombie` | The gate: the zombie dies, the Core keeps over half its HP, the Militia lives and returns to its post |
| `undefendedcoretakesdamage` | With no defenders a zombie walks to the Core and damages it |
| `corebreaksatzerohealth` | The Core block breaks at 0 HP |
| `unitstatssurvivesaveandload` | Class, level, modifiers and morale survive a save and reload with the same final stats |

### By hand

1. Create a creative world, open the **Tower Defense** creative tab.
2. Place the **Heart of the Village**. Right-click it to see its HP.
3. Use 2–3 **Militia Spawn Eggs** next to it. Right-click a unit with an empty hand to see its stats.
4. `/gamemode survival`, then `/summon minecraft:zombie ~15 ~ ~` a few times (or set `/time set night`).
5. Zombies walk to the Core. Militia intercepts them inside their guard radius, then return to their posts.
6. Leave the Core undefended to check the damage, boss bar and "has fallen" message.

## Layout

```
dev.jvthecoder.tdcore
 ├─ TdCore            mod entry, attribute registration
 ├─ registry/         blocks, items, block entities, entities, creative tab
 ├─ core/             CoreBlock, CoreBlockEntity
 ├─ stat/             StatType, StatModifier, StatSheet
 ├─ unit/             UnitEntity, UnitClass, UnitClasses, goal/
 └─ client/           renderer (client only)
```

## Known limits (on purpose, for later milestones)

- Unit classes are in Java (`UnitClasses`); milestone 3 moves them to data pack JSON.
- `StatType` is an enum; milestone 3 turns it into a registry for compat modules.
- The post is the spawn position; Tower blocks come in milestone 3.
- Units look like weaponsmith villagers and don't show their held sword.
- Core uses the vanilla crying obsidian texture as a placeholder.
