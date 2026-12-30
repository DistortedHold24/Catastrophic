package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.SutureProcedure;
import com.catastrophic.procedure.SutureProcedure.Step;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A wound in a window of cloth, closed stitch by stitch. */
final class SutureGame extends Workspace<SutureProcedure> {
    private static final float FROM = SutureProcedure.stitchX(0) - 13;
    private static final float TO = SutureProcedure.stitchX(SutureProcedure.STITCHES - 1) + 13;
    private static final int THREAD = 0xFF1D2A3C;
    /** How far each stitch has been drawn together, animated. */
    private final float[] closed = new float[SutureProcedure.STITCHES];

    SutureGame(SutureProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    /** The middle of the wound at this height of the picture. */
    private float middle(float x) {
        float at = Mth.clamp((x - SutureProcedure.stitchX(0)) / (SutureProcedure.stitchX(1) - SutureProcedure.stitchX(0)), 0, SutureProcedure.STITCHES - 1.001F);
        int i = (int) at;
        float t = at - i;
        return SutureProcedure.CY + Mth.lerp(t * t * (3 - 2 * t), p.wobble[i], p.wobble[i + 1]);
    }

    private float gap(float x) {
        float ends = Mth.sqrt(Mth.clamp((x - FROM) * (TO - x) / 900, 0, 1));
        float gap = 9.5F + Mth.sin(x * 0.31F) * 0.8F + Mth.sin(x * 0.83F) * 0.5F;
        for (int i = 0; i < closed.length; i++) {
            float near = Math.max(0, 1 - Math.abs(x - SutureProcedure.stitchX(i)) / 21);
            gap *= 1 - 0.92F * closed[i] * near * near * (3 - 2 * near);
        }
        return gap * ends;
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        for (int i = 0; i < closed.length; i++) {
            float goal = i < p.stitch ? 1 : i == p.stitch && p.at == Step.TIGHTEN ? Math.min(1, p.tension / p.mark) : 0;
            closed[i] += (goal - closed[i]) * Math.min(1, seconds * 14);
        }
        Props.scene(g, "suture");
        Draw.rect(g, 13, 25, 192, 126, pallor());
        wound(g);
        for (int i = 0; i < p.stitch; i++) stitch(g, i);
        if (random.nextFloat() < seconds * 2.5F * (SutureProcedure.STITCHES - p.stitch)) {
            float x = FROM + 8 + random.nextFloat() * (TO - FROM - 16);
            if (gap(x) > 4) spray(x, middle(x), 0xFF8E1620, 1, 14);
        }

        float x = SutureProcedure.stitchX(Math.min(p.stitch, SutureProcedure.STITCHES - 1));
        if (!p.done()) {
            for (int i = p.stitch + 1; i < SutureProcedure.STITCHES; i++) {
                for (int side = -1; side <= 1; side += 2) Draw.disc(g, SutureProcedure.stitchX(i), SutureProcedure.CY + p.wobble[i] + side * 24, 0.9F, 0x705A3A6A);
            }
            float top = SutureProcedure.CY + p.wobble[p.stitch] - 24;
            if (p.at != Step.IN) thread(g, x, top, x, p.at == Step.TIGHTEN ? top + 48 : top + 24);
            if (p.at == Step.TIGHTEN) {
                hole(g, x, top);
                hole(g, x, top + 48);
                thread(g, x, top + 48, p.handX + 1, p.handY);
            } else {
                if (p.at == Step.OUT) {
                    hole(g, x, top);
                    slack(g, x, top, p.handX, p.handY);
                }
                Props.target(g, x, p.targetY(), 5, time, target());
            }
        }
        drawSpecks(g, seconds);
        gauge(g);
    }

    private void wound(GuiGraphics g) {
        Draw.Pixels p = Draw.pixels(g);
        for (float x = FROM; x < TO; x += 0.5F) {
            float gap = Math.round(gap(x) * 2) / 2F, y = Math.round(middle(x) * 2) / 2F;
            p.add(x, y - gap - 7, 0.5F, 7, 0x00902A28, 0x70902A28);
            p.add(x, y + gap, 0.5F, 7, 0x70902A28, 0x00902A28);
            p.add(x, y - gap - 1.5F, 0.5F, 1.5F, 0xFFF0C3AC, 0xFFD98A78);
            p.add(x, y + gap, 0.5F, 1.5F, 0xFFC27463, 0xFFE9B49C);
            if (gap < 0.5F) {
                p.add(x, y - 0.5F, 0.5F, 1, 0xFF7A2424);
                continue;
            }
            float fat = Math.min(gap * 0.32F, 2);
            float grain = Mth.sin(x * 2.3F) * 0.5F + Mth.sin(x * 5.1F) * 0.3F;
            int red = Draw.mix(0xFF7E1A20, 0xFF9E2A2B, 0.5F + grain * 0.6F);
            p.add(x, y - gap, 0.5F, 2 * gap, 0xFF56101A, red);
            p.add(x, y - gap, 0.5F, fat, Draw.mix(0xFFD9A658, 0xFFB97F3C, 0.5F + grain));
            p.add(x, y + gap - fat, 0.5F, fat, Draw.mix(0xFFF0C878, 0xFFD6A052, 0.5F + grain));
            p.add(x, y - gap + fat, 0.5F, Math.min(3, gap), 0x90200408, 0x00200408);
            if (grain > 0.55F) p.add(x, y + gap * 0.2F, 0.5F, 0.5F, 0xC0FFD8D0);
        }
        p.end();
    }

    private static void hole(GuiGraphics g, float x, float y) {
        Draw.disc(g, x, y, 1.6F, 1.6F, 0xFF3C0A0E, 0xFFB4544C);
    }

    private static void thread(GuiGraphics g, float x1, float y1, float x2, float y2) {
        Draw.line(g, x1 + 0.8F, y1 + 1.2F, x2 + 0.8F, y2 + 1.2F, 1.2F, 0x50000000);
        Draw.line(g, x1, y1, x2, y2, 1.2F, THREAD);
        Draw.line(g, x1 - 0.2F, y1, x2 - 0.2F, y2, 0.4F, 0xFF5D7490);
    }

    /** The loose thread between the skin and the needle. */
    private static void slack(GuiGraphics g, float x1, float y1, float x2, float y2) {
        float[] xs = new float[17], ys = new float[17];
        for (int i = 0; i < 17; i++) {
            float t = i / 16F;
            xs[i] = Mth.lerp(t, x1, x2);
            ys[i] = Mth.lerp(t, y1, y2) + Mth.sin(t * Mth.PI) * 11;
        }
        Draw.polyline(g, Props.shifted(xs, 0.8F), Props.shifted(ys, 1.4F), 17, 1.1F, 0x45000000, 0x45000000);
        Draw.polyline(g, xs, ys, 17, 1.1F, THREAD, 0xFF2D405A);
    }

    private void stitch(GuiGraphics g, int i) {
        float x = SutureProcedure.stitchX(i), y = SutureProcedure.CY + p.wobble[i];
        float neat = p.marks()[i];
        float lean = (1 - neat) * (i % 2 == 0 ? 7 : -7);
        hole(g, x, y - 24);
        hole(g, x, y + 24);
        thread(g, x, y - 24, x + lean, y);
        thread(g, x + lean, y, x, y + 24);
        // The knot lies to one side of the wound, its ends cut short.
        Draw.line(g, x + lean, y - 7, x + lean + 5, y - 11, 1, THREAD);
        Draw.line(g, x + lean, y - 7, x + lean + 5.5F, y - 5, 1, THREAD);
        Draw.disc(g, x + lean, y - 7, 1.9F, 1.6F, 0xFF52688A, THREAD);
        if (neat < 0.5F) Draw.disc(g, x, y + 24, 5, 4, 0x608E1620, 0);
    }

    /** Tension of the thread, in the slot beside the wound. */
    private void gauge(GuiGraphics g) {
        float x = 219, top = 26, h = 128;
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i <= 16; i++) pixels.add(x + (i % 4 == 0 ? 8 : 10), top + h * i / 16, i % 4 == 0 ? 6 : 4, 0.5F, 0xFF5C6F72);
        boolean pulling = p.at == Step.TIGHTEN;
        if (pulling) {
            float from = top + h * (1 - Math.min(1, p.mark + p.margin())), to = top + h * (1 - p.mark + p.margin());
            pixels.add(x, from, 14, to - from, 0x507FB898);
            pixels.add(x, from, 14, 0.5F, Cmi.GREEN);
            pixels.add(x, to, 14, 0.5F, Cmi.GREEN);
        }
        float fill = h * Math.min(1, p.tension);
        boolean good = pulling && Math.abs(p.tension - p.mark) < p.margin();
        int color = good ? Cmi.GREEN : p.tension > p.mark ? Cmi.RED : Cmi.AMBER;
        if (pulling && fill > 0) {
            pixels.add(x + 1, top + h - fill, 6, fill, color, Draw.mix(color, 0xFF000000, 0.5F));
            pixels.add(x, top + h - fill - 0.5F, 14, 1, 0xFFFFFFFF);
        }
        pixels.end();
    }

