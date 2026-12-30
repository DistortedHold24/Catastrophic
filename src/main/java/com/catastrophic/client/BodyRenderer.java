package com.catastrophic.client;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Lobe;
import com.catastrophic.health.Organ;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Draws a player's body as separate Minecraft limbs that can be turned, opened layer by layer and clicked. Works in
 * model units: x to the viewer's right, y down from the top of the head (0) to the soles (32), z towards the viewer.
 */
public final class BodyRenderer {
    public enum Layer { SKIN, MUSCLE, BONES, ORGANS }

    /** A slice of one of the six boxes of a player model. The texture offsets are those of a skin. */
    private record Shape(int u, int v, int outerU, int outerV, float x, float y, int w, int h, int d, int from, int to,
                         float apartX, float apartY) {
        float top() {
            return y + from;
        }

        float bottom() {
            return y + to;
        }
    }

    private static final Shape[] SHAPES = {
            new Shape(0, 0, 32, 0, -4, 0, 8, 8, 8, 0, 8, 0, -1.4F),
            new Shape(16, 16, 16, 32, -4, 8, 8, 12, 4, 0, 7, 0, 0),
            new Shape(16, 16, 16, 32, -4, 8, 8, 12, 4, 7, 12, 0, 1),
            new Shape(32, 48, 48, 48, 4, 8, 4, 12, 4, 0, 6, 1.3F, 0.2F),
            new Shape(32, 48, 48, 48, 4, 8, 4, 12, 4, 6, 12, 1.6F, 1.3F),
            new Shape(40, 16, 40, 32, -8, 8, 4, 12, 4, 0, 6, -1.3F, 0.2F),
            new Shape(40, 16, 40, 32, -8, 8, 4, 12, 4, 6, 12, -1.6F, 1.3F),
            new Shape(16, 48, 0, 48, 0, 20, 4, 12, 4, 0, 5, 0.6F, 2),
            new Shape(16, 48, 0, 48, 0, 20, 4, 12, 4, 5, 9, 0.7F, 3),
            new Shape(16, 48, 0, 48, 0, 20, 4, 12, 4, 9, 12, 0.8F, 4),
            new Shape(0, 16, 0, 32, -4, 20, 4, 12, 4, 0, 5, -0.6F, 2),
            new Shape(0, 16, 0, 32, -4, 20, 4, 12, 4, 5, 9, -0.7F, 3),
            new Shape(0, 16, 0, 32, -4, 20, 4, 12, 4, 9, 12, -0.8F, 4)};

    private static final int SECTION = 0;
    private static final int WOOD = 1;
    private static final int STRAP = 2;
    private static final int BUCKLE = 3;
    private static final int STEEL = 4;
    private static final Vector3f LIGHT = new Vector3f(-0.45F, -0.6F, 0.7F).normalize();

    private static ResourceLocation body(String name) {
        return Draw.texture("body/" + name);
    }

    /** One wound that shows on the skin: how to measure it, and its texture in three levels. */
    public record Overlay(String name, ToDoubleFunction<LimbState> amount) {
        /** 0 for none, otherwise 1 to 3. */
        public int level(double value) {
            return value < 8 ? 0 : value < 35 ? 1 : value < 65 ? 2 : 3;
        }

        public ResourceLocation texture(int level) {
            return body(name + "_" + level);
        }

        public float alpha(double value) {
            return (float) Mth.clamp(0.55 + value / 130, 0, 1);
        }
    }

    public static final Overlay[] OVERLAYS = {
            new Overlay("bruise", limb -> (100 - limb.muscle) * 0.9),
            new Overlay("infection", limb -> limb.infection),
            new Overlay("burn", limb -> limb.burn),
            new Overlay("necrosis", limb -> limb.necrosis * 1.3),
            new Overlay("cuts", limb -> limb.severed ? 0 : 100 - limb.skin - limb.burn * 0.8),
            new Overlay("blood", limb -> limb.bleed * (1 - limb.dressing) * 160)};
    public static final ResourceLocation BANDAGE = body("bandage");
    private static final ResourceLocation MUSCLE = body("muscle");
    private static final ResourceLocation MATERIALS = body("materials");

    private record Face(float[] xs, float[] ys, float z, @Nullable BodyPart part, @Nullable Organ organ, @Nullable Lobe lobe) {}

