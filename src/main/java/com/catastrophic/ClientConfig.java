package com.catastrophic;

import net.minecraftforge.common.ForgeConfigSpec;

/** What each player may set for themselves: only how things look and sound, never how hard they are. It is in config/catastrophic-client.toml, behind the gear in a minigame or the button "Config" in the mod list. The server has the last word on everything but volume, units and instructions. */
public final class ClientConfig {
    public static final ForgeConfigSpec.BooleanValue REDUCED_EFFECTS;
    public static final ForgeConfigSpec.DoubleValue CAMERA_MOTION;
    public static final ForgeConfigSpec.DoubleValue VOLUME;
    public static final ForgeConfigSpec.BooleanValue PERSISTENT_INSTRUCTIONS;
    public static final ForgeConfigSpec.BooleanValue BREATHING;
    public static final ForgeConfigSpec.BooleanValue HEARTBEAT;
    public static final ForgeConfigSpec.BooleanValue FAHRENHEIT;
    public static final ForgeConfigSpec SPEC;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder().push("accessibility");
        REDUCED_EFFECTS = builder.comment("Fewer particles, no flashes and no flicker, in minigames and in what a hurt brain sees.")
                .define("reducedEffects", false);
        CAMERA_MOTION = builder.comment("Sway, tilt and shaking of the camera and of minigames, on top of the vanilla distortion setting. 0 turns it off.")
                .defineInRange("cameraMotion", 1.0, 0.0, 1.0);
        VOLUME = builder.comment("Volume of minigames, the health panel and the player's own body.")
                .defineInRange("soundVolume", 1.0, 0.0, 1.0);
        PERSISTENT_INSTRUCTIONS = builder.comment("Keeps full instructions on the screen for the whole minigame.")
                .define("persistentInstructions", false);
        BREATHING = builder.comment("The sound of the player's own breath after running and other hard work.")
                .define("breathingSounds", true);
        HEARTBEAT = builder.comment("The sound of the player's own heart when it races or fails.")
                .define("heartbeatSounds", true);
        FAHRENHEIT = builder.comment("Shows temperatures in degrees Fahrenheit instead of Celsius.")
                .define("fahrenheit", false);
        SPEC = builder.pop().build();
    }

    private ClientConfig() {}

    /** Writes what has been set to the file. */
    public static void save() {
        SPEC.save();
    }

    /** Whether the server leaves the looks to its players. If it does not, whatever stands in their file counts for nothing. */
    public static boolean own() {
        return !Config.SPEC.isLoaded() || Config.OWN_EFFECTS.get();
    }

    public static boolean reducedEffects() {
        return own() && REDUCED_EFFECTS.get();
    }

    public static float cameraMotion() {
        return own() ? CAMERA_MOTION.get().floatValue() : 1;
    }

    public static boolean breathing() {
        return !own() || BREATHING.get();
    }

    public static boolean heartbeat() {
        return !own() || HEARTBEAT.get();
    }

    /** A temperature the way this player reads it. @param celsius what the simulation calculates in */
    public static String degrees(float celsius) {
        return String.format(java.util.Locale.ROOT, FAHRENHEIT.get() ? "%.1f°F" : "%.1f°C", FAHRENHEIT.get() ? celsius * 1.8F + 32 : celsius);
    }
}
