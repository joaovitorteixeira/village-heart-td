package dev.jvthecoder.tdcore.compat.create;

import dev.jvthecoder.tdcore.api.UnitResource;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;

/**
 * {@code tdcore:rotational_charge}: an Engineer's pool, filled by spinning Turrets near its post. Each
 * second it gains (RPM / 16) times (1 + work_speed) from every powered Turret within reach. Turret shots
 * spend it, so a Turret only fires as fast as Create power and its crew allow.
 */
public final class RotationalChargeResource implements UnitResource {
    private static final int REACH = 3;

    @Override
    public double capacity(UnitEntity unit, Spec spec) {
        return spec.max();
    }

    @Override
    public double refill(UnitEntity unit, Spec spec, double current) {
        BlockPos post = unit.getPost();
        if (post == null) {
            return current + spec.regen();
        }
        double gain = spec.regen();
        for (BlockPos pos : BlockPos.betweenClosed(post.offset(-REACH, -REACH, -REACH), post.offset(REACH, REACH, REACH))) {
            if (unit.level().getBlockEntity(pos) instanceof TurretBlockEntity turret && !turret.isOverStressed()) {
                gain += Math.abs(turret.getSpeed()) / 16.0 * (1.0 + unit.getStats().get(StatType.WORK_SPEED));
            }
        }
        return current + gain;
    }

    /** True if this unit's class runs on rotational charge (an Engineer). */
    public static boolean usesIt(UnitEntity unit) {
        return unit.getUnitClass().resource().map(spec -> spec.type() instanceof RotationalChargeResource).orElse(false);
    }
}