    private final List<Face> faces = new ArrayList<>();
    private final Matrix3f rotation = new Matrix3f();
    private float originX;
    private float originY;
    private float scale;
    /** The model point drawn at the origin. */
    private float focusY = 17.3F;
    private float time;
    private HealthState state;
    private ResourceLocation skin;
    private boolean slim;
    private boolean apart = true;

    public BodyRenderer place(float x, float y, float scale, float yaw, float pitch) {
        originX = x;
        originY = y;
        this.scale = scale;
        rotation.identity().rotateX(-pitch * Mth.DEG_TO_RAD).rotateY(yaw * Mth.DEG_TO_RAD);
        return this;
    }

    private void prepare(GuiGraphics g, Player player, HealthState state) {
        g.flush();
        faces.clear();
        this.state = state;
        time = player.tickCount + Minecraft.getInstance().getFrameTime();
        if (player instanceof AbstractClientPlayer client) {
            skin = client.getSkinTextureLocation();
            slim = client.getModelName().equals("slim");
        }
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    /** Lets everything drawn later sit in front of the body. */
    private static void finish() {
        RenderSystem.clear(256, Minecraft.ON_OSX);
        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** The whole body, one layer deep. The breath, from 0 to 1, moves the lungs; beat is the phase of the heart. */
    public void draw(GuiGraphics g, Player player, HealthState state, Layer layer, float breath, float beat) {
        prepare(g, player, state);
        if (layer == Layer.ORGANS) {
            organs(g, null, breath, beat);
            ghost(g);
        }
        for (BodyPart part : BodyPart.ALL) part(g, part, layer);
        finish();
    }

    /** One part on its own, centred on the place given, for a close-up. */
    public void drawPart(GuiGraphics g, Player player, HealthState state, BodyPart part, Layer layer) {
        Shape shape = SHAPES[part.ordinal()];
        prepare(g, player, state);
        apart = false;
        focusY = (shape.top() + shape.bottom()) / 2;
        float oldX = originX;
        Vector3f center = rotation.transform(new Vector3f(boxX(shape) + boxWidth(shape) / 2, 0, 0));
        originX -= center.x * scale;
        part(g, part, layer);
        originX = oldX;
        finish();
        focusY = 17.3F;
        apart = true;
    }

    /** The scale at which drawPart fills this much space. */
    public static float fit(BodyPart part, float w, float h) {
        Shape shape = SHAPES[part.ordinal()];
        return Math.min(w / (shape.w + 2), h / (shape.bottom() - shape.top() + 1.5F));
    }

    /** The organs of one cavity, for surgery. */
    public void drawCavity(GuiGraphics g, Player player, HealthState state, BodyPart cavity, float breath, float beat) {
        prepare(g, player, state);
        apart = false;
        focusY = cavity == BodyPart.THORAX ? 11.6F : 17.4F;
        organs(g, cavity, breath, beat);
        finish();
        focusY = 17.3F;
        apart = true;
    }

    // --- Parts ---

    private float boxX(Shape shape) {
        return slim && shape.x == -8 ? -7 : shape.x;
    }

    private float boxWidth(Shape shape) {
        return slim && Math.abs(shape.x + 2) == 6 ? 3 : shape.w;
    }

    private void part(GuiGraphics g, BodyPart part, Layer layer) {
        Shape shape = SHAPES[part.ordinal()];
        LimbState limb = state.limb(part);
        remember(part);
        if (limb.severed) {
            if (limb.prosthesis) prosthesis(g, part, shape);
            else edges(g, part, 0, 0.5F, Draw.alpha(Draw.DIM, 0.35F));
            return;
        }
        float skinWidth = boxWidth(shape);
        if (layer == Layer.SKIN) {
            box(g, skin, part, 0, shape.u, shape.v, skinWidth, 64, complexion(part));
            sections(g, part, shape);
            box(g, skin, part, 0.25F, shape.outerU, shape.outerV, skinWidth, 64, complexion(part));
            wounds(g, part, shape, limb, 0.3F);
        } else if (layer == Layer.MUSCLE) {
            int tint = Draw.mix(0xFF5B3A4C, 0xFFFFFFFF, limb.muscle / 100);
            if (state.bloodCutOff(part)) tint = Draw.mix(tint, 0xFF7C86A8, 0.6F);
            box(g, MUSCLE, part, 0, shape.u, shape.v, shape.w, 64, tint);
            sections(g, part, shape);
            for (Overlay overlay : OVERLAYS) if (!overlay.name.equals("cuts") || limb.skin < 60) overlay(g, part, shape, overlay, limb, 0.05F);
        } else {
            boolean organs = layer == Layer.ORGANS;
            if (!organs) bones(g, part, limb);
            shell(g, part, organs ? 0.07F : 0.1F);
            if (limb.fracture > 0 && !organs) crack(g, part);
        }
        if (layer != Layer.ORGANS) supports(g, part, shape, limb);
    }

    private void bones(GuiGraphics g, BodyPart part, LimbState limb) {
        int tint = Draw.mix(0xFFB9A184, 0xFFFFFFFF, 1 - limb.necrosis / 100);
        if (limb.fracture > 0) tint = Draw.mix(0xFFFF6A55, 0xFFFFC4B4, 0.5F + 0.5F * Mth.sin(time * 0.2F));
        group(g, BodyModel.SKELETON, part, part, 0, null, tint, null, null);
    }

    /**
     * The skeleton as a faint veil over the organs. Its depth goes first, so that only the nearest bone shows at each
     * point and overlapping bones do not add up.
     */
    private void ghost(GuiGraphics g) {
        for (int pass = 0; pass < 2; pass++) {
            RenderSystem.colorMask(pass == 1, pass == 1, pass == 1, pass == 1);
            for (BodyPart part : BodyPart.ALL) {
                if (!state.limb(part).severed) group(g, BodyModel.SKELETON, part, part, 0, null, Draw.alpha(0xCFE6E2, part.isLimb() ? 0.42F : 0.2F), null, null);
            }
        }
    }

    /** Blood loss drains the colour, lack of oxygen turns it blue, a tourniquet does both. */
    private int complexion(BodyPart part) {
        int tint = Draw.mix(0xFFFFFFFF, 0xFFD9DCE0, Mth.clamp((5 - state.blood) / 2.4F, 0, 1));
        tint = Draw.mix(tint, 0xFF9FB0D8, Mth.clamp((88 - state.oxygen) / 45, 0, 0.8F));
        if (state.temperature > 38.5F) tint = Draw.mix(tint, 0xFFFFB9A8, Mth.clamp((state.temperature - 38.5F) / 4, 0, 0.6F));
        return state.bloodCutOff(part) ? Draw.mix(tint, 0xFF8E9AC4, 0.55F) : tint;
    }

    private void wounds(GuiGraphics g, BodyPart part, Shape shape, LimbState limb, float inflate) {
        for (int i = 0; i < OVERLAYS.length; i++) overlay(g, part, shape, OVERLAYS[i], limb, inflate + i * 0.02F);
    }

    private void overlay(GuiGraphics g, BodyPart part, Shape shape, Overlay overlay, LimbState limb, float inflate) {
        double value = overlay.amount.applyAsDouble(limb);
        int level = overlay.level(value);
        if (level > 0) box(g, overlay.texture(level), part, inflate, shape.u, shape.v, shape.w, 64, Draw.alpha(0xFFFFFF, overlay.alpha(value)));
    }

    /** Dressing, splint and tourniquet. */
    private void supports(GuiGraphics g, BodyPart part, Shape shape, LimbState limb) {
        float x = boxX(shape);
        float w = boxWidth(shape);
        float height = shape.bottom() - shape.top();
        if (limb.dressing > 0) {
            float worn = Mth.clamp(0.75F + limb.dressing * 0.25F, 0, 1);
            int tint = Draw.mix(0xFFB59C82, 0xFFFFFFFF, worn * 4 - 3);
            float cover = part == BodyPart.HEAD ? 0.42F : 0.78F;
            band(g, BANDAGE, part, x, w, shape.top() + height * (part == BodyPart.HEAD ? 0.02F : 0.11F), height * cover, shape.d, 0.48F, shape, tint);
        }
        if (limb.splint) {
            for (float side : new float[] {x - 0.75F, x + w + 0.05F}) {
                solid(g, WOOD, part, side, shape.top() + 0.3F, -0.9F, side + 0.7F, shape.bottom() - 0.3F, 0.9F, 0xFFFFFFFF);
            }
            for (float at : new float[] {0.2F, 0.72F}) {
                float y = shape.top() + height * at;
                solid(g, STRAP, part, x - 0.85F, y, -2.6F, x + w + 0.85F, y + 0.55F, 2.6F, 0xFFD8D2C0);
            }
        }
        if (limb.tourniquet) {
            float y = shape.top() + 0.9F;
            solid(g, STRAP, part, x - 0.6F, y, -2.6F, x + w + 0.6F, y + 1.3F, 2.6F, 0xFFFFFFFF);
            solid(g, BUCKLE, part, x + w / 2 - 1.1F, y + 0.25F, 2.6F, x + w / 2 + 1.1F, y + 1.05F, 3.1F, 0xFFFFFFFF);
        }
    }

    private void prosthesis(GuiGraphics g, BodyPart part, Shape shape) {
        float cx = boxX(shape) + boxWidth(shape) / 2;
        boolean foot = part == BodyPart.LEFT_FOOT || part == BodyPart.RIGHT_FOOT;
        if (foot) solid(g, STEEL, part, cx - 1.4F, shape.bottom() - 1.4F, -1.6F, cx + 1.4F, shape.bottom(), 2.4F, 0xFF8F9EA3);
        solid(g, STEEL, part, cx - 0.8F, shape.top(), -0.8F, cx + 0.8F, shape.bottom() - (foot ? 1.4F : 0), 0.8F, 0xFFFFFFFF);
        solid(g, BUCKLE, part, cx - 1.2F, shape.top() + 0.2F, -1.2F, cx + 1.2F, shape.top() + 1, 1.2F, 0xFF9A7A5C);
    }

    /** What a cut through this part looks like, on every end that faces a gap. */
    private void sections(GuiGraphics g, BodyPart part, Shape shape) {
        float x = boxX(shape);
        float w = boxWidth(shape);
        if (shape.from > 0) solid(g, SECTION, part, x + 0.02F, shape.top() - 0.01F, -shape.d / 2F + 0.02F, x + w - 0.02F, shape.top() + 0.02F, shape.d / 2F - 0.02F, 0xFFFFFFFF);
        if (shape.to < shape.h) solid(g, SECTION, part, x + 0.02F, shape.bottom() - 0.02F, -shape.d / 2F + 0.02F, x + w - 0.02F, shape.bottom() + 0.01F, shape.d / 2F - 0.02F, 0xFFFFFFFF);
    }

    private void crack(GuiGraphics g, BodyPart part) {
        Shape shape = SHAPES[part.ordinal()];
        float cx = boxX(shape) + boxWidth(shape) / 2;
        float cy = (shape.top() + shape.bottom()) / 2;
        float[] xs = new float[5];
        float[] ys = new float[5];
        for (int i = 0; i < 5; i++) {
            Vector3f p = project(part, cx - 1.6F + i * 0.8F, cy + (i % 2 == 0 ? -0.45F : 0.45F), shape.d / 2F + 0.2F);
            xs[i] = p.x;
            ys[i] = p.y;
        }
        RenderSystem.disableDepthTest();
        Draw.polyline(g, xs, ys, 5, 2.6F, 0x60FF3A28, 0x60FF3A28);
        Draw.polyline(g, xs, ys, 5, 0.9F, 0xFFFFE2D4, 0xFFFFE2D4);
        RenderSystem.enableDepthTest();
    }

    /** Outlines a part. */
    public void highlight(GuiGraphics g, BodyPart part, float width, int color) {
        edges(g, part, 0.55F, width, color);
    }

    private void edges(GuiGraphics g, BodyPart part, float inflate, float width, int color) {
        Shape shape = SHAPES[part.ordinal()];
        float x = boxX(shape);
        float[] b = {x - inflate, shape.top() - inflate, -shape.d / 2F - inflate, x + boxWidth(shape) + inflate, shape.bottom() + inflate, shape.d / 2F + inflate};
        RenderSystem.disableDepthTest();
        for (int f = 0; f < 6; f++) {
            Vector3f[] corners = corners(part, b, f);
            if (!facing(f)) continue;
            for (int i = 0; i < 4; i++) {
                Vector3f p = corners[i];
                Vector3f q = corners[(i + 1) % 4];
                Draw.line(g, p.x, p.y, q.x, q.y, width, color);
            }
        }
        RenderSystem.enableDepthTest();
    }

    /** Where the middle of a part is on the screen. */
    public float[] center(BodyPart part) {
        Shape shape = SHAPES[part.ordinal()];
        Vector3f p = project(part, boxX(shape) + boxWidth(shape) / 2, (shape.top() + shape.bottom()) / 2, 0);
        return new float[] {p.x, p.y};
    }

    // --- Organs ---

    private void organs(GuiGraphics g, @Nullable BodyPart cavity, float breath, float beat) {
        float squeeze = state.arrested ? 0 : (float) Math.exp(-Math.pow((beat - 0.45F) / 0.1F, 2)) * 0.12F;
        if (state.fibrillation > 0) squeeze = 0.04F * Mth.sin(time * 2.1F);
        for (Organ organ : Organ.ALL) {
            if (cavity != null && organ.cavity != cavity) continue;
            float health = state.organ(organ);
            float grow = organ == Organ.HEART ? -squeeze : organ == Organ.LEFT_LUNG || organ == Organ.RIGHT_LUNG
                    ? breath * 0.09F - state.pneumothorax * 0.004F - (100 - health) * 0.002F : 0;
            if (organ == Organ.SPINE) {
                // The spine spans both cavities, so each half follows the part it lies in.
                if (cavity != BodyPart.ABDOMEN) group(g, BodyModel.ORGANS, organ, BodyPart.THORAX, grow, true, organTint(health), organ, null);
                if (cavity != BodyPart.THORAX) group(g, BodyModel.ORGANS, organ, BodyPart.ABDOMEN, grow, false, organTint(health), organ, null);
            } else {
                group(g, BodyModel.ORGANS, organ, organ.cavity, grow, null, organTint(health), organ, null);
            }
        }
        if (cavity == null && !state.limb(BodyPart.HEAD).severed) {
            for (Lobe lobe : Lobe.ALL) {
                float hurt = Math.max(state.brain.lobe(lobe), 100 - state.brain.integrity);
                int tint = Draw.mix(organTint(100 - hurt * 0.7F), 0xFFE0402E, state.brain.lobe(lobe) / 100 * (0.45F + 0.2F * Mth.sin(time * 0.15F)));
                group(g, BodyModel.ORGANS, lobe, BodyPart.HEAD, 0, null, tint, null, lobe);
            }
        }
    }

    /**
     * One group of a Blockbench model, moved along with the part it lives in.
     * @param grow how much larger than modelled. @param upper only the half above the waist, or below it; null for all
     */
    private void group(GuiGraphics g, BodyModel model, Enum<?> name, BodyPart home, float grow, @Nullable Boolean upper, int tint,
                       @Nullable Organ organ, @Nullable Lobe lobe) {
        BodyModel.Group group = model.group(name);
        Shape shape = SHAPES[home.ordinal()];
        // Slim arms are a pixel narrower, which moves their middle by half of one.
        float shift = slim && Math.abs(shape.x + 2) == 6 ? -0.5F * Math.signum(shape.x) : 0;
        BufferBuilder buffer = begin(model.texture);
        Vector3f center = group.center();
        for (BodyModel.Quad quad : group.quads()) {
            if (upper != null && quad.middleY() < 15 != upper) continue;
            Vector3f[] c = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                Vector3f p = quad.corners()[i];
                c[i] = project(home, p.x + (p.x - center.x) * grow + shift, p.y + (p.y - center.y) * grow, p.z + (p.z - center.z) * grow);
            }
            if ((c[1].x - c[0].x) * (c[2].y - c[0].y) - (c[1].y - c[0].y) * (c[2].x - c[0].x) >= 0) continue; // Turned away.
            put(g, buffer, c, quad.u1(), quad.v1(), quad.u2(), quad.v2(), shade(tint, quad.normal()));
            if (organ != null || lobe != null) faces.add(face(c, null, organ, lobe));
        }
        BufferUploader.drawWithShader(buffer.end());
    }

    private int organTint(float health) {
        if (health <= 0) return 0xFF3A3436;
        int tint = Draw.mix(0xFF6B4456, 0xFFFFFFFF, health / 100);
        return health < 20 ? Draw.mix(tint, 0xFFFF5040, 0.35F + 0.35F * Mth.sin(time * 0.3F)) : tint;
    }

    // --- Boxes ---

    private BufferBuilder begin(ResourceLocation texture) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull(); // Faces turned away are left out by hand.
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        return buffer;
    }

