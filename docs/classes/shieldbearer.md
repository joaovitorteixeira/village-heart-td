# Shieldbearer

The tank: sword and shield. Blocks hits from the front and pulls monsters onto itself.

**Train:** give it any sword and a shield (in either order), 40 seconds at a Barracks. It keeps both.

**Looks like:** an armorer (iron welding mask) holding a sword, with a shield at its left side.

| Stat | Level 1 | Per level | Level 10 |
| --- | --- | --- | --- |
| Max Health | 30 | +3 | 57 |
| Armor | 8 | +0.5 | 12.5 |
| Damage | 2 | +0.3 | 4.7 |
| Attack Speed | 0.8 | | 0.8 |
| Range | 10 | | 10 |
| Movement Speed | 0.27 (a bit slow) | | 0.27 |
| Health Regen | 0.3/s | | 0.3/s |
| Block Chance | 40% | +3% | 67% |
| Taunt Radius | 6 | | 6 |

## Shield block

Hits from **in front** of it are blocked by chance (Block Chance, at most 90%): no damage, a shield sound, and the
attacker is pushed back. Hits from **behind** are never blocked, and neither is damage that ignores shields.

## Taunt

Every 2 seconds it pulls monsters within **6 blocks** onto itself: those without a target, and those attacking
another unit or a player. Angry particles show when it taunts.

## Tips

- Put it at the front of the lane, with Archers and a Mage behind it: monsters stop to fight it while the others
  shoot.
- Keep it facing the lane (its post decides where it stands). Monsters that walk around it can hit its back.
- A Cleric nearby keeps it up much longer.
