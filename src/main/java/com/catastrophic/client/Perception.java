package com.catastrophic.client;

import com.catastrophic.Catastrophic;
import com.catastrophic.ClientConfig;
import com.catastrophic.client.minigame.MinigameScreen;
import com.catastrophic.health.BrainState;
import com.catastrophic.health.Episode;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Journey;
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
import java.io.IOException;
import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

/**
 * What the player's brain makes of what the eyes send. Turns the state of the body into the strengths of the effects in
 * the shader perception.fsh, and lets them come and go in episodes instead of standing still.
 */
@Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT)
public final class Perception {
    /** The uniforms of the shader that depend on the body. */
    public enum Sense {
        HOLD("Hold", true), TUNNEL("Tunnel", false), BLUR("Blur", false), TWIN("Twin", true), SPLIT("Split", false), DRAIN("Drain", false),
        HUE("Hue", false), WARP("Warp", true), LENS("Lens", true), TILT("Tilt", true), NEGLECT("Neglect", false), BLIND("Blind", false),
        AURA("Aura", true), FLASH("Flash", true), MOSAIC("Mosaic", false), SHATTER("Shatter", true), SNOW("Snow", true), LIDS("Lids", false),
        BEAT("Beat", true),
        // Only on a journey
        MIRROR("Mirror", false), SWIRL("Swirl", true), MELT("Melt", false), DIVE("Dive", true), TILES("Tiles", false), FOLD("Fold", false), ECHO("Echo", false),
        NEON("Neon", false), PRISM("Prism", false), MANDALA("Mandala", false), EYES("Eyes", false),
        // Only on the two deepest
        FACET("Facet", false), DROSTE("Droste", true), FRACTAL("Fractal", true);

        private final String uniform;
        /** Moves or flickers, so the vanilla "distortion effects" accessibility setting scales it. */
        private final boolean restless;

        Sense(String uniform, boolean restless) {
            this.uniform = uniform;
            this.restless = restless;
        }
    }

    private static final Sense[] SENSES = Sense.values();
    /** What any journey can borrow from the others. */
    private static final Sense[] JOURNEY = {Sense.MIRROR, Sense.SWIRL, Sense.MELT, Sense.DIVE, Sense.TILES, Sense.FOLD, Sense.ECHO, Sense.NEON, Sense.PRISM, Sense.MANDALA, Sense.EYES};
    private static final float[] wanted = new float[SENSES.length];
    private static final float[] now = new float[SENSES.length];
    private static final float[] before = new float[SENSES.length];
    /** For the showcase: strengths that replace everything else. */
    @Nullable
    private static float[] forced;

    /** Ticks for which the picture stands still, and until it may do so again. */
    private static int stalled;
    private static int stallRest;
    /** Which half goes missing, and which colour everything turns to, changes slowly. */
    private static float side = -1;
    private static float hue = 0.2F;
    private static float size = 1;
    /** Fades after a blow to the head. */
    private static float dazed;
    private static float beat;

    @Nullable
    private static ShaderInstance shader;
    @Nullable
    private static RenderTarget frame;
    @Nullable
    private static RenderTarget last;
    /** Where a journey is painted, before it is laid over the picture. */
    @Nullable
    private static RenderTarget next;
    /** A journey costs the graphics card a lot for every pixel, so it gets no more of them than this, on any screen. */
    private static final int JOURNEY_PIXELS = 1_000_000;
    /** A blurred picture has no fine lines to lose, and blurring costs the most of all. */
    private static boolean blurred;

    private Perception() {}

