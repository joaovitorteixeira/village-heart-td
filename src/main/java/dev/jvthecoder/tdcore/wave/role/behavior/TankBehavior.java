package dev.jvthecoder.tdcore.wave.role.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Brute: its shield blocks projectiles from the front by chance, and it draws the attention of units
 * near it, so the rest of the wave walks past while the defense hits the tank.
 */
public record TankBehavior(float blockChance, double tauntRadius) implements EnemyBehavior {
    public static final MapCodec<TankBehavior> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("block_chance", 0.5F).forGetter(TankBehavior::blockChance),
            Codec.doubleRange(0.0, 32.0).optionalFieldOf("taunt_radius", 8.0).forGetter(TankBehavior::tauntRadius)
    ).apply(i, TankBehavior::new));

    private static final int TAUNT_TICKS = 40;

    @Override
    public MapCodec<? extends EnemyBehavior> codec() {
        return CODEC;
    }

    @Override
    public void onIncomingDamage(Mob mob, LivingIncomingDamageEvent event) {
        if (!event.getSource().is(DamageTypeTags.IS_PROJECTILE) || event.getSource().is(DamageTypeTags.BYPASSES_SHIELD)
                || !(mob.getOffhandItem().getItem() instanceof ShieldItem)) {
            return;
        }
        Vec3 from = event.getSource().getSourcePosition();
        if (from == null) {
            return;
        }
        Vec3 toSource = from.subtract(mob.position()).multiply(1, 0, 1);
        Vec3 facing = Vec3.directionFromRotation(0, mob.getYRot());
        if (toSource.lengthSqr() > 1.0E-4 && toSource.normalize().dot(facing) > 0.0 && mob.getRandom().nextFloat() < blockChance) {
            event.setCanceled(true);
            mob.level().playSound(null, mob.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.0F, 0.9F);
        }
    }

    @Override
    public void tick(Mob mob) {
        if (tauntRadius <= 0 || mob.tickCount % TAUNT_TICKS != 0) {
            return;
        }
        for (UnitEntity unit : mob.level().getEntitiesOfClass(UnitEntity.class, mob.getBoundingBox().inflate(tauntRadius))) {
            if (unit.isHoldingStation() || unit.getAttack().role() == UnitAttack.Role.SUPPORT || !unit.isInGuardArea(mob)) {
                continue;
            }
            LivingEntity current = unit.getTarget();
            boolean pullable = current == null || !current.isAlive()
                    || (WaveMobs.isWaveMob(current) && !isTank(current) && unit.hasLineOfSight(mob));
            if (pullable) {
                unit.setTarget(mob);
            }
        }
    }

    private static boolean isTank(LivingEntity entity) {
        return entity instanceof Mob other && WaveMobs.hasBehavior(other, TankBehavior.class);
    }
}