    /** A part wrapped in a texture with the layout of a skin. */
    private void box(GuiGraphics g, ResourceLocation texture, BodyPart part, float inflate, int u, int v, float texWidth, float size, int tint) {
        Shape s = SHAPES[part.ordinal()];
        float x = boxX(s);
        float[] b = {x - inflate, s.top() - inflate, -s.d / 2F - inflate, x + boxWidth(s) + inflate, s.bottom() + inflate, s.d / 2F + inflate};
        wrap(g, texture, part, b, s, s.from, s.to, u, v, texWidth, size, tint);
    }

    /** A strip around a part. */
    private void band(GuiGraphics g, ResourceLocation texture, BodyPart part, float x, float w, float y, float height, int depth, float inflate, Shape s, int tint) {
        float[] b = {x - inflate, y, -depth / 2F - inflate, x + w + inflate, y + height, depth / 2F + inflate};
        wrap(g, texture, part, b, s, y - s.y, y - s.y + height, s.u, s.v, s.w, 64, tint);
    }

    private void wrap(GuiGraphics g, ResourceLocation texture, BodyPart part, float[] b, Shape s, float from, float to, int u, int v, float w, float size, int tint) {
        BufferBuilder buffer = begin(texture);
        float d = s.d;
        // In the order of the faces: left of the picture, right of it, top, bottom, back, front.
        float[][] uv = {{u, v + d + from, u + d, v + d + to}, {u + d + w, v + d + from, u + 2 * d + w, v + d + to},
                {u + d, v, u + d + w, v + d}, {u + d + w, v, u + d + 2 * w, v + d},
                {u + 2 * d + w, v + d + from, u + 2 * d + 2 * w, v + d + to}, {u + d, v + d + from, u + d + w, v + d + to}};
        for (int f = 0; f < 6; f++) {
            if (!facing(f) || f == 2 && s.from > 0 || f == 3 && s.to < s.h) continue;
            put(g, buffer, corners(part, b, f), uv[f][0] / size, uv[f][1] / size, uv[f][2] / size, uv[f][3] / size, shade(tint, f));
        }
        BufferUploader.drawWithShader(buffer.end());
    }

