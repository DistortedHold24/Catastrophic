package com.catastrophic.client.minigame;

import com.catastrophic.ClientConfig;
import com.catastrophic.ModSounds;
import com.catastrophic.health.Treatment;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.TransfuseProcedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A bedside: a bag on a pole, a roller clamp, a line through a warmer, and the arm it runs into. */
final class TransfuseGame extends Workspace<TransfuseProcedure> {
    private static final float BAG_X = 64;
    private static final float BAG_Y = 13;
    private static final float ROLLER_X = TransfuseProcedure.ROLLER_X;
    private static final float ROLLER_TOP = TransfuseProcedure.ROLLER_TOP;
    private static final float ROLLER = TransfuseProcedure.ROLLER;
    private static final int BLOOD = 0xFF8E1620;

    /** How the patient has taken it, for the chart. */
    private final float[] history = new float[58];
    private float untilSample;
    private float drop;

    TransfuseGame(TransfuseProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        if ((untilSample -= seconds) <= 0) {
            untilSample = 0.3F;
            System.arraycopy(history, 1, history, 0, history.length - 1);
            history[history.length - 1] = p.reaction;
        }
        if (p.flow > 0.02F) drop = (drop + seconds * (0.6F + p.flow * 5)) % 1;
        Props.scene(g, "transfuse");
        bag(g);
        line(g);
        roller(g);
        arm(g);
        warmer(g);
        monitor(g);
        for (float[] bubble : p.bubbles) bubble(g, bubble[0]);
        drawSpecks(g, seconds);
    }

    /** Salt water, not blood. */
    private boolean clear() {
        return p.treatment == Treatment.SALINE;
    }

    private void bag(GuiGraphics g) {
        Props.shadow(g, BAG_X + 5, BAG_Y + 34, 26, 32, 0.45F);
        Props.sprite(g, "bag", BAG_X, BAG_Y);
        float top = BAG_Y + 12, h = 42 * p.bag;
        float slosh = Mth.sin(time * 1.6F) * 0.5F;
        Draw.Pixels pixels = Draw.pixels(g);
        pixels.add(BAG_X - 16, top, 32, 42, 0x60E8DCD0);
        for (int i = 0; i < 32; i++) {
            float y = top + 42 - h + (i - 16) * 0.06F * slosh;
            float edge = Math.abs(i - 15.5F) / 16;
            int color = clear() ? Draw.mix(0xFFC4E2E8, 0xFF7FA9B6, edge * edge) : Draw.mix(0xFFA81E2A, 0xFF4E0A12, edge * edge);
            if (h > 0.5F) pixels.add(BAG_X - 16 + i, y, 1, top + 42 - y, color, Draw.mix(color, clear() ? 0xFF3C5A66 : 0xFF1A0406, 0.35F));
            if (h > 0.5F) pixels.add(BAG_X - 16 + i, y, 1, 0.5F, clear() ? 0xFFF2FAFA : 0xFFD86A6C);
        }
        // The label, and a scale down the side.
        pixels.add(BAG_X - 11, top + 8, 22, 17, 0xF0EFE9DA);
        pixels.add(BAG_X - 11, top + 8, 22, 3.5F, 0xFF4C7A72);
        for (int i = 0; i < 4; i++) pixels.add(BAG_X - 9, top + 14 + i * 2.5F, i == 3 ? 9 : 17 - i * 3, 0.75F, 0xFF8A8F88);
        for (int i = 0; i <= 8; i++) pixels.add(BAG_X + 12, top + i * 5.25F, i % 4 == 0 ? 4 : 2.5F, 0.5F, 0xB0F4EEE0);
        pixels.add(BAG_X - 15, top + 1, 1.5F, 39, 0x50FFFFFF);
        pixels.end();

        // The drip chamber.
        Draw.rect(g, BAG_X - 3.5F, 80, 7, 14, 0x70C8D8D8);
        Draw.gradient(g, BAG_X - 3.5F, 89, 7, 8, clear() ? 0xFFA8D0DA : BLOOD, clear() ? 0xFF6A97A6 : 0xFF56101A);
        if (p.flow > 0.02F && p.bag > 0) Draw.disc(g, BAG_X, 81 + drop * drop * 8, 1.1F, 1.5F, clear() ? 0xFFE4F4F6 : 0xFFC03A40, clear() ? 0xFFA8D0DA : BLOOD);
        Props.sprite(g, "drip", BAG_X, 76);
    }

