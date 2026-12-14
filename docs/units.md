# Units

Units are villagers that fight for you. They never attack players or each other, and their arrows and spells fly
through friends. (A Cleric's healing potions do hit friends: that's how they heal.)

## Getting units

Place them with the **Recruit Spawn Egg**. A new unit is always a **[Recruit](classes/recruit.md)**. Train it into a
class at a [Barracks](barracks.md).

## How to tell what a unit is

Units dress for their class: an Archer wears the fletcher's feathered hat and holds a bow, a Mage wears the
librarian's red hat and reads its spell book, and so on. The badge on the belt shows its level. See the table in
[Classes](classes/README.md#telling-classes-apart).

## Checking a unit

Right-click a unit with an empty hand to see:

- class, level, XP, health and main stats,
- its resource (mana, arrows, potions or charge), if its class has one,
- training progress, if it's training.

## Posts and guard area

Every unit has a **post**, a block it guards.

- It attacks monsters within its **Range** of the post, and ignores monsters outside it.
- When idle, or if it chases too far (more than 4 blocks past its range), it walks back to its post.
- Move a post with the **Command Sceptre**: use it on the unit, then on a block. The unit goes to the block on the
  face you clicked.
- After training, the post is wherever the unit finished, next to the Barracks. Remember to move it.

## Stats

| Stat | What it does |
| --- | --- |
| Max Health | Hit points |
| Armor | Reduces damage taken, like player armor |
| Damage | Base damage of its attacks |
| Attack Speed | Attacks per second (1.0 = one per second, 0.25 = one every 4 seconds) |
| Range | Radius of its guard area around the post, in blocks |
| Movement Speed | Walking speed |
| Health Regen | HP healed per second |
| Max Mana / Mana Regen | Mage mana pool and mana per second |
| Spell Power | Not used yet (*coming later*) |
| Work Speed | Engineers: faster Turret fire and charge (+0.1 = +10%) |
| Block Chance | With a shield: chance to block a hit from the front (max 90%) |
| Taunt Radius | Pulls monsters within this many blocks onto itself every 2 seconds |

Stats come from the unit's class and grow every level. Each class page lists its numbers.

## Levels

- Units earn **10 XP per kill**.
- Next level needs **20 + 10 × current level** XP (30 XP for level 2, 120 XP for level 10).
- Max level is **10**. Each level adds the class's per-level stats.
- Support units (Cleric) level by healing: each throw earns XP based on potion strength.

## Resources

Some classes run on a resource instead of (or as well as) cooldowns. A unit that runs out stops attacking until it
refills. Only one resource per class:

| Resource | Class | Refills from |
| --- | --- | --- |
| Arrows | Archer | Slow regen, plus arrows in containers within 3 blocks of its post |
| Healing potions | Cleric | Very slow regen, plus Healing potions in containers within 3 blocks of its post |
| Mana | Apprentice Mage | Mana regen every second, plus Source Jars within 3 blocks of post (Ars Nouveau) |
| Charge | Engineer | Spinning Turrets near its post |

"Containers" means chests, barrels or anything else hoppers can pull from. Keep them stocked: it's the easiest way
to keep a strong defense running.

## Health and death

Units heal by their Health Regen every second, and Clerics heal them faster. A unit that dies is gone, with its
level. Protect your veterans.
