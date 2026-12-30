package com.catastrophic.health;

import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

public enum BodyPart {
    HEAD(null), THORAX(null), ABDOMEN(null),
    LEFT_UPPER_ARM(null), LEFT_FOREARM(LEFT_UPPER_ARM),
    RIGHT_UPPER_ARM(null), RIGHT_FOREARM(RIGHT_UPPER_ARM),
    LEFT_THIGH(null), LEFT_SHIN(LEFT_THIGH), LEFT_FOOT(LEFT_SHIN),
    RIGHT_THIGH(null), RIGHT_SHIN(RIGHT_THIGH), RIGHT_FOOT(RIGHT_SHIN);

    public static final BodyPart[] ALL = values();

    /** The part this one gets its blood through; null for parts next to the trunk. */
    @Nullable
    public final BodyPart upstream;

    BodyPart(@Nullable BodyPart upstream) {
        this.upstream = upstream;
    }

    public boolean isLimb() {
        return ordinal() >= LEFT_UPPER_ARM.ordinal();
    }

    public boolean isLeg() {
        return ordinal() >= LEFT_THIGH.ordinal();
    }

    /** Hands and feet: the first to freeze and the last to get blood. */
    public boolean outermost() {
        return this == LEFT_FOOT || this == RIGHT_FOOT || this == LEFT_FOREARM || this == RIGHT_FOREARM;
    }

    /** Whether the two parts grow together, so that an infection can walk from one to the other. */
    public boolean touches(BodyPart other) {
        return inwards() == other || other.inwards() == this;
    }

    @Nullable
    private BodyPart inwards() {
        return upstream != null ? upstream : this == THORAX ? null : isLeg() ? ABDOMEN : THORAX;
    }

    /** True if blood for this part passes through the other one, or if they are the same. */
    public boolean isAtOrBelow(BodyPart other) {
        for (BodyPart p = this; p != null; p = p.upstream) if (p == other) return true;
        return false;
    }

    public Component label() {
        return Component.translatable("part.catastrophic." + name().toLowerCase(java.util.Locale.ROOT));
    }
}
