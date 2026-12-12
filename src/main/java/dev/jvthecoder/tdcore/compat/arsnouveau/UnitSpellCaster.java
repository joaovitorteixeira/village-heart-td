package dev.jvthecoder.tdcore.compat.arsnouveau;

import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.LivingCaster;
import dev.jvthecoder.tdcore.unit.UnitEntity;

/**
 * Wraps a unit as an Ars caster. Ars asks the caster whether it has enough mana and tells it to pay;
 * both go to the unit's own {@code tdcore:mana} pool, never to a player mana capability.
 */
public final class UnitSpellCaster extends LivingCaster {
    private final UnitEntity unit;

    public UnitSpellCaster(UnitEntity unit) {
        super(unit);
        this.unit = unit;
    }

    @Override
    public boolean enoughMana(int totalCost) {
        return unit.getResourceAmount() + 1e-9 >= totalCost;
    }

    @Override
    public void expendMana(int totalCost) {
        unit.trySpendResource(totalCost);
    }
}
