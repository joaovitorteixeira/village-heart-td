package dev.jvthecoder.tdcore.wave;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.jvthecoder.tdcore.wave.role.EnemyRole;
import dev.jvthecoder.tdcore.wave.role.EnemyRoles;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.List;
import java.util.stream.Collectors;

/**
 * {@code /td}: status for everyone, and admin tools (op level 2) for testing and running sessions.
 */
public final class TdCommands {
    private TdCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("td")
                .then(Commands.literal("status").executes(TdCommands::status))
                .then(Commands.literal("guide").executes(ctx -> {
                    dev.jvthecoder.tdcore.guide.GuideBook.give(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("start").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    boolean ok = director(ctx).skipPreparation(server(ctx), ctx.getSource().getPlayer());
                    return reply(ctx, ok ? "Preparation skipped." : "Not in Preparation.", ok);
                }))
                .then(Commands.literal("round").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("round", IntegerArgumentType.integer(1)).executes(ctx -> {
                            WaveDirector d = director(ctx);
                            if (d.getCorePos() == null) {
                                return reply(ctx, "No Heart of the Village placed.", false);
                            }
                            int next = IntegerArgumentType.getInteger(ctx, "round");
                            d.setNextRound(server(ctx), next, 20 * 10);
                            return reply(ctx, "Next round is " + next + ", starting in 10 s.", true);
                        })))
                .then(Commands.literal("prep").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1)).executes(ctx -> {
                            WaveDirector d = director(ctx);
                            if (d.getState() != WaveState.PREPARATION) {
                                return reply(ctx, "Not in Preparation.", false);
                            }
                            int seconds = IntegerArgumentType.getInteger(ctx, "seconds");
                            d.setNextRound(server(ctx), d.getRound() + 1, seconds * 20);
                            return reply(ctx, "Preparation ends in " + seconds + " s.", true);
                        })))
                .then(Commands.literal("killwave").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    int killed = director(ctx).killWave(server(ctx));
                    return reply(ctx, "Killed " + killed + " wave mobs.", true);
                }))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    director(ctx).reset(server(ctx));
                    return reply(ctx, "Wave Director reset. Place a Heart of the Village and Spawn Portals again.", true);
                }))
                .then(Commands.literal("spawnrole").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("role", ResourceLocationArgument.id())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggestResource(EnemyRoles.all().keySet(), b))
                                .executes(ctx -> spawnRole(ctx, 1))
                                .then(Commands.argument("round", IntegerArgumentType.integer(1, 1000))
                                        .executes(ctx -> spawnRole(ctx, IntegerArgumentType.getInteger(ctx, "round")))))));
    }

    /** Spawns a wave mob with a role where the command runs, for testing roles and gear by round. */
    private static int spawnRole(CommandContext<CommandSourceStack> ctx, int round) {
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "role");
        EnemyRole role = EnemyRoles.get(id);
        if (role == null) {
            return reply(ctx, "Unknown enemy role " + id, false);
        }
        if (role.entity().isEmpty() || !(role.entity().get().create(ctx.getSource().getLevel()) instanceof Mob mob)) {
            return reply(ctx, "Role " + id + " has no mob type to spawn", false);
        }
        ServerLevel level = ctx.getSource().getLevel();
        Vec3 at = ctx.getSource().getPosition();
        mob.moveTo(at.x, at.y, at.z, ctx.getSource().getRotation().y, 0.0F);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.COMMAND, null);
        WaveMobs.prepare(mob, round, null, 0, List.of(), false, role);
        if (!level.addFreshEntity(mob)) {
            return reply(ctx, "Could not spawn " + id, false);
        }
        director(ctx).trackExtraMob(mob);
        return reply(ctx, "Spawned " + id + " (round " + round + " gear)", true);
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        WaveDirector d = director(ctx);
        String core = d.getCorePos() == null ? "none" : d.getCorePos().toShortString() + " in " + d.getCoreDimension().location();
        String mods = d.getModifiers().isEmpty() ? "none" : d.getModifiers().stream().map(WaveModifier::id).collect(Collectors.joining(", "));
        String text = switch (d.getState()) {
            case PREPARATION -> "Preparation: round " + (d.getRound() + 1) + " in " + d.getCountdownTicks() / 20 + " s";
            case COMBAT -> "Combat: round " + d.getRound() + ", " + d.getLiveMobCount() + " live of " + d.getWaveTotal()
                    + ", modifiers: " + mods;
            case DEFEAT -> "Defeat after round " + d.getRound();
            case IDLE -> "Idle: no Core placed";
        };
        ctx.getSource().sendSuccess(() -> Component.literal(text + ". Core: " + core + ". Portals: " + d.getPortals().size()
                + " (" + d.activePortals(Math.max(1, d.getRound())).size() + " open)."), false);
        return 1;
    }

    private static WaveDirector director(CommandContext<CommandSourceStack> ctx) {
        return WaveDirector.get(server(ctx));
    }

    private static MinecraftServer server(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getServer();
    }

    private static int reply(CommandContext<CommandSourceStack> ctx, String message, boolean success) {
        if (success) {
            ctx.getSource().sendSuccess(() -> Component.literal(message), true);
            return 1;
        }
        ctx.getSource().sendFailure(Component.literal(message));
        return 0;
    }
}
