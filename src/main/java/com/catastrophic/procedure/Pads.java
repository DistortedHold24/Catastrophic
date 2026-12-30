package com.catastrophic.procedure;

import net.minecraft.util.Mth;

/** Two sticky electrodes that the medic takes from the tray and puts on the chest. The current runs between them, so they have to frame the heart. */
public final class Pads {
    /** The chest in the workspace: everything left of this. */
    public static final float CHEST = 150;
    /** Half a pad. */
    public static final float WIDTH = 13;
    public static final float HEIGHT = 17;
    private static final float[][] TRAY = {{176, 52}, {214, 52}};
    /** Under the right collarbone, and under the left armpit. Seen from the front, the patient's right is on the left. */
    private static final float[][] RIGHT_PLACES = {{47, 58}, {108, 116}};

    public final float[] x = {TRAY[0][0], TRAY[1][0]};
    public final float[] y = {TRAY[0][1], TRAY[1][1]};
    public final boolean[] stuck = new boolean[2];
    /** The backing is still on. */
    public final boolean[] sealed = {true, true};
    public int held = -1;
    private float grabX;
    private float grabY;

    /** @return what happened, or null */
    Procedure.Cue press(Procedure p) {
        for (int i = 1; i >= 0; i--) {
            if (Math.abs(p.handX - x[i]) > WIDTH || Math.abs(p.handY - y[i]) > HEIGHT) continue;
            if (sealed[i]) {
                sealed[i] = false;
                return Procedure.Cue.PEEL;
            }
            held = i;
            boolean tears = stuck[i];
            stuck[i] = false;
            grabX = x[i] - p.handX;
            grabY = y[i] - p.handY;
            return tears ? Procedure.Cue.PEEL : Procedure.Cue.GRIPPED;
        }
        return null;
    }

    void move(Procedure p) {
        if (held < 0) return;
        x[held] = Mth.clamp(p.handX + grabX, WIDTH, Procedure.W - WIDTH);
        y[held] = Mth.clamp(p.handY + grabY, HEIGHT, Procedure.H - HEIGHT);
    }

    Procedure.Cue release() {
        if (held < 0) return null;
        int i = held;
        held = -1;
        if (x[i] < CHEST - WIDTH) {
            stuck[i] = true;
            return Procedure.Cue.PLACED;
        }
        x[i] = TRAY[i][0];
        y[i] = TRAY[i][1];
        return Procedure.Cue.DROPPED;
    }

    public boolean attached() {
        return stuck[0] && stuck[1] && held < 0;
    }

    /** How well the current will find the heart, 0 to 1. The pads are alike, so either may go to either place. */
    public float contact(float ease) {
        return Math.max(contact(0, 1, ease), contact(1, 0, ease));
    }

    private float contact(int upper, int lower, float ease) {
        return share(upper, 0, ease) * share(lower, 1, ease);
    }

    private float share(int pad, int place, float ease) {
        float dx = x[pad] - RIGHT_PLACES[place][0], dy = y[pad] - RIGHT_PLACES[place][1];
        // A pad's width off costs nothing, three of them and the current misses the heart.
        return Mth.clamp((44 * ease - Mth.sqrt(dx * dx + dy * dy)) / (30 * ease), 0, 1);
    }

    /** Whether this pad lies too far from where it belongs, for a machine that can tell. */
    public boolean misplaced(int pad, float ease) {
        boolean crossed = contact(1, 0, ease) + share(1, 0, ease) + share(0, 1, ease) > contact(0, 1, ease) + share(0, 0, ease) + share(1, 1, ease);
        return stuck[pad] && share(pad, crossed ? 1 - pad : pad, ease) < 0.55F;
    }
}
