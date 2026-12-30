package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/**
 * A limb seen from the end, and a saw going down through it. Long strokes cut, short ones tear. In bone the teeth only
 * bite on the pull, towards the left, and pressing hard jams the blade.
 */
public final class SawProcedure extends Procedure {
    public static final float CX = W / 2F;
    public static final float CY = 104;
    public static final float LIMB = 64;
    public static final float BONE = 22;
    /** Leaning harder than this jams the blade in bone. */
    public static final float HARD = 0.75F;

    /** Height of the cutting edge. */
    public float blade = CY - LIMB - 6;
    /** How hard the medic leans on the saw. */
    public float pressure;
    public float jammed;
    /** Whether the blade went forward in this step. */
    public boolean cutting;
    private float strokeStart;
    private int direction;
    private float harmBefore;

    SawProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(3);
    }

    public boolean inBone() {
        return Math.abs(blade - CY) < BONE;
    }

    /** Half the width of the limb at this height. */
    public static float chord(float y) {
        float d = Math.abs(y - CY) / LIMB;
        return d >= 1 ? 0 : LIMB * Mth.sqrt(1 - d * d);
    }

    @Override
    protected void tick() {
        jammed = Math.max(0, jammed - STEP);
        cutting = false;
        // Pushing down is leaning on the saw: how far the hand is below the blade.
        pressure = holding ? Mth.clamp((handY - blade) / 45, 0, 1) : 0;
        int moving = speedX > 25 ? 1 : speedX < -25 ? -1 : 0;
        if (moving != 0 && moving != direction) {
            boolean inside = holding && direction != 0 && blade > CY - LIMB;
            if (inside && Math.abs(handX - strokeStart) < 45 / eased(1)) { // Too short: it tears instead of cutting.
                harm += 0.05F;
                cue(Cue.TORN, handX, blade);
            }
            direction = moving;
            strokeStart = handX;
        }
        boolean bites = !inBone() || direction < 0;
        if (holding && moving != 0 && jammed <= 0 && Math.abs(handX - CX) < 100) {
            if (inBone() && pressure > (easy() ? 0.9F : HARD)) {
                jammed = 1;
                harm += 0.08F;
                cue(Cue.JAMMED, handX, blade);
            } else if (bites) {
                blade += Math.min(400, Math.abs(speedX)) * pressure * STEP * (inBone() ? 0.05F : 0.12F);
                cutting = pressure > 0.1F;
                if (cutting) cue(Cue.CUT, CX + direction * chord(blade), blade);
            }
        }
        if (blade > CY - BONE) stage(0);
        if (blade > CY + BONE) stage(1);
        if (blade > CY + LIMB) {
            stage(2);
            finish(1 - harm, 1);
        } else if (harm >= 1) {
            fail();
        }
    }

    private void stage(int index) {
        if (marks()[index] >= 0) return;
        mark(index, 1 - (harm - harmBefore) * 1.5F);
        harmBefore = harm;
    }

    @Override
    public boolean committed() {
        return blade > CY - LIMB;
    }

    @Override
    public String objective() {
        return jammed > 0 ? "jammed" : blade < CY - LIMB ? "start" : inBone() ? "bone" : "flesh";
    }

    @Override
    protected String stageName(int stage) {
        return stage == 0 ? "flesh" : stage == 1 ? "bone" : "through";
    }
}
