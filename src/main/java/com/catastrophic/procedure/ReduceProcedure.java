package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/** Swing with the button held and hit the loose bone back into its socket. Direction and speed of the swing count. */
public final class ReduceProcedure extends Procedure {
    public static final float CX = W / 2F;
    public static final float CY = H / 2F;
    /** A slower swing does nothing. */
    public static final float FAST = 260;

    /** From the socket to the head of the bone. */
    public float boneX;
    public float boneY;
    public int hits;
    /** Seconds until the next hit counts. */
    public float rest;
    public float hitX;
    public float hitY;
    private final float start;

    ReduceProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        float angle = random.nextFloat() * Mth.TWO_PI;
        boneX = Mth.cos(angle) * 50;
        boneY = Mth.sin(angle) * 42;
        start = off();
        stages(1);
    }

    public float off() {
        return Mth.sqrt(boneX * boneX + boneY * boneY);
    }

    /** 0 where it was found, 1 in the socket. */
    public float alignment() {
        return Mth.clamp(1 - (off() - 9) / (start - 9), 0, 1);
    }

    public float speed() {
        return Mth.sqrt(speedX * speedX + speedY * speedY);
    }

    @Override
    protected void tick() {
        rest = Math.max(0, rest - STEP);
        float speed = speed();
        if (holding && rest <= 0 && speed > FAST && handDistance(CX + boneX, CY + boneY) < eased(18)) {
            float push = Math.min(30, speed * 0.035F) * (treatment == Treatment.JOINT_WRENCH ? 1.3F : 1);
            hitX = CX + boneX;
            hitY = CY + boneY;
            boneX = Mth.clamp(boneX + speedX / speed * push, -70, 70);
            boneY = Mth.clamp(boneY + speedY / speed * push, -60, 60);
            hits++;
            rest = 0.35F;
            harm = Mth.clamp(hits * 0.12F - 0.3F, 0, 1);
            cue(Cue.KNOCKED, hitX, hitY);
        }
        if (off() < eased(9) && rest < 0.1F) {
            cue(Cue.SEATED, CX, CY);
            mark(0, 1.3F - hits * 0.12F);
            finish(1.3F - hits * 0.12F, 1);
        }
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        return hits == 0 ? "find" : "drive";
    }

    @Override
    protected String stageName(int stage) {
        return "seat";
    }
}
