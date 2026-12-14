# Soldier

Melee fighter. Sword only, or sword and shield — the kit you give determines the role.

**Train:** give it any sword, 30 seconds at a Barracks. Add a shield (in either order) for the shielded variant.

**Looks like:** a weaponsmith (eye patch, black apron) holding an iron sword.

## Sword only (DPS)

| Stat | Level 1 | Per level | Level 10 |
| --- | --- | --- | --- |
| Max Health | 24 | +2 | 42 |
| Armor | 4 | | 4 |
| Damage | 2 | +0.5 | 6.5 |
| Attack Speed | 1.0 | +0.05 | 1.45 |
| Range | 12 | | 12 |
| Health Regen | 0.25/s | | 0.25/s |

## Sword + Shield (Tank)

Holding a shield adds a package of stats on top of the base values:

| Bonus | Value |
| --- | --- |
| Max Health | +6 |
| Armor | +4 |
| Damage | −0.5 |
| Attack Speed | −0.2 |
| Movement Speed | −0.03 (a bit slower) |
| Health Regen | +0.05/s |
| Block Chance | 40% (scales to 67% at level 10) |
| Taunt Radius | 6 blocks |

Block chance and taunt are described below. The per-level damage and health bonuses still apply on top.

## Shield block

Hits from **in front** are blocked by chance (Block Chance, at most 90%): no damage, a shield sound, the attacker
is pushed back. Hits from **behind** are never blocked, and damage that ignores shields isn't blocked either.

## Taunt

Every 2 seconds the shielded Soldier pulls monsters within **6 blocks** onto itself: those without a target, and
those attacking another unit or a player. Angry particles show when it taunts.

## Weapon tiers

Give the Soldier a better sword directly (no Barracks needed) to upgrade it. Its level gates what it can hold:

| Sword | Min level |
| --- | --- |
| Stone, Iron, Gold | Any level |
| Diamond | Level 5 |
| Netherite | Level 8 |

The Soldier keeps its current sword and enchantments; the new sword replaces it. The old sword goes back to you.

## How it fights

Attacks any monster within 12 blocks of its post, then walks back. No resource: it fights as long as it lives.

## Tips

- The sword (with its enchantments) is the main damage source — a diamond sword at level 5 is a big jump.
- Shielded variant: put it at the front of the lane so monsters stop to fight it while Archers and Mages fire behind.
- Keep the shielded Soldier facing the lane (its post decides where it stands). Monsters circling behind bypass the
  shield and block chance.
- A Cleric nearby doubles how long either variant lasts.
