package com.catastrophic.client.minigame;

import com.catastrophic.ClientConfig;
import com.catastrophic.ModSounds;
import com.catastrophic.client.BodyRenderer;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.client.Waves;
import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.procedure.Procedure;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/** The picture of one procedure: the place, the equipment, the sounds. It only reads the procedure, it never changes it. */
abstract class Workspace<P extends Procedure> {
    protected static final int W = Procedure.W;
    protected static final int H = Procedure.H;

    /** A drop, a crumb or a spark. */
    private static final class Speck {
        float x, y, vx, vy, life, size;
        int color;
    }

    protected final P p;
    protected final Player patient;
    protected final Waves waves;
    protected final RandomSource random = RandomSource.create();
    /** Seconds the picture has been running. */
    protected float time;
    private final List<Speck> specks = new ArrayList<>();
    private float jolt;
    private float lastSound = -9;

    /** What a workspace gets from the screen around it. */
    record Setting(Player patient, Waves waves) {}

    protected Workspace(P procedure, Setting setting) {
        p = procedure;
        patient = setting.patient;
        waves = setting.waves;
    }

    static Workspace<?> create(Procedure procedure, Setting setting) {
        return switch (procedure.treatment.minigame) {
            case WRAP -> new WrapGame((com.catastrophic.procedure.WrapProcedure) procedure, setting);
            case INJECT -> new InjectGame((com.catastrophic.procedure.InjectProcedure) procedure, setting);
            case REDUCE -> new ReduceGame((com.catastrophic.procedure.ReduceProcedure) procedure, setting);
            case EXTRACT -> new ExtractGame((com.catastrophic.procedure.ExtractProcedure) procedure, setting);
            case SUTURE -> new SutureGame((com.catastrophic.procedure.SutureProcedure) procedure, setting);
            case DEFIBRILLATE -> new DefibrillateGame((com.catastrophic.procedure.DefibrillateProcedure) procedure, setting);
            case TREPAN -> new TrepanGame((com.catastrophic.procedure.TrepanProcedure) procedure, setting);
            case NEUROSTIMULATE -> new NeurostimulateGame((com.catastrophic.procedure.NeurostimulateProcedure) procedure, setting);
            case SURGERY -> new SurgeryGame((com.catastrophic.procedure.SurgeryProcedure) procedure, setting);
            case SAW -> new SawGame((com.catastrophic.procedure.SawProcedure) procedure, setting);
            case SPLINT -> new SplintGame((com.catastrophic.procedure.SplintProcedure) procedure, setting);
            case DRAIN -> new DrainGame((com.catastrophic.procedure.DrainProcedure) procedure, setting);
            case PROSTHESIS -> new ProsthesisGame((com.catastrophic.procedure.ProsthesisProcedure) procedure, setting);
            case EXAMINE -> new ExamineGame((com.catastrophic.procedure.ExamineProcedure) procedure, setting);
            case DIAGNOSE -> new DiagnoseGame((com.catastrophic.procedure.DiagnoseProcedure) procedure, setting);
            case TRANSFUSE -> new TransfuseGame((com.catastrophic.procedure.TransfuseProcedure) procedure, setting);
            case AED -> new AedGame((com.catastrophic.procedure.AedProcedure) procedure, setting);
            case CULTURE -> new CultureGame((com.catastrophic.procedure.CultureProcedure) procedure, setting);
            case INTUBATE -> new IntubateGame((com.catastrophic.procedure.IntubateProcedure) procedure, setting);
            case PERFUSE -> new PerfuseGame((com.catastrophic.procedure.PerfuseProcedure) procedure, setting);
            case NONE -> throw new IllegalArgumentException(procedure.treatment + " has no minigame");
        };
    }

    /** Everything under the cursor. The origin is the corner of the workspace. */
    protected abstract void draw(GuiGraphics g, float seconds);

    /** The instrument at the cursor, if there is one. */
    protected void tool(GuiGraphics g) {}

    /** Whether the cursor is over something to work on. */
    protected boolean target() {
        return false;
    }

    /** How far the work has come, in the terms of this procedure. About 74 by 46 units. */
    protected abstract void progress(GuiGraphics g, float x, float y, float w);

