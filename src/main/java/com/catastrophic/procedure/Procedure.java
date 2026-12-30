package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Minigame;
import com.catastrophic.health.Treatment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * The rules of one minigame, without pictures. The client plays it to draw it, the server plays it again from the same
 * seed and the same hand movements and trusts only its own result. So a step may depend on nothing but its input, the
 * seed, and the patient, which the server hands out. Sines come from Mth, whose table is the same everywhere.
 *
 * <p>Positions are in units of the workspace, W by H. Public fields are for the screen to read.
 */
public abstract class Procedure {
    public static final int W = 244;
    public static final int H = 190;
    /** Seconds per step. */
    public static final float STEP = 1 / 60F;

    /** One step of the medic's hand. The position travels in 64ths of a unit. */
    public record Input(short x, short y, byte buttons, byte wheel) {
        private static final int MAIN = 1;
        private static final int SECOND = 2;
        private static final int CONFIRM = 4;

        public static Input of(float x, float y, boolean main, boolean second, boolean confirm, int wheel) {
            return new Input((short) Math.round(Mth.clamp(x, -200, 440) * 64), (short) Math.round(Mth.clamp(y, -200, 440) * 64),
                    (byte) ((main ? MAIN : 0) | (second ? SECOND : 0) | (confirm ? CONFIRM : 0)), (byte) Mth.clamp(wheel, -8, 8));
        }
    }

    /** Something sudden that wants a sound or a splash. */
    public enum Cue { PLACED, WRONG, SLIPPED, PIERCED, PULLED, TORN, SEATED, KNOCKED, GRIPPED, DROPPED, CUT, JAMMED, CLAMPED, BURST, CLICK, CHARGING, READY, SHOCK, BEAT, CAPTURED, SURGE,
        PEEL, DRAWN, BUBBLE, MODE,
        SAY_ATTACH, SAY_ANALYZING, SAY_SHOCKABLE, SAY_NOT_SHOCKABLE, SAY_CHARGING, SAY_CLEAR, SAY_PRESS, SAY_DELIVERED, SAY_CPR, SAY_CHECK }

    public record Event(Cue cue, float x, float y) {}

    public final Treatment treatment;
    public final BodyPart part;
    /** How wide the margins are: 1 is normal. The server works it out from its difficulty and from how fit the medic is. */
    public final float ease;
    protected final RandomSource random;
    /** The patient as the server last described them. Replaced while the procedure runs. */
    public HealthState patient;
    /** Millilitres in the vial the medic brought, for treatments that are measured. Set by the server. */
    public float supply = Treatment.SYRINGE;

    public float handX = W / 2F;
    public float handY = H - 20;
    /** Units per second. */
    public float speedX;
    public float speedY;
    public boolean holding;
    public boolean second;
    /** Seconds since the start. */
    public float time;
    /** Harm done by clumsiness, 0 to 1. */
    public float harm;
    /** Phase of the heart, laid out as in Waves: the spike at 0.4, the wave after it around 0.65. */
    public float beat;
    public final List<Event> events = new ArrayList<>();

    private boolean started;
    private boolean mainDown;
    private boolean secondDown;
    private boolean confirmDown;
    private float[] marks = {-1};
    private boolean done;
    private boolean failed;
    private float quality;
    private float dose;

