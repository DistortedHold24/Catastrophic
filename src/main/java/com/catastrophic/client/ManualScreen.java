package com.catastrophic.client;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ManualPages.Page;
import com.catastrophic.client.ManualPages.Part;
import com.catastrophic.client.ManualPages.Spread;
import com.catastrophic.client.ManualPages.Target;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The medical manual, open on a table: two pages, four cloth tabs, and leaves that turn. What is written stands in ManualPages. */
public final class ManualScreen extends Screen {
    private static final int W = 416, H = 232;
    private static final int COVER_TOP = 10, PAPER_X = 10, PAPER_Y = 17, PAPER_W = 396, PAPER_H = 207;
    private static final int SPINE = W / 2;
    private static final int LEFT = 21, RIGHT = SPINE + 15, TOP = 34;
    private static final int TAB_X = 34, TAB_W = 78, TAB_STEP = 90;
    /** The outer edge of a page, which turns it. */
    private static final int MARGIN = 12;
    private static final int[] TABS = {0xFF96342A, 0xFF3E5C7A, 0xFFB0803A, 0xFF24604A};
    private static final long TURN_MILLIS = 320;
    private static final ResourceLocation COVER = Draw.texture("manual/cover"), PAPER = Draw.texture("manual/paper");

    // Kept, so that the book opens where it was closed, and so that it can tell when pages have come apart since.
    private static Target last = Target.TITLE;
    private static int offset;
    private static int opened = -1;

    private final int experience;
    private ManualPages pages;
    private int at;
    /** The spread the leaf is coming from, and since when. */
    private int from;
    private long turned;
    private float scale = 1;
    private float left;
    private float top;

    private ManualScreen(int experience) {
        super(Component.translatable("item.catastrophic.medical_manual"));
        this.experience = experience;
    }

    /** For the showcase: what hangs over the edge of a page, at every size the letters can have. */
    public static List<String> misfits() {
        List<String> all = new ArrayList<>();
        for (float pixels : new float[] {1, 1.5F, 2, 2.5F, 3, 4, 5, 6}) {
            Draw.sized(pixels / (float) Minecraft.getInstance().getWindow().getGuiScale(), () -> new ManualPages(1_000_000).overflowing().forEach(each -> all.add(pixels + ": " + each)));
        }
        return all;
    }

    public static void open(int experience) {
        ManualScreen screen = new ManualScreen(experience);
        Minecraft.getInstance().setScreen(screen);
        ClientEvents.playUi(ModSounds.BOOK_OPEN.get(), 1, 0.8F);
        if (opened >= 0 && screen.pages.open > opened) ClientEvents.playUi(ModSounds.UNLOCK.get(), 1, 0.7F);
        opened = screen.pages.open;
    }

    /** For the showcase. @param chapter -1 for the contents */
    public static void open(int experience, int part, int chapter, int spread) {
        last = part < 0 ? Target.TITLE : new Target(Part.values()[part], chapter);
        offset = spread;
        open(experience);
    }

    @Override
    protected void init() {
        scale = Draw.fit(W, H, 2);
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
        // Text is broken into lines at the size it is drawn with.
        Draw.sized(scale, () -> pages = new ManualPages(experience));
        at = from = Mth.clamp(pages.start(last) + offset, 0, pages.spreads.size() - 1);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        ClientEvents.playUi(ModSounds.BOOK_CLOSE.get(), 1, 0.7F);
    }

    // --- Turning ---

    private void turnTo(int spread) {
        spread = Mth.clamp(spread, 0, pages.spreads.size() - 1);
        if (spread == at) return;
        from = at;
        at = spread;
        turned = Util.getMillis();
        last = pages.spreads.get(at).target();
        offset = at - pages.start(last);
        ClientEvents.playUi(ModSounds.PAGE.get(), 0.9F + (float) Math.random() * 0.2F, 0.7F);
    }

