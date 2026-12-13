package dev.jvthecoder.tdcore.wave.role.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Mob;

/** Shaman: every few seconds, heals the hurt wave mobs around it (not itself). */
public record HealAuraBehavior(double radius, float amount, int intervalTicks) implements EnemyBehavior {
    public static final MapCodec<HealAuraBehavior> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.doubleRange(1.0, 32.0).optionalFieldOf("radius", 8.0).forGetter(HealAuraBehavior::radius),
            Codec.floatRange(0.0F, 1000.0F).optionalFieldOf("amount", 4.0F).forGetter(HealAuraBehavior::amount),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval_ticks", 60).forGetter(HealAuraBehavior::intervalTicks)
    ).apply(i, HealAuraBehavior::new));

    @Override
    public MapCodec<? extends EnemyBehavior> codec() {
        return CODEC;
    }

    @Override
    public void tick(Mob mob) {
        if (mob.tickCount % intervalTicks != 0) {
            return;
        }
        ServerLevel level = (ServerLevel) mob.level();
        boolean healed = false;
        for (Mob other : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(radius),
                m -> m != mob && m.isAlive() && WaveMobs.isWaveMob(m) && m.getHealth() < m.getMaxHealth())) {
            other.heal(amount);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, other.getX(), other.getY() + other.getBbHeight(), other.getZ(), 5, 0.3, 0.3, 0.3, 0.0);
            healed = true;
        }
        if (healed) {
            mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, mob.getX(), mob.getY() + 1.2, mob.getZ(), 10, 0.3, 0.4, 0.3, 0.2);
        }
    }
}
