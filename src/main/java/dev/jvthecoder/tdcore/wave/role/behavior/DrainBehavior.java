package dev.jvthecoder.tdcore.wave.role.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.api.TdApi;
import dev.jvthecoder.tdcore.api.UnitResource;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Mob;

import java.util.List;
import java.util.Optional;

/**
 * Hexer: every few seconds, drains the resource pool of units around it: Mages' mana and Engineers'
 * rotational charge by default. Arrows and potions are left alone.
 */
public record DrainBehavior(double radius, double amount, int intervalTicks, List<ResourceLocation> resources) implements EnemyBehavior {
    public static final MapCodec<DrainBehavior> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.doubleRange(1.0, 32.0).optionalFieldOf("radius", 10.0).forGetter(DrainBehavior::radius),
            Codec.doubleRange(0.0, 10000.0).optionalFieldOf("amount", 15.0).forGetter(DrainBehavior::amount),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval_ticks", 40).forGetter(DrainBehavior::intervalTicks),
            ResourceLocation.CODEC.listOf().optionalFieldOf("resources",
                    List.of(ResourceLocation.parse("tdcore:mana"), ResourceLocation.parse("tdcore:rotational_charge")))
                    .forGetter(DrainBehavior::resources)
    ).apply(i, DrainBehavior::new));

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
        for (UnitEntity unit : level.getEntitiesOfClass(UnitEntity.class, mob.getBoundingBox().inflate(radius))) {
            Optional<UnitResource.Spec> spec = unit.getUnitClass().resource();
            if (spec.isEmpty() || unit.getResourceAmount() <= 0
                    || !resources.contains(TdApi.UNIT_RESOURCES.getKey(spec.get().type()))) {
                continue;
            }
            unit.setResourceAmount(unit.getResourceAmount() - amount);
            level.sendParticles(ParticleTypes.WITCH, unit.getX(), unit.getY() + 1.6, unit.getZ(), 8, 0.3, 0.3, 0.3, 0.0);
        }
    }
}