    private void turnTo(Target target) {
        turnTo(pages.start(target));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        float mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        Draw.push(g, left, top, scale);
        tabs(g, mx, my);
        Draw.rect(g, 3, COVER_TOP + 4, W, H - COVER_TOP - 2, 0x60000000);
        g.blit(COVER, 0, COVER_TOP, 0, 0, W, H - COVER_TOP, W, H - COVER_TOP);
        g.blit(PAPER, PAPER_X, PAPER_Y, 0, 0, PAPER_W, PAPER_H, PAPER_W, PAPER_H);
        float t = (Util.getMillis() - turned) / (float) TURN_MILLIS;
        if (from == at || t >= 1) {
            from = at;
            page(g, at, false, mx, my);
            page(g, at, true, mx, my);
            corners(g, mx, my);
        } else {
            boolean forward = at > from;
            page(g, forward ? from : at, false, -1, -1);
            page(g, forward ? at : from, true, -1, -1);
            leaf(g, forward, t * t * (3 - 2 * t));
        }
        Draw.pop(g);
    }

    /** One leaf on its way, seen from above: it gets narrow, stands upright, and gets wide on the other side. */
    private void leaf(GuiGraphics g, boolean forward, float t) {
        boolean front = t < 0.5F, right = front == forward;
        float wide = Math.max(0.03F, Math.abs(Mth.cos(t * Mth.PI)));
        int shade = Draw.alpha(0x2A1C0C, 0.4F * (1 - wide));
        g.flush();
        g.pose().pushPose();
        g.pose().translate(SPINE, 0, 0);
        g.pose().scale(wide, 1, 1);
        g.pose().translate(-SPINE, 0, 0);
        g.blit(PAPER, right ? SPINE : PAPER_X, PAPER_Y, right ? PAPER_W / 2F : 0, 0, PAPER_W / 2, PAPER_H, PAPER_W, PAPER_H);
        page(g, front ? from : at, right, -1, -1);
        g.flush();
        Draw.rect(g, right ? SPINE : PAPER_X, PAPER_Y, PAPER_W / 2F, PAPER_H, shade);
        g.pose().popPose();
        // Its shadow on the page below.
        float edge = SPINE + (right ? 1 : -1) * PAPER_W / 2F * wide;
        for (int i = 0; i < 10; i++) Draw.rect(g, right ? edge + i : edge - i - 1, PAPER_Y, 1, PAPER_H, Draw.alpha(0x2A1C0C, 0.22F * (1 - wide * 0.7F) * (1 - i / 10F)));
    }

    private void page(GuiGraphics g, int index, boolean right, float mx, float my) {
        Spread spread = pages.spreads.get(index);
        Page page = right ? spread.right() : spread.left();
        float x = right ? RIGHT : LEFT;
        if (page.number > 0) {
            Target of = page.target;
            Component head = right ? of.name() : Component.translatable(of.part().key());
            if (pages.shut(of) && right) head = Component.translatable("manual.catastrophic.sealed");
            float w = Draw.captionWidth(head.getVisualOrderText());
            Draw.caption(g, head, right ? x + ManualPages.WIDTH - w : x, TOP - 9, ManualPages.PALE);
            Draw.rect(g, x, TOP - 3.5F, ManualPages.WIDTH, 0.5F, 0x808D7B5B);
            String number = Integer.toString(page.number);
            float cx = x + ManualPages.WIDTH / 2F, y = TOP + ManualPages.HEIGHT + 4;
            Draw.caption(g, number, cx - Draw.captionWidth(number) / 2, y, ManualPages.INK);
            for (int side = -1; side <= 1; side += 2) Draw.rect(g, cx + side * 13 - 4, y + Draw.captionHeight() / 2, 8, 0.5F, ManualPages.PALE);
            if (page.blocks.isEmpty()) ornament(g, cx, TOP + ManualPages.HEIGHT / 2F);
        }
        ManualPages.draw(g, page, x, TOP, mx, my);
    }

