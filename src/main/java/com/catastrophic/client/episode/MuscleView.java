package com.catastrophic.client.episode;

import com.catastrophic.client.Draw;
import com.catastrophic.client.minigame.Props;
import com.catastrophic.crisis.Muscle.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Pictures of the crises in {@link com.catastrophic.crisis.Muscle}. */
final class MuscleView {
    private MuscleView() {}

    static final class StretchView extends CrisisView<Stretch> {
        StretchView(Stretch crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "muscle");
            Draw.Pixels p = Draw.pixels(g);
            // The knot: fibres bulge where they are caught.
            float bulge = 1 - c.grip;
            for (int x = -30; x <= 30; x++) {
                int half = Math.round((7 + bulge * 10) * Mth.sqrt(Math.max(0, 1 - x * x / 900F)));
                p.add(68 + x, 20 - half, 1, half * 2, x % 5 == 0 ? 0xFF7E1F22 : 0xFFB03A38, x % 5 == 0 ? 0xFF56141A : 0xFF86282A);
                if ((x + 40) % 7 < 2) p.add(68 + x, 20 - half + 1, 1, 2, 0xFFE07A6A);
            }
            // The spring scale it hangs on.
            p.add(10, 37, 116, 8, INK);
            p.add(11, 38, 114, 6, 0xFF20292C);
            int from = 11 + Math.round((c.knot - 0.1F) * 114);
            p.add(Mth.clamp(from, 11, 124), 38, Math.min(23, 125 - from) + Math.min(0, from - 11), 6, 0xFF3E6E58);
            for (int x = 14; x < 124; x += 8) p.add(x, 42, 1, 2, 0xFF6E8088);
            int at = 11 + Math.round(c.pull * 112);
            for (int x = 11; x < at; x += 3) p.add(x, x % 2 == 0 ? 39 : 41, 2, 1, 0xFFB9C6CA);
            p.add(at - 1, 35, 4, 12, INK);
            p.add(at, 36, 2, 10, mood(c.quality));
            p.end();
        }
    }

    static final class RubView extends CrisisView<Rub> {
        RubView(Rub crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "frozen");
            int shake = c.warmth < 0.5F ? (int) time % 2 : 0;
            if (c.warmth > 0.05F) Draw.disc(g, 68, 33, 12 + 34 * c.warmth, 6 + 18 * c.warmth, Draw.alpha(0xF08030, 0.35F * c.warmth + 0.1F), Draw.alpha(0x702010, 0.1F));
            Draw.Pixels p = Draw.pixels(g);
            p.add(30, 35, 76, 6, INK); // The board and the stick that is drawn over it.
            p.add(31, 36, 74, 4, 0xFF9A6E42, 0xFF6E4C2C);
            p.add(52, 36, 32, 1, Draw.mix(0xFF4A3220, 0xFFFFB050, Mth.clamp(c.warmth, 0, 1)));
            int x = 68 + Math.round(c.place) + shake;
            for (int i = 0; i < 24; i++) p.add(x - 2 + i / 3, 34 - i, 5, 1, i % 6 == 0 ? 0xFF8C6238 : 0xFFB88752);
            p.add(x - 2, 33, 4, 2, c.warmth > 0.5F ? 0xFFFFD27A : 0xFF3A2A1E);
            // Ice grows in from the edge as the grip goes.
            for (int i = 0; i < W; i += 2) {
                int length = Math.round((1 - c.grip) * 17 + 4 * Mth.sin(i * 1.7F) + 2 * Mth.sin(i * 0.6F));
                if (length <= 0) continue;
                p.add(i, 0, 2, length, 0xF0D8ECF4, 0x909CC4DC);
                p.add(i, H - length * 2 / 3F, 2, length * 2 / 3F, 0x909CC4DC, 0xF0D8ECF4);
            }
            p.end();
        }
    }

    static final class BalanceView extends CrisisView<Balance> {
        BalanceView(Balance crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "ear");
            int[] cx = {38, 68, 98}, r = {17, 20, 17};
            int color = mood(1 - Math.abs(c.tilt) * 2.6F);
            Draw.Pixels p = Draw.pixels(g);
            for (int ring = 0; ring < 3; ring++) { // Water in three loops, that does not know where down is.
                float level = c.tilt * 1.5F + 0.12F * Mth.sin(time * 0.2F + ring);
                for (int i = -46; i <= 46; i++) {
                    float a = level + i * 0.026F;
                    float x = cx[ring] + Mth.sin(a) * r[ring], y = 24 + Mth.cos(a) * r[ring];
                    p.add(x - 1, y - 1, 3, 3, Math.abs(i) > 43 ? 0xFFD4F0F6 : i % 4 == 0 ? 0xFF6DB2C6 : 0xFF4A91A8);
                }
            }
            p.add(67, 0, 2, 5, PALE);
            p.add(67, 43, 2, 5, PALE);
            float a = c.tilt * 1.5F;
            float bx = 68 - Mth.sin(a) * 20, by = 24 - Mth.cos(a) * 20;
            p.add(bx - 3, by - 3, 6, 6, INK);
            p.add(bx - 2, by - 2, 4, 4, color);
            p.add(bx - 2, by - 2, 2, 2, 0xFFFFFFFF);
            p.end();
        }

        @Override
        public void view(GuiGraphics g, float time, View view) {
            // Where the horizon should be.
            Draw.Pixels p = Draw.pixels(g);
            int cx = view.width() / 2, cy = view.height() / 2;
            float a = -c.tilt * 48 * Mth.DEG_TO_RAD;
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 14; i < 74; i += 5) {
                    float fade = 1 - (i - 14) / 66F;
                    p.add(Math.round(cx + side * i * Mth.cos(a)), Math.round(cy + side * i * Mth.sin(a)), 3, 1, Draw.alpha(mood(1 - Math.abs(c.tilt) * 2.6F), fade));
                    p.add(cx + side * i, cy, 2, 1, Draw.alpha(0xFFFFFF, fade * 0.25F));
                }
            }
            p.end();
        }
    }

    static final class StillView extends CrisisView<Still> {
        StillView(Still crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            if (c.lopsided) {
                scene(g, "mind");
                Draw.Pixels p = Draw.pixels(g);
                int dead = Math.round((1 - c.grip) * W);
                for (int y = 0; y < H; y += 2) { // One half goes dark, along a ragged edge.
                    int edge = dead + Math.round(5 * Mth.sin(y * 0.7F) + 3 * Mth.sin(y * 1.9F + time * 0.1F));
                    p.add(W - edge, y, edge, 2, 0xD8080608);
                    if (edge > 2) p.add(W - edge - 1, y, 2, 2, (int) (time / 2 + y) % 5 == 0 ? 0xFFE8D0FF : 0xFF8A5AB0);
                }
                for (int i = 0; i < 9; i++) { // Thoughts that still get through.
                    float x = (time * (1.2F + i % 3 * 0.5F) + i * 31) % (W + 10) - 5;
                    if (x < W - dead - 3) p.add(x, 6 + i * 5 % 40, 3, 1, 0xFFFFE6A0);
                }
                p.end();
                return;
            }
            scene(g, "chest");
            float close = (1 - c.grip) * 21 + c.squeeze * 3;
            Props.sprite(g, "inner_heart", 68, 24, 0, 1 - c.squeeze * 0.1F, Draw.mix(Props.WHITE, 0xFF8878A0, 1 - c.grip));
            sprite(g, "jaw", 47 + close * 0.45F - 9, 24);
            Props.piece(g, "inner_jaw", 89 - close * 0.45F + 9, 24, Mth.PI, 1, 0, 0, 30, 48, Props.WHITE);
        }

        @Override
        public void view(GuiGraphics g, float time, View view) {
            int x = Math.round(Mth.clamp(view.x(c.yaw), 12, view.width() - 12)), y = Math.round(Mth.clamp(view.y(c.pitch), 12, view.height() - 12));
            int r = Math.round(4.5F * view.unit());
            int color = mood(c.quality);
            Draw.Pixels p = Draw.pixels(g);
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    p.add(x + sx * r - (sx > 0 ? 6 : 0), y + sy * r, 6, 1, color);
                    p.add(x + sx * r, y + sy * r - (sy > 0 ? 6 : 0), 1, 6, color);
                }
            }
            p.add(x - 1, y - 1, 3, 3, color);
            p.end();
        }
    }

    static final class HungerView extends CrisisView<Hunger> {
        HungerView(Hunger crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "muscle");
            float wave = 0.5F + 0.5F * Mth.sin(time * 0.16F);
            Draw.disc(g, 68, 25, 34, 19, INK, INK);
            Draw.disc(g, 68, 25, 33, 18, 0xFFC0685A, 0xFF8E4038);
            Draw.disc(g, 68, 25, 26 - wave * 4, 13 - wave * 2, 0xFF2A120E, 0xFF4A201A);
            Draw.Pixels p = Draw.pixels(g);
            for (int i = -3; i <= 3; i++) p.add(66 + i * 8, 34 - Math.abs(i) * 2 - Math.round(wave * 2), 4, 2, 0xFF8E4038);
            int rest = Math.round(c.grip * 36);
            p.add(68 - rest / 2F, 32, rest, 3, 0xFFD8A24A, 0xFF9A6E2C);
            p.end();
        }
    }
}