    /** A plain box from the strip of materials. */
    private void solid(GuiGraphics g, int material, BodyPart part, float x1, float y1, float z1, float x2, float y2, float z2, int tint) {
        BufferBuilder buffer = begin(MATERIALS);
        float[] b = {x1, y1, z1, x2, y2, z2};
        for (int f = 0; f < 6; f++) if (facing(f)) put(g, buffer, corners(part, b, f), material / 5F, 0, (material + 1) / 5F, 1, shade(tint, f));
        BufferUploader.drawWithShader(buffer.end());
    }

    /** The body as glass, so that what is inside shows. */
    private void shell(GuiGraphics g, BodyPart part, float alpha) {
        Shape s = SHAPES[part.ordinal()];
        float x = boxX(s);
        float[] b = {x, s.top(), -s.d / 2F, x + boxWidth(s), s.bottom(), s.d / 2F};
        RenderSystem.depthMask(false);
        BufferBuilder buffer = begin(MATERIALS);
        for (int f = 0; f < 6; f++) {
            if (facing(f)) put(g, buffer, corners(part, b, f), 4.4F / 5, 0.3F, 4.6F / 5, 0.4F, Draw.alpha(shade(0xFF7FC4C9, f), alpha));
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.depthMask(true);
        edges(g, part, 0, 0.4F, 0x4A9FD6D8);
    }

    private static final float[][] NORMALS = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};

