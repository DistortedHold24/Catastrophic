package com.catastrophic.health;

import it.unimi.dsi.fastutil.HashCommon;
import com.catastrophic.Config;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** A player's whole body. The server owns it; clients hold a copy that every sync overwrites. */
public final class HealthState {
    public static final float FULL_BLOOD = 5;
    /** Seconds of a Minecraft day. */
    public static final float DAY = 1200;

    private final LimbState[] limbs = new LimbState[BodyPart.ALL.length];
    private final float[] drugs = new float[Drug.ALL.length];
    /** Taken, but not felt yet. */
    private final float[] pending = new float[Drug.ALL.length];
    /** Which medicines the drugs in the blood came from, because several can contain the same. Only the weights between them count. */
    private final Map<Treatment, Source> sources = new EnumMap<>(Treatment.class);
    /** What is being given right now. Never saved. */
    @Nullable
    Treatment giving;
    private final float[] organs = new float[Organ.ALL.length];
    public final BrainState brain = new BrainState();

    /** Litres. */
    public float blood = FULL_BLOOD;
    /** Negative is thin, positive is thick, from -100 to 100. */
    public float viscosity;
    /** Litres per minute lost inside the trunk. */
    public float internalBleed;
    /** Blood around the lungs, 0 to 100. */
    public float hemothorax;
    public float heartRate = 72;
    public float systolic = 120;
    public float respiration = 16;
    public float oxygen = 99;
    /** Zero is a steady rhythm. At 100 the heart stops. */
    public float fibrillation;
    public boolean arrested;
    /** Seconds after a successful shock during which the rhythm holds. */
    public float rhythmGuard;
    /** Seconds in which electricity keeps the heart in step, neither too slow nor too fast. */
    public float paced;
    public float pain;
    public float consciousness = 100;
    public boolean unconscious;
    public float immunity = 100;
    public float sepsis;
    /** How used the body is to each drug, 0 to 100. */
    private final float[] habits = new float[Drug.ALL.length];
    /** Air trapped around the lungs, 0 to 100. Past 60 it also squeezes the heart. */
    public float pneumothorax;
    /** Waste the liver and kidneys failed to clear. At 100 the organs give out. */
    public float toxins;
    /** Core temperature in degrees Celsius. */
    public float temperature = 37;
    /** How wet skin and clothes are, 0 to 100. */
    public float wet;
    /** Circulation giving up under everything at once. At 100 it does. */
    public float shock;
    /** The body's own adrenaline: hides pain for a short while after a hit. */
    public float rush;
    /** Seconds of warmth left from an emergency blanket. */
    public float warmth;
    /** Damage to each eye, 0 to 100. What is past 70 stays. */
    public float leftEye;
    public float rightEye;
    /** From here on the ears hear nothing at all. */
    public static final float DEAF = 90;
    /** Ears that ring and hear less and less, 0 to 100. */
    public float deafness;
    /** Burnt and swollen windpipe, 0 to 100. */
    public float airway;
    /** Seconds a breathing tube still holds. */
    public float tube;
    /** Water in the lungs, 0 to 100. */
    public float lungWater;
    /** Lung that was washed out by water and will weep later, 0 to 100. */
    public float soaked;
    /** The body's own fluid seeping into the lungs, 0 to 100. */
    public float lungEdema;
    /** An infection of the lungs, 0 to 100. */
    public float pneumonia;
    /** Water in the body, 0 to 100. Everything that costs strength costs water. */
    public float hydration = 100;
    /** What is left of what food is made of, 0 to 100. */
    private final float[] nutrients = new float[Nutrient.ALL.length];
    /** How far each illness has come, and how well the body knows it, 0 to 100. */
    private final float[] illness = new float[Illness.ALL.length];
    private final float[] antibodies = new float[Illness.ALL.length];
    /** One bit for each illness that a full-scale examination has named. */
    private int named;
    /** Seconds left of this wave of a psychedelic journey, and how long the wave is as a whole. */
    public float trip;
    public float tripLength;
    /** Which wave it is, how many there will be, and the seconds of quiet before the next. */
    public int wave;
    private int waves;
    private float lull;
    public Journey journey = Journey.LYSERGIDE;
    /** What a body that is used to such journeys lets through of this one, 0 to 1. */
    private float tripStrength = 1;
    /** What makes this journey different from every other. */
    public int tripSeed;
    /** A journey went wrong. The fear stays until the last of the drug has left the blood. */
    public boolean panicking;
    /** The hand that was the better one before it was lost: 0 while both are there, 1 left, 2 right. */
    public byte lostHand;
    /** Strength left, 0 to 100. */
    public float energy = 100;
    /** Seconds since the last sleep. A night does not make up for a week. */
    public float awake;
    /** What the player went through and cannot put away, 0 to 100. Brings pictures back. */
    public float stress;
    /** The crisis the player is fighting right now. */
    @Nullable
    public Episode episode;
    /** How many there have been. Client and server name a crisis by it. */
    public int crises;
    /** How well they hold up against it, 0 to 100. */
    public float grip;
    /** How close the cause of each crisis has brought it, 0 to 1. */
    private final float[] building = new float[Episode.ALL.length];
    /** The player has the panel open or a patient under their hands, so a crisis has to wait. The server sets it. Never saved. */
    public boolean busy;
    /** Seconds until the next one may start. */
    public float episodeRest;
    /** Seconds the last chest compression still moves blood through a stopped heart. */
    public float compression;
    /** Seconds spent on the ground, awake. */
    public float sprawled;
    /** Seconds that a lost crisis still echoes, by episode. The senses stay as bent as they were, and slowly straighten. */
    private final float[] aftermath = new float[Episode.ALL.length];
    /** The episode that ended since the last report, and how. Never saved. */
    @Nullable
    public Episode ended;
    public boolean endedWell;
    /** Set by an injury nobody survives. Never saved, because the player dies in the same tick. */
    @Nullable
    public DeathCause fatal;

