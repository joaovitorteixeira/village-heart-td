package dev.jvthecoder.tdcore.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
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

/**
 * Fires one nugget per shot at the nearest monster within {@link #RANGE}, while it spins and an Engineer
 * with charge is posted within {@link #CREW_DISTANCE}. Time between shots shrinks with speed and with
 * the Engineer's work_speed. Each shot costs the Engineer {@link #CHARGE_PER_SHOT} rotational charge.
 */
public class TurretBlockEntity extends KineticBlockEntity {
    public static final double RANGE = 16.0;
    public static final double CREW_DISTANCE = 3.0;
    public static final double CHARGE_PER_SHOT = 1.0;
    /** At this many RPM the turret fires once a second; double the speed, double the rate. */
    private static final float RPM_FOR_ONE_SHOT_PER_SECOND = 32.0F;
    private static final int MIN_INTERVAL = 4;
    private static final int MAX_INTERVAL = 100;
    private static final float VELOCITY = 2.0F;
    private static final TagKey<Item> NUGGETS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuggets"));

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
    private int cooldown = 0;

    public TurretBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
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

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel) || getSpeed() == 0 || isOverStressed()) {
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
        if (target == null || !takeOneAmmo()) {
            return;
        }
        engineer.trySpendResource(CHARGE_PER_SHOT);
        fire(serverLevel, engineer, target);
        double workSpeed = 1.0 + engineer.getStats().get(StatType.WORK_SPEED);
        float shotsPerSecond = (float) (Math.abs(getSpeed()) / RPM_FOR_ONE_SHOT_PER_SECOND * workSpeed);
        cooldown = Math.max(MIN_INTERVAL, Math.min(MAX_INTERVAL, Math.round(20.0F / Math.max(0.01F, shotsPerSecond))));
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
        return level.getEntitiesOfClass(Monster.class, new AABB(worldPosition).inflate(RANGE), m -> m.isAlive()
                        && m.position().distanceTo(muzzle) <= RANGE && canSee(level, muzzle, m.getEyePosition()))
                .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(muzzle))).orElse(null);
    }

    private boolean canSee(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() == HitResult.Type.MISS;
    }

    private boolean takeOneAmmo() {
        for (int i = 0; i < ammo.getSlots(); i++) {
            if (!ammo.extractItem(i, 1, false).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private Vec3 muzzle() {
        return Vec3.atCenterOf(worldPosition).add(0, 0.8, 0);
    }

    private void fire(ServerLevel level, UnitEntity engineer, Monster target) {
        Vec3 muzzle = muzzle();
        Arrow shot = new Arrow(level, muzzle.x, muzzle.y, muzzle.z, new ItemStack(Items.ARROW), null);
        shot.setOwner(engineer); // so unit projectiles never hit units or players
        shot.pickup = AbstractArrow.Pickup.DISALLOWED;
        shot.setBaseDamage((3.0 + engineer.getStats().get(StatType.DAMAGE)) / VELOCITY);
        Vec3 aim = target.getEyePosition().subtract(muzzle);
        shot.shoot(aim.x, aim.y + aim.horizontalDistance() * 0.05, aim.z, VELOCITY, 0.5F);
        level.addFreshEntity(shot);
        level.playSound(null, worldPosition, SoundEvents.CROSSBOW_SHOOT, SoundSource.BLOCKS, 0.8F, 1.4F);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!clientPacket) {
            tag.put("Ammo", ammo.serializeNBT(registries));
            tag.putInt("Cooldown", cooldown);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (!clientPacket) {
            ammo.deserializeNBT(registries, tag.getCompound("Ammo"));
            cooldown = tag.getInt("Cooldown");
        }
    }
}
