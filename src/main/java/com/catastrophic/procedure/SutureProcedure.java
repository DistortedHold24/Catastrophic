package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/** Six stitches: in above the wound, out below it, then hold to pull the thread tight and let go inside the mark. */
public final class SutureProcedure extends Procedure {
    public static final int STITCHES = 6;
    public static final float CY = 88;

    public enum Step { IN, OUT, TIGHTEN }

    /** How far the wound strays from a straight line at each stitch. */
    public final float[] wobble = new float[STITCHES];
    public int stitch;
    public Step at = Step.IN;
    public float tension;
    /** The tension this stitch wants. */
    public float mark;
    private float score;
    private float current;

    SutureProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        for (int i = 0; i < STITCHES; i++) wobble[i] = (random.nextFloat() - 0.5F) * 14;
        stages(STITCHES);
    }

    public static float stitchX(int index) {
        return 34 + index * (W - 84F) / (STITCHES - 1);
    }

    public float targetY() {
        return CY + wobble[stitch] + (at == Step.IN ? -24 : 24);
    }

    /** Half the width of the good range. */
    public float margin() {
        return eased(0.07F);
    }

    /** The mean of all stitches so far. */
    public float neatness() {
        return stitch == 0 ? 1 : score / stitch;
    }

    @Override
    protected void tick() {
        if (at == Step.TIGHTEN && holding) {
            tension += STEP * (0.5F + tension * 0.9F);
            if (tension > 1) tighten(); // The thread cuts through.
        }
    }

    @Override
    protected void press() {
        if (at == Step.TIGHTEN) return;
        float miss = handDistance(stitchX(stitch), targetY());
        if (miss > 16) return;
        current += Mth.clamp(1.25F - miss / eased(9), 0, 1) * 0.25F;
        cue(miss > eased(5) ? Cue.SLIPPED : Cue.PIERCED);
        if (at == Step.IN) {
            at = Step.OUT;
        } else {
            at = Step.TIGHTEN;
            letGo();
            tension = 0;
            mark = 0.45F + random.nextFloat() * 0.4F;
        }
    }

    @Override
    protected void release() {
        if (at == Step.TIGHTEN && tension > 0) tighten();
    }

    private void tighten() {
        float off = Math.abs(tension - mark);
        float neat = current + (off < margin() ? 0.5F : Math.max(0, 0.45F - off));
        cue(off > eased(0.2F) ? Cue.TORN : Cue.PULLED, stitchX(stitch), CY + wobble[stitch]);
        score += neat;
        mark(stitch, neat);
        current = 0;
        tension = 0;
        letGo();
        at = Step.IN;
        if (++stitch >= STITCHES) finish(score / STITCHES, 1);
    }

    @Override
    public boolean committed() {
        return stitch > 0 || at != Step.IN;
    }

    @Override
    public String objective() {
        return at == Step.IN ? "in" : at == Step.OUT ? "out" : "tighten";
    }

    @Override
    protected String stageName(int stage) {
        return "stitch";
    }
}
