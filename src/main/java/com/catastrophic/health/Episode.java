package com.catastrophic.health;

import com.catastrophic.Config;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

/**
 * A crisis that the player fights in real time. Grip starts above half, every episode pulls it down in its own way, and
 * the right response pushes it up: full means it passes, empty means it wins. Friends can push along.
 */
public enum Episode {
    ARTERIAL_SPURT(Response.PRESS, 5, 20, true, (s, a) -> bleeding(s) > 0.3F ? 1.6F + 2 * a.exertion() : 0,
            s -> s.blood -= 0.006F,
            (s, r) -> worstBleed(s).bleed *= 0.4F,
            (s, r) -> worstBleed(s).bleed = Math.min(2, worstBleed(s).bleed + 0.15F)),
    PANIC(Response.BREATHE, 4, 60, false, (s, a) -> s.dread() * 1.5F + (s.rush > 30 || s.pain > 45 || s.stress > 50 ? 0.12F + s.stress * 0.004F + s.brain.lobe(Lobe.FRONTAL) * 0.004F : 0),
            s -> s.rush = Math.max(s.rush, 25),
            (s, r) -> { s.rush = 0; s.pain = Math.max(0, s.pain - 10); },
            (s, r) -> s.consciousness = Math.min(s.consciousness, 15)),
    /** Comes from a bite that went the wrong way, and from nothing else. The server starts it. */
    CHOKING(Response.COUGH, 5, 30, true, (s, a) -> 0,
            s -> s.oxygen = Math.max(30, s.oxygen - 0.9F),
            (s, r) -> {
                s.oxygen = Math.min(99, s.oxygen + 10);
                s.events.add(MedicalEvent.COUGHED);
            },
            (s, r) -> { s.oxygen = Math.max(25, s.oxygen - 22); s.shock = Math.min(95, s.shock + 6); }),
    NAUSEA(Response.SWALLOW, 5, 45, false, (s, a) -> (s.brain.concussion > 30 ? 0.15F : 0) + (s.toxins > 30 ? 0.3F : 0) + (s.opioidEffect() > 40 ? 0.2F : 0),
            s -> {},
            (s, r) -> {},
            (s, r) -> { s.toxins = Math.max(0, s.toxins - 14); s.pain = Math.min(100, s.pain + 5); s.events.add(MedicalEvent.VOMITED); }),
    NOSEBLEED(Response.PINCH, 3, 15, false, (s, a) -> (s.brain.concussion > 25 || s.viscosity < -35 ? 0.1F : 0) + s.hypertension() * 0.5F + s.lacking(Nutrient.VITAMIN_C) * 0.25F,
            s -> s.blood -= 0.0012F,
            (s, r) -> {},
            (s, r) -> s.limb(BodyPart.HEAD).bleed = Math.min(2, s.limb(BodyPart.HEAD).bleed + 0.07F)),
    CRAMP(Response.STRETCH, 4, 40, false, (s, a) -> a.exertion() > 0.5F && (s.blood < 4.3F || s.temperature > 38.5F || a.nourishment() < 0.3F || s.dry() > 0.2F) ? 0.5F : s.illness(Illness.TETANUS) > 45 ? 0.4F : 0,
            s -> s.pain = Math.min(100, s.pain + 1),
            (s, r) -> {},
            (s, r) -> { LimbState leg = s.limb(r.nextBoolean() ? BodyPart.LEFT_SHIN : BodyPart.RIGHT_SHIN); leg.muscle = Math.max(0, leg.muscle - 14); s.sprawled = 2; }),
    ANGINA(Response.STILL, 4.5F, 60, false, (s, a) -> Math.max(0, 70 - s.organ(Organ.HEART)) * 0.012F + Math.max(0, s.viscosity - 45) * 0.008F,
            s -> s.pain = Math.min(100, s.pain + 1.5F),
            (s, r) -> {},
            (s, r) -> {
                s.setOrgan(Organ.HEART, Math.max(5, s.organ(Organ.HEART) - 22));
                s.events.add(MedicalEvent.HEART_ATTACK);
                if (r.nextFloat() < 0.4F) s.fibrillate(5);
            }),
    PALPITATIONS(Response.CATCH, 4, 30, false, (s, a) -> s.fibrillation > 0 ? 0 : s.heartRate > 150 || s.drug(Drug.EPINEPHRINE) > 50 ? 0.5F : Math.max(0, s.daysAwake() - 8.5F) * 0.2F,
            s -> s.heartRate = Math.min(235, s.heartRate + 10),
            (s, r) -> s.rhythmGuard = Math.max(s.rhythmGuard, 40),
            (s, r) -> s.fibrillate(1)),
    /** Comes before a seizure. Physiology starts it. */
    SEIZURE_AURA(Response.FOCUS, 5, 60, true, (s, a) -> 0,
            s -> {},
            (s, r) -> s.brain.epilepsy = Math.max(0, s.brain.epilepsy - 6),
            (s, r) -> { s.brain.seizure = 8 + r.nextInt(8); s.events.add(MedicalEvent.SEIZURE); }),
    MIGRAINE(Response.DARK, 2.2F, 150, false, (s, a) -> (s.brain.concussion > 20 ? 0.08F : 0) + s.brain.cte * 0.002F + s.brain.lobe(Lobe.OCCIPITAL) * 0.004F + s.hypertension() * 0.3F + (s.dry() > 0.4F ? 0.1F : 0),
            s -> s.pain = Math.min(100, s.pain + (s.pain < 45 ? 1.5F : 0)),
            (s, r) -> s.pain = Math.max(0, s.pain - 15),
            (s, r) -> { s.brain.concussion = Math.min(100, s.brain.concussion + 6); s.events.add(MedicalEvent.VOMITED); }),
    VERTIGO(Response.BALANCE, 5, 90, false, (s, a) -> s.brain.lobe(Lobe.CEREBELLUM) * 0.012F + (s.brain.concussion > 30 ? 0.12F : 0),
            s -> {},
            (s, r) -> {},
            (s, r) -> { s.sprawled = 5; s.brain.concussion = Math.min(100, s.brain.concussion + 3); }),
    FAINTNESS(Response.RISE, 5, 45, true, (s, a) -> (s.systolic < 80 ? 0.8F : 0) + (s.dry() > 0.6F ? 0.3F : 0) + (s.shock > 40 ? 0.4F : 0) + (s.respiration > 32 && s.oxygen < 86 ? 0.35F : 0),
            s -> {},
            (s, r) -> { s.systolic += 12; s.rush = Math.max(s.rush, 30); },
            (s, r) -> s.consciousness = Math.min(s.consciousness, 12)),
    STROKE(Response.LOPSIDED, 4.5F, 180, true, (s, a) -> Math.max(0, s.viscosity - 55) * 0.008F + Math.max(0, s.hypertension() - 0.3F) * 0.6F,
            s -> s.brain.aphasia = Math.max(s.brain.aphasia, 35),
            (s, r) -> s.brain.hurt(Lobe.ALL[r.nextInt(Lobe.ALL.length)], 12),
            (s, r) -> {
                s.brain.hurt(Lobe.ALL[r.nextInt(Lobe.ALL.length)], 50);
                s.brain.hurt(Lobe.PARIETAL, 35);
                s.brain.aphasia = Math.min(100, s.brain.aphasia + 35);
                s.brain.integrity = Math.max(1, s.brain.integrity - 14);
                s.events.add(MedicalEvent.STROKE);
            }),
    /** Set off by a sting or a drug. Epinephrine ends it. */
    ANAPHYLAXIS(Response.GASP, 5.5F, 60, true, (s, a) -> 0,
            s -> s.oxygen = Math.max(30, s.oxygen - 0.7F),
            (s, r) -> {},
            (s, r) -> { s.oxygen = Math.max(25, s.oxygen - 30); s.shock = Math.min(95, s.shock + 25); }),
    LOW_SUGAR(Response.EAT, 1.6F, 60, false, (s, a) -> s.lacking(Nutrient.SUGAR) > 0.15F ? 0.3F + s.lacking(Nutrient.SUGAR) * 0.9F : 0,
            s -> {},
            (s, r) -> {},
            (s, r) -> s.consciousness = Math.min(s.consciousness, 15)),
    SHIVERING(Response.RUB, 4, 30, false, (s, a) -> s.temperature < 35.3F && s.warmth <= 0 ? 0.8F : 0,
            s -> {},
            (s, r) -> s.temperature += 0.5F,
            (s, r) -> s.temperature -= 0.3F),
    PHANTOM_PAIN(Response.MIRROR, 3, 60, false, (s, a) -> missingLimb(s) ? 0.15F : 0,
            s -> s.pain = Math.min(100, s.pain + 1.5F),
            (s, r) -> s.pain = Math.max(0, s.pain - 20),
            (s, r) -> s.pain = Math.min(100, s.pain + 25)),
    DELIRIUM(Response.TRUTH, 4, 240, false, (s, a) -> (s.temperature > 39.5F || s.sepsis > 30 ? 0.35F : 0) + Math.max(0, s.brain.delirium - 50) * 0.008F,
            s -> {},
            (s, r) -> s.brain.delirium = Math.max(0, s.brain.delirium - 12),
            (s, r) -> { s.brain.delirium = Math.max(s.brain.delirium, 45 + s.brain.delirium * 0.4F); s.consciousness = Math.min(s.consciousness, 45); s.brain.amnesia = Math.min(100, s.brain.amnesia + 10); s.events.add(MedicalEvent.MEMORY_LAPSE); }),
    /** The last breath is used up, and the chest wants the next one, whatever there is to breathe. */
    DROWNING(Response.HOLD, 5, 60, true, (s, a) -> a.drowning() ? 60 : 0,
            s -> {},
            (s, r) -> s.oxygen = Math.min(99, s.oxygen + 4),
            (s, r) -> { s.lungWater = Math.min(100, s.lungWater + 28); s.stress = Math.min(100, s.stress + 20); s.events.add(MedicalEvent.WATER_INHALED); }),
    /** The only one for the unconscious: holding on slows what the brain loses. */
    FADING(Response.BEAT, 6, 1, true, (s, a) -> s.brainPerfusion() < 0.6F ? 40 : 0, s -> {}, (s, r) -> {}, (s, r) -> {});

