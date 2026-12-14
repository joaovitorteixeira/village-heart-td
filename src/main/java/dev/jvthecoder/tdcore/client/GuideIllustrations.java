package dev.jvthecoder.tdcore.client;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import static dev.jvthecoder.tdcore.client.WaveHudLayer.*;

/**
 * The pictures at the top of each guide chapter: small diagrams drawn with the game's own item icons
 * and the Village Heart palette (a Portal, a wall and the path bending around it; a Recruit and the item
 * that trains it; the round cycle...). Some move a little, like the path's sparks and the portal's swirl.
 */
final class GuideIllustrations {
    static final int WIDTH = 128;
    static final int HEIGHT = 58;
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final int PANEL = 0xFF0E0C1A;
    private static final int EDGE = 0xFF4B2391;
    private static final int GROUND = 0xFF1B2A16;
    private static final int GROUND_LINE = 0xFF263B1E;
    private static final int VIOLET = 0xFF7B3FE4;

    private GuideIllustrations() {
    }

    /** Draws chapter {@code id}'s picture with its top-left at (x, y). {@code time} is in ticks, for the motion. */
    static void draw(GuiGraphics g, Font font, String id, int x, int y, float time) {
        g.fill(x, y, x + WIDTH, y + HEIGHT, PANEL);
        g.renderOutline(x, y, WIDTH, HEIGHT, EDGE);
        g.enableScissor(x + 1, y + 1, x + WIDTH - 1, y + HEIGHT - 1);
        switch (id) {
            case "heart" -> heart(g, font, x, y, time);
            case "portal" -> portal(g, font, x, y, time);
            case "path" -> path(g, x, y, time);
            case "barracks" -> barracks(g, font, x, y);
            case "training" -> training(g, font, x, y);
            case "posts" -> posts(g, font, x, y, time);
            case "sheet" -> sheet(g, x, y);
            case "armor" -> armor(g, x, y);
            case "rounds" -> rounds(g, font, x, y, time);
            default -> icon(g, TdRegistries.CORE.get(), x + WIDTH / 2 - 16, y + HEIGHT / 2 - 16, 2F);
        }
        g.disableScissor();
    }

    // ---- Chapters ------------------------------------------------------------------------------

    /** The Heart on the ground with its health bar, monsters closing in from both sides. */
    private static void heart(GuiGraphics g, Font font, int x, int y, float time) {
        ground(g, x, y, 44);
        int cx = x + WIDTH / 2;
        icon(g, TdRegistries.CORE.get(), cx - 12, y + 18, 1.5F);
        g.blitSprite(HEART_CONTAINER, cx - 22, y + 6, 9, 9);
        g.blitSprite(HEART, cx - 22, y + 6, 9, 9);
        bar(g, BAR_HEART, cx - 10, y + 8, 34, 0.8F);
        float step = (time * 0.4F) % 10;
        icon(g, Items.ZOMBIE_HEAD, x + 8 + (int) step, y + 28, 1F);
        icon(g, Items.SKELETON_SKULL, x + WIDTH - 24 - (int) step, y + 28, 1F);
        arrow(g, x + 28 + (int) step, y + 36, cx - 16, y + 36, ROSE);
        arrow(g, x + WIDTH - 28 - (int) step, y + 36, cx + 16, y + 36, ROSE);
    }

    /** A Portal far from the Heart (at least 24 blocks), its rift swirling. */
    private static void portal(GuiGraphics g, Font font, int x, int y, float time) {
        ground(g, x, y, 44);
        int px = x + 22;
        drawRift(g, px - 10, y + 4, 22, 30, time);
        icon(g, TdRegistries.SPAWN_PORTAL.get(), px - 8, y + 30, 1F);
        icon(g, TdRegistries.CORE.get(), x + WIDTH - 30, y + 28, 1F);
        dashed(g, px + 14, y + 38, x + WIDTH - 34, MUTED);
        label(g, font, Component.literal("24+"), x + WIDTH / 2, y + 28, GOLD);
    }

