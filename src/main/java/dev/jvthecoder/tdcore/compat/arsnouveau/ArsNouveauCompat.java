package dev.jvthecoder.tdcore.compat.arsnouveau;

import com.mojang.serialization.MapCodec;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.TdApi;
import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.api.UnitResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Ars Nouveau compat. The {@code tdcore:ars_spell} attack casts a real Ars spell with the unit as caster,
 * paying its cost from the unit's mana pool. The {@code tdcore:ars_mana} resource type works like
 * {@code tdcore:mana} but also draws from nearby Source Jars to refill, so a well-supplied Mage casts
 * continuously. Loaded only when Ars Nouveau is installed (see Compat).
 */
public final class ArsNouveauCompat {
    private static final DeferredRegister<MapCodec<? extends UnitAttack>> ATTACKS =
            DeferredRegister.create(TdApi.UNIT_ATTACK_KEY, TdCore.MOD_ID);
    private static final DeferredRegister<UnitResource> RESOURCES =
            DeferredRegister.create(TdApi.UNIT_RESOURCE_KEY, TdCore.MOD_ID);

    static {
        ATTACKS.register("ars_spell", () -> ArsSpellAttack.CODEC);
        RESOURCES.register("ars_mana", SourceJarManaResource::new);
    }

    private ArsNouveauCompat() {
    }

    public static void register(IEventBus modBus) {
        ATTACKS.register(modBus);
        RESOURCES.register(modBus);
    }
}
