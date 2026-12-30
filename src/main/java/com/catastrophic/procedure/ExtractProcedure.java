package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/** Guide the forceps down the wound channel, grip the fragment and bring it out without touching the walls. */
public final class ExtractProcedure extends Procedure {
    public static final int ENTRY = 30;
    public static final int BOTTOM = H - 18;
    private static final int NODES = 7;

    public float fragmentX;
    public float fragmentY = BOTTOM - 6;
    public boolean gripping;
    public boolean touching;
    /** Nothing counts until the forceps have been at the opening once. */
    public boolean entered;
    private final float[] channel = new float[NODES];
    private boolean inside;
    private float harmBefore;

    ExtractProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        channel[0] = W / 2F;
        for (int i = 1; i < NODES; i++) channel[i] = Mth.clamp(channel[i - 1] + (random.nextFloat() - 0.5F) * 80, 40, W - 40);
        fragmentX = center(fragmentY);
        stages(3);
    }

    public float center(float y) {
        float at = Mth.clamp((y - ENTRY) / (BOTTOM - ENTRY), 0, 0.999F) * (NODES - 1);
        int node = (int) at;
        float t = at - node;
        return Mth.lerp(t * t * (3 - 2 * t), channel[node], channel[node + 1]);
    }

    /** Half the width of the channel; it narrows with depth. */
    public float room(float y) {
        return eased(Mth.lerp(Mth.clamp((y - ENTRY) / (BOTTOM - ENTRY), 0, 1), 15, 8));
    }

    /** 0 at the skin, 1 at the bottom. */
    public float depth() {
        return Mth.clamp((handY - ENTRY) / (BOTTOM - ENTRY), 0, 1);
    }

    private void stage(int index) {
        if (marks()[index] >= 0) return;
        mark(index, 1 - (harm - harmBefore) * 1.5F);
        harmBefore = harm;
    }

    @Override
    protected void tick() {
        boolean atEntry = handY <= ENTRY;
        entered |= atEntry;
        if (atEntry) inside = false;
        else if (Math.abs(handX - center(handY)) < room(handY)) inside = true;
        touching = entered && !atEntry && (Math.abs(handX - center(handY)) > room(handY) || handY > BOTTOM);
        if (touching) {
            harm += STEP * (inside ? 0.45F : 0.9F);
            cue(Cue.WRONG);
        }
        if (gripping) {
            fragmentX = handX;
            fragmentY = handY;
            if (touching || Math.abs(speedX) + Math.abs(speedY) > eased(230)) {
                gripping = false; // Lost it: the fragment falls back a little.
                fragmentY = Math.min(BOTTOM - 6, fragmentY + 14);
                fragmentX = center(fragmentY);
                cue(Cue.DROPPED);
            } else if (atEntry) {
                stage(2);
                finish(1 - harm, 1);
                return;
            }
        }
        if (harm >= 1) fail();
    }

    @Override
    protected void press() {
        if (!entered || handDistance(fragmentX, fragmentY) >= eased(8)) return;
        gripping = true;
        stage(0);
        stage(1);
        cue(Cue.GRIPPED);
    }

    @Override
    protected void release() {
        gripping = false;
    }

    @Override
    public boolean committed() {
        return harm > 0;
    }

    @Override
    public String objective() {
        return !entered ? "enter" : gripping ? "withdraw" : "reach";
    }

    @Override
    protected String stageName(int stage) {
        return stage == 0 ? "reach" : stage == 1 ? "grip" : "withdraw";
    }
}
