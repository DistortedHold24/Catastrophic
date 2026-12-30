package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/**
 * Lay the stimulator's wave over the patient's healthy rhythm and hold it there. Every knob moves two properties of the
 * wave at once, none is labelled, and a damaged brain pushes the knobs around.
 */
public final class NeurostimulateProcedure extends Procedure {
    public static final float HOLD_SECONDS = 2.5F;
    public static final float KNOB_Y = 158;
    private static final float KNOB_REACH = 21;

    public final float batterySeconds;
    public final float[] wanted = new float[4];
    public final float[] knobs = new float[4];
    public int grabbed = -1;
    public float locked;
    public float battery;
    private final int shift = 1 + random.nextInt(3);

    NeurostimulateProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        for (int i = 0; i < 4; i++) {
            wanted[i] = 0.1F + random.nextFloat() * 0.8F;
            knobs[i] = random.nextFloat();
        }
        battery = batterySeconds = eased(100);
        stages(2);
    }

    public static float knobX(int index) {
        return 41 + index * 54;
    }

    /** The wave at a position from 0 to 1 for a set of knobs. */
    public float wave(float[] k, float at) {
        float slowHeight = 0.25F + 0.75F * mixed(k, 0);
        float slowRate = 1 + 2.2F * mixed(k, 1);
        float phase = mixed(k, 2) * Mth.PI * 1.5F;
        float fastHeight = 0.6F * mixed(k, 3);
        return slowHeight * Mth.sin(at * slowRate * Mth.TWO_PI + phase) + fastHeight * Mth.sin(at * 7 * Mth.TWO_PI + phase * 2);
    }

    private float mixed(float[] k, int property) {
        return k[property] * 0.7F + k[(property + shift) % 4] * 0.3F;
    }

    public float coherence() {
        float difference = 0;
        float size = 0;
        for (int i = 0; i < 64; i++) {
            float target = wave(wanted, i / 64F);
            difference += Math.abs(target - wave(knobs, i / 64F));
            size += Math.abs(target);
        }
        return Mth.clamp(1 - difference / Math.max(size, 8) * 0.7F, 0, 1);
    }

    /** The coherence that counts as a match. */
    public float needed() {
        return easy() ? 0.8F : 0.88F;
    }

    /** What the match is worth as treatment. A poor match drives the brain the wrong way. */
    private float worth() {
        return Mth.clamp((coherence() - 0.35F) / 0.55F, 0, 1);
    }

    @Override
    protected void tick() {
        battery -= STEP;
        float unrest = 0.012F + (100 - patient.brain.integrity) * 0.0006F;
        for (int i = 0; i < 4; i++) {
            if (i != grabbed) knobs[i] = Mth.clamp(knobs[i] + Mth.sin(time * (0.5F + i * 0.23F) + i * 2) * unrest * STEP, 0, 1);
        }
        if (grabbed >= 0) knobs[grabbed] = Mth.clamp(knobs[grabbed] - speedY * STEP / 130, 0, 1);
        locked = coherence() > needed() ? locked + STEP : Math.max(0, locked - STEP * 2);
        if (locked >= HOLD_SECONDS || battery <= 0) end();
    }

    private void end() {
        mark(0, worth());
        mark(1, locked / HOLD_SECONDS);
        finish(worth(), 1);
    }

    /** The knob under the hand, or -1. */
    public int knobAtHand() {
        for (int i = 0; i < 4; i++) if (handDistance(knobX(i), KNOB_Y) < KNOB_REACH) return i;
        return -1;
    }

    @Override
    protected void press() {
        grabbed = knobAtHand();
    }

    @Override
    protected void release() {
        grabbed = -1;
    }

    @Override
    protected void scroll(int notches) {
        int knob = knobAtHand();
        if (knob < 0) return;
        knobs[knob] = Mth.clamp(knobs[knob] + notches * 0.02F, 0, 1);
        cue(Cue.CLICK);
    }

    @Override
    protected void confirm() {
        end();
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        return locked > 0 ? "hold" : "tune";
    }

    @Override
    protected String stageName(int stage) {
        return stage == 0 ? "tune" : "hold";
    }
}
