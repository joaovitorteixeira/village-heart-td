package dev.jvthecoder.tdcore.client;

import dev.jvthecoder.tdcore.net.TdNetwork;
import dev.jvthecoder.tdcore.net.WaveHudPayload;
import dev.jvthecoder.tdcore.wave.WaveModifier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/** Top-left panel: round, phase, countdown or mobs left, wave modifiers, enemy roles and Core HP. */
public final class WaveHudLayer implements LayeredDraw.Layer {
    private static final int MARGIN = 6;
    private static final int LINE = 11;
    private static final int BACKGROUND = 0x80000000;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        WaveHudPayload hud = TdNetwork.clientHud();
        if (hud == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        List<Component> lines = lines(hud);
        if (lines.isEmpty()) {
            return;
        }
        Font font = mc.font;
        int width = lines.stream().mapToInt(font::width).max().orElse(0);
        graphics.fill(MARGIN - 3, MARGIN - 3, MARGIN + width + 3, MARGIN + lines.size() * LINE + 1, BACKGROUND);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), MARGIN, MARGIN + i * LINE, 0xFFFFFF, true);
        }
    }

    private static List<Component> lines(WaveHudPayload hud) {
        List<Component> lines = new ArrayList<>();
        switch (hud.state()) {
            case IDLE -> {
                return lines;
            }
            case PREPARATION -> {
                int seconds = Math.max(0, hud.ticksLeft() / 20);
                lines.add(Component.translatable("hud.tdcore.round", hud.round()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                lines.add(Component.translatable("hud.tdcore.preparation", seconds / 60, String.format("%02d", seconds % 60))
                        .withStyle(ChatFormatting.GREEN));
                lines.add(Component.translatable("hud.tdcore.start_hint").withStyle(ChatFormatting.GRAY));
            }
            case COMBAT -> {
                lines.add(Component.translatable("hud.tdcore.round", hud.round()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                lines.add(Component.translatable("hud.tdcore.combat", hud.mobsLeft(), hud.mobsTotal()).withStyle(ChatFormatting.RED));
                if (!hud.modifiers().isEmpty()) {
                    MutableComponent mods = Component.empty();
                    for (int i = 0; i < hud.modifiers().size(); i++) {
                        WaveModifier m = WaveModifier.byId(hud.modifiers().get(i));
                        mods.append(i > 0 ? ", " : "").append(m != null ? Component.translatable(m.translationKey()) : Component.literal(hud.modifiers().get(i)));
                    }
                    lines.add(mods.withStyle(ChatFormatting.LIGHT_PURPLE));
                }
                if (!hud.roles().isEmpty()) {
                    MutableComponent roles = Component.translatable("message.tdcore.round_roles").append(" ");
                    for (int i = 0; i < hud.roles().size(); i++) {
                        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(hud.roles().get(i));
                        roles.append(i > 0 ? ", " : "").append(id != null
                                ? Component.translatable("enemy_role." + id.getNamespace() + "." + id.getPath())
                                : Component.literal(hud.roles().get(i)));
                    }
                    lines.add(roles.withStyle(ChatFormatting.YELLOW));
                }
            }
            case DEFEAT -> lines.add(Component.translatable("hud.tdcore.defeat").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        }
        if (hud.coreMaxHealth() > 0) {
            lines.add(Component.translatable("hud.tdcore.core", hud.coreHealth(), hud.coreMaxHealth()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        return lines;
    }
}
