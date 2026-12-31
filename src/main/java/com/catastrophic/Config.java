package com.catastrophic;

import com.catastrophic.health.Journey;
import net.minecraft.util.Mth;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Per-world settings, in serverconfig/catastrophic-server.toml or under "World" behind the button "Config" in the mod
 * list. The server sends them to every client and has the last word. How hard the mod is starts from the world's
 * difficulty, see Hardship.
 */
public final class Config {
    // The first six have no section, because worlds from before 1.4 have them there.
    public static final ForgeConfigSpec.DoubleValue TRAUMA;
    public static final ForgeConfigSpec.DoubleValue HEAD_TRAUMA_CHANCE;
    public static final ForgeConfigSpec.BooleanValue INSTANT_DEATH;
    public static final ForgeConfigSpec.BooleanValue DISMEMBERMENT;
    public static final ForgeConfigSpec.DoubleValue HEALING;
    public static final ForgeConfigSpec.BooleanValue HALLUCINATIONS;

    public static final ForgeConfigSpec.DoubleValue EASY, NORMAL, HARD, HARDCORE;
    public static final ForgeConfigSpec.IntValue EARLY_DAYS;
    public static final ForgeConfigSpec.DoubleValue EARLY_EASY, EARLY_NORMAL, EARLY_HARD, EARLY_HARDCORE;
    public static final ForgeConfigSpec.DoubleValue MARGIN, MALPRACTICE;

