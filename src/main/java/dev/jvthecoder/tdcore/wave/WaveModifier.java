package dev.jvthecoder.tdcore.wave;

import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Wave modifiers from the design doc. From round 5 each wave rolls some from this weighted pool,
 * so no single strategy wins every round.
 */
public enum WaveModifier {
    /** +50% armor. Counters physical damage builds. */
    ARMORED(3),
    /** +30% movement speed. Counters slow, short-range towers. */
    SWIFT(3),
    /** -50% magic damage taken. Counters mage spam. */
    WARDED(2),
    /** Heals over time. Counters low DPS lines. */
    REGENERATING(2),
    /** Some mobs go for units and walls first. Counters pure wall defenses. */
    SAPPERS(2),
    /** Spawns small mobs on death. Counters single-target towers. */
    SPLITTING(2);

    private final int weight;

    WaveModifier(int weight) {
        this.weight = weight;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "wave_modifier.tdcore." + id();
    }

    @Nullable
    public static WaveModifier byId(String id) {
        for (WaveModifier m : values()) {
            if (m.id().equals(id)) {
                return m;
            }
        }
        return null;
    }

    /** Rolls {@code count} different modifiers, weighted. */
    public static List<WaveModifier> roll(RandomSource random, int count) {
        List<WaveModifier> pool = new ArrayList<>(List.of(values()));
        List<WaveModifier> picked = new ArrayList<>();
        while (picked.size() < count && !pool.isEmpty()) {
            int total = pool.stream().mapToInt(m -> m.weight).sum();
            int roll = random.nextInt(total);
            for (WaveModifier m : pool) {
                roll -= m.weight;
                if (roll < 0) {
                    picked.add(m);
                    pool.remove(m);
                    break;
                }
            }
        }
        return picked;
    }
}
