package dev.jvthecoder.tdcore.compat.create;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client side of the Create compat. Only called when Create is installed (see TdClient). */
public final class CreateClientCompat {
    private CreateClientCompat() {
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // The shot is drawn as its ammo item, a bit larger than a dropped item so it's easy to follow.
        event.registerEntityRenderer(CreateCompat.TURRET_SHOT.get(), context -> new ThrownItemRenderer<>(context, 1.5F, true));
    }

    public static void registerScreenOpeners() {
        TurretBlock.openScreen = pos -> {
            var mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.getBlockEntity(pos) instanceof TurretBlockEntity turret) {
                mc.setScreen(new TurretScreen(turret));
            }
        };
    }
}
