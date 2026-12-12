package dev.jvthecoder.tdcore.compat;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.compat.arsnouveau.ArsNouveauCompat;
import dev.jvthecoder.tdcore.compat.create.CreateCompat;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

/**
 * Loads each compat module only when its mod is present. Core code never touches a compat package, so a
 * missing mod can't cause NoClassDefFoundError; its JSON classes are skipped by {@code requires_mod}.
 */
public final class Compat {
    public static final String ARS_NOUVEAU = "ars_nouveau";
    public static final String CREATE = "create";

    private Compat() {
    }

    public static void register(IEventBus modBus) {
        if (ModList.get().isLoaded(ARS_NOUVEAU)) {
            ArsNouveauCompat.register(modBus);
            TdCore.LOGGER.info("Ars Nouveau compat loaded");
        }
        if (ModList.get().isLoaded(CREATE)) {
            CreateCompat.register(modBus);
            TdCore.LOGGER.info("Create compat loaded");
        }
    }
}
