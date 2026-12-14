package dev.jvthecoder.tdcore.client;

import dev.jvthecoder.tdcore.net.RenameUnitPayload;
import dev.jvthecoder.tdcore.net.UnitInfoPayload;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import dev.jvthecoder.tdcore.unit.UnitMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

import static dev.jvthecoder.tdcore.client.WaveHudLayer.*;

/**
 * The unit sheet, opened by right-clicking a unit with an empty hand: portrait, editable name, class and
 * level, health as Minecraft hearts, the resource pool and experience bars, stats, the unit's equipment,
 * and the player's inventory under it (like a horse's) to move armor on and off.
 */
public final class UnitScreen extends AbstractContainerScreen<UnitMenu> {
    private static final ResourceLocation HEART_HALF = ResourceLocation.withDefaultNamespace("hud/heart/half");
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private static final ResourceLocation PENCIL = dev.jvthecoder.tdcore.TdCore.id("pencil");
    private static final int W = 252;
    private static final int H = UnitMenu.INVENTORY_Y + 3 * UnitMenu.SLOT_SIZE + 4 + UnitMenu.SLOT_SIZE + 8;
    private static final int PAD = 10;
    private static final int PORTRAIT_W = 56;
    private static final int PORTRAIT_H = 70;
    private static final int INFO_X = PAD + PORTRAIT_W + 10;
    private static final int NAME_Y = 13;
    private static final int STATS_Y = 87;

    private final UnitInfoPayload info;
    private final java.util.List<StatTip> statTips = new java.util.ArrayList<>();
    private EditBox nameBox;