    public static final Episode[] ALL = values();
    /** What one perfect half second adds. */
    private static final float PUSH = 4.6F;
    /** Crises are rare: a cause has to last. */
    private static final float SELDOM = 0.5F;

    public final Response response;
    /** Grip lost per second. */
    private final float pull;
    /** Seconds it is still felt after it was lost. */
    final float echo;
    /** Does not wait for the pause between episodes. */
    final boolean urgent;
    private final Cause cause;
    private final java.util.function.Consumer<HealthState> during;
    private final Ending won;
    private final Ending lost;

    Episode(Response response, float pull, float echo, boolean urgent, Cause cause, java.util.function.Consumer<HealthState> during, Ending won, Ending lost) {
        this.response = response;
        this.pull = pull;
        this.echo = echo;
        this.urgent = urgent;
        this.cause = cause;
        this.during = during;
        this.won = won;
        this.lost = lost;
    }

    /** How close it comes per minute: at 1 the crisis is there after a minute or two. */
    private interface Cause {
        float perMinute(HealthState s, Physiology.Surroundings around);
    }

    private interface Ending {
        void run(HealthState s, RandomSource random);
    }

    private boolean forTheUnconscious() {
        return this == FADING;
    }

    /** Death itself is at the door, so it does not follow the settings. */
    private boolean unavoidable() {
        return this == FADING || this == DROWNING;
    }

