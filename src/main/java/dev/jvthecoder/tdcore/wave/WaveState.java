package dev.jvthecoder.tdcore.wave;

/** Where the run is. Reward happens instantly between Combat and the next Preparation. */
public enum WaveState {
    /** No Core placed. */
    IDLE,
    /** Countdown to the next round; players build, explore and trade. */
    PREPARATION,
    /** Mobs spawn from the Portals; the round ends when every wave mob is dead. */
    COMBAT,
    /** The Core fell and the run is over. Placing a new Core starts a new run. */
    DEFEAT
}