    protected Procedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        this.treatment = treatment;
        this.part = part;
        this.patient = patient;
        this.ease = ease;
        random = RandomSource.create(seed);
    }

    public static Procedure create(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        return switch (treatment.minigame) {
            case WRAP -> new WrapProcedure(treatment, part, seed, patient, ease);
            case INJECT -> new InjectProcedure(treatment, part, seed, patient, ease);
            case REDUCE -> new ReduceProcedure(treatment, part, seed, patient, ease);
            case EXTRACT -> new ExtractProcedure(treatment, part, seed, patient, ease);
            case SUTURE -> new SutureProcedure(treatment, part, seed, patient, ease);
            case DEFIBRILLATE -> new DefibrillateProcedure(treatment, part, seed, patient, ease);
            case TREPAN -> new TrepanProcedure(treatment, part, seed, patient, ease);
            case NEUROSTIMULATE -> new NeurostimulateProcedure(treatment, part, seed, patient, ease);
            case SURGERY -> new SurgeryProcedure(treatment, part, seed, patient, ease);
            case SAW -> new SawProcedure(treatment, part, seed, patient, ease);
            case SPLINT -> new SplintProcedure(treatment, part, seed, patient, ease);
            case DRAIN -> new DrainProcedure(treatment, part, seed, patient, ease);
            case PROSTHESIS -> new ProsthesisProcedure(treatment, part, seed, patient, ease);
            case EXAMINE -> new ExamineProcedure(treatment, part, seed, patient, ease);
            case DIAGNOSE -> new DiagnoseProcedure(treatment, part, seed, patient, ease);
            case TRANSFUSE -> new TransfuseProcedure(treatment, part, seed, patient, ease);
            case AED -> new AedProcedure(treatment, part, seed, patient, ease);
            case CULTURE -> new CultureProcedure(treatment, part, seed, patient, ease);
            case INTUBATE -> new IntubateProcedure(treatment, part, seed, patient, ease);
            case PERFUSE -> new PerfuseProcedure(treatment, part, seed, patient, ease);
            case NONE -> throw new IllegalArgumentException(treatment + " has no minigame");
        };
    }

    public final void step(Input input) {
        if (done) return;
        float x = input.x / 64F;
        float y = input.y / 64F;
        speedX = started ? (x - handX) / STEP : 0;
        speedY = started ? (y - handY) / STEP : 0;
        started = true;
        handX = x;
        handY = y;
        time += STEP;
        float before = beat;
        beat += patient.arrested ? 0 : patient.heartRate / 60 * STEP;
        if (before < 0.4F && beat >= 0.4F) cue(Cue.BEAT);
        beat -= Mth.floor(beat);

        boolean main = (input.buttons & Input.MAIN) != 0;
        boolean other = (input.buttons & Input.SECOND) != 0;
        boolean confirm = (input.buttons & Input.CONFIRM) != 0;
        boolean pressed = main && !mainDown, released = !main && mainDown;
        boolean otherPressed = other && !secondDown, otherReleased = !other && secondDown;
        boolean confirmed = confirm && !confirmDown;
        mainDown = main;
        secondDown = other;
        confirmDown = confirm;
        if (pressed) {
            holding = true;
            press();
        }
        if (!done && released) {
            release();
            holding = false;
        }
        if (!done && otherPressed) {
            second = true;
            pressSecond();
        }
        if (!done && otherReleased) {
            second = false;
            releaseSecond();
        }
        if (!done && input.wheel != 0) scroll(input.wheel);
        if (!done && confirmed) confirm();
        if (!done) tick();
    }

    protected abstract void tick();

    protected void press() {}

    protected void release() {}

    protected void pressSecond() {}

    protected void releaseSecond() {}

    protected void scroll(int notches) {}

    /** Space or Enter: the medic decides that they are done. */
    protected void confirm() {}

    /** True once walking away would leave the patient worse off than before. */
    public abstract boolean committed();

    /** The step the medic is at, as the last part of a text key. */
    public abstract String objective();

    /** The name of a stage, as the last part of a text key. Text may use the number of the stage as %s. */
    protected abstract String stageName(int stage);

    // --- Outcome ---

    protected final void stages(int count) {
        marks = new float[count];
        Arrays.fill(marks, -1);
    }

    protected final void mark(int stage, float value) {
        marks[stage] = Mth.clamp(value, 0, 1);
    }

    /** How well each stage went, 0 to 1. Negative for stages that have not been done. */
    public final float[] marks() {
        return marks;
    }

    public final Component stageLabel(int stage) {
        return text(treatment.minigame, "stage." + stageName(stage), stage + 1);
    }

    public final Component objectiveLabel() {
        return text(treatment.minigame, "do." + objective());
    }

    public static Component text(Minigame game, String key, Object... arguments) {
        return Component.translatable("procedure.catastrophic." + game.name().toLowerCase(Locale.ROOT) + "." + key, arguments);
    }

    protected final void finish(float quality, float dose) {
        done = true;
        this.quality = Mth.clamp(quality, 0, 1);
        this.dose = Mth.clamp(dose, 0, treatment.measured() ? Treatment.SYRINGE : 1);
    }

    /** Too much harm: it ends as if the medic had walked away. */
    protected final void fail() {
        done = true;
        failed = true;
    }

    public final boolean done() {
        return done;
    }

    public final boolean failed() {
        return failed;
    }

    public final float quality() {
        return quality;
    }

    public final float dose() {
        return dose;
    }

    /** Whether the medic was part of the circuit when the shock went off. */
    public boolean hitMedic() {
        return false;
    }

    /** Whether the equipment keeps the patient's blood moving at this moment. */
    public boolean carries() {
        return false;
    }

    /** What an examination found. Empty for everything else. @param self whether the medic lay under their own probe */
    public List<Component> findings(boolean self) {
        return List.of();
    }

    // --- Tools ---

    protected final void cue(Cue cue, float x, float y) {
        // The server never reads them, so they must not pile up there.
        if (events.size() < 64) events.add(new Event(cue, x, y));
    }

    protected final void cue(Cue cue) {
        cue(cue, handX, handY);
    }

    /** Pulling or pushing needs a new press. */
    protected final void letGo() {
        holding = false;
    }

    /** Fits a margin to the difficulty and the medic. */
    protected final float eased(float margin) {
        return margin * ease;
    }

    protected final boolean easy() {
        return ease > 1.2F;
    }

    protected final float handDistance(float x, float y) {
        return Mth.sqrt((handX - x) * (handX - x) + (handY - y) * (handY - y));
    }

    protected final boolean handIn(float x, float y, float w, float h) {
        return handX >= x && handX < x + w && handY >= y && handY < y + h;
    }

    /** The hand as an angle around a point in degrees, clockwise, 0 pointing up. */
    protected final float handAngle(float x, float y) {
        return (float) Mth.atan2(handX - x, y - handY) * Mth.RAD_TO_DEG;
    }
}