    private void line(GuiGraphics g) {
        int n = 40;
        float[] xs = new float[n], ys = new float[n];
        for (int i = 0; i < n; i++) {
            float[] at = TransfuseProcedure.along(i / (n - 1F));
            xs[i] = at[0];
            ys[i] = at[1];
        }
        Props.tube(g, xs, ys, n, 5, p.bag < 1 || p.flow > 0 ? clear() ? 0xFF9CC8D4 : 0xFF7E1620 : 0xFF8C9EA0);
    }

    private void roller(GuiGraphics g) {
        Props.shadow(g, ROLLER_X + 3, ROLLER_TOP + ROLLER / 2 + 4, 14, 40, 0.4F);
        Props.sprite(g, "roller", ROLLER_X, ROLLER_TOP + ROLLER / 2);
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i <= 10; i++) pixels.add(ROLLER_X + 11, ROLLER_TOP + i * ROLLER / 10, i % 5 == 0 ? 5 : 3, 0.5F, 0xC0E6E3D8);
        pixels.end();
        Props.sprite(g, "wheel", ROLLER_X, ROLLER_TOP + (1 - p.flow) * ROLLER);
        if (atRoller()) Draw.chamferEdge(g, ROLLER_X - 8, ROLLER_TOP + (1 - p.flow) * ROLLER - 9, 16, 18, 1, 1, Cmi.GREEN);
    }

    private void arm(GuiGraphics g) {
        Props.shadow(g, 214, 146, 44, 13, 0.4F);
        // Hives and flush come with the reaction.
        float bad = Mth.clamp(p.reaction, 0, 1);
        Props.sprite(g, "arm", 206, 130, 0, 1, Draw.mix(0xFFFFFFFF, 0xFFFF9A8C, bad * 0.7F));
        if (bad > 0.25F) for (int i = 0; i < 9; i++) {
            float x = 192 + i * 37 % 48, y = 122 + i * 23 % 15;
            Draw.disc(g, x, y, 2.6F * bad, 2 * bad, Draw.alpha(0xE8A090, bad), Draw.alpha(0xB03A34, bad * 0.8F));
        }
    }

    private void warmer(GuiGraphics g) {
        boolean on = p.warming();
        if (on) Draw.disc(g, 108, 155, 40, 20, calm() ? 0x40E08040 : Draw.alpha(0xE08040, 0.3F + 0.08F * Mth.sin(time * 8)), 0x00E08040);
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < 12; i++) {
            boolean lit = i < p.warmth * 12;
            float share = i / 12F;
            int color = share < TransfuseProcedure.COOL ? Cmi.BLUE : share < TransfuseProcedure.HOT ? Cmi.GREEN : Cmi.RED;
            pixels.add(91 + i * 2.9F, 143.5F, 2.4F, 5, lit ? color : 0xFF1A2A2C);
        }
        pixels.add(128, 141, 2, 2, on ? 0xFFFFB060 : 0xFF4A3A30);
        pixels.end();
    }

    /** How the patient takes it: a pen on paper. */
    private void monitor(GuiGraphics g) {
        float x = 118, y = 8, w = 118, h = 56;
        Draw.rect(g, x + 2, y + 3, w, h, 0x50000000);
        Cmi.panel(g, x, y, w, h);
        Draw.caption(g, text("chart"), x + 4, y + 3, Cmi.DIM);
        float left = p.fresh();
        Draw.captionRight(g, left > 0 ? text("fresh", Math.round(left)).getString() : text("spoiled").getString(), x + w - 4, y + 3, left > 15 ? Cmi.DIM : Cmi.RED);
        float top = y + 12, height = h - 16;
        Draw.rect(g, x + 1, top + 0.4F * height, w - 2, 0.5F, 0x60D2A354);
        float[] xs = new float[history.length], ys = new float[history.length];
        for (int i = 0; i < history.length; i++) {
            float shiver = history[i] * Mth.sin(i * 2.4F) * 0.12F;
            xs[i] = x + 2 + i * 2;
            ys[i] = top + height * (1 - Mth.clamp(history[i] + shiver, 0, 1));
        }
        int color = p.reaction > 0.6F ? Cmi.RED : p.reaction > 0.3F ? Cmi.AMBER : Cmi.GREEN;
        Draw.trace(g, xs, ys, history.length, color);
        Draw.rect(g, xs[history.length - 1] - 1, ys[history.length - 1] - 1, 3, 3, color);
    }

    private void bubble(GuiGraphics g, float share) {
        float[] at = TransfuseProcedure.along(share);
        boolean over = Math.abs(p.handX - at[0]) + Math.abs(p.handY - at[1]) < 12;
        Draw.disc(g, at[0], at[1], 3.4F, 3, 0xF0F4FAFA, 0xC0B4C8CC);
        Draw.disc(g, at[0] - 1, at[1] - 1, 0.9F, 0xFFFFFFFF);
        Draw.arc(g, at[0], at[1], 6.5F + (calm() ? 0 : Mth.sin(time * 8)), 1, 0, Mth.TWO_PI, over ? Cmi.GREEN : Cmi.AMBER);
    }

    private boolean atRoller() {
        return Math.abs(p.handX - ROLLER_X) < 14 && p.handY > ROLLER_TOP - 14 && p.handY < ROLLER_TOP + ROLLER + 14;
    }

    @Override
    protected boolean target() {
        if (atRoller()) return true;
        for (float[] bubble : p.bubbles) {
            float[] at = TransfuseProcedure.along(bubble[0]);
            if (Math.abs(p.handX - at[0]) + Math.abs(p.handY - at[1]) < 12) return true;
        }
        return false;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        readout(g, Math.round((1 - p.bag) * 450) + "", text("progress"), x, y, w, Cmi.TEXT);
        Cmi.meter(g, x, y + 11, w, 4, 1 - p.bag, 0xFFA8383C);
        float next = Cmi.row(g, text("flow"), Math.round(p.flow * 120) + " ml/min", x, y + 19, w, Cmi.TEXT);
        next = Cmi.row(g, text("warmth"), ClientConfig.degrees(6 + p.warmth * 38), x, next, w, p.warmth < TransfuseProcedure.COOL ? Cmi.BLUE : p.warmth > TransfuseProcedure.HOT ? Cmi.RED : Cmi.GREEN);
        Draw.caption(g, text("power"), x, next, Cmi.DIM);
        Cmi.meter(g, x + 28, next + 1.5F, w - 28, 3, p.power, p.power < 0.2F ? Cmi.RED : Cmi.AMBER);
    }

    @Override
    protected String[][] keys() {
        return new String[][] {{"drag", "roller"}, {"rmb", "warm"}, {"lmb", "bubble"}, {"space", "stop"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case SURGE -> ClientEvents.playUi(ModSounds.DRIP.get(), 1.3F, 0.5F);
            case CAPTURED -> {
                click(1.6F);
                spray(event.x(), event.y(), 0xFFE0F0F0, 5, 30);
            }
            case BURST -> {
                sound(ModSounds.GASP, 0.9F, 0.4F, 0);
                jolt(3);
            }
            case WRONG -> {
                sound(ModSounds.GAG, 1, 0.5F, 0);
                jolt(4);
            }
            case PLACED -> ClientEvents.playUi(ModSounds.MONITOR_BEEP.get(), 1.2F, 0.3F);
            case CLICK -> click(1);
            default -> {}
        }
    }
}