    /** Keys and what they do right now, as pairs of text keys: input.catastrophic.* and the key.* of this procedure. */
    protected abstract String[][] keys();

    /** Sounds and splashes for something that just happened. */
    protected void event(Procedure.Event event) {}

    // --- Tools for the pictures ---

    protected final Component text(String key, Object... arguments) {
        return Procedure.text(p.treatment.minigame, key, arguments);
    }

    protected final boolean calm() {
        return ClientConfig.reducedEffects();
    }

    protected final void spray(float x, float y, int color, int count, float speed) {
        if (calm()) count = (count + 2) / 3;
        for (int i = 0; i < count && specks.size() < 240; i++) {
            Speck speck = new Speck();
            float angle = random.nextFloat() * Mth.TWO_PI;
            float strength = speed * (0.3F + random.nextFloat());
            speck.x = x;
            speck.y = y;
            speck.vx = Mth.cos(angle) * strength;
            speck.vy = Mth.sin(angle) * strength - speed * 0.4F;
            speck.life = 0.5F + random.nextFloat() * 0.5F;
            speck.size = 1 + random.nextInt(2);
            speck.color = color;
            specks.add(speck);
        }
    }

    /** Specks are square: they are the pixels of this picture. */
    protected final void drawSpecks(GuiGraphics g, float seconds) {
        specks.removeIf(speck -> (speck.life -= seconds) <= 0);
        if (specks.isEmpty()) return;
        Draw.Pixels pixels = Draw.pixels(g);
        for (Speck speck : specks) {
            speck.vy += 160 * seconds;
            speck.x += speck.vx * seconds;
            speck.y += speck.vy * seconds;
            int x = Math.round(speck.x), y = Math.round(speck.y);
            pixels.add(x + 1, y + 1, speck.size, speck.size, 0x30000000);
            pixels.add(x, y, speck.size, speck.size, Draw.scaleAlpha(speck.color, Math.min(1, speck.life * 3)));
        }
        pixels.end();
    }

    /** Plays a sound unless one started less than this many seconds ago. */
    protected final void sound(Supplier<SoundEvent> sound, float pitch, float volume, float gap) {
        if (time - lastSound < gap) return;
        lastSound = time;
        ClientEvents.playUi(sound.get(), pitch * (0.95F + random.nextFloat() * 0.1F), volume);
    }

    protected final void click(float pitch) {
        ClientEvents.playUi(ModSounds.CLICK.get(), pitch, 0.5F);
    }

    /** Shakes the picture. */
    protected final void jolt(float strength) {
        jolt = Math.max(jolt, strength * ClientEvents.cameraMotion());
    }

    final float settle(float seconds) {
        return jolt = Math.max(0, jolt - seconds * 14);
    }

    /** The patient feels it. */
    protected final void hurt(float strength) {
        HealthState s = p.patient;
        if (s.unconscious || s.opioidEffect() > 45) return;
        jolt(strength * (0.25F + s.pain / 200));
        sound(strength > 5 ? ModSounds.GROAN : ModSounds.GASP, 1, 0.3F, 1.5F);
    }

    /** Pale or blue skin, laid over a picture of healthy skin. */
    protected final int pallor() {
        HealthState s = p.patient;
        float pale = Mth.clamp((5 - s.blood) / 2.5F, 0, 1) * 0.34F;
        float blue = Mth.clamp((88 - s.oxygen) / 60, 0, 1) * 0.4F;
        return blue > pale ? Draw.alpha(0x5B6EA8, blue) : Draw.alpha(0xC9CFC4, pale);
    }

    /** The real part of the real patient, wounds and all. */
    protected final void drawPart(GuiGraphics g, BodyRenderer renderer, BodyPart part, float x, float y, float w, float h, float yaw) {
        renderer.place(x, y, BodyRenderer.fit(part, w, h), yaw, 8).drawPart(g, patient, p.patient, part, BodyRenderer.Layer.SKIN);
    }

    /** A value in the progress panel: large number, small name. */
    protected static void readout(GuiGraphics g, String value, Component name, float x, float y, float w, int color) {
        Draw.digits(g, value, x + w, y, 1, color);
        Draw.caption(g, name, x, y + 7 - Draw.captionHeight(), Cmi.DIM);
    }
}
