package dev.jvthecoder.tdcore.unit.attack;

import com.mojang.serialization.MapCodec;
import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;

/** {@code tdcore:melee}: a swing with the main hand weapon. Damage is the damage stat plus the weapon. */
public final class MeleeAttack implements UnitAttack {
    public static final MeleeAttack INSTANCE = new MeleeAttack();
    public static final MapCodec<MeleeAttack> CODEC = MapCodec.unit(INSTANCE);

    private MeleeAttack() {
    }

    @Override
    public MapCodec<MeleeAttack> codec() {
        return CODEC;
    }

    @Override
    public Role role() {
        return Role.MELEE;
    }

    @Override
    public boolean attack(UnitEntity unit, LivingEntity target) {
        unit.swing(InteractionHand.MAIN_HAND);
        return unit.doHurtTarget(target);
    }
}