    /** What printers put on a page that stayed empty. */
    private static void ornament(GuiGraphics g, float cx, float cy) {
        Draw.Pixels p = Draw.pixels(g);
        for (int i = -3; i <= 3; i++) p.add(cx + i - 0.5F, cy - 3 + Math.abs(i), 1, 7 - 2 * Math.abs(i), ManualPages.RED);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 26; i++) p.add(cx + side * (7 + i) - 0.5F, cy + Math.round(Mth.sin(i * 0.36F) * 2), 1, 1, ManualPages.PALE);
            p.add(cx + side * 36 - 1.5F, cy - 1, 3, 3, ManualPages.GREEN);
        }
        p.end();
    }

    private void tabs(GuiGraphics g, float mx, float my) {
        Part open = pages.spreads.get(at).target().part();
        for (Part part : Part.values()) {
            int i = part.ordinal();
            float x = TAB_X + i * TAB_STEP, y = part == open ? 0 : tabAt(mx, my) == i ? 1 : 2;
            Draw.rect(g, x + 1, y, TAB_W - 2, 1, Draw.mix(TABS[i], 0xFFFFFFFF, 0.25F));
            Draw.rect(g, x, y + 1, TAB_W, COVER_TOP + 3 - y, TABS[i]);
            for (int k = 3; k < TAB_W - 3; k += 4) Draw.rect(g, x + k, y + 1.5F, 2, 0.5F, 0x60FFFFFF); // A seam.
            Component name = Component.translatable(part.key());
            Draw.captionCentered(g, name.getVisualOrderText(), x + TAB_W / 2F, y + 3.5F, 0xFFF6EFDA);
        }
    }

    private static int tabAt(float mx, float my) {
        if (my < 0 || my >= COVER_TOP + 1 || mx < TAB_X) return -1;
        int i = (int) ((mx - TAB_X) / TAB_STEP);
        return i < Part.values().length && mx - TAB_X - i * TAB_STEP < TAB_W ? i : -1;
    }

    /** -1 to turn back, 1 to turn on, 0 anywhere else. */
    private int edgeAt(float mx, float my) {
        if (my < PAPER_Y || my >= PAPER_Y + PAPER_H || pages.spreads.size() < 2) return 0;
        boolean low = my > PAPER_Y + PAPER_H - 24;
        if (at > 0 && mx >= PAPER_X && mx < PAPER_X + (low ? 40 : MARGIN)) return -1;
        return at < pages.spreads.size() - 1 && mx < PAPER_X + PAPER_W && mx >= PAPER_X + PAPER_W - (low ? 40 : MARGIN) ? 1 : 0;
    }

    /** The lower corners lift where a hand could take them. */
    private void corners(GuiGraphics g, float mx, float my) {
        int edge = edgeAt(mx, my);
        for (int side = -1; side <= 1; side += 2) {
            if (side < 0 ? at == 0 : at == pages.spreads.size() - 1) continue;
            int size = edge == side ? 14 : 7;
            float corner = side < 0 ? PAPER_X : PAPER_X + PAPER_W, foot = PAPER_Y + PAPER_H;
            Draw.Pixels p = Draw.pixels(g);
            for (int i = 0; i < size; i++) {
                float w = size - i, x = side < 0 ? corner : corner - w;
                p.add(x, foot - 1 - i, w, 1, 0xFFC9BB92); // The next page looks out below.
                float fold = side < 0 ? corner + w - 1 : corner - w;
                p.add(fold, foot - 1 - i, 1, 1, 0xFF9A875C);
                p.add(side < 0 ? corner + w : corner - w - Math.min(i, 3), foot - 1 - i, Math.min(i, 3), 1, 0x40402A10);
            }
            p.end();
        }
    }

    @Nullable
    private Target linkAt(float mx, float my) {
        Spread spread = pages.spreads.get(at);
        Target target = ManualPages.at(spread.left(), LEFT, TOP, mx, my);
        return target != null ? target : ManualPages.at(spread.right(), RIGHT, TOP, mx, my);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float mx = (float) ((mouseX - left) / scale), my = (float) ((mouseY - top) / scale);
        int tab = tabAt(mx, my), edge = edgeAt(mx, my);
        Target link = linkAt(mx, my);
        if (button == 1) turnTo(new Target(pages.spreads.get(at).target().part() == null ? Part.INSTRUCTIONS : pages.spreads.get(at).target().part(), -1));
        else if (tab >= 0) turnTo(new Target(Part.values()[tab], -1));
        else if (link != null) turnTo(link);
        else if (edge != 0) turnTo(at + edge);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (amount != 0) turnTo(at + (amount > 0 ? -1 : 1));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        switch (key) {
            case InputConstants.KEY_LEFT, InputConstants.KEY_UP, InputConstants.KEY_PAGEUP -> turnTo(at - 1);
            case InputConstants.KEY_RIGHT, InputConstants.KEY_DOWN, InputConstants.KEY_PAGEDOWN -> turnTo(at + 1);
            case InputConstants.KEY_HOME -> turnTo(0);
            default -> {
                if (!minecraft.options.keyInventory.matches(key, scanCode)) return super.keyPressed(key, scanCode, modifiers);
                onClose();
            }
        }
        return true;
    }
}