    /** Top-down: a Portal, a wall, the Heart, and the path going around the wall's end. */
    private static void path(GuiGraphics g, int x, int y, float time) {
        g.fill(x + 1, y + 1, x + WIDTH - 1, y + HEIGHT - 1, GROUND);
        for (int i = 8; i < WIDTH; i += 12) {
            g.fill(x + i, y + 1, x + i + 1, y + HEIGHT - 1, GROUND_LINE);
        }
        // The wall across the middle, open at the bottom.
        for (int wy = y + 4; wy < y + 40; wy += 6) {
            g.fill(x + 62, wy, x + 68, wy + 5, 0xFF8A8F98);
            g.fill(x + 62, wy + 5, x + 68, wy + 6, 0xFF4E525A);
        }
        // Route points: from the Portal down to the gap, through it, up to the Heart.
        int[][] pts = {{22, 18}, {30, 26}, {40, 36}, {52, 44}, {64, 48}, {76, 44}, {88, 36}, {98, 26}, {106, 18}};
        int beat = (int) (time / 4) % pts.length;
        for (int i = 0; i < pts.length - 1; i++) {
            int[] a = pts[i];
            int[] b = pts[i + 1];
            for (int s = 0; s < 4; s++) {
                int dx = a[0] + (b[0] - a[0]) * s / 4;
                int dy = a[1] + (b[1] - a[1]) * s / 4;
                g.fill(x + dx, y + dy, x + dx + 2, y + dy + 2, i == beat ? CYAN : VIOLET);
            }
        }
        icon(g, TdRegistries.SPAWN_PORTAL.get(), x + 8, y + 8, 1F);
        icon(g, TdRegistries.CORE.get(), x + WIDTH - 24, y + 8, 1F);
        icon(g, TdRegistries.PATH_LENS.get(), x + WIDTH - 20, y + HEIGHT - 20, 1F);
    }

    /** A Barracks Board with beds around it: each bed is room for one unit. */
    private static void barracks(GuiGraphics g, Font font, int x, int y) {
        ground(g, x, y, 46);
        int cx = x + WIDTH / 2;
        icon(g, TdRegistries.BARRACKS.get(), cx - 12, y + 12, 1.5F);
        for (int i = 0; i < 4; i++) {
            int bx = i < 2 ? x + 8 + i * 18 : x + WIDTH - 44 + (i - 2) * 18;
            icon(g, Items.RED_BED, bx, y + 30, 1F);
        }
        label(g, font, Component.literal("1 = 1"), x + 26, y + 14, MUTED);
        icon(g, Items.RED_BED, x + 10, y + 4, 0.6F);
        icon(g, TdRegistries.UNIT_SPAWN_EGG.get(), x + 34, y + 4, 0.6F);
    }

    /** Recruit + item = class: 5 classes in a 3×2 grid; compat items render as air when the mod is absent. */
    private static void training(GuiGraphics g, Font font, int x, int y) {
        Object[][] entries = {
                {Items.BOW,           "unit.tdcore.archer"},
                {Items.IRON_SWORD,    "unit.tdcore.soldier"},
                {Items.BREWING_STAND, "unit.tdcore.cleric"},
                {"create:wrench",                 "unit.tdcore.engineer"},
                {"ars_nouveau:novice_spell_book",  "unit.tdcore.apprentice_mage"}};
        for (int i = 0; i < entries.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int rx = x + 2 + col * 42;
            int ry = y + 6 + row * 26;
            icon(g, TdRegistries.UNIT_SPAWN_EGG.get(), rx, ry, 0.75F);
            small(g, font, Component.literal("+"), rx + 13, ry + 3, MUTED);
            Object item = entries[i][0];
            if (item instanceof ItemLike il) {
                icon(g, il, rx + 18, ry, 0.75F);
            } else {
                icon(g, (String) item, rx + 18, ry, 0.75F);
            }
            small(g, font, Component.literal("→"), rx + 31, ry + 3, MUTED);
            small(g, font, Component.translatable((String) entries[i][1]), rx, ry + 15, LILAC);
        }
    }

    /** The Command Sceptre sends a unit to a post: the unit walks there and holds it. */
    private static void posts(GuiGraphics g, Font font, int x, int y, float time) {
        ground(g, x, y, 44);
        icon(g, TdRegistries.COMMAND_BATON.get(), x + 6, y + 8, 1.5F);
        icon(g, TdRegistries.UNIT_SPAWN_EGG.get(), x + 34, y + 26, 1F);
        int walk = (int) ((time * 0.5F) % 30);
        dashed(g, x + 52, y + 34, x + 92, MUTED);
        g.fill(x + 52 + walk, y + 33, x + 55 + walk, y + 36, GOLD);
        // The post: a small banner over a gold ring.
        icon(g, Items.WHITE_BANNER, x + 96, y + 18, 1F);
        g.renderOutline(x + 92, y + 36, 24, 6, GOLD);
    }

    /** A tiny unit sheet: hearts, bars and the armor slots. */
    private static void sheet(GuiGraphics g, int x, int y) {
        g.blitSprite(FRAME, x + 8, y + 4, WIDTH - 16, HEIGHT - 6);
        g.fill(x + 16, y + 11, x + 40, y + 43, 0xFF1E1838);
        icon(g, TdRegistries.UNIT_SPAWN_EGG.get(), x + 20, y + 19, 1F);
        for (int i = 0; i < 5; i++) {
            g.blitSprite(HEART, x + 46 + i * 8, y + 12, 9, 9);
        }
        bar(g, BAR_MONSTERS, x + 46, y + 24, 66, 0.7F);
        bar(g, BAR_XP, x + 46, y + 31, 66, 0.4F);
        for (int i = 0; i < 4; i++) {
            g.blitSprite(SLOT, x + 46 + i * 17, y + 37, 14, 14);
        }
    }

