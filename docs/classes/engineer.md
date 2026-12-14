# Engineer

*Needs **Create** installed.*

Mans a **Turret**, a Create machine that fires nuggets at monsters. On its own, an Engineer is a weak melee fighter.

**Train:** give it a Create wrench, 40 seconds at a Barracks.

| Stat | Level 1 | Per level | Level 10 |
| --- | --- | --- | --- |
| Max Health | 20 | +1.5 | 33.5 |
| Armor | 3 | | 3 |
| Damage | 2 | +0.3 | 4.7 |
| Attack Speed | 0.8 | | 0.8 |
| Range | 8 | | 8 |
| Work Speed | 0 | +0.1 | +0.9 |

**Looks like:** a toolsmith holding a wrench.

## Turret upgrades from level

The Engineer's level passively improves the Turret it mans. Each level adds to two hidden stats the Turret reads:

| Effect | Per level | At level 10 |
| --- | --- | --- |
| **Spread reduction** | −0.07 | −0.63 (from 1.0 base → 0.37) |
| **Aim prediction** | +0.04 | +0.36 (from 50% base → 86%) |

A high-level Engineer makes the Turret noticeably tighter and smarter at leading moving targets.

## The Turret

- A Create kinetic block. Power it with a **shaft from below**. It draws **4 stress units per RPM**.
- Load it with **iron nuggets** (or any nuggets) by right-clicking with them, or with a hopper or funnel. It holds
  9 stacks. Right-click with an empty hand to see its speed, ammo and whether it's manned.
- It fires only while an **Engineer is posted within 3 blocks** of it.
- A posted Engineer **stays at its Turret**: it doesn't walk off to fight monsters, even ones in its guard area.
- Targets the nearest monster within its range that it can see.
- **Each shot is a real projectile**: you see the nugget fly with a trail of sparks. It takes time to arrive, so a
  monster that turns or speeds up can dodge it.
- Each shot uses 1 nugget and 1 of the Engineer's **charge**. Kills give the Engineer XP.
- Right-click it with an empty hand to see its stats.

### Turret base stats

| Stat | Base | Meaning |
| --- | --- | --- |
| Damage | 4 | Damage per hit |
| Range | 16 | Blocks |
| Shot speed | 20 blocks/s | Faster shots dodge less |
| Fire rate | 1 shot/s at 32 RPM | Scales with speed (+10% per Engineer Work Speed) |
| Spread | 1 | Random scatter, reduced by Engineer level |
| Aim prediction | 50% | How far ahead of a moving target it aims, improved by Engineer level |

## Charge

- An Engineer holds **40 charge**.
- Every second it gains **RPM ÷ 16** charge from each spinning Turret near its post (more with Work Speed). At
  32 RPM that's 2 per second, plenty for 1 shot per second.
- A Turret spinning too fast for its charge will fire in bursts.

## Tips

- Post the Engineer right next to the Turret with the Sceptre.
- Feed nuggets with a hopper from a chest, or straight from a Create crushing line.
- An overstressed network stops the Turret.
- Leveling the Engineer is especially worth it for long fights: at level 10 the Turret almost always hits moving targets.