    /**
     * One step of whatever is going on, or the start of something new. Nothing starts by chance: each crisis has causes,
     * which bring it closer as long as they last. Without a random source nothing starts or ends.
     */
    static void step(HealthState s, Physiology.Surroundings around, @Nullable RandomSource random) {
        if (random == null) return;
        Episode now = s.episode;
        if (now != null) {
            if (now.forTheUnconscious() != s.unconscious || s.arrested && !s.unconscious || s.brain.seizure > 0) s.endEpisode(false, true);
            else now.advance(s, around, random);
            return;
        }
        s.episodeRest = Math.max(0, s.episodeRest - Physiology.STEP);
        if (s.brain.seizure > 0) return;
        for (Episode episode : ALL) {
            if (episode.forTheUnconscious() != s.unconscious) continue;
            float cause = episode.cause.perMinute(s, around) * s.course() * SELDOM * (1 - s.relief(episode)) * (episode.unavoidable() ? 1 : Config.of(Config.CRISES));
            boolean due = s.build(episode, cause);
            float rest = episode.unavoidable() ? 0 : episode.urgent ? s.episodeRest - Config.CRISIS_REST.get() * 0.67F : s.episodeRest;
            if (!due || cause <= 0 || rest > 0 || s.travelling() && !episode.unavoidable() && !(episode == PANIC && s.panicking) || s.busy && !episode.forTheUnconscious()) continue;
            s.begin(episode);
            return;
        }
    }

