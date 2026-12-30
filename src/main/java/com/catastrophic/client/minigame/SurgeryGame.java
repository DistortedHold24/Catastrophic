package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.BodyRenderer;
import com.catastrophic.client.Draw;
import com.catastrophic.health.BodyPart;
import com.catastrophic.procedure.Procedure;
import com.catastrophic.procedure.SurgeryProcedure;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** An open body: organs, torn vessels, and blood that keeps rising over them. */
final class SurgeryGame extends Workspace<SurgeryProcedure> {
    private static final float CELL = 4;
    private static final int COLUMNS = (int) (W / CELL) + 1;
    private static final int ROWS = (int) (H / CELL) + 2;

    private final BodyRenderer renderer = new BodyRenderer();
    /** How deep the blood stands. It hides things and does nothing else, so the procedure knows nothing of it. */
    private float[][] blood = new float[COLUMNS][ROWS];

    SurgeryGame(SurgeryProcedure procedure, Setting setting) {
        super(procedure, setting);
        for (float[] column : blood) Arrays.fill(column, 0.55F);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        for (int i = 0; i < p.vessels.length; i++) {
            if (p.clamped[i]) continue;
            float flow = 0.08F + p.spurt(i);
            pour(p.vessels[i][0], p.vessels[i][1], flow * seconds * 1.6F);
            if (random.nextFloat() < flow * seconds * 45) spray(p.vessels[i][0], p.vessels[i][1], 0xFFB4222A, 1, 55);
        }
        if (seconds > 0) level(seconds);
        Props.sprite(g, "scene_cavity", 0, 0);
        renderer.place(SurgeryProcedure.CX, SurgeryProcedure.CY, p.part == BodyPart.THORAX ? 19 : 27, 6, 10).drawCavity(g, patient, p.patient, p.part, waves.inhaled(), p.beat);
        for (int i = 0; i < p.vessels.length; i++) vessel(g, i);
        Draw.liquid(g, CELL, blood, 0x0064080E, 0xF05A0A10);
        shine(g);
        drawSpecks(g, seconds);
        for (int i = 0; i < p.vessels.length; i++) {
            if (!p.clamped[i]) continue;
            float shake = i == p.doomed ? Mth.sin(time * 60) : 0;
            Props.shadow(g, p.vessels[i][0] + 3, p.vessels[i][1] + 4, 13, 9, 0.5F);
            Props.sprite(g, "clamp", p.vessels[i][0] + shake, p.vessels[i][1], 0, 1, i == p.doomed ? 0xFFFFB0A0 : Props.WHITE);
        }
        Props.scene(g, "surgery");
        if (p.second) for (int i = 0; i < 2; i++) {
            float r = 16 - (time * 26 + i * 7) % 14;
            Draw.arc(g, p.handX, p.handY, r, 0.8F, 0, Mth.TWO_PI, Draw.alpha(0xFFFFFF, 0.35F));
        }
    }

    private void vessel(GuiGraphics g, int i) {
        float x = p.vessels[i][0], y = p.vessels[i][1];
        float swell = 1 + p.spurt(i) * 0.5F;
        float side = i % 2 == 0 ? 1 : -1;
        int count = 17;
        float[] xs = new float[count], ys = new float[count];
        for (int k = 0; k < count; k++) {
            float t = k / (count - 1F) * 2 - 1;
            xs[k] = x + t * 29;
            ys[k] = y + side * (t * 9 + 5 * Mth.sin(t * Mth.PI));
        }
        boolean closed = p.clamped[i] && i != p.doomed;
        int wall = closed ? 0xFF6A4A54 : 0xFFA02C36;
        Draw.polyline(g, Props.shifted(xs, 1.5F), Props.shifted(ys, 2.5F), count, 6.5F * swell, 0x60000000, 0x60000000);
        Draw.polyline(g, xs, ys, count, 6.5F * swell, 0xFF4E0E16, 0xFF4E0E16);
        Draw.polyline(g, xs, ys, count, 5 * swell, wall, wall);
        Draw.polyline(g, xs, Props.shifted(ys, -1.2F), count, 1.4F, Draw.mix(wall, 0xFFFFD0C8, 0.5F), Draw.mix(wall, 0xFFFFD0C8, 0.5F));
        if (p.clamped[i]) return;
        Draw.disc(g, x, y, 4.6F * swell, 3.4F * swell, 0xFFC8453F, 0xFF7E1C20);
        Draw.disc(g, x, y, 3 * swell, 2 * swell, 0xFF1B0304, 0xFF5A0C12);
    }

