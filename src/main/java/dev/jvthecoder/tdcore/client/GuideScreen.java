package dev.jvthecoder.tdcore.client;

import dev.jvthecoder.tdcore.guide.GuideBook;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.jvthecoder.tdcore.client.WaveHudLayer.*;

/**
 * The guide as an open book, in the Village Heart frame. The first spread is the cover (left) and a
 * clickable table of contents (right); a chapter opens with its picture and title on the left page and its
 * text running across both pages, with page arrows and a link back to the contents.
 */
public final class GuideScreen extends Screen {
    private static final int W = 320;
    private static final int H = 204;
    private static final int PAD = 14;
    private static final int GUTTER = 10;
    private static final int LINE = 10;
    private static final int ROW = 17;
    private static final int ROW_CHAPTER = 11;
    private static final int ROW_SECTION = 8;

    /** -1 is the contents; otherwise an index into {@link #chapters()}. */
    private int chapter = -1;
    private int spread;
    private PageButton back;
    private PageButton forward;

    public GuideScreen() {
        super(Component.translatable("book.tdcore.guide.title"));
    }

    private static List<GuideBook.Page> chapters() {
        return GuideBook.PAGES.subList(1, GuideBook.PAGES.size())
                .stream().filter(p -> !p.isSection()).toList();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    private int pageWidth() {
        return W / 2 - PAD - GUTTER;
    }

    @Override
    protected void init() {
        back = addRenderableWidget(new PageButton(left() + PAD, top() + H - PAD - 13, false, b -> turn(-1), true));
        forward = addRenderableWidget(new PageButton(left() + W - PAD - 23, top() + H - PAD - 13, true, b -> turn(1), true));
        updateButtons();
    }

    private void turn(int by) {
        if (chapter < 0) {
            return;
        }
        int next = spread + by;
        if (next < 0) {
            // Back from a chapter's first spread: the previous chapter's last spread, or the contents.
            if (chapter == 0) {
                chapter = -1;
            } else {
                chapter--;
                spread = spreads(chapter) - 1;
            }
        } else if (next >= spreads(chapter)) {
            if (chapter < chapters().size() - 1) {
                chapter++;
                spread = 0;
            }
        } else {
            spread = next;
        }
        updateButtons();
    }

    private void open(int index) {
        chapter = index;
        spread = 0;
        updateButtons();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
    }

    private void updateButtons() {
        back.visible = chapter >= 0;
        forward.visible = chapter >= 0 && (chapter < chapters().size() - 1 || spread < spreads(chapter) - 1);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_PAGE_UP) {
            turn(-1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
            turn(1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && chapter >= 0) {
            chapter = -1;
            updateButtons();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (chapter < 0) {
                int hit = contentsRowAt(mouseX, mouseY);
                if (hit >= 0) {
                    open(hit);
                    return true;
                }
            } else if (overContentsLink(mouseX, mouseY)) {
                chapter = -1;
                updateButtons();
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // ---- Layout ----------------------------------------------------------------------------

    private int rightPageX() {
        return left() + W / 2 + GUTTER;
    }

    private int contentsRowAt(double mx, double my) {
        int x = rightPageX();
        int y = top() + PAD + 4 + 18;
        int chapterIdx = 0;
        for (GuideBook.Page page : GuideBook.PAGES.subList(1, GuideBook.PAGES.size())) {
            if (page.isSection()) {
                y += ROW_SECTION;
            } else {
                if (mx >= x - 2 && mx < x + pageWidth() && my >= y - 2 && my < y + ROW_CHAPTER - 2) {
                    return chapterIdx;
                }
                chapterIdx++;
                y += ROW_CHAPTER;
            }
        }
        return -1;
    }

    private Component contentsLink() {
        return Component.translatable("book.tdcore.guide.contents_link");
    }

    private boolean overContentsLink(double mx, double my) {
        int w = font.width(contentsLink());
        int x = rightPageX() + (pageWidth() - w) / 2;
        int y = top() + H - PAD - 9;
        return mx >= x - 2 && mx < x + w + 2 && my >= y - 2 && my < y + 10;
    }

    /**
     * A chapter's text laid out in pages: page 0 is the left page under the picture and title, the rest are
     * full pages. Paragraphs move whole to the next page when they don't fit, so a page never breaks
     * mid-sentence unless one paragraph is longer than a page.
     */
    private List<List<FormattedCharSequence>> pages(int index) {
        String body = Component.translatable("book.tdcore.guide." + chapters().get(index).id() + ".body").getString();
        List<List<FormattedCharSequence>> pages = new ArrayList<>();
        List<FormattedCharSequence> page = new ArrayList<>();
        pages.add(page);
        for (String paragraph : body.split("\n\n")) {
            List<FormattedCharSequence> lines = font.split(Component.literal(paragraph), pageWidth());
            int capacity = pages.size() == 1 ? firstPageLines() : fullPageLines();
            int gap = page.isEmpty() ? 0 : 1;
            if (!page.isEmpty() && page.size() + gap + lines.size() > capacity) {
                page = new ArrayList<>();
                pages.add(page);
                capacity = fullPageLines();
                gap = 0;
            }
            if (gap > 0) {
                page.add(FormattedCharSequence.EMPTY);
            }
            for (FormattedCharSequence line : lines) {
                if (page.size() >= capacity) {
                    page = new ArrayList<>();
                    pages.add(page);
                    capacity = fullPageLines();
                }
                page.add(line);
            }
        }
        return pages;
    }

    private int firstPageLines() {
        return (H - 2 * PAD - 4 - GuideIllustrations.HEIGHT - 16 - 16) / LINE;
    }

    private int fullPageLines() {
        return (H - 2 * PAD - 22) / LINE;
    }

    private int spreads(int index) {
        return (pages(index).size() + 1) / 2;
    }

    // ---- Drawing ---------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int left = left();
        int top = top();
        g.blitSprite(FRAME, left, top, W, H);
        // The spine between the two pages.
        int mid = left + W / 2;
        g.fill(mid - 3, top + 8, mid + 3, top + H - 8, 0xFF0B0A16);
        g.fill(mid - 1, top + 8, mid + 1, top + H - 8, 0xFF6B4A1A);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (chapter < 0) {
            renderCover(g);
            renderContents(g, mouseX, mouseY);
        } else {
            renderChapter(g, mouseX, mouseY);
        }
    }

    private void renderCover(GuiGraphics g) {
        int x = left() + PAD + 4;
        int cx = left() + W / 4;
        int y = top() + PAD + 4;
        g.blitSprite(SEAL, cx - 26, y, 52, 52);
        bigItem(g, "tdcore:core", cx - 16, y + 10, 2F);
        y += 58;
        Component name = Component.literal("Village Heart");
        g.pose().pushPose();
        g.pose().translate(cx - font.width(name) * 0.75F, y, 0);
        g.pose().scale(1.5F, 1.5F, 1F);
        g.drawString(font, name, 0, 0, GOLD, true);
        g.pose().popPose();
        y += 16;
        Component subtitle = Component.translatable("book.tdcore.guide.title");
        g.drawString(font, subtitle, cx - font.width(subtitle) / 2, y, LILAC, false);
        y += 14;
        List<FormattedCharSequence> intro = font.split(Component.translatable("book.tdcore.guide.welcome.body"), pageWidth());
        float scale = intro.size() * LINE > top() + H - PAD - y ? 0.8F : 1F;
        if (scale < 1F) {
            intro = font.split(Component.translatable("book.tdcore.guide.welcome.body"), (int) (pageWidth() / scale));
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1F);
        for (int i = 0; i < intro.size(); i++) {
            g.drawString(font, intro.get(i), 0, i * LINE, TEXT, false);
        }
        g.pose().popPose();
    }

    private void renderContents(GuiGraphics g, int mouseX, int mouseY) {
        int x = rightPageX();
        int y = top() + PAD + 4;
        Component heading = Component.translatable("book.tdcore.guide.contents");
        g.drawString(font, heading, x, y, GOLD, true);
        g.fill(x, y + 11, x + pageWidth(), y + 12, 0xFF7B3FE4);
        int hovered = contentsRowAt(mouseX, mouseY);
        y += 18;
        int chapterIdx = 0;
        for (GuideBook.Page page : GuideBook.PAGES.subList(1, GuideBook.PAGES.size())) {
            if (page.isSection()) {
                g.drawString(font, Component.translatable("book.tdcore.guide." + page.id() + ".title"),
                        x, y, GOLD, false);
                g.fill(x, y + 7, x + pageWidth(), y + 8, 0x996B4A1A);
                y += ROW_SECTION;
            } else {
                if (chapterIdx == hovered) {
                    g.fill(x - 2, y - 2, x + pageWidth(), y + ROW_CHAPTER - 2, 0xFF2A1650);
                    g.renderOutline(x - 2, y - 2, pageWidth() + 2, ROW_CHAPTER - 1, 0xFF7B3FE4);
                }
                bigItem(g, page.icon(), x, y - 1, 0.6F);
                g.drawString(font, Component.translatable("book.tdcore.guide." + page.id() + ".title"),
                        x + 12, y + 1, chapterIdx == hovered ? SPARK : TEXT, false);
                chapterIdx++;
                y += ROW_CHAPTER;
            }
        }
    }

    private void renderChapter(GuiGraphics g, int mouseX, int mouseY) {
        GuideBook.Page page = chapters().get(chapter);
        List<List<FormattedCharSequence>> pages = pages(chapter);
        int lx = left() + PAD + 4;
        int rx = rightPageX();
        int top = top() + PAD + 4;

        int leftPage = spread * 2;
        if (spread == 0) {
            // The chapter's picture and title on the left page, above the start of the text.
            int cx = left() + W / 4;
            GuideIllustrations.draw(g, font, page.id(), cx - GuideIllustrations.WIDTH / 2, top - 4,
                    minecraft.level != null ? minecraft.level.getGameTime() + minecraft.getTimer().getGameTimeDeltaPartialTick(false) : 0F);
            Component heading = Component.translatable("book.tdcore.guide." + page.id() + ".title");
            g.drawString(font, heading, cx - font.width(heading) / 2, top + GuideIllustrations.HEIGHT + 2, GOLD, true);
            drawLines(g, pages.get(0), lx, top + GuideIllustrations.HEIGHT + 16);
        } else if (leftPage < pages.size()) {
            drawLines(g, pages.get(leftPage), lx, top);
        }
        if (leftPage + 1 < pages.size()) {
            drawLines(g, pages.get(leftPage + 1), rx, top);
        }

        // Link back to the contents, and the chapter's place in the book.
        Component link = contentsLink();
        int lw = font.width(link);
        int linkX = rightPageX() + (pageWidth() - lw) / 2;
        int linkY = top() + H - PAD - 9;
        g.drawString(font, link, linkX, linkY, overContentsLink(mouseX, mouseY) ? SPARK : MUTED, false);
        String number = (chapter + 1) + " / " + chapters().size();
        g.drawString(font, number, left() + W / 4 - font.width(number) / 2, linkY, MUTED, false);
    }

    private void drawLines(GuiGraphics g, List<FormattedCharSequence> lines, int x, int y) {
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), x, y + i * LINE, TEXT, false);
        }
    }

    private void bigItem(GuiGraphics g, String id, int x, int y, float scale) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1F);
        g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(key)), 0, 0);
        g.pose().popPose();
    }
}
