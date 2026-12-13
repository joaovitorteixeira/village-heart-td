package dev.jvthecoder.tdcore.wave;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.core.CoreBlock;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.wave.goal.FollowLaneGoal;
import dev.jvthecoder.tdcore.wave.role.EnemyRole;
import dev.jvthecoder.tdcore.wave.role.EnemyRoles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.joml.Vector3f;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/** Server-side game events for the wave system. */
@EventBusSubscriber(modid = TdCore.MOD_ID)
public final class WaveEvents {
    private static final int TARGET_CHECK_TICKS = 20;
    /** Damage types that Warded mobs resist. Includes vanilla magic; compat modules add their own. */
    public static final TagKey<DamageType> MAGIC_DAMAGE = TagKey.create(Registries.DAMAGE_TYPE, TdCore.id("magic"));
    private static final int SPLIT_CHILDREN = 2;
    private static final int LANE_PARTICLE_TICKS = 10;
    private static final int LANE_PARTICLE_MAX = 600;
    private static final int LANE_PARTICLE_RANGE = 64;
    private static final DustParticleOptions ROUTE = new DustParticleOptions(new Vector3f(0.48F, 0.25F, 0.89F), 1.0F);
    private static final DustParticleOptions ROUTE_BRIGHT = new DustParticleOptions(new Vector3f(0.25F, 0.88F, 0.82F), 1.3F);
    private static final DustParticleOptions ROUTE_BLOCKED = new DustParticleOptions(new Vector3f(0.89F, 0.27F, 0.36F), 1.2F);

