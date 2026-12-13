# Enemy roles

Some wave monsters have a **role**: special gear, stats and a job. A Digger tunnels through your walls, a Warp Mage
teleports past them, a Brute soaks up your arrows. Each role beats one kind of defense, so a base built around a
single trick won't hold for long.

## Spotting them

- **Gear:** Diggers carry pickaxes, Brutes wear armor and a shield, Captains wear a banner, Shamans hold a totem.
- **Name:** look at a monster to see its role name above it, in the role's color.
- **HUD:** during a round, the wave panel lists the roles in it ("Roles: Digger, Brute"). The round start message
  lists them too.

## How monsters get a role

- **Set by the round:** some rounds always send certain roles (see [Waves](waves.md#rounds)).
- **Random promotion:** from **round 3**, any monster has a chance of being promoted to a role. The chance grows by
  **3% each round** and stops at **40%**. A monster can only get a role that fits it (zombies become Runners,
  Diggers or Brutes; witches become Shamans or Hexers) and that is already unlocked (see the table).

## Gear by round

Role gear gets better as the rounds go on. Role gear never drops when the monster dies.

| Rounds | Tools and weapons | Armor |
| --- | --- | --- |
| 1–4 | Wood | Leather |
| 5–9 | Stone | Chainmail |
| 10–19 | Iron | Iron |
| 20–29 | Diamond | Diamond |
| 30+ | Netherite | Netherite |

## The roles

| Role | Monster | Unlocks* | Beats | Counter |
| --- | --- | --- | --- | --- |
| [Runner](#runner) | Zombie, Husk | 2 | Slow or melee-only lines | Walls, anything ranged |
| [Digger](#digger) | Zombie, Husk, Vindicator | 3 | Walls | Kill it before it reaches the wall |
| [Brute](#brute) | Zombie, Husk, Vindicator | 4 | Archer lines | Magic, hitting it from the side |
| [Captain](#captain) | Pillager, Vindicator | 5 | Evenly spread defenses | Focus it first |
| [Warp Mage](#warp-mage) | Evoker | 6 | Sealed bases | Hit it while it channels |
| [Sniper](#sniper) | Skeleton, Stray | 6 | Your back line | Shieldbearers, fast melee |
| [Shaman](#shaman) | Witch | 7 | Low damage per second | Focus it first, Archers |
| [Demolisher](#demolisher) | Creeper | 8 | Walls and Turrets | Kill it before it arrives |
| [Hexer](#hexer) | Witch | 11 | Mages and Turrets | Archers, melee |

\*First round in which random promotion can give the role. Rounds can still send a role earlier on purpose.

### Runner

Fast (+60% speed) and fragile (half health). Never stops to fight: it ignores your units and you, and runs straight
down its lane to the Heart. A wall or a few Archers stop it cold.

### Digger

Carries a pickaxe of its gear tier. When a wall blocks its lane it starts digging right away, as fast as a player
with the same tool, and it swaps to an axe or shovel of the same tier when that's faster. Blocks its tool can't
harvest (obsidian before diamond tools) take it as long as any other monster. It has a bit less health than normal.

### Brute

Three times the health, full armor of its gear tier, a sword and a shield. Moves 20% slower and can't be knocked
back. Its shield blocks about half the arrows and projectiles that hit it from the front. Units near it (except
Clerics and Engineers at a Turret) switch to fighting it, so the rest of the wave slips by while your line is
busy with the Brute.

### Captain

Wears a banner. Every second, gives Speed and Strength to every wave monster within 10 blocks, itself included.
Kill it and the buff wears off in a couple of seconds.

### Warp Mage

An Evoker that only uses its fang attack (no Vexes). When its lane is blocked for about 2 seconds it starts
channeling: purple particles and a rising sound for 1.5 seconds. Then it teleports up to 12 blocks toward the next
stretch of its path or the Heart, to any spot it fits in, including inside your walls and buildings. Any damage while it
channels cancels the teleport. After a teleport it waits 10 seconds before it can warp again; while it waits, it
breaks blocks like any monster. It never teleports on an open lane.

### Sniper

A Skeleton or Stray with a 24-block bow range (normal skeletons shoot from 15) and a helmet. It aims at your back
line first: Archers, Mages, Clerics and Engineers. Only when none are in sight does it shoot your melee units.

### Shaman

A Witch holding a totem. Every 3 seconds it heals each hurt wave monster within 8 blocks by 2 hearts. It doesn't
heal itself.

### Demolisher

A Creeper with a smoking fuse. It doesn't chase units. When a wall blocks its lane, or it comes within 3 blocks of
a Turret, it lights its fuse (1.5 seconds, loud hissing) and explodes, breaking blocks and hurting everything
around it. Explosions never break the Heart or a Spawn Portal. If your server turns `mobsBreakBlocks` off, the
blast hurts but breaks nothing.

### Hexer

A Witch holding a wither rose. Every 2 seconds it drains 15 from the pool of every unit within 10 blocks that runs
on mana or rotational charge: Apprentice Mages and Engineers. Arrows and potions are safe.

## For pack makers

Roles are data: one JSON file per role in `data/<namespace>/td_enemy_roles/`, and a wave group can set
`"role": "tdcore:digger"`. See the [developer README](../README.md#enemy-role-json).
