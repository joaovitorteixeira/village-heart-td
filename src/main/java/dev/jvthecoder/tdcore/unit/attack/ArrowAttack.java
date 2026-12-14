package dev.jvthecoder.tdcore.unit.attack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

import java.util.List;

/**
 * {@code tdcore:arrow}: shoots one arrow, paid from the unit's resource (arrows). The arrow deals about
 * the damage stat. Arrows from units never hit other units or players (see UnitEvents) and can't be
 * picked up.
 *
 * <p>{@code level_arrows}: ordered list of {@code {min_level, item}} entries. The highest tier whose
 * {@code min_level} ≤ the unit's current level is fired. Defaults to plain arrows if the list is empty.
 */
public record ArrowAttack(float velocity, float inaccuracy, double cost, List<ArrowTier> levelArrows) implements UnitAttack {

    public record ArrowTier(int minLevel, Item arrowItem) {
        public static final Codec<ArrowTier> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 100).fieldOf("min_level").forGetter(ArrowTier::minLevel),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(ArrowTier::arrowItem)
        ).apply(i, ArrowTier::new));
    }

    public static final MapCodec<ArrowAttack> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0.5F, 4.0F).optionalFieldOf("velocity", 1.6F).forGetter(ArrowAttack::velocity),
            Codec.floatRange(0.0F, 20.0F).optionalFieldOf("inaccuracy", 2.0F).forGetter(ArrowAttack::inaccuracy),
            Codec.DOUBLE.optionalFieldOf("cost", 1.0).forGetter(ArrowAttack::cost),
            ArrowTier.CODEC.listOf().optionalFieldOf("level_arrows", List.of()).forGetter(ArrowAttack::levelArrows)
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
        ItemStack arrowStack = arrowForLevel(unit.getUnitLevel());
        AbstractArrow arrow = ProjectileUtil.getMobArrow(unit, arrowStack, velocity, unit.getMainHandItem());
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

    /** The arrow item to fire at this level: highest tier whose min_level ≤ level, or plain arrow. */
    private ItemStack arrowForLevel(int level) {
        Item best = Items.ARROW;
        for (ArrowTier tier : levelArrows) {
            if (tier.minLevel() <= level) {
                best = tier.arrowItem();
            }
        }
        if (best == Items.TIPPED_ARROW) {
            ItemStack stack = new ItemStack(Items.TIPPED_ARROW);
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.SLOWNESS));
            return stack;
        }
        return new ItemStack(best);
    }
}
