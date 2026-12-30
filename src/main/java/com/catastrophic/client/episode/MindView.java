package com.catastrophic.client.episode;

import com.catastrophic.client.Draw;
import com.catastrophic.client.Memories;
import com.catastrophic.crisis.Mind.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.data.ModelData;

/** Pictures of the crises in {@link com.catastrophic.crisis.Mind}. */
final class MindView {
    private MindView() {}

    static final class FocusView extends CrisisView<Focus> {
        FocusView(Focus crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {}

        @Override
        public void view(GuiGraphics g, float time, View view) {
            Draw.Pixels p = Draw.pixels(g);
            for (int i = c.trail.length - 1; i > 0; i--) {
                int size = 1 + (c.trail.length - i) / 3;
                p.add(Math.round(view.x(c.trail[i][0])), Math.round(view.y(c.trail[i][1])), size, size, Draw.alpha(i % 3 == 0 ? 0xFF9ACF : i % 3 == 1 ? 0x9ADFFF : 0xFFE89A, 0.7F - i * 0.06F));
            }
            int x = Math.round(Mth.clamp(view.x(c.yaw), 14, view.width() - 14)), y = Math.round(Mth.clamp(view.y(c.pitch), 14, view.height() - 14));
            int flicker = (int) (time / 2) % 3;
            p.add(x - 9 - flicker, y, 19 + flicker * 2, 1, 0xB0FFF2B8);
            p.add(x, y - 9 - flicker, 1, 19 + flicker * 2, 0xB0FFF2B8);
            p.add(x - 3, y - 3, 7, 7, 0x80FFE08A);
            p.add(x - 2, y - 2, 5, 5, 0xFFFFF2B8);
            p.add(x - 1, y - 1, 3, 3, 0xFFFFFFFF);
            p.end();
            Draw.pixelRing(g, view.width() / 2F, view.height() / 2F, 6 * view.unit(), Draw.scaleAlpha(mood(c.quality), 0.7F));
            burn(g, time, view, 1 - c.grip);
        }

        /** The edges of the picture burn in towards the middle, in ragged tongues. */
        private static void burn(GuiGraphics g, float time, View view, float loss) {
            Draw.Pixels p = Draw.pixels(g);
            for (int y = 0; y < view.height(); y += 4) {
                for (int side = 0; side < 2; side++) {
                    float w = loss * 0.3F * view.width() * (0.55F + 0.3F * Mth.sin(y * 0.09F + time * 0.17F + side * 2) + 0.2F * Mth.sin(y * 0.31F - time * 0.11F));
                    if (w < 3) continue;
                    w = Math.round(w / 4) * 4;
                    int color = Draw.alpha(((int) (time / 3) + y / 4) % 7 == 0 ? 0xFFF4C0 : y / 4 % 2 == 0 ? 0xE8A0C8 : 0x8AC8E8, 0.5F);
                    p.add(side == 0 ? 0 : view.width() - w, y, w, 4, color);
                    p.add(side == 0 ? w : view.width() - w - 4, y, 4, 4, 0xC0FFFFFF);
                }
            }
            p.end();
        }
    }

    static final class TruthView extends CrisisView<Truth> {
        TruthView(Truth crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {}

        @Override
        public void world(PoseStack pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            for (int i = 0; i < Truth.COUNT; i++) {
                if (c.places[i] == null) continue;
                Vec3 at = c.places[i].subtract(camera);
                pose.pushPose();
                pose.translate(at.x - 0.5, at.y, at.z - 0.5);
                int light = LightTexture.pack(Math.round(15 * Mth.lerp(partialTick, c.glowed[i], c.glow[i])), 0);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.LANTERN.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                pose.popPose();
            }
        }
    }

    static final class DarkView extends CrisisView<Dark> {
        DarkView(Dark crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float time) {}