    private void advance(HealthState s, Physiology.Surroundings around, RandomSource random) {
        during.accept(s);
        // Hidden behind a panel nobody can answer it, so it holds still.
        s.grip += s.relief(this) * 7 * Physiology.STEP;
        if (!s.busy || forTheUnconscious()) s.grip -= pull * Hardship.pull(s.hardship) * Physiology.STEP;
        if (this == ANAPHYLAXIS && s.drug(Drug.EPINEPHRINE) > 30
                || this == PALPITATIONS && s.fibrillation > 0 || this == DROWNING && !around.drowning()) s.grip = 100;
        if (forTheUnconscious()) {
            s.grip = Math.max(0, Math.min(100, s.grip));
        } else if (s.grip >= 100) {
            won.run(s, random);
            s.endEpisode(true, false);
        } else if (s.grip <= 0) {
            lost.run(s, random);
            s.endEpisode(false, false);
        }
    }

    /** @param quality from -1 (makes it worse) to 1, over half a second. @param own false for a friend, who helps a little less */
    public static void respond(HealthState s, float quality, boolean own) {
        if (s.episode == null || s.episode.response == Response.EAT) return;
        // Not cut off at 100: the next step takes its pull away before it looks.
        s.grip += quality * PUSH * (own ? 1 : 0.65F);
    }

    private String key() {
        return "episode.catastrophic." + name().toLowerCase(java.util.Locale.ROOT);
    }

    /** How it feels, not what it is called or where it leads. */
    public Component feeling() {
        return Component.translatable(key());
    }

    public Component ending(boolean well) {
        return Component.translatable(key() + (well ? ".won" : ".lost"));
    }

    private static LimbState worstBleed(HealthState s) {
        BodyPart worst = BodyPart.THORAX;
        for (BodyPart part : BodyPart.ALL) if (s.bleedRate(part) > s.bleedRate(worst)) worst = part;
        return s.limb(worst);
    }

    private static float bleeding(HealthState s) {
        float worst = 0;
        for (BodyPart part : BodyPart.ALL) worst = Math.max(worst, s.bleedRate(part));
        return worst;
    }

    private static boolean missingLimb(HealthState s) {
        for (BodyPart part : BodyPart.ALL) if (s.limb(part).severed && !s.limb(part).prosthesis) return true;
        return false;
    }
}
