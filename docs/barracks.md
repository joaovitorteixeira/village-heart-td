# Barracks and training

## The Barracks Board

The **Barracks Board** is where units live and train.

- **Beds within 8 blocks** of the board are its housing. Each bed houses **one** unit.
- Right-click the board with an empty hand to see how many beds are used, and who is training.
- A unit that trained there lives there. A Recruit training there takes a bed as well.

More beds, more units. If the board says *no beds*, place some nearby.

## Training a Recruit

Training works by **handing a Recruit its gear**. Hold an item and right-click the Recruit: the item goes straight
into its hands (you see it holding it), and it keeps that exact item, enchantments included, for the rest of its
life. When the Recruit holds a full **kit**, it starts training as that class.

| Class | Kit | Coins | Time |
| --- | --- | --- | --- |
| [Soldier](classes/soldier.md) | Any sword | 20 | 30 s |
| [Soldier (shielded)](classes/soldier.md) | Any sword + a shield | 20 | 30 s |
| [Archer](classes/archer.md) | A bow or crossbow | 30 | 40 s |
| [Cleric](classes/cleric.md) | A brewing stand | 40 | 50 s |
| [Apprentice Mage](classes/apprentice-mage.md) | Any Ars Nouveau spell book | 120 | 2 min |
| [Engineer](classes/engineer.md) | A Create wrench | 40 | 40 s |

Coins come from clearing waves; see [Waves](waves.md#rewards). Creative mode skips the coin requirement.

- **Soldier (shielded):** give a sword (it starts training as Soldier), then a shield: the training switches to
  the shielded variant. Shield first works too: the Recruit holds it and waits for a sword.
- **Better gear, better unit:** a Sharpness sword hits harder, a Power bow shoots harder, and a Mage casts the spell
  selected in its book (see [Apprentice Mage](classes/apprentice-mage.md)).
- **Swapping:** give a trained unit a new item of its own kit (a better sword for a Soldier) and it swaps, giving you
  the old one back. A trained unit can't change class.
- **Death:** a unit drops the items you gave it when it dies.

Training starts if:

1. a Barracks Board is **within 16 blocks** of the Recruit,
2. that Barracks has a **free bed**.

The Recruit walks to the board, and the timer only runs while it's **within 3 blocks of the board**. When done, it
becomes its new class at level 1 with a full resource pool, and guards the spot where it finished.

Right-click a training Recruit with an empty hand to see its progress.

## Tips

- Put the board close to the front so newly trained units don't have far to walk to their post.
- Keep spare beds: a full Barracks refuses new trainees.
