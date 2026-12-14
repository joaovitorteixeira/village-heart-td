package dev.jvthecoder.tdcore.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.jvthecoder.tdcore.stat.StatModifier;
import dev.jvthecoder.tdcore.stat.StatSheet;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Fires its ammo as {@link TurretShot}s at the nearest monster in range, while it spins and an Engineer
 * with charge is posted within {@link #CREW_DISTANCE}. Each shot costs the Engineer
 * {@link #CHARGE_PER_SHOT} rotational charge and one item of ammo.
 *
 * <p>Everything about how it shoots is a stat on its own {@link StatSheet}: damage, range,
 * projectile_speed, fire_rate, spread and aim_prediction. {@link #BASE_STATS} are the defaults; turret
 * upgrades (later) are {@link StatModifier}s added with {@link #getStats()}, and they are saved with the
 * block.
 */
public class TurretBlockEntity extends KineticBlockEntity {
    public static final double CREW_DISTANCE = 3.0;
    public static final double CHARGE_PER_SHOT = 1.0;
    /** At this many RPM the turret fires fire_rate shots per second; double the speed, double the rate. */
    public static final float REFERENCE_RPM = 32.0F;
    public static final Map<StatType, Double> BASE_STATS = Map.of(
            StatType.DAMAGE, 4.0,
            StatType.RANGE, 16.0,
            StatType.PROJECTILE_SPEED, 1.0,
            StatType.FIRE_RATE, 1.0,
            StatType.SPREAD, 1.0,
            StatType.AIM_PREDICTION, 0.5);
    private static final int MIN_INTERVAL = 4;
    private static final int STATION_REFRESH = 10;
    private static final int MAX_INTERVAL = 100;
    private static final TagKey<Item> NUGGETS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuggets"));

    // Upgrade modifier ids
    private static final ResourceLocation MOD_AIM    = ResourceLocation.fromNamespaceAndPath("tdcore", "upgrade_aim");
    private static final ResourceLocation MOD_SPREAD = ResourceLocation.fromNamespaceAndPath("tdcore", "upgrade_spread");
    private static final ResourceLocation MOD_RATE   = ResourceLocation.fromNamespaceAndPath("tdcore", "upgrade_rate");
    private static final ResourceLocation MOD_RANGE  = ResourceLocation.fromNamespaceAndPath("tdcore", "upgrade_range");
    private static final ResourceLocation MOD_DAMAGE = ResourceLocation.fromNamespaceAndPath("tdcore", "upgrade_damage");

    /**
     * Each Create item that can be right-clicked into the Turret, the modifier it applies, and a
     * description shown in the status message.
     */
    public record UpgradeEntry(String itemId, List<StatModifier> modifiers, String descKey) {}

    public static final List<UpgradeEntry> UPGRADES = List.of(
            new UpgradeEntry("create:precision_mechanism", List.of(
                    new StatModifier(MOD_AIM,    StatType.AIM_PREDICTION, StatModifier.Operation.FLAT, 0.4),
                    new StatModifier(MOD_SPREAD, StatType.SPREAD,         StatModifier.Operation.FLAT, -0.4)), "message.tdcore.turret_upgrade_aim"),
            new UpgradeEntry("create:electron_tube",       List.of(
                    new StatModifier(MOD_RATE,   StatType.FIRE_RATE,      StatModifier.Operation.FLAT, 0.5)), "message.tdcore.turret_upgrade_rate"),
            new UpgradeEntry("create:polished_rose_quartz", List.of(
                    new StatModifier(MOD_RANGE,  StatType.RANGE,          StatModifier.Operation.FLAT, 8.0)), "message.tdcore.turret_upgrade_range"),
            new UpgradeEntry("create:brass_ingot",         List.of(
                    new StatModifier(MOD_DAMAGE, StatType.DAMAGE,         StatModifier.Operation.FLAT, 3.0)), "message.tdcore.turret_upgrade_damage")
    );

    private final StatSheet stats = new StatSheet();
    private final ItemStackHandler ammo = new ItemStackHandler(9) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isAmmo(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final ItemStackHandler upgrades = new ItemStackHandler(UPGRADES.size()) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isUpgrade(stack) != null;
        }

        @Override
        protected void onContentsChanged(int slot) {
            rebuildUpgrades();
        }
    };
    private int cooldown = 0;
    private boolean manned = false; // server-computed, synced to client for the screen

    public TurretBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        stats.setAllBase(BASE_STATS);
    }

    /** True when an Engineer with a post within {@link #CREW_DISTANCE} is present; synced to clients. */
    public boolean isManned() {
        return manned;
    }

    /** The Turret's stats. Add a StatModifier here to upgrade it; it is saved with the block. */
    public StatSheet getStats() {
        return stats;
    }

    public static boolean isAmmo(ItemStack stack) {
        return stack.is(Items.IRON_NUGGET) || stack.is(NUGGETS);
    }

    public ItemStackHandler getAmmo() {
        return ammo;
    }

    public int countAmmo() {
        int total = 0;
        for (int i = 0; i < ammo.getSlots(); i++) {
            total += ammo.getStackInSlot(i).getCount();
        }
        return total;
    }

    public ItemStackHandler getUpgrades() {
        return upgrades;
    }

    /** The UpgradeEntry matching this stack, or null if it's not an upgrade item. */
    @Nullable
    public static UpgradeEntry isUpgrade(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        String id = stack.getItemHolder().unwrapKey().map(k -> k.location().toString()).orElse("");
        for (UpgradeEntry e : UPGRADES) {
            if (e.itemId().equals(id)) {
                return e;
            }
        }
        return null;
    }

    /**
     * Tries to insert {@code stack} into the first free upgrade slot that accepts it.
     * Returns true if the item was installed (slot opened, modifiers applied).
     */
    public boolean installUpgrade(ItemStack stack) {
        UpgradeEntry entry = isUpgrade(stack);
        if (entry == null) {
            return false;
        }
        // Only one copy of each upgrade at a time: reject if already installed.
        for (int i = 0; i < upgrades.getSlots(); i++) {
            if (upgrades.getStackInSlot(i).is(stack.getItem())) {
                return false;
            }
        }
        for (int i = 0; i < upgrades.getSlots(); i++) {
            ItemStack rest = upgrades.insertItem(i, stack.copyWithCount(1), false);
            if (rest.isEmpty()) {
                return true; // onContentsChanged fires rebuildUpgrades
            }
        }
        return false;
    }

    /**
     * Removes and returns the first installed upgrade item (or empty if none), called on sneak+right-click.
     */
    public ItemStack removeFirstUpgrade() {
        for (int i = 0; i < upgrades.getSlots(); i++) {
            ItemStack held = upgrades.getStackInSlot(i);
            if (!held.isEmpty()) {
                upgrades.setStackInSlot(i, ItemStack.EMPTY);
                return held; // onContentsChanged fires rebuildUpgrades
            }
        }
        return ItemStack.EMPTY;
    }

    /** Names of installed upgrades, for display in the status message. */
    public List<String> installedUpgradeKeys() {
        List<String> keys = new java.util.ArrayList<>();
        for (int i = 0; i < upgrades.getSlots(); i++) {
            ItemStack held = upgrades.getStackInSlot(i);
            if (!held.isEmpty()) {
                UpgradeEntry e = isUpgrade(held);
                if (e != null) keys.add(e.descKey());
            }
        }
        return keys;
    }

    private void rebuildUpgrades() {
        stats.removeModifier(MOD_AIM);
        stats.removeModifier(MOD_SPREAD);
        stats.removeModifier(MOD_RATE);
        stats.removeModifier(MOD_RANGE);
        stats.removeModifier(MOD_DAMAGE);
        for (int i = 0; i < upgrades.getSlots(); i++) {
            UpgradeEntry e = isUpgrade(upgrades.getStackInSlot(i));
            if (e != null) {
                e.modifiers().forEach(stats::addModifier);
            }
        }
        setChanged();
        sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (level.getGameTime() % STATION_REFRESH == 0) {
            UnitEntity crew = findEngineer();
            if (crew != null) {
                crew.holdStation(STATION_REFRESH * 2); // the Engineer stays here instead of chasing monsters
            }
            boolean nowManned = crew != null;
            if (nowManned != manned) {
                manned = nowManned;
                sendData();
            }
        }
        if (getSpeed() == 0 || isOverStressed()) {
            return;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        UnitEntity engineer = findEngineer();
        if (engineer == null || engineer.getResourceAmount() < CHARGE_PER_SHOT) {
            return;
        }
        Monster target = findTarget(serverLevel);
        if (target == null) {
            return;
        }
        ItemStack shot = takeOneAmmo();
        if (shot.isEmpty()) {
            return;
        }
        engineer.trySpendResource(CHARGE_PER_SHOT);
        fire(serverLevel, engineer, target, shot);
        cooldown = intervalTicks(engineer);
    }

    /** Ticks between shots: fire_rate at {@link #REFERENCE_RPM}, scaled by speed and the Engineer's work_speed. */
    public int intervalTicks(@Nullable UnitEntity engineer) {
        double workSpeed = engineer == null ? 1.0 : 1.0 + engineer.getStats().get(StatType.WORK_SPEED);
        double shotsPerSecond = stats.get(StatType.FIRE_RATE) * Math.abs(getSpeed()) / REFERENCE_RPM * workSpeed;
        return (int) Math.max(MIN_INTERVAL, Math.min(MAX_INTERVAL, Math.round(20.0 / Math.max(0.01, shotsPerSecond))));
    }

    /** An Engineer (a unit whose class resource is rotational charge) posted within {@link #CREW_DISTANCE}. */
    @Nullable
    public UnitEntity findEngineer() {
        if (level == null) {
            return null;
        }
        Vec3 center = Vec3.atCenterOf(worldPosition);
        return level.getEntitiesOfClass(UnitEntity.class, new AABB(worldPosition).inflate(CREW_DISTANCE + 2),
                        u -> u.isAlive() && !u.isTraining() && RotationalChargeResource.usesIt(u)
                                && u.getPost() != null && Vec3.atCenterOf(u.getPost()).distanceTo(center) <= CREW_DISTANCE)
                .stream().findFirst().orElse(null);
    }

    @Nullable
    private Monster findTarget(ServerLevel level) {
        Vec3 muzzle = muzzle();
        double range = stats.get(StatType.RANGE);
        return level.getEntitiesOfClass(Monster.class, new AABB(worldPosition).inflate(range), m -> m.isAlive()
                        && m.position().distanceTo(muzzle) <= range && canSee(level, muzzle, m.getBoundingBox().getCenter()))
                .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(muzzle))).orElse(null);
    }

    private boolean canSee(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() == HitResult.Type.MISS;
    }

    private ItemStack takeOneAmmo() {
        for (int i = 0; i < ammo.getSlots(); i++) {
            ItemStack taken = ammo.extractItem(i, 1, false);
            if (!taken.isEmpty()) {
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }

    private Vec3 muzzle() {
        return Vec3.atCenterOf(worldPosition).add(0, 0.8, 0);
    }

    /**
     * Launches a {@link TurretShot} at the target's body. With aim_prediction above 0 it aims ahead of a
     * moving target by that fraction of its travel during the shot's flight.
     */
    private void fire(ServerLevel level, UnitEntity engineer, Monster target, ItemStack item) {
        Vec3 muzzle = muzzle();
        double speed = Math.max(0.1, stats.get(StatType.PROJECTILE_SPEED));
        // Engineer level reduces spread (negative per_level spread value) and improves aim prediction.
        double spread = Math.max(0, stats.get(StatType.SPREAD) + engineer.getStats().get(StatType.SPREAD));
        double aimPred = Mth.clamp(stats.get(StatType.AIM_PREDICTION) + engineer.getStats().get(StatType.AIM_PREDICTION), 0, 1);
        Vec3 aimAt = target.getBoundingBox().getCenter();
        double flightTicks = aimAt.distanceTo(muzzle) / speed;
        aimAt = aimAt.add(target.getDeltaMovement().multiply(1, 0, 1).scale(flightTicks * aimPred));
        Vec3 aim = aimAt.subtract(muzzle);

        TurretShot shot = CreateCompat.TURRET_SHOT.get().create(level);
        if (shot == null) {
            return;
        }
        shot.setItem(item);
        shot.setPos(muzzle);
        shot.setOwner(engineer); // kills give the Engineer XP; units and players are never hit
        shot.configure((float) stats.get(StatType.DAMAGE), (int) Math.ceil(stats.get(StatType.RANGE) * 1.5 / speed) + 10);
        shot.shoot(aim.x, aim.y, aim.z, (float) speed, (float) spread);
        level.addFreshEntity(shot);
        level.playSound(null, worldPosition, SoundEvents.CROSSBOW_SHOOT, SoundSource.BLOCKS, 0.8F, 1.4F);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Ammo", ammo.serializeNBT(registries));
        tag.put("Upgrades", upgrades.serializeNBT(registries));
        tag.putBoolean("Manned", manned);
        if (!clientPacket) {
            tag.put("Stats", stats.save());
            tag.putInt("Cooldown", cooldown);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        ammo.deserializeNBT(registries, tag.getCompound("Ammo"));
        if (tag.contains("Upgrades")) {
            upgrades.deserializeNBT(registries, tag.getCompound("Upgrades"));
        }
        manned = tag.getBoolean("Manned");
        stats.setAllBase(BASE_STATS);
        rebuildUpgrades();
        if (!clientPacket) {
            if (tag.contains("Stats")) {
                stats.load(tag.getCompound("Stats"));
                stats.setAllBase(BASE_STATS);
            }
            cooldown = tag.getInt("Cooldown");
        }
    }
}