    /** How hard the world is on this body, see {@link Hardship}. The server sets it before anything happens to the body. */
    public float hardship = Hardship.NORMAL;

    /** What this body has been through. The server alone keeps it, so it is no part of {@link #save}. */
    public final MedicalRecord record = new MedicalRecord();

    /** Filled by the simulation, emptied by the server after each step. Never saved. */
    public final List<MedicalEvent> events = new ArrayList<>();

    public HealthState() {
        for (int i = 0; i < limbs.length; i++) limbs[i] = new LimbState();
        Arrays.fill(organs, 100);
        Arrays.fill(nutrients, Nutrient.USUAL);
    }

    public LimbState[] limbs() {
        return limbs;
    }

    public LimbState limb(BodyPart part) {
        return limbs[part.ordinal()];
    }

    void replaceLimb(BodyPart part, LimbState limb) {
        limbs[part.ordinal()] = limb;
    }

    public float organ(Organ organ) {
        return organs[organ.ordinal()];
    }

    public void setOrgan(Organ organ, float health) {
        organs[organ.ordinal()] = Mth.clamp(health, 0, 100);
    }

    /** How deep every injury goes. */
    public float severity() {
        return (float) Math.sqrt(hardship);
    }

    /** How fast everything bad runs its course. */
    public float course() {
        return (float) Math.sqrt(hardship);
    }

    /** Average burn over the whole body, 0 to 100. */
    public float burnedShare() {
        float total = 0;
        for (LimbState limb : limbs) total += limb.burn;
        return total / limbs.length;
    }

    /** Bad enough for a full-scale examination: something critical, or something that lives in here and shows. */
    public boolean grave() {
        for (Condition condition : Condition.ALL) {
            int severity = condition.severity(this);
            if (severity == 3 || severity == 2 && (condition == Condition.INFECTION || condition == Condition.ILLNESS || condition == Condition.SEPSIS || condition == Condition.FEVER)) return true;
        }
        return false;
    }

    /** How well blood clots, 1 being normal. A cold body and a bad liver both ruin it. */
    public float clotting() {
        return Mth.clamp(1 + viscosity / 60 + drug(Drug.TRANEXAMIC_ACID) / 80, 0.1F, 2.5F) * (1 - 0.5F * lacking(Nutrient.VITAMIN_C)) * (0.4F + 0.6F * organ(Organ.LIVER) / 100)
                * Mth.clamp((temperature - 30) / 5, 0.3F, 1);
    }

    public float illness(Illness which) {
        return illness[which.ordinal()];
    }

    /** Its name is forgotten together with the illness. */
    public void setIllness(Illness which, float amount) {
        illness[which.ordinal()] = Mth.clamp(amount, 0, 100);
        if (amount <= 0) named &= ~(1 << which.ordinal());
    }

    public float antibodies(Illness which) {
        return antibodies[which.ordinal()];
    }

    public void setAntibodies(Illness which, float amount) {
        antibodies[which.ordinal()] = Mth.clamp(amount, 0, 100);
    }

    /** The first germ of an illness. Whoever has just had it does not catch it again. */
    public void contract(Illness which) {
        if (illness(which) <= 0 && antibodies(which) < 40) setIllness(which, 2);
    }

    public boolean named(Illness which) {
        return (named & 1 << which.ordinal()) != 0;
    }

    /** Everything that lives in this body gets its name, also what cannot be felt yet. */
    public void identify() {
        for (Illness each : Illness.ALL) if (illness(each) > 0) named |= 1 << each.ordinal();
        for (LimbState limb : limbs) limb.identified |= limb.infection > 0;
    }

    /** How ill this body feels, 0 to 1, whatever it is. */
    public float sickness() {
        float worst = 0;
        for (Illness each : Illness.ALL) worst = Math.max(worst, each.felt(this));
        return worst;
    }

    /** What the missing water does, from 0 at a good half to 1 when nothing is left. */
    public float dry() {
        return Mth.clamp((55 - hydration) / 55 * Config.of(Config.DEHYDRATION), 0, 1);
    }

    public float nutrient(Nutrient which) {
        return nutrients[which.ordinal()];
    }

    /** Something with sugar in it is the answer to shaking hands, however little it is. */
    public void feed(Nutrient which, float amount) {
        nutrients[which.ordinal()] = Mth.clamp(nutrients[which.ordinal()] + amount, 0, 100);
        if (which == Nutrient.SUGAR && amount >= 5 && episode == Episode.LOW_SUGAR) grip = 120; // It pulls once more before it ends.
    }

    /** What too little of it does, from 0 at a third to 1 when nothing is left. */
    public float lacking(Nutrient which) {
        return Config.NUTRITION.get() <= 0 ? 0 : Mth.clamp((35 - nutrient(which)) / 35, 0, 1);
    }

    public void drink(float amount) {
        hydration = Mth.clamp(hydration + amount, 0, 100);
    }

    /** What too much pressure does, from 0 at 145 mmHg to 1 at 200. */
    public float hypertension() {
        return Mth.clamp((systolic - 145) / 55 * Config.of(Config.BLOOD_PRESSURE), 0, 1);
    }

    /** What too little pressure does, from 0 at 90 mmHg to 1 at 50. */
    public float hypotension() {
        return arrested ? 1 : Mth.clamp((90 - systolic) / 40 * Config.of(Config.BLOOD_PRESSURE), 0, 1);
    }

    /** How deep in a journey the mind is, 0 to 1. */
    public float tripping() {
        return Math.min(1, tripDepth());
    }