    @Mod.EventBusSubscriber(modid = Catastrophic.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Loading {
        @SubscribeEvent
        static void shaders(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), new ResourceLocation(Catastrophic.MOD_ID, "perception"),
                    DefaultVertexFormat.POSITION_TEX), loaded -> shader = loaded);
        }
    }

    /** For the showcase: shows these strengths, given as sense and value in turn. Nothing goes back to normal. */
    public static void force(Object... senses) {
        forced = senses.length == 0 ? null : new float[SENSES.length];
        for (int i = 0; i < senses.length; i += 2) forced[((Sense) senses[i]).ordinal()] = ((Number) senses[i + 1]).floatValue();
    }

    static void daze() {
        dazed = 1;
    }

    /** A current through the own chest: white, then torn. */
    static void jolt() {
        dazed = 1;
        for (Sense sense : new Sense[] {Sense.SHATTER, Sense.FLASH, Sense.SPLIT}) now[sense.ordinal()] = 1;
    }

    static void beat() {
        beat = 1;
    }

    private static void want(Sense sense, float amount) {
        // The strongest cause decides, so that ten small injuries do not add up to a black screen.
        if (Math.abs(amount) > Math.abs(wanted[sense.ordinal()])) wanted[sense.ordinal()] = amount;
    }

    /** Rises and falls over many seconds, spending most of its time low. */
    private static float wave(float time, float period) {
        float w = Mth.sin(time / 20 / period * Mth.TWO_PI) * 0.6F + Mth.sin(time / 20 / period * 2.7F * Mth.TWO_PI + 1) * 0.4F;
        return Mth.clamp((w + 0.35F) / 1.2F, 0, 1);
    }

    static void tick(LocalPlayer player, HealthState s) {
        System.arraycopy(now, 0, before, 0, now.length);
        Arrays.fill(wanted, 0);
        BrainState brain = s.brain;
        RandomSource random = player.getRandom();
        float time = player.tickCount;
        dazed = Math.max(0, dazed - 0.012F);
        beat *= 0.72F;
        if (random.nextInt(900) == 0) {
            side = -side;
            hue = random.nextFloat() - 0.5F;
            size = random.nextBoolean() ? 1 : -0.8F;
        }

        // The whole brain
        float concussion = brain.concussion / 100;
        want(Sense.BLUR, concussion * (0.45F + 0.55F * wave(time, 9)));
        want(Sense.SPLIT, concussion * 0.8F);
        want(Sense.TWIN, Math.max(0, concussion - 0.3F) * 1.4F * wave(time, 14));
        want(Sense.FLASH, Math.max(0, concussion - 0.3F) * 0.5F);
        want(Sense.BLUR, dazed);
        want(Sense.TWIN, dazed * 0.9F);
        want(Sense.SPLIT, dazed);
        want(Sense.TUNNEL, dazed * 0.6F);
        want(Sense.TILT, dazed * 0.3F * Mth.sin(time * 0.12F));
        float loose = brain.delirium / 100;
        want(Sense.WARP, loose * (0.4F + 0.6F * wave(time, 15)));
        want(Sense.LENS, loose * 0.7F * Mth.sin(time * 0.017F));
        want(Sense.HUE, loose * 0.2F * Mth.sin(time * 0.009F));
        want(Sense.MOSAIC, Math.max(0, brain.memoryLoss() - 45) / 110 * wave(time, 26));
        want(Sense.HOLD, brain.axonal / 120);
        want(Sense.BLUR, brain.axonal / 160);
        want(Sense.BLUR, Math.max(s.leftEye, s.rightEye) / 130);
        want(Sense.BLIND, s.blindness());
        want(Sense.TUNNEL, s.blindness() * 1.1F);
        want(Sense.BLUR, Math.max(0, 30 - s.vigor()) / 45 * wave(time, 8));
        want(Sense.LIDS, Math.max(0, 22 - s.vigor()) / 24 * wave(time, 6));
        // Days without sleep: long blinks first, then a world that lags, loses its colours and does not hold still.
        float debt = s.sleepDebt();
        want(Sense.LIDS, debt > 0 ? (0.25F + debt * 0.6F) * Math.max(0, wave(time, 13 - 6 * debt) - 0.55F) / 0.45F : 0);
        want(Sense.BLUR, debt * 0.8F * wave(time, 17));
        want(Sense.HOLD, debt * 0.7F * wave(time, 21));
        want(Sense.DRAIN, debt * 0.6F);
        want(Sense.TWIN, Math.max(0, debt - 0.35F) * wave(time, 19));
        want(Sense.WARP, Math.max(0, debt - 0.5F) * wave(time, 12));
        want(Sense.TUNNEL, Math.max(0, debt - 0.5F) * 0.7F);
        want(Sense.BLUR, s.lungWater / 220);
        want(Sense.FLASH, dazed * dazed);
        want(Sense.HOLD, dazed * 0.8F);
        float pressure = s.intracranialPressure() / 100;
        want(Sense.TUNNEL, Math.max(0, pressure - 0.35F) * 1.1F);
        want(Sense.TWIN, Math.max(0, pressure - 0.4F));
        want(Sense.MOSAIC, Math.max(0, 45 - brain.integrity) / 60);
        want(Sense.DRAIN, Math.max(0, 60 - brain.integrity) / 70);
        want(Sense.SNOW, brain.cte / 260);
        want(Sense.HOLD, brain.cte / 100 * 0.45F * wave(time, 40));
        want(Sense.LENS, brain.cte > 40 ? (brain.cte - 40) / 100 * size * wave(time, 60) : 0);

        // Its regions
        float occipital = injury(brain, Lobe.OCCIPITAL);
        want(Sense.DRAIN, occipital * (0.45F + 0.55F * wave(time, 37)));
        want(Sense.HUE, occipital * hue * wave(time, 23));
        want(Sense.BLIND, occipital * 0.9F);
        float parietal = injury(brain, Lobe.PARIETAL);
        want(Sense.NEGLECT, side * parietal * (0.35F + 0.65F * wave(time, 45)));
        want(Sense.SHATTER, parietal * 0.8F * Math.max(0, wave(time, 31) - 0.4F) / 0.6F);
        want(Sense.LENS, parietal * 0.8F * size * wave(time, 28));
        float temporal = injury(brain, Lobe.TEMPORAL);
        want(Sense.LENS, temporal * 0.7F * size * wave(time, 34));
        want(Sense.HUE, temporal * 0.12F * wave(time, 19));
        float cerebellum = injury(brain, Lobe.CEREBELLUM);
        want(Sense.WARP, cerebellum * 0.35F * wave(time, 11));
        want(Sense.TILT, cerebellum * 0.3F * Mth.sin(time * 0.021F));
        float brainstem = injury(brain, Lobe.BRAINSTEM);
        want(Sense.TWIN, brainstem);
        want(Sense.TUNNEL, brainstem * 0.55F);
        float frontal = injury(brain, Lobe.FRONTAL);
        want(Sense.HOLD, frontal * 0.55F * wave(time, 17));
        want(Sense.BLUR, frontal * 0.3F);

        // The rest of the body
        want(Sense.TUNNEL, Math.max(0, 80 - s.systolic) / 52);
        want(Sense.BLUR, s.hypotension() * 0.5F * wave(time, 7));
        want(Sense.AURA, s.hypertension() * 0.6F * wave(time, 16)); // Sparks in time with the pulse.
        want(Sense.BEAT, s.hypertension() * beat);
        want(Sense.BLUR, s.dry() * 0.45F * wave(time, 12));
        want(Sense.DRAIN, Math.max(0, 85 - s.oxygen) / 45);
        want(Sense.TUNNEL, Math.max(0, 80 - s.oxygen) / 55);
        float high = Math.min(1, s.opioidEffect() / 90);
        want(Sense.HOLD, high * 0.86F);
        want(Sense.WARP, high * 0.4F);
        want(Sense.SPLIT, Math.min(1, s.drug(com.catastrophic.health.Drug.EPINEPHRINE) / 120) * 0.6F);
        want(Sense.WARP, Math.max(0, s.temperature - 39) / 5);
        want(Sense.BLUR, s.toxins / 160);
        want(Sense.HUE, s.toxins > 50 ? (s.toxins - 50) / 400 : 0);
        want(Sense.BEAT, beat * Mth.clamp((s.heartRate - 110) / 80 + s.rush / 100, 0, 1));
        float sleepy = 1 - Mth.clamp((s.consciousness - 22) / 45, 0, 1);
        // Heavy lids fall and are pulled open again.
        want(Sense.LIDS, sleepy * (0.45F + 0.5F * wave(time, 5)));
        if (brain.seizure > 0) {
            want(Sense.SHATTER, 1);
            want(Sense.FLASH, 0.8F);
            want(Sense.HOLD, 0.7F);
            want(Sense.TILT, Mth.sin(time * 0.35F) * 0.25F);
        }
        if (s.trip > 0) journey(s, time);
        if (s.episode != null) episode(s.episode, 1 - s.grip / 100, time);
        // What was lost is not over when the fight is.
        for (Episode each : Episode.ALL) if (s.aftermath(each) > 0.02F) aftermath(each, s.aftermath(each), time);
        want(Sense.LIDS, EpisodeHud.lids());

        stall(random, Math.max(occipital, Math.max(frontal * 0.4F, (brain.cte - 50) / 100)));
        for (int i = 0; i < now.length; i++) now[i] += (wanted[i] - now[i]) * (i == Sense.BEAT.ordinal() ? 0.7F : i == Sense.LIDS.ordinal() ? 0.35F : 0.09F);
    }

    /**
     * Nothing keeps its shape, its place or its colour. Nobody can do anything with it, and it does not last. Depth goes
     * past 1 in late waves, which take in what belongs to other journeys.
     */
    private static void journey(HealthState s, float time) {
        // Fear pushes the pictures back, and what has to be done against it stays readable.
        float depth = s.episode == null ? s.tripDepth() : Math.min(0.25F, s.tripDepth());
        RandomSource luck = s.luck();
        time = time * (0.7F + luck.nextFloat() * 0.6F) + luck.nextInt(9000);
        float d = Math.min(1, depth), more = Mth.clamp((depth - 1) / 0.6F, 0, 1);
        float slow = wave(time, 13), quick = wave(time + 90, 7);
        want(Sense.WARP, d);
        want(Sense.HUE, d * 0.5F * Mth.sin(time * 0.03F));
        want(Sense.SPLIT, d);
        want(Sense.HOLD, d * 0.7F);
        want(Sense.LENS, d * 0.8F * Mth.sin(time * 0.031F));
        want(Sense.TILT, d * (0.3F + more) * Mth.sin(time * 0.022F));
        want(Sense.PRISM, d * (0.35F + 0.65F * slow));
        if (s.journey == Journey.DIMETHYLTRYPTAMINE) { // Clear, bright, and the world a little too small for its owner.
            for (Sense sense : new Sense[] {Sense.WARP, Sense.HUE, Sense.SPLIT, Sense.HOLD, Sense.TILT, Sense.PRISM}) wanted[sense.ordinal()] *= 0.3F;
            wanted[Sense.LENS.ordinal()] = d * -0.5F;
            want(Sense.NEON, d * 0.35F);
            return;
        }
        switch (s.journey) {
            case PSILOCYBIN -> {
                want(Sense.MELT, d * 0.7F);
                want(Sense.NEON, d * 0.45F);
                want(Sense.SWIRL, d * 0.5F);
                want(Sense.ECHO, d * 0.6F * quick);
                want(Sense.EYES, d * 0.5F * slow);
            }
            case LYSERGIDE -> {
                want(Sense.ECHO, d * 0.86F);
                want(Sense.NEON, d * 0.9F);
                want(Sense.MANDALA, d * 0.7F * slow);
                want(Sense.SWIRL, d * 0.6F * quick);
                want(Sense.TILES, d * 0.5F * wave(time, 19));
            }
            case MESCALINE -> {
                want(Sense.TILES, d);
                want(Sense.MANDALA, d * 0.9F);
                want(Sense.NEON, d * 0.7F);
                want(Sense.MIRROR, d * quick);
            }
            case SALVINORIN -> {
                want(Sense.MELT, d);
                want(Sense.TILES, d * 0.8F);
                want(Sense.SHATTER, d * 0.8F);
                want(Sense.TILT, d * 1.4F * Mth.sin(time * 0.025F));
                want(Sense.SWIRL, d);
                want(Sense.TWIN, d);
            }
            case AYAHUASCA -> {
                want(Sense.MIRROR, d);
                want(Sense.EYES, d);
                want(Sense.MELT, d * 0.6F * quick);
                want(Sense.SWIRL, d * 0.6F);
                want(Sense.ECHO, d * 0.75F);
            }
            case IBOGAINE -> {
                want(Sense.DIVE, d);
                want(Sense.ECHO, d * 0.82F);
                want(Sense.EYES, d * slow);
                want(Sense.FOLD, d * 0.8F * quick);
                want(Sense.NEON, d * 0.6F);
            }
            case DRAGONFLY -> {
                want(Sense.FACET, d);
                want(Sense.DROSTE, d * Mth.clamp(wave(time, 21) * 2, 0, 1));
                want(Sense.FRACTAL, d * (0.6F + 0.4F * wave(time + 60, 17)));
                want(Sense.NEON, d);
                want(Sense.PRISM, d);
                want(Sense.ECHO, d * 0.85F);
                want(Sense.EYES, d * 0.7F * quick);
            }
            case YOPO -> {
                want(Sense.FRACTAL, d * (0.7F + 0.3F * slow));
                want(Sense.DROSTE, d * quick);
                want(Sense.MIRROR, d * wave(time + 30, 11));
                want(Sense.EYES, d);
                want(Sense.PRISM, d);
                want(Sense.ECHO, d * 0.8F);
            }
        }
        // Every journey is another one: some of its senses are fainter this time, and a few come along that were not invited.
        for (Sense sense : JOURNEY) wanted[sense.ordinal()] *= 0.6F + luck.nextFloat() * 0.5F;
        for (int i = 0; i < 3; i++) want(JOURNEY[luck.nextInt(JOURNEY.length)], d * (0.35F + luck.nextFloat() * 0.55F) * wave(time + luck.nextInt(400), 8 + luck.nextInt(14)));
        if (more <= 0) return;
        want(Sense.FOLD, more * wave(time + 40, 9));
        want(Sense.MIRROR, more * wave(time, 5));
        want(Sense.DIVE, more * slow);
        want(Sense.MELT, more);
        want(Sense.EYES, more);
        want(Sense.MANDALA, more);
        want(Sense.SWIRL, more);
        want(Sense.ECHO, 0.7F + more * 0.2F);
        want(Sense.SHATTER, more * 0.6F * quick);
        want(Sense.TWIN, more);
        if (s.journey != Journey.DRAGONFLY && s.journey != Journey.YOPO) return;
        // What these two show is too fine for the smear of the others.
        for (Sense sense : new Sense[] {Sense.ECHO, Sense.HOLD, Sense.EYES, Sense.PRISM, Sense.TWIN, Sense.MELT, Sense.MANDALA}) wanted[sense.ordinal()] *= 0.35F;
    }

    /** @param loss how much of the grip is gone, 0 to 1 */
    private static void episode(Episode episode, float loss, float time) {
        switch (episode) {
            case ARTERIAL_SPURT -> want(Sense.DRAIN, loss * 0.7F);
            case PANIC -> {
                want(Sense.TUNNEL, 0.2F + loss * 0.5F);
                want(Sense.LENS, 0.25F * Mth.sin(time * 0.08F));
                want(Sense.SPLIT, loss);
            }
            case DROWNING -> {
                want(Sense.TUNNEL, 0.25F + loss * 0.65F);
                want(Sense.WARP, 0.3F + loss * 0.5F);
                want(Sense.DRAIN, loss * 0.6F);
            }
            case CHOKING, ANAPHYLAXIS -> {
                want(Sense.TUNNEL, 0.15F + loss * 0.6F);
                want(Sense.DRAIN, loss * 0.8F);
            }
            case NAUSEA -> {
                want(Sense.WARP, 0.3F + loss * 0.5F);
                want(Sense.HUE, 0.06F * loss);
            }
            case MIGRAINE -> {
                want(Sense.AURA, 1);
                want(Sense.FLASH, 0.3F);
                want(Sense.BLUR, 0.3F);
            }
            case SEIZURE_AURA -> {
                want(Sense.HUE, 0.35F * Mth.sin(time * 0.03F));
                want(Sense.HOLD, 0.75F);
                want(Sense.LENS, 0.7F * loss);
                want(Sense.FLASH, 0.4F * loss);
            }
            case VERTIGO -> {
                want(Sense.WARP, 0.3F);
                want(Sense.TWIN, loss * 0.8F);
            }
            case FAINTNESS, LOW_SUGAR -> {
                want(Sense.TUNNEL, 0.2F + loss * 0.7F);
                want(Sense.DRAIN, loss * 0.8F);
                want(Sense.FLASH, 0.5F * loss);
            }
            case STROKE -> {
                want(Sense.NEGLECT, side * (0.6F + 0.4F * loss));
                want(Sense.TWIN, 0.6F);
                want(Sense.MOSAIC, loss * 0.6F);
                want(Sense.TILT, 0.25F * loss);
            }
            case ANGINA, PALPITATIONS -> want(Sense.TUNNEL, 0.15F + loss * 0.45F);
            case PHANTOM_PAIN -> want(Sense.SPLIT, 0.8F);
            case DELIRIUM -> {
                want(Sense.WARP, 0.8F);
                want(Sense.HUE, 0.5F * Mth.sin(time * 0.011F));
                want(Sense.LENS, 0.6F * Mth.sin(time * 0.02F));
                want(Sense.HOLD, 0.6F);
            }
            default -> {}
        }
    }

    /** The same senses as during the episode, coming and going, weaker with time. */
    private static void aftermath(Episode episode, float left, float time) {
        float[] so = wanted.clone();
        Arrays.fill(wanted, 0);
        episode(episode, 0.8F, time);
        float now = Math.min(1, left * 1.3F) * (0.55F + 0.45F * wave(time, 13));
        for (int i = 0; i < wanted.length; i++) {
            float felt = wanted[i] * now;
            wanted[i] = Math.abs(felt) > Math.abs(so[i]) ? felt : so[i];
        }
    }

    private static float injury(BrainState brain, Lobe lobe) {
        return Mth.clamp((brain.lobe(lobe) - 8) / 80, 0, 1);
    }

    /** Motion blindness: the world is a row of stills. */
    private static void stall(RandomSource random, float strength) {
        if (stalled > 0) {
            stalled--;
            return;
        }
        if (--stallRest > 0 || strength < 0.15F) return;
        stalled = 4 + random.nextInt(4 + (int) (strength * 16));
        stallRest = 6 + random.nextInt((int) (30 + (1 - Math.min(1, strength)) * 300));
    }

    private static float strength(Sense sense, float partialTick) {
        float value = forced != null ? forced[sense.ordinal()] : Mth.lerp(partialTick, before[sense.ordinal()], now[sense.ordinal()]);
        if (sense == Sense.HOLD && forced == null) value = stalled > 0 ? 1 : trail(value);
        if (sense == Sense.ECHO) value = trail(value);
        float scale = sense.restless ? Minecraft.getInstance().options.screenEffectScale().get().floatValue() * (ClientConfig.reducedEffects() ? 0.4F : 1) : 1;
        return value * scale;
    }

    /** The shader mixes once per frame. This makes a trail last as long at 200 frames a second as at 30. */
    private static float trail(float value) {
        return value <= 0.01F ? 0 : (float) Math.pow(value, Math.min(3, Minecraft.getInstance().getDeltaFrameTime()));
    }

    /** After the hand and before the interface, which stays readable. */
    @SubscribeEvent
    static void beforeGui(RenderGuiEvent.Pre event) {
        Memories.frame(Minecraft.getInstance().getMainRenderTarget());
        if (!swallows()) draw(event.getPartialTick());
    }

    /** On a journey nothing is spared: the interface goes the way of the world. */
    @SubscribeEvent
    static void afterGui(RenderGuiEvent.Post event) {
        if (!swallows() || body(Minecraft.getInstance().screen)) return;
        event.getGuiGraphics().flush();
        draw(event.getPartialTick());
    }

    @SubscribeEvent
    static void afterScreen(ScreenEvent.Render.Post event) {
        if (!swallows() || !body(event.getScreen())) return;
        event.getGuiGraphics().flush();
        draw(event.getPartialTick());
    }

    /** Whether the player is so far gone that the picture bends as a whole. */
    private static boolean swallows() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && HealthCapability.get(player).trip > 0;
    }

    /** What hands and eyes do. The menu, the chat and the settings are not part of the body and stay clear. */
    private static boolean body(@Nullable Screen screen) {
        return screen instanceof HealthScreen || screen instanceof MinigameScreen || screen instanceof ManualScreen || screen instanceof AbstractContainerScreen<?>;
    }

    /** With the interface hidden, the event above never comes. This one is the last of a frame: with a shader pack, particles are drawn after the level. */
    @SubscribeEvent
    static void withoutGui(TickEvent.RenderTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && minecraft.level != null && minecraft.options.hideGui && minecraft.screen == null) draw(event.renderTickTime);
    }

    private static void draw(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (shader == null || minecraft.player == null || minecraft.player.isSpectator() || HealthCapability.get(minecraft.player).unconscious) {
            if (minecraft.player != null && minecraft.options.hideGui && !minecraft.player.isSpectator()) blackout(minecraft.getMainRenderTarget());
            return;
        }
        float strongest = 0, journey = 0;
        for (Sense sense : SENSES) {
            float value = strength(sense, partialTick);
            shader.safeGetUniform(sense.uniform).set(value);
            strongest = Math.max(strongest, Math.abs(value));
            if (sense.ordinal() >= Sense.MIRROR.ordinal()) journey = Math.max(journey, Math.abs(value));
        }
        if (strongest <= 0.004F) {
            if (last != null) release();
            return;
        }
        RenderTarget main = minecraft.getMainRenderTarget();
        float blur = strength(Sense.BLUR, partialTick);
        blurred = blur > (blurred ? 0.1F : 0.3F); // Two limits, because blur comes and goes, and every change needs new canvases.
        float scale = journey > 0.004F || blurred ? Math.min(1, Mth.sqrt((float) JOURNEY_PIXELS / (main.width * main.height))) : 1;
        int width = Math.max(1, Math.round(main.width * scale)), height = Math.max(1, Math.round(main.height * scale));
        if (frame == null || frame.width != width || frame.height != height) {
            RenderTarget seen = last;
            last = canvas(width, height);
            copy(seen == null ? main : seen, last);
            if (seen != null) seen.destroyBuffers();
            if (frame != null) frame.destroyBuffers();
            if (next != null) next.destroyBuffers();
            frame = canvas(width, height);
            next = canvas(width, height);
        }
        copy(main, frame);
        next.bindWrite(true);
        shader.safeGetUniform("Time").set((minecraft.player.tickCount % 72000 + partialTick) / 20);
        shader.safeGetUniform("Seed").set(HealthCapability.get(minecraft.player).luck().nextFloat());
        shader.safeGetUniform("Drift").set(Math.min(3, minecraft.getDeltaFrameTime()));
        shader.safeGetUniform("Aspect").set((float) main.width / main.height);
        shader.setSampler("Frame", frame);
        shader.setSampler("Before", last);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        // The shader's file names the same blending as vanilla's: anything else would leak into the next vanilla shader.
        RenderSystem.setShader(() -> shader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(-1, -1, 0).uv(0, 0).endVertex();
        buffer.vertex(1, -1, 0).uv(1, 0).endVertex();
        buffer.vertex(1, 1, 0).uv(1, 1).endVertex();
        buffer.vertex(-1, 1, 0).uv(0, 1).endVertex();
        BufferUploader.drawWithShader(buffer.end());
        // A small canvas is softer than the picture, so it comes in gently.
        lay(next, main, scale < 1 ? Math.min(1, strongest / 0.25F) : 1);
        RenderTarget painted = next;
        next = last;
        last = painted;
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static RenderTarget canvas(int width, int height) {
        RenderTarget made = new TextureTarget(width, height, false, Minecraft.ON_OSX);
        made.setFilterMode(GL11.GL_LINEAR);
        return made;
    }

    /** Lays one picture over another, whatever their sizes. */
    private static void lay(RenderTarget from, RenderTarget over, float share) {
        if (share >= 1) {
            copy(from, over);
            over.bindWrite(true);
            return;
        }
        over.bindWrite(true);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        VertexSorting sorting = RenderSystem.getVertexSorting();
        RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.setIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, from.getColorTextureId());
        RenderSystem.setShaderColor(1, 1, 1, 1);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.vertex(-1, -1, 0).uv(0, 0).color(1, 1, 1, share).endVertex();
        buffer.vertex(1, -1, 0).uv(1, 0).color(1, 1, 1, share).endVertex();
        buffer.vertex(1, 1, 0).uv(1, 1).color(1, 1, 1, share).endVertex();
        buffer.vertex(-1, 1, 0).uv(0, 1).color(1, 1, 1, share).endVertex();
        BufferUploader.drawWithShader(buffer.end());
        view.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection, sorting);
    }

    /** Without an interface there is no overlay to hide the world from somebody who is out cold. */
    private static void blackout(RenderTarget main) {
        main.bindWrite(true);
        RenderSystem.clearColor(0, 0, 0, 1);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
    }

    private static void copy(RenderTarget from, RenderTarget to) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT, from.width == to.width && from.height == to.height ? GL11.GL_NEAREST : GL11.GL_LINEAR);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    private static void release() {
        if (frame != null) frame.destroyBuffers();
        if (last != null) last.destroyBuffers();
        if (next != null) next.destroyBuffers();
        frame = last = next = null;
    }
}