    /** Armor from your inventory into the unit's slots. */
    private static void armor(GuiGraphics g, int x, int y) {
        ItemLike[] pieces = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
        for (int i = 0; i < pieces.length; i++) {
            icon(g, pieces[i], x + 8 + i * 18, y + 8, 1F);
            g.blitSprite(SLOT, x + 7 + i * 18, y + 35, 18, 18);
        }
        arrow(g, x + 42, y + 26, x + 42, y + 35, GOLD);
        icon(g, TdRegistries.UNIT_SPAWN_EGG.get(), x + WIDTH - 36, y + 16, 1.5F);
    }

    /** Preparation, Combat, Reward, and round again. */
    private static void rounds(GuiGraphics g, Font font, int x, int y, float time) {
        ItemLike[] icons = {Items.CLOCK, Items.ZOMBIE_HEAD, Items.EMERALD};
        String[] keys = {"hud.tdcore.phase_preparation", "hud.tdcore.phase_combat", "book.tdcore.guide.reward"};
        int lit = (int) (time / 30) % 3;
        for (int i = 0; i < 3; i++) {
            int cx = x + 27 + i * 37;
            g.blitSprite(SEAL, cx - 12, y + 6, 24, 24);
            icon(g, icons[i], cx - 8, y + 10, 1F);
            Component name = Component.translatable(keys[i]);
            small(g, font, name, cx - (int) (font.width(name) * 0.375F), y + 34, i == lit ? GOLD : MUTED);
            if (i < 2) {
                arrow(g, cx + 13, y + 18, cx + 23, y + 18, MUTED);
            }
        }
        // Back to the start.
        g.fill(x + 27, y + 47, x + 101, y + 48, MUTED);
        g.fill(x + 101, y + 43, x + 102, y + 48, MUTED);
        g.fill(x + 27, y + 43, x + 28, y + 48, MUTED);
        g.fill(x + 25, y + 43, x + 30, y + 44, MUTED);
    }

    // ---- Drawing helpers -----------------------------------------------------------------------

    /** Grass from {@code top + offset} down to the bottom of the picture. */
    private static void ground(GuiGraphics g, int x, int top, int offset) {
        g.fill(x + 1, top + offset, x + WIDTH - 1, top + offset + 1, 0xFF3E6B2A);
        g.fill(x + 1, top + offset + 1, x + WIDTH - 1, top + HEIGHT - 1, GROUND);
    }

    private static void icon(GuiGraphics g, ItemLike item, int x, int y, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1F);
        g.renderItem(new ItemStack(item), 0, 0);
        g.pose().popPose();
    }

    private static void icon(GuiGraphics g, String id, int x, int y, float scale) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key != null) icon(g, net.minecraft.core.registries.BuiltInRegistries.ITEM.get(key), x, y, scale);
    }

    private static void small(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75F, 0.75F, 1F);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void label(GuiGraphics g, Font font, Component text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, true);
    }

    private static void dashed(GuiGraphics g, int x0, int y, int x1, int color) {
        for (int x = x0; x < x1; x += 4) {
            g.fill(x, y, Math.min(x + 2, x1), y + 1, color);
        }
    }

    /** A straight arrow from (x0, y0) to (x1, y1), horizontal or vertical. */
    private static void arrow(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        if (y0 == y1) {
            int dir = x1 > x0 ? 1 : -1;
            g.fill(Math.min(x0, x1), y0, Math.max(x0, x1), y0 + 1, color);
            for (int i = 1; i <= 2; i++) {
                g.fill(x1 - dir * i, y0 - i, x1 - dir * i + 1, y0 + i + 1, color);
            }
        } else {
            int dir = y1 > y0 ? 1 : -1;
            g.fill(x0, Math.min(y0, y1), x0 + 1, Math.max(y0, y1), color);
            for (int i = 1; i <= 2; i++) {
                g.fill(x0 - i, y1 - dir * i, x0 + i + 1, y1 - dir * i + 1, color);
            }
        }
    }

    /** The portal rift texture, animated like the one in the world. */
    private static void drawRift(GuiGraphics g, int x, int y, int w, int h, float time) {
        TextureAtlasSprite sprite = net.minecraft.client.Minecraft.getInstance()
                .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(TdCore.id("block/portal_rift"));
        float pulse = 1F + 0.05F * Mth.sin(time * 0.15F);
        int pw = Math.round(w * pulse);
        int ph = Math.round(h * pulse);
        g.blit(x + (w - pw) / 2, y + (h - ph) / 2, 0, pw, ph, sprite);
    }
}