    /** The same without a limit: late waves go past 1. It comes up in seconds and leaves as fast. */
    public float tripDepth() {
        return trip <= 0 ? 0 : Mth.clamp(Math.min((tripLength - trip) / 4, trip / 7), 0, 1) * journey.depth(wave) * tripStrength;
    }

    /** On a journey, even if it is quiet right now. */
    public boolean travelling() {
        return trip > 0 || lull > 0;
    }

    /** Whoever takes more on the way gets another wave. Soon after a journey, the next is hardly one. */
    public void travel(Journey which, RandomSource random) {
        int most = Config.WAVES.get();
        if (travelling()) {
            waves = Math.min(most, waves + 1);
            tripStrength = Math.min(1, tripStrength + 0.25F);
            if (which.depth(1) > journey.depth(1)) journey = which;
        } else {
            boolean used = drug(Drug.PSYCHEDELIC) > 20;
            journey = which;
            tripStrength = potency(Drug.PSYCHEDELIC);
            wave = 0;
            tripSeed = random.nextInt();
            waves = used ? 1 : Mth.clamp(which.waves + random.nextInt(3) - 1, 1, most);
            swell(used ? 0.3F : 1);
        }
        source(Drug.PSYCHEDELIC, 60);
        addDrug(Drug.PSYCHEDELIC, 60);
        stress = Math.max(0, stress - 30);
    }

    /** How much of a psychedelic is still at work, 0 to 1. It lets go slowly, long after the pictures are gone. */
    private float influence() {
        return travelling() ? 1 : Mth.sqrt(Math.min(1, drug(Drug.PSYCHEDELIC) / 60));
    }

    /** The fear that a journey brought and medicine left, 0 to 1. */
    public float dread() {
        return panicking ? influence() * (1 - relief(Episode.PANIC)) : 0;
    }

    /** The same numbers for everybody who asks during one wave, others in the next, and others again on every journey. */
    public RandomSource luck() {
        return RandomSource.create(HashCommon.mix(tripSeed + wave));
    }

    private void swell(float share) {
        wave++;
        lull = 0;
        tripLength = trip = Math.min(Config.TRIP.get(), journey.seconds * (0.75F + luck().nextFloat() * 0.5F)) * share;
        // Drawn from the seed: a forecast has no chance of its own.
        if (journey != Journey.DIMETHYLTRYPTAMINE && RandomSource.create(HashCommon.mix(tripSeed - 31 * wave)).nextFloat() < Config.PANIC.get() * (1 + stress / 100) / waves) panicking = true;
    }

    /** @return true if a wave begins now */
    boolean journeyOn(float seconds) {
        if (!travelling() && drug(Drug.PSYCHEDELIC) <= 0.5F) panicking = false;
        if (trip > 0) {
            trip = Math.max(0, trip - seconds);
            if (trip <= 0 && wave < waves) lull = journey.rest;
        } else if (lull > 0) {
            lull -= seconds;
            if (lull <= 0) {
                swell(1);
                return true;
            }
        }
        return false;
    }

    /** An arm whose hand is gone, and with it everything it could hold. */
    public boolean handless(boolean right) {
        LimbState hand = limb(right ? BodyPart.RIGHT_FOREARM : BodyPart.LEFT_FOREARM);
        return hand.severed && !hand.prosthesis;
    }

    /** A cause goes on for one more step, or is gone. @return true once the crisis is due */
    boolean build(Episode which, float perMinute) {
        int i = which.ordinal();
        building[i] = Mth.clamp(building[i] + (perMinute > 0 ? perMinute : -0.5F) * Physiology.STEP / 60, 0, 1);
        return building[i] >= 1;
    }

    /** Share of the lungs that still moves air, 0 to 1. */
    public float lungCapacity() {
        return (organ(Organ.LEFT_LUNG) + organ(Organ.RIGHT_LUNG)) / 200 * (1 - hemothorax / 110) * (1 - pneumothorax / 115)
                * (tube > 0 ? 1 : 1 - airway / 125) * (1 - lungWater / 112) * (1 - lungEdema / 125) * (1 - pneumonia / 170);
    }

    public float diastolic() {
        return systolic * 0.66F;
    }

    /** What the vessels carry between two beats and in them, in mmHg. */
    public float meanPressure() {
        return (systolic + 2 * diastolic()) / 3;
    }

    /** Carbon dioxide at the end of a breath, in mmHg: 38 at rest, low in whoever pants or whose blood stands still. */
    public float exhaledGas() {
        if (arrested) return compression > 0 ? 17 : 5;
        return Mth.clamp(38 * Mth.clamp((float) Math.pow(16 / Math.max(2, respiration), 0.6F), 0.5F, 2.2F) * Mth.clamp(systolic / 95, 0.2F, 1), 5, 90);
    }

    /** Minecraft days without sleep. */
    public float daysAwake() {
        return awake / DAY;
    }

    /** What the missing sleep has done, from 0 on the second day to 1 on the ninth. */
    public float sleepDebt() {
        return Mth.clamp((daysAwake() - 2) / 7, 0, 1);
    }

    /** Strength that can still be called on. Rest alone does not bring it back to someone who does not sleep. */
    public float vigor() {
        return Math.min(energy, Math.max(0, 100 - 115 * sleepDebt()));
    }

    public boolean paralysed() {
        return organ(Organ.SPINE) < 15;
    }

    /** How strongly a lost crisis is still felt, 0 to 1. Full for most of its time, then fading. */
    public float aftermath(Episode episode) {
        return Mth.clamp(aftermath[episode.ordinal()] / (episode.echo * 0.4F + 1), 0, 1);
    }

    void fadeAftermath(float seconds) {
        for (int i = 0; i < aftermath.length; i++) aftermath[i] = Math.max(0, aftermath[i] - seconds);
    }

