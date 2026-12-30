package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/**
 * Lead the roll clockwise around the limb. Cloth comes off it only so fast: whoever hurries gets ahead of it, and what is
 * laid in a hurry sits badly. The roll hangs on the cloth, so it can never be far from where the cloth ends.
 */
public final class WrapProcedure extends Procedure {
    public static final float CX = W / 2F;
    public static final float CY = H / 2F;
    public static final float INNER = 40;
    public static final float OUTER = 88;
    public static final float TRACK = 68;
    /** How far the roll can get ahead of the cloth, and fall behind it, in radians. */
    private static final float AHEAD = 0.75F;
    private static final float BEHIND = -0.4F;
    /** How near the loose end the hand has to be to take hold of it, in radians. */
    private static final float REACH = 0.6F;
    /** Outside the ring by this much, the roll is lost. */
    private static final float LOST = 16;

    public final int turns;
    /** Radians per second at which the cloth still lies flat. */
    public final float limit;
    /** Radians wrapped so far. */
    public float wrapped;
    /** Where the cloth begins, as an angle. */
    public float start;
    /** From the end of the cloth to the roll, in radians. */
    public float lead;
    /** How fast the roll goes round, as a share of what the cloth can follow. */
    public float pace;
    /** The roll is in the hand. */
    public boolean gripped;
    public boolean tearing;
    private boolean begun;
    private float angle;
    private float slackBefore;

    WrapProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        turns = treatment == Treatment.TOURNIQUET ? 3 : delicate() ? 1 : 2;
        limit = eased(delicate() ? 1.3F : treatment == Treatment.TOURNIQUET ? 4.2F : 3);
        stages(turns);
    }

    public boolean delicate() {
        return treatment == Treatment.BRUISE_KIT || treatment == Treatment.BURN_GEL;
    }

    public boolean onTrack() {
        float distance = handDistance(CX, CY);
        return distance > INNER && distance < OUTER;
    }

    /** Where the cloth ends right now, as an angle. */
    public float end() {
        return start + wrapped;
    }

    /** Share of the limb that is covered. */
    public float coverage() {
        return Math.min(1, wrapped / (turns * Mth.TWO_PI));
    }

    private float hand() {
        return (float) Mth.atan2(handY - CY, handX - CX);
    }

    private static float between(float from, float to) {
        return Mth.wrapDegrees((to - from) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
    }

    /** Whether the hand could take the loose end from here. */
    public boolean atEnd() {
        return onTrack() && (!begun || Math.abs(between(end(), hand())) < REACH);
    }

    /** Takes hold as soon as the hand is on the loose end, also when it gets there with the button down. */
    private void grip() {
        if (!atEnd()) return;
        if (!begun) start = hand();
        begun = gripped = true;
        angle = hand();
        lead = Mth.clamp(between(end(), angle), BEHIND, AHEAD);
        cue(Cue.GRIPPED);
    }

    @Override
    protected void release() {
        gripped = false;
    }

    @Override
    protected void tick() {
        tearing = false;
        float speed = 0;
        if (holding && !gripped) grip();
        if (gripped) {
            float now = hand(), turn = between(angle, now), distance = handDistance(CX, CY);
            angle = now;
            speed = Math.abs(turn) / (limit * STEP);
            lead += turn;
            tearing = lead > AHEAD && pace > 1;
            lead = Mth.clamp(lead, BEHIND, AHEAD);
            // The cloth follows the roll, a third faster than is good for it at most.
            float laid = Mth.clamp(lead * 0.12F, wrapped > 0 ? -limit * STEP : 0, limit * STEP * 1.35F);
            wrapped = Math.max(0, wrapped + laid);
            lead -= laid;
            if (pace > 1) harm += STEP * (delicate() ? 0.4F : 0.2F) * Math.min(2, pace - 1);
            if (tearing) harm += STEP * (delicate() ? 0.3F : 0.04F);
            if (!onTrack()) harm += STEP * 0.35F / eased(1);
            if (Math.abs(turn) > 0.003F) cue(tearing ? Cue.TORN : Cue.PULLED);
            if (distance > OUTER + LOST || distance < INNER - LOST) {
                gripped = false;
                harm += 0.06F;
                cue(Cue.SLIPPED);
            }
        }
        if (!gripped) lead *= 0.9F;
        pace += (Math.min(3, speed) - pace) * 0.08F;
        int turn = Math.min(turns, (int) (wrapped / Mth.TWO_PI));
        for (int i = 0; i < turn; i++) {
            if (marks()[i] >= 0) continue;
            mark(i, 1 - (harm - slackBefore));
            slackBefore = harm;
            cue(Cue.PLACED);
        }
        if (turn >= turns) finish(1 - harm, 1);
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        return !begun ? "anchor" : !gripped ? "pick" : pace > 1 ? "slow" : "wrap";
    }

    @Override
    protected String stageName(int stage) {
        return "turn";
    }
}