    private boolean facing(int face) {
        return rotation.transform(new Vector3f(NORMALS[face])).z > 0.01F;
    }

    private int shade(int color, int face) {
        return shade(color, new Vector3f(NORMALS[face]));
    }

    private int shade(int color, Vector3f normal) {
        float light = 0.6F + 0.42F * Math.max(0, rotation.transform(new Vector3f(normal)).dot(LIGHT));
        return Draw.mix(color & 0xFF000000, color, Math.min(1, light));
    }

    /** Corners in the order top left, bottom left, bottom right, top right, as seen from outside. */
    private Vector3f[] corners(BodyPart part, float[] b, int face) {
        float x1 = b[0], y1 = b[1], z1 = b[2], x2 = b[3], y2 = b[4], z2 = b[5];
        return switch (face) {
            case 0 -> quad(part, x1, y1, z1, x1, y2, z1, x1, y2, z2, x1, y1, z2);
            case 1 -> quad(part, x2, y1, z2, x2, y2, z2, x2, y2, z1, x2, y1, z1);
            case 2 -> quad(part, x1, y1, z1, x1, y1, z2, x2, y1, z2, x2, y1, z1);
            case 3 -> quad(part, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1);
            case 4 -> quad(part, x2, y1, z1, x2, y2, z1, x1, y2, z1, x1, y1, z1);
            default -> quad(part, x1, y1, z2, x1, y2, z2, x2, y2, z2, x2, y1, z2);
        };
    }