    public void begin(Episode next) {
        episode = next;
        building[next.ordinal()] = 0;
        crises++;
        grip = 58;
    }

    /** @param silently for one that something bigger cut short */
    void endEpisode(boolean well, boolean silently) {
        if (!silently) {
            if (!well) aftermath[episode.ordinal()] = Math.max(aftermath[episode.ordinal()], episode.echo);
            ended = episode;
            endedWell = well;
        }
        episode = null;
        episodeRest = Config.CRISIS_REST.get();
    }

    /** A heart that stands still, or lungs full of water in somebody who cannot cough. */
    public boolean needsCompressions() {
        return arrested || unconscious && lungWater > 15;
    }

    /** One chest compression. Off the beat it hardly moves blood. Ribs may give, and very rarely the heart answers. */
    public void pushChest(boolean onBeat, RandomSource random) {
        compression = onBeat ? 1.5F : 0.6F;
        if (lungWater > 0) lungWater = Math.max(0, lungWater - (onBeat ? 1.6F : 0.7F));
        if (random.nextFloat() < 0.012F && limb(BodyPart.THORAX).fracture <= 0) Trauma.breakBone(this, BodyPart.THORAX, 1, random);
        if (arrested && onBeat && blood > 2.5F && random.nextFloat() < 0.003F * Config.of(Config.REVIVAL)) {
            arrested = false;
            rhythmGuard = 45;
            heartRate = 55;
            events.add(MedicalEvent.HEART_RESTARTED);
        }
    }

    /** A machine moves the blood and airs it for the next moment, whatever heart and lungs do. */
    public void carry() {
        compression = 1.5F;
        oxygen = Math.max(oxygen, Math.min(88, oxygen + 6));
    }

    /** The heart stands still. */
    void arrest() {
        arrested = true;
        fibrillation = 0;
        events.add(MedicalEvent.CARDIAC_ARREST);
    }

    /** Throws a beating heart out of rhythm. */
    void fibrillate(float start) {
        if (arrested || fibrillation > 0) return;
        fibrillation = start;
        events.add(MedicalEvent.FIBRILLATION);
    }

    public float drug(Drug drug) {
        return drugs[drug.ordinal()];
    }

    public void addDrug(Drug drug, float amount) {
        drugs[drug.ordinal()] = Mth.clamp(drugs[drug.ordinal()] + amount, 0, 400);
    }

    /** Swallowed or injected: it arrives over the next seconds. */
    public void takeDrug(Drug drug, float amount) {
        amount *= Config.of(Config.DRUG_STRENGTH) * potency(drug);
        source(drug, amount);
        pending[drug.ordinal()] = Mth.clamp(pending[drug.ordinal()] + amount, 0, 400);
    }

    public float habit(Drug drug) {
        return habits[drug.ordinal()];
    }

    public void setHabit(Drug drug, float amount) {
        habits[drug.ordinal()] = Mth.clamp(amount, 0, 100);
    }

    /** What a dose still does to a body that is used to the drug, 1 being all of it. */
    public float potency(Drug drug) {
        return 1 - 0.65F * habit(drug) / 100;
    }

    /** The drug the body is most used to. */
    public float worstHabit() {
        float worst = 0;
        for (float each : habits) worst = Math.max(worst, each);
        return worst;
    }

    /** How badly the body misses a drug, 0 to 100. Nothing below 25, and nothing while there is some of it. */
    float craving(Drug drug) {
        return drug.craved() && habit(drug) > 25 && (drug == Drug.OPIOID ? opioidEffect() : drug(drug)) < 8 ? habit(drug) : 0;
    }

    /** The worst of them. */
    public float withdrawal() {
        float worst = 0;
        for (Drug drug : Drug.ALL) worst = Math.max(worst, craving(drug));
        return worst;
    }

    /** Every dose makes the next one weaker, and only going without makes up for it. A drug that stays longer does it slower. */
    void grow(float minutes) {
        for (Drug drug : Drug.ALL) {
            if (drug.habit() <= 0) continue;
            float level = drug == Drug.OPIOID ? opioidEffect() : drug(drug);
            setHabit(drug, habit(drug) + (level > 8 ? level * 0.06F * drug.habit() * 150 / drug.halfLifeSeconds * Config.of(Config.ADDICTION) : -1) * minutes);
        }
    }

    private static final class Source {
        private final Drug drug;
        private float weight;

        Source(Drug drug, float weight) {
            this.drug = drug;
            this.weight = weight;
        }
    }

    /** Before more of a drug comes in, what is left of the older medicines is weighed against it. */
    private void source(Drug drug, float amount) {
        if (giving == null || amount <= 0) return;
        float left = drug(drug) + pending[drug.ordinal()], all = weight(drug);
        sources.values().removeIf(each -> each.drug == drug && left <= 0);
        for (Source each : sources.values()) if (each.drug == drug) each.weight *= left / all;
        Source source = sources.get(giving);
        if (source != null && source.drug == drug) source.weight += amount;
        else sources.put(giving, new Source(drug, amount));
    }

    private float weight(Drug drug) {
        float all = 0;
        for (Source each : sources.values()) if (each.drug == drug) all += each.weight;
        return all;
    }

    /** One line of a prescription: what it says on the label of the medicine, and how much of it is in the blood. */
    public record Taken(Component label, Drug drug, float level) {}

