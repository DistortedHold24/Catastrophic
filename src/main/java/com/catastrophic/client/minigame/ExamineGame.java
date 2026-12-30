package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.BodyRenderer;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.procedure.ExamineProcedure;
import com.catastrophic.procedure.ExamineProcedure.Echo;
import com.catastrophic.procedure.ExamineProcedure.Finding;
import com.catastrophic.procedure.Procedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A scanner: the body on one screen, the echo on another, and four reference traces. */
final class ExamineGame extends Workspace<ExamineProcedure> {
    private static final float SCOPE_X = 121;
    private static final float SCOPE_Y = 11;
    private static final int SCOPE_W = 112;
    private static final float SCOPE_H = 78;

    private final BodyRenderer renderer = new BodyRenderer();
    /** Nothing hidden may show in the picture, or the scan would be pointless. */
    private final HealthState outside = new HealthState();
    private float untilPing;

    ExamineGame(ExamineProcedure procedure, Setting setting) {
        super(procedure, setting);
        for (BodyPart part : BodyPart.ALL) outside.limb(part).severed = p.patient.limb(part).severed;
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        Props.scene(g, "examine");
        renderer.place(ExamineProcedure.BODY_X, ExamineProcedure.BODY_Y, ExamineProcedure.BODY_SCALE, 0, 0)
                .draw(g, patient, outside, BodyRenderer.Layer.SKIN, waves.inhaled(), waves.phase());
        // Turned into the picture of a scanner.
        Draw.rect(g, 9, 9, 100, H - 18, 0xB80A2424);
        Draw.Pixels lines = Draw.pixels(g);
        for (int y = 9; y < H - 9; y += 2) lines.add(9, y, 100, 0.5F, 0x28A8E8D8);
        lines.end();
        if (!calm()) {
            float sweep = 9 + time * 34 % (H - 18);
            Draw.gradient(g, 9, Math.max(9, sweep - 16), 100, Math.min(16, sweep - 9), 0x006FC8B0, 0x306FC8B0);
        }
        for (Echo echo : p.echoes) if (echo.recorded) mark(g, echo);
        if (p.open == null) probe(g, seconds);
        scope(g);
        for (int i = 0; i < 4; i++) card(g, i);
        drawSpecks(g, seconds);
    }

    private void mark(GuiGraphics g, Echo echo) {
        int color = echo == p.open ? Cmi.TEXT : !echo.judged ? Cmi.DIM : echo.named ? Cmi.GREEN : Cmi.AMBER;
        float r = echo == p.open ? 5 + (calm() ? 0 : Mth.sin(time * 6)) : 3.5F;
        Draw.arc(g, echo.x, echo.y, r, 1, 0, Mth.TWO_PI, color);
        Draw.rect(g, echo.x - 0.5F, echo.y - 0.5F, 1, 1, color);
    }

    /** What the probe hears where it is. The nearer something is, the faster it ticks. */
    private void probe(GuiGraphics g, float seconds) {
        boolean over = p.handX < 114;
        if (over && p.signal > 0) {
            float r = 14 - 9 * p.signal;
            Draw.arc(g, p.handX, p.handY, r, 1, 0, Mth.TWO_PI, Draw.alpha(Draw.mix(Cmi.BLUE, Cmi.GREEN, p.signal), 0.3F + 0.6F * p.signal));
        }
        if (p.recording > 0) Draw.arc(g, p.handX, p.handY, 9, 2, 0, Mth.TWO_PI * Math.min(1, p.recording / ExamineProcedure.RECORD_SECONDS), Cmi.GREEN);
        if (p.signal > 0.05F && over && (untilPing -= seconds) <= 0) {
            untilPing = 0.55F - 0.45F * p.signal;
            ClientEvents.playUi(ModSounds.MONITOR_BEEP.get(), 0.7F + p.signal * 0.9F, 0.08F + 0.16F * p.signal);
        }
    }

