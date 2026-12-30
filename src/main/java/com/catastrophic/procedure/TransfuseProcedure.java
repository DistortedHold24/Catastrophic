package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;

/**
 * Running a cold bag of blood into someone who may not take it well. Fast is dangerous, slow lets the bag spoil, cold
 * blood upsets the heart, the warmer has little power, and bubbles must not reach the arm.
 */
public final class TransfuseProcedure extends Procedure {
    public static final float ROLLER_X = 24;
    public static final float ROLLER_TOP = 100;
    public static final float ROLLER = 52;
    public static final float FRESH_SECONDS = 80;
    /** Blood below this temperature upsets the patient, above the other it cooks. */
    public static final float COOL = 0.35F;
    public static final float HOT = 0.85F;
    /** The line from the bag to the arm. */
    public static final float[][] LINE = {{64, 92}, {64, 134}, {84, 156}, {132, 156}, {176, 156}, {210, 132}};
    private static final float LINE_LENGTH = length();

    public float bag = 1;
    /** How far the roller clamp is open, 0 to 1. */
    public float flow;
    public float warmth = 0.12F;
    /** What is left in the warmer's battery. */
    public float power = 1;
    /** How badly the patient takes it, 0 to 1. */
    public float reaction;
    /** Positions of bubbles along the line, 0 to 1. */
    public final List<float[]> bubbles = new ArrayList<>();
    private final float bias = random.nextFloat() * Mth.TWO_PI;
    private float nextBubble = 4;
    private int quarter;
    private float harmBefore;

    TransfuseProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(4);
    }

    private static float length() {
        float length = 0;
        for (int i = 1; i < LINE.length; i++) length += Mth.sqrt(Mth.square(LINE[i][0] - LINE[i - 1][0]) + Mth.square(LINE[i][1] - LINE[i - 1][1]));
        return length;
    }

    /** A point on the line. */
    public static float[] along(float share) {
        float rest = Mth.clamp(share, 0, 1) * LINE_LENGTH;
        for (int i = 1; i < LINE.length; i++) {
            float dx = LINE[i][0] - LINE[i - 1][0], dy = LINE[i][1] - LINE[i - 1][1];
            float piece = Mth.sqrt(dx * dx + dy * dy);
            if (rest <= piece || i == LINE.length - 1) return new float[] {LINE[i - 1][0] + dx * rest / piece, LINE[i - 1][1] + dy * rest / piece};
            rest -= piece;
        }
        return LINE[0];
    }

    /** The flow this patient bears right now. It wanders, and is never shown. */
    private float bearable() {
        return eased(0.5F) + 0.16F * Mth.sin(time * 0.38F + bias) + Mth.clamp((110 - patient.systolic) / 200, 0, 0.2F);
    }

    public boolean warming() {
        return second && power > 0;
    }

    /** Seconds until the bag is no longer fresh. */
    public float fresh() {
        return Math.max(0, eased(FRESH_SECONDS) - time);
    }

    @Override
    protected void tick() {
        if (holding && Math.abs(handX - ROLLER_X) < 14 && handY > ROLLER_TOP - 14 && handY < ROLLER_TOP + ROLLER + 14) {
            flow = Mth.clamp(1 - (handY - ROLLER_TOP) / ROLLER, 0, 1);
        }
        if (warming()) power = Math.max(0, power - STEP / 15);
        warmth = Mth.clamp(warmth + ((0.12F - warmth) * 0.13F * (0.3F + flow) + (warming() ? 0.32F : 0)) * STEP, 0, 1);

        reaction += (Math.max(0, flow - bearable()) * 0.9F + Math.max(0, COOL - warmth) * flow * 1.3F + Math.max(0, warmth - HOT) * 1.6F - 0.045F) * STEP;
        reaction = Math.max(0, reaction);
        harm += Math.max(0, reaction - 0.6F) * 0.12F * STEP;
        if (reaction >= 1) {
            harm += 0.18F;
            reaction = 0.45F;
            flow = 0;
            cue(Cue.WRONG);
        }
        if (fresh() <= 0) harm += 0.03F * STEP;

        for (int i = bubbles.size() - 1; i >= 0; i--) {
            float[] bubble = bubbles.get(i);
            bubble[0] += (0.05F + 0.26F * flow) * STEP;
            if (bubble[0] < 1) continue;
            bubbles.remove(i);
            harm += 0.12F;
            cue(Cue.BURST, LINE[LINE.length - 1][0], LINE[LINE.length - 1][1]);
        }
        if (flow > 0.05F && (nextBubble -= STEP * (0.5F + flow)) <= 0) {
            nextBubble = 3.5F + random.nextFloat() * 3;
            bubbles.add(new float[] {0});
            cue(Cue.SURGE, LINE[0][0], LINE[0][1]);
        }

        bag = Math.max(0, bag - flow * STEP / 18);
        int reached = Math.min(4, (int) ((1 - bag) * 4 + 0.0001F));
        for (; quarter < reached; quarter++) {
            mark(quarter, 1 - (harm - harmBefore) * 3);
            harmBefore = harm;
            if (quarter < 3) cue(Cue.PLACED, 64, 40);
        }
        if (harm >= 1) fail();
        else if (bag <= 0) finish(1 - harm, 1);
    }

    @Override
    protected void press() {
        for (int i = 0; i < bubbles.size(); i++) {
            float[] at = along(bubbles.get(i)[0]);
            if (handDistance(at[0], at[1]) > eased(11)) continue;
            bubbles.remove(i);
            cue(Cue.CAPTURED);
            return;
        }
    }

    @Override
    protected void scroll(int notches) {
        flow = Mth.clamp(flow + notches * 0.05F, 0, 1);
        cue(Cue.CLICK);
    }

    /** Stop early: what has run in has run in. */
    @Override
    protected void confirm() {
        if (bag < 0.97F) finish(1 - harm, 1 - bag);
    }

    @Override
    public boolean committed() {
        return bag < 0.99F;
    }

    @Override
    public String objective() {
        return flow < 0.03F ? "open" : !bubbles.isEmpty() ? "bubble" : reaction > 0.6F ? "slow" : warmth < COOL ? "warm" : "run";
    }

    @Override
    protected String stageName(int stage) {
        return "quarter";
    }
}