    /** Everything in the blood by the name of the medicine it came from, the closest to its limit first. */
    public List<Taken> taken() {
        List<Taken> taken = new ArrayList<>();
        for (Drug drug : Drug.ALL) {
            if (drug(drug) <= 0.5F) continue;
            float all = weight(drug);
            if (all <= 0) taken.add(new Taken(drug.label(), drug, drug(drug)));
            else sources.forEach((treatment, each) -> {
                float level = drug(drug) * each.weight / all;
                if (each.drug == drug && level > 0.5F) taken.add(new Taken(treatment.label(), drug, level));
            });
        }
        taken.sort((a, b) -> Float.compare(b.level / b.drug.limit, a.level / a.drug.limit));
        return taken;
    }

    /** How well a medicine keeps a crisis away, 0 to 1. */
    float relief(Episode episode) {
        return switch (episode) {
            case NAUSEA -> Math.min(0.95F, drug(Drug.ONDANSETRON) / 40);
            case MIGRAINE -> Math.min(0.95F, drug(Drug.SUMATRIPTAN) / 40);
            case PHANTOM_PAIN -> Math.min(0.9F, drug(Drug.GABAPENTIN) / 45);
            case ANGINA -> Math.min(0.9F, drug(Drug.NITROGLYCERIN) / 35);
            case PANIC -> Math.min(0.9F, Math.max(drug(Drug.DEXMEDETOMIDINE) / 40, drug(Drug.DIAZEPAM) / 50));
            case ANAPHYLAXIS -> Math.min(0.5F, drug(Drug.SALBUTAMOL) / 70);
            default -> 0;
        };
    }

    /** Charcoal holds on to most of what still lies in the stomach. */
    public void bindPending() {
        for (Drug drug : Drug.ALL) if (drug.onset() >= 8) pending[drug.ordinal()] *= 0.3F;
    }

    /** Takes a share of every drug out of the blood. */
    void washDrugs(float share) {
        for (int i = 0; i < drugs.length; i++) {
            drugs[i] *= 1 - share;
            pending[i] *= 1 - share;
        }
    }

    /** The drug that is furthest past its limit, or null if none is. */
    @Nullable
    public Drug worstDrug() {
        Drug worst = null;
        for (Drug drug : Drug.ALL) if (overdose(drug) > (worst == null ? 0 : overdose(worst))) worst = drug;
        return worst;
    }

    /** How far a drug is past its limit: 1 is twice the limit. */
    public float overdose(Drug drug) {
        float level = drug == Drug.OPIOID ? opioidEffect() : drug(drug);
        return Math.max(0, level / drug.limit - 1);
    }

    /** What works against this strain right now. */
    public float antibiotic(Strain strain) {
        float total = 0;
        for (Drug drug : Drug.ALL) if (drug.antibiotic()) total += drug(drug) * drug.against(strain);
        return Math.min(150, total);
    }

    void decayDrugs(float seconds) {
        for (Drug drug : Drug.ALL) {
            // A failing liver keeps every drug in the blood longer.
            float halfLife = drug.halfLifeSeconds * (2 - organ(Organ.LIVER) / 100);
            float level = drugs[drug.ordinal()] * (float) Math.pow(0.5, seconds / halfLife);
            float arriving = pending[drug.ordinal()] * (1 - (float) Math.pow(0.5, seconds / drug.onset));
            pending[drug.ordinal()] = pending[drug.ordinal()] - arriving < 0.3F ? 0 : pending[drug.ordinal()] - arriving;
            level = Math.min(400, level + arriving);
            drugs[drug.ordinal()] = level < 0.5F && pending[drug.ordinal()] <= 0 ? 0 : level;
        }
    }

    /** Opioid effect left after naloxone. */
    public float opioidEffect() {
        return Math.max(0, drug(Drug.OPIOID) - drug(Drug.NALOXONE) * 1.5F);
    }

    public boolean inWithdrawal() {
        return withdrawal() > 0;
    }

    /** Pressure inside the skull, 0 to 100. */
    public float intracranialPressure() {
        return Mth.clamp(brain.hematoma * 0.9F + brain.edema * 0.55F + brain.concussion * 0.15F - brain.leak * 0.15F - drug(Drug.MANNITOL) * 0.35F, 0, 100);
    }

    public boolean bloodCutOff(BodyPart part) {
        for (BodyPart p = part; p != null; p = p.upstream) {
            if (limb(p).tourniquet) return true;
        }
        return false;
    }

    /** What one part really loses, in litres per minute. */
    public float bleedRate(BodyPart part) {
        LimbState limb = limb(part);
        if (bloodCutOff(part)) return 0;
        // An artery soaks through any dressing.
        return (limb.bleed * (1 - limb.dressing * 0.85F) + limb.artery * 0.85F * (1 - limb.dressing * 0.15F)) * (limb.pressed > 0 ? 0.25F : 1) * course() * Config.of(Config.BLEEDING) * (1 + hypertension() * 0.7F);
    }

    public float totalBleedRate() {
        float total = internalBleed * course() * Config.of(Config.BLEEDING) * (1 + hypertension() * 0.7F);
        for (BodyPart part : BodyPart.ALL) total += bleedRate(part);
        return total * (systolic < 20 ? 0.2F : 1);
    }

    /** How much of its working oxygen supply the brain gets, 0 to 1. */
    public float brainPerfusion() {
        if (arrested && compression <= 0) return 0;
        return Mth.clamp(systolic / 85, 0, 1) * Mth.clamp((oxygen - 30) / 55, 0, 1)
                * Mth.clamp(1 - (intracranialPressure() - 50) / 90, 0, 1);
    }

    public float legFunction() {
        float total = 0;
        for (BodyPart part : BodyPart.ALL) if (part.isLeg()) total += limb(part).function();
        return total / 6 * Mth.clamp(organ(Organ.SPINE) / 40, 0, 1) * (episode == Episode.CRAMP ? 0.4F : 1) * stiffness() * strength() * (1 - 0.3F * hypotension());
    }

