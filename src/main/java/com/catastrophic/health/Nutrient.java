package com.catastrophic.health;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** What food is made of, besides filling the stomach. The order is that of the pictures in nutrients.png. */
public enum Nutrient {
    /** What muscles and mind burn right now. Work uses it up, not time. */
    SUGAR(0),
    /** What wounds are closed with. */
    PROTEIN(12),
    /** What carries the air in the blood. */
    IRON(8),
    /** What holds the skin together. */
    VITAMIN_C(14);

    public static final Nutrient[] ALL = values();
    /** What a body begins with, and one that was saved before it needed any. */
    static final float USUAL = 75;

    /** How much of it is gone after a day, in percent of what the body can hold. */
    final float perDay;

    Nutrient(float perDay) {
        this.perDay = perDay;
    }

    public Component label() {
        return Component.translatable("nutrient.catastrophic." + name().toLowerCase(Locale.ROOT));
    }
}
