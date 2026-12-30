package com.catastrophic.health;

import net.minecraft.util.Mth;

/** How fit a medic is to work on somebody. The server asks, and an unfit medic gets narrower margins in every minigame. */
public final class Steadiness {
    /** What gets in the way most. The name is the last part of a text key. */
    public record Trouble(String name, float amount) {}

    private Steadiness() {}

    /** The arm the medic works with: the main one, or the other one if the main one is what they are treating. */
    private static float arm(HealthState medic, boolean rightHanded, boolean own, BodyPart part) {
        boolean right = part == BodyPart.RIGHT_UPPER_ARM || part == BodyPart.RIGHT_FOREARM;
        boolean left = part == BodyPart.LEFT_UPPER_ARM || part == BodyPart.LEFT_FOREARM;
        boolean worksRight = rightHanded != (own && (rightHanded ? right : left));
        return medic.armFunction(worksRight) * (worksRight == rightHanded ? 1 : 0.85F);
    }

    public static Trouble worst(HealthState medic, boolean rightHanded, boolean own, BodyPart part) {
        Trouble[] all = {new Trouble("pain", medic.pain * 0.006F),
                new Trouble("head", medic.brain.cte * 0.005F + medic.brain.concussion * 0.005F + medic.brain.lobe(Lobe.CEREBELLUM) * 0.005F + medic.brain.axonal * 0.005F),
                new Trouble("withdrawal", medic.inWithdrawal() ? 0.4F : 0), new Trouble("adrenaline", medic.drug(Drug.EPINEPHRINE) * 0.003F),
                new Trouble("drowsy", Math.max((100 - medic.consciousness) * 0.005F, (35 - medic.vigor()) * 0.012F)),
                new Trouble("cold", Mth.clamp(35.5F - medic.temperature, 0, 3) * 0.13F), new Trouble("eyes", (medic.leftEye + medic.rightEye) * 0.0035F),
                new Trouble("delirious", medic.brain.delirium * 0.007F), new Trouble("arm", (1 - arm(medic, rightHanded, own, part)) * 0.5F)};
        Trouble worst = all[0];
        for (Trouble each : all) if (each.amount > worst.amount) worst = each;
        return worst;
    }

    /** From 1, at their best, down to 0.55. */
    public static float of(HealthState medic, boolean rightHanded, boolean own, BodyPart part) {
        float worst = worst(medic, rightHanded, own, part).amount;
        return 1 - 0.45F * Mth.clamp(Math.max(worst, medic.tremor()), 0, 1);
    }
}
