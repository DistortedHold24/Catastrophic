package com.catastrophic.client;

import com.catastrophic.health.HealthState;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** The last five minutes of the player's own vitals, one sample per second. */
public final class History {
    public enum Series {
        HEART_RATE(30, 200, 60, 110), PRESSURE(0, 160, 90, 140), OXYGEN(40, 100, 92, 100), BLOOD(1.5F, 5, 4.2F, 5), TEMPERATURE(28, 43, 36, 38);

        final float min;
        final float max;
        /** The normal range, drawn as a band. */
        final float low;
        final float high;

        Series(float min, float max, float low, float high) {
            this.min = min;
            this.max = max;
            this.low = low;
            this.high = high;
        }

        public float read(HealthState s) {
            return switch (this) {
                case HEART_RATE -> s.heartRate;
                case PRESSURE -> s.systolic;
                case OXYGEN -> s.oxygen;
                case BLOOD -> s.blood;
                case TEMPERATURE -> s.temperature;
            };
        }
    }

    private static final int SAMPLES = 300;
    private static final float[][] VALUES = new float[Series.values().length][SAMPLES];
    private static int count;

    private History() {}

    static void record(HealthState state) {
        if (count == SAMPLES) for (float[] values : VALUES) System.arraycopy(values, 1, values, 0, SAMPLES - 1);
        else count++;
        for (Series series : Series.values()) VALUES[series.ordinal()][count - 1] = series.read(state);
    }

    static void clear() {
        count = 0;
    }

    /**
     * One column per unit, joined like a trace. @param cursor the column under the mouse, or below 0
     * @return what the cursor points at as {value, seconds ago}, or null
     */
    @Nullable
    static float[] draw(GuiGraphics g, Series series, float x, float y, float w, float h, int color, int cursor) {
        int columns = (int) w;
        float[] values = VALUES[series.ordinal()];
        Draw.Pixels p = Draw.pixels(g);
        for (float edge : new float[] {series.low, series.high}) {
            int row = row(series, edge, h);
            if (row > 0 && row < h - 1) for (int c = 0; c < columns; c += 3) p.add(x + c, y + row, 1, 1, Draw.scaleAlpha(color, 0.35F));
        }
        int before = -1;
        float[] found = null;
        for (int c = 0; c < columns; c++) {
            // Newest on the right.
            int to = count - (columns - 1 - c) * SAMPLES / columns;
            int from = to - Math.max(1, SAMPLES / columns);
            if (to <= 0) continue;
            float sum = 0;
            for (int i = Math.max(0, from); i < to; i++) sum += values[i];
            float value = sum / (to - Math.max(0, from));
            int at = row(series, value, h);
            int top = at, bottom = at;
            if (before >= 0 && before < at) top = before + 1;
            if (before >= 0 && before > at) bottom = before - 1;
            before = at;
            boolean normal = value >= series.low && value <= series.high;
            int ink = normal ? color : Draw.mix(color, Draw.BAD, 0.65F);
            // Every second pixel of the fill is lighter, a dither instead of a smooth fade.
            for (int row = bottom + 1; row < h; row++) {
                float fade = 0.3F * (1 - (row - bottom) / (h - bottom));
                p.add(x + c, y + row, 1, 1, Draw.scaleAlpha(ink, (row + c) % 2 == 0 ? fade : fade * 0.45F));
            }
            p.add(x + c, y + top, 1, bottom - top + 1, ink);
            if (c == cursor) {
                for (int row = 0; row < h; row += 2) p.add(x + c, y + row, 1, 1, 0x90FFFFFF);
                p.add(x + c - 1, y + at - 1, 3, 3, 0xFFFFFFFF);
                found = new float[] {value, count - to};
            } else if (c == columns - 1) {
                p.add(x + c - 1, y + at - 1, 3, 3, Draw.scaleAlpha(color, 0.4F));
                p.add(x + c, y + at, 1, 1, 0xFFFFFFFF);
            }
        }
        p.end();
        return found;
    }

    private static int row(Series series, float value, float h) {
        return Math.round((h - 1) * (1 - Mth.clamp((value - series.min) / (series.max - series.min), 0, 1)));
    }
}
