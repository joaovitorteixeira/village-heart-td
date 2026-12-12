package dev.jvthecoder.tdcore.wave;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import dev.jvthecoder.tdcore.wave.goal.FollowLaneGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Everything the Wave Director attaches to a mob it spawns. The data lives in the mob's persistent
 * NBT under {@value #TAG}, so it survives chunk unloads and restarts; AI goals are re-added each time
 * the mob joins a level, since goals aren't saved.
 */
public final class WaveMobs {
    public static final String TAG = "tdcore_wave";
    private static final ResourceLocation HEALTH_SCALING = TdCore.id("wave_health_scaling");
    private static final ResourceLocation DAMAGE_SCALING = TdCore.id("wave_damage_scaling");
    private static final ResourceLocation ARMORED = TdCore.id("wave_armored");
    private static final ResourceLocation SWIFT = TdCore.id("wave_swift");
    /** Share of a Sappers wave that goes for units and walls first. */
    private static final float SAPPER_CHANCE = 0.25F;

    private WaveMobs() {
    }

    /**
     * Tags a freshly spawned mob as part of round {@code round}, applies round scaling and the wave's
     * modifiers, and fills its health. Call after {@code finalizeSpawn} and before adding it to the level.
     */
    public static void prepare(Mob mob, int round, @Nullable BlockPos portal, int waypoint,
                               List<WaveModifier> modifiers, boolean splitChild) {
        CompoundTag data = new CompoundTag();
        data.putInt("Round", round);
        if (portal != null) {
            data.putLong("Portal", portal.asLong());
        }
        data.putInt("Waypoint", waypoint);
        ListTag mods = new ListTag();
        modifiers.forEach(m -> mods.add(StringTag.valueOf(m.id())));
        data.put("Modifiers", mods);
        data.putBoolean("SplitChild", splitChild);
        data.putBoolean("Sapper", modifiers.contains(WaveModifier.SAPPERS) && mob.getRandom().nextFloat() < SAPPER_CHANCE);
        mob.getPersistentData().put(TAG, data);
        mob.setPersistenceRequired();

        addMultiplier(mob, Attributes.MAX_HEALTH, HEALTH_SCALING, TdConfig.HEALTH_PER_ROUND.get() * round);
        addMultiplier(mob, Attributes.ATTACK_DAMAGE, DAMAGE_SCALING, TdConfig.DAMAGE_PER_ROUND.get() * round);
        if (modifiers.contains(WaveModifier.ARMORED)) {
            addMultiplier(mob, Attributes.ARMOR, ARMORED, 0.5);
        }
        if (modifiers.contains(WaveModifier.SWIFT)) {
            addMultiplier(mob, Attributes.MOVEMENT_SPEED, SWIFT, 0.3);
        }
        if (modifiers.contains(WaveModifier.REGENERATING)) {
            mob.addEffect(new MobEffectInstance(MobEffects.REGENERATION, MobEffectInstance.INFINITE_DURATION, 0, false, true));
        }
        mob.setHealth(mob.getMaxHealth());
    }

    private static void addMultiplier(Mob mob, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null && amount != 0.0) {
            instance.addOrReplacePermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** Wave mobs follow their lane, and fight units as well as players. Sappers go for units first. */
    public static void addGoals(Mob mob) {
        mob.goalSelector.addGoal(3, new FollowLaneGoal(mob));
        mob.targetSelector.addGoal(isSapper(mob) ? 1 : 3, new NearestAttackableTargetGoal<>(mob, UnitEntity.class, true));
    }

    // ---- Reading the tag ---------------------------------------------------------------------

    public static boolean isWaveMob(Entity entity) {
        return entity.getPersistentData().contains(TAG, Tag.TAG_COMPOUND);
    }

    /** The mob's live wave tag. Only call on wave mobs. */
    private static CompoundTag data(Entity entity) {
        return entity.getPersistentData().getCompound(TAG);
    }

    public static int round(Entity entity) {
        return data(entity).getInt("Round");
    }

    @Nullable
    public static BlockPos portal(Entity entity) {
        CompoundTag data = data(entity);
        return data.contains("Portal") ? BlockPos.of(data.getLong("Portal")) : null;
    }

    public static int waypoint(Entity entity) {
        return data(entity).getInt("Waypoint");
    }

    public static void setWaypoint(Entity entity, int index) {
        data(entity).putInt("Waypoint", index);
    }

    public static boolean hasModifier(Entity entity, WaveModifier modifier) {
        ListTag mods = data(entity).getList("Modifiers", Tag.TAG_STRING);
        for (int i = 0; i < mods.size(); i++) {
            if (modifier.id().equals(mods.getString(i))) {
                return true;
            }
        }
        return false;
    }

    public static List<WaveModifier> modifiers(Entity entity) {
        ListTag mods = data(entity).getList("Modifiers", Tag.TAG_STRING);
        return mods.stream().map(Tag::getAsString).map(WaveModifier::byId).filter(m -> m != null).toList();
    }

    public static boolean isSapper(Entity entity) {
        return data(entity).getBoolean("Sapper");
    }

    public static boolean isSplitChild(Entity entity) {
        return data(entity).getBoolean("SplitChild");
    }
}
