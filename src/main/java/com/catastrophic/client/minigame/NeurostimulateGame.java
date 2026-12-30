package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.NeurostimulateProcedure;
import com.catastrophic.procedure.Procedure;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** An oscilloscope with two traces and four knobs without names. */
final class NeurostimulateGame extends Workspace<NeurostimulateProcedure> {
    private static final int POINTS = 216;
    /** Coherence over the last seconds, for the progress panel. */
    private final float[] history = new float[35];
    private float untilSample;

    NeurostimulateGame(NeurostimulateProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        float coherence = p.coherence();
        if ((untilSample -= seconds) <= 0) {
            untilSample = 0.25F;
            System.arraycopy(history, 1, history, 0, history.length - 1);
            history[history.length - 1] = coherence;
        }
        Props.scene(g, "neurostimulate");
        scope(g, coherence);

        Draw.Pixels pixels = Draw.pixels(g);
        for (int i = 0; i < 54; i++) {
            float at = (i + 0.5F) / 54;
            boolean lit = at < coherence;
            pixels.add(14 + i * 4, 123.5F, 3, 4, lit ? at > p.needed() ? Cmi.GREEN : Draw.mix(0xFF3E5A6E, Cmi.BLUE, at) : 0xFF1B2327);
        }
        pixels.add(14 + p.needed() * 216, 122, 1, 7, 0xFFE6E3D8);
        pixels.end();

        for (int i = 0; i < 4; i++) {
            float x = NeurostimulateProcedure.knobX(i);
            boolean active = p.grabbed == i || p.grabbed < 0 && p.knobAtHand() == i;
            if (active) Draw.arc(g, x, NeurostimulateProcedure.KNOB_Y, 19.5F, 1.2F, 0, Mth.TWO_PI, p.grabbed == i ? Cmi.AMBER : Cmi.GREEN);
            Props.sprite(g, "knob", x, NeurostimulateProcedure.KNOB_Y, (-135 + 270 * p.knobs[i]) * Mth.DEG_TO_RAD, 1.05F, Props.WHITE);
        }
        drawSpecks(g, seconds);
    }

    private void scope(GuiGraphics g, float coherence) {
        float[] xs = new float[POINTS], target = new float[POINTS], own = new float[POINTS];
        float drift = calm() ? 0 : time * 0.06F;
        for (int i = 0; i < POINTS; i++) {
            xs[i] = 14 + i;
            target[i] = 62 - p.wave(p.wanted, i / (POINTS - 1F)) * 27;
            own[i] = 62 - p.wave(p.knobs, i / (POINTS - 1F)) * 27;
        }
        Draw.rect(g, 13, 62, 218, 0.5F, 0xFF26413F);
        // What lies between the two is what is still wrong.
        Draw.Pixels gap = Draw.pixels(g);
        for (int i = 0; i < POINTS; i++) gap.add(xs[i], Math.min(target[i], own[i]), 1, Math.abs(target[i] - own[i]), Draw.alpha(Cmi.RED, 0.10F + 0.10F * (1 - coherence)));
        gap.end();
        Draw.trace(g, xs, target, POINTS, 0xFF5B8C7C);
        int color = Draw.mix(Cmi.AMBER, Cmi.GREEN, Mth.clamp((coherence - 0.5F) / 0.4F, 0, 1));
        Draw.trace(g, xs, Props.shifted(own, 1), POINTS, Draw.alpha(color, 0.3F));
        Draw.trace(g, xs, own, POINTS, color);
        if (!calm()) {
            float pen = 14 + drift * 10 % 1 * POINTS;
            Draw.gradientAcross(g, pen - 26, 12, 26, 100, 0x00A8DCC8, 0x10A8DCC8);
        }
        Draw.caption(g, text("trace.healthy"), 16, 14, 0xFF5B8C7C);
        Draw.captionRight(g, text("trace.device").getString(), W - 16, 14, color);
        if (p.locked > 0) {
            float share = p.locked / NeurostimulateProcedure.HOLD_SECONDS;
            Draw.rect(g, 14, 109, 216, 2, 0xFF1B2B2A);
            Draw.rect(g, 122 - 108 * share, 109, 216 * share, 2, Cmi.GREEN);
        }
    }

    @Override
    protected boolean target() {
        return p.grabbed >= 0 || p.knobAtHand() >= 0;
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        float coherence = p.coherence();
        readout(g, Math.round(coherence * 100) + "%", text("progress"), x, y, w, coherence > p.needed() ? Cmi.GREEN : Cmi.TEXT);
        Draw.rect(g, x, y + 13, w, 18, 0xFF10181B);
        Draw.rect(g, x, y + 31 - 18 * p.needed(), w, 0.5F, 0xFF4C6B60);
        Draw.Pixels pixels = Draw.pixels(g);
        float step = w / history.length;
        for (int i = 0; i < history.length; i++) {
            float h = 18 * history[i];
            pixels.add(x + i * step, y + 31 - h, step - 0.5F, h, Draw.alpha(history[i] > p.needed() ? Cmi.GREEN : Cmi.BLUE, 0.35F + 0.65F * i / history.length));
        }
        pixels.end();
        float left = p.battery / p.batterySeconds;
        Draw.caption(g, text("battery"), x, y + 36, Cmi.DIM);
        Cmi.meter(g, x + 28, y + 37.5F, w - 28, 3, left, left < 0.25F ? Cmi.RED : Cmi.DIM);
    }

    @Override
    protected String[][] keys() {
        return new String[][] {{"drag", "turn"}, {"scroll", "fine"}, {"space", "commit"}};
    }

    @Override
    protected void event(Procedure.Event event) {
        if (event.cue() == Procedure.Cue.CLICK) click(1.3F);
        if (event.cue() == Procedure.Cue.BEAT && p.locked > 0) ClientEvents.playUi(ModSounds.MONITOR_BEEP.get(), 0.8F + p.locked * 0.25F, 0.25F);
    }
}
