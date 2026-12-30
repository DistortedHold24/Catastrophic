package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/**
 * Drilling into a skull with nothing but feel. The layers are never shown: dust colour, sound and torque tell them
 * apart. Hard bone, soft bone, hard bone, then a few millimetres that are neither bone nor brain. Stop there.
 */
public final class TrepanProcedure extends Procedure {
    /** How much each layer resists. */
    private static final float[] HARDNESS = {0.3F, 1, 0.45F, 1.15F, 0.12F, 0.05F};
    private static final int GAP = 4;
    private static final int BRAIN = 5;

    public float speed = 0.5F;
    public float pressure;
    /** Above 1 the bone dies. */
    public float heat;
    /** Angle of the drill. */
    public float bit;
    /** Depth at which each layer ends. */
    private final float[] ends = new float[5];
    private float depth;

    TrepanProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        float[] thickness = {5, 14 + random.nextFloat() * 12, 8 + random.nextFloat() * 14, 8 + random.nextFloat() * 10, eased(9)};
        float total = 0;
        for (int i = 0; i < ends.length; i++) ends[i] = total += thickness[i];
        stages(2);
    }

    /** What the drill is in. The screen may only show what comes of it: dust, sound, torque. */
    public int layer() {
        for (int i = 0; i < ends.length; i++) if (depth < ends[i]) return i;
        return BRAIN;
    }

    public float hardness() {
        return HARDNESS[layer()];
    }

    public float work() {
        return pressure * speed;
    }

    @Override
    protected void tick() {
        float hardness = hardness();
        pressure = Mth.clamp(pressure + (holding && !second ? 1.4F : -5) * STEP, 0, 1);
        float work = work();
        depth += work * 9 / (0.35F + hardness) * STEP;
        heat = Mth.clamp(heat + (work * hardness * 0.55F - (second ? 0.9F : 0.06F)) * STEP, 0, 1.2F);
        if (heat > 1) harm += STEP * 0.25F; // Bone dies when it is cooked.
        bit = (bit + (0.15F + speed) * 30 * STEP) % Mth.TWO_PI;
        if (layer() == BRAIN) {
            cue(Cue.BURST);
            mark(0, 0);
            finish(Math.max(0, 0.25F - harm), 1);
        }
    }

    @Override
    protected void scroll(int notches) {
        speed = Mth.clamp(speed + notches * 0.1F, 0.1F, 1);
        cue(Cue.CLICK);
    }

    /** Lift the bone out. Too early tears at it, and the drilling goes on. */
    @Override
    protected void confirm() {
        if (layer() == GAP) {
            cue(Cue.SEATED);
            mark(0, 1 - harm);
            mark(1, 1);
            finish(1 - harm, 1);
            return;
        }
        harm += 0.2F;
        cue(Cue.TORN);
        if (harm >= 1) finish(0, 1);
    }

    @Override
    public boolean committed() {
        return depth > 1;
    }

    @Override
    public String objective() {
        return second ? "rinse" : depth > 1 ? "listen" : "drill";
    }

    @Override
    protected String stageName(int stage) {
        return stage == 0 ? "drill" : "lift";
    }
}
