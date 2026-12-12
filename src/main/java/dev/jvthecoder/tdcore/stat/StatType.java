package dev.jvthecoder.tdcore.stat;

import org.jetbrains.annotations.Nullable;

/**
 * Every stat a unit can have. Milestone 1 keeps this as an enum; milestone 3 turns it into a
 * registry so compat modules (Ars Nouveau, Create) can add their own stats such as max mana.
 */
public enum StatType {
    MAX_HEALTH("max_health"),
    ARMOR("armor"),
    DAMAGE("damage"),
    /** Attacks per second. */
    ATTACK_SPEED("attack_speed"),
    /** Blocks. For melee units this is the guard radius around their post. */
    RANGE("range"),
    /** Vanilla movement speed attribute units (0.3 is about a villager's walk). */
    MOVEMENT_SPEED("movement_speed"),
    /** Health restored per second. */
    HEALTH_REGEN("health_regen");

    private final String id;

    StatType(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    @Nullable
    public static StatType byId(String id) {
        for (StatType type : values()) {
            if (type.id.equals(id)) {
                return type;
            }
        }
        return null;
    }
}