    public UnitScreen(UnitMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, menu.info() != null ? Component.translatable(menu.info().classKey()) : title);
        this.info = menu.info();
        imageWidth = W;
        imageHeight = H;
        inventoryLabelX = UnitMenu.INVENTORY_X;
        inventoryLabelY = UnitMenu.INVENTORY_Y - 10;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos + INFO_X;
        nameBox = new EditBox(font, x + 2, topPos + NAME_Y + 1, W - INFO_X - PAD - 14, 10, Component.translatable("screen.tdcore.unit.name"));
        nameBox.setBordered(false);
        nameBox.setMaxLength(UnitEntity.MAX_NAME);
        nameBox.setValue(info.name());
        nameBox.setTextColor(SPARK & 0xFFFFFF);
        nameBox.setHint(Component.translatable("screen.tdcore.unit.name_hint").withColor(MUTED & 0xFFFFFF));
        addRenderableWidget(nameBox);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                nameBox.setFocused(false);
                setFocused(null);
                return true;
            }
            // While typing, letters (like the inventory key) go to the name, not to the screen.
            if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
                return nameBox.keyPressed(keyCode, scanCode, modifiers) || nameBox.canConsumeInput();
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        if (nameBox != null && !nameBox.getValue().strip().equals(info.name())) {
            PacketDistributor.sendToServer(new RenameUnitPayload(info.entityId(), nameBox.getValue()));
        }
        super.removed();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        statTips.clear();
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        for (StatTip tip : statTips) {
            if (mouseX >= tip.x() && mouseX < tip.x() + tip.width() && mouseY >= tip.y() && mouseY < tip.y() + 16) {
                g.renderTooltip(font, tip.label(), mouseX, mouseY);
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int left = leftPos;
        int top = topPos;
        g.blitSprite(FRAME, left, top, W, H);

        // Title plaque.
        Component plaque = Component.translatable("screen.tdcore.unit.title");
        int pw = font.width(plaque) + 16;
        int px = left + (W - pw) / 2;
        g.fill(px, top - 5, px + pw, top + 9, 0xFF07060E);
        g.fill(px + 1, top - 4, px + pw - 1, top + 8, 0xFF2A1650);
        g.renderOutline(px + 1, top - 4, pw - 2, 12, GOLD);
        g.drawString(font, plaque, px + 8, top - 2, SPARK, false);

        // Portrait.
        int portraitX = left + PAD;
        int portraitY = top + NAME_Y;
        g.fill(portraitX, portraitY, portraitX + PORTRAIT_W, portraitY + PORTRAIT_H, 0xFF0E0C1A);
        g.renderOutline(portraitX, portraitY, PORTRAIT_W, PORTRAIT_H, 0xFF4B2391);
        if (menu.unit() != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, portraitX + 1, portraitY + 1, portraitX + PORTRAIT_W - 1,
                    portraitY + PORTRAIT_H - 1, 28, 0.0625F, mouseX, mouseY, menu.unit());
        }
        g.blitSprite(SEAL, portraitX + PORTRAIT_W - 14, portraitY + PORTRAIT_H - 14, 20, 20);
        String lvl = Integer.toString(info.level());
        g.drawString(font, lvl, portraitX + PORTRAIT_W - 4 - font.width(lvl) / 2, portraitY + PORTRAIT_H - 8, SPARK, true);

        // Name (the box is a widget), then class and level.
        int x = left + INFO_X;
        int right = left + W - PAD;
        int inner = right - x;
        int y = top + NAME_Y;
        g.fill(x, y + 12, right, y + 13, nameBox != null && nameBox.isFocused() ? GOLD : 0xFF4B2391);
        g.blitSprite(PENCIL, right - 9, y + 1, 9, 9);
        g.drawString(font, Component.translatable("screen.tdcore.unit.class_level", title, info.level(), info.maxLevel()),
                x, y + 16, LILAC, false);
        y += 28;

        // Health as hearts, one per 2 health, in one row (up to 15; more health still shows in the number).
        int hearts = Math.min(15, (int) Math.ceil(info.maxHealth() / 2F));
        for (int i = 0; i < hearts; i++) {
            int hx = x + i * 8;
            int hy = y;
            g.blitSprite(HEART_CONTAINER, hx, hy, 9, 9);
            float left2 = info.health() - i * 2;
            if (left2 >= 2) {
                g.blitSprite(HEART, hx, hy, 9, 9);
            } else if (left2 >= 1) {
                g.blitSprite(HEART_HALF, hx, hy, 9, 9);
            }
        }
        String hpText = fmt(info.health()) + " / " + fmt(info.maxHealth());
        g.drawString(font, hpText, right - font.width(hpText), y + 1, ROSE, true);
        y += 12;

        if (!info.resourceKey().isEmpty()) {
            String amount = fmt(info.resource()) + " / " + fmt(info.resourceCapacity());
            g.drawString(font, Component.translatable(info.resourceKey()), x, y, CYAN, false);
            g.drawString(font, amount, right - font.width(amount), y, TEXT, true);
            bar(g, BAR_MONSTERS, x, y + 9, inner, info.resourceCapacity() > 0 ? info.resource() / info.resourceCapacity() : 0F);
            y += 17;
        }

        Component xpLabel = info.xpNext() > 0
                ? Component.translatable("screen.tdcore.unit.xp", info.xp(), info.xpNext())
                : Component.translatable("screen.tdcore.unit.max_level");
        g.drawString(font, xpLabel, x, y, GOLD, false);
        bar(g, BAR_XP, x, y + 9, inner, info.xpNext() > 0 ? (float) info.xp() / info.xpNext() : 1F);

        // Stats row under the portrait. Armor is read live, so it follows what the unit wears.
        int sy = top + STATS_Y;
        int cell = (W - 2 * PAD) / 4;
        float armor = menu.unit() != null ? menu.unit().getArmorValue() : info.armor();
        stat(g, left + PAD, sy, cell, new ItemStack(Items.IRON_SWORD), "screen.tdcore.unit.damage", fmt(info.damage()));
        stat(g, left + PAD + cell, sy, cell, new ItemStack(Items.BOW), "screen.tdcore.unit.range", fmt(info.range()));
        stat(g, left + PAD + 2 * cell, sy, cell, new ItemStack(Items.FEATHER), "screen.tdcore.unit.attack_speed",
                String.format(Locale.ROOT, "%.2f", info.attackSpeed()));
        stat(g, left + PAD + 3 * cell, sy, cell, new ItemStack(Items.IRON_CHESTPLATE), "screen.tdcore.unit.armor", fmt(armor));

        // Slot backgrounds for the unit's gear and the player's inventory.
        for (Slot slot : menu.slots) {
            g.blitSprite(SLOT, left + slot.x - 1, top + slot.y - 1, 18, 18);
        }

        // Training progress (live) or the Recruit hint, under the experience bar (as many lines as fit).
        int statusY = y + 16;
        int trainingPct = menu.getTrainingPercent();
        Component statusMsg;
        if (trainingPct >= 0 && !info.trainingClassKey().isEmpty()) {
            statusMsg = Component.translatable("message.tdcore.training_status",
                    Component.translatable(info.trainingClassKey()), trainingPct, menu.getTrainingSecondsLeft());
        } else {
            statusMsg = info.status().orElse(null);
        }
        if (statusMsg != null) {
            List<FormattedCharSequence> lines = font.split(statusMsg, inner * 4 / 3);
            int fit = Math.max(0, (top + STATS_Y - 1 - statusY) / 7);
            g.pose().pushPose();
            g.pose().translate(x, statusY, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            for (int i = 0; i < Math.min(fit, lines.size()); i++) {
                g.drawString(font, lines.get(i), 0, Math.round(i * 7 / 0.75F), MUTED, false);
            }
            g.pose().popPose();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
    }

    private void stat(GuiGraphics g, int x, int y, int width, ItemStack icon, String key, String value) {
        g.fill(x + 2, y, x + width - 2, y + 16, 0xFF1E1838);
        g.renderOutline(x + 2, y, width - 4, 16, 0xFF4B2391);
        g.pose().pushPose();
        g.pose().translate(x + 4, y + 2, 0);
        g.pose().scale(0.75F, 0.75F, 1F);
        g.renderItem(icon, 0, 0);
        g.pose().popPose();
        g.drawString(font, value, x + 18, y + 4, TEXT, true);
        statTips.add(new StatTip(x + 2, y, width - 4, Component.translatable(key)));
    }

    private record StatTip(int x, int y, int width, Component label) {
    }

    private static String fmt(float value) {
        return value == Math.round(value) ? Integer.toString(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
    }
}
