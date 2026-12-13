package dev.jvthecoder.tdcore.wave.role.behavior;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Warp Mage: when its lane is blocked, it channels for a moment (purple particles, a rising hum), then
 * teleports up to {@code range} blocks toward its next waypoint or the Core, to any spot it fits in,
 * inside walls and buildings too. Damage while channeling interrupts it. It never warps on an open lane.
 */
public record WarpBehavior(int range, int channelTicks, int cooldownTicks) implements EnemyBehavior {
    public static final MapCodec<WarpBehavior> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("range", 12).forGetter(WarpBehavior::range),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("channel_ticks", 30).forGetter(WarpBehavior::channelTicks),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("cooldown_ticks", 200).forGetter(WarpBehavior::cooldownTicks)
    ).apply(i, WarpBehavior::new));

    private static final String CHANNEL = "WarpChannel";
    private static final String TARGET = "WarpTarget";
    private static final String READY_AT = "WarpReadyAt";
    /** A warp must bring the mob at least this much closer to where it is going. */
    private static final double MIN_GAIN = 2.0;

    @Override
    public MapCodec<? extends EnemyBehavior> codec() {
        return CODEC;
    }

    @Override
    public int lanePatience() {
        return 2;
    }

    @Override
    public boolean onLaneBlocked(Mob mob, BlockPos destination) {
        CompoundTag data = WaveMobs.roleData(mob);
        if (data.getInt(CHANNEL) > 0) {
            return true;
        }
        if (mob.level().getGameTime() < data.getLong(READY_AT)) {
            return false; // on cooldown: break the wall like anyone else
        }
        Vec3 spot = findSpot(mob, destination);
        if (spot == null) {
            return false;
        }
        data.putInt(CHANNEL, channelTicks);
        data.putLong(TARGET, BlockPos.containing(spot).asLong());
        mob.getNavigation().stop();
        mob.level().playSound(null, mob.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.0F, 1.4F);
        return true;
    }

    public static boolean isChanneling(Mob mob) {
        return WaveMobs.isWaveMob(mob) && WaveMobs.roleData(mob).getInt(CHANNEL) > 0;
    }

    @Override
    public void tick(Mob mob) {
        CompoundTag data = WaveMobs.roleData(mob);
        int left = data.getInt(CHANNEL);
        if (left <= 0) {
            return;
        }
        mob.getNavigation().stop();
        ServerLevel level = (ServerLevel) mob.level();
        if (left % 4 == 0) {
            level.sendParticles(ParticleTypes.PORTAL, mob.getX(), mob.getY() + 1.0, mob.getZ(), 12, 0.4, 0.6, 0.4, 0.3);
        }
        if (--left > 0) {
            data.putInt(CHANNEL, left);
            return;
        }
        data.remove(CHANNEL);
        data.putLong(READY_AT, level.getGameTime() + cooldownTicks);
        BlockPos target = BlockPos.of(data.getLong(TARGET));
        Vec3 to = Vec3.atBottomCenterOf(target);
        if (!fits(mob, to)) {
            return; // the spot was built over while channeling
        }
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, mob.getX(), mob.getY() + 1.0, mob.getZ(), 30, 0.4, 0.8, 0.4, 0.1);
        level.playSound(null, mob.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.0F);
        mob.teleportTo(to.x, to.y, to.z);
        mob.getNavigation().stop();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, to.x, to.y + 1.0, to.z, 30, 0.4, 0.8, 0.4, 0.1);
        level.playSound(null, target, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.0F);
    }

    @Override
    public void onIncomingDamage(Mob mob, LivingIncomingDamageEvent event) {
        CompoundTag data = WaveMobs.roleData(mob);
        if (data.getInt(CHANNEL) > 0) {
            data.remove(CHANNEL);
            data.putLong(READY_AT, mob.level().getGameTime() + cooldownTicks / 2);
            mob.level().playSound(null, mob.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1.0F, 0.6F);
        }
    }

    /**
     * Walks back from {@code range} blocks along the line to the destination and takes the farthest spot
     * the mob fits in, standing on something solid, that is clearly closer to the destination.
     */
    @Nullable
    private Vec3 findSpot(Mob mob, BlockPos destination) {
        Vec3 from = mob.position();
        Vec3 goal = Vec3.atBottomCenterOf(destination);
        Vec3 flat = new Vec3(goal.x - from.x, 0, goal.z - from.z);
        double total = flat.length();
        if (total < MIN_GAIN + 0.5) {
            return null;
        }
        Vec3 dir = flat.normalize();
        double start = Math.min(range, total - 1.0);
        for (double d = start; d >= MIN_GAIN; d -= 1.0) {
            Vec3 point = from.add(dir.scale(d));
            for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3}) {
                BlockPos feet = BlockPos.containing(point.x, from.y + dy, point.z);
                Vec3 spot = Vec3.atBottomCenterOf(feet);
                if (fits(mob, spot) && spot.distanceToSqr(goal) < from.distanceToSqr(goal) - MIN_GAIN * MIN_GAIN) {
                    return spot;
                }
            }
        }
        return null;
    }

    /** The mob fits at {@code spot}, with a solid floor and no fluid. */
    private static boolean fits(Mob mob, Vec3 spot) {
        BlockPos feet = BlockPos.containing(spot);
        BlockState floor = mob.level().getBlockState(feet.below());
        if (floor.getCollisionShape(mob.level(), feet.below()).isEmpty()
                || !mob.level().getFluidState(feet).isEmpty() || !mob.level().getFluidState(feet.above()).isEmpty()) {
            return false;
        }
        AABB box = mob.getDimensions(mob.getPose()).makeBoundingBox(spot);
        return mob.level().noCollision(mob, box);
    }
}
