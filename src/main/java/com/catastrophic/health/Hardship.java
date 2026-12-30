package com.catastrophic.health;

import com.catastrophic.Config;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;

/**
 * How hard the mod is, read from the world's own difficulty: 1 on Normal, and every other level as a multiple of it.
 * The first days of a world are milder, see Config. Half of it goes into how deep an injury is and half into how fast it runs its course, so that together they make the whole.
 */
public final class Hardship {
    public static final float NORMAL = 1;
    private static final long DAY = 24000;

    private Hardship() {}

    /** 0 on Peaceful, where the mod does nothing. */
    public static float of(Level level) {
        Difficulty difficulty = level.getDifficulty();
        if (difficulty == Difficulty.PEACEFUL) return 0;
        long day = level.getDayTime() / DAY;
        if (level.getLevelData().isHardcore()) return Config.of(Config.HARDCORE) * early(day, Config.of(Config.EARLY_HARDCORE));
        return switch (difficulty) {
            case EASY -> Config.of(Config.EASY) * early(day, Config.of(Config.EARLY_EASY));
            case HARD -> Config.of(Config.HARD) * early(day, Config.of(Config.EARLY_HARD));
            default -> Config.of(Config.NORMAL) * early(day, Config.of(Config.EARLY_NORMAL));
        };
    }

    /** How much of the difficulty a day of the world has, the first being 0. @param first the share on that day */
    public static float early(long day, float first) {
        int days = Config.EARLY_DAYS.get();
        return day >= days ? 1 : Mth.lerp((float) day / days, first, 1);
    }

    /** Whether bodies are left to vanilla here. */
    public static boolean off(Level level) {
        return level.getDifficulty() == Difficulty.PEACEFUL;
    }

    /** How forgiving the minigames are: 1.36 on Easy, 0.66 in Hardcore. A hand can only be so steady, so it changes less than the rest. */
    public static float margin(Level level) {
        return (float) Math.pow(Math.max(0.3F, of(level)), -0.3) * Config.of(Config.MARGIN);
    }

    /** How hard a crisis pulls. Never so hard that a perfect answer loses. */
    static float pull(float hardship) {
        return 1.12F * Mth.clamp((float) Math.pow(hardship, 0.25), 0.75F, 1.3F) * Config.of(Config.CRISIS_PULL);
    }

    /** What vanilla has already done to a blow that follows the difficulty, so that it does not count twice. */
    public static float vanilla(Level level) {
        // shortcut: vanilla softens weak blows less than strong ones on Easy, this is the middle, look at the unarmoured blow when that matters
        return level.getDifficulty() == Difficulty.EASY ? 0.7F : level.getDifficulty() == Difficulty.HARD ? 1.5F : 1;
    }
}
