# Waves and rounds

## The phases

Each round goes through these phases. The HUD in the top left always shows where you are.

1. **Preparation.** A countdown (10 minutes by default). Build, train, reposition. Sneak + use the Heart with an
   empty hand to skip the rest.
2. **Combat.** Monsters come out of the open Spawn Portals in groups. The HUD shows how many are left.
3. **Reward.** When the last monster dies, every player in the Heart's dimension gets the round's loot. Then the
   next Preparation starts.
4. **Defeat.** The Heart fell. See [the Heart](heart.md#losing).

If nobody is online, the timer and spawns freeze until someone joins.

## Spawn Portals

- Can't be placed within **24 blocks** of the Heart.
- Each one shows a big rift standing above the block, facing the Heart. A Portal that isn't open yet is dark
  and quiet; it lights up, swirls and hums when its round comes.
- Open in the order you placed them: the 1st at round **1**, 2nd at round **6**, 3rd at round **11**, 4th at round
  **21**. A 5th Portal never opens.
- With no open Portal, monsters appear in a ring around the Heart instead. Always place at least one.
- More open Portals split the wave between them, so plan a defense for each lane.

## Lanes

Each Portal's lane is the shortest walk from it to the Heart, worked out by the game; hold the **Path Lens** to see it
(see [Getting started](getting-started.md#3-look-at-the-path)). Walls and buildings bend it, so you shape lanes by
building.

A monster that stops making progress **breaks the block in its way**. Walls cost them time, but you can't fully
seal the Heart.

- A monster breaking a block **braces itself**: hits don't knock it off the wall. Kill it instead.
- Monsters that fight in melee **ignore anyone they can't reach**. Shooting a zombie from behind your wall won't
  pull it away from the wall it's breaking. Skeletons and other ranged monsters still shoot back.
- A **buried or walled-in Heart** isn't safe: a monster next to it that can't touch it breaks the block between
  them, even the block under its own feet.

## Harder every round

The base wave from each round grows:

- **Count:** +15% of the base count per round, and +50% per online player after the first.
- **Health:** +8% per round.
- **Damage:** +5% per round.

At most **60** wave monsters are alive at once. The rest wait and come out as others die.

## Rounds

| Round | Monsters (before scaling) | Modifiers | Coins |
| --- | --- | --- | --- |
| 1 | 4 Zombies | 0 | 10 |
| 2 | 5 Zombies, 2 Skeletons, 2 Runners | 0 | 15 |
| 3 | 6 Zombies, 3 Skeletons, 2 Spiders, 2 Diggers | 0 | 20 |
| 4 | 7 Zombies, 4 Skeletons, 3 Spiders, 1 Brute, 2 Diggers | 0 | 25 |
| 5 | **Elite:** 2 Vindicators, 6 Zombies, 4 Skeletons, 1 Captain, 2 Brutes | 1 | 60 |
| 6 | 8 Husks, 5 Skeletons, 3 Spiders, 1 Witch, 1 Warp Mage, 2 Snipers | 1 | 30 |
| 7 | 12 Zombies, 6 Skeletons, 2 Witches, 1 Shaman, 3 Runners | 1 | 40 |
| 8 | 10 Zombies, 6 Strays, 5 Spiders, 2 Creepers, 2 Demolishers, 2 Diggers | 1 | 45 |
| 9 | 10 Husks, 7 Skeletons, 4 Cave Spiders, 3 Creepers, 2 Witches, 1 Warp Mage, 2 Brutes, 1 Shaman | 2 | 50 |
| 10 | **Elite:** 1 Ravager, 3 Vindicators, 4 Pillagers, 8 Zombies, 1 Captain, 2 Demolishers, 2 Snipers, 1 Warp Mage | 2 | 100 |
| 11–20 | Husks, Strays, Cave Spiders, Vindicators, Witches, Brutes, a Warp Mage, Demolishers, a Captain | 2 | 70 |
| 21+ | Zombies, Skeletons, Vindicators, an Evoker, a Ravager, Brutes, Warp Mages, a Hexer, a Shaman, a Captain | 3 | 120 |

Runners, Diggers, Brutes and the rest are [enemy roles](enemies.md): monsters with special gear and a job. On top
of the ones listed, any monster from round 3 on may be promoted to a random role.

Rounds 5 and 10 are boss rounds; until bosses arrive (*coming later*) they bring an elite escort instead.

## Wave modifiers

From round 5, each round rolls one or more modifiers (the "Modifiers" column above). The HUD lists them. Each one
punishes a particular defense, so mix your classes.

| Modifier | Effect | Beats |
| --- | --- | --- |
| **Armored** | +50% armor | Pure physical damage |
| **Swift** | +30% speed | Slow or short-range defenses |
| **Warded** | Take half damage from magic | Mages |
| **Regenerating** | Heal over time | Low damage per second |
| **Sappers** | A quarter of the monsters go for your units and walls first | Wall-only defenses |
| **Splitting** | Each monster spawns 2 Silverfish when it dies | Single-target damage |

Modifiers change the whole wave. [Enemy roles](enemies.md) change single monsters; both can stack (an Armored Brute).

## Rewards

Every player in the Heart's dimension gets a loot roll and a **coin drop** when a round is cleared. The coin amount
is shown in the Rounds table above. Coins go straight into inventory and are used to train units. The loot gets
better at round 6, 11 and 21 (tiers 1–4).
