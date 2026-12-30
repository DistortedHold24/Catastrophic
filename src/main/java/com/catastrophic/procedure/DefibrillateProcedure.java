package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/**
 * A manual defibrillator without a manual. First the pads go on the chest: badly placed, the current misses the heart
 * and more of it is needed. It shocks whatever it is told to, also a heart that beats. The right energy grows with the arrhythmia, the machine's own estimate
 * drifts, and a shock during the wave after the spike lands on a heart that is resetting and mostly fails. It can also
 * wait for a beat, for a heart that only runs, and drive one that is too slow. It says nothing about any mistake.
 */
public final class DefibrillateProcedure extends Procedure {
    public static final float DIAL_X = 42;
    public static final float DIAL_Y = 151;
    public static final float DIAL = 20;
    public static final float BUTTON_Y = 121;
    public static final float BUTTON_W = 54;
    public static final float BUTTON_H = 25;
    public static final float CHARGE_X = 124;
    public static final float SHOCK_X = 182;
    public static final float KEYS_X = 76;
    public static final float KEYS_Y = 156;
    public static final float KEY_W = 41;
    public static final float KEY_H = 25;
    /** Seconds it waits for a beat before it gives up. */
    private static final float PATIENCE = 3;

    /** The small keys below the large ones. */
    public enum Key { MODE, SYNC, GAIN, DISARM }

    public final Pads pads = new Pads();
    /** False while the pads are being placed, then the machine fills the view. */
    public boolean connected;
    /** 0 to 1, from the place of the pads. */
    public float contact;
    /** Joules on the dial. */
    public float power = 10;
    public float charge;
    public boolean charging;
    public boolean ready;
    /** Seconds since the shock, negative before it. */
    public float shocked = -1;
    /** Drives the heart instead of resetting it. The dial then sets milliamperes and CHARGE the rate. */
    public boolean pacing;
    /** Waits for a beat before it fires. */
    public boolean sync;
    /** How high the trace is drawn: 1 is normal. */
    public float gain = 1;
    /** Beats a minute of the pacemaker. */
    public int rate = 70;
    /** Seconds the pacemaker has been running, or the armed shock has been waiting for a beat. 0 when neither. */
    public float running;
    public boolean waiting;
    private float held;
    private float result;
    private float given = 1;
    /** The current that this heart begins to follow. */
    private final float threshold = 45 + random.nextFloat() * 40;
    private final float bias = random.nextFloat() * Mth.TWO_PI;

    DefibrillateProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(4);
    }

    private float neededPower() {
        return (40 + patient.fibrillation * 1.5F) / (0.55F + 0.45F * contact);
    }

    /** Resistance between the pads, which tells more about them than their looks. */
    public int ohms() {
        return Math.round(58 + (1 - contact) * 150 + Mth.sin(time * 1.7F) * 2);
    }

    /** Whether every spike of the pacemaker is followed by a beat. */
    public boolean captured() {
        return pacing && running > 0 && !patient.arrested && patient.fibrillation <= 0 && contact > 0.2F && power >= threshold / contact;
    }

    public int keyAtHand() {
        return connected && handIn(KEYS_X, KEYS_Y, KEY_W * 4, KEY_H) ? (int) ((handX - KEYS_X) / KEY_W) : -1;
    }

    /** What the machine thinks is needed. @param error how far it strays, in joules */
    public float estimate(float error) {
        return patient.arrested ? 0 : neededPower() + Mth.sin(time * 0.9F + bias) * error + Mth.sin(time * 2.3F) * error * 0.5F;
    }

    @Override
    protected void tick() {
        if (!connected) {
            pads.move(this);
            return;
        }
        if (shocked >= 0) {
            shocked += STEP;
            if (shocked > 0.7F) finish(result, given);
            return;
        }
        if (pacing) {
            pace();
            if (done()) return;
        } else if (waiting) {
            running += STEP;
            // A heart that only trembles has no beat to wait for.
            if (beat >= 0.4F && beat < 0.45F && patient.fibrillation <= 0 && !patient.arrested) fire();
            else if (running > PATIENCE) {
                waiting = false;
                running = 0;
                cue(Cue.WRONG);
            }
        }
        if (charging) {
            charge = Math.min(power, charge + 75 * STEP);
            if (charge >= power) {
                charging = false;
                ready = true;
                mark(2, 1);
                cue(Cue.READY);
            }
        } else if (ready) {
            charge -= 4 * STEP; // The capacitor leaks.
            if (charge < 8) ready = false;
        }
        if (holding && handDistance(DIAL_X, DIAL_Y) < 34) {
            setPower(10 + (Mth.clamp(handAngle(DIAL_X, DIAL_Y), -135, 135) + 135) / 270 * 190);
        }
    }

    /** Every spike hurts and warms the skin. Some seconds in which the heart follows are enough for it to go on. */
    private void pace() {
        if (running <= 0) return;
        float before = running;
        running += STEP;
        if (Mth.floor(running * rate / 60) != Mth.floor(before * rate / 60)) cue(Cue.SURGE);
        harm = Math.min(0.9F, harm + STEP * power / 200 * 0.03F);
        held = captured() ? held + STEP : 0;
        if (held < 4) return;
        given = Treatment.PACED;
        // Too much current burns, a rate far from a resting one tires the heart.
        finish(Mth.clamp(1.1F - (power - threshold / contact) / eased(90) - Math.abs(rate - 70) / 80F - harm * 0.4F, 0.1F, 1), given);
    }

    private void setPower(float value) {
        float next = Mth.clamp(Math.round(value / 5) * 5, 10, 200);
        if (next == power) return;
        power = next;
        cue(Cue.CLICK);
        if (charging || ready) disarm(); // Turning the dial dumps the charge.
    }

    private void disarm() {
        charging = ready = waiting = false;
        charge = 0;
        running = 0;
    }

    private void push(Key key) {
        cue(Cue.MODE);
        switch (key) {
            case MODE -> {
                disarm();
                pacing = !pacing;
                held = 0;
            }
            case SYNC -> sync = !sync && !pacing;
            case GAIN -> gain = gain == 1 ? 2 : gain == 2 ? 0.5F : 1;
            case DISARM -> disarm();
        }
    }

    @Override
    protected void scroll(int notches) {
        if (connected && shocked < 0) setPower(power + notches * 5);
    }

    @Override
    protected void press() {
        if (!connected) {
            Cue cue = pads.press(this);
            if (cue != null) cue(cue);
            return;
        }
        if (shocked >= 0) return;
        int key = keyAtHand();
        if (key >= 0) {
            push(Key.values()[key]);
        } else if (handIn(CHARGE_X, BUTTON_Y, BUTTON_W, BUTTON_H) && pacing) {
            rate = rate >= 120 ? 40 : rate + 10;
            cue(Cue.CLICK);
        } else if (handIn(CHARGE_X, BUTTON_Y, BUTTON_W, BUTTON_H) && !charging && !ready) {
            charging = true;
            charge = 0;
            cue(Cue.CHARGING);
        } else if (handIn(SHOCK_X, BUTTON_Y, BUTTON_W, BUTTON_H)) {
            confirm();
        }
    }

    @Override
    protected void release() {
        Cue cue = pads.release();
        if (cue != null) cue(cue);
    }

    @Override
    protected void confirm() {
        if (!connected) {
            if (!pads.attached()) return;
            contact = pads.contact(ease);
            mark(0, contact);
            connected = true;
            cue(Cue.READY);
            return;
        }
        if (pacing) {
            running = running > 0 ? 0 : STEP;
            held = 0;
            cue(Cue.MODE);
            return;
        }
        if (!ready || shocked >= 0 || waiting) return;
        waiting = sync;
        running = 0;
        if (!sync) fire();
    }

    private void fire() {
        float closeness = Mth.clamp(1.15F - Math.abs(charge - neededPower()) / eased(60), 0, 1);
        boolean vulnerable = beat > 0.5F && beat < 0.8F;
        // In time with a beat, half of the energy is enough and more of it does not matter much.
        if (sync) closeness = Mth.clamp(1.2F - Math.abs(charge - 85) / eased(110), 0, 1);
        result = contact < 0.15F ? 0 : closeness * (0.3F + 0.7F * contact) * (vulnerable ? 0.25F : 1);
        given = sync ? Treatment.SYNCHRONIZED : 1;
        mark(1, closeness);
        mark(3, vulnerable ? 0.25F : 1);
        disarm();
        shocked = 0;
        cue(Cue.SHOCK, W / 2F, H / 2F);
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        return !connected ? pads.attached() ? "connect" : "pads" : shocked >= 0 ? "wait" : pacing ? running > 0 ? "follow" : "pace" : waiting ? "sync" : ready ? "shock" : charging ? "charging" : "energy";
    }

    @Override
    protected String stageName(int stage) {
        return stage == 0 ? "pads" : stage == 1 ? "energy" : stage == 2 ? "charge" : "timing";
    }
}
