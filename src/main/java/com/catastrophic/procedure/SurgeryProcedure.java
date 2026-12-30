package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/**
 * An open body that fills with blood. Suck it away to see the torn vessels, then clamp them. They hang on one another:
 * the one nearest to the heart spurts first in every beat and has to be closed first, or the clamp is blown off.
 */
public final class SurgeryProcedure extends Procedure {
    public static final float CX = W / 2F;
    public static final float CY = H / 2F;

    /** Torn vessels in the order the blood reaches them. */
    public final float[][] vessels;
    public final boolean[] clamped;
    /** A clamp in the wrong place, or -1. */
    public int doomed = -1;
    private float doomedFor;
    private float harmBefore;

    SurgeryProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        vessels = new float[3 + (easy() ? 0 : random.nextInt(2))][];
        clamped = new boolean[vessels.length];
        for (int i = 0; i < vessels.length; i++) {
            do {
                vessels[i] = new float[] {CX + (random.nextFloat() - 0.5F) * 130, CY + (random.nextFloat() - 0.5F) * 90};
            } while (tooClose(i));
        }
        stages(vessels.length);
    }

    private boolean tooClose(int index) {
        for (int i = 0; i < index; i++) if (Mth.abs(vessels[i][0] - vessels[index][0]) + Mth.abs(vessels[i][1] - vessels[index][1]) < 34) return true;
        return false;
    }

    /** How hard a vessel spurts right now. Each one lags a little behind the one before it. */
    public float spurt(int index) {
        float late = beat - 0.42F - index * 0.14F;
        late -= Mth.floor(late);
        return late < 0.2F ? Mth.sin(late / 0.2F * Mth.PI) : 0;
    }

    public int open() {
        int open = 0;
        for (boolean each : clamped) if (!each) open++;
        return open;
    }

    @Override
    protected void tick() {
        if (doomed >= 0 && (doomedFor -= STEP) <= 0) {
            clamped[doomed] = false;
            cue(Cue.BURST, vessels[doomed][0], vessels[doomed][1]);
            harm += 0.12F;
            doomed = -1;
        }
        int open = open();
        if (open == 0 && doomed < 0) {
            finish(1 - harm, 1);
            return;
        }
        harm += STEP * 0.006F * open;
        if (harm >= 1) fail();
    }

    @Override
    protected void press() {
        if (second) return;
        for (int i = 0; i < vessels.length; i++) {
            if (clamped[i] || handDistance(vessels[i][0], vessels[i][1]) > eased(7)) continue;
            if (doomed >= 0) return; // One mistake at a time.
            clamped[i] = true;
            cue(Cue.CLAMPED, vessels[i][0], vessels[i][1]);
            for (int before = 0; before < i; before++) {
                if (clamped[before]) continue;
                doomed = i;
                doomedFor = 0.9F;
            }
            if (doomed != i) {
                mark(vessels.length - 1 - open(), 1 - (harm - harmBefore) * 2);
                harmBefore = harm;
            }
            return;
        }
        harm += 0.06F; // Clamped something that was fine.
        cue(Cue.WRONG);
    }

    @Override
    public boolean committed() {
        return true; // The patient is already open.
    }

    @Override
    public String objective() {
        return second ? "suction" : doomed >= 0 ? "blown" : "clamp";
    }

    @Override
    protected String stageName(int stage) {
        return "vessel";
    }
}
