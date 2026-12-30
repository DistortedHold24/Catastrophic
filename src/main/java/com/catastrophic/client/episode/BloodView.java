package com.catastrophic.client.episode;

import com.catastrophic.client.Draw;
import com.catastrophic.client.minigame.Props;
import com.catastrophic.crisis.Blood.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Pictures of the crises in {@link com.catastrophic.crisis.Blood}. */
final class BloodView {
    private BloodView() {}

    static final class PressView extends CrisisView<Press> {
        PressView(Press crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "vessel");
            Draw.Pixels p = Draw.pixels(g);
            for (int i = 0; i < 16; i++) { // Cells drift by, faster with each beat.
                int x = Math.floorMod(Math.round(time * 1.1F + i * 17 + c.beat * 6), W);
                p.add(x, 30 + i * 5 % 8, 3, 2, i % 3 == 0 ? 0xFFE0524E : 0xFFA81E26);
            }
            int x = Math.round(c.hole);
            for (int i = -4; i <= 4; i++) p.add(x + i, 8 - (i % 2 == 0 ? 1 : 0), 1, 21, Math.abs(i) > 2 ? 0xFF5A0D13 : 0xFF8F141C);
            p.end();
            int at = Math.round(8 - 9 * (1 - c.down));
            sprite(g, "compress", c.cloth, at + 2);
            p = Draw.pixels(g);
            int soaked = Math.round(c.slick * 11);
            for (int i = -13; i <= 13; i++) p.add(c.cloth + i, at + 1 - soaked + (i * i % 3), 1, Math.max(0, soaked - i * i % 3), 0xD0A51C24);
            p.add(c.cloth - 16, at + 3, 33, 1, c.down < 0.5F ? 0x60FFFFFF : mood(c.quality));
            p.end();
        }
    }

    static final class PinchView extends CrisisView<Pinch> {
        PinchView(Pinch crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "face");
            Draw.Pixels p = Draw.pixels(g);
            for (int i = -90; i <= 90; i += 15) { // A scale of angles beside the head.
                int y = 24 + Math.round((i - c.pitch) * 0.55F);
                if (y > 3 && y < H - 3) p.add(104, y, i % 45 == 0 ? 8 : 5, 1, 0xFF6E8088);
            }
            int from = 24 + Math.round((c.wanted - c.pitch - 11) * 0.55F);
            p.add(98, Mth.clamp(from, 2, H - 3), 4, Mth.clamp(from + 12, 3, H - 2) - Mth.clamp(from, 2, H - 3), 0xFF4F8068);
            p.add(94, 23, 9, 2, Math.abs(c.pitch - c.wanted) < 11 ? Draw.GOOD : Draw.WARN);
            p.end();
            Props.sprite(g, "inner_profile", 52, 44, Mth.clamp(c.pitch, -60, 80) * 0.008F, 1, Props.WHITE);
            if (c.quality > -0.35F || c.soaked > 0.05F && c.quality != -0.35F) {
                p = Draw.pixels(g);
                int x = 64 + Math.round(c.pitch * 0.1F), y = 24 + Math.round(c.pitch * 0.13F);
                p.add(x - 1, y - 1, 13, 11, 0xFF4B4A44);
                p.add(x, y, 11, 9, 0xFFE4E0D0, 0xFFB9B4A2);
                p.add(x, y, Math.round(11 * c.soaked), 9, 0xFFB92A30, 0xFF7E161C);
                p.end();
            }
        }
    }

    static final class RiseView extends CrisisView<Rise> {
        RiseView(Rise crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "face");
            Draw.Pixels p = Draw.pixels(g);
            // Someone lying on their side: feet left, head right.
            int[][] body = {{8, 27, 8, 10}, {14, 19, 40, 7}, {14, 28, 40, 7}, {52, 17, 38, 20}, {60, 12, 30, 5}, {90, 23, 7, 8}, {96, 17, 18, 19}};
            for (int[] part : body) p.add(part[0] - 1, part[1] - 1, part[2] + 2, part[3] + 2, INK);
            int level = Math.round(8 + c.up * 106);
            for (int[] part : body) {
                p.add(part[0], part[1], part[2], part[3], 0xFF59707A, 0xFF43565F);
                int warm = Mth.clamp(level - part[0], 0, part[2]);
                p.add(part[0], part[1], warm, part[3], 0xFFC2454A, 0xFF8E242C);
            }
            p.add(level - 1, 11, 2, 27, 0x90FFD8C8);
            p.add(67, 8, 1, 32, 0x60FFFFFF); // Enough for the head.
            float phase = time % Rise.BEAT / Rise.BEAT;
            int squeeze = Math.round(c.shove * 3);
            int color = phase < 0.18F || phase > 0.82F ? Draw.GOOD : 0xFF8FA0A6;
            int gap = 3 + Math.round(9 * phase);
            p.add(28, 19 - gap + squeeze, 14, 2, color);
            p.add(28, 34 + gap - squeeze, 14, 2, color);
            p.end();
        }
    }

    static final class CatchView extends CrisisView<Catch> {
        CatchView(Catch crisis) {
            super(crisis);
        }

        private static float wave(float d, boolean real) {
            if (real) return d < -4 || d > 5 ? 0 : d < -2 ? 2 : d < 0 ? -16 * (1 + d / 2) - 2 : d < 2 ? -16 + d * 12 : 7 - (d - 2) * 2.3F;
            return Math.abs(d) > 8 ? 0 : 11 * Mth.cos(d / 8 * Mth.HALF_PI) * (d < 0 ? 1 : 0.7F); // Wide and upside down.
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "chest");
            Draw.rect(g, 38, 5, 94, 38, 0xE00A1412);
            Draw.Pixels p = Draw.pixels(g);
            for (int x = 40; x < 132; x += 8) p.add(x, 5, 1, 38, 0x3035584A);
            for (int y = 9; y < 43; y += 8) p.add(38, y, 94, 1, 0x3035584A);
            int before = 26;
            for (int x = 39; x < 131; x++) {
                float value = 0;
                int color = x < Catch.LINE ? 0xFF3E7C5A : Draw.ECG;
                for (float[] beat : c.beats) {
                    float w = wave(x - beat[0], beat[1] != 0);
                    if (w == 0) continue;
                    value = w;
                    if (beat[1] == -2) color = Draw.BAD;
                    if (beat[1] == -1) color = 0xFFD8FFE4;
                }
                int y = Mth.clamp(26 + Math.round(value), 7, 41);
                p.add(x, Math.min(y, before), 1, Math.abs(y - before) + 1, color);
                before = y;
            }
            int color = c.flash > 0 ? mood(c.echoOr(0)) : PALE;
            p.add(Catch.LINE - 7, 5, 15, 38, c.flash > 0 ? 0x50FFFFFF & color | 0x50000000 : 0x18FFFFFF);
            p.add(Catch.LINE, 5, 1, 38, color);
            p.end();
            Props.sprite(g, "inner_heart", 19, 25, Mth.sin(time * 0.9F) * 0.05F * (1 - c.grip), 0.92F - c.squeeze * 0.14F, Props.WHITE);
        }
    }

    static final class EmberView extends CrisisView<Ember> {
        EmberView(Ember crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            Draw.rect(g, 0, 0, W, H, 0xFF050607);
            float light = Mth.clamp(c.glow * 0.6F + c.grip * 0.5F, 0, 1);
            for (int i = 4; i > 0; i--) Draw.disc(g, 68, 30, (5 + 9 * light) * i / 2F, (3 + 5 * light) * i / 2F, Draw.alpha(0xC8461E, 0.12F * light + 0.02F), Draw.alpha(0x5A1408, 0.08F * light));
            Draw.Pixels p = Draw.pixels(g);
            Scatter ash = new Scatter();
            for (int i = 0; i < 60; i++) {
                int x = 68 + ash.next(27) - 13, y = 34 - Math.max(0, 6 - Math.abs(x - 68) / 2) + ash.next(5);
                float heat = Mth.clamp(light * 1.4F - Math.abs(x - 68) * 0.05F + 0.2F * Mth.sin(time * 0.15F + i), 0, 1);
                p.add(x, y, 2, 1, Draw.mix(0xFF2A2422, heat > 0.75F ? 0xFFFFD890 : 0xFFD8501E, heat));
            }
            p.end();
            float left = 1 - c.phase;
            int color = left < 0.17F || left > 0.83F ? 0xFFFFD890 : 0xFF6E4A3A;
            Draw.pixelRing(g, 68, 31, 9 + 26 * left, color);
            Draw.pixelRing(g, 68, 31, 9, 0xFF8A5A3E);
        }

        /** The same scatter in every frame. */
        private static final class Scatter {
            private int seed = 7;

            int next(int bound) {
                seed = seed * 1103515245 + 12345;
                return Math.floorMod(seed >> 16, bound);
            }
        }
    }
}
