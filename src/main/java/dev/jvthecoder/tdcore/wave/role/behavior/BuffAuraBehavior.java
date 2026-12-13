package dev.jvthecoder.tdcore.wave.role.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;

import java.util.List;

/** Captain: keeps effects (Speed, Strength) on the wave mobs around it, itself included. */
public record BuffAuraBehavior(double radius, int intervalTicks, List<Effect> effects) implements EnemyBehavior {
    public static final MapCodec<BuffAuraBehavior> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.doubleRange(1.0, 32.0).optionalFieldOf("radius", 10.0).forGetter(BuffAuraBehavior::radius),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval_ticks", 20).forGetter(BuffAuraBehavior::intervalTicks),
            Effect.CODEC.listOf().fieldOf("effects").forGetter(BuffAuraBehavior::effects)
    ).apply(i, BuffAuraBehavior::new));

    /** Effects outlast the pulse by this much, so they don't flicker. */
    private static final int OVERLAP_TICKS = 40;

    public record Effect(Holder<MobEffect> effect, int amplifier) {
        public static final Codec<Effect> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(Effect::effect),
                Codec.intRange(0, 9).optionalFieldOf("amplifier", 0).forGetter(Effect::amplifier)
        ).apply(i, Effect::new));
    }

    @Override
    public MapCodec<? extends EnemyBehavior> codec() {
        return CODEC;
    }

    @Override
    public void tick(Mob mob) {
        if (mob.tickCount % intervalTicks != 0) {
            return;
        }
        for (Mob other : mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(radius),
                m -> m.isAlive() && WaveMobs.isWaveMob(m))) {
            for (Effect effect : effects) {
                other.addEffect(new MobEffectInstance(effect.effect(), intervalTicks + OVERLAP_TICKS, effect.amplifier(), true, true), mob);
            }
        }
    }
}
