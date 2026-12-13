package dev.jvthecoder.tdcore.wave.role.behavior;

import com.mojang.serialization.MapCodec;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/** Runner: never stops to fight. It ignores units and players and runs its lane to the Core. */
public record RushBehavior() implements EnemyBehavior {
    public static final RushBehavior INSTANCE = new RushBehavior();
    public static final MapCodec<RushBehavior> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public MapCodec<? extends EnemyBehavior> codec() {
        return CODEC;
    }

    @Override
    public void addGoals(Mob mob) {
        mob.targetSelector.removeAllGoals(goal -> true);
    }

    @Override
    public void tick(Mob mob) {
        if (mob.getTarget() != null) {
            mob.setTarget(null);
        }
        if (mob.tickCount % 5 == 0 && mob.getDeltaMovement().horizontalDistanceSqr() > 1.0E-3) {
            ((ServerLevel) mob.level()).sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + 0.1, mob.getZ(), 1, 0.1, 0.0, 0.1, 0.0);
        }
    }
}
