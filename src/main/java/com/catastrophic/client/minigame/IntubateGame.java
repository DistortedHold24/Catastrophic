package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.IntubateProcedure;
import com.catastrophic.procedure.IntubateProcedure.Stage;
import com.catastrophic.procedure.Procedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A head cut in half: tongue, blade, tube, the cords that open with the breath, and the balloon below them. */
final class IntubateGame extends Workspace<IntubateProcedure> {
    private float burst;

    IntubateGame(IntubateProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    /** The way the tube takes, bent towards where its tip is. */
    private float[][] way() {
        int count = 30;
        float[] xs = new float[count], ys = new float[count];
        for (int i = 0; i < count; i++) {
            float t = p.depth * i / (count - 1F), share = p.depth <= 0 ? 0 : t / p.depth;
            float off = p.stage == Stage.CUFF ? 0 : p.tip * share * share;
            if (p.gullet && t > IntubateProcedure.FORK) off = 8 + (t - IntubateProcedure.FORK) * 28;
            xs[i] = IntubateProcedure.wayX(t) + (t > 0.35F ? off : off * 0.3F);
            ys[i] = IntubateProcedure.wayY(t) + (t < 0.45F ? off * 0.7F : 0);
        }
        return new float[][] {xs, ys};
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        burst = Math.max(0, burst - seconds * 3);
        Props.scene(g, "intubate");
        float up = p.stage == Stage.LIFT ? p.lift : 0.5F + p.lifted * 0.28F;
        cords(g);
        if (p.depth > 0.01F) {
            float[][] way = way();
            Props.hose(g, way, 5, 0xFF9CC4CC, time * 8);
            if (p.stage == Stage.CUFF) balloon(g);
        }
        // The tongue lies in the way until the blade takes it along.
        float angle = 0.35F - up * 0.85F;
        Props.sprite(g, "tongue", 104, 84 - up * 3, -angle * 0.4F + 0.1F, 1, Props.WHITE);
        blade(g, up);
        gauge(g);
        if (burst > 0) Draw.rect(g, 0, 0, W, H, Draw.alpha(0xFFE2503F, burst * 0.3F));
        drawSpecks(g, seconds);
    }

    private void blade(GuiGraphics g, float up) {
        float tipX = 98, tipY = 74 - up * 14, handX = 8 - up * 4, handY = 96 - up * 44;
        float[][] steel = Props.curve(handX, handY, 34, 78 - up * 22, 70, 66 - up * 16, tipX, tipY);
        Draw.polyline(g, steel[0], steel[1], steel[0].length, 6, 0xFF20282B, 0xFF20282B);
        Draw.polyline(g, steel[0], steel[1], steel[0].length, 4, 0xFF97A8AE, 0xFF97A8AE);
        Draw.polyline(g, Props.shifted(steel[0], 0), Props.shifted(steel[1], -1), steel[0].length, 1, 0xFFEAF2F4, 0xFFEAF2F4);
        Draw.line(g, handX, handY - 4, handX - 2, handY + 40, 12, 0xFF1B2124);
        Draw.line(g, handX, handY - 3, handX - 2, handY + 39, 10, 0xFF4A575C);
        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < 8; i++) pixels.add(handX - 6, handY + 2 + i * 4, 10, 1, 0xFF2C363A);
        pixels.add(tipX - 3, tipY + 2, 3, 2, 0xFFFFF6C8); // Its little lamp.
        pixels.end();
        if (p.stage == Stage.LIFT && p.lift > 0.88F) Draw.rect(g, 24, 38, 16, 6, 0x80E2503F);
    }

    /** Two pale folds across the windpipe. */
    private void cords(GuiGraphics g) {
        float x = IntubateProcedure.wayX(IntubateProcedure.FORK), y = IntubateProcedure.wayY(IntubateProcedure.FORK);
        float gap = 1 + p.open() * 7;
        Draw.Pixels pixels = Draw.pixels(g);
        for (int side = -1; side <= 1; side += 2) {
            float inner = x + side * gap, outer = x + side * 10;
            pixels.add(Math.min(inner, outer), y - 2, Math.abs(outer - inner), 5, 0xFF5E2A2C);
            pixels.add(Math.min(inner, outer), y - 1, Math.abs(outer - inner), 3, 0xFFF0DCC4);
            pixels.add(Math.min(inner, outer), y - 1, Math.abs(outer - inner), 1, 0xFFFFF6E4);
        }
        pixels.end();
    }