    @Override
    protected void tool(GuiGraphics g) {
        float pull = p.at == Step.TIGHTEN && p.holding ? 0.12F + p.tension * 0.1F : 0;
        Props.sprite(g, "needle_holder", p.handX + 3, p.handY + 5, pull, 1, 0x40000000);
        Props.sprite(g, "needle_holder", p.handX, p.handY, pull, 1, Props.WHITE);
    }

    @Override
    protected boolean target() {
        return p.at != Step.TIGHTEN && Math.abs(p.handX - SutureProcedure.stitchX(p.stitch)) + Math.abs(p.handY - p.targetY()) < 8;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        readout(g, p.stitch + "/" + SutureProcedure.STITCHES, text("progress"), x, y, w, Cmi.TEXT);
        float step = w / SutureProcedure.STITCHES;
        Draw.rect(g, x, y + 20, w, 1, 0xFF7A3434);
        for (int i = 0; i < SutureProcedure.STITCHES; i++) {
            float cx = x + (i + 0.5F) * step;
            boolean done = i < p.stitch;
            int color = done ? Cmi.grade(p.marks()[i]) : i == p.stitch ? Cmi.TEXT : 0xFF405257;
            Draw.line(g, cx - (done ? 1.5F : 0), y + 15, cx + (done ? 1.5F : 0), y + 26, 1.2F, color);
        }
        Cmi.row(g, text("neatness"), p.stitch == 0 ? "-" : Math.round(p.neatness() * 100) + "", x, y + 32, w, p.stitch == 0 ? Cmi.FAINT : Cmi.grade(p.neatness()));
        Cmi.meter(g, x, y + 41, w, 3, p.stitch == 0 ? 0 : p.neatness(), Cmi.grade(p.neatness()));
    }

    @Override
    protected String[][] keys() {
        return p.at == Step.TIGHTEN ? new String[][] {{"hold", "pull"}, {"release", "tie"}} : new String[][] {{"lmb", p.at == Step.IN ? "in" : "out"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case PIERCED, SLIPPED -> {
                sound(ModSounds.SCALPEL, 1.4F, 0.35F, 0);
                spray(event.x(), event.y(), 0xFFA3202A, event.cue() == Procedure.Cue.SLIPPED ? 9 : 4, 35);
                hurt(event.cue() == Procedure.Cue.SLIPPED ? 7 : 3);
            }
            case PULLED -> sound(ModSounds.WRAP, 1.5F, 0.4F, 0);
            case TORN -> {
                sound(ModSounds.SQUELCH, 1, 0.5F, 0);
                spray(event.x(), event.y() + 24, 0xFFA3202A, 16, 60);
                jolt(2);
                hurt(9);
            }
            default -> {}
        }
    }
}
