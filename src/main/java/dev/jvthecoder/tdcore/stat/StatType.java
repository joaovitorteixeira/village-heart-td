package dev.jvthecoder.tdcore.stat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.TdApi;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One stat a unit can have. Stats live in the {@code tdcore:stat_type} registry, so compat modules
 * add their own the same way vanilla content is added (for example a Create stat tied to rotational
 * power). The core stats are the constants below; {@link TdApi} registers them.
 */
public final class StatType {
    public static final StatType MAX_HEALTH = new StatType("max_health");
    public static final StatType ARMOR = new StatType("armor");
    public static final StatType DAMAGE = new StatType("damage");
    /** Attacks per second. */
    public static final StatType ATTACK_SPEED = new StatType("attack_speed");
    /** Blocks. Guard radius around the post for melee units, firing range for ranged units and casters. */
    public static final StatType RANGE = new StatType("range");
    /** Vanilla movement speed attribute units (0.3 is about a villager's walk). */
    public static final StatType MOVEMENT_SPEED = new StatType("movement_speed");
    /** Health restored per second. */
    public static final StatType HEALTH_REGEN = new StatType("health_regen");
    public static final StatType MAX_MANA = new StatType("max_mana");
    /** Mana restored per second. */
    public static final StatType MANA_REGEN = new StatType("mana_regen");
    /** Bonus to spell damage: 0.1 means +10%. */
    public static final StatType SPELL_POWER = new StatType("spell_power");
    /** Bonus to work speed (Engineers, chores): 0.1 means +10%. */
    public static final StatType WORK_SPEED = new StatType("work_speed");
    /** Chance (0 to 1) to block a hit from the front while holding a shield. Capped at {@link #MAX_BLOCK_CHANCE}. */
    public static final StatType BLOCK_CHANCE = new StatType("block_chance");
    /** Blocks. Monsters this close that are attacking someone else switch to this unit. 0 = no taunt. */
    public static final StatType TAUNT_RADIUS = new StatType("taunt_radius");

    // Machine stats (Turrets now; other towers later). Upgrades will add StatModifiers to them.
    /** Projectile speed in blocks per tick (1.0 = 20 blocks per second). Slow shots can miss fast mobs. */
    public static final StatType PROJECTILE_SPEED = new StatType("projectile_speed");
    /** Shots per second at the reference power (for Create Turrets: at 32 RPM). */
    public static final StatType FIRE_RATE = new StatType("fire_rate");
    /** Random spread of each shot, in vanilla inaccuracy units (0 = perfect aim; a skeleton on Hard is 2). */
    public static final StatType SPREAD = new StatType("spread");
    /**
     * How much a machine leads a moving target: 0 aims where it is, 1 aims where it will be if it keeps
     * moving the same way. A mob that turns or speeds up can still dodge.
     */
    public static final StatType AIM_PREDICTION = new StatType("aim_prediction");

    public static final double MAX_BLOCK_CHANCE = 0.9;

    /**
     * Reads a stat id from JSON or NBT. A bare name ({@code "armor"}) means {@code tdcore:armor}, so
     * data packs and saves stay short; compat stats use their full id ({@code "mymod:heat"}).
     */
    public static final Codec<StatType> CODEC = Codec.STRING.comapFlatMap(
            name -> {
                StatType type = byId(name);
                return type != null ? DataResult.success(type) : DataResult.error(() -> "Unknown stat: " + name);
            },
            type -> type.id().getNamespace().equals(TdCore.MOD_ID) ? type.id().getPath() : type.id().toString());

    private final ResourceLocation id;

    public StatType(ResourceLocation id) {
        this.id = id;
    }

    private StatType(String corePath) {
        this(TdCore.id(corePath));
    }

    public ResourceLocation id() {
        return id;
    }

    /** {@code unit.stat.<namespace>.<path>} */
    public String translationKey() {
        return "unit.stat." + id.getNamespace() + "." + id.getPath();
    }

    @Nullable
    public static StatType byId(String name) {
        ResourceLocation id = name.indexOf(':') >= 0 ? ResourceLocation.tryParse(name) : TdCore.id(name);
        return id == null ? null : TdApi.STAT_TYPES.get(id);
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