    public float armFunction(boolean right) {
        // Whatever is left has to do what the better hand used to.
        return stiffness() * strength() * (lostHand == 0 ? 1 : 0.8F) * (1 - 0.3F * hypotension()) * (right ? Math.min(limb(BodyPart.RIGHT_UPPER_ARM).function(), limb(BodyPart.RIGHT_FOREARM).function())
                : Math.min(limb(BodyPart.LEFT_UPPER_ARM).function(), limb(BodyPart.LEFT_FOREARM).function()));
    }

    /** What cold muscles and a boiling head leave of every movement, 1 at a normal temperature. */
    private float stiffness() {
        return Mth.clamp(1 - Math.max(0, 35 - temperature) * 0.07F - Math.max(0, temperature - 39.5F) * 0.1F, 0.4F, 1);
    }

    /** What a psychedelic and an empty body leave of every movement. Fear takes far more than the drug alone. */
    private float strength() {
        return (1 - 0.12F * influence() - 0.33F * dread()) * (1 - 0.25F * lacking(Nutrient.SUGAR)) * (1 - 0.15F * lacking(Nutrient.PROTEIN)) * (1 - 0.15F * lacking(Nutrient.IRON));
    }

    /** How much this person's hands shake, 0 to 1. */
    public float tremor() {
        return Mth.clamp(pain * 0.005F + brain.cte * 0.005F + brain.concussion * 0.004F + (inWithdrawal() ? 0.35F : 0) + dread() * 0.25F
                + drug(Drug.EPINEPHRINE) * 0.003F + (100 - consciousness) * 0.004F + Mth.clamp(35.5F - temperature, 0, 3) * 0.12F
                + brain.lobe(Lobe.CEREBELLUM) * 0.005F + Math.max(0, 35 - vigor()) * 0.006F + lacking(Nutrient.SUGAR) * 0.3F + brain.delirium * 0.003F
                + overdose(Drug.HALOPERIDOL) * 0.6F - Math.min(0.2F, drug(Drug.DIAZEPAM) * 0.003F), 0, 1);
    }

    /** One number for the row of hearts, 0 to 1. Nothing in the simulation reads it. */
    public float overall() {
        float worst = Math.min(Mth.clamp((blood - 1.5F) / 3, 0, 1), Math.min(brain.integrity / 100, Mth.clamp((oxygen - 30) / 55, 0, 1)));
        worst = Math.min(worst, 1 - Math.max(shock, Math.max(sepsis, toxins)) / 100);
        worst = Math.min(worst, Math.min(Mth.clamp((temperature - 24) / 9, 0, 1), Mth.clamp((43 - temperature) / 3, 0, 1)));
        worst = Math.min(worst, 0.3F + 0.7F * organ(Organ.HEART) / 100);
        worst = Math.min(worst, 1 - Math.max(dry() * 0.7F, sickness() * 0.6F));
        float tissue = 0;
        for (LimbState limb : limbs) tissue += limb.severed ? 0 : Math.min(limb.skin, limb.muscle) * (limb.fracture > 0 ? 0.6F : 1) / 100;
        float all = worst * (0.65F + 0.35F * tissue / limbs.length);
        if (arrested) all = Math.min(all, 0.05F);
        else if (fibrillation > 0) all = Math.min(all, 0.35F * (1 - fibrillation / 130));
        return Mth.clamp(all, 0, 1);
    }

    /** How invincible somebody feels who is not, 0 to 1. The body is no stronger for it. */
    public float hubris() {
        return Math.max(journey == Journey.DIMETHYLTRYPTAMINE ? Math.min(1, tripDepth() * 1.8F) : 0, Math.min(1, drug(Drug.AMPHETAMINE) / 60));
    }

    /** Blind on both sides at once, 0 to 1. */
    public float blindness() {
        return Mth.clamp((Math.min(leftEye, rightEye) - 40) / 60, 0, 1);
    }

    public boolean isDead() {
        return deathCause() != null;
    }

    /** As good as new, in the same world. */
    public void reset() {
        float world = hardship;
        load(new HealthState().save());
        hardship = world;
        events.clear();
        ended = null;
    }

