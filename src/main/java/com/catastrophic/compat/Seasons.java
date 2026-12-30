package com.catastrophic.compat;

import com.catastrophic.Config;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.fml.ModList;
import sereneseasons.api.season.ISeasonState;
import sereneseasons.api.season.SeasonHelper;

/** With Serene Seasons, the time of year warms and cools the air. */
public final class Seasons {
    private Seasons() {}

    /** How much warmer than usual the time of year makes this place, in degrees Celsius. */
    public static float warmth(Level level, Holder<Biome> biome) {
        // shortcut: only the Overworld, although Serene Seasons can be told to have seasons elsewhere. Its API does not say where.
        if (!ModList.get().isLoaded("sereneseasons") || level.dimension() != Level.OVERWORLD) return 0;
        return Loaded.warmth(level, biome) * Config.of(Config.SEASONS);
    }

    /** The same from the share of the year that is over, which begins in early spring. */
    public static float warmth(float year, boolean tropical) {
        if (tropical) return 0.5F - 2.5F * Mth.cos(year * Mth.TWO_PI); // The dry season is in the middle.
        return 11 * Mth.cos((year - 0.375F) * Mth.TWO_PI) - 4; // From 7 in midsummer to -15 in midwinter.
    }

    /** Apart, so that nobody looks for the other mod when it is not there. */
    private static final class Loaded {
        static float warmth(Level level, Holder<Biome> biome) {
            ISeasonState state = SeasonHelper.getSeasonState(level);
            return Seasons.warmth((float) state.getSeasonCycleTicks() / state.getCycleDuration(), SeasonHelper.usesTropicalSeasons(biome));
        }
    }
}
