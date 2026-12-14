package dev.jvthecoder.tdcore.unit.attack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * {@code tdcore:healing_potion}: throws a splash potion of Healing at a hurt ally, paid from the unit's
 * resource (healing potions). From {@code strong_from_level} on it throws strong Healing; from
 * {@code lingering_from_level} on it throws a Lingering potion, leaving a healing cloud.
 */
public record HealingPotionAttack(int strongFromLevel, int lingeringFromLevel, double cost) implements UnitAttack {
    public static final MapCodec<HealingPotionAttack> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 100).optionalFieldOf("strong_from_level", 5).forGetter(HealingPotionAttack::strongFromLevel),
            Codec.intRange(1, 100).optionalFieldOf("lingering_from_level", 100).forGetter(HealingPotionAttack::lingeringFromLevel),
            Codec.DOUBLE.optionalFieldOf("cost", 1.0).forGetter(HealingPotionAttack::cost)
    ).apply(i, HealingPotionAttack::new));

    @Override
    public MapCodec<HealingPotionAttack> codec() {
        return CODEC;
    }

    @Override
    public Role role() {
        return Role.SUPPORT;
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
        int lvl = unit.getUnitLevel();
        Item potionItem = lvl >= lingeringFromLevel ? Items.LINGERING_POTION : Items.SPLASH_POTION;
        ThrownPotion potion = new ThrownPotion(unit.level(), unit);
        potion.setItem(PotionContents.createItemStack(potionItem,
                lvl >= strongFromLevel ? Potions.STRONG_HEALING : Potions.HEALING));
        // Aim at the middle of the target with a small lift for gravity. (A Witch's throw arcs high
        // for long range and overshoots an ally a few blocks away.)
        double dx = target.getX() - potion.getX();
        double dy = target.getY(0.5) - potion.getY();
        double dz = target.getZ() - potion.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        potion.shoot(dx, dy + horizontal * 0.12, dz, 0.75F, 1.0F);
        unit.playSound(SoundEvents.WITCH_THROW, 1.0F, 0.8F + unit.getRandom().nextFloat() * 0.4F);
        unit.level().addFreshEntity(potion);
        unit.gainXp(unit.getUnitLevel() >= strongFromLevel ? 16 : 8);
        return true;
    }
}