    private Vector3f[] quad(BodyPart part, float... c) {
        Vector3f[] result = new Vector3f[4];
        for (int i = 0; i < 4; i++) result[i] = project(part, c[i * 3], c[i * 3 + 1], c[i * 3 + 2]);
        return result;
    }

    /** Model point to screen point, including where injuries have moved the part. */
    private Vector3f project(BodyPart part, float x, float y, float z) {
        Shape shape = SHAPES[part.ordinal()];
        LimbState limb = state.limb(part);
        if (limb.fracture > 0 && !limb.splint && part.isLimb()) {
            // A broken bone hangs at an angle from its upper end.
            float angle = (part.ordinal() % 2 == 0 ? 9 : -9) * Mth.DEG_TO_RAD;
            float px = boxX(shape) + boxWidth(shape) / 2;
            float dx = x - px;
            float dy = y - shape.top();
            x = px + dx * Mth.cos(angle) - dy * Mth.sin(angle);
            y = shape.top() + dx * Mth.sin(angle) + dy * Mth.cos(angle);
        }
        for (BodyPart p = part; p != null; p = p.upstream) {
            if (state.limb(p).dislocation <= 0) continue;
            float out = state.limb(p).dislocation / 100;
            x += Math.signum(shape.x + 2) * 1.1F * out;
            y += 0.7F * out;
        }
        if (apart) {
            x += shape.apartX;
            y += shape.apartY;
        }
        Vector3f point = rotation.transform(new Vector3f(x, y - focusY, z));
        return point.set(originX + point.x * scale, originY + point.y * scale, 100 + point.z * scale * 0.5F);
    }

