package com.catastrophic.client;

import com.catastrophic.ModSounds;
import com.catastrophic.client.episode.CrisisView;
import com.catastrophic.client.minigame.MinigameScreen;
import com.catastrophic.crisis.Crisis;
import com.catastrophic.health.Episode;
import com.catastrophic.health.HealthCapability;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Response;
import com.catastrophic.network.Network;
import com.catastrophic.server.Crises;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/**
 * The fight against an episode, played in the world and not on a screen: finds out whose crisis it is, hands the player's
 * moves to its Crisis and to the server, which judges them by itself, and frames the picture. Looking at a friend in
 * trouble plays their episode instead, and looking at one whose heart stands still asks for chest compressions.
 */
public final class EpisodeHud {
    static final KeyMapping RESPOND = new KeyMapping("key.catastrophic.respond", InputConstants.KEY_R, "key.categories.catastrophic");
    private static final Crisis.Senses SENSES = new Crisis.Senses() {
        @Override
        public void sound(SoundEvent sound, float pitch, float volume) {
            ClientEvents.playUi(sound, pitch, volume);
        }

        @Override
        public void flare(Vec3 at) {
            Vfx.flare(at);
        }

        @Override
        public void dissolve(Vec3 at) {
            Vfx.dissolve(at, 0.4F, 0.6F, 26);
        }
    };
    private static final float REACH = 4;
    /** Two pushes a second, the rhythm the server wants. */
    private static final int COMPRESSION_BEAT = 11;
    private static final int[] ARROWS = {InputConstants.KEY_UP, InputConstants.KEY_RIGHT, InputConstants.KEY_DOWN, InputConstants.KEY_LEFT};
    /** Ticks in which the stage opens like an eye. */
    private static final int OPENING = 7;

    @Nullable
    private static Player patient;
    @Nullable
    private static Episode episode;
    @Nullable
    private static Crisis crisis;
    @Nullable
    private static CrisisView<?> picture;
    /** Which crisis of the patient this is. */
    private static int count;
    /** What has not been sent yet, and the vitals all of it was played with. */
    private static final List<Crisis.Moves> MOVES = new ArrayList<>();
    private static Crisis.Vitals vitals;
    private static final Deque<Integer> KEYS = new ArrayDeque<>();
    private static boolean compressing;
    private static int age;
    /** Shown quality, for colours. */
    private static float going;
    private static float pushed;
    private static boolean wasHeld;
    private static float lastYaw;
    private static float lastPitch;

    private EpisodeHud() {}

    private static boolean own() {
        return crisis != null && patient == Minecraft.getInstance().player;
    }

    /** Whether there is a picture below the crosshair. */
    static boolean staged() {
        return !hidden() && (compressing || crisis != null && crisis.hasStage());
    }

    static boolean active() {
        return !hidden() && (episode != null || compressing);
    }

    /** How far the eyes are shut, 0 to 1. */
    static float lids() {
        return own() && !hidden() ? crisis.lids() : 0;
    }

    /** How far the ground tilts, in degrees. */
    static float lean(float partialTick) {
        return own() && !hidden() ? crisis.lean(partialTick) : 0;
    }

    /** Behind the panel or over a patient there is no room for it. It waits there, on the server too. */
    private static boolean hidden() {
        return Minecraft.getInstance().screen instanceof HealthScreen || Minecraft.getInstance().screen instanceof MinigameScreen;
    }

    static void tick(LocalPlayer player, HealthState state) {
        if (hidden() && !state.unconscious) {
            while (RESPOND.consumeClick());
            lastYaw = player.getYRot();
            lastPitch = player.getXRot();
            return;
        }
        Player target = player;
        boolean pushing = false;
        if (state.episode == null && !state.unconscious && Minecraft.getInstance().hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Player other
                && other.distanceToSqr(player) < REACH * REACH) {
            HealthState theirs = HealthCapability.get(other);
            pushing = theirs.needsCompressions();
            if (pushing || theirs.episode != null) target = other;
        }
        HealthState s = HealthCapability.get(target);
        Episode running = pushing ? null : s.episode;
        if (target != patient || running != episode || running != null && s.crises != count || pushing != compressing) begin(player, target, running, pushing);
        int taps = 0;
        while (RESPOND.consumeClick()) taps++;
        if (episode == null && !compressing) return;
        age++;
        if (compressing) {
            compress(target, taps);
            return;
        }
        boolean held = RESPOND.isDown();
        Crisis.Moves moves = new Crisis.Moves(held, wasHeld && !held, taps, Mth.degreesDifference(lastYaw, player.getYRot()), player.getXRot() - lastPitch,
                player.getYRot(), player.getXRot(), (float) player.getDeltaMovement().horizontalDistance(), KEYS.isEmpty() ? -1 : KEYS.poll(),
                episode.response == Response.TRUTH ? player.getEyePosition() : null);
        wasHeld = held;
        if (MOVES.isEmpty()) vitals = Crisis.Vitals.of(s);
        float quality = crisis.tick(moves, vitals);
        // Player.turn takes mouse units, of which a degree has 1 / 0.15. The world rolls less for whoever asked for less motion.
        float force = ClientEvents.cameraMotion() / 0.15F;
        if (own() && force > 0 && Minecraft.getInstance().screen == null) player.turn(crisis.turn() * force, crisis.nod() * force);
        lastYaw = player.getYRot();
        lastPitch = player.getXRot();
        going += (quality - going) * 0.15F;
        MOVES.add(moves);
        if (MOVES.size() < Crises.BATCH) return;
        if (episode.response != Response.EAT) Network.sendMoves(target, count, age == Crises.BATCH, vitals, List.copyOf(MOVES));
        MOVES.clear();
    }

