package com.catastrophic.health;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * What a body can catch as a whole, from water, food, bites, insects, spores and other people. Each grows in silence
 * first and then over days, while the body learns to fight it. The player feels what it does, and learns its name only
 * from a full-scale examination.
 */
public enum Illness {
    /** From cold, wet days and from others who have it. Passes by itself in a healthy body. */
    INFLUENZA(Kind.VIRUS, 1.6F, 12, 75, 1, 2.4F),
    /** From open water. Empties the body within a day. */
    CHOLERA(Kind.BACTERIUM, 1, 15, 100, 0.8F, 0),
    /** From raw poultry, rotten flesh and eggs. */
    SALMONELLA(Kind.BACTERIUM, 1.4F, 10, 80, 0.9F, 2),
    /** Worms from raw pork, which settle in the muscles. */
    TRICHINOSIS(Kind.PARASITE, 4, 20, 90, 0.35F, 1),
    /** From the insects of hot, wet nights. The fever comes and goes. */
    MALARIA(Kind.PARASITE, 3, 25, 100, 0.3F, 3.6F),
    /** From bites. Silent for days. Once it can be felt, it is too late. */
    RABIES(Kind.VIRUS, 5, 60, 100, 0, 1.2F),
    /** From dirt in a deep wound. Every muscle pulls at once. */
    TETANUS(Kind.BACTERIUM, 2.5F, 30, 100, 0.15F, 0.6F),
    /** Mould that grows in the lungs. */
    ASPERGILLOSIS(Kind.FUNGUS, 4, 20, 100, 0.2F, 1.1F);

    public enum Kind {
        VIRUS, BACTERIUM, PARASITE, FUNGUS;

        public Component label() {
            return Component.translatable("illness.catastrophic.kind." + name().toLowerCase(Locale.ROOT));
        }
    }

    public static final Illness[] ALL = values();

    public final Kind kind;
    /** Days from the first germ to the worst, in a body of middling strength. */
    private final float days;
    /** Below this nothing is felt. */
    private final float silent;
    /** It never gets worse than this. */
    private final float worst;
    /** How well the body learns to fight it. */
    private final float learning;
    /** Degrees at its worst. */
    private final float fever;

    Illness(Kind kind, float days, float silent, float worst, float learning, float fever) {
        this.kind = kind;
        this.days = days;
        this.silent = silent;
        this.worst = worst;
        this.learning = learning;
        this.fever = fever;
    }

    public Component label() {
        return Component.translatable("illness.catastrophic." + name().toLowerCase(Locale.ROOT));
    }

    /** How strongly it is felt, 0 to 1. */
    public float felt(HealthState s) {
        return Mth.clamp((s.illness(this) - silent) / (100 - silent), 0, 1);
    }

    float fever(HealthState s) {
        float felt = Math.min(1, felt(s) * 2.2F);
        // Every generation of the parasite bursts out at the same hour.
        return fever * felt * (this == MALARIA ? 0.15F + 0.85F * Mth.square(Mth.sin(s.illness(this) * 0.45F)) : 1);
    }

    /** What works against it right now. */
    float medicine(HealthState s) {
        return switch (this) {
            case INFLUENZA -> s.drug(Drug.OSELTAMIVIR);
            case CHOLERA -> s.drug(Drug.DOXYCYCLINE) + s.drug(Drug.CIPROFLOXACIN) * 0.8F + s.drug(Drug.MEROPENEM) * 0.5F;
            case SALMONELLA -> s.drug(Drug.CIPROFLOXACIN) + s.drug(Drug.CEFTRIAXONE) + s.drug(Drug.AMOXICILLIN) * 0.4F + s.drug(Drug.MEROPENEM);
            case TRICHINOSIS -> s.drug(Drug.ALBENDAZOLE);
            case MALARIA -> s.drug(Drug.QUININE) + s.drug(Drug.DOXYCYCLINE) * 0.3F;
            case RABIES -> 0; // Only the serum, and only in time.
            case TETANUS -> s.drug(Drug.AMOXICILLIN) * 0.3F + s.drug(Drug.MEROPENEM) * 0.5F;
            case ASPERGILLOSIS -> s.drug(Drug.AMPHOTERICIN);
        };
    }