    private static void put(GuiGraphics g, BufferBuilder buffer, Vector3f[] c, float u1, float v1, float u2, float v2, int color) {
        var pose = g.pose().last().pose();
        float[] us = {u1, u1, u2, u2};
        float[] vs = {v1, v2, v2, v1};
        for (int i = 0; i < 4; i++) {
            buffer.vertex(pose, c[i].x, c[i].y, c[i].z).uv(us[i], vs[i]).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).endVertex();
        }
    }

    // --- Picking ---

    private void remember(BodyPart part) {
        Shape s = SHAPES[part.ordinal()];
        float x = boxX(s);
        float[] b = {x - 0.3F, s.top() - 0.3F, -s.d / 2F, x + boxWidth(s) + 0.3F, s.bottom() + 0.3F, s.d / 2F};
        for (int f = 0; f < 6; f++) if (facing(f)) faces.add(face(corners(part, b, f), part, null, null));
    }

    private static Face face(Vector3f[] c, @Nullable BodyPart part, @Nullable Organ organ, @Nullable Lobe lobe) {
        float[] xs = new float[4];
        float[] ys = new float[4];
        float z = 0;
        for (int i = 0; i < 4; i++) {
            xs[i] = c[i].x;
            ys[i] = c[i].y;
            z += c[i].z / 4;
        }
        return new Face(xs, ys, z, part, organ, lobe);
    }

    @Nullable
    public BodyPart pickPart(double x, double y) {
        Face face = pick(x, y, false);
        return face == null ? null : face.part;
    }

    @Nullable
    public Organ pickOrgan(double x, double y) {
        Face face = pick(x, y, true);
        return face == null ? null : face.organ;
    }

    @Nullable
    public Lobe pickLobe(double x, double y) {
        Face face = pick(x, y, true);
        return face == null ? null : face.lobe;
    }

    @Nullable
    private Face pick(double x, double y, boolean organs) {
        Face best = null;
        for (Face face : faces) {
            if ((face.part == null) == organs && (best == null || face.z > best.z) && contains(face, x, y)) best = face;
        }
        return best;
    }

    private static boolean contains(Face face, double x, double y) {
        boolean positive = false;
        boolean negative = false;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            double cross = (face.xs[j] - face.xs[i]) * (y - face.ys[i]) - (face.ys[j] - face.ys[i]) * (x - face.xs[i]);
            positive |= cross > 0;
            negative |= cross < 0;
        }
        return !(positive && negative);
    }
}
