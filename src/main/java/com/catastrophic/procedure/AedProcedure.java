package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;

/**
 * The automatic one. It talks the medic through, decides by itself whether the rhythm can be shocked, and refuses if
 * not. It wants the pads in place, a chest that nobody touches, and a finger on the button when it says so.
 */
public final class AedProcedure extends Procedure {
    public static final float UNIT_X = 152;
    public static final float POWER_X = 174;
    public static final float POWER_Y = 159;
    public static final float SHOCK_X = 216;
    public static final float SHOCK_Y = 159;
    /** Pads worse than this read nothing. */
    private static final float READABLE = 0.35F;

    public enum Stage { OFF, ATTACH, ANALYZE, ADVISE, CHARGE, CLEAR, PRESS, DONE }

    public final Pads pads = new Pads();
    public Stage stage = Stage.OFF;
    /** Seconds in this stage. */
    public float inStage;
    public float contact;
    public boolean shockable;
    /** It has measured the pads and does not like where they are. */
    public boolean misplaced;
    /** Set once it fired. */
    public boolean delivered;
    /** How often somebody touched the chest while it listened. */
    private int disturbed;
    private boolean hitMedic;

    AedProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(3);
    }

    private void next(Stage to) {
        stage = to;
        inStage = 0;
    }

    /** Whether the medic has a hand on the patient. */
    public boolean touching() {
        return handX >= 0 && handX < Pads.CHEST && handY >= 0 && handY < H;
    }

    private boolean chaotic() {
        return patient.fibrillation > 0 && !patient.arrested;
    }

    @Override
    protected void tick() {
        inStage += STEP;
        switch (stage) {
            case ATTACH -> {
                pads.move(this);
                if (!pads.attached() || inStage < 1) return;
                contact = pads.contact(ease);
                misplaced = contact < READABLE;
                if (misplaced) {
                    if (inStage < 1 + STEP * 1.5F || inStage > 7) {
                        inStage = 1 + STEP * 2;
                        cue(Cue.SAY_CHECK);
                    }
                    return;
                }
                mark(0, contact);
                cue(Cue.SAY_ANALYZING);
                next(Stage.ANALYZE);
            }
            case ANALYZE -> {
                // A second to take the hands away, then every touch starts it over.
                if (inStage > 1.2F && touching()) {
                    disturbed++;
                    inStage = 0;
                    harm = Math.min(0.5F, harm + 0.08F);
                    cue(Cue.SAY_CLEAR);
                    return;
                }
                if (inStage < 5) return;
                mark(1, 1 - disturbed * 0.25F);
                shockable = chaotic();
                cue(shockable ? Cue.SAY_SHOCKABLE : Cue.SAY_NOT_SHOCKABLE);
                next(Stage.ADVISE);
            }
            case ADVISE -> {
                if (inStage < 2.6F) return;
                if (shockable) {
                    cue(Cue.CHARGING);
                    cue(Cue.SAY_CHARGING);
                    next(Stage.CHARGE);
                } else {
                    cue(Cue.SAY_CPR);
                    next(Stage.DONE);
                }
            }
            case CHARGE -> {
                if (inStage < 3) return;
                cue(Cue.READY);
                cue(Cue.SAY_CLEAR);
                next(Stage.CLEAR);
            }
            case CLEAR -> {
                if (inStage < 1.8F) return;
                cue(Cue.SAY_PRESS);
                next(Stage.PRESS);
            }
            case PRESS -> {
                // It listens on, and lets the charge go if the rhythm changes or nobody dares.
                if (chaotic() && inStage < 14) return;
                shockable = false;
                cue(Cue.SAY_NOT_SHOCKABLE);
                next(Stage.DONE);
            }
            case DONE -> {
                if (inStage < 2.4F) return;
                if (delivered) finish((0.55F + 0.45F * contact) * (1 - harm * 0.5F), 1);
                else finish(1 - harm, 0);
            }
            default -> {}
        }
    }

    @Override
    protected void press() {
        if (stage == Stage.OFF) {
            if (handDistance(POWER_X, POWER_Y) < 12) {
                cue(Cue.CLICK);
                cue(Cue.SAY_ATTACH);
                next(Stage.ATTACH);
            }
        } else if (stage == Stage.ATTACH) {
            Cue cue = pads.press(this);
            if (cue != null) cue(cue);
            inStage = 0;
            misplaced = false;
        } else if (stage == Stage.PRESS && handDistance(SHOCK_X, SHOCK_Y) < 17) {
            delivered = true;
            mark(2, 1 - inStage / 20);
            cue(Cue.SHOCK, 78, 90);
            cue(Cue.SAY_DELIVERED);
            next(Stage.DONE);
        }
    }

    /** The key on the keyboard presses the button too, and does not care where the hand lies. */
    @Override
    protected void confirm() {
        if (stage != Stage.PRESS) return;
        hitMedic = touching();
        delivered = true;
        harm = Math.min(1, harm + (hitMedic ? 0.5F : 0));
        mark(2, hitMedic ? 0 : 1 - inStage / 20);
        cue(Cue.SHOCK, 78, 90);
        cue(Cue.SAY_DELIVERED);
        next(Stage.DONE);
    }

    @Override
    protected void release() {
        if (stage != Stage.ATTACH) return;
        Cue cue = pads.release();
        if (cue != null) cue(cue);
        inStage = 0;
    }

    @Override
    public boolean hitMedic() {
        return hitMedic;
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        return misplaced ? "misplaced" : stage.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    protected String stageName(int index) {
        return index == 0 ? "pads" : index == 1 ? "still" : "press";
    }
}
