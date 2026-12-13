package dev.jvthecoder.tdcore.wave.role;

/**
 * How good a role's gear is, by round: 0 wood/leather (1–4), 1 stone/chainmail (5–9), 2 iron (10–19),
 * 3 diamond (20–29), 4 netherite (30+).
 */
public final class GearTier {
    public static final int MAX = 4;
    private static final int[] FIRST_ROUND = {1, 5, 10, 20, 30};

    private GearTier() {
    }

    public static int forRound(int round) {
        for (int tier = MAX; tier > 0; tier--) {
            if (round >= FIRST_ROUND[tier]) {
                return tier;
            }
        }
        return 0;
    }
}