    private static void compress(Player target, int taps) {
        pushed *= 0.75F;
        if (taps == 0) return;
        int phase = age % COMPRESSION_BEAT;
        going = Math.min(phase, COMPRESSION_BEAT - phase) <= 2 ? 1 : -0.6F;
        pushed = 1;
        Network.sendCompression(target);
    }

    private static void begin(LocalPlayer player, Player target, @Nullable Episode running, boolean pushing) {
        if (running != null && target == player) ClientEvents.playUi(ModSounds.ONSET.get(), 1, 0.7F);
        patient = target;
        episode = running;
        count = HealthCapability.get(target).crises;
        crisis = running == null ? null : Crisis.create(running.response, player, count, SENSES);
        picture = running == null ? null : CrisisView.create(running.response, crisis);
        MOVES.clear();
        KEYS.clear();
        compressing = pushing;
        age = 0;
        going = pushed = 0;
        lastYaw = player.getYRot();
        lastPitch = player.getXRot();
        if (running != null && target == player) Memories.mark();
    }

    /** Arrow keys, for the mirror. */
    static void key(int key) {
        if (crisis == null) return;
        for (int i = 0; i < 4; i++) if (ARROWS[i] == key && KEYS.size() < 4) KEYS.add(i);
    }

    static void world(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || crisis == null || minecraft.player == null || HealthCapability.get(minecraft.player).unconscious) return;
        var buffers = minecraft.renderBuffers().bufferSource();
        picture.world(event.getPoseStack(), buffers, event.getCamera().getPosition(), event.getPartialTick());
        buffers.endBatch();
    }

    // --- Picture ---

    static void draw(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || hidden() || minecraft.player == null || patient == null || episode == null && !compressing) return;
        int cx = width / 2;
        float time = age + partialTick;
        boolean helping = patient != minecraft.player;
        HealthState s = HealthCapability.get(patient);
        boolean blackout = HealthCapability.get(minecraft.player).unconscious;
        boolean stage = compressing || crisis.hasStage();
        if (!compressing && !blackout) {
            picture.view(g, time, new CrisisView.View(minecraft.player.getViewYRot(partialTick), minecraft.player.getViewXRot(partialTick), width, height,
                    height / (float) (double) minecraft.options.fov().get()));
        }
        int top = Math.min(height / 2 + 16, height - 62 - Crisis.H);
        int foot = stage ? top + Crisis.H + 4 : height - 66;
        if (stage) stage(g, cx - Crisis.W / 2, top, time, partialTick, compressing ? 1 : s.grip / 100);
        if (!compressing) grip(g, cx, foot, s.grip, time);

        Component feeling = compressing ? Component.translatable(s.arrested ? "episode.catastrophic.no_pulse" : "episode.catastrophic.no_breath") : helping
                ? Component.translatable("episode.catastrophic.helping", patient.getDisplayName()) : episode.feeling();
        float shown = helping || compressing ? 1 : Mth.clamp((110 - time) / 20, 0, 1);
        if (shown > 0.05F) label(g, minecraft, feeling, cx, height / 2 - (blackout ? 27 : 35), Draw.alpha(0xF2E9D8, shown));
        // Learned after a few seconds, so the hint goes away.
        float hint = Mth.clamp((170 - time) / 30, 0, 1);
        Component how = Component.translatable("response.catastrophic." + (compressing ? "compress" : episode.response.name().toLowerCase(Locale.ROOT)), RESPOND.getTranslatedKeyMessage());
        if (hint > 0.05F) label(g, minecraft, how, cx, height / 2 - (blackout ? 14 : 21), Draw.alpha(0xC2CCC6, hint));
    }

    /** The picture in its rim. It opens like an eye, and shakes when things go badly. */
    private static void stage(GuiGraphics g, int x, int y, float time, float partialTick, float grip) {
        boolean failing = !compressing && grip < 0.3F;
        if (failing && ClientEvents.cameraMotion() > 0) x += (int) (time * 0.7F) % 2 * 2 - 1;
        int rim = going < -0.1F ? Draw.mix(0xFF2A3437, Draw.BAD, 0.4F + 0.3F * Mth.sin(time * 0.5F)) : going > 0.35F ? 0xFF4E7A66 : 0xFF3E4B4F;
        Draw.Pixels p = Draw.pixels(g);
        p.add(x - 3, y - 2, Crisis.W + 6, Crisis.H + 4, 0xFF070909);
        p.add(x - 2, y - 3, Crisis.W + 4, Crisis.H + 6, 0xFF070909);
        p.add(x - 2, y - 2, Crisis.W + 4, Crisis.H + 4, rim);
        p.add(x - 2, y - 2, Crisis.W + 4, 1, 0x40FFFFFF);
        p.add(x - 1, y - 1, Crisis.W + 2, Crisis.H + 2, 0xFF070909);
        p.end();
        Draw.pixelated(g, x, y, Crisis.W, Crisis.H, () -> {
            if (compressing) chest(g, time);
            else picture.draw(g, partialTick);
            float shut = 1 - Mth.clamp(time / OPENING, 0, 1);
            if (shut <= 0) return;
            Draw.Pixels lids = Draw.pixels(g);
            for (int i = 0; i < Crisis.W; i += 4) {
                float bow = 1 - Mth.square((i + 2F) / Crisis.W * 2 - 1);
                int cover = Math.round(Crisis.H / 2F * Mth.clamp(shut * 1.4F + (1 - bow) * shut, 0, 1));
                lids.add(i, 0, 4, cover, 0xFF070909);
                lids.add(i, Crisis.H - cover, 4, cover, 0xFF070909);
            }
            lids.end();
        });
    }

    /** Chest compressions: a still heart under the ribs, and the beat it should have. */
    private static void chest(GuiGraphics g, float time) {
        com.catastrophic.client.minigame.Props.sprite(g, "inner_chest", 0, 0);
        com.catastrophic.client.minigame.Props.sprite(g, "inner_heart", 68, 24, 0, 1 - pushed * 0.2F, 0xFFB8A8C0);
        float phase = time % COMPRESSION_BEAT / COMPRESSION_BEAT;
        int gap = 4 + Math.round(16 * phase);
        int color = pushed > 0.1F ? going > 0 ? Draw.GOOD : Draw.BAD : 0xFFE6E3D8;
        Draw.Pixels p = Draw.pixels(g);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 5; i++) p.add(68 + side * (20 + gap + i) - (side < 0 ? 1 : 0), 24 - i, 1, 1 + 2 * i, color);
        }
        for (int i = 0; i < 5; i++) p.add(8 + i * 5, 40 - (pushed > 0.2F ? 1 : 0), 3, 4, i < pushed * 5 ? color : 0xFF35454A);
        p.end();
    }

    private static void label(GuiGraphics g, Minecraft minecraft, Component text, int cx, int y, int color) {
        int w = minecraft.font.width(text);
        int x = cx - w / 2;
        Draw.chamfer(g, x - 4, y - 2, w + 8, 12, 2, Draw.scaleAlpha(0xC0080A0B, (color >>> 24) / 255F), Draw.scaleAlpha(0xC0080A0B, (color >>> 24) / 255F));
        Draw.text(g, text, x, y, color);
    }

    /** Seventeen cells below the picture. No name on it: it empties when things go badly. */
    private static void grip(GuiGraphics g, int cx, int y, float grip, float time) {
        Draw.Pixels p = Draw.pixels(g);
        boolean blink = grip < 25 && (int) (time / 5) % 2 == 0;
        int cells = 17, w = Crisis.W / cells, x = cx - Crisis.W / 2;
        p.add(x - 2, y, Crisis.W + 4, 5, 0xFF070909);
        for (int i = 0; i < cells; i++) {
            boolean full = i < Mth.ceil(grip / 100 * cells);
            int color = full ? blink ? 0xFFFFFFFF : Draw.grade(grip, 75, 15) : 0xFF1D2325;
            p.add(x + i * w, y + 1, w - 1, 3, color, Draw.mix(color, Draw.INK, 0.4F));
        }
        p.end();
    }
}
