package com.catastrophic.client.minigame;

import com.catastrophic.client.Draw;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The look all minigame screens share: graphite, thin dividers, few and muted colours. */
final class Cmi {
    static final int BACK = 0xFF12171A;
    static final int PANEL = 0xFF1A2427;
    static final int RAISED = 0xFF243135;
    static final int LINE = 0xFF31434A;
    static final int SOFT = 0xFF24333A;
    static final int TEXT = 0xFFE6E3D8;
    static final int DIM = 0xFF93A3A2;
    static final int FAINT = 0xFF5C6F72;
    static final int GREEN = 0xFF7FB898;
    static final int AMBER = 0xFFD2A354;
    static final int RED = 0xFFC75F52;
    static final int BLUE = 0xFF78AEBB;

    private Cmi() {}

    /** A flat surface with a hairline around it. */
    static void panel(GuiGraphics g, float x, float y, float w, float h) {
        Draw.Pixels p = Draw.pixels(g);
        p.add(x + 1, y, w - 2, h, LINE);
        p.add(x, y + 1, w, h - 2, LINE);
        p.add(x + 1, y + 1, w - 2, h - 2, 0xFF1C272A, 0xFF171F22);
        p.add(x + 1, y + 1, w - 2, 0.5F, 0xFF3B5057);
        p.end();
    }

    static void divider(GuiGraphics g, float x, float y, float w) {
        Draw.rect(g, x, y, w, 0.5F, LINE);
    }

    /** A small heading with a rule behind it. Returns the y below. */
    static float heading(GuiGraphics g, Component text, float x, float y, float w) {
        Draw.caption(g, text, x, y, FAINT);
        float from = x + Draw.captionWidth(text.getVisualOrderText()) + 3;
        if (from < x + w) divider(g, from, y + Draw.captionHeight() / 2 - 0.5F, x + w - from);
        return y + Draw.captionHeight() + 3;
    }

    /** The cap of a key and what it does. Returns the x behind it. */
    static float key(GuiGraphics g, Component key, Component action, float x, float y) {
        float w = Math.max(8, Draw.captionWidth(key.getVisualOrderText()) + 5);
        float h = Draw.captionHeight() + 3;
        Draw.Pixels p = Draw.pixels(g);
        p.add(x + 0.5F, y, w - 1, h, 0xFF4A6067);
        p.add(x, y + 0.5F, w, h - 1, 0xFF4A6067);
        p.add(x + 0.5F, y + 0.5F, w - 1, h - 2, 0xFF2C3C41);
        p.end();
        Draw.captionCentered(g, key.getVisualOrderText(), x + w / 2 + 0.25F, y + 1.25F, TEXT);
        Draw.caption(g, action, x + w + 3, y + 1.25F, DIM);
        return x + w + 3 + Draw.captionWidth(action.getVisualOrderText()) + 8;
    }

    static void button(GuiGraphics g, float x, float y, float w, float h, Component label, boolean over, int accent) {
        Draw.Pixels p = Draw.pixels(g);
        p.add(x + 0.5F, y, w - 1, h, over ? accent : 0xFF46595F);
        p.add(x, y + 0.5F, w, h - 1, over ? accent : 0xFF46595F);
        p.add(x + 0.5F, y + 0.5F, w - 1, h - 1, over ? 0xFF344A4C : 0xFF26343A, over ? 0xFF27383A : 0xFF1E292D);
        p.end();
        Draw.captionCentered(g, label.getVisualOrderText(), x + w / 2, y + (h - Draw.captionHeight()) / 2 + 0.25F, over ? 0xFFFFFFFF : TEXT);
    }

    /** A thin meter in segments. */
    static void meter(GuiGraphics g, float x, float y, float w, float h, float value, int color) {
        Draw.Pixels p = Draw.pixels(g);
        int cells = (int) (w / 3);
        float cell = w / cells;
        float lit = Mth.clamp(value, 0, 1) * cells;
        for (int i = 0; i < cells; i++) {
            float full = Mth.clamp(lit - i, 0, 1);
            p.add(x + i * cell, y, cell - 0.5F, h, 0xFF2A383D);
            if (full > 0) p.add(x + i * cell, y, (cell - 0.5F) * full, h, color);
        }
        p.end();
    }

    /** Good is green, middling amber, bad a muted red. */
    static int grade(float value) {
        return value < 0.5F ? Draw.mix(RED, AMBER, value * 2) : Draw.mix(AMBER, GREEN, value * 2 - 1);
    }

    /** A label on the left and a value on the right. Returns the y below. */
    static float row(GuiGraphics g, Component label, String value, float x, float y, float w, int color) {
        Draw.caption(g, label, x, y, DIM);
        Draw.captionRight(g, value, x + w, y, color);
        return y + Draw.captionHeight() + 2.5F;
    }

    /** As much of a text as fits, on one line. */
    static void clipped(GuiGraphics g, String text, float x, float y, float w, int color) {
        while (text.length() > 1 && Draw.captionWidth(text) > w) text = text.substring(0, text.length() - 1);
        Draw.caption(g, text, x, y, color);
    }

    /** A tick made of pixels. */
    static void tick(GuiGraphics g, float x, float y, int color) {
        Draw.Pixels p = Draw.pixels(g);
        for (int i = 0; i < 6; i++) p.add(x + i * 0.75F, y + (i < 2 ? 1.5F + i : 3.75F - i) * 0.75F + 0.75F, 0.75F, 1.5F, color);
        p.end();
    }
}
