# Engineer

*Needs **Create** installed.*

Mans a **Turret**, a Create machine that fires nuggets at monsters. On its own, an Engineer is a weak melee fighter.

**Train:** Wrench, 40 seconds at a Barracks.

| Stat | Level 1 | Per level | Level 10 |
| --- | --- | --- | --- |
| Max Health | 20 | +1.5 | 33.5 |
| Armor | 3 | | 3 |
| Damage | 2 | +0.3 | 4.7 |
| Attack Speed | 0.8 | | 0.8 |
| Range | 8 | | 8 |
| Work Speed | 0 | +0.1 | +0.9 |

## The Turret

- A Create kinetic block. Power it with a **shaft from below**. It draws **4 stress units per RPM**.
- Load it with **iron nuggets** (or any nuggets) by right-clicking with them, or with a hopper or funnel. It holds
  9 stacks. Right-click with an empty hand to see its speed, ammo and whether it's manned.
- It fires only while an **Engineer is posted within 3 blocks** of it.
- Targets the nearest monster within **16 blocks** that it can see.
- **Fire rate:** 1 shot per second at 32 RPM, scaling with speed (64 RPM = 2/s), up to 5 shots per second, and
  +10% per level of the Engineer (Work Speed).
- Each shot uses 1 nugget and 1 of the Engineer's **charge**.

## Charge

- An Engineer holds **40 charge**.
- Every second it gains **RPM ÷ 16** charge from each spinning Turret near its post (more with Work Speed). At
  32 RPM that's 2 per second, plenty for 1 shot per second.
- A Turret spinning too fast for its charge will fire in bursts.

## Tips

- Post the Engineer right next to the Turret with the Baton.
- Feed nuggets with a hopper from a chest, or straight from a Create crushing line.
- An overstressed network stops the Turret.
