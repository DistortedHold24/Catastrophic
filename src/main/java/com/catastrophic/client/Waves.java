package com.catastrophic.client;

import com.catastrophic.health.HealthState;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The live traces of a patient monitor: heart, pulse in the fingertip, and breath. A beat runs through phase 0 to 1
 * with the P wave at 0.18, the spike at 0.4 and the T wave at 0.65. The traces are written left to right and
 * overwrite themselves, with a gap running ahead of the pen.
 */
public final class Waves {
    public enum Channel { HEART, PULSE, BREATH }

    public static final int SAMPLES = 360;
    private static final int GAP = 14;
    private static final int SAMPLE_MILLIS = 12;

    private final float[][] traces = new float[Channel.values().length][SAMPLES];
    private int head;
    private long last = Util.getMillis();
    private double seconds;
    private float phase;
    private float breath;
    private boolean beat;
    private boolean filled;

    public void advance(HealthState state) {
        long now = Util.getMillis();
        beat = false;
        if (!filled) {
            filled = true;
            for (int i = 0; i < SAMPLES; i++) sample(state);
            beat = false;
        }
        if (now - last > 500) last = now - 500;
        for (; now - last >= SAMPLE_MILLIS; last += SAMPLE_MILLIS) sample(state);
    }

    /** Beats in time with something else: a procedure keeps its own heart. */
    public void follow(float phase) {
        this.phase = phase;
    }

    private void sample(HealthState s) {
        float step = SAMPLE_MILLIS / 1000F;
        seconds += step;
        float before = phase;
        phase += s.heartRate / 60 * step;
        if (before < 0.4F && phase >= 0.4F) beat = true;
        phase %= 1;
        breath = (breath + s.respiration / 60 * step) % 1;
        head = (head + 1) % SAMPLES;
        traces[0][head] = heart(s);
        traces[1][head] = pulse(s);
        float inhale = breath < 0.4F ? 0.5F - 0.5F * Mth.cos(breath / 0.4F * Mth.PI) : 0.5F + 0.5F * Mth.cos((breath - 0.4F) / 0.6F * Mth.PI);
        traces[2][head] = inhale * Mth.clamp(s.respiration / 12, 0, 1) * (0.35F + 0.65F * s.lungCapacity());
    }

    private float heart(HealthState s) {
        if (s.arrested) return (float) Math.sin(seconds * 3) * 0.02F;
        float steady = bump(0.18F, 0.028F) * 0.14F - bump(0.365F, 0.011F) * 0.14F + bump(0.4F, 0.013F)
                - bump(0.44F, 0.013F) * 0.28F + bump(0.65F, 0.05F) * 0.24F;
        float chaos = (float) (Math.sin(seconds * 31) + Math.sin(seconds * 47 + 1.3) + Math.sin(seconds * 19)) / 3;
        return Mth.lerp(Math.min(1, s.fibrillation / 90), steady, chaos * 0.7F);
    }

    private float pulse(HealthState s) {
        if (s.arrested) return 0;
        float late = (phase + 0.45F) % 1; // The pulse reaches the finger after the spike.
        float wave = (float) (Math.exp(-Math.pow((late - 0.22) / 0.09, 2)) + 0.42 * Math.exp(-Math.pow((late - 0.45) / 0.1, 2)));
        return wave * Mth.clamp(s.systolic / 120, 0, 1.1F) * (1 - s.fibrillation / 130);
    }

    private float bump(float center, float width) {
        float d = (phase - center) / width;
        return (float) Math.exp(-d * d / 2);
    }

    /** True if the heart spiked during the last advance. */
    public boolean beat() {
        return beat;
    }

    public float phase() {
        return phase;
    }

    /** 0 empty lungs, 1 full. */
    public float inhaled() {
        return traces[2][head];
    }

    /**
     * Drawn in whole units, one column at a time. Each column covers everything its samples passed through and reaches
     * the column before it, so the line has neither gaps nor overlaps, however steep it is.
     */
    public void draw(GuiGraphics g, Channel channel, float x, float y, float w, float h, int color) {
        draw(g, channel, x, y, w, h, color, SAMPLES);
    }

    /** @param window how many samples fill the width, a divisor of SAMPLES. Fewer show each beat wider */
    public void draw(GuiGraphics g, Channel channel, float x, float y, float w, float h, int color, int window) {
        draw(g, channel, x, y, w, h, color, window, 1);
    }

    /** @param gain how much higher than usual. What does not fit is cut off at the edge */
    public void draw(GuiGraphics g, Channel channel, float x, float y, float w, float h, int color, int window, float gain) {
        float floor = channel == Channel.HEART ? h * 0.72F : h * 0.94F;
        float height = (channel == Channel.HEART ? h * 0.68F : h * 0.84F) * gain;
        float[] trace = traces[channel.ordinal()];
        int columns = (int) w;
        int now = head % window;
        int pen = now * columns / window;
        int gap = Math.max(2, GAP * columns / window);
        int before = -1;
        Draw.Pixels p = Draw.pixels(g);
        for (int c = 0; c < columns; c++) {
            int ahead = Math.floorMod(c - pen, columns);
            if (ahead > 0 && ahead <= gap) {
                before = -1;
                continue;
            }
            int from = c * window / columns;
            int to = c == pen ? now + 1 : Math.max(from + 1, (c + 1) * window / columns);
            int top = Integer.MAX_VALUE, bottom = Integer.MIN_VALUE, end = 0;
            for (int i = from; i < to; i++) {
                end = Math.round(Mth.clamp(floor - trace[Math.floorMod(head - now + i - (i > now ? window : 0), SAMPLES)] * height, 0, h - 1));
                top = Math.min(top, end);
                bottom = Math.max(bottom, end);
            }
            if (before >= 0 && before < top) top = before + 1;
            if (before >= 0 && before > bottom) bottom = before - 1;
            before = end;
            // The phosphor dims with age.
            float glow = 1 - 0.72F * Math.floorMod(pen - c, columns) / columns;
            p.add(x + c, y + bottom + 1, 1, Math.min(h - bottom - 1, 7), Draw.scaleAlpha(color, 0.2F * glow), Draw.scaleAlpha(color, 0));
            p.add(x + c, y + top, 1, bottom - top + 1, Draw.scaleAlpha(color, 0.25F + 0.75F * glow));
        }
        if (before >= 0 || pen < columns) {
            int at = Math.round(Mth.clamp(floor - trace[head] * height, 0, h - 1));
            p.add(x + pen - 1, y + at - 1, 3, 3, Draw.scaleAlpha(color, 0.35F));
            p.add(x + pen, y + at, 1, 1, 0xFFFFFFFF);
        }
        p.end();
    }
}
