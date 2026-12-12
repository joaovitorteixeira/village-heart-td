package dev.jvthecoder.tdcore.unit.attack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * {@code tdcore:arrow}: shoots one arrow, paid from the unit's resource (arrows). The arrow deals about
 * the damage stat. Arrows from units never hit other units or players (see UnitEvents) and can't be
 * picked up.
 */
public record ArrowAttack(float velocity, float inaccuracy, double cost) implements UnitAttack {
    public static final MapCodec<ArrowAttack> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0.5F, 4.0F).optionalFieldOf("velocity", 1.6F).forGetter(ArrowAttack::velocity),
            Codec.floatRange(0.0F, 20.0F).optionalFieldOf("inaccuracy", 2.0F).forGetter(ArrowAttack::inaccuracy),
            Codec.DOUBLE.optionalFieldOf("cost", 1.0).forGetter(ArrowAttack::cost)
    ).apply(i, ArrowAttack::new));

    @Override
    public MapCodec<ArrowAttack> codec() {
        return CODEC;
    }

    @Override
    public Role role() {
        return Role.RANGED;
    }

    @Override
    public boolean canAttack(UnitEntity unit, LivingEntity target) {
        return unit.getResourceAmount() >= cost;
    }

    @Override
    public boolean attack(UnitEntity unit, LivingEntity target) {
        if (!unit.trySpendResource(cost)) {
            return false;
        }
        AbstractArrow arrow = ProjectileUtil.getMobArrow(unit, new ItemStack(Items.ARROW), velocity, unit.getMainHandItem());
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        // Arrow damage is base damage times speed, so this lands close to the damage stat.
        arrow.setBaseDamage(unit.getStats().get(StatType.DAMAGE) / velocity);
        double dx = target.getX() - unit.getX();
        double dy = target.getY(1.0 / 3.0) - arrow.getY();
        double dz = target.getZ() - unit.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + horizontal * 0.2, dz, velocity, inaccuracy);
        unit.playSound(SoundEvents.SKELETON_SHOOT, 1.0F, 1.0F / (unit.getRandom().nextFloat() * 0.4F + 0.8F));
        unit.level().addFreshEntity(arrow);
        return true;
    }
}
