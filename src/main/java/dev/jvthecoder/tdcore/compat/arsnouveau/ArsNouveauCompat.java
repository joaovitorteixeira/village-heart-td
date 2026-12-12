package dev.jvthecoder.tdcore.compat.arsnouveau;

import com.mojang.serialization.MapCodec;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.TdApi;
import dev.jvthecoder.tdcore.api.UnitAttack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Ars Nouveau compat. Units keep their own mana ({@code tdcore:mana}); this module only adds the
 * {@code tdcore:ars_spell} attack, which casts a real Ars spell with the unit as the caster and pays its
 * cost from the unit's pool. Loaded only when Ars Nouveau is installed (see Compat).
 */
public final class ArsNouveauCompat {
    private static final DeferredRegister<MapCodec<? extends UnitAttack>> ATTACKS =
            DeferredRegister.create(TdApi.UNIT_ATTACK_KEY, TdCore.MOD_ID);

    static {
        ATTACKS.register("ars_spell", () -> ArsSpellAttack.CODEC);
    }

    private ArsNouveauCompat() {
    }

    public static void register(IEventBus modBus) {
        ATTACKS.register(modBus);
    }
}
