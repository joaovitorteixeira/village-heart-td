package dev.jvthecoder.tdcore.compat.arsnouveau;

import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import dev.jvthecoder.tdcore.api.UnitResource;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import dev.jvthecoder.tdcore.unit.resource.ItemAmmoResource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.Map;

/**
 * {@code tdcore:ars_mana}: the Mage's mana pool, drawing from nearby Ars Nouveau Source Jars to
 * regenerate faster. Stats and capacity are identical to {@code tdcore:mana}; the only difference
 * is the bonus refill from Source Jars within {@link ItemAmmoResource#SUPPLY_RADIUS} of the post.
 * Without a jar the unit relies on its natural mana_regen stat alone.
 */
public final class SourceJarManaResource implements UnitResource {

    @Override
    public double capacity(UnitEntity unit, Spec spec) {
        return unit.getStats().get(StatType.MAX_MANA);
    }

    @Override
    public double refill(UnitEntity unit, Spec spec, double current) {
        double amount = current + unit.getStats().get(StatType.MANA_REGEN);
        double missing = unit.getStats().get(StatType.MAX_MANA) - amount;
        if (missing > 0) {
            amount += drainFromSourceJars(unit, missing);
        }
        return amount;
    }

    private double drainFromSourceJars(UnitEntity unit, double wanted) {
        Level level = unit.level();
        BlockPos center = unit.getPost() != null ? unit.getPost() : unit.blockPosition();
        int r = ItemAmmoResource.SUPPLY_RADIUS;
        double taken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            if (!(level.getBlockEntity(pos) instanceof SourceJarTile jar)) {
                continue;
            }
            int available = jar.getSource();
            int take = (int) Math.min(available, Math.ceil(wanted - taken));
            if (take <= 0) {
                continue;
            }
            jar.setSource(available - take);
            jar.setChanged();
            taken += take;
            if (taken >= wanted) {
                break;
            }
        }
        return taken;
    }

    @Override
    public void addBaseStats(Spec spec, Map<StatType, Double> base) {
        base.merge(StatType.MAX_MANA, spec.max(), Double::sum);
        base.merge(StatType.MANA_REGEN, spec.regen(), Double::sum);
    }
}