    private WaveEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        WaveDirector.get(event.getServer()).tick(event.getServer());
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new WaveDefinitions());
        event.addListener(new EnemyRoles());
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        TdCommands.register(event.getDispatcher());
    }

    // ---- Wave mobs ------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob && WaveMobs.isWaveMob(mob)) {
            WaveMobs.addGoals(mob);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        if (event.getLevel() instanceof ServerLevel level && WaveMobs.isWaveMob(entity)
                && entity.getRemovalReason() != null && entity.getRemovalReason().shouldDestroy()) {
            WaveDirector.get(level.getServer()).onWaveMobGone(entity.getUUID());
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!WaveMobs.isWaveMob(event.getEntity())) {
            return;
        }
        if (WaveMobs.hasModifier(event.getEntity(), WaveModifier.WARDED) && event.getSource().is(MAGIC_DAMAGE)) {
            event.setAmount(event.getAmount() * 0.5F);
        }
        EnemyRole role = WaveMobs.role(event.getEntity());
        if (role != null && event.getEntity() instanceof Mob mob) {
            for (EnemyBehavior behavior : role.behaviors()) {
                behavior.onIncomingDamage(mob, event);
                if (event.isCanceled()) {
                    return;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide() && mob.isAlive() && WaveMobs.isWaveMob(mob)) {
            WaveMobs.tickRole(mob);
            // A target that became unreachable (it walked behind a wall) is dropped, so the lane goes on.
            if ((mob.tickCount + mob.getId()) % TARGET_CHECK_TICKS == 0 && mob.getTarget() != null
                    && WaveMobs.cannotReach(mob, mob.getTarget())) {
                mob.setTarget(null);
            }
        }
    }

    /** A mob breaking a block is braced: hits don't knock it off the wall. */
    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (WaveMobs.isWaveMob(event.getEntity()) && WaveMobs.roleData(event.getEntity()).getBoolean(FollowLaneGoal.DIGGING)) {
            event.setCanceled(true);
        }
    }

    /** Wave mobs don't switch to targets they can't reach, such as an archer shooting from behind a wall. */
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide() && WaveMobs.isWaveMob(mob)
                && event.getNewAboutToBeSetTarget() != null && WaveMobs.cannotReach(mob, event.getNewAboutToBeSetTarget())) {
            event.setCanceled(true);
        }
    }

    /** No explosion (Demolisher, creeper, TNT) breaks the Core or a Spawn Portal. */
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(pos -> {
            BlockState state = event.getLevel().getBlockState(pos);
            return state.is(TdRegistries.CORE.get()) || state.is(TdRegistries.SPAWN_PORTAL.get());
        });
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob parent) || !(parent.level() instanceof ServerLevel level)
                || !WaveMobs.isWaveMob(parent) || WaveMobs.isSplitChild(parent)
                || !WaveMobs.hasModifier(parent, WaveModifier.SPLITTING)) {
            return;
        }
        WaveDirector director = WaveDirector.get(level.getServer());
        for (int i = 0; i < SPLIT_CHILDREN; i++) {
            Mob child = EntityType.SILVERFISH.create(level);
            if (child == null) {
                return;
            }
            child.moveTo(parent.getX(), parent.getY(), parent.getZ(), level.random.nextFloat() * 360.0F, 0.0F);
            EventHooks.finalizeMobSpawn(child, level, level.getCurrentDifficultyAt(parent.blockPosition()), MobSpawnType.EVENT, null);
            WaveMobs.prepare(child, WaveMobs.round(parent), WaveMobs.portal(parent), WaveMobs.waypoint(parent),
                    WaveMobs.modifiers(parent), true);
            if (level.addFreshEntity(child)) {
                director.trackExtraMob(child);
            }
        }
    }

    // ---- Core protection ----------------------------------------------------------------------

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getState().getBlock() instanceof CoreBlock && !event.getPlayer().isCreative()
                && CoreBlock.isLocked(event.getPlayer())) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(
                    Component.translatable("message.tdcore.core_locked").withStyle(ChatFormatting.RED), true);
        }
    }

    // ---- Lane preview ---------------------------------------------------------------------------

    /** Holding the Path Lens shows each Portal's route: violet where mobs walk, red where they'll have to dig. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % LANE_PARTICLE_TICKS != 0) {
            return;
        }
        if (!player.getMainHandItem().is(TdRegistries.PATH_LENS.get()) && !player.getOffhandItem().is(TdRegistries.PATH_LENS.get())) {
            return;
        }
        ServerLevel level = player.serverLevel();
        WaveDirector director = WaveDirector.get(player.server);
        BlockPos core = director.getCorePos();
        if (core == null || !level.dimension().equals(director.getCoreDimension())) {
            return;
        }
        int sent = 0;
        for (BlockPos portal : director.getPortals()) {
            LaneRoutes.Route route = LaneRoutes.route(level, portal);
            List<BlockPos> nodes = route.nodes();
            for (int i = 0; i < nodes.size() && sent < LANE_PARTICLE_MAX; i++) {
                BlockPos node = nodes.get(i);
                if (node.distSqr(player.blockPosition()) > LANE_PARTICLE_RANGE * LANE_PARTICLE_RANGE) {
                    continue;
                }
                // Every step, with a brighter marker every few steps to show the way it goes.
                boolean beat = Math.floorMod(i - player.tickCount / LANE_PARTICLE_TICKS, 4) == 0;
                level.sendParticles(player, beat ? ROUTE_BRIGHT : ROUTE, true,
                        node.getX() + 0.5, node.getY() + 0.15, node.getZ() + 0.5, 1, 0, 0, 0, 0);
                sent++;
            }
            if (!route.reachesCore() && !nodes.isEmpty()) {
                // Walled in: a red line from where the route stops to the Heart, where mobs will dig.
                Vec3 from = Vec3.atBottomCenterOf(nodes.getLast()).add(0, 0.5, 0);
                Vec3 to = Vec3.atCenterOf(core);
                double length = from.distanceTo(to);
                for (double d = 0; d <= length && sent < LANE_PARTICLE_MAX; d += 0.5, sent++) {
                    Vec3 p = from.lerp(to, length == 0 ? 0 : d / length);
                    level.sendParticles(player, ROUTE_BLOCKED, true, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                }
            }
        }
    }
}
