package com.catastrophic.client.minigame;

import com.catastrophic.client.Draw;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** The rendered pictures from tools/prop_art.py and tools/scene_art.py, one pixel per unit, and shapes that several workspaces use. */
public final class Props {
    public static final int WHITE = 0xFFFFFFFF;

    private record Sprite(ResourceLocation texture, float w, float h, float pivotX, float pivotY) {}

    private static final Map<String, Sprite> SPRITES = new HashMap<>();

    private Props() {}

    private static Sprite sprite(String name) {
        if (SPRITES.isEmpty()) {
            try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(new ResourceLocation("catastrophic", "textures/cmi/sprites.json"))) {
                JsonObject all = JsonParser.parseReader(reader).getAsJsonObject();
                for (String each : all.keySet()) {
                    var size = all.getAsJsonArray(each);
                    SPRITES.put(each, new Sprite(Draw.texture("cmi/" + each), size.get(0).getAsFloat(), size.get(1).getAsFloat(), size.get(2).getAsFloat(), size.get(3).getAsFloat()));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return SPRITES.get(name);
    }

    /** A sprite with its working point at x, y. */
    public static void sprite(GuiGraphics g, String name, float x, float y) {
        sprite(g, name, x, y, 0, 1, WHITE);
    }

    /** @param angle in radians, clockwise */
    public static void sprite(GuiGraphics g, String name, float x, float y, float angle, float scale, int tint) {
        Sprite s = sprite(name);
        piece(g, name, x, y, angle, scale, 0, 0, s.w, s.h, tint);
    }

    /** Part of a sprite, cut out in its own units, where it would be if the whole were drawn. */
    public static void piece(GuiGraphics g, String name, float x, float y, float angle, float scale, float cutX, float cutY, float cutW, float cutH, int tint) {
        if (cutW <= 0 || cutH <= 0) return;
        Sprite s = sprite(name);
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        // Always hard pixels, on whole pixels. Smoothing here is what once blurred everything that moved.
        Minecraft.getInstance().getTextureManager().getTexture(s.texture).setFilter(false, false);
        x = Math.round(x);
        y = Math.round(y);
        cutW = Math.round(cutX + cutW) - Math.round(cutX);
        cutH = Math.round(cutY + cutH) - Math.round(cutY);
        cutX = Math.round(cutX);
        cutY = Math.round(cutY);
        RenderSystem.setShaderTexture(0, s.texture);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        Matrix4f m = g.pose().last().pose();
        float sin = Mth.sin(angle) * scale, cos = Mth.cos(angle) * scale;
        for (int i = 0; i < 4; i++) {
            float px = cutX + (i > 1 ? cutW : 0), py = cutY + (i == 1 || i == 2 ? cutH : 0);
            float dx = px - s.pivotX, dy = py - s.pivotY;
            b.vertex(m, x + dx * cos - dy * sin, y + dx * sin + dy * cos, 0).color(tint >> 16 & 255, tint >> 8 & 255, tint & 255, tint >>> 24).uv(px / s.w, py / s.h).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    static void scene(GuiGraphics g, String name) {
        sprite(g, "scene_" + name, 0, 0);
    }

    /** A soft shadow for something that floats above the table. */
    static void shadow(GuiGraphics g, float x, float y, float rx, float ry, float strength) {
        Draw.disc(g, x, y, rx, ry, Draw.alpha(0, strength), 0);
    }

    /** A ring that marks something to work on. It breathes, so that it is found without shouting. */
    static void target(GuiGraphics g, float x, float y, float radius, float time, boolean over) {
        float wave = 0.5F + 0.5F * Mth.sin(time * 4);
        int color = over ? Cmi.GREEN : Cmi.TEXT;
        Draw.arc(g, x, y, radius + 0.5F, 2, 0, Mth.TWO_PI, 0x70000000);
        Draw.arc(g, x, y, radius, 1, 0, Mth.TWO_PI, Draw.alpha(color, over ? 1 : 0.55F + 0.35F * wave));
        for (int i = 0; i < 4; i++) {
            float a = i * Mth.HALF_PI;
            float from = radius + 1.5F + (over ? 0 : wave * 1.5F);
            Draw.line(g, x + Mth.sin(a) * from, y - Mth.cos(a) * from, x + Mth.sin(a) * (from + 2.5F), y - Mth.cos(a) * (from + 2.5F), 0.8F, Draw.alpha(color, 0.9F));
        }
    }

    /** The needle of a painted dial. Value from 0 to 1. */
    static void needle(GuiGraphics g, float cx, float cy, float radius, float value, int color) {
        float a = -2.2F + 4.4F * Mth.clamp(value, 0, 1);
        float sin = Mth.sin(a), cos = Mth.cos(a);
        Draw.line(g, cx - sin * radius * 0.22F + 0.8F, cy + cos * radius * 0.22F + 1.2F, cx + sin * radius * 0.78F + 0.8F, cy - cos * radius * 0.78F + 1.2F, 1.2F, 0x50000000);
        Draw.line(g, cx - sin * radius * 0.22F, cy + cos * radius * 0.22F, cx + sin * radius * 0.78F, cy - cos * radius * 0.78F, 1, color);
        Draw.disc(g, cx, cy, radius * 0.15F, radius * 0.15F, 0xFF56676B, 0xFF1C2427);
        Draw.ellipseArc(g, cx, cy, radius * 0.9F, radius * 0.9F, 1.4F, -1.2F, 0.1F, 0x38FFFFFF);
    }

    /** A push button on a console with a lamp behind its label. */
    static void consoleButton(GuiGraphics g, float x, float y, float w, float h, net.minecraft.network.chat.Component label, boolean over, boolean down, boolean lit, int color) {
        float sink = down ? 1.5F : 0;
        Draw.chamfer(g, x - 1, y + 1, w + 2, h + 2, 4, 0xC0080B0C, 0xC0080B0C);
        int face = lit ? Draw.mix(color, 0xFFFFFFFF, 0.12F) : Draw.mix(0xFF45545A, color, over ? 0.35F : 0.16F);
        Draw.chamfer(g, x, y + sink, w, h - 1, 4, face, Draw.mix(face, 0xFF0C1012, 0.45F));
        Draw.rect(g, x + 2, y + sink, w - 4, 1, Draw.alpha(0xFFFFFF, lit ? 0.5F : 0.22F));
        Draw.rect(g, x + 2, y + sink + h - 3, w - 4, 1, 0x50000000);
        if (over) Draw.chamferEdge(g, x, y + sink, w, h - 1, 4, 1, Draw.mix(color, 0xFFFFFFFF, 0.35F));
        var line = label.getVisualOrderText();
        g.drawString(Minecraft.getInstance().font, line, Math.round(x + (w - Minecraft.getInstance().font.width(line)) / 2F), Math.round(y + h / 2 - 4.5F + sink), lit ? 0xFF14191B : 0xFFE6E3D8, false);
    }

    /** A smooth way through points, a few steps per unit of length. Returns {xs, ys}. */
    static float[][] curve(float... points) {
        int knots = points.length / 2, steps = 14;
        float[] xs = new float[(knots - 1) * steps + 1], ys = new float[xs.length];
        for (int i = 0; i < xs.length; i++) {
            int k = Math.min(i / steps, knots - 2);
            float t = (float) i / steps - k;
            for (int axis = 0; axis < 2; axis++) {
                float b = points[k * 2 + axis], c = points[k * 2 + 2 + axis];
                float a = k > 0 ? points[k * 2 - 2 + axis] : 2 * b - c, d = k + 2 < knots ? points[k * 2 + 4 + axis] : 2 * c - b;
                (axis == 0 ? xs : ys)[i] = Mth.catmullrom(t, a, b, c, d);
            }
        }
        return new float[][] {xs, ys};
    }

    /**
     * A ribbed hose of clear rubber: outline, two tones, a window onto what runs in it.
     *
     * @param flow how far the content has moved, in units
     */
    static void hose(GuiGraphics g, float[][] way, int width, int inside, float flow) {
        float[] xs = way[0], ys = way[1];
        int count = xs.length;
        Draw.polyline(g, shifted(xs, 2), shifted(ys, 2), count, width + 1, 0x48000000, 0x48000000);
        Draw.polyline(g, xs, ys, count, width + 2, 0xFF1D282B, 0xFF1D282B);
        Draw.polyline(g, xs, ys, count, width, 0xFF8FA6A8, 0xFF8FA6A8);
        Draw.polyline(g, xs, ys, count, Math.max(2, width - 4), Draw.mix(inside, 0xFF000000, 0.25F), Draw.mix(inside, 0xFF000000, 0.25F));
        Draw.Pixels p = Draw.pixels(g);
        float along = 0;
        int light = Draw.mix(inside, 0xFFFFFFFF, 0.35F);
        for (int i = 0; i + 1 < count; i++) {
            float dx = xs[i + 1] - xs[i], dy = ys[i + 1] - ys[i], length = Mth.sqrt(dx * dx + dy * dy);
            if (length < 0.01F) continue;
            float nx = -dy / length, ny = dx / length;
            for (float at = 0; at < length; at++, along++) {
                float x = xs[i] + dx * at / length, y = ys[i] + dy * at / length;
                float edge = width / 2F - 0.5F;
                // The side towards the upper left is lit.
                float side = nx + ny < 0 ? 1 : -1;
                boolean rib = Math.round(along) % 5 == 0;
                p.add(x + nx * edge * side, y + ny * edge * side, 1, 1, rib ? 0xFF6D8284 : 0xFFD9E6E5);
                p.add(x - nx * edge * side, y - ny * edge * side, 1, 1, rib ? 0xFF3E4F52 : 0xFF627779);
                if (Math.floorMod(Math.round(along - flow), 11) < 4) p.add(x, y, 1, 1, light);
            }
        }
        p.end();
    }

    /** A thin insulated wire. */
    static void wire(GuiGraphics g, float[][] way, int color) {
        Draw.polyline(g, shifted(way[0], 1), shifted(way[1], 2), way[0].length, 2, 0x40000000, 0x40000000);
        Draw.polyline(g, way[0], way[1], way[0].length, 3, Draw.mix(color, 0xFF000000, 0.55F), Draw.mix(color, 0xFF000000, 0.55F));
        Draw.polyline(g, way[0], way[1], way[0].length, 1, color, color);
    }

    /** The shapes other workspaces draw their lines with. */
    static void tube(GuiGraphics g, float[] xs, float[] ys, int count, float width, int inside) {
        hose(g, new float[][] {java.util.Arrays.copyOf(xs, count), java.util.Arrays.copyOf(ys, count)}, Math.round(width), inside, 0);
    }

    static float[] shifted(float[] values, float by) {
        float[] moved = values.clone();
        for (int i = 0; i < moved.length; i++) moved[i] += by;
        return moved;
    }
}
