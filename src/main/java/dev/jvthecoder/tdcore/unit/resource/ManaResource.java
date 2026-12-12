package dev.jvthecoder.tdcore.unit.resource;

import dev.jvthecoder.tdcore.api.UnitResource;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;

import java.util.Map;

/**
 * {@code tdcore:mana}: the unit's own mana pool. Size is the max_mana stat and it refills by mana_regen
 * per second, so levels, gear and buildings (the Shrine) raise both. It never touches a mod's player
 * mana capability.
 */
public final class ManaResource implements UnitResource {
    @Override
    public double capacity(UnitEntity unit, Spec spec) {
        return unit.getStats().get(StatType.MAX_MANA);
    }

    @Override
    public double refill(UnitEntity unit, Spec spec, double current) {
        return current + unit.getStats().get(StatType.MANA_REGEN);
    }

    @Override
    public void addBaseStats(Spec spec, Map<StatType, Double> base) {
        base.merge(StatType.MAX_MANA, spec.max(), Double::sum);
        base.merge(StatType.MANA_REGEN, spec.regen(), Double::sum);
    }
}
