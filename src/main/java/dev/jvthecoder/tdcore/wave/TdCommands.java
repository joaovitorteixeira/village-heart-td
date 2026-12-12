package dev.jvthecoder.tdcore.wave;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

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
                .then(Commands.literal("start").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
                    boolean ok = director(ctx).skipPreparation(server(ctx), ctx.getSource().getPlayer());
                    return reply(ctx, ok ? "Preparation skipped." : "Not in Preparation.", ok);
                }))
                .then(Commands.literal("round").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("round", IntegerArgumentType.integer(1)).executes(ctx -> {
                            int next = IntegerArgumentType.getInteger(ctx, "round");
                            director(ctx).setNextRound(server(ctx), next, 20 * 10);
                            return reply(ctx, "Next round is " + next + ", starting in 10 s.", true);
                        })))
                .then(Commands.literal("prep").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1)).executes(ctx -> {
                            WaveDirector d = director(ctx);
                            if (d.getState() != WaveState.PREPARATION) {
                                return reply(ctx, "Not in Preparation.", false);
                            }
                            int seconds = IntegerArgumentType.getInteger(ctx, "seconds");
                            d.setNextRound(server(ctx), d.getRound() + 1, seconds * 20);
                            return reply(ctx, "Preparation ends in " + seconds + " s.", true);
                        })))
                .then(Commands.literal("killwave").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
                    int killed = director(ctx).killWave(server(ctx));
                    return reply(ctx, "Killed " + killed + " wave mobs.", true);
                }))
                .then(Commands.literal("reset").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
                    director(ctx).reset(server(ctx));
                    return reply(ctx, "Wave Director reset. Place a Heart of the Village and Spawn Portals again.", true);
                })));
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        WaveDirector d = director(ctx);
        String core = d.getCorePos() == null ? "none" : d.getCorePos().toShortString() + " in " + d.getCoreDimension().identifier();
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
