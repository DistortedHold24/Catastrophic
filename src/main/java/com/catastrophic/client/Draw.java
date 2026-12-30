package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.catastrophic.health.Condition;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.client.ForgeHooksClient;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * The look of the mod: colours, and shapes with smooth edges that use the full screen resolution instead of whole
 * GUI pixels. Everything draws at once, in call order.
 */
public final class Draw {
    public static final int INK = 0xFF0B0E0F;
    public static final int PLATE = 0xFF1A2022;
    public static final int PLATE_DARK = 0xFF111517;
    public static final int EDGE = 0xFF3A4548;
    public static final int TEXT = 0xFFDDD8C8;
    public static final int DIM = 0xFF87908C;
    public static final int GOOD = 0xFF74C69D;
    public static final int WARN = 0xFFE3A948;
    public static final int BAD = 0xFFE2503F;
    public static final int BLOOD = 0xFFA3202A;
    public static final int BONE = 0xFFE6DDC3;
    public static final int SKIN = 0xFFC9987E;
    public static final int ECG = 0xFF6FE39A;
    public static final int PULSE = 0xFF62CDE6;
    public static final int BREATH = 0xFFE9BF5B;
    public static final int STEEL = 0xFFB9C6CA;

    private static final int ICON = 9;
    /** Outer size of a condition badge. */
    public static final int BADGE = 13;

    private Draw() {}

    public static ResourceLocation texture(String path) {
        return new ResourceLocation(Catastrophic.MOD_ID, "textures/" + path + ".png");
    }

    private static final ResourceLocation CONDITIONS = texture("gui/conditions");
    private static final ResourceLocation VIGNETTE = texture("gui/vignette");

    // --- Shapes ---

    private static BufferBuilder begin(GuiGraphics g, VertexFormat.Mode mode) {
        g.flush(); // Text and items queued before this have to land underneath.
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(mode, DefaultVertexFormat.POSITION_COLOR);
        return buffer;
    }

    private static void end(BufferBuilder buffer) {
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableCull();
    }

