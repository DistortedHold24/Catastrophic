package com.catastrophic.health;

import net.minecraft.network.chat.Component;

/** Organs with their own health. The brain is an organ too, but lives in {@link BrainState}. */
public enum Organ {
    HEART(BodyPart.THORAX), LEFT_LUNG(BodyPart.THORAX), RIGHT_LUNG(BodyPart.THORAX), SPINE(BodyPart.THORAX),
    LIVER(BodyPart.ABDOMEN), KIDNEYS(BodyPart.ABDOMEN), STOMACH(BodyPart.ABDOMEN);

    public static final Organ[] ALL = values();

    /** The part a surgeon has to open to reach it. */
    public final BodyPart cavity;

    Organ(BodyPart cavity) {
        this.cavity = cavity;
    }

    private String key() {
        return "organ.catastrophic." + name().toLowerCase(java.util.Locale.ROOT);
    }

    public Component label() {
        return Component.translatable(key());
    }

    /** What the body loses without it. */
    public Component description() {
        return Component.translatable(key() + ".desc");
    }
}
