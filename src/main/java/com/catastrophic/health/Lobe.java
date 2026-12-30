package com.catastrophic.health;

import net.minecraft.network.chat.Component;

/** Where a brain is hurt decides what its owner sees, hears and does. The client turns each into its own symptoms. */
public enum Lobe {
    /** Impulses act on their own. */
    FRONTAL,
    /** Half of the world goes missing, or falls into pieces. */
    PARIETAL,
    /** Voices, repeated moments, lost names. */
    TEMPORAL,
    /** Colour, motion and parts of the picture drop out. */
    OCCIPITAL,
    /** Balance. */
    CEREBELLUM,
    /** Double vision, a narrowing view, shallow breath. */
    BRAINSTEM;

    public static final Lobe[] ALL = values();

    private String key() {
        return "lobe.catastrophic." + name().toLowerCase(java.util.Locale.ROOT);
    }

    public Component label() {
        return Component.translatable(key());
    }

    public Component description() {
        return Component.translatable(key() + ".desc");
    }
}
