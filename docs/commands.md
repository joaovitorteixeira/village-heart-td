# Commands and server settings

## Commands

| Command | Who | What |
| --- | --- | --- |
| `/td status` | Everyone | Current round, phase, monsters left and Heart HP |
| `/td start` | Operators | End Preparation now |
| `/td round <n>` | Operators | Make round *n* the next round, starting in 10 seconds |
| `/td prep <seconds>` | Operators | During Preparation, set the time left |
| `/td killwave` | Operators | Remove every wave monster |
| `/td reset` | Operators | Reset the run. Place a new Heart and Portals afterwards |

## Server settings

The server owner can change these in `world/serverconfig/tdcore-server.toml` (created on first start).

| Setting | Default | Meaning |
| --- | --- | --- |
| `preparationSeconds` | 600 | Length of Preparation |
| `pauseWhenEmpty` | true | Freeze the round while nobody is online |
| `defeatMode` | `END_RUN` | `END_RUN` or `RESTART_ROUND` (see [the Heart](heart.md#losing)) |
| `restartCoreHealth` | 0.5 | With `RESTART_ROUND`, the Heart's HP when it comes back |
| `countPerRound` | 0.15 | Extra monsters per round |
| `countPerExtraPlayer` | 0.5 | Extra monsters per online player after the first |
| `healthPerRound` | 0.08 | Extra monster health per round |
| `damagePerRound` | 0.05 | Extra monster damage per round |
| `modifiersFromRound` | 5 | First round with wave modifiers |
| `maxLiveMobs` | 60 | Most wave monsters alive at once |
| `portalMinDistance` | 24 | Closest a Portal can be to the Heart |
| `portalUnlockRounds` | 1, 6, 11, 21 | Round each Portal opens, in placement order |
| `mobsBreakBlocks` | true | Monsters break blocks blocking their lane |
| `maxDigTicks` | 400 | Longest a monster takes to break one block (20 ticks = 1 s) |
