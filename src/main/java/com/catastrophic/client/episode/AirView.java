package com.catastrophic.client.episode;

import com.catastrophic.client.Draw;
import com.catastrophic.client.minigame.Props;
import com.catastrophic.crisis.Air.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Pictures of the crises in {@link com.catastrophic.crisis.Air}. */
final class AirView {
    private AirView() {}

    static final class BreatheView extends CrisisView<Breathe> {
        BreatheView(Breathe crisis) {
            super(crisis);
        }

        private static float y(float air) {
            return 38 - air * 28;
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            if (c.swollen) scene(g, "throat");
            else scene(g, "chest");
            Draw.rect(g, 0, 0, W, H, 0x90080A0B);
            Draw.Pixels p = Draw.pixels(g);
            int half = Math.round(c.room() * 28);
            for (int x = 0; x < W; x++) {
                int middle = Math.round(y(c.ahead[x]));
                boolean past = x < Breathe.HERE;
                p.add(x, middle - half, 1, half * 2 + 1, past ? 0x28A9C4B6 : 0x4CA9C4B6);
                p.add(x, middle - half, 1, 1, past ? 0x60A9C4B6 : 0xD0A9C4B6);
                p.add(x, middle + half, 1, 1, past ? 0x60A9C4B6 : 0xD0A9C4B6);
                // The walls: they breathe in when you do not.
                int wall = Math.round((1 - c.grip) * 13 + 2 * Mth.sin(x * 0.4F + time * 0.1F));
                int color = c.swollen ? x % 3 == 0 ? 0xFF8E3A3C : 0xFFA84C4B : x % 4 < 2 ? 0xFF0C0A10 : 0xFF141018;
                p.add(x, 0, 1, Math.max(0, wall), color);
                p.add(x, H - Math.max(0, wall), 1, Math.max(0, wall), color);
            }
            int at = Math.round(y(c.air));
            p.add(Breathe.HERE, 0, 1, H, 0x30FFFFFF);
            p.add(Breathe.HERE - 3, at - 2, 7, 5, INK);
            p.add(Breathe.HERE - 2, at - 3, 5, 7, INK);
            p.add(Breathe.HERE - 2, at - 2, 5, 5, mood(c.quality));
            p.add(Breathe.HERE - 1, at - 1, 2, 2, 0xC0FFFFFF);
            p.end();
            float size = 0.72F + 0.28F * c.air;
            Props.sprite(g, "inner_lungs", 18, 25, 0, size * 0.62F, Draw.mix(0xFF9A7A90, Props.WHITE, c.grip));
        }
    }