    private void balloon(GuiGraphics g) {
        float x = IntubateProcedure.wayX(0.88F), y = IntubateProcedure.wayY(0.88F);
        float r = 3 + p.pressure * 9;
        boolean snug = p.pressure > IntubateProcedure.SNUG_FROM;
        Draw.disc(g, x, y, r + 1, 11, 0xFF27454C, 0xFF27454C);
        Draw.disc(g, x, y, r, 10, 0xFFB8E4EA, snug ? 0xFF6FAFBC : 0xFF8CC6D0);
        Draw.rect(g, x - r * 0.5F, y - 6, 2, 4, 0xFFF4FFFF);
    }

    private void gauge(GuiGraphics g) {
        float x = IntubateProcedure.GAUGE_X, y = IntubateProcedure.GAUGE_Y;
        for (int i = 0; i <= 10; i++) {
            float a = -2.2F + 0.44F * i;
            Draw.line(g, x + Mth.sin(a) * 14, y - Mth.cos(a) * 14, x + Mth.sin(a) * 17, y - Mth.cos(a) * 17, 1, i >= 8 ? 0xFFB23A2C : 0xFF3A3A34);
        }
        Props.needle(g, x, y, 18, p.stage == Stage.CUFF ? p.pressure : 0, 0xFF2A2A28);
        // The bulb that fills the balloon.
        float squeeze = p.stage == Stage.CUFF && p.holding ? 3 : 0;
        Props.wire(g, Props.curve(212, 82, 216, 96, 212, 108), 0xFF5F7376);
        Draw.disc(g, 212, 132, 15 - squeeze, 25, 0xFF14201C, 0xFF14201C);
        Draw.disc(g, 212, 132, 14 - squeeze, 24, 0xFF5A9A7C, 0xFF2F6A50);
        Draw.rect(g, 205 + squeeze, 118, 3, 12, 0xFF9CD4B8);
        if (p.stage == Stage.CUFF && !p.holding) Props.target(g, 212, 132, 26, time, true);
    }

    @Override
    protected boolean target() {
        return p.stage != Stage.LIFT || p.handX < 130;
    }

    @Override
    protected void tool(GuiGraphics g) {
        if (p.stage != Stage.PASS) return;
        // Where the tip is pulled to.
        float[][] way = way();
        float x = way[0][way[0].length - 1], y = way[1][way[1].length - 1];
        boolean stuck = Math.abs(p.tip) > p.room();
        Draw.arc(g, x, y, 6, 1, 0, Mth.TWO_PI, stuck ? Cmi.RED : 0xC0E6E3D8);
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        float value = p.stage == Stage.LIFT ? p.lift : p.stage == Stage.PASS ? p.depth : p.pressure;
        readout(g, p.stage == Stage.PASS ? Math.round(p.depth * 23) + " cm" : Math.round(value * 100) + "%", text("progress." + p.objective()), x, y, w, Cmi.TEXT);
        Cmi.meter(g, x, y + 12, w, 5, value, p.gullet ? Cmi.RED : Cmi.BLUE);
        Cmi.row(g, text("cords"), text(p.open() > 0.5F ? "cords.open" : "cords.closed").getString(), x, y + 24, w, p.open() > 0.5F ? Cmi.GREEN : Cmi.AMBER);
        Draw.caption(g, text("tissue"), x, y + 36, Cmi.DIM);
        Cmi.meter(g, x + 32, y + 37.5F, w - 32, 3, 1 - p.harm, Cmi.grade(1 - p.harm));
    }

    @Override
    protected String[][] keys() {
        return switch (p.stage) {
            case LIFT -> new String[][] {{"hold", "lift"}, {"release", "keep"}};
            case PASS -> new String[][] {{"hold", "push"}, {"scroll", "back"}};
            case CUFF -> new String[][] {{"hold", "squeeze"}, {"release", "close"}};
        };
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case WRONG -> {
                sound(ModSounds.GAG, 1, 0.5F, 0.6F);
                spray(event.x(), event.y(), 0xFFA3202A, 5, 30);
                jolt(2);
            }
            case JAMMED -> {
                sound(ModSounds.COUGH, 1, 0.6F, 0.4F);
                jolt(5);
            }
            case SLIPPED -> sound(ModSounds.SQUELCH, 0.8F, 0.6F, 0);
            case PIERCED -> sound(ModSounds.GASP, 0.9F, 0.5F, 0);
            case PLACED, SEATED -> ClientEvents.playUi(ModSounds.CLAMP.get(), 1.1F, 0.6F);
            case BURST -> {
                burst = 1;
                ClientEvents.playUi(ModSounds.POP.get(), 0.8F, 0.9F);
            }
            case CLICK -> sound(ModSounds.SWAB, 0.8F, 0.4F, 0.05F);
            default -> {}
        }
    }
}
