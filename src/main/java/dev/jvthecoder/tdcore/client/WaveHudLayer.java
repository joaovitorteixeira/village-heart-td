package dev.jvthecoder.tdcore.client;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.net.TdNetwork;
import dev.jvthecoder.tdcore.net.WaveHudPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;


/**
 * Top-centre strip in the Village Heart style: a framed card with the round on a gold seal, the
 * countdown or a monsters bar, the Heart's health bar, and this round's modifiers and enemy roles.
 */
public final class WaveHudLayer implements LayeredDraw.Layer {
    public static final ResourceLocation FRAME = TdCore.id("frame");
    static final ResourceLocation SEAL = TdCore.id("seal");
    static final ResourceLocation BAR_TRACK = TdCore.id("bar_track");
    static final ResourceLocation BAR_HEART = TdCore.id("bar_heart");
    static final ResourceLocation BAR_MONSTERS = TdCore.id("bar_monsters");
    static final ResourceLocation BAR_XP = TdCore.id("bar_xp");
    static final ResourceLocation HEART = ResourceLocation.withDefaultNamespace("hud/heart/full");
    static final ResourceLocation HEART_CONTAINER = ResourceLocation.withDefaultNamespace("hud/heart/container");

    public static final int GOLD  = 0xFFE3B341;
    public static final int SPARK = 0xFFFFE08A;
    public static final int LILAC = 0xFFC9A6FF;
    public static final int CYAN  = 0xFF3FE0D0;
    public static final int ROSE  = 0xFFFF8FA3;
    public static final int MUTED = 0xFF8A93A6;
    public static final int TEXT  = 0xFFEDE6FF;

    // The strip is laid out from (0, 0), then scaled down and centred at the top of the screen.
    private static final int X = 0;
    private static final int Y = 0;
    private static final float STRIP_SCALE = 0.75F;
    private static final int PAD = 6;
    private static final int ROW = 14;
    private static final int GAP = 10;
    private static final int BAR = 44;
    private static final ItemStack MONSTER_ICON = new ItemStack(Items.ZOMBIE_HEAD);
    private static final ItemStack CLOCK_ICON = new ItemStack(Items.CLOCK);

    @Override
    public void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        WaveHudPayload hud = TdNetwork.clientHud();
        if (hud == null || hud.state() == dev.jvthecoder.tdcore.wave.WaveState.IDLE || mc.options.hideGui
                || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        Font font = mc.font;
        boolean defeat = hud.state() == dev.jvthecoder.tdcore.wave.WaveState.DEFEAT;
        Component round = Component.translatable("hud.tdcore.round", hud.round());
        Component phase = switch (hud.state()) {
            case PREPARATION -> Component.translatable("hud.tdcore.phase_preparation");
            case COMBAT -> Component.translatable("hud.tdcore.phase_combat");
            default -> Component.translatable("hud.tdcore.defeat");
        };
        int seconds = Math.max(0, hud.ticksLeft() / 20);
        String middle = hud.state() == dev.jvthecoder.tdcore.wave.WaveState.PREPARATION
                ? seconds / 60 + ":" + String.format("%02d", seconds % 60)
                : hud.mobsLeft() + " / " + hud.mobsTotal();
        String hp = hud.coreHealth() + " / " + hud.coreMaxHealth();
        boolean showMiddle = !defeat;
        boolean showHeart = hud.coreMaxHealth() > 0;

        // Line 1: the Heart's health. Line 2: the round, its phase, and the countdown (or monsters left).
        boolean prep = hud.state() == dev.jvthecoder.tdcore.wave.WaveState.PREPARATION;
        int middleWidth = showMiddle ? GAP + 12 + (prep ? 0 : BAR + 4) + font.width(middle) : 0;
        int line1 = showHeart ? 12 + BAR + 4 + font.width(hp) : 0;
        int line2 = ROW + 4 + font.width(round) + 4 + font.width(phase) + middleWidth;
        int inner = Math.max(line1, line2);
        int width = inner + 2 * PAD;
        int height = PAD + (showHeart ? 12 : 0) + ROW + PAD - 1;
        graphics.pose().pushPose();
        graphics.pose().translate((graphics.guiWidth() - width * STRIP_SCALE) / 2F, 3, 0);
        graphics.pose().scale(STRIP_SCALE, STRIP_SCALE, 1);
        graphics.blitSprite(FRAME, X, Y, width, height);

        int y = Y + PAD;
        if (showHeart) {
            // The health bar stretches across the strip.
            int bar = inner - 12 - 4 - font.width(hp);
            int x = X + PAD;
            graphics.blitSprite(HEART_CONTAINER, x, y, 9, 9);
            graphics.blitSprite(HEART, x, y, 9, 9);
            bar(graphics, BAR_HEART, x + 12, y + 3, bar, (float) hud.coreHealth() / hud.coreMaxHealth());
            graphics.drawString(font, hp, X + PAD + inner - font.width(hp), y + 1, ROSE, true);
            y += 12;
        }

        int x = X + PAD + (inner - line2) / 2;
        int text = y + (ROW - 8) / 2;
        graphics.blitSprite(SEAL, x, y, ROW, ROW);
        String roman = roman(hud.round());
        float scale = roman.length() > 2 ? 0.4F : 0.55F;
        graphics.pose().pushPose();
        graphics.pose().translate(x + ROW / 2F, y + ROW / 2F - 4 * scale, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, roman, -font.width(roman) / 2, 0, SPARK, false);
        graphics.pose().popPose();
        x += ROW + 4;
        graphics.drawString(font, round, x, text, GOLD, true);
        x += font.width(round) + 4;
        graphics.drawString(font, phase, x, text, defeat ? ROSE : LILAC, true);
        x += font.width(phase);
        if (showMiddle) {
            x += GAP;
            divider(graphics, x - GAP / 2, y);
            smallItem(graphics, prep ? CLOCK_ICON : MONSTER_ICON, x, text - 1);
            x += 12;
            if (!prep) {
                float ratio = hud.mobsTotal() > 0 ? (float) hud.mobsLeft() / hud.mobsTotal() : 0F;
                bar(graphics, BAR_MONSTERS, x, text + 2, BAR, ratio);
                x += BAR + 4;
            }
            graphics.drawString(font, middle, x, text, prep ? CYAN : TEXT, true);
        }
        graphics.pose().popPose();
    }

    private static void divider(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y + 2, x + 1, y + ROW - 2, 0xFF4B2391);
    }

    private static void smallItem(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(0.625F, 0.625F, 1);
        graphics.renderItem(stack, 0, 0);
        graphics.pose().popPose();
    }

    /** A track with a fill over it; the fill stretches with the 9-slice sprite. */
    static void bar(GuiGraphics graphics, ResourceLocation fill, int x, int y, int width, float ratio) {
        if (width < 4) {
            return;
        }
        graphics.blitSprite(BAR_TRACK, x, y, width, 5);
        int filled = Math.round(Math.max(0F, Math.min(1F, ratio)) * width);
        if (filled >= 2) {
            graphics.blitSprite(fill, x, y, filled, 5);
        }
    }

    static String roman(int n) {
        if (n <= 0 || n >= 4000) {
            return Integer.toString(n);
        }
        int[] values = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] symbols = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            while (n >= values[i]) {
                out.append(symbols[i]);
                n -= values[i];
            }
        }
        return out.toString();
    }
}