    private void scope(GuiGraphics g) {
        float middle = SCOPE_Y + SCOPE_H / 2 + 2;
        Draw.rect(g, SCOPE_X, middle, SCOPE_W, 0.5F, 0xFF26413F);
        float[] xs = new float[SCOPE_W], ys = new float[SCOPE_W];
        Finding finding = p.open != null ? p.open.finding : null;
        for (int i = 0; i < SCOPE_W; i++) {
            xs[i] = SCOPE_X + i;
            float t = (float) i / SCOPE_W;
            float noise = Mth.sin(i * 1.9F + time * 31) * 0.5F + Mth.sin(i * 0.77F - time * 23) * 0.5F;
            // Searching shows only that there is something, not what.
            float value = finding != null ? finding.trace(t) + noise * 0.05F
                    : noise * (0.10F + 0.12F * (1 - p.signal)) + p.signal * p.signal * Mth.sin(t * 40 - time * 9) * Mth.sin(t * Mth.PI) * 0.75F;
            ys[i] = middle - value * 28;
        }
        int color = finding != null ? Cmi.TEXT : Draw.mix(0xFF4C7A78, Cmi.GREEN, p.signal);
        Draw.trace(g, xs, Props.shifted(ys, 1), SCOPE_W, Draw.alpha(color, 0.28F));
        Draw.trace(g, xs, ys, SCOPE_W, color);
        Draw.caption(g, text(finding != null ? "scope.recorded" : "scope.live"), SCOPE_X + 2, SCOPE_Y + 2, Cmi.DIM);
        Draw.captionRight(g, Math.round(p.signal * 100) + " dB", SCOPE_X + SCOPE_W - 2, SCOPE_Y + 2, Cmi.DIM);
        if (finding != null) Draw.caption(g, p.open.part.label(), SCOPE_X + 2, SCOPE_Y + SCOPE_H - Draw.captionHeight() - 1, Cmi.AMBER);
    }

    private void card(GuiGraphics g, int i) {
        float x = ExamineProcedure.cardX(i), y = ExamineProcedure.cardY(i);
        if (p.open == null || p.cards[i] == null) {
            Draw.rect(g, x + 22, y + 16.5F, 10, 0.5F, 0xFF34484C);
            return;
        }
        boolean over = p.cardAtHand() == i;
        Draw.rect(g, x + 1, y + 1, ExamineProcedure.CARD_W - 2, ExamineProcedure.CARD_H - 2, over ? 0xFF21383A : 0xFF142224);
        if (over) Draw.chamferEdge(g, x, y, ExamineProcedure.CARD_W, ExamineProcedure.CARD_H, 2, 1, Cmi.GREEN);
        int w = (int) ExamineProcedure.CARD_W - 8;
        float[] xs = new float[w], ys = new float[w];
        for (int k = 0; k < w; k++) {
            xs[k] = x + 4 + k;
            ys[k] = y + 17 - p.cards[i].trace((float) k / w) * 11;
        }
        Draw.trace(g, xs, ys, w, over ? Cmi.TEXT : Cmi.BLUE);
    }

    @Override
    protected void tool(GuiGraphics g) {
        if (p.open == null && p.handX < 116) Props.sprite(g, "probe", p.handX, p.handY);
    }

    @Override
    protected boolean target() {
        return p.open != null ? p.cardAtHand() >= 0 : p.signal > 0.78F;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        int judged = p.echoes.size() - p.left();
        readout(g, judged + "/" + p.echoes.size(), text("progress"), x, y, w, Cmi.TEXT);
        float step = Math.min(9, w / p.echoes.size());
        float at = x;
        for (float mark : p.marks()) {
            Draw.rect(g, at, y + 14, step - 1.5F, 6, mark < 0 ? 0xFF2A383D : mark > 0.5F ? Cmi.GREEN : Cmi.AMBER);
            at += step;
        }
        Cmi.row(g, text("signal"), Math.round(p.signal * 100) + "", x, y + 26, w, Cmi.TEXT);
        float left = p.battery / p.batterySeconds;
        Draw.caption(g, text("battery"), x, y + 38, Cmi.DIM);
        Cmi.meter(g, x + 28, y + 39.5F, w - 28, 3, left, left < 0.25F ? Cmi.RED : Cmi.GREEN);
    }

    @Override
    protected String[][] keys() {
        return p.open != null ? new String[][] {{"lmb", "match"}} : new String[][] {{"mouse", "scan"}, {"hold", "record"}, {"space", "finish"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case CAPTURED -> ClientEvents.playUi(ModSounds.MONITOR_ON.get(), 1.3F, 0.4F);
            case SEATED -> ClientEvents.playUi(ModSounds.MONITOR_BEEP.get(), 1.6F, 0.35F);
            case WRONG -> ClientEvents.playUi(ModSounds.MONITOR_OFF.get(), 0.9F, 0.4F);
            default -> {}
        }
    }
}
