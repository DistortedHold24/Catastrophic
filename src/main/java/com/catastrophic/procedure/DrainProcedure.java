package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/**
 * A tube into the chest, pushed only while the lung is out of the way, then a suction valve that has to follow the
 * patient. Now and then a pocket of air knocks and wants to be let out at the right moment.
 */
public final class DrainProcedure extends Procedure {
    public static final float VALVE_X = 42;
    public static final float VALVE_Y = 152;
    public static final float VALVE = 19;
    public static final float BUTTON_X = 172;
    public static final float BUTTON_Y = 136;
    public static final float BUTTON_W = 58;
    public static final float BUTTON_H = 32;
    /** The column of the water seal should stay this close to the middle. */
    public static final float LEVEL = 0.12F;
    /** The part of its rise in which a pocket can be let out. */
    public static final float VENT_FROM = 0.6F;
    public static final float VENT_TO = 0.85F;

    public enum Stage { INSERT, DRAIN, CLAMP }

    public Stage stage = Stage.INSERT;
    /** How deep the tube is, 0 to 1. */
    public float depth;
    /** Where the chest wall ends. The screen shows it only once the tube is through. */
    public final float wall = 0.5F + random.nextFloat() * 0.2F;
    /** Phase of the breath, 0 to 1. Air goes in until 0.4. */
    public float breath;
    public float suction = 0.2F;
    /** How far the column stands from the middle. */
    public float column;
    /** What still sits around the lung, from 1 to 0. */
    public float left = 1;
    /** How far a pocket has risen, negative while there is none. */
    public float pocket = -1;
    private final float bias = random.nextFloat() * Mth.TWO_PI;
    private float nextPocket = 4;
    private float kick;
    private float still;
    private float harmBefore;
    private boolean hurting;

    DrainProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(3);
    }

    public boolean inhaling() {
        return breath < 0.4F;
    }

    /** 0 empty lungs, 1 full. */
    public float inhaled() {
        return breath < 0.4F ? 0.5F - 0.5F * Mth.cos(breath / 0.4F * Mth.PI) : 0.5F + 0.5F * Mth.cos((breath - 0.4F) / 0.6F * Mth.PI);
    }

    public boolean through() {
        return depth > wall;
    }

    public float margin() {
        return eased(LEVEL);
    }

    @Override
    protected void tick() {
        breath += Mth.clamp(patient.respiration, 8, 26) / 60 * STEP;
        breath -= Mth.floor(breath);
        if (stage == Stage.INSERT) insert();
        else if (stage == Stage.DRAIN) drain();
        if (harm >= 1) fail();
    }

    private void insert() {
        if (holding) {
            still = 0;
            boolean before = through();
            depth = Math.min(1, depth + 0.24F * STEP);
            if (!before && through()) cue(Cue.PIERCED);
            // The lung fills the chest while it breathes in, and lies right behind the wall.
            boolean hurts = inhaling() && depth > wall * 0.5F && breath > 0.08F || depth > wall + eased(0.14F);
            if (hurts) {
                harm += STEP * 0.3F / eased(1);
                if (!hurting) cue(Cue.WRONG);
            }
            hurting = hurts;
        } else {
            hurting = false;
            still += STEP;
            if (through() && still > 0.35F) {
                next(Stage.DRAIN);
                cue(Cue.PLACED);
            }
        }
    }

    private void drain() {
        if (holding && handDistance(VALVE_X, VALVE_Y) < 32) {
            suction = (Mth.clamp(handAngle(VALVE_X, VALVE_Y), -135, 135) + 135) / 270;
        }
        // What the chest wants wanders, and falls as it empties.
        float ideal = 0.32F + 0.28F * left + 0.17F * Mth.sin(time * 0.42F + bias) + 0.05F * inhaled();
        kick *= 0.985F;
        column += (Mth.clamp(suction - ideal + kick, -0.6F, 0.6F) - column) * 0.08F;
        float over = Math.abs(column) - margin();
        left -= STEP / (over <= 0 ? 20 : column > 0 ? 30 : 80);
        if (over > 0 && column > 0) harm += over * 0.45F * STEP;

        if (pocket >= 0) {
            pocket += STEP / 1.5F;
            if (pocket >= 1) missPocket();
        } else if ((nextPocket -= STEP) <= 0) {
            pocket = 0;
            nextPocket = 4 + random.nextFloat() * 3;
            cue(Cue.SURGE);
        }
        if (left <= 0) {
            left = 0;
            pocket = -1;
            next(Stage.CLAMP);
            cue(Cue.READY);
        }
    }

    private void missPocket() {
        pocket = -1;
        harm += 0.06F / eased(1);
        kick = random.nextBoolean() ? 0.3F : -0.3F;
        cue(Cue.WRONG);
    }

    private void next(Stage next) {
        mark(stage.ordinal(), 1 - (harm - harmBefore) * 1.5F);
        harmBefore = harm;
        stage = next;
        letGo();
    }

    @Override
    protected void press() {
        if (stage == Stage.INSERT || !handIn(BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H)) return;
        if (stage == Stage.CLAMP) {
            // Clamped with full lungs, air stays behind.
            boolean empty = inhaled() < eased(0.25F);
            if (!empty) harm += 0.12F;
            cue(empty ? Cue.CLAMPED : Cue.WRONG);
            mark(2, empty ? 1 : 0.4F);
            finish(1 - harm, 1);
        } else if (pocket >= 0) {
            float ease = easy() ? 0.12F : 0;
            if (pocket > VENT_FROM - ease && pocket < VENT_TO + ease) {
                pocket = -1;
                left -= 0.08F;
                cue(Cue.CAPTURED);
            } else {
                missPocket();
            }
        } else {
            cue(Cue.CLICK);
        }
    }

    @Override
    protected void scroll(int notches) {
        if (stage != Stage.DRAIN) return;
        suction = Mth.clamp(suction + notches * 0.04F, 0, 1);
        cue(Cue.CLICK);
    }

    @Override
    protected void confirm() {
        if (stage != Stage.DRAIN || left > 0.95F) return;
        mark(1, (1 - left) * (1 - (harm - harmBefore) * 1.5F));
        finish(1 - harm, 1 - left);
    }

    @Override
    public boolean committed() {
        return depth > 0.05F;
    }

    @Override
    public String objective() {
        return stage == Stage.INSERT ? through() ? "stop" : "insert" : stage == Stage.CLAMP ? "clamp" : pocket >= 0 ? "vent" : "level";
    }

    @Override
    protected String stageName(int stage) {
        return stage == 0 ? "insert" : stage == 1 ? "drain" : "clamp";
    }
}
