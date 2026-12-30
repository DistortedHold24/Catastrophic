package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;

/**
 * Draw up as many millilitres as you dare, flick the air out, find the vein, which only shows when the heart pushes
 * blood through it, then press the plunger. Nobody says how much is too much.
 */
public final class InjectProcedure extends Procedure {
    public static final float BARREL_X = W / 2F;
    public static final float BARREL_TOP = 54;
    /** The barrel hangs higher once its needle points down into the arm. */
    public static final float PUSH_TOP = 24;
    /** Length of ten millilitres. */
    public static final float BARREL = 100;
    private static final float ML = BARREL / Treatment.SYRINGE;

    public enum Stage { DRAW, AIR, VEIN, PUSH }

    /** Air in the barrel: x from the middle, height in millilitres from the needle, flicks it still takes. */
    public static final class Bubble {
        public float x;
        public float ml;
        public int flicks = 2;
    }

    public Stage stage = Stage.DRAW;
    /** Millilitres in the syringe before it goes in. */
    public float drawn;
    public final List<Bubble> bubbles = new ArrayList<>();
    public final List<float[]> misses = new ArrayList<>();
    /** Where the needle went in. */
    public float entryX;
    public float entryY;
    /** Millilitres that are in the patient. */
    public float dose;
    public boolean forced;
    private float hurry;
    private float pushHarm;
    private final float veinX = 70 + random.nextFloat() * 104;
    private final float bend = 0.02F + random.nextFloat() * 0.02F;
    private final float offset = random.nextFloat() * Mth.TWO_PI;

    InjectProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(4);
    }

    /** What is left in the vial. */
    public float available() {
        return Math.min(Treatment.SYRINGE, supply);
    }

    /** Where the vein lies at this height. */
    public float vein(float y) {
        return veinX + Mth.sin(y * bend * 2 + offset) * 22 + Mth.sin(time * 0.7F) * 5;
    }

    /** How full the vein is right now, 0 to 1. */
    public float swell() {
        float s = Math.max(0, Mth.sin((beat - 0.35F) * Mth.TWO_PI));
        return s * s * s * Mth.clamp(patient.systolic / 110, 0, 1);
    }

    @Override
    protected void tick() {
        forced = false;
        boolean gripping = holding && Math.abs(handX - BARREL_X) < 48;
        if (stage == Stage.DRAW && gripping) {
            float wanted = Mth.clamp((handY - BARREL_TOP) / ML, 0, available());
            float before = drawn;
            // The fluid follows the plunger slowly. Whoever tears at it pulls in air.
            drawn += Mth.clamp(wanted - drawn, -6 * STEP, 5 * STEP);
            if (wanted - drawn > 1.6F) {
                forced = true;
                hurry += STEP;
                if (hurry > 0.22F && bubbles.size() < 6) {
                    hurry = 0;
                    addBubble();
                }
            }
            if ((int) (before * 2) != (int) (drawn * 2)) cue(Cue.CLICK);
        } else if (stage == Stage.PUSH && gripping) {
            float wanted = pushed();
            if (wanted > dose) {
                // It only goes in so fast. Pushing far ahead of it bursts the vein.
                forced = wanted - dose > eased(1.3F);
                if (forced) {
                    harm = Math.min(1, harm + STEP * 1.5F);
                    pushHarm += STEP * 1.5F;
                }
                dose = Math.min(wanted, dose + 4.5F * STEP);
            }
        }
        for (Bubble bubble : bubbles) bubble.ml = Math.max(0.3F, Math.min(bubble.ml, drawn - 0.2F));
        if (stage == Stage.PUSH && dose >= drawn - 0.02F) end();
    }

    /** Where the stopper of a syringe that holds this much sits while the needle points down. */
    public static float stopperY(float left) {
        return PUSH_TOP + BARREL - left * ML;
    }

    /** How much the hand has pressed out so far, whether or not the fluid has followed. */
    public float pushed() {
        return Mth.clamp((handY - stopperY(drawn)) / ML, 0, drawn);
    }

    private void addBubble() {
        Bubble bubble = new Bubble();
        bubble.x = -8 + random.nextFloat() * 16;
        bubble.ml = drawn * (0.2F + random.nextFloat() * 0.7F);
        bubbles.add(bubble);
        cue(Cue.BUBBLE, BARREL_X + bubble.x, bubbleY(bubble));
    }

    /** Held upright with the needle on top: the air sits where it got stuck. */
    public float bubbleY(Bubble bubble) {
        return BARREL_TOP + bubble.ml * ML;
    }

    private void end() {
        mark(3, 1 - pushHarm);
        finish(1 - harm, dose);
    }

    @Override
    protected void press() {
        if (stage == Stage.AIR) {
            for (Bubble bubble : bubbles) {
                if (Mth.abs(handX - BARREL_X - bubble.x) > eased(6) || Mth.abs(handY - bubbleY(bubble)) > eased(6)) continue;
                bubble.flicks--;
                bubble.x = Mth.clamp(bubble.x + (random.nextFloat() - 0.5F) * 14, -9, 9);
                cue(bubble.flicks > 0 ? Cue.KNOCKED : Cue.BUBBLE);
                if (bubble.flicks <= 0) bubbles.remove(bubble);
                return;
            }
        } else if (stage == Stage.VEIN) {
            float miss = Math.abs(handX - vein(handY));
            if (miss < eased(4)) {
                entryX = handX;
                entryY = handY;
                mark(2, 1 - misses.size() * 0.25F);
                // Air that nobody flicked out goes in with the rest.
                harm = Math.min(1, harm + bubbles.size() * 0.13F);
                stage = Stage.PUSH;
                cue(Cue.PIERCED);
                letGo();
            } else {
                harm = Math.min(1, harm + (miss < 10 ? 0.15F : 0.25F));
                misses.add(new float[] {handX, handY});
                cue(Cue.SLIPPED);
            }
        }
    }

    @Override
    protected void confirm() {
        switch (stage) {
            case DRAW -> {
                if (drawn < 0.1F) return;
                if (drawn > 0.6F) addBubble();
                if (drawn > 4) addBubble();
                mark(0, 1 - bubbles.size() * 0.12F);
                stage = Stage.AIR;
                cue(Cue.DRAWN);
            }
            case AIR -> {
                mark(1, 1 - bubbles.size() * 0.34F);
                stage = Stage.VEIN;
                cue(Cue.CLICK);
            }
            case PUSH -> {
                if (dose > 0.05F) end();
            }
            default -> {}
        }
    }

    @Override
    public boolean committed() {
        return stage == Stage.PUSH || !misses.isEmpty();
    }

    @Override
    public String objective() {
        return stage.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    protected String stageName(int index) {
        return Stage.values()[index].name().toLowerCase(java.util.Locale.ROOT);
    }
}