    private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, int color) {
        b.vertex(m, x, y, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).endVertex();
    }

    private static void quad(BufferBuilder b, Matrix4f m, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3, float x4, float y4, int c4) {
        vertex(b, m, x1, y1, c1);
        vertex(b, m, x2, y2, c2);
        vertex(b, m, x3, y3, c3);
        vertex(b, m, x4, y4, c4);
    }

    /** Extra scale of the surface being drawn, on top of the GUI scale. */
    private static float zoom = 1;

    /** True while drawing into a low-resolution picture, where one unit is one pixel and nothing may be soft. */
    private static boolean crisp;

    /** Screen pixels per unit. */
    public static float density() {
        return crisp ? 1 : guiScale() * zoom;
    }

    private static float guiScale() {
        return crisp ? 1 : (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    /** Flat steps in a gradient of a low-resolution picture. */
    private static final int BANDS = 5;

    /** Whole pixels while drawing into a low-resolution picture. */
    private static float snap(float value) {
        return crisp ? Math.round(value) : value;
    }

    /**
     * Draws something into a picture of w by h pixels, then shows it with hard pixels. Whatever moves or turns in it
     * moves in whole pixels, so nothing can ever look blurred.
     */
    public static void pixelated(GuiGraphics g, float x, float y, int w, int h, Runnable content) {
        g.flush();
        TextureTarget canvas = CANVASES.computeIfAbsent(w << 16 | h, size -> {
            TextureTarget made = new TextureTarget(w, h, true, Minecraft.ON_OSX);
            made.setFilterMode(GL11.GL_NEAREST);
            return made;
        });
        RenderTarget screen = Minecraft.getInstance().getMainRenderTarget();
        float before = zoom;
        RenderSystem.backupProjectionMatrix();
        g.pose().pushPose();
        g.pose().setIdentity();
        try {
            canvas.setClearColor(0, 0, 0, 1);
            canvas.clear(Minecraft.ON_OSX);
            canvas.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, w, h, 0, 1000, ForgeHooksClient.getGuiFarPlane()), VertexSorting.ORTHOGRAPHIC_Z);
            crisp = true;
            zoom = 1;
            content.run();
            g.flush();
        } finally {
            crisp = false;
            zoom = before;
            g.pose().popPose();
            RenderSystem.restoreProjectionMatrix();
            screen.bindWrite(true);
        }
        RenderTarget shown = even(canvas, g.pose().last().pose().m00() * (float) Minecraft.getInstance().getWindow().getGuiScale());
        screen.bindWrite(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, shown.getColorTextureId());
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        Matrix4f m = g.pose().last().pose();
        // The corner lands on a whole screen pixel, or rows would change their height while things move under them.
        float gui = (float) Minecraft.getInstance().getWindow().getGuiScale();
        x = (Math.round((m.m30() + x * m.m00()) * gui) / gui - m.m30()) / m.m00();
        y = (Math.round((m.m31() + y * m.m11()) * gui) / gui - m.m31()) / m.m11();
        b.vertex(m, x, y, 0).uv(0, 1).endVertex(); // Rows of a render target start at the bottom.
        b.vertex(m, x, y + h, 0).uv(0, 0).endVertex();
        b.vertex(m, x + w, y + h, 0).uv(1, 0).endVertex();
        b.vertex(m, x + w, y, 0).uv(1, 1).endVertex();
        end(b);
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
    }

    /**
     * In a small window a pixel of the picture is, say, 1.8 pixels of the screen. Shown as it is, some columns would be twice
     * as wide as others. So the picture is first made larger in whole steps, and then smaller again, smoothly.
     */
    private static RenderTarget even(TextureTarget canvas, float step) {
        int whole = (int) Math.ceil(step - 0.01F);
        if (whole < 2 || Math.abs(step - whole) < 0.01F) return canvas;
        int w = canvas.width * whole, h = canvas.height * whole;
        TextureTarget large = CANVASES.computeIfAbsent(-(w << 16 | h), size -> {
            TextureTarget made = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            made.setFilterMode(GL11.GL_LINEAR);
            return made;
        });
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, canvas.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, large.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, canvas.width, canvas.height, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        return large;
    }

    /** One for each of the few sizes in use: a minigame and an episode can be on screen together. */
    private static final java.util.Map<Integer, TextureTarget> CANVASES = new java.util.HashMap<>();

    /** The width of a soft edge. */
    private static float pixel() {
        return 1 / density();
    }

    public static float fit(int w, int h) {
        return fit(w, h, 1);
    }

    /**
     * The scale at which a surface of this size fills the window well: on whole pixels, and smaller than the player's GUI
     * scale only if the window leaves no choice.
     *
     * @param more how many steps above the GUI scale it may go
     */
    public static float fit(int w, int h, int more) {
        var window = Minecraft.getInstance().getWindow();
        float gui = (float) window.getGuiScale();
        float most = Math.min((float) window.getWidth() / w, (float) window.getHeight() / h);
        // Small text needs at least two screen pixels per unit. Below that, uneven pixels are better than text that does not fit.
        return (most < 2 ? most : Math.min(gui + more, Mth.floor(most))) / gui;
    }

    /** For measuring text that is going to be drawn at this scale. */
    public static void sized(float scale, Runnable work) {
        zoom = scale;
        work.run();
        zoom = 1;
    }

    public static void push(GuiGraphics g, float x, float y, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        zoom = scale;
    }

    public static void pop(GuiGraphics g) {
        g.flush();
        g.pose().popPose();
        zoom = 1;
    }

    public static void rect(GuiGraphics g, float x, float y, float w, float h, int color) {
        gradient(g, x, y, w, h, color, color);
    }

    /** Top to bottom. */
    public static void gradient(GuiGraphics g, float x, float y, float w, float h, int top, int bottom) {
        if (crisp) {
            w = Math.max(w > 0 ? 1 : 0, Math.round(x + w) - Math.round(x));
            h = Math.max(h > 0 ? 1 : 0, Math.round(y + h) - Math.round(y));
            x = Math.round(x);
            y = Math.round(y);
            if (top != bottom && h >= 2) { // A few flat bands, as in a block texture.
                int bands = Math.min(BANDS, (int) h);
                Pixels p = pixels(g);
                for (int i = 0; i < bands; i++) {
                    int from = Math.round(h * i / bands), to = Math.round(h * (i + 1) / bands);
                    p.add(x, y + from, w, to - from, mix(top, bottom, i / (bands - 1F)));
                }
                p.end();
                return;
            }
        }
        BufferBuilder b = begin(g, VertexFormat.Mode.QUADS);
        quad(b, g.pose().last().pose(), x, y, top, x, y + h, bottom, x + w, y + h, bottom, x + w, y, top);
        end(b);
    }

    public static void gradientAcross(GuiGraphics g, float x, float y, float w, float h, int left, int right) {
        if (crisp && w >= 2) {
            float x0 = Math.round(x), whole = Math.max(1, Math.round(x + w) - Math.round(x));
            int bands = Math.min(BANDS, (int) whole);
            Pixels p = pixels(g);
            for (int i = 0; i < bands; i++) {
                int from = Math.round(whole * i / bands), to = Math.round(whole * (i + 1) / bands);
                p.add(x0 + from, Math.round(y), to - from, Math.round(y + h) - Math.round(y), bands == 1 ? left : mix(left, right, i / (bands - 1F)));
            }
            p.end();
            return;
        }
        BufferBuilder b = begin(g, VertexFormat.Mode.QUADS);
        quad(b, g.pose().last().pose(), x, y, left, x, y + h, left, x + w, y + h, right, x + w, y, right);
        end(b);
    }

    public static void line(GuiGraphics g, float x1, float y1, float x2, float y2, float width, int color) {
        polyline(g, new float[] {x1, x2}, new float[] {y1, y2}, 2, width, color, color);
    }

    /** A connected line whose colour runs from the first to the last point. */
    public static void polyline(GuiGraphics g, float[] xs, float[] ys, int count, float width, int from, int to) {
        if (count < 2) return;
        if (crisp && width < 1.5F) {
            thin(g, xs, ys, count, from, to);
            return;
        }
        BufferBuilder b = begin(g, VertexFormat.Mode.QUADS);
        Matrix4f m = g.pose().last().pose();
        float inner = width / 2;
        float outer = crisp ? inner : inner + pixel();
        for (int i = 0; i + 1 < count; i++) {
            float dx = xs[i + 1] - xs[i];
            float dy = ys[i + 1] - ys[i];
            float length = Mth.sqrt(dx * dx + dy * dy);
            if (length < 1.0E-4F) continue;
            float nx = -dy / length;
            float ny = dx / length;
            // A little overlap closes the gaps at corners.
            float ex = dx / length * inner * 0.5F;
            float ey = dy / length * inner * 0.5F;
            float ax = xs[i] - ex, ay = ys[i] - ey, bx = xs[i + 1] + ex, by = ys[i + 1] + ey;
            int ca = from == to ? from : mix(from, to, (float) i / (count - 1));
            int cb = from == to ? to : mix(from, to, (float) (i + 1) / (count - 1));
            int fa = ca & 0xFFFFFF, fb = cb & 0xFFFFFF;
            quad(b, m, ax + nx * outer, ay + ny * outer, fa, ax + nx * inner, ay + ny * inner, ca, bx + nx * inner, by + ny * inner, cb, bx + nx * outer, by + ny * outer, fb);
            quad(b, m, ax + nx * inner, ay + ny * inner, ca, ax - nx * inner, ay - ny * inner, ca, bx - nx * inner, by - ny * inner, cb, bx + nx * inner, by + ny * inner, cb);
            quad(b, m, ax - nx * inner, ay - ny * inner, ca, ax - nx * outer, ay - ny * outer, fa, bx - nx * outer, by - ny * outer, fb, bx - nx * inner, by - ny * inner, cb);
        }
        end(b);
    }

    /** A connected line one pixel wide. */
    private static void thin(GuiGraphics g, float[] xs, float[] ys, int count, int from, int to) {
        Pixels p = pixels(g);
        int lastX = Integer.MIN_VALUE, lastY = Integer.MIN_VALUE;
        for (int i = 0; i + 1 < count; i++) {
            float dx = xs[i + 1] - xs[i], dy = ys[i + 1] - ys[i];
            int steps = Math.min(600, Math.max(1, Mth.ceil(Math.max(Math.abs(dx), Math.abs(dy)))));
            for (int k = 0; k <= steps; k++) {
                float t = (float) k / steps;
                int x = Mth.floor(xs[i] + dx * t), y = Mth.floor(ys[i] + dy * t);
                if (x == lastX && y == lastY) continue;
                p.add(x, y, 1, 1, from == to ? from : mix(from, to, (i + t) / (count - 1)));
                lastX = x;
                lastY = y;
            }
        }
        p.end();
    }

    /** An ellipse in rows of whole pixels, shaded in a few steps. */
    private static void steppedDisc(GuiGraphics g, float cx, float cy, float rx, float ry, int center, int rim) {
        Pixels p = pixels(g);
        rx = Math.max(rx, 0.6F);
        ry = Math.max(ry, 0.6F);
        for (int y = Mth.floor(cy - ry); y <= Mth.ceil(cy + ry); y++) {
            int from = 0, color = 0;
            boolean open = false;
            for (int x = Mth.floor(cx - rx); x <= Mth.ceil(cx + rx) + 1; x++) {
                float dx = (x + 0.5F - cx) / rx, dy = (y + 0.5F - cy) / ry;
                float d = dx * dx + dy * dy;
                boolean in = d <= 1;
                int here = !in ? 0 : center == rim ? center : mix(center, rim, Math.round(Mth.sqrt(d) * 5) / 5F);
                if (open && (!in || here != color)) {
                    p.add(from, y, x - from, 1, color);
                    open = false;
                }
                if (in && !open) {
                    from = x;
                    color = here;
                    open = true;
                }
            }
        }
        p.end();
    }

    /** A line across a screen in whole units: one piece per column, joined to the one before, never overlapping. xs must grow. */
    public static void trace(GuiGraphics g, float[] xs, float[] ys, int count, int color) {
        Pixels p = pixels(g);
        int point = 0;
        int before = Integer.MIN_VALUE;
        for (int x = Mth.ceil(xs[0]); x < xs[count - 1]; x++) {
            while (point + 2 < count && xs[point + 1] < x) point++;
            float t = Mth.clamp((x - xs[point]) / Math.max(1.0E-4F, xs[point + 1] - xs[point]), 0, 1);
            int y = Math.round(Mth.lerp(t, ys[point], ys[point + 1]));
            int top = before != Integer.MIN_VALUE && before < y ? before + 1 : y;
            int bottom = before != Integer.MIN_VALUE && before > y ? before - 1 : y;
            p.add(x, top, 1, bottom - top + 1, color);
            before = y;
        }
        p.end();
    }

    /** A trace on a screen: a soft halo under a sharp line. */
    public static void glow(GuiGraphics g, float[] xs, float[] ys, int count, int from, int to) {
        polyline(g, xs, ys, count, 3.2F, scaleAlpha(from, 0.16F), scaleAlpha(to, 0.16F));
        polyline(g, xs, ys, count, 0.7F, from, to);
    }

    /** Fills between two lines with the same number of points. */
    public static void ribbon(GuiGraphics g, float[] x1, float[] y1, float[] x2, float[] y2, int count, int from, int to) {
        if (count < 2) return;
        BufferBuilder b = begin(g, VertexFormat.Mode.TRIANGLE_STRIP);
        Matrix4f m = g.pose().last().pose();
        for (int i = 0; i < count; i++) {
            vertex(b, m, x1[i], y1[i], from);
            vertex(b, m, x2[i], y2[i], to);
        }
        end(b);
    }

    /** Darkness with a round hole of light in it. */
    public static void spotlight(GuiGraphics g, float cx, float cy, float inner, float outer, int color) {
        float[] radii = {inner, outer, 600};
        int[] colors = {color & 0xFFFFFF, color, color};
        for (int ring = 0; ring < 2; ring++) {
            float[][] p = new float[4][49];
            for (int i = 0; i <= 48; i++) {
                float cos = Mth.cos(Mth.TWO_PI * i / 48), sin = Mth.sin(Mth.TWO_PI * i / 48);
                p[0][i] = cx + cos * radii[ring];
                p[1][i] = cy + sin * radii[ring];
                p[2][i] = cx + cos * radii[ring + 1];
                p[3][i] = cy + sin * radii[ring + 1];
            }
            ribbon(g, p[0], p[1], p[2], p[3], 49, colors[ring], colors[ring + 1]);
        }
    }

    /** A liquid surface: one depth from 0 to 1 per grid corner, blended in between. */
    public static void liquid(GuiGraphics g, float cell, float[][] depth, int shallow, int deep) {
        BufferBuilder b = begin(g, VertexFormat.Mode.QUADS);
        Matrix4f m = g.pose().last().pose();
        for (int x = 0; x + 1 < depth.length; x++) {
            for (int y = 0; y + 1 < depth[x].length; y++) {
                quad(b, m, x * cell, y * cell, mix(shallow, deep, depth[x][y]), x * cell, (y + 1) * cell, mix(shallow, deep, depth[x][y + 1]),
                        (x + 1) * cell, (y + 1) * cell, mix(shallow, deep, depth[x + 1][y + 1]), (x + 1) * cell, y * cell, mix(shallow, deep, depth[x + 1][y]));
            }
        }
        end(b);
    }

    public static void disc(GuiGraphics g, float cx, float cy, float radius, int color) {
        disc(g, cx, cy, radius, radius, color, color);
    }

    /** An ellipse, shaded from its centre to its rim. */
    public static void disc(GuiGraphics g, float cx, float cy, float rx, float ry, int center, int rim) {
        if (crisp) {
            steppedDisc(g, cx, cy, rx, ry, center, rim);
            return;
        }
        int steps = Mth.clamp((int) (Math.max(rx, ry) * 2) + 10, 14, 72);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = begin(g, VertexFormat.Mode.TRIANGLE_FAN);
        vertex(b, m, cx, cy, center);
        for (int i = 0; i <= steps; i++) vertex(b, m, cx + Mth.cos(Mth.TWO_PI * i / steps) * rx, cy + Mth.sin(Mth.TWO_PI * i / steps) * ry, rim);
        end(b);
        b = begin(g, VertexFormat.Mode.TRIANGLE_STRIP);
        float f = pixel();
        for (int i = 0; i <= steps; i++) {
            float cos = Mth.cos(Mth.TWO_PI * i / steps), sin = Mth.sin(Mth.TWO_PI * i / steps);
            vertex(b, m, cx + cos * rx, cy + sin * ry, rim);
            vertex(b, m, cx + cos * (rx + f), cy + sin * (ry + f), rim & 0xFFFFFF);
        }
        end(b);
    }

    /** Part of a ring. Angles in radians, clockwise, 0 pointing up. */
    public static void arc(GuiGraphics g, float cx, float cy, float radius, float width, float from, float to, int color) {
        ellipseArc(g, cx, cy, radius, radius, width, from, to, color);
    }

    public static void ellipseArc(GuiGraphics g, float cx, float cy, float rx, float ry, float width, float from, float to, int color) {
        int steps = Math.max(2, (int) (Math.abs(to - from) * (Math.max(rx, ry) * 0.5F + 5)));
        float[] xs = new float[steps + 1];
        float[] ys = new float[steps + 1];
        for (int i = 0; i <= steps; i++) {
            float a = Mth.lerp((float) i / steps, from, to);
            xs[i] = cx + Mth.sin(a) * rx;
            ys[i] = cy - Mth.cos(a) * ry;
        }
        polyline(g, xs, ys, steps + 1, width, color, color);
    }

    /** A batch of plain rectangles: the pixels everything that should look like Minecraft is made of. */
    public static final class Pixels {
        private final BufferBuilder buffer;
        private final Matrix4f matrix;

        private Pixels(GuiGraphics g) {
            buffer = begin(g, VertexFormat.Mode.QUADS);
            matrix = g.pose().last().pose();
        }

        public void add(float x, float y, float w, float h, int color) {
            add(x, y, w, h, color, color);
        }

        public void add(float x, float y, float w, float h, int top, int bottom) {
            if (w <= 0 || h <= 0 || (top >>> 24 | bottom >>> 24) == 0) return;
            if (crisp) {
                float right = Math.max(Math.round(x) + 1, Math.round(x + w)), below = Math.max(Math.round(y) + 1, Math.round(y + h));
                x = Math.round(x);
                y = Math.round(y);
                w = right - x;
                h = below - y;
            }
            quad(buffer, matrix, x, y, top, x, y + h, bottom, x + w, y + h, bottom, x + w, y, top);
        }

        public void end() {
            Draw.end(buffer);
        }
    }

    public static Pixels pixels(GuiGraphics g) {
        return new Pixels(g);
    }

    /** A circle in steps of one unit. */
    public static void pixelRing(GuiGraphics g, float cx, float cy, float radius, int color) {
        Pixels p = pixels(g);
        int r = Math.max(1, Math.round(radius));
        float x0 = Math.round(cx) - 0.5F, y0 = Math.round(cy) - 0.5F;
        int x = r, y = 0, error = 1 - r;
        while (x >= y) {
            int[][] points = {{x, y}, {-x, y}, {x, -y}, {-x, -y}, {y, x}, {-y, x}, {y, -x}, {-y, -x}};
            for (int i = 0; i < 8; i++) {
                boolean twice = y == 0 && (i == 2 || i == 3 || i == 5 || i == 7) || x == y && i > 3;
                if (!twice) p.add(x0 + points[i][0], y0 + points[i][1], 1, 1, color);
            }
            y++;
            if (error < 0) error += 2 * y + 1;
            else error += 2 * (y - --x) + 1;
        }
        p.end();
    }

    /** How many whole steps a cut corner has. */
    private static int steps(float cut) {
        return Math.max(1, Math.round(cut / 2));
    }

    /** A rectangle with stepped corners, the outline every surface of the mod shares. */
    public static void chamfer(GuiGraphics g, float x, float y, float w, float h, float cut, int top, int bottom) {
        int n = steps(cut);
        Pixels p = pixels(g);
        for (int i = 0; i < n; i++) {
            p.add(x + n - i, y + i, w - 2 * (n - i), 1, mix(top, bottom, i / h));
            p.add(x + n - i, y + h - i - 1, w - 2 * (n - i), 1, mix(top, bottom, 1 - i / h));
        }
        p.add(x, y + n, w, h - 2 * n, mix(top, bottom, n / h), mix(top, bottom, 1 - n / h));
        p.end();
    }

    /** @param width below 1 for a fainter line; the line itself is always one unit wide */
    public static void chamferEdge(GuiGraphics g, float x, float y, float w, float h, float cut, float width, int color) {
        int n = steps(cut);
        int c = width < 1 ? scaleAlpha(color, 0.55F + width * 0.45F) : color;
        Pixels p = pixels(g);
        p.add(x + n, y, w - 2 * n, 1, c);
        p.add(x + n, y + h - 1, w - 2 * n, 1, c);
        p.add(x, y + n, 1, h - 2 * n, c);
        p.add(x + w - 1, y + n, 1, h - 2 * n, c);
        for (int i = 1; i < n; i++) {
            p.add(x + n - i, y + i, 1, 1, c);
            p.add(x + w - 1 - n + i, y + i, 1, 1, c);
            p.add(x + n - i, y + h - 1 - i, 1, 1, c);
            p.add(x + w - 1 - n + i, y + h - 1 - i, 1, 1, c);
        }
        p.end();
    }

    // --- Surfaces ---

    /** Pictures in frames.png, in the order of FRAMES in tools/ui_art.py. */
    public enum Frame { PLATE, HEADER, WELL, GLASS, BUTTON, BUTTON_LIT }

    private static final ResourceLocation FRAMES = texture("gui/frames");
    private static final int FRAME = 24;
    private static final int CORNER = 8;

    /** A textured panel of any size: fixed corners, repeating edges and middle. */
    public static void frame(GuiGraphics g, Frame frame, float x, float y, float w, float h) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, FRAMES);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        Matrix4f m = g.pose().last().pose();
        for (float[] column : bands(w)) {
            for (float[] row : bands(h)) {
                float u = (frame.ordinal() * FRAME + column[1]) / (FRAME * Frame.values().length), v = row[1] / FRAME;
                float u2 = u + column[2] / (FRAME * Frame.values().length), v2 = v + row[2] / FRAME;
                float x1 = x + column[0], y1 = y + row[0], x2 = x1 + column[2], y2 = y1 + row[2];
                b.vertex(m, x1, y1, 0).uv(u, v).endVertex();
                b.vertex(m, x1, y2, 0).uv(u, v2).endVertex();
                b.vertex(m, x2, y2, 0).uv(u2, v2).endVertex();
                b.vertex(m, x2, y1, 0).uv(u2, v).endVertex();
            }
        }
        end(b);
    }

    /** Cuts a length into pieces of {position, texture position, length}. */
    private static java.util.List<float[]> bands(float length) {
        java.util.List<float[]> bands = new java.util.ArrayList<>();
        float corner = Math.min(CORNER, length / 2);
        bands.add(new float[] {0, 0, corner});
        for (float at = corner; at < length - corner - 0.001F; at += CORNER) bands.add(new float[] {at, CORNER, Math.min(CORNER, length - corner - at)});
        bands.add(new float[] {length - corner, FRAME - corner, corner});
        return bands;
    }

    /** The body of an instrument. */
    public static void plate(GuiGraphics g, float x, float y, float w, float h) {
        chamfer(g, x + 2, y + 3, w, h, 5, 0x60000000, 0x80000000);
        frame(g, Frame.PLATE, x, y, w, h);
    }

    /** A recessed area on a plate. */
    public static void well(GuiGraphics g, float x, float y, float w, float h) {
        frame(g, Frame.WELL, x, y, w, h);
    }

    /** A lit screen with a dotted grid. */
    public static void glass(GuiGraphics g, float x, float y, float w, float h) {
        frame(g, Frame.GLASS, x, y, w, h);
    }

    /** A gauge in whole cells with a lit end. */
    public static void bar(GuiGraphics g, float x, float y, float w, float h, float fraction, int color) {
        Pixels p = pixels(g);
        p.add(x, y, w, h, 0xFF080B0C);
        float fill = Math.round(w * Mth.clamp(fraction, 0, 1));
        if (fraction > 0.004F) fill = Math.max(1, fill);
        for (float at = 0; at < fill; at += 2) p.add(x + at, y, Math.min(2, fill - at), h, mix(mix(color, INK, 0.5F), color, at / Math.max(1, fill)));
        if (h >= 2.5F) p.add(x, y, fill, 1, 0x30FFFFFF);
        if (fill > 0) p.add(x + fill - 1, y, 1, h, mix(color, 0xFFFFFFFF, 0.5F));
        p.end();
    }

    public static void button(GuiGraphics g, float x, float y, float w, float h, Component label, boolean hovered, int accent) {
        frame(g, hovered ? Frame.BUTTON_LIT : Frame.BUTTON, x, y, w, h);
        if (hovered) rect(g, x + 3, y + h - 3, w - 6, 1, accent);
        captionCentered(g, label.getVisualOrderText(), x + w / 2, y + h / 2 - captionHeight() / 2, hovered ? 0xFFFFFFFF : TEXT);
    }

    /** A repeating 64x64 texture. */
    public static void tile(GuiGraphics g, String name, int x, int y, int w, int h, int tint) {
        g.flush();
        RenderSystem.enableBlend();
        tint(g, tint);
        g.blit(texture("gui/tile_" + name), x, y, w, h, 0, 0, w, h, 64, 64);
        g.setColor(1, 1, 1, 1);
    }

    private static void tint(GuiGraphics g, int color) {
        g.setColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, (color >>> 24) / 255F);
    }

    public static void vignette(GuiGraphics g, int x, int y, int w, int h, int color, float strength) {
        if (strength <= 0.01F) return;
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        tint(g, alpha(color, strength));
        g.blit(VIGNETTE, x, y, w, h, 0, 0, 128, 128, 128, 128);
        g.setColor(1, 1, 1, 1);
        RenderSystem.enableDepthTest();
    }

    // --- Conditions ---

    public static int severityColor(int severity) {
        return severity == 3 ? BAD : severity == 2 ? WARN : 0xFFAEB6AF;
    }

    public static void badge(GuiGraphics g, Condition condition, int severity, float x, float y, float time) {
        int color = severityColor(severity);
        float pulse = severity == 3 ? 0.5F + 0.5F * Mth.sin(time * 0.25F) : 0;
        chamfer(g, x, y, BADGE, BADGE, 3, mix(0xFF1C2224, color, 0.16F + pulse * 0.3F), 0xFF0D1011);
        chamferEdge(g, x, y, BADGE, BADGE, 3, 0.6F, severity == 1 ? EDGE : color);
        icon(g, condition, (int) x + 2, (int) y + 2, color);
    }

    public static void icon(GuiGraphics g, Condition condition, int x, int y, int color) {
        RenderSystem.enableBlend();
        tint(g, color);
        g.blit(CONDITIONS, x, y, condition.ordinal() * ICON, 0, ICON, ICON, Condition.ALL.length * ICON, ICON);
        g.setColor(1, 1, 1, 1);
    }

    // --- Text ---

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    public static void text(GuiGraphics g, Component text, float x, float y, int color) {
        g.drawString(font(), text.getVisualOrderText(), snap(x), snap(y), color, false);
    }

    public static void text(GuiGraphics g, String text, float x, float y, int color) {
        g.drawString(font(), text, snap(x), snap(y), color, false);
    }

    /** Small text at the largest size below normal that still lands on whole screen pixels. */
    private static float captionScale() {
        return Math.min(1, Math.max(1, Math.round(density() * 0.6F - 0.21F)) / density());
    }

    public static float captionHeight() {
        return 8 * captionScale();
    }

    public static float captionWidth(FormattedCharSequence text) {
        return font().width(text) * captionScale();
    }

    public static float captionWidth(String text) {
        return font().width(text) * captionScale();
    }

    public static void caption(GuiGraphics g, FormattedCharSequence text, float x, float y, int color) {
        scaled(g, text, x, y, captionScale(), color);
    }

    public static void caption(GuiGraphics g, Component text, float x, float y, int color) {
        caption(g, text.getVisualOrderText(), x, y, color);
    }

    public static void caption(GuiGraphics g, String text, float x, float y, int color) {
        caption(g, FormattedCharSequence.forward(text, net.minecraft.network.chat.Style.EMPTY), x, y, color);
    }

    public static void captionRight(GuiGraphics g, String text, float right, float y, int color) {
        caption(g, text, right - captionWidth(text), y, color);
    }

    public static void captionCentered(GuiGraphics g, FormattedCharSequence text, float cx, float y, int color) {
        caption(g, text, cx - captionWidth(text) / 2, y, color);
    }

    /** Small text on one line, cut off with dots where the room ends. */
    public static void captionFitted(GuiGraphics g, Component text, float x, float y, float width, int color) {
        String whole = text.getString();
        if (captionWidth(whole) > width) whole = font().plainSubstrByWidth(whole, (int) (width / captionScale()) - font().width("..")) + "..";
        caption(g, whole, x, y, color);
    }

    /** Wraps small text and returns the y below it. */
    public static float captionBlock(GuiGraphics g, FormattedText text, float x, float y, float width, int color) {
        for (FormattedCharSequence line : font().split(text, (int) (width / captionScale()))) {
            caption(g, line, x, y, color);
            y += captionHeight() + 1.5F;
        }
        return y;
    }

    /** Large digits for a monitor, right-aligned. */
    public static void digits(GuiGraphics g, String text, float right, float y, float scale, int color) {
        scaled(g, FormattedCharSequence.forward(text, net.minecraft.network.chat.Style.EMPTY), right - font().width(text) * scale + scale, y, scale, color);
    }

    private static void scaled(GuiGraphics g, FormattedCharSequence text, float x, float y, float scale, int color) {
        // Between two screen pixels, letters would lose a row.
        Matrix4f at = g.pose().last().pose();
        float gui = guiScale();
        float left = (at.m30() + x * at.m00()) * gui, top = (at.m31() + y * at.m11()) * gui;
        x += (Math.round(left) - left) / (gui * at.m00());
        y += (Math.round(top) - top) / (gui * at.m11());
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font(), text, 0, 0, color, false);
        g.pose().popPose();
    }

    // --- Colour ---

    /** Green when the value is good, red when it is bad; bad may be the lower or the higher end. */
    public static int grade(float value, float good, float bad) {
        float t = Mth.clamp((value - bad) / (good - bad), 0, 1);
        return t < 0.5F ? mix(BAD, WARN, t * 2) : mix(WARN, GOOD, t * 2 - 1);
    }

    public static int mix(int from, int to, float t) {
        t = Mth.clamp(t, 0, 1);
        int result = 0;
        for (int shift = 24; shift >= 0; shift -= 8) result = result << 8 | Math.round(Mth.lerp(t, from >>> shift & 255, to >>> shift & 255));
        return result;
    }

    public static int alpha(int color, float alpha) {
        return color & 0xFFFFFF | Math.round(Mth.clamp(alpha, 0, 1) * 255) << 24;
    }

    public static int scaleAlpha(int color, float factor) {
        return alpha(color, (color >>> 24) / 255F * factor);
    }
}
