# The Heart of the Village

The Heart is the block you defend. When it falls, you lose.

- **200 HP.** Its health is shown in the round panel at the top left of the screen. Right-click it to see its status.
- **Monsters go for it.** Wave monsters follow their lane to it. Other monsters within 32 blocks that have nothing
  else to fight walk to it too.
- **Contact damage.** A monster touching the Heart damages it once per second, by that monster's attack damage.
- **One per world.** Placing it starts the run.
- **Locked in place** once round 1 starts: it can't be mined.
- **Start button.** Sneak + use with an empty hand during Preparation to start the round now.

## Losing

When the Heart reaches 0 HP it breaks and the server announces it. What happens next depends on the server setting
`defeatMode`:

- **End run** (default): all wave monsters vanish and the run is over. Place a new Heart to start again from round 1.
- **Restart round**: the Heart comes back with half its HP and the round you lost starts again after Preparation.