    /** One step of growing, fighting back and doing harm. */
    void step(HealthState s, float speed, @Nullable RandomSource random) {
        float amount = s.illness(this), defence = s.antibodies(this), minutes = Physiology.STEP / 60;
        if (amount <= 0) {
            s.setAntibodies(this, defence - 0.02F * minutes);
            return;
        }
        float growth = 100 / (days * 20) * speed * (1.5F - s.immunity / 125);
        s.setAntibodies(this, defence + learning * (0.4F + 0.6F * s.immunity / 100) * speed * minutes);
        float next = amount + (growth - defence * growth * 0.024F - Math.min(120, medicine(s)) * 0.055F) * minutes;
        s.setIllness(this, Math.min(worst, next));
        float felt = felt(s);
        if (felt > 0) harm(s, felt, s.course() * minutes, random);
    }

    /** @param t minutes, longer in a harder world */
    private void harm(HealthState s, float felt, float t, @Nullable RandomSource random) {
        switch (this) {
            case INFLUENZA -> {
                s.energy = Math.max(0, s.energy - 5 * felt * t);
                if (felt > 0.5F && s.pneumonia <= 0 && Physiology.perMinute(random, 0.02F * felt)) s.pneumonia = 10;
                cough(s, felt, random);
            }
            case CHOLERA -> {
                s.hydration = Math.max(0, s.hydration - 16 * felt * t * com.catastrophic.Config.of(com.catastrophic.Config.THIRST));
                if (Physiology.perMinute(random, 0.7F * felt)) s.events.add(MedicalEvent.VOMITED);
            }
            case SALMONELLA -> {
                s.setOrgan(Organ.STOMACH, s.organ(Organ.STOMACH) - 3 * felt * t);
                s.hydration = Math.max(0, s.hydration - 4 * felt * t * com.catastrophic.Config.of(com.catastrophic.Config.THIRST));
                if (Physiology.perMinute(random, 0.6F * felt)) s.events.add(MedicalEvent.VOMITED);
            }
            case TRICHINOSIS -> {
                for (BodyPart part : BodyPart.ALL) if (!s.limb(part).severed) s.limb(part).muscle = Math.max(15, s.limb(part).muscle - 5 * felt * t);
            }
            case MALARIA -> {
                s.blood -= 0.05F * felt * t;
                s.setOrgan(Organ.LIVER, s.organ(Organ.LIVER) - 2.2F * felt * t);
            }
            case RABIES -> {
                s.stress = Math.min(100, s.stress + 12 * felt * t);
                s.brain.delirium = Math.min(100, s.brain.delirium + 16 * felt * t);
                s.brain.epilepsy = Math.min(100, s.brain.epilepsy + 6 * felt * t);
                s.brain.integrity = Math.max(0, s.brain.integrity - 6 * felt * t);
            }
            case TETANUS -> {
                s.brain.epilepsy = Math.min(100, s.brain.epilepsy + 9 * felt * t);
                s.pain = Math.min(100, s.pain + 14 * felt * t);
            }
            case ASPERGILLOSIS -> {
                s.setOrgan(Organ.LEFT_LUNG, s.organ(Organ.LEFT_LUNG) - 2.4F * felt * t);
                s.setOrgan(Organ.RIGHT_LUNG, s.organ(Organ.RIGHT_LUNG) - 2.4F * felt * t);
                cough(s, felt, random);
            }
        }
    }

    private static void cough(HealthState s, float felt, @Nullable RandomSource random) {
        if (Physiology.perMinute(random, 1.2F * felt)) s.events.add(MedicalEvent.COUGHED);
    }
}
