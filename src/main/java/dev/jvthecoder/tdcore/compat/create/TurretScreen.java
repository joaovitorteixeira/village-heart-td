package dev.jvthecoder.tdcore.compat.create;

import dev.jvthecoder.tdcore.stat.StatType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.List;
import java.util.Locale;

import static dev.jvthecoder.tdcore.client.WaveHudLayer.*;

/** Right-click a Turret with an empty hand to see this: status, ammo, stats and installed upgrades. */
public final class TurretScreen extends Screen {
    private static final int W = 240;
    private static final int H = 180;
    private static final int PAD = 10;

    private final TurretBlockEntity turret;

    public TurretScreen(TurretBlockEntity turret) {
        super(Component.translatable("block.tdcore.turret"));
        this.turret = turret;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() { return (width - W) / 2; }
    private int top()  { return (height - H) / 2; }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.blitSprite(FRAME, left(), top(), W, H);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int left = left();
        int top  = top();
        int x    = left + PAD;
        int inner = W - 2 * PAD;

        // Title plaque
        Component plaque = Component.translatable("screen.tdcore.turret.title");
        int pw = font.width(plaque) + 16;
        int px = left + (W - pw) / 2;
        g.fill(px, top - 5, px + pw, top + 9, 0xFF07060E);
        g.fill(px + 1, top - 4, px + pw - 1, top + 8, 0xFF2A1650);
        g.renderOutline(px + 1, top - 4, pw - 2, 12, GOLD);
        g.drawString(font, plaque, px + 8, top - 2, SPARK, false);

        int y = top + PAD;

        // Status + RPM
        boolean manned = turret.isManned();
        Component status = Component.translatable(manned ? "message.tdcore.turret_manned" : "message.tdcore.turret_unmanned");
        g.drawString(font, status, x, y, manned ? 0xFF55FF55 : 0xFFFF5555, false);
        String rpmStr = (int) Math.abs(turret.getSpeed()) + " RPM";
        g.drawString(font, rpmStr, left + W - PAD - font.width(rpmStr), y, TEXT, false);
        y += 12;

        // Ammo
        int ammo = turret.countAmmo();
        g.pose().pushPose();
        g.pose().translate(x, y - 1, 0);
        g.pose().scale(0.7F, 0.7F, 1F);
        g.renderItem(new ItemStack(Items.IRON_NUGGET), 0, 0);
        g.pose().popPose();
        String ammoStr = Component.translatable("screen.tdcore.turret.ammo", ammo).getString();
        g.drawString(font, ammoStr, x + 12, y + 1, ammo == 0 ? ROSE : TEXT, false);
        y += 14;

        // Divider
        g.fill(x, y, left + W - PAD, y + 1, 0xFF4B2391);
        y += 6;

        // Stats: 2×2 grid (pass null for engineer — work_speed bonus can't be computed client-side)
        var stats = turret.getStats();
        double shotsPerSec = turret.getSpeed() == 0 ? 0 : 20.0 / turret.intervalTicks(null);
        int cell = inner / 2;
        statCell(g, x,        y, cell, Items.IRON_SWORD, "screen.tdcore.turret.damage",     fmt(stats.get(StatType.DAMAGE)));
        statCell(g, x + cell, y, cell, Items.BOW,        "screen.tdcore.turret.range",       fmt(stats.get(StatType.RANGE)) + " bl");
        y += 20;
        statCell(g, x,        y, cell, Items.CLOCK,      "screen.tdcore.turret.fire_rate",   fmt(shotsPerSec) + "/s");
        statCell(g, x + cell, y, cell, Items.FEATHER,    "screen.tdcore.turret.shot_speed",  fmt(stats.get(StatType.PROJECTILE_SPEED) * 20) + " bl/s");
        y += 20;

        // Divider
        g.fill(x, y, left + W - PAD, y + 1, 0xFF4B2391);
        y += 6;

        // Upgrades
        g.drawString(font, Component.translatable("screen.tdcore.turret.upgrades"), x, y, GOLD, false);
        y += 11;
        List<String> keys = turret.installedUpgradeKeys();
        if (keys.isEmpty()) {
            g.drawString(font, Component.translatable("screen.tdcore.turret.no_upgrades"), x, y, MUTED, false);
        } else {
            for (String key : keys) {
                g.drawString(font, Component.translatable(key), x, y, CYAN, false);
                y += 10;
            }
        }

        // Hint at bottom
        Component hint = Component.translatable("screen.tdcore.turret.hint");
        g.pose().pushPose();
        g.pose().translate(left + PAD, top + H - 12, 0);
        g.pose().scale(0.75F, 0.75F, 1F);
        g.drawString(font, hint, 0, 0, MUTED, false);
        g.pose().popPose();
    }

    private void statCell(GuiGraphics g, int x, int y, int width, ItemLike icon, String labelKey, String value) {
        g.fill(x + 2, y, x + width - 2, y + 16, 0xFF1E1838);
        g.renderOutline(x + 2, y, width - 4, 16, 0xFF4B2391);
        g.pose().pushPose();
        g.pose().translate(x + 4, y + 2, 0);
        g.pose().scale(0.75F, 0.75F, 1F);
        g.renderItem(new ItemStack(icon), 0, 0);
        g.pose().popPose();
        g.drawString(font, value, x + 18, y + 4, TEXT, true);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }
}
