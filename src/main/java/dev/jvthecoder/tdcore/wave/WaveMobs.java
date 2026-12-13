package dev.jvthecoder.tdcore.wave;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.wave.goal.FollowLaneGoal;
import dev.jvthecoder.tdcore.wave.role.EnemyRole;
import dev.jvthecoder.tdcore.wave.role.EnemyRoles;
import dev.jvthecoder.tdcore.wave.role.GearTier;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.ItemStack;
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
    private static final int REGEAR_TICKS = 40;

    private WaveMobs() {
    }

    /**
     * Tags a freshly spawned mob as part of round {@code round}, applies round scaling and the wave's
     * modifiers, and fills its health. Call after {@code finalizeSpawn} and before adding it to the level.
     */
    public static void prepare(Mob mob, int round, @Nullable BlockPos portal, int waypoint,
                               List<WaveModifier> modifiers, boolean splitChild) {
        prepare(mob, round, portal, waypoint, modifiers, splitChild, null);
    }

    /** As above, and gives the mob an enemy role: its gear, stats, name and behaviours. */
    public static void prepare(Mob mob, int round, @Nullable BlockPos portal, int waypoint,
                               List<WaveModifier> modifiers, boolean splitChild, @Nullable EnemyRole role) {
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
        if (role != null) {
            data.putString("Role", role.id().toString());
        }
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
        if (role != null) {
            applyRole(mob, role, round);
        }
        mob.setHealth(mob.getMaxHealth());
    }

    private static void applyRole(Mob mob, EnemyRole role, int round) {
        for (EnemyRole.AttributeEntry entry : role.attributes()) {
            AttributeInstance instance = mob.getAttribute(entry.attribute());
            if (instance != null) {
                ResourceLocation id = TdCore.id("role_" + entry.attribute().unwrapKey().map(k -> k.location().getPath()).orElse("attribute"));
                instance.addOrReplacePermanentModifier(new AttributeModifier(id, entry.amount(), entry.operation()));
            }
        }
        int gearTier = GearTier.forRound(round);
        for (EquipmentSlot slot : role.equipment().keySet()) {
            mob.setItemSlot(slot, role.gear(slot, gearTier));
            mob.setDropChance(slot, 0.0F);
        }
        mob.setCustomName(role.displayName());
        mob.setCustomNameVisible(false);
        for (EnemyBehavior behavior : role.behaviors()) {
            behavior.onSpawn(mob, round);
        }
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
        EnemyRole role = role(mob);
        if (role != null) {
            if (!role.removeGoals().isEmpty()) {
                mob.goalSelector.removeAllGoals(goal -> role.removeGoals().contains(goal.getClass().getSimpleName()));
            }
            for (EnemyBehavior behavior : role.behaviors()) {
                behavior.addGoals(mob);
            }
        }
    }

    /**
     * True if a wave mob should drop this target: it fights in melee and has no full path to it (the target
     * is behind a wall or up a tower). Ranged mobs keep shooting over walls. Without this, an archer behind a
     * wall pulls a digging zombie away from the wall it is breaking, and the zombie just stands there.
     */
    public static boolean cannotReach(Mob mob, LivingEntity target) {
        if (mob instanceof RangedAttackMob || mob instanceof SpellcasterIllager) {
            return false;
        }
        if (mob.distanceToSqr(target) <= 4.0) {
            return false; // close enough to hit
        }
        Path path = mob.getNavigation().createPath(target, 0);
        return path == null || !path.canReach();
    }

    /** Every server tick for wave mobs with a role: runs behaviours and gives back hand gear a mob put away. */
    public static void tickRole(Mob mob) {
        EnemyRole role = role(mob);
        if (role == null) {
            return;
        }
        for (EnemyBehavior behavior : role.behaviors()) {
            behavior.tick(mob);
        }
        if (mob.tickCount % REGEAR_TICKS == 0 && !mob.isUsingItem() && !(mob instanceof Witch witch && witch.isDrinkingPotion())) {
            int gearTier = GearTier.forRound(round(mob));
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
                ItemStack gear = role.gear(slot, gearTier);
                if (!gear.isEmpty() && mob.getItemBySlot(slot).isEmpty()) {
                    mob.setItemSlot(slot, gear);
                    mob.setDropChance(slot, 0.0F);
                }
            }
        }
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

    /** The mob's enemy role, or null for a plain wave mob (or a role removed by a data pack reload). */
    @Nullable
    public static EnemyRole role(Entity entity) {
        if (!isWaveMob(entity)) {
            return null;
        }
        CompoundTag data = data(entity);
        return data.contains("Role") ? EnemyRoles.get(ResourceLocation.tryParse(data.getString("Role"))) : null;
    }

    public static boolean hasBehavior(Entity entity, Class<? extends EnemyBehavior> type) {
        EnemyRole role = role(entity);
        return role != null && role.behaviors().stream().anyMatch(type::isInstance);
    }

    /** The saved wave tag, where behaviours keep per-mob state (cooldowns, fuses). Only call on wave mobs. */
    public static CompoundTag roleData(Entity entity) {
        return data(entity);
    }
}
