package dev.jvthecoder.tdcore.dev;

import com.mojang.logging.LogUtils;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.client.GuideScreen;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

/**
 * Dev-only remote control for the client, so a tool (or an agent) can drive the game and look at it
 * without a person at the keyboard. Lives in the test source set, so it never ships in the jar, and only
 * runs when the client is started with {@code -Dtdcore.devbridge=true} (the dev {@code runClient} does).
 *
 * <p>Write commands, one per line, to {@code run/devbridge/commands.txt}. The client picks the file up,
 * deletes it, runs one command per tick and appends {@code ok <command>} (or {@code error ...}) to
 * {@code run/devbridge/log.txt}. Screenshots land in {@code run/screenshots/<name>.png}.
 *
 * <pre>
 * cmd &lt;command&gt;      run a command as the player (no slash), e.g. cmd time set noon
 * wait &lt;ticks&gt;       do nothing for that many ticks
 * shot &lt;name&gt;        save a screenshot of the next frame
 * open unit          right-click the nearest unit with an empty hand (opens its sheet)
 * open guide         open the guide book screen
 * click &lt;x&gt; &lt;y&gt;     left-click the open screen at GUI coordinates
 * key &lt;glfw code&gt;    press a key on the open screen
 * close              close the open screen
 * gui &lt;scale&gt;        set the GUI scale (0 = auto)
 * view portal &lt;n&gt; [d] stand d blocks (default 8) in front of Portal n (1-based, from the HUD packet), facing it
 * </pre>
 */
@EventBusSubscriber(modid = TdCore.MOD_ID, value = Dist.CLIENT)
public final class DevBridge {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("tdcore.devbridge");
    private static final Deque<String> QUEUE = new ArrayDeque<>();
    private static int waitTicks;

    private DevBridge() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Path dir = mc.gameDirectory.toPath().resolve("devbridge");
        if (QUEUE.isEmpty()) {
            Path file = dir.resolve("commands.txt");
            if (Files.exists(file)) {
                try {
                    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                    Files.delete(file);
                    lines.stream().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).forEach(QUEUE::add);
                } catch (IOException e) {
                    LOG.warn("DevBridge could not read {}", file, e);
                }
            }
            return;
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        String line = QUEUE.poll();
        String result;
        try {
            result = run(mc, line);
        } catch (RuntimeException e) {
            result = "error " + e;
        }
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("log.txt"), result + " | " + line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOG.warn("DevBridge could not write its log", e);
        }
    }

    private static String run(Minecraft mc, String line) {
        String[] parts = line.split(" ", 2);
        String arg = parts.length > 1 ? parts[1] : "";
        switch (parts[0]) {
            case "cmd" -> {
                if (mc.player == null) {
                    return "error no player";
                }
                mc.player.connection.sendCommand(arg.startsWith("/") ? arg.substring(1) : arg);
            }
            case "wait" -> waitTicks = Integer.parseInt(arg.strip());
            case "shot" -> Screenshot.grab(mc.gameDirectory, arg.strip() + ".png", mc.getMainRenderTarget(),
                    msg -> LOG.info("DevBridge: {}", msg.getString()));
            case "open" -> {
                if (arg.equals("guide")) {
                    mc.setScreen(new GuideScreen());
                } else if (arg.equals("unit")) {
                    if (mc.player == null || mc.level == null || mc.gameMode == null) {
                        return "error no player";
                    }
                    for (int slot = 0; slot < 9; slot++) {
                        if (mc.player.getInventory().getItem(slot).isEmpty()) {
                            mc.player.getInventory().selected = slot;
                            break;
                        }
                    }
                    Entity unit = mc.level.getEntitiesOfClass(UnitEntity.class, mc.player.getBoundingBox().inflate(8)).stream()
                            .min(Comparator.comparingDouble(u -> u.distanceToSqr(mc.player))).orElse(null);
                    if (unit == null) {
                        return "error no unit within 8 blocks";
                    }
                    mc.gameMode.interact(mc.player, unit, InteractionHand.MAIN_HAND);
                } else {
                    return "error unknown screen";
                }
            }
            case "click" -> {
                String[] xy = arg.strip().split(" ");
                if (mc.screen == null) {
                    return "error no screen";
                }
                double x = Double.parseDouble(xy[0]);
                double y = Double.parseDouble(xy[1]);
                mc.screen.mouseClicked(x, y, 0);
                mc.screen.mouseReleased(x, y, 0);
            }
            case "key" -> {
                if (mc.screen == null) {
                    return "error no screen";
                }
                mc.screen.keyPressed(Integer.parseInt(arg.strip()), 0, 0);
            }
            case "close" -> {
                if (mc.player != null && mc.screen != null) {
                    mc.player.closeContainer();
                }
                mc.setScreen(null);
            }
            case "view" -> {
                String[] a = arg.strip().split(" ");
                var hud = dev.jvthecoder.tdcore.net.TdNetwork.clientHud();
                if (hud == null || mc.player == null) {
                    return "error no HUD yet";
                }
                int n = Integer.parseInt(a[1]) - 1;
                if (n < 0 || n >= hud.portals().size()) {
                    return "error only " + hud.portals().size() + " portals";
                }
                double dist = a.length > 2 ? Double.parseDouble(a[2]) : 8.0;
                net.minecraft.core.BlockPos p = hud.portals().get(n).pos();
                net.minecraft.core.BlockPos c = hud.core();
                double dx = c.getX() - p.getX();
                double dz = c.getZ() - p.getZ();
                double len = Math.max(1e-6, Math.sqrt(dx * dx + dz * dz));
                double x = p.getX() + 0.5 + dx / len * dist;
                double z = p.getZ() + 0.5 + dz / len * dist;
                float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() + 0.5 - x), p.getZ() + 0.5 - z));
                mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %d %.2f %.1f -12", x, p.getY() + 1, z, yaw));
                return "ok portal at " + p.toShortString() + " open=" + hud.portals().get(n).open();
            }
            case "gui" -> {
                mc.options.guiScale().set(Integer.parseInt(arg.strip()));
                mc.resizeDisplay();
            }
            default -> {
                return "error unknown command";
            }
        }
        return "ok";
    }
}
