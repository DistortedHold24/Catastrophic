package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/**
 * Three rings of a coupling that drag one another along until their keyways line up, then three screws that move the
 * load. Where the load falls only shows under weight, and under weight the screws are locked.
 */
public final class ProsthesisProcedure extends Procedure {
    public static final float CX = 84;
    public static final float CY = 96;
    public static final float[] RADII = {22, 39, 56};
    /** Steps in one turn of a ring. */
    public static final int NOTCHES = 24;
    public static final float SCREW_RADIUS = 66;
    public static final int MOST_TURNS = 6;

    /** Where each keyway points, in steps from the top. */
    public final int[] rings = new int[3];
    /** The ring in the hand, or -1. */
    public int grabbed = -1;
    public boolean loading;
    public final int[] screws = new int[3];
    /** How much weight is on the limb, 0 to 1. */
    public float weight;
    public int loads;
    /** Where the load fell when it was last seen. */
    public float seenX = Float.NaN;
    public float seenY;
    private final float[][] pushes = new float[3][];
    private float startX;
    private float startY;
    private float lastAngle;
    private float turned;
    private int turns;
    private float aligned;
    private boolean counted;

    ProsthesisProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        do {
            for (int i = 0; i < 3; i++) for (int n = random.nextInt(11) - 5; n != 0; n -= Integer.signum(n)) turn(i, Integer.signum(n));
        } while (lined(2));
        turns = 0;
        harm = 0;
        events.clear();
        for (int i = 0; i < 3; i++) {
            float angle = (120 * i + (random.nextFloat() - 0.5F) * 50) * Mth.DEG_TO_RAD;
            float strength = 5 + random.nextFloat() * 2.5F;
            pushes[i] = new float[] {Mth.sin(angle) * strength, -Mth.cos(angle) * strength};
        }
        do {
            startX = (random.nextFloat() - 0.5F) * 3;
            startY = (random.nextFloat() - 0.5F) * 3;
            for (float[] push : pushes) {
                int n = random.nextInt(9) - 4;
                startX -= push[0] * n;
                startY -= push[1] * n;
            }
        } while (startX * startX + startY * startY < 400 || startX * startX + startY * startY > 2300);
        stages(2);
    }

    /** Turning one ring takes others with it. */
    private void turn(int ring, int step) {
        rings[ring] = Math.floorMod(rings[ring] + step, NOTCHES);
        int other = ring == 0 ? 1 : ring == 1 ? 2 : 0;
        int drag = ring == 0 ? 1 : ring == 1 ? -1 : 2;
        rings[other] = Math.floorMod(rings[other] + step * drag, NOTCHES);
        if (++turns > 40) harm += easy() ? 0 : 0.004F;
        cue(Cue.CLICK);
    }

    /** How far a keyway is from the top, in steps. */
    public int off(int ring) {
        return Math.min(rings[ring], NOTCHES - rings[ring]);
    }

    private boolean lined(int tolerance) {
        for (int i = 0; i < 3; i++) if (off(i) > tolerance) return false;
        return true;
    }

    public static float screwX(int i) {
        return CX + Mth.sin(120 * i * Mth.DEG_TO_RAD) * SCREW_RADIUS;
    }

    public static float screwY(int i) {
        return CY - Mth.cos(120 * i * Mth.DEG_TO_RAD) * SCREW_RADIUS;
    }

    /** Where the load falls, from the middle of the plate. */
    public float loadX() {
        float x = startX + Mth.sin(time * 1.7F) * 1.2F;
        for (int i = 0; i < 3; i++) x += pushes[i][0] * screws[i];
        return x;
    }

    public float loadY() {
        float y = startY + Mth.cos(time * 1.3F) * 1.2F;
        for (int i = 0; i < 3; i++) y += pushes[i][1] * screws[i];
        return y;
    }

    public boolean loaded() {
        return weight > 0.9F;
    }

    @Override
    protected void tick() {
        if (!loading) {
            if (grabbed >= 0) {
                float angle = handAngle(CX, CY);
                turned += Mth.wrapDegrees(angle - lastAngle);
                lastAngle = angle;
                float step = 360F / NOTCHES;
                while (Math.abs(turned) >= step) {
                    turn(grabbed, turned > 0 ? 1 : -1);
                    turned -= Math.signum(turned) * step;
                }
            }
            aligned = lined(easy() ? 1 : 0) && grabbed < 0 ? aligned + STEP : 0;
            if (aligned > 0.35F) {
                mark(0, 1 - harm);
                loading = true;
                cue(Cue.SEATED, CX, CY);
            }
            return;
        }
        weight = Mth.clamp(weight + (second ? 2.2F : -3) * STEP, 0, 1);
        if (loaded()) {
            seenX = loadX();
            seenY = loadY();
            if (!counted) {
                counted = true;
                if (++loads > 4) harm += easy() ? 0 : 0.03F; // The stump pays for every try.
                cue(Cue.PLACED, CX, CY);
            }
        }
        if (weight <= 0) counted = false;
    }

    /** The ring under the hand, or -1. */
    public int ringAtHand() {
        float distance = handDistance(CX, CY);
        for (int i = 0; i < 3; i++) if (Math.abs(distance - RADII[i]) < 8) return i;
        return -1;
    }

    /** The screw under the hand, or -1. */
    public int screwAtHand() {
        for (int i = 0; i < 3; i++) if (handDistance(screwX(i), screwY(i)) < 13) return i;
        return -1;
    }

    private void drive(int step) {
        int screw = screwAtHand();
        if (screw < 0) return;
        if (weight > 0 || Math.abs(screws[screw] + step) > MOST_TURNS) {
            cue(Cue.JAMMED);
            return;
        }
        screws[screw] += step;
        cue(Cue.CLICK);
    }

    @Override
    protected void press() {
        if (loading) {
            int screw = screwAtHand();
            if (screw >= 0) drive(handX < screwX(screw) ? -1 : 1);
            return;
        }
        grabbed = ringAtHand();
        lastAngle = handAngle(CX, CY);
        turned = 0;
        if (grabbed >= 0) cue(Cue.GRIPPED);
    }

    @Override
    protected void release() {
        grabbed = -1;
    }

    @Override
    protected void scroll(int notches) {
        if (loading) drive(Integer.signum(notches));
        else if (ringAtHand() >= 0) turn(ringAtHand(), Integer.signum(notches));
    }

    @Override
    protected void confirm() {
        if (!loading || !loaded()) return;
        float off = Mth.sqrt(loadX() * loadX() + loadY() * loadY());
        mark(1, 1.15F - off / eased(24));
        cue(Cue.CLAMPED, CX, CY);
        finish(marks()[0] * 0.4F + marks()[1] * 0.6F - Math.max(0, harm - (1 - marks()[0])), 1);
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        return !loading ? "align" : weight > 0 ? "read" : "adjust";
    }

    @Override
    protected String stageName(int stage) {
        return stage == 0 ? "align" : "load";
    }
}