    public static final ForgeConfigSpec.DoubleValue BLEEDING, PAIN, BRAIN_INJURY, BLOOD_PRESSURE, REVIVAL;
    public static final ForgeConfigSpec.DoubleValue WEATHER, SEASONS, THIN_AIR, THIRST, DEHYDRATION, NUTRITION, SLEEPINESS, IMPROVISATION;
    public static final ForgeConfigSpec.DoubleValue WOUND_INFECTION, INFECTION_SPEED, ILLNESS, ILLNESS_SPEED;
    public static final ForgeConfigSpec.BooleanValue SPREADING;
    public static final ForgeConfigSpec.BooleanValue WANDERING, STRAYING;
    public static final ForgeConfigSpec.BooleanValue OWN_EFFECTS;
    public static final ForgeConfigSpec.BooleanValue JADE_FORGETS;
    public static final ForgeConfigSpec.BooleanValue JADE_BLIND;
    public static final ForgeConfigSpec.BooleanValue JADE_DETAILS;
    public static final ForgeConfigSpec.DoubleValue CRISES, CRISIS_PULL, CHOKING;
    public static final ForgeConfigSpec.IntValue CRISIS_REST;
    public static final ForgeConfigSpec.DoubleValue DRUG_STRENGTH, ADDICTION, PANIC;
    public static final ForgeConfigSpec.IntValue TRIP, WAVES;
    public static final ForgeConfigSpec.DoubleValue MANUAL_EXPERIENCE;
    public static final ForgeConfigSpec.BooleanValue EMPTY_HANDS, JADE_MIXES;
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    static {
        TRAUMA = times("traumaMultiplier", "How badly every hit injures the body, on top of the world's difficulty.");
        HEAD_TRAUMA_CHANCE = number("headHitChance", 1, 0, 1, "Chance that a hit to the head stays a hit to the head. Lower it for fewer brain injuries.");
        INSTANT_DEATH = flag("instantDeath", true, "Whether a single very heavy hit can kill at once: decapitation, a broken neck, a crushed skull or chest, a blast.");
        DISMEMBERMENT = flag("dismemberment", true, "Whether heavy cuts and blasts can take off arms and legs. Amputation with a saw always works.");
        HEALING = times("healingSpeed", "How fast wounds, bones and organs heal by themselves.");
        HALLUCINATIONS = flag("hallucinations", true, "Whether hurt minds see and hear things that are not there.");

        BUILDER.push("difficulty");
        EASY = number("easy", 0.36, 0, 20, "How hard the mod is on Easy. Peaceful turns it off.");
        NORMAL = number("normal", 1, 0, 20, "How hard the mod is on Normal.");
        HARD = number("hard", 2, 0, 20, "How hard the mod is on Hard.");
        HARDCORE = number("hardcore", 4, 0, 20, "How hard the mod is in Hardcore.");
        EARLY_DAYS = whole("earlyDays", 3, 0, 100, "How many days of a new world are milder. The day after them has the full difficulty. 0 turns this off.");
        EARLY_EASY = number("firstDayEasy", 0.35, 0, 1, "Share of the difficulty on the first day of an Easy world. It grows from day to day.");
        EARLY_NORMAL = number("firstDayNormal", 0.45, 0, 1, "Share of the difficulty on the first day of a Normal world.");
        EARLY_HARD = number("firstDayHard", 0.6, 0, 1, "Share of the difficulty on the first day of a Hard world.");
        EARLY_HARDCORE = number("firstDayHardcore", 0.75, 0, 1, "Share of the difficulty on the first day of a Hardcore world.");
        MARGIN = number("minigameMargin", 1, 0.3, 3, "How forgiving the treatment minigames are. Higher is easier.");
        MALPRACTICE = times("malpractice", "How much harm a badly done treatment does.");
        BUILDER.pop().push("injuries");
        BLEEDING = times("bleeding", "How fast wounds bleed.");
        PAIN = times("pain", "How much everything hurts.");
        BRAIN_INJURY = times("brainInjury", "How much a blow does to the brain.");
        BLOOD_PRESSURE = times("bloodPressure", "How much too low and too high a blood pressure do to the body.");
        REVIVAL = times("revival", "How likely chest compressions and epinephrine start a heart again.");
        BUILDER.pop().push("body");
        WEATHER = times("weather", "How strongly heat and cold act on the body. 0 turns them off.");
        SEASONS = times("seasons", "How much the time of year warms and cools the air, with the mod Serene Seasons. 0 turns it off.");
        THIN_AIR = times("thinAir", "How much air is missing at a height and in other dimensions. 0 turns it off.");
        THIRST = times("thirst", "How fast the body loses water. 0 turns thirst off.");
        DEHYDRATION = times("dehydration", "How much missing water harms the body.");
        NUTRITION = times("nutrition", "How fast the body uses up the sugar, protein, iron and vitamin C from food. 0 turns nutrition off.");
        SLEEPINESS = times("sleepiness", "How fast sleeplessness adds up. 0 turns it off.");
        IMPROVISATION = times("improvisation", "How good ordinary things are when they stand in for medical ones: a belt, a stick, honey. 0 turns it off.");
        BUILDER.pop().push("infections");
        WOUND_INFECTION = times("woundInfection", "How likely open wounds, frostbite and dead tissue become infected. 0 turns it off.");
        INFECTION_SPEED = times("infectionSpeed", "How fast an infected wound gets worse. At 1 it takes days.");
        SPREADING = flag("spreading", true, "Whether an untreated infection moves on to the next part of the body.");
        ILLNESS = times("illness", "How likely the body catches an illness from water, food, bites, insects, spores and other players. 0 turns it off.");
        ILLNESS_SPEED = times("illnessSpeed", "How fast an illness runs its course. At 1 it takes days.");
        BUILDER.pop().push("crises");
        CRISES = times("crises", "How fast a crisis on the screen builds up while its cause lasts. 0 turns crises off, except holding on to life.");
        CRISIS_REST = whole("pause", 240, 0, 7200, "Seconds of rest after a crisis. The dangerous ones wait a third as long.");
        CRISIS_PULL = number("strength", 1, 0.1, 1.1, "How hard a crisis is to win.");
        CHOKING = number("choking", 0.004, 0, 1, "Chance of choking on each thing eaten.");
        BUILDER.pop().push("drugs");
        DRUG_STRENGTH = number("strength", 1, 0.1, 5, "How strongly a dose of any drug works.");
        ADDICTION = times("addiction", "How fast the body gets used to drugs, so that a dose does less and less, and misses them afterwards. 0 turns it off.");
        TRIP = whole("psychedelicWaveSeconds", 240, 5, 600, "The longest that one wave of a psychedelic can bend the picture, in seconds.");
        WAVES = whole("psychedelicWaves", Journey.MOST_WAVES, 1, Journey.MOST_WAVES, "The most waves a psychedelic can come in. Each is stronger than the one before.");
        STRAYING = flag("psychedelicsWalk", true, "Whether the legs go their own way on a psychedelic, now and then, even over edges.");
        PANIC = number("psychedelicPanic", 0.4, 0, 1, "The chance that a psychedelic brings panic, twice as high on frayed nerves. It stays, and with it the weakness, until the drug has left the blood.");
        BUILDER.pop().push("other");
        MANUAL_EXPERIENCE = times("manualExperience", "How much experience the chapters of the medical manual need. 0 opens all of them.");
        EMPTY_HANDS = flag("lostHandsHoldNothing", true, "Whether a hand that is gone can hold nothing.");
        WANDERING = flag("lapsesWalk", true, "Whether the legs go on by themselves while memory is missing. They walk like any player and stop at edges, fire and walls.");
        BUILDER.pop().push("jade");
        JADE_FORGETS = flag("forgets", true, "Whether Jade forgets the names and pictures that the player has forgotten.");
        JADE_MIXES = flag("mixesUp", true, "Whether Jade reads wrong names to a player who sees things that are not there.");
        JADE_BLIND = flag("blind", true, "Whether Jade goes dark when the player is blind, unconscious or not all there.");
        JADE_DETAILS = flag("details", true, "Whether Jade and its add-ons, such as Jade Addons, show nothing but names to a player who forgets, sees things, sees badly or is barely awake.");
        BUILDER.pop().push("players");
        OWN_EFFECTS = flag("mayReduceEffects", true, "Whether players may turn down effects, camera motion and the sounds of their own body for themselves. The game's own accessibility options always count.");
        SPEC = BUILDER.pop().build();
    }

    private Config() {}

    private static ForgeConfigSpec.DoubleValue number(String key, double usual, double least, double most, String comment) {
        return BUILDER.comment(comment).defineInRange(key, usual, least, most);
    }

    private static ForgeConfigSpec.DoubleValue times(String key, String comment) {
        return number(key, 1, 0, 10, comment);
    }

    private static ForgeConfigSpec.IntValue whole(String key, int usual, int least, int most, String comment) {
        return BUILDER.comment(comment).defineInRange(key, usual, least, most);
    }

    private static ForgeConfigSpec.BooleanValue flag(String key, boolean usual, String comment) {
        return BUILDER.comment(comment).define(key, usual);
    }

    public static float of(ForgeConfigSpec.DoubleValue value) {
        return value.get().floatValue();
    }

    /** What is left of a share once a setting has scaled the part that is missing: at 0 nothing is missing. */
    public static float missing(float share, ForgeConfigSpec.DoubleValue value) {
        return Mth.clamp(1 - (1 - share) * of(value), 0, 1);
    }
}
