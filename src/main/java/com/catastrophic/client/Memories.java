package com.catastrophic.client;

import com.catastrophic.ClientConfig;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Lobe;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.catastrophic.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Small pictures of what the player really saw: one every half minute, and one of every bad moment. A damaged memory
 * pushes them back in front of the eyes. They never leave the graphics card, and are gone when the world is left.
 */
public final class Memories {
    private static final int WIDTH = 480;
    private static final int HEIGHT = 270;
    /** The first half keeps quiet moments, the second half bad ones. */
    private static final int KEPT = 12;
    private static final int EVERY = 600;

    private static final TextureTarget[] pictures = new TextureTarget[KEPT];
    private static final int[] taken = new int[2];
    private static final int[] written = new int[2];
    private static boolean wanted;
    private static boolean bad;
    private static int rest;

    /** The picture in front of the eyes, and how long it has been there and will be. */
    private static int shown = -1;
    private static int age;
    private static int length;
    private static float strength;
    private static float drift;

    private Memories() {}

    /** Something happened that will be remembered. */
    static void mark() {
        if (rest > 0) return;
        wanted = bad = true;
        rest = 60;
    }

    static void clear() {
        for (int i = 0; i < KEPT; i++) {
            if (pictures[i] != null) pictures[i].destroyBuffers();
            pictures[i] = null;
        }
        taken[0] = taken[1] = written[0] = written[1] = 0;
        shown = -1;
    }

    /** From the last frame, after the world and before the interface. */
    static void frame(RenderTarget main) {
        if (!wanted || shown >= 0) return;
        int half = bad ? 1 : 0;
        wanted = bad = false;
        int slot = half * KEPT / 2 + written[half]++ % (KEPT / 2);
        taken[half] = Math.min(KEPT / 2, taken[half] + 1);
        if (pictures[slot] == null) {
            pictures[slot] = new TextureTarget(WIDTH, HEIGHT, false, Minecraft.ON_OSX);
            pictures[slot].setFilterMode(GL11.GL_NEAREST);
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, pictures[slot].frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, WIDTH, HEIGHT, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        main.bindWrite(true);
    }

    private static int pick(RandomSource random) {
        int half = taken[1] > 0 && (taken[0] == 0 || random.nextInt(4) > 0) ? 1 : 0;
        return taken[half] == 0 ? -1 : half * KEPT / 2 + random.nextInt(taken[half]);
    }

    /** Puts a picture before the eyes. */
    public static void flash(int ticks, float amount) {
        RandomSource random = RandomSource.create();
        shown = pick(random);
        if (shown < 0) return;
        age = 0;
        length = ticks;
        strength = amount;
        drift = random.nextFloat() - 0.5F;
        ClientEvents.playUi(ModSounds.FLASH_IN.get(), 0.9F + random.nextFloat() * 0.2F, 0.9F);
    }

    static void tick(LocalPlayer player, HealthState s) {
        if (rest > 0) rest--;
        if (player.tickCount % EVERY == 200 && !s.unconscious && Minecraft.getInstance().screen == null) wanted = true;
        if (shown >= 0) {
            if (++age == length - 8) ClientEvents.playUi(ModSounds.FLASH_OUT.get(), 1, 0.7F);
            if (age % 20 == 8 && ClientConfig.heartbeat()) ClientEvents.playUi(ModSounds.HEARTBEAT.get(), 0.85F, 0.45F);
            if (age >= length) shown = -1;
            return;
        }
        if (s.unconscious) return;
        // How often it comes back per minute: when there was too much to bear, and with a damaged memory at any time.
        float often = s.brain.lobe(Lobe.TEMPORAL) * 0.008F + Math.max(0, s.brain.memoryLoss() - 25) * 0.015F + Math.max(0, s.stress - 50) * 0.015F;
        if (often > 0 && player.getRandom().nextFloat() * 1200 < often) flash(50 + player.getRandom().nextInt(50), 1);
    }

    /** The whole view becomes the memory: it slams in, swims, beats like a heart and sinks away. */
    static void draw(GuiGraphics g, float partialTick, int width, int height) {
        if (shown < 0 || pictures[shown] == null) return;
        float time = age + partialTick;
        float in = Mth.clamp(time / 5, 0, 1), out = Mth.clamp((length - time) / 14, 0, 1);
        float show = Math.min(in, out) * strength;
        float motion = ClientEvents.cameraMotion();
        float beat = Mth.square(Mth.square(Mth.clamp(1 - (time + 12) % 20 / 14, 0, 1)));
        float zoom = 1.04F + (0.45F * Mth.square(1 - in) + 0.0022F * time + 0.05F * beat + 0.25F * Mth.square(1 - out)) * motion;
        float w = width * zoom, h = height * zoom;
        float x = (width - w) / 2 + (drift * time * 0.3F + Mth.sin(time * 0.05F) * 5) * motion, y = (height - h) / 2 + Mth.cos(time * 0.037F) * 4 * motion;
        // Cold at the bottom, with a warm and a blue ghost beside it that never quite fall together.
        quad(g, pictures[shown], x, y, w, h, 0, 1, show, 0.80F, 0.74F, 0.78F);
        float apart = (3 + 5 * beat + 14 * (1 - in) + 10 * (1 - out)) * motion;
        quad(g, pictures[shown], x - apart, y, w, h, 0, 1, show * 0.33F, 1, 0.45F, 0.35F);
        quad(g, pictures[shown], x + apart, y + apart * 0.4F, w, h, 0, 1, show * 0.28F, 0.4F, 0.6F, 1);
        if (time < 4 && !ClientConfig.reducedEffects()) Draw.rect(g, 0, 0, width, height, Draw.alpha(0xFFFFFF, 0.75F * (1 - time / 4) * motion));
        Draw.vignette(g, 0, 0, width, height, 0x000000, show);
        Draw.vignette(g, 0, 0, width, height, 0x5A1010, show * (0.35F + 0.5F * beat));
    }

    private static void quad(GuiGraphics g, TextureTarget picture, float x, float y, float w, float h, float u, float u2, float alpha, float red, float green, float blue) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, picture.getColorTextureId());
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        b.vertex(m, x, y, 0).color(red, green, blue, alpha).uv(u, 1).endVertex(); // Rows of a render target start at the bottom.
        b.vertex(m, x, y + h, 0).color(red, green, blue, alpha).uv(u, 0).endVertex();
        b.vertex(m, x + w, y + h, 0).color(red, green, blue, alpha).uv(u2, 0).endVertex();
        b.vertex(m, x + w, y, 0).color(red, green, blue, alpha).uv(u2, 1).endVertex();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }
}
