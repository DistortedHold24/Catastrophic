package com.catastrophic.health;

import net.minecraft.util.Mth;

/** What each psychedelic does to the mind: how long one wave of it lasts, how many follow, and how deep they go. No two journeys are alike, see HealthState.luck. */
public enum Journey {
    PSILOCYBIN(120, 1, 16, 0.75F, 0.75F),
    LYSERGIDE(100, 3, 30, 0.6F, 1),
    MESCALINE(95, 4, 32, 0.5F, 1.1F),
    /** Not deep. It only lies, see HealthState.hubris. */
    DIMETHYLTRYPTAMINE(80, 1, 10, 0.5F, 0.6F),
    SALVINORIN(75, 1, 10, 1.2F, 1.2F),
    AYAHUASCA(90, 5, 34, 0.55F, 1.3F),
    IBOGAINE(100, 6, 38, 0.45F, 1.6F),
    /** The two that leave nothing of the world. */
    DRAGONFLY(130, 4, 20, 1.3F, 1.5F),
    YOPO(110, 2, 12, 1.45F, 1.5F);

    public static final Journey[] ALL = values();
    /** No journey has more. */
    public static final int MOST_WAVES = 6;

    /** Seconds of one wave, and of the quiet between two. */
    final float seconds, rest;
    final int waves;
    private final float first, last;

    Journey(float seconds, int waves, float rest, float first, float last) {
        this.seconds = seconds;
        this.waves = waves;
        this.rest = rest;
        this.first = first;
        this.last = last;
    }

    /** How deep a wave goes. At 1 nobody finds their way any more. Each goes deeper than the one before. */
    public float depth(int wave) {
        float each = waves > 1 ? (last - first) / (waves - 1) : 0.12F;
        return wave >= MOST_WAVES ? 1.6F : Mth.clamp(first + each * (wave - 1), 0, 1.59F);
    }
}