        @Override
        public void view(GuiGraphics g, float time, View view) {
            float warn = c.next <= Dark.WARN && c.next > 0 ? 1 - c.next / (float) Dark.WARN : c.next <= 0 ? 1 : 0;
            boolean flash = c.next <= 0;
            float behind = 1 - c.lid * 0.72F;
            Draw.Pixels p = Draw.pixels(g);
            if (flash) p.add(0, 0, view.width(), view.height(), Draw.alpha(c.lid > 0.7F ? 0x9A2A1C : 0xFFFFFF, (c.lid > 0.7F ? 0.35F : 0.85F) * Math.max(0.2F, 1 + c.next / (float) Dark.FLASH)));
            // Zigzag shards, that reach in from the sides.
            int step = 6;
            for (int side = 0; side < 2; side++) {
                for (int y = 0; y < view.height(); y += step) {
                    float zig = Math.abs((y / step + side * 3) % 8 - 4) / 4F;
                    float reach = (0.05F + warn * 0.24F + (1 - c.grip) * 0.1F) * view.width() * (0.35F + zig * 0.65F);
                    int bands = 4;
                    for (int b = 0; b < bands; b++) {
                        float w = reach / bands;
                        int color = ((y / step + b + (int) (time / 3)) % 3) == 0 ? 0xFFFFFF : (b + y / step) % 2 == 0 ? 0xA8D0FF : 0x20242C;
                        float x = side == 0 ? b * w : view.width() - (b + 1) * w;
                        p.add(Math.round(x), y, Math.round(w) + 1, step, Draw.alpha(color, (0.16F + 0.6F * warn) * behind * (1 - b * 0.16F)));
                    }
                }
            }
            p.end();
        }
    }

    static final class MirrorView extends CrisisView<Mirror> {
        MirrorView(Mirror crisis) {
            super(crisis);
        }

        @Override
        protected void stage(GuiGraphics g, float now) {
            scene(g, "face");
            Draw.Pixels p = Draw.pixels(g);
            for (int y = 2; y < H - 2; y++) p.add(67, y, 2, 1, y % 6 < 3 ? 0xFFB8D4DC : 0xFF7E9CA6); // The mirror.
            forearm(p, 34, false, now);
            forearm(p, 102, true, now);
            if (c.flash == 0) {
                arrow(p, 35, 21, c.wanted, 0xB0000000);
                arrow(p, 34, 20, c.wanted, 0xFFFFF6E0);
                p.add(8, 43, 52F * c.left / c.time, 2, c.left < 14 ? Draw.BAD : 0xFFB9C6CA);
            } else {
                p.add(72, 3, 60, 42, c.right ? 0x4074C69D : 0x50E2503F);
            }
            p.end();
        }

        /** A block arm, from below. The one that is gone is only an outline of sparks. */
        private void forearm(Draw.Pixels p, int cx, boolean gone, float now) {
            int[][] parts = {{-9, 6, 18, 30}, {-9, 36, 18, 12}};
            for (int i = 0; i < parts.length; i++) {
                int[] part = parts[i];
                if (!gone) {
                    p.add(cx + part[0] - 1, part[1] - 1, part[2] + 2, part[3] + 2, INK);
                    p.add(cx + part[0], part[1], part[2], part[3], i == 0 ? 0xFFD9A587 : 0xFF3E7078, i == 0 ? 0xFFB98468 : 0xFF2C545C);
                    p.add(cx + part[0], part[1], 2, part[3], 0x40FFFFFF);
                    continue;
                }
                for (int k = 0; k < 2 * (part[2] + part[3]); k += 2) {
                    int x = k < part[2] ? k : k < part[2] + part[3] ? part[2] : k < 2 * part[2] + part[3] ? 2 * part[2] + part[3] - k : 0;
                    int y = k < part[2] ? 0 : k < part[2] + part[3] ? k - part[2] : k < 2 * part[2] + part[3] ? part[3] : 2 * (part[2] + part[3]) - k;
                    float light = 0.35F + 0.35F * Mth.sin(k * 0.5F - now * 0.4F) + 0.3F * c.grip;
                    p.add(cx + part[0] + x + (c.grip < 0.5F ? Math.round(Mth.sin(k * 1.3F + now * 0.7F)) : 0), part[1] + y, 1, 1, Draw.alpha(0xC8B0F0, light));
                }
            }
        }
    }
}