    /** Why this body is dead, or null while it lives. */
    @Nullable
    public DeathCause deathCause() {
        if (fatal != null) return fatal;
        if (organ(Organ.HEART) <= 0) return DeathCause.HEART_RUPTURE;
        if (burnedShare() >= 60) return DeathCause.BURNS;
        if (blood <= 1.5F) return DeathCause.BLOOD_LOSS;
        if (sepsis >= 100) return DeathCause.SEPSIS;
        if (toxins >= 100) return hydration <= 2 && dry() > 0 ? DeathCause.DEHYDRATION : DeathCause.ORGAN_FAILURE;
        if (temperature <= 24) return DeathCause.HYPOTHERMIA;
        if (temperature >= 43) return DeathCause.HYPERTHERMIA;
        if (shock >= 100) return DeathCause.SHOCK;
        if (brain.integrity > 0) return null;
        // The brain is gone. Name what starved it.
        if (blood < 2.8F) return DeathCause.BLOOD_LOSS;
        if (hydration <= 2 && dry() > 0) return DeathCause.DEHYDRATION;
        if (lungWater > 35) return DeathCause.DROWNING;
        Drug drug = worstDrug();
        if (drug != null && overdose(drug) > 0.1F) return DeathCause.OVERDOSE;
        if (daysAwake() > 8.5F && (arrested || brainPerfusion() > 0.35F)) return DeathCause.SLEEPLESSNESS;
        if (sepsis > 60) return DeathCause.SEPSIS;
        if (sickness() > 0.7F) return DeathCause.INFECTIOUS_DISEASE;
        if (temperature < 29) return DeathCause.HYPOTHERMIA;
        if (arrested) return DeathCause.CARDIAC_ARREST;
        if (oxygen < 60) return DeathCause.HYPOXIA;
        return DeathCause.BRAIN_DEATH;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag limbList = new ListTag();
        for (LimbState limb : limbs) limbList.add(limb.save());
        tag.put("limbs", limbList);
        CompoundTag drugTag = new CompoundTag();
        for (Drug drug : Drug.ALL) drugTag.putFloat(drug.name(), drug(drug));
        tag.put("drugs", drugTag);
        CompoundTag pendingTag = new CompoundTag();
        for (Drug drug : Drug.ALL) if (pending[drug.ordinal()] > 0) pendingTag.putFloat(drug.name(), pending[drug.ordinal()]);
        tag.put("pending", pendingTag);
        CompoundTag sourceTag = new CompoundTag();
        sources.forEach((treatment, each) -> {
            if (drug(each.drug) + pending[each.drug.ordinal()] <= 0) return;
            CompoundTag one = new CompoundTag();
            one.putString("drug", each.drug.name());
            one.putFloat("weight", each.weight);
            sourceTag.put(treatment.name(), one);
        });
        tag.put("sources", sourceTag);
        tag.put("brain", brain.save());
        tag.putFloat("blood", blood);
        tag.putFloat("viscosity", viscosity);
        tag.putFloat("internalBleed", internalBleed);
        tag.putFloat("hemothorax", hemothorax);
        tag.putFloat("heartRate", heartRate);
        tag.putFloat("systolic", systolic);
        tag.putFloat("respiration", respiration);
        tag.putFloat("oxygen", oxygen);
        tag.putFloat("fibrillation", fibrillation);
        tag.putBoolean("arrested", arrested);
        tag.putFloat("rhythmGuard", rhythmGuard);
        tag.putFloat("paced", paced);
        tag.putFloat("pain", pain);
        tag.putFloat("consciousness", consciousness);
        tag.putBoolean("unconscious", unconscious);
        tag.putFloat("immunity", immunity);
        tag.putFloat("sepsis", sepsis);
        CompoundTag habitTag = new CompoundTag();
        for (Drug drug : Drug.ALL) habitTag.putFloat(drug.name(), habit(drug));
        tag.put("habits", habitTag);
        CompoundTag organTag = new CompoundTag();
        for (Organ organ : Organ.ALL) organTag.putFloat(organ.name(), organ(organ));
        tag.put("organs", organTag);
        tag.putFloat("pneumothorax", pneumothorax);
        tag.putFloat("toxins", toxins);
        tag.putFloat("temperature", temperature);
        tag.putFloat("shock", shock);
        tag.putFloat("rush", rush);
        tag.putFloat("warmth", warmth);
        if (episode != null) tag.putString("episode", episode.name());
        tag.putFloat("grip", grip);
        tag.putFloat("episodeRest", episodeRest);
        tag.putInt("crises", crises);
        tag.putFloat("compression", compression);
        CompoundTag echoes = new CompoundTag();
        for (Episode each : Episode.ALL) if (aftermath[each.ordinal()] > 0) echoes.putFloat(each.name(), aftermath[each.ordinal()]);
        tag.put("aftermath", echoes);
        tag.putFloat("sprawled", sprawled);
        tag.putFloat("leftEye", leftEye);
        tag.putFloat("rightEye", rightEye);
        tag.putFloat("deafness", deafness);
        tag.putFloat("airway", airway);
        tag.putFloat("tube", tube);
        tag.putFloat("energy", energy);
        tag.putFloat("awake", awake);
        tag.putFloat("lungWater", lungWater);
        tag.putFloat("soaked", soaked);
        tag.putFloat("lungEdema", lungEdema);
        tag.putFloat("pneumonia", pneumonia);
        tag.putFloat("stress", stress);
        tag.putFloat("hardship", hardship);
        tag.putFloat("wet", wet);
        tag.putFloat("hydration", hydration);
        CompoundTag meals = new CompoundTag();
        for (Nutrient each : Nutrient.ALL) meals.putFloat(each.name(), nutrient(each));
        tag.put("nutrients", meals);
        CompoundTag illnesses = new CompoundTag(), defences = new CompoundTag();
        for (Illness each : Illness.ALL) {
            if (illness(each) > 0) illnesses.putFloat(each.name(), illness(each));
            if (antibodies(each) > 0) defences.putFloat(each.name(), antibodies(each));
        }
        tag.put("illnesses", illnesses);
        tag.put("antibodies", defences);
        tag.putInt("named", named);
        tag.putFloat("trip", trip);
        tag.putFloat("tripLength", tripLength);
        tag.putInt("wave", wave);
        tag.putInt("waves", waves);
        tag.putFloat("lull", lull);
        tag.putFloat("tripStrength", tripStrength);
        tag.putString("journey", journey.name());
        tag.putInt("tripSeed", tripSeed);
        tag.putBoolean("panicking", panicking);
        tag.putByte("lostHand", lostHand);
        CompoundTag causes = new CompoundTag();
        for (Episode each : Episode.ALL) if (building[each.ordinal()] > 0) causes.putFloat(each.name(), building[each.ordinal()]);
        tag.put("building", causes);
        slim(tag);
        return tag;
    }

    /** What is read as something else when it is missing. */
    private static final Set<String> NOT_ZERO = Set.of("energy", "hydration", "hardship", "fit", "tripStrength");

    /** A missing number is read as zero, so no zero has to be kept or sent. Most of a body is one. */
    private static void slim(CompoundTag tag) {
        for (String key : List.copyOf(tag.getAllKeys())) {
            Tag value = tag.get(key);
            if (value instanceof CompoundTag inner) slim(inner);
            else if (value instanceof ListTag list) list.forEach(each -> slim((CompoundTag) each));
            else if (value instanceof NumericTag number && number.getAsDouble() == 0 && !NOT_ZERO.contains(key)) tag.remove(key);
        }
    }

