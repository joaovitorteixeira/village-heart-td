package dev.jvthecoder.tdcore.compat.arsnouveau;

import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractCastMethod;
import com.hollingsworth.arsnouveau.api.spell.AbstractCaster;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * {@code tdcore:ars_spell}: casts a fixed Ars Nouveau spell at the target.
 *
 * <pre>{@code "attack": { "type": "tdcore:ars_spell", "spell": ["projectile", "harm", "amplify"], "cooldown_ticks": 30 }}</pre>
 *
 * A glyph is a full id ({@code "ars_nouveau:glyph_harm"}) or a short name, which means
 * {@code ars_nouveau:glyph_<name>}. The unit faces the target, the spell is resolved through Ars'
 * normal resolver with the unit as caster, and Ars charges the spell's cost to the unit's mana.
 *
 * <p>From {@code dual_from_level} the unit fires two bolts per cast (±15° spread), doubling the mana cost.
 */
public final class ArsSpellAttack implements UnitAttack {
    public static final MapCodec<ArsSpellAttack> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.listOf().fieldOf("spell").forGetter(a -> a.glyphNames),
            Codec.intRange(1, 1200).optionalFieldOf("cooldown_ticks").forGetter(a -> a.cooldownTicks),
            Codec.intRange(1, 100).optionalFieldOf("dual_from_level", 100).forGetter(a -> a.dualFromLevel)
    ).apply(i, ArsSpellAttack::new));

    private final List<String> glyphNames;
    private final Optional<Integer> cooldownTicks;
    private final int dualFromLevel;
    /** Built on first use: glyphs are registered after data is parsed at startup. */
    @Nullable
    private Spell spell;
    private boolean broken = false;

    public ArsSpellAttack(List<String> glyphNames, Optional<Integer> cooldownTicks, int dualFromLevel) {
        this.glyphNames = List.copyOf(glyphNames);
        this.cooldownTicks = cooldownTicks;
        this.dualFromLevel = dualFromLevel;
    }

    @Override
    public MapCodec<ArsSpellAttack> codec() {
        return CODEC;
    }

    @Override
    public Role role() {
        return Role.RANGED;
    }

    /** The spell, or null if a glyph id is unknown (logged once). */
    @Nullable
    public Spell spell() {
        if (spell == null && !broken) {
            List<AbstractSpellPart> parts = new ArrayList<>();
            for (String name : glyphNames) {
                ResourceLocation id = name.indexOf(':') >= 0
                        ? ResourceLocation.tryParse(name)
                        : ResourceLocation.fromNamespaceAndPath("ars_nouveau", "glyph_" + name);
                AbstractSpellPart part = id == null ? null : GlyphRegistry.getSpellPart(id);
                if (part == null) {
                    TdCore.LOGGER.error("Unknown Ars Nouveau glyph '{}' in a unit spell; the spell is disabled", name);
                    broken = true;
                    return null;
                }
                parts.add(part);
            }
            spell = new Spell(parts);
        }
        return spell;
    }

    /** Mana one cast of the class spell costs before Ars' cost events. */
    public int cost() {
        Spell s = spell();
        return s == null ? Integer.MAX_VALUE : s.getCost();
    }

    /**
     * What this unit casts: the spell selected in the spell book it holds, if that spell is valid,
     * starts with a form, and fits in the unit's mana pool. Otherwise the class spell. So a book
     * inscribed with a stronger spell makes a stronger (and hungrier) mage.
     */
    @Nullable
    public Spell spellFor(UnitEntity unit) {
        AbstractCaster<?> caster = SpellCasterRegistry.from(unit.getMainHandItem());
        if (caster != null) {
            Spell held = caster.getSpell();
            if (!held.isEmpty() && held.isValid() && held.unsafeList().getFirst() instanceof AbstractCastMethod
                    && held.getCost() <= unit.getResourceCapacity()) {
                return held;
            }
        }
        return spell();
    }

    /** Mana this unit's next cast costs. */
    public int costFor(UnitEntity unit) {
        Spell s = spellFor(unit);
        return s == null ? Integer.MAX_VALUE : s.getCost();
    }

    private boolean isDual(UnitEntity unit) {
        return unit.getUnitLevel() >= dualFromLevel;
    }

    @Override
    public boolean canAttack(UnitEntity unit, LivingEntity target) {
        if (spellFor(unit) == null) {
            return false;
        }
        double needed = isDual(unit) ? costFor(unit) * 2.0 : costFor(unit);
        return unit.getResourceAmount() >= needed;
    }

    @Override
    public boolean attack(UnitEntity unit, LivingEntity target) {
        Spell s = spellFor(unit);
        if (s == null) {
            return false;
        }
        unit.faceTarget(target);
        boolean fired = new SpellResolver(new SpellContext(unit.level(), s, unit, new UnitSpellCaster(unit))).withSilent(true)
                .onCast(unit.getMainHandItem(), unit.level());
        if (fired && isDual(unit)) {
            // Second bolt: rotate head 15° and cast again, then restore.
            float savedYaw = unit.yHeadRot;
            unit.yHeadRot = savedYaw + 15.0F;
            unit.yBodyRot = unit.yHeadRot;
            new SpellResolver(new SpellContext(unit.level(), s, unit, new UnitSpellCaster(unit))).withSilent(true)
                    .onCast(unit.getMainHandItem(), unit.level());
            unit.yHeadRot = savedYaw;
            unit.yBodyRot = savedYaw;
        }
        return fired;
    }

    @Override
    public int cooldownTicks(UnitEntity unit) {
        return cooldownTicks.orElseGet(() -> UnitAttack.super.cooldownTicks(unit));
    }
}
