package dev.jvthecoder.tdcore.unit;

import dev.jvthecoder.tdcore.TdCore;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

/** Server-side game events for units. */
@EventBusSubscriber(modid = TdCore.MOD_ID)
public final class UnitEvents {
    private UnitEvents() {
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new UnitClasses());
    }

    /**
     * Arrows and spells fired by units fly through other units and players instead of hurting them.
     * Thrown potions still hit them: that is how a Cleric heals.
     */
    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.getOwner() instanceof UnitEntity && !(projectile instanceof ThrownPotion)
                && event.getRayTraceResult() instanceof EntityHitResult hit) {
            Entity victim = hit.getEntity();
            if (victim instanceof UnitEntity || victim instanceof Player) {
                event.setCanceled(true);
            }
        }
    }
}
