package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/**
 * A tube down the throat, seen from the side. The blade lifts the tongue, the tube follows the bend, slips between the
 * cords while they are open, and a small balloon holds it there. The gullet is right behind and looks inviting.
 */
public final class IntubateProcedure extends Procedure {
    /** Where the windpipe and the gullet part, as a share of the way. */
    public static final float FORK = 0.62F;
    public static final float GAUGE_X = 212;
    public static final float GAUGE_Y = 60;
    /** Pressure at which the balloon holds without crushing anything. */
    public static final float SNUG_FROM = 0.58F;
    public static final float SNUG_TO = 0.76F;

    public enum Stage { LIFT, PASS, CUFF }

    public Stage stage = Stage.LIFT;
    /** How far the blade has lifted the tongue, 0 to 1. */
    public float lift;
    public float lifted;
    /** How far the tube is in, 0 to 1. */
    public float depth;
    /** How far the tip is from the middle of the way, in units. Positive is towards the back. */
    public float tip;
    /** Phase of the breath. */
    public float breath;
    public float pressure;
    /** It went down the wrong way. */
    public boolean gullet;
    private float bumped;
    private float passHarm;

    IntubateProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(3);
    }

    /** The middle of the way through mouth and throat. */
    public static float wayX(float t) {
        return t < 0.45F ? 26 + t / 0.45F * 86 : 112 + (t - 0.45F) / 0.55F * 22;
    }

    public static float wayY(float t) {
        return t < 0.45F ? 58 + t * t * 60 : 70.15F + (t - 0.45F) / 0.55F * 104;
    }

    /** How open the cords are, 0 to 1. Without a breath they hang half open. */
    public float open() {
        if (patient.respiration < 2) return 0.55F;
        return Mth.clamp(0.5F + 0.75F * Mth.sin(breath * Mth.TWO_PI), 0, 1);
    }

    /** Half the width of the way. A tongue that was not lifted far enough leaves less. */
    public float room() {
        return eased(7) * (0.7F + 0.5F * lifted);
    }

    @Override
    protected void tick() {
        breath += Mth.clamp(patient.respiration, 6, 26) / 60 * STEP;
        breath -= Mth.floor(breath);
        bumped = Math.max(0, bumped - STEP);
        switch (stage) {
            case LIFT -> {
                if (holding && handX < 130) {
                    float wanted = Mth.clamp((150 - handY) / 90, 0, 1.1F);
                    lift += Mth.clamp(wanted - lift, -1.2F * STEP, 0.7F * STEP);
                } else {
                    lift = Math.max(0, lift - 0.9F * STEP);
                }
                if (lift > 0.92F) { // The teeth give way.
                    harm = Math.min(1, harm + STEP * 0.7F);
                    if (bumped <= 0) {
                        bumped = 0.6F;
                        cue(Cue.WRONG);
                    }
                }
            }
            case PASS -> pass();
            case CUFF -> {
                if (holding) pressure = Math.min(1, pressure + (0.28F + pressure * 0.25F) * STEP);
                if (pressure >= 1) {
                    harm = Math.min(1, harm + 0.35F);
                    cue(Cue.BURST);
                    settle(0);
                }
            }
        }
        if (harm >= 1) fail();
    }

    private void pass() {
        // The tip bends towards the hand, but only so fast.
        float wanted = Mth.clamp((handX - wayX(depth) + (depth < 0.45F ? handY - wayY(depth) : 0)) * 0.5F, -26, 26);
        tip += Mth.clamp(wanted - tip, -46 * STEP, 46 * STEP);
        if (!holding) return;
        float room = room();
        if (Math.abs(tip) > room && depth < FORK) {
            harm = Math.min(1, harm + STEP * 0.45F);
            passHarm += STEP * 0.45F;
            if (bumped <= 0) {
                bumped = 0.5F;
                cue(Cue.WRONG);
            }
            return;
        }
        float before = depth;
        depth += 0.17F * STEP;
        if (before < FORK && depth >= FORK) {
            if (tip > room * 0.35F) {
                gullet = true;
                cue(Cue.SLIPPED);
            } else if (open() < 0.5F) {
                depth = FORK - 0.05F;
                harm = Math.min(1, harm + 0.14F);
                passHarm += 0.14F;
                cue(Cue.JAMMED);
                letGo();
            } else {
                cue(Cue.PIERCED);
            }
        }
        if (depth >= 1) {
            depth = 1;
            if (gullet) {
                mark(1, 0);
                finish(0.1F, 1);
                return;
            }
            mark(1, 1 - passHarm);
            stage = Stage.CUFF;
            letGo();
            cue(Cue.SEATED);
        }
    }

    /** Pulling back is always allowed. */
    @Override
    protected void scroll(int notches) {
        if (stage != Stage.PASS || notches > 0) return;
        depth = Math.max(0, depth + notches * 0.03F);
        if (depth < FORK) gullet = false;
        cue(Cue.CLICK);
    }

    @Override
    protected void release() {
        if (stage == Stage.LIFT && lift > 0.55F - (easy() ? 0.1F : 0) && lift <= 0.92F) {
            lifted = 1 - Mth.clamp(Math.abs(lift - 0.78F) / 0.3F, 0, 1);
            mark(0, 1 - harm);
            stage = Stage.PASS;
            cue(Cue.PLACED);
        } else if (stage == Stage.CUFF && pressure > 0.08F) {
            float off = Math.max(SNUG_FROM - pressure, pressure - SNUG_TO);
            settle(1 - Math.max(0, off) * 3 / ease);
        }
    }

    private void settle(float snug) {
        mark(2, snug);
        finish(Math.max(0.3F, (1 - harm) * (0.6F + 0.4F * Mth.clamp(snug, 0, 1))), 1);
    }

    @Override
    public boolean committed() {
        return stage != Stage.LIFT;
    }

    @Override
    public String objective() {
        return stage == Stage.PASS && gullet ? "back" : stage.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    protected String stageName(int index) {
        return Stage.values()[index].name().toLowerCase(java.util.Locale.ROOT);
    }
}