    static final class CoughView extends CrisisView<Cough> {
        CoughView(Cough crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "throat");
            Draw.Pixels p = Draw.pixels(g);
            // Air gathers behind it, a dot for each part of a full breath.
            int full = Math.round(Math.min(1, c.air) * 34);
            for (int i = 0; i < full; i++) {
                int x = Math.round(c.at) - 12 - i / 6 * 4, y = 16 + i % 6 * 3 + (i / 6 + (int) (time / 3)) % 2;
                if (x > 1) p.add(x, y, 2, 2, c.air > 1 ? 0xE0E08070 : 0xD0BFD8DE);
            }
            p.end();
            sprite(g, "chunk", c.at, 24 + Mth.sin(time * 0.4F));
            p = Draw.pixels(g);
            int ring = Math.min(W - 10, Math.round(c.at) + 18);
            int gap = Math.round(c.open() * 11);
            int color = c.open() > 0.55F ? 0xFF8FCBA8 : 0xFFD0605A;
            for (int side = -1; side <= 1; side += 2) {
                int top = side < 0 ? 13 : 24 + gap;
                int length = 11 - gap;
                p.add(ring - 3, top, 7, length, 0xFF7C2C33);
                p.add(ring - 2, top, 5, length, 0xFFB44F52);
                p.add(ring - 3, side < 0 ? top + length - 1 : top, 7, 2, color);
            }
            p.end();
        }
    }

    static final class HoldView extends CrisisView<Hold> {
        HoldView(Hold crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            Draw.Pixels p = Draw.pixels(g);
            for (int y = 0; y < H; y += 4) p.add(0, y, W, 4, Draw.mix(0xFF2C6E92, 0xFF0A2136, (float) y / H));
            for (int i = 0; i < 7; i++) { // Light from above, broken by the surface.
                int x = Math.floorMod(i * 23 + Math.round(4 * Mth.sin(time * 0.05F + i)), W);
                for (int y = 0; y < 20; y += 2) p.add(x - y / 2, y, 5 - y / 5, 2, Draw.alpha(0xA8E0F0, 0.16F * (1 - y / 20F)));
            }
            for (int i = 0; i < 9; i++) p.add((i * 37 + 11) % W, Math.floorMod(Math.round(i * 19 - time * (0.3F + i % 3 * 0.12F)), H), 1, 1, 0x90CDE8F0);
            p.end();
            sprite(g, "profile", 26, 46);
            p = Draw.pixels(g);
            // The mouth: a line when it is shut, a hole when it is not.
            int open = c.shut ? 0 : c.jerking() ? 5 : 2;
            p.add(35, 35 - open / 2, 5, Math.max(1, open), open == 0 ? 0xFF6E2A28 : 0xFF2A0C10);
            if (c.shut) p.add(32, 32, 1, 6, 0x80501818);
            // How long the jaw can still hold.
            for (int i = 0; i < 8; i++) p.add(4, 41 - i * 5, 3, 4, i < Math.ceil(c.jaw * 8) ? c.jaw < 0.3F ? 0xFFD0605A : 0xFFE6E3D8 : 0xFF17323F);
            p.end();
            float cave = c.jerking() ? 0.82F + 0.10F * Mth.sin(time * 1.9F) : 1 - 0.14F * c.clock / Hold.JERK;
            int color = c.jerking() ? c.shut ? 0xFF8FCBA8 : 0xFFD0605A : 0xFF3F7086;
            Props.sprite(g, "inner_lungs", 100, 25, 0, cave, 0xFFFFFFFF);
            p = Draw.pixels(g);
            int level = Math.round(30 * c.water * cave);
            if (level > 0) {
                for (int side = -1; side <= 1; side += 2) p.add(100 + side * 14 * cave - 8 * cave, 25 + 18 * cave - level, 16 * cave, level, 0x9048A0C8, 0xC0245C88);
            }
            for (int side = -1; side <= 1; side += 2) { // The ribs close in.
                float x = 100 + side * (22 + 7 * cave);
                for (int i = 0; i < 4; i++) p.add(x - (side > 0 ? 0 : 6), 9 + i * 8, 6, 3, color);
            }
            p.end();
        }
    }

    static final class SwallowView extends CrisisView<Swallow> {
        SwallowView(Swallow crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {
            scene(g, "gullet");
            Draw.Pixels p = Draw.pixels(g);
            for (int x = 0; x < 22; x++) { // What is still down there.
                int top = 26 + Math.round(2.5F * Mth.sin(x * 0.35F + time * 0.13F));
                p.add(x, top, 1, 42 - top, 0xFF7F7B34, 0xFF55511F);
                p.add(x, top, 1, 1, 0xFFC0BA62);
            }
            for (float wave : c.waves) {
                for (int i = -10; i <= 4; i++) {
                    int x = Math.round(wave) + i;
                    if (x < 14 || x >= W) continue;
                    int half = Math.round(8 * Mth.sqrt(Math.max(0, i < 0 ? 1 + i / 10F : 1 - i * i / 20F)));
                    if (half > 0) p.add(x, 26 - half, 1, half * 2, 0xFFA7A046, 0xFF6F6B2C);
                    if (half > 0 && (x + (int) time / 4) % 5 == 0) p.add(x, 26 - half / 2, 1, 1, 0xFFD8D37C);
                }
            }
            int close = c.gulp > 0 ? Math.min(9, c.gulp * 2) : 2 + Math.round(Mth.sin(time * 0.1F));
            int color = c.echoing() ? mood(c.echoOr(0)) : PALE;
            for (int x = -4; x <= 4; x += 8) p.add(Swallow.RING + x, 10, 1, 32, 0x70FFFFFF & color | 0x70000000);
            p.add(Swallow.RING - 3, 17, 7, close, 0xFFC86A5C, 0xFF8E3F38);
            p.add(Swallow.RING - 3, 35 - close, 7, close, 0xFF8E3F38, 0xFFC86A5C);
            p.add(Swallow.RING - 3, 16 + close, 7, 1, color);
            p.add(Swallow.RING - 3, 35 - close, 7, 1, color);
            p.end();
        }
    }
}