    /** Light on the surface where the blood is deep. */
    private void shine(GuiGraphics g) {
        Draw.Pixels pixels = Draw.pixels(g);
        for (int x = 1; x + 1 < COLUMNS; x++) {
            for (int y = 1; y + 1 < ROWS; y++) {
                if (blood[x][y] < 0.35F) continue;
                float wave = Mth.sin(x * 0.7F + time * 1.3F) + Mth.sin(y * 1.1F - time * 1.7F + x * 0.3F);
                if (wave > 1.45F) pixels.add(x * CELL, y * CELL, 3, 0.5F, Draw.alpha(0xFFB8B0, (wave - 1.45F) * blood[x][y]));
            }
        }
        pixels.end();
    }

    private void pour(float x, float y, float amount) {
        int cx = Math.round(x / CELL), cy = Math.round(y / CELL);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                int ix = Mth.clamp(cx + dx, 0, COLUMNS - 1), iy = Mth.clamp(cy + dy, 0, ROWS - 1);
                blood[ix][iy] = Math.min(1, blood[ix][iy] + amount / (1 + dx * dx + dy * dy));
            }
        }
    }

    /** Blood levels out, and the suction tip takes what is near it. */
    private void level(float seconds) {
        float[][] next = new float[COLUMNS][ROWS];
        float spread = Math.min(0.24F, seconds * 1.6F);
        for (int x = 0; x < COLUMNS; x++) {
            for (int y = 0; y < ROWS; y++) {
                float here = blood[x][y];
                float around = blood[Math.max(0, x - 1)][y] + blood[Math.min(COLUMNS - 1, x + 1)][y] + blood[x][Math.max(0, y - 1)] + blood[x][Math.min(ROWS - 1, y + 1)];
                float value = here + (around - 4 * here) * spread;
                float dx = p.handX - x * CELL, dy = p.handY - y * CELL;
                float distance = Mth.sqrt(dx * dx + dy * dy);
                if (p.second && distance < 38) value -= seconds * 4 * (1 - distance / 38);
                next[x][y] = Mth.clamp(value, 0, 1);
            }
        }
        blood = next;
    }

    @Override
    protected void tool(GuiGraphics g) {
        String tool = p.second ? "suction" : "hemostat";
        Props.sprite(g, tool, p.handX + 4, p.handY + 6, 0, 1, 0x50000000);
        Props.sprite(g, tool, p.handX, p.handY, 0, 1, Props.WHITE);
        if (p.second) sound(ModSounds.SQUELCH, 1.7F, 0.12F, 0.45F);
    }

    /** Only what can be seen can be aimed at. */
    @Override
    protected boolean target() {
        for (int i = 0; i < p.vessels.length; i++) {
            float x = p.vessels[i][0], y = p.vessels[i][1];
            if (!p.clamped[i] && Math.abs(p.handX - x) + Math.abs(p.handY - y) < 8) return blood[Math.round(x / CELL)][Math.round(y / CELL)] < 0.45F;
        }
        return false;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        int closed = p.vessels.length - p.open();
        readout(g, closed + "/" + p.vessels.length, text("progress"), x, y, w, Cmi.TEXT);
        float step = w / p.vessels.length;
        for (int i = 0; i < p.vessels.length; i++) {
            // In the order they were closed: which one is which is for the medic to see.
            float cx = x + (i + 0.5F) * step;
            boolean done = i < closed;
            Draw.arc(g, cx, y + 19, 4.5F, 2, 0, Mth.TWO_PI, done ? Cmi.GREEN : 0xFF8C3A3A);
            if (done) Draw.line(g, cx - 5.5F, y + 24.5F, cx + 5.5F, y + 13.5F, 1.4F, 0xFFC4D0D3);
            else Draw.disc(g, cx, y + 19, 1.5F + p.beat, 0xFF8C3A3A);
        }
        float deep = 0;
        for (float[] column : blood) for (float each : column) deep += each;
        deep /= COLUMNS * ROWS;
        Draw.caption(g, text("blood"), x, y + 29, Cmi.DIM);
        Cmi.meter(g, x + 28, y + 30.5F, w - 28, 3, deep, 0xFFA8383C);
        Draw.caption(g, text("tissue"), x, y + 38, Cmi.DIM);
        Cmi.meter(g, x + 28, y + 39.5F, w - 28, 3, 1 - p.harm, Cmi.grade(1 - p.harm));
    }

    @Override
    protected String[][] keys() {
        return new String[][] {{"rmb", "suction"}, {"lmb", "clamp"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case CLAMPED -> sound(ModSounds.CLAMP, 1, 0.6F, 0);
            case WRONG -> {
                sound(ModSounds.SQUELCH, 0.9F, 0.6F, 0);
                spray(event.x(), event.y(), 0xFFB4222A, 8, 50);
                hurt(6);
            }
            case BURST -> {
                sound(ModSounds.BLOOD_SPURT, 1, 0.8F, 0);
                spray(event.x(), event.y(), 0xFFB4222A, 26, 110);
                pour(event.x(), event.y(), 2);
                jolt(6);
            }
            default -> {}
        }
    }
}