    public void load(CompoundTag tag) {
        ListTag limbList = tag.getList("limbs", Tag.TAG_COMPOUND);
        if (limbList.size() != limbs.length) return; // Not a state this version wrote: keep the current one.
        for (int i = 0; i < limbs.length; i++) limbs[i].load(limbList.getCompound(i));
        CompoundTag drugTag = tag.getCompound("drugs");
        for (Drug drug : Drug.ALL) drugs[drug.ordinal()] = drugTag.getFloat(drug.name());
        CompoundTag pendingTag = tag.getCompound("pending");
        for (Drug drug : Drug.ALL) pending[drug.ordinal()] = pendingTag.getFloat(drug.name());
        CompoundTag sourceTag = tag.getCompound("sources");
        sources.clear();
        for (Treatment treatment : Treatment.ALL) {
            CompoundTag one = sourceTag.getCompound(treatment.name());
            for (Drug drug : Drug.ALL) if (drug.name().equals(one.getString("drug"))) sources.put(treatment, new Source(drug, one.getFloat("weight")));
        }
        brain.load(tag.getCompound("brain"));
        for (Nutrient each : Nutrient.ALL) nutrients[each.ordinal()] = tag.contains("nutrients") ? tag.getCompound("nutrients").getFloat(each.name()) : Nutrient.USUAL;
        blood = tag.getFloat("blood");
        viscosity = tag.getFloat("viscosity");
        internalBleed = tag.getFloat("internalBleed");
        hemothorax = tag.getFloat("hemothorax");
        heartRate = tag.getFloat("heartRate");
        systolic = tag.getFloat("systolic");
        respiration = tag.getFloat("respiration");
        oxygen = tag.getFloat("oxygen");
        fibrillation = tag.getFloat("fibrillation");
        arrested = tag.getBoolean("arrested");
        rhythmGuard = tag.getFloat("rhythmGuard");
        paced = tag.getFloat("paced");
        pain = tag.getFloat("pain");
        consciousness = tag.getFloat("consciousness");
        unconscious = tag.getBoolean("unconscious");
        immunity = tag.getFloat("immunity");
        sepsis = tag.getFloat("sepsis");
        CompoundTag habitTag = tag.getCompound("habits");
        for (Drug drug : Drug.ALL) habits[drug.ordinal()] = habitTag.getFloat(drug.name());
        if (tag.contains("dependence")) setHabit(Drug.OPIOID, tag.getFloat("dependence")); // Bodies that only knew opioids.
        fatal = null;
        episode = null;
        String running = tag.getString("episode");
        for (Episode each : Episode.ALL) if (each.name().equals(running)) episode = each;
        grip = tag.getFloat("grip");
        episodeRest = tag.getFloat("episodeRest");
        crises = tag.getInt("crises");
        compression = tag.getFloat("compression");
        CompoundTag echoes = tag.getCompound("aftermath");
        for (Episode each : Episode.ALL) aftermath[each.ordinal()] = echoes.getFloat(each.name());
        sprawled = tag.getFloat("sprawled");
        leftEye = tag.getFloat("leftEye");
        rightEye = tag.getFloat("rightEye");
        deafness = tag.getFloat("deafness");
        airway = tag.getFloat("airway");
        tube = tag.getFloat("tube");
        energy = tag.contains("energy") ? tag.getFloat("energy") : 100;
        stress = tag.getFloat("stress");
        wet = tag.getFloat("wet");
        hardship = tag.contains("hardship") ? tag.getFloat("hardship") : Hardship.NORMAL;
        awake = tag.getFloat("awake");
        lungWater = tag.getFloat("lungWater");
        soaked = tag.getFloat("soaked");
        lungEdema = tag.getFloat("lungEdema");
        pneumonia = tag.getFloat("pneumonia");
        hydration = tag.contains("hydration") ? tag.getFloat("hydration") : 100;
        CompoundTag illnesses = tag.getCompound("illnesses"), defences = tag.getCompound("antibodies");
        for (Illness each : Illness.ALL) {
            illness[each.ordinal()] = illnesses.getFloat(each.name());
            antibodies[each.ordinal()] = defences.getFloat(each.name());
        }
        named = tag.getInt("named");
        trip = tag.getFloat("trip");
        tripLength = tag.getFloat("tripLength");
        wave = Math.max(trip > 0 ? 1 : 0, tag.getInt("wave"));
        waves = tag.getInt("waves");
        lull = tag.getFloat("lull");
        tripStrength = tag.contains("tripStrength") ? tag.getFloat("tripStrength") : 1;
        tripSeed = tag.getInt("tripSeed");
        panicking = tag.getBoolean("panicking");
        journey = Journey.LYSERGIDE;
        for (Journey each : Journey.ALL) if (each.name().equals(tag.getString("journey"))) journey = each;
        lostHand = tag.getByte("lostHand");
        CompoundTag causes = tag.getCompound("building");
        for (Episode each : Episode.ALL) building[each.ordinal()] = causes.getFloat(each.name());
        if (!tag.contains("organs")) return; // Written by 1.0, which had none of the rest.
        CompoundTag organTag = tag.getCompound("organs");
        for (Organ organ : Organ.ALL) setOrgan(organ, organTag.getFloat(organ.name()));
        pneumothorax = tag.getFloat("pneumothorax");
        toxins = tag.getFloat("toxins");
        temperature = tag.getFloat("temperature");
        shock = tag.getFloat("shock");
        rush = tag.getFloat("rush");
        warmth = tag.getFloat("warmth");
    }
}
