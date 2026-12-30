package com.catastrophic.health;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * What grows in a wound. Each spreads, rots and heats the body in its own way and answers to other drugs. Under the
 * lens of the culture kit some look like others: only a full-scale examination gives them their name.
 */
public enum Strain {
    /** Chains of beads. From ordinary cuts. */
    STREPTOCOCCUS(1, 1, 0.8F, null),
    /** Bunches of beads. From skin and used needles, shrugs off the simple drugs. */
    STAPHYLOCOCCUS(1.15F, 0.8F, 1, null),
    /** Slim rods with a tail. From water and burns. */
    PSEUDOMONAS(1.3F, 0.9F, 1.1F, null),
    /** Fat rods with a spore at one end. From soil and dead tissue, fast and rotten, and hardly any fever to warn of it. */
    CLOSTRIDIUM(1.7F, 0.35F, 3, null),
    /** The same beads as its cousin, but nearly nothing kills it. */
    RESISTANT_STAPHYLOCOCCUS(1.2F, 1.1F, 1.2F, STAPHYLOCOCCUS),
    /** Curved rods from warm sea water. A wound is lost within a day. */
    VIBRIO(2.6F, 1.3F, 2.4F, PSEUDOMONAS),
    /** Not a bacterium at all but a mould. Its threads and spores pass for rods, and antibiotics feed it. */
    MUCOR(1.4F, 0.5F, 2.6F, CLOSTRIDIUM);

    public static final Strain[] ALL = values();
    /** What the culture kit can tell apart. */
    public static final Strain[] LOOKS = {STREPTOCOCCUS, STAPHYLOCOCCUS, PSEUDOMONAS, CLOSTRIDIUM};

    /** How fast it spreads. */
    final float growth;
    /** How hot it makes the body. */
    final float fever;
    /** How fast it kills the tissue it lives in. */
    final float rot;
    /** What it is taken for under a simple lens. */
    public final Strain look;

    Strain(float growth, float fever, float rot, @Nullable Strain look) {
        this.growth = growth;
        this.fever = fever;
        this.rot = rot;
        this.look = look == null ? this : look;
    }

    public Component label() {
        return Component.translatable("strain.catastrophic." + name().toLowerCase(Locale.ROOT));
    }

    /** What can be seen of it, without a name. */
    public Component shape() {
        return Component.translatable("strain.catastrophic." + look.name().toLowerCase(Locale.ROOT) + ".look");
    }
}
