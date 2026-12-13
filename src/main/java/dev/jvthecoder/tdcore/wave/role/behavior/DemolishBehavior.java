package dev.jvthecoder.tdcore.wave.role.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Demolisher: walks up to a wall that blocks its lane, or to a defense block (the
 * {@code tdcore:demolish_targets} tag, the Turret by default), and blows itself up. The blast breaks
 * blocks whatever the mobGriefing rule says, but never the Core or a Spawn Portal.
 */
public record DemolishBehavior(float power, int fuseTicks, int scanRadius) implements EnemyBehavior {
    public static final MapCodec<DemolishBehavior> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0.5F, 8.0F).optionalFieldOf("power", 3.0F).forGetter(DemolishBehavior::power),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("fuse_ticks", 30).forGetter(DemolishBehavior::fuseTicks),
            Codec.intRange(0, 8).optionalFieldOf("scan_radius", 3).forGetter(DemolishBehavior::scanRadius)
    ).apply(i, DemolishBehavior::new));

    public static final TagKey<Block> TARGETS = TagKey.create(Registries.BLOCK, TdCore.id("demolish_targets"));
    private static final String FUSE = "DemolishFuse";
    private static final int SCAN_TICKS = 20;

    @Override
    public MapCodec<? extends EnemyBehavior> codec() {
        return CODEC;
    }

    @Override
    public void addGoals(Mob mob) {
        // A Demolisher's blast is for walls; it doesn't chase units and pop on them like a plain creeper.
        mob.targetSelector.removeAllGoals(goal -> true);
    }

    @Override
    public int lanePatience() {
        return 1;
    }

    @Override
    public boolean onLaneBlocked(Mob mob, BlockPos destination) {
        light(mob);
        return true;
    }

    @Override
    public void tick(Mob mob) {
        if (mob.getTarget() != null) {
            mob.setTarget(null);
        }
        CompoundTag data = WaveMobs.roleData(mob);
        int fuse = data.getInt(FUSE);
        if (fuse <= 0) {
            if (mob.tickCount % SCAN_TICKS == 0 && nearTarget(mob)) {
                light(mob);
            } else if (mob.tickCount % 10 == 0) {
                ((ServerLevel) mob.level()).sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 2, 0.1, 0.1, 0.1, 0.0);
            }
            return;
        }
        mob.getNavigation().stop();
        if (fuse % 4 == 0) {
            ((ServerLevel) mob.level()).sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 4, 0.2, 0.2, 0.2, 0.02);
            mob.level().playSound(null, mob.blockPosition(), SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 0.4F, 1.6F);
        }
        if (--fuse > 0) {
            data.putInt(FUSE, fuse);
            return;
        }
        data.remove(FUSE);
        explode(mob);
    }

    private void light(Mob mob) {
        CompoundTag data = WaveMobs.roleData(mob);
        if (data.getInt(FUSE) <= 0) {
            data.putInt(FUSE, fuseTicks);
            mob.level().playSound(null, mob.blockPosition(), SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 1.0F, 0.5F);
        }
    }

    private boolean nearTarget(Mob mob) {
        if (scanRadius <= 0) {
            return false;
        }
        BlockPos center = mob.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-scanRadius, -1, -scanRadius), center.offset(scanRadius, 2, scanRadius))) {
            if (mob.level().getBlockState(pos).is(TARGETS)) {
                return true;
            }
        }
        return false;
    }

    private void explode(Mob mob) {
        Level.ExplosionInteraction interaction = TdConfig.MOBS_BREAK_BLOCKS.get() ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
        mob.level().explode(mob, mob.getX(), mob.getY(), mob.getZ(), power, interaction);
        mob.kill();
    }
}
