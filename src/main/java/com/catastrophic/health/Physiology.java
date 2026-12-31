package com.catastrophic.health;

import com.catastrophic.Config;
import javax.annotation.Nullable;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

/**
 * Advances a body through time. Wounds feed blood loss and infection, organs feed breathing, clotting and clearance,
 * and all of it decides pressure, oxygen, temperature and shock. {@link HealthState#deathCause()} reads the result.
 */
public final class Physiology {
    /** Seconds one step covers. */
    public static final float STEP = 0.5F;
    private static final float MINUTES = STEP / 60;
    private static final int FORECAST_SECONDS = 600;

    private Physiology() {}

    /**
     * @param exertion 0 at rest, 1 at a sprint. @param nourishment 0 starving, 1 well fed.
     * @param heat what the surroundings do to an unprotected body, in degrees Celsius per minute
     * @param dirt what gets into open wounds, per minute. Negative in water, which washes them
     * @param submerged whether the mouth is under water
     * @param air how much there is in a breath, 1 at the height of the sea
     * @param moisture how wet the body gets, per minute. Negative where it dries
     */
    public record Surroundings(boolean canBreathe, float exertion, float nourishment, boolean regenerating, float heat,
            boolean asleep, float dirt, boolean submerged, float air, float moisture) {
        public Surroundings(boolean canBreathe, float exertion, float nourishment, boolean regenerating, float heat, boolean asleep, float dirt, boolean submerged) {
            this(canBreathe, exertion, nourishment, regenerating, heat, asleep, dirt, submerged, 1, -20);
        }

        public Surroundings(boolean canBreathe, float exertion, float nourishment, boolean regenerating, float heat) {
            this(canBreathe, exertion, nourishment, regenerating, heat, false, 0, false);
        }

        public static Surroundings of(Player player) {
            boolean still = player.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4;
            boolean jumps = !player.onGround() && !player.isPassenger() && !player.getAbilities().flying && !still;
            // Swinging a pickaxe or a sword is work as well.
            float exertion = player.isSprinting() || player.isSwimming() ? 1 : Math.max(still ? 0 : jumps ? 0.6F : 0.2F, player.swinging ? 0.6F : 0);
            float air = Climate.ambient(player);
            return new Surroundings(player.getAirSupply() > 0 && !player.isInWall(), exertion,
                    player.getFoodData().getFoodLevel() / 20F, player.hasEffect(MobEffects.REGENERATION), Climate.heat(player, exertion, air),
                    player.isSleeping(), dirt(player), player.isUnderWater(), Climate.air(player), Climate.moisture(player, air));
        }

        /** Under water with nothing left to hold. */
        public boolean drowning() {
            return submerged && !canBreathe;
        }

        /** Soil gets into the wounds of those who walk on it, and more into those of who lies in it. */
        private static float dirt(Player player) {
            if (player.isInWater()) return -90;
            var ground = player.level().getBlockState(player.getOnPos());
            boolean soil = ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(Blocks.GRAVEL) || ground.is(Blocks.SOUL_SAND) || ground.is(Blocks.SOUL_SOIL);
            return soil ? player.isVisuallySwimming() ? 25 : 4 : 1;
        }

    }

    /** How a body ends if nobody helps. */
    public record Forecast(DeathCause cause, int seconds) {}

    /** Plays the future forward without chance events. Null if the body is still alive after ten minutes. */
    @Nullable
    public static Forecast forecast(HealthState state, Surroundings around) {
        HealthState s = new HealthState();
        s.load(state.save());
        for (float t = 0; t < FORECAST_SECONDS; t += STEP) {
            DeathCause cause = s.deathCause();
            if (cause != null) return new Forecast(cause, (int) t);
            step(s, around, null);
        }
        return null;
    }

    /** @param random decides chance events; null leaves them out */
    public static void step(HealthState s, Surroundings around, @Nullable RandomSource random) {
        float nourishment = around.nourishment * (0.3F + 0.7F * s.organ(Organ.STOMACH) / 100);
        s.decayDrugs(STEP);
        s.grow(MINUTES);
        s.fadeAftermath(STEP);
        overdoses(s, random);
        limbs(s, nourishment, around, random);
        for (Illness each : Illness.ALL) each.step(s, s.course() * Config.of(Config.ILLNESS_SPEED), random);
        catchIllness(s, random);
        organs(s, nourishment, around, random);
        blood(s, nourishment, random);
        thirst(s, around);
        hunger(s, around, random);
        water(s, around, random);
        lungs(s, around);
        heart(s, around, random);
        temperature(s, around);
        pain(s);
        shock(s);
        senses(s, around, random);
        brain(s, around, random);
        Episode.step(s, around, random);
    }

    static boolean perMinute(@Nullable RandomSource random, float chance) {
        return random != null && random.nextFloat() < chance * MINUTES;
    }

    private static float towards(float value, float target, float down, float up) {
        return value + Mth.clamp(target - value, -down * STEP, up * STEP);
    }

    /** What too much of a drug does, each in its own way. Some of it goes on long after the relief is over. */
    private static void overdoses(HealthState s, @Nullable RandomSource random) {
        BrainState brain = s.brain;
        for (Drug drug : Drug.ALL) {
            float over = Math.min(2.5F, s.overdose(drug)) * MINUTES;
            if (over <= 0) continue;
            float perMinute = over / MINUTES;
            switch (drug) {
                case EPINEPHRINE -> {
                    s.setOrgan(Organ.HEART, Math.max(1, s.organ(Organ.HEART) - 8 * over));
                    if (perMinute(random, 4 * perMinute)) s.fibrillate(10);
                }
                case ANALGESIC -> {
                    s.setOrgan(Organ.STOMACH, s.organ(Organ.STOMACH) - 16 * over);
                    s.setOrgan(Organ.KIDNEYS, s.organ(Organ.KIDNEYS) - 16 * over);
                }
                case PARACETAMOL -> s.setOrgan(Organ.LIVER, s.organ(Organ.LIVER) - 26 * over);
                case MANNITOL -> {
                    s.setOrgan(Organ.KIDNEYS, s.organ(Organ.KIDNEYS) - 18 * over);
                    s.blood -= 0.5F * over;
                }
                case KETAMINE, ANTIHISTAMINE -> brain.delirium = Math.min(100, brain.delirium + 40 * over);
                case LIDOCAINE -> {
                    brain.epilepsy = Math.min(100, brain.epilepsy + 90 * over);
                    if (perMinute(random, 2.5F * perMinute)) s.fibrillate(20);
                }
                case AMIODARONE -> {
                    if (!s.arrested && perMinute(random, 1.6F * perMinute)) s.arrest();
                }
                case ATROPINE -> {
                    brain.delirium = Math.min(100, brain.delirium + 45 * over);
                    s.temperature += 1.6F * over;
                }
                case HALOPERIDOL -> {
                    if (perMinute(random, 0.9F * perMinute)) s.fibrillate(5);
                }
                case AMOXICILLIN -> s.toxins = Math.min(100, s.toxins + 9 * over);
                case DOXYCYCLINE -> s.setOrgan(Organ.STOMACH, s.organ(Organ.STOMACH) - 14 * over);
                case CIPROFLOXACIN -> {
                    for (BodyPart part : BodyPart.ALL) if (part.isLimb()) s.limb(part).nerve = Math.min(100, s.limb(part).nerve + 18 * over);
                }
                case CEFTRIAXONE -> s.setOrgan(Organ.LIVER, s.organ(Organ.LIVER) - 12 * over);
                case VANCOMYCIN -> {
                    s.setOrgan(Organ.KIDNEYS, s.organ(Organ.KIDNEYS) - 28 * over);
                    s.deafness = Math.max(s.deafness, Math.min(60, 40 * perMinute));
                }
                case MEROPENEM -> brain.epilepsy = Math.min(100, brain.epilepsy + 50 * over);
                case AMPHOTERICIN -> {
                    s.setOrgan(Organ.KIDNEYS, s.organ(Organ.KIDNEYS) - 36 * over);
                    s.toxins = Math.min(100, s.toxins + 6 * over);
                }
                case OSELTAMIVIR -> brain.delirium = Math.min(100, brain.delirium + 14 * over);
                case ALBENDAZOLE -> s.setOrgan(Organ.LIVER, s.organ(Organ.LIVER) - 22 * over);
                case QUININE -> {
                    s.deafness = Math.max(s.deafness, Math.min(80, 80 * perMinute));
                    if (perMinute(random, 0.8F * perMinute)) s.fibrillate(5);
                }
                case AMPHETAMINE -> {
                    s.setOrgan(Organ.HEART, Math.max(1, s.organ(Organ.HEART) - 9 * over));
                    s.temperature += 1.3F * over;
                    brain.delirium = Math.min(100, brain.delirium + 30 * over);
                    if (perMinute(random, 2 * perMinute)) s.fibrillate(10);
                }
                case LABETALOL -> {
                    if (!s.arrested && perMinute(random, 1.2F * perMinute)) s.arrest();
                }
                case NOREPINEPHRINE -> { // Hands and feet get no blood at all any more.
                    for (BodyPart part : BodyPart.ALL) if (part.outermost()) s.limb(part).muscle = Math.max(0, s.limb(part).muscle - 30 * over);
                    s.setOrgan(Organ.HEART, Math.max(1, s.organ(Organ.HEART) - 10 * over));
                }
                case DEXAMETHASONE -> s.setOrgan(Organ.STOMACH, s.organ(Organ.STOMACH) - 15 * over);
                case PSYCHEDELIC -> brain.delirium = Math.min(100, brain.delirium + 20 * over);
                case NAPROXEN, KETOROLAC -> {
                    s.setOrgan(Organ.STOMACH, s.organ(Organ.STOMACH) - 18 * over);
                    s.setOrgan(Organ.KIDNEYS, s.organ(Organ.KIDNEYS) - 20 * over);
                }
                case METAMIZOLE -> s.immunity = Math.max(0, s.immunity - 45 * over);
                case GABAPENTIN, LEVETIRACETAM -> brain.delirium = Math.min(100, brain.delirium + 18 * over);
                case NITROUS_OXIDE -> { // There is no air in it.
                    s.oxygen = Math.max(20, s.oxygen - 160 * over);
                    for (BodyPart part : BodyPart.ALL) if (part.outermost()) s.limb(part).nerve = Math.min(100, s.limb(part).nerve + 12 * over);
                }
                case DEXMEDETOMIDINE -> {
                    if (!s.arrested && perMinute(random, 1.1F * perMinute)) s.arrest();
                }
                case SUMATRIPTAN, NITROGLYCERIN -> s.setOrgan(Organ.HEART, Math.max(1, s.organ(Organ.HEART) - 9 * over));
                case SALBUTAMOL, ONDANSETRON -> {
                    if (perMinute(random, 1.2F * perMinute)) s.fibrillate(5);
                }
                case TRANEXAMIC_ACID -> {
                    brain.epilepsy = Math.min(100, brain.epilepsy + 40 * over);
                    s.viscosity = Math.min(100, s.viscosity + 30 * over);
                }
                case FUROSEMIDE -> {
                    s.drink(-28 * over);
                    s.deafness = Math.max(s.deafness, Math.min(70, 60 * perMinute));
                }
                case MODAFINIL -> {
                    brain.delirium = Math.min(100, brain.delirium + 25 * over);
                    s.stress = Math.min(100, s.stress + 40 * over);
                }
                default -> {} // Opioids and sedatives stop the breath, see lungs.
            }
        }
    }

    /** Eyes, ears, sleep, and what the mind cannot put away. */
    private static void senses(HealthState s, Surroundings around, @Nullable RandomSource random) {
        if (s.leftEye < 70) s.leftEye = Math.max(0, s.leftEye - 2 * MINUTES);
        if (s.rightEye < 70) s.rightEye = Math.max(0, s.rightEye - 2 * MINUTES);
        s.deafness = Math.max(0, s.deafness - (s.deafness > HealthState.DEAF ? 0.7F : 1.7F) * STEP); // A minute, from nothing at all to every whisper.
        s.airway = Math.max(0, s.airway - (3 + s.drug(Drug.DEXAMETHASONE) * 0.12F + s.drug(Drug.SALBUTAMOL) * 0.3F) * MINUTES);
        s.tube = Math.max(0, s.tube - STEP);
        s.stress = Mth.clamp(s.stress - (0.7F + s.drug(Drug.DIAZEPAM) * 0.04F + s.drug(Drug.DEXMEDETOMIDINE) * 0.05F + s.drug(Drug.MELATONIN) * 0.015F - s.drug(Drug.AMPHETAMINE) * 0.025F + s.tripping() * 30) * MINUTES, 0, 100);
        if (s.journeyOn(STEP) && random != null) wave(s, random);
        s.energy = Math.min(100, s.energy + (s.drug(Drug.AMPHETAMINE) * 0.2F + s.drug(Drug.MODAFINIL) * 0.06F - Math.max(s.craving(Drug.AMPHETAMINE), s.craving(Drug.MODAFINIL)) * 0.03F) * MINUTES);
        // More than two hours at rest, less than one on the run.
        s.energy = Mth.clamp(s.energy + (around.asleep ? 9 * STEP : -((0.7F + 0.9F * around.exertion) * (1 + s.dry()) * (1 - Math.min(0.7F, s.drug(Drug.MELATONIN) * 0.012F) * (1 - around.exertion)) + s.pain * 0.006F + Math.max(0, Math.abs(s.temperature - 37) - 1.5F) * 0.6F) * MINUTES), 0, 100);
        // One night, which is a few seconds in bed, makes up for five days. Being drugged is a poor kind of sleep, fainting is none.
        if (around.asleep) s.awake = Math.max(0, s.awake - HealthState.DAY * STEP);
        else if (s.unconscious && (s.drug(Drug.DIAZEPAM) > 15 || s.drug(Drug.KETAMINE) > 40 || s.drug(Drug.PROPOFOL) > 20)) s.awake = Math.max(0, s.awake - 24 * STEP);
        else s.awake += STEP * Config.of(Config.SLEEPINESS);
        float days = s.daysAwake();
        s.stress = Math.min(100, s.stress + Math.max(0, days - 3) * 0.5F * MINUTES);
        s.brain.amnesia = Math.min(100, s.brain.amnesia + Math.max(0, days - 4.5F) * 1.2F * MINUTES);
        // The eyes fall shut for a second. The body goes on with what it was doing.
        float nod = Math.max(0, 12 - s.vigor()) * 0.2F + Math.max(0, days - 3.5F) * 0.55F;
        if (!s.unconscious && s.drug(Drug.EPINEPHRINE) < 20 && s.drug(Drug.AMPHETAMINE) < 15 && s.drug(Drug.MODAFINIL) < 15 && s.rush < 20 && perMinute(random, nod)) {
            s.energy = Math.min(100, s.energy + 1.5F);
            s.events.add(MedicalEvent.NODDED_OFF);
        }
    }

    /** Some of them do not leave the body in peace either. */
    private static void wave(HealthState s, RandomSource random) {
        if (s.journey == Journey.AYAHUASCA) {
            s.events.add(MedicalEvent.VOMITED);
            s.drink(-5);
            s.toxins = Math.max(0, s.toxins - 6);
        } else if (s.journey == Journey.IBOGAINE && random.nextFloat() < 0.04F * s.course()) {
            s.fibrillate(5);
        } else if (s.journey == Journey.DRAGONFLY) { // It closes the vessels, and fingers and toes go white.
            for (BodyPart part : BodyPart.ALL) if (part.outermost()) s.limb(part).nerve = Math.min(100, s.limb(part).nerve + 12);
        }
    }

    private static void limbs(HealthState s, float nourishment, Surroundings around, @Nullable RandomSource random) {
        float healing = (0.3F + nourishment) * (around.regenerating ? 5 : 1) * (around.asleep ? 3 : 1) * (1 - 0.6F * s.sleepDebt()) * (1 - 0.5F * s.dry()) * (1 - 0.6F * s.lacking(Nutrient.PROTEIN)) * (1 - 0.6F * s.lacking(Nutrient.VITAMIN_C)) * Config.of(Config.HEALING) * MINUTES;
        float clotting = s.clotting(), course = s.course() * MINUTES;
        float worst = 0;
        Strain strain = null;
        for (BodyPart part : BodyPart.ALL) {
            LimbState limb = s.limb(part);
            if (limb.bleed > 0) {
                float speed = clotting * (1 + limb.dressing * 5) * MINUTES;
                limb.bleed = Math.max(0, limb.bleed - (0.016F + limb.bleed * 0.06F) * speed);
            }
            limb.artery = limb.artery < 0.02F ? 0 : limb.artery - 0.02F * clotting * MINUTES;
            limb.numb = Math.max(0, limb.numb - STEP);
            if (limb.nerve < 70) limb.nerve = Math.max(0, limb.nerve - 0.8F * healing);
            // Meat crushed in its sheath swells against itself until it dies.
            limb.swelling = Mth.clamp(limb.swelling + (limb.swelling > 30 ? (limb.splint ? 1 : 3.5F) * course : -5 * MINUTES), 0, 100);
            if (limb.swelling > 60) {
                limb.muscle = Math.max(0, limb.muscle - 4 * course);
                limb.nerve = Math.min(100, limb.nerve + 4 * course);
            }
            float bite = part.outermost() && !limb.severed && s.warmth <= 0 ? Math.max(0, chill(s, around) - 1.1F) * 2.5F : 0;
            limb.frost = Mth.clamp(limb.frost + (bite > 0 ? bite : s.temperature > 35 && around.heat > -0.7F ? -4 : 0) * MINUTES, 0, 100);
            // Ice crystals cut the skin open from inside. What thaws again is a wound.
            if (limb.frost > 35) limb.skin = Math.max(20, limb.skin - (limb.frost - 35) * 0.12F * course);
            boolean raw = limb.skin < 90 && limb.dressing <= 0;
            limb.dirt = Mth.clamp(limb.dirt + (raw ? around.dirt * (part.isLeg() ? 1.5F : 1) : limb.skin >= 90 ? -20 : 0) * MINUTES, 0, 100);
            limb.antiseptic = Math.max(0, limb.antiseptic - STEP);
            limb.pressed = Math.max(0, limb.pressed - STEP);
            infection(s, part, limb, around, random);
            if (limb.infection > worst) {
                worst = limb.infection;
                strain = limb.strain;
            }

            boolean starved = s.bloodCutOff(part) && !limb.severed;
            if (starved) {
                limb.ischemia += STEP;
                if (limb.ischemia > 240) limb.muscle = Math.max(0, limb.muscle - 4 * course);
            } else {
                limb.ischemia = Math.max(0, limb.ischemia - STEP * 4);
                float clean = limb.infection > 40 ? 0.05F : limb.infection > 20 ? 0.3F : 1;
                limb.muscle = Math.min(100 - limb.necrosis, limb.muscle + 2 * healing * clean);
                if (limb.bleed < 0.05F) limb.skin = Math.min(100 - limb.burn * 0.6F, limb.skin + (limb.dressing > 0 ? 5 : 2.5F) * healing * clean);
                limb.burn = Math.max(0, limb.burn - 1.2F * healing * clean);
            }
            float rot = limb.severed ? 0 : Math.max(limb.ischemia > 420 ? 5 : 0, Math.max(limb.frost > 65 ? 2.5F : 0, limb.infection > 75 ? 0.9F * limb.strain.rot : 0));
            if (rot > 0) limb.necrosis = Math.min(100, limb.necrosis + rot * course);
            else if (limb.necrosis > LimbState.NECROSIS_LIMIT) limb.necrosis = Math.min(100, limb.necrosis + 0.5F * course);
            else limb.necrosis = Math.max(0, limb.necrosis - 2 * healing);

            if (limb.dressing > 0) limb.dressing = limb.skin >= 100 ? 0 : Math.max(0, limb.dressing - 0.04F * MINUTES);
            if (limb.fracture > 0) limb.fracture = Math.max(0, limb.fracture - healing * (limb.splint ? 1.9F + limb.fit : 1));
            if (limb.dislocation > 0) limb.dislocation = Math.max(0, limb.dislocation - healing * (limb.splint ? 8 : 4));
        }

        if (s.pneumonia > worst) {
            worst = s.pneumonia;
            strain = Strain.PSEUDOMONAS;
        }
        float medicine = 0;
        if (strain != null) medicine = s.antibiotic(strain);
        else for (Strain each : Strain.ALL) medicine = Math.max(medicine, s.antibiotic(each));
        float resistance = 0.8F + medicine * 0.05F;
        s.sepsis = Mth.clamp(s.sepsis + ((worst > 70 ? (worst - 40) * 0.05F * s.course() * Config.of(Config.INFECTION_SPEED) : 0) - resistance) * MINUTES, 0, 100);
        float wantedImmunity = 40 + 60 * nourishment - s.dry() * 45 - Math.min(30, s.drug(Drug.DEXAMETHASONE) * 0.4F) - s.sepsis * 0.3F - s.burnedShare() * 0.5F - s.lacking(Nutrient.PROTEIN) * 25 - s.lacking(Nutrient.VITAMIN_C) * 15 - (s.inWithdrawal() ? 20 : 0) - Math.max(0, 60 - s.vigor()) * 0.6F;
        s.immunity = Mth.clamp(towards(s.immunity, wantedImmunity, 0.03F, 0.05F), 0, 100);
    }

    /** An infection takes days. Untreated it moves on to the parts next to it. */
    private static void infection(HealthState s, BodyPart part, LimbState limb, Surroundings around, @Nullable RandomSource random) {
        if (limb.severed && limb.skin >= 75 || limb.severed && part.upstream != null && s.limb(part.upstream).severed) {
            limb.infection = 0;
            return;
        }
        boolean open = limb.skin < 75 || limb.necrosis > 0 || limb.frost > 45;
        if (limb.infection > 0) {
            boolean fed = open || part == BodyPart.ABDOMEN && s.organ(Organ.STOMACH) < 60 || neighbour(s, part, 50) != null;
            float growth = fed ? (2.2F - s.immunity * 0.012F) * limb.strain.growth * s.course() * Config.of(Config.INFECTION_SPEED) : -1.5F;
            if (limb.antiseptic > 0) growth -= limb.infection < 30 ? 6 : 2; // It only reaches what lies on the surface.
            growth -= s.antibiotic(limb.strain) * 0.045F;
            // Medicine does not reach dead tissue, so it keeps feeding the infection.
            if (limb.necrosis > LimbState.NECROSIS_LIMIT) growth = Math.max(growth, 0.3F);
            limb.infection = Mth.clamp(limb.infection + growth * MINUTES, 0, 100);
            if (limb.infection <= 0) limb.cultured = limb.identified = false;
            return;
        }
        LimbState source = Config.SPREADING.get() ? neighbour(s, part, 60) : null;
        if (source != null && limb.antiseptic <= 0 && perMinute(random, source.infection * 0.0006F * s.course())) {
            limb.infection = 5;
            limb.strain = source.strain;
            limb.identified = source.identified;
        } else if (limb.antiseptic <= 0 && open) {
            float chance = (limb.dressing > 0 ? 0.01F : 0.05F) * (1 + limb.burn / 40) * (1 + limb.dirt / 30) * (1 + limb.necrosis / 12) * s.course() * Config.of(Config.WOUND_INFECTION);
            if (perMinute(random, chance)) infect(limb, around, random);
        }
    }

    /** The worst part next to this one with at least so much infection. */
    @Nullable
    private static LimbState neighbour(HealthState s, BodyPart part, float least) {
        LimbState worst = null;
        for (BodyPart each : BodyPart.ALL) {
            LimbState limb = s.limb(each);
            if (each.touches(part) && limb.infection >= least && (worst == null || limb.infection > worst.infection)) worst = limb;
        }
        return worst;
    }

    /** Where a wound was decides what lives in it. */
    private static void infect(LimbState limb, Surroundings around, RandomSource random) {
        limb.infection = 5;
        limb.cultured = limb.identified = false;
        float roll = random.nextFloat(), rare = random.nextFloat();
        if (around.dirt < 0 || limb.burn > 25 && roll < 0.5F) limb.strain = around.dirt < 0 && rare < 0.2F ? Strain.VIBRIO : Strain.PSEUDOMONAS;
        else if (limb.necrosis > 5 || roll < limb.dirt / 130) limb.strain = rare < 0.25F ? Strain.MUCOR : Strain.CLOSTRIDIUM;
        else limb.strain = random.nextFloat() < 0.6F ? Strain.STREPTOCOCCUS : rare < 0.25F ? Strain.RESISTANT_STAPHYLOCOCCUS : Strain.STAPHYLOCOCCUS;
    }

    /** What a body catches by being cold and wet, or through dirt that went deep. Everything else comes from outside, see Contagion. */
    private static void catchIllness(HealthState s, @Nullable RandomSource random) {
        float likely = s.course() * Config.of(Config.ILLNESS);
        if (s.wet > 40 && s.temperature < 36.3F && perMinute(random, 0.03F * likely)) s.contract(Illness.INFLUENZA);
        for (BodyPart part : BodyPart.ALL) {
            LimbState limb = s.limb(part);
            if (limb.dirt > 35 && limb.muscle < 75 && limb.skin < 70 && perMinute(random, 0.012F * likely)) s.contract(Illness.TETANUS);
        }
    }

    /** Water leaves with every breath, and with sweat, blood and fever. Asleep, a whole night passes in seconds, but nobody dries out in bed. */
    private static void thirst(HealthState s, Surroundings around) {
        float heat = Math.max(0, around.heat) * Config.of(Config.WEATHER);
        float loss = (around.asleep && s.hydration > 45 ? 110 : 0.9F + 3.4F * around.exertion + heat * 3 + Math.max(0, s.temperature - 37.6F) * 1.3F + s.burnedShare() * 0.06F)
                * Config.of(Config.THIRST) * MINUTES;
        s.drink(-loss - s.drug(Drug.FUROSEMIDE) * 0.07F * MINUTES);
        float dry = s.dry();
        if (dry <= 0.55F) return;
        // The kidneys go first, then the head.
        s.setOrgan(Organ.KIDNEYS, s.organ(Organ.KIDNEYS) - (dry - 0.55F) * 12 * s.course() * MINUTES);
        if (dry > 0.9F) s.brain.integrity = Math.max(0, s.brain.integrity - (dry - 0.9F) * 60 * s.course() * MINUTES);
    }

    /** Food is more than a full stomach. Work burns sugar, and the rest is missed only days later, each in its own way. */
    private static void hunger(HealthState s, Surroundings around, @Nullable RandomSource random) {
        float speed = Config.of(Config.NUTRITION);
        for (Nutrient each : Nutrient.ALL) s.feed(each, -each.perDay * speed * STEP / HealthState.DAY);
        // A full stomach makes up for what a quiet body burns. An empty one takes what is left.
        float burnt = 0.3F + 3 * around.exertion * around.exertion + Math.max(0, 0.3F - around.nourishment) * 14 + Math.max(0, 36 - s.temperature) * 0.5F;
        float made = s.nutrient(Nutrient.SUGAR) < 60 ? 0.5F * around.nourishment : 0;
        s.feed(Nutrient.SUGAR, around.asleep ? 0 : (made - burnt) * speed * MINUTES);
        s.energy = Math.max(0, s.energy - s.lacking(Nutrient.IRON) * (0.5F + around.exertion) * MINUTES);
        // Without vitamin C not even an old scar holds.
        float scurvy = s.lacking(Nutrient.VITAMIN_C);
        if (scurvy < 0.5F || !perMinute(random, (scurvy - 0.4F) * 0.4F)) return;
        LimbState limb = s.limb(BodyPart.ALL[random.nextInt(BodyPart.ALL.length)]);
        if (limb.severed) return;
        limb.skin = Math.max(30, limb.skin - 18);
        limb.bleed = Math.min(2, limb.bleed + 0.05F);
    }

    private static void organs(HealthState s, float nourishment, Surroundings around, @Nullable RandomSource random) {
        float pressure = Config.of(Config.BLOOD_PRESSURE), strain = s.hypertension();
        float starvation = Math.max(0, 62 - s.systolic) * 0.08F * pressure + Math.max(0, s.shock - 55) * 0.1F;
        for (Organ organ : Organ.ALL) {
            float health = s.organ(organ);
            if (health <= 0) continue;
            float change = health < 20 ? -1.5F : 0.7F * (0.3F + nourishment) * (around.regenerating ? 6 : 1) * (around.asleep ? 3 : 1);
            if (organ == Organ.LIVER || organ == Organ.KIDNEYS || organ == Organ.STOMACH) change -= starvation;
            if (organ == Organ.HEART || organ == Organ.KIDNEYS) change -= strain * 5; // Every beat against a wall.
            if (organ == Organ.HEART && s.fibrillation > 0) change -= 4;
            // Slow damage never finishes the heart. That takes a direct hit.
            s.setOrgan(organ, Math.max(organ == Organ.HEART ? 1 : 0, health + change * MINUTES));
        }

        float dead = 0;
        for (BodyPart part : BodyPart.ALL) dead += s.limb(part).necrosis;
        float gained = dead * 0.04F + Math.max(0, 60 - s.organ(Organ.LIVER)) * 0.12F + Math.max(0, 60 - s.organ(Organ.KIDNEYS)) * 0.15F;
        float cleared = 5 * (s.organ(Organ.LIVER) + s.organ(Organ.KIDNEYS)) / 200;
        s.toxins = Mth.clamp(s.toxins + (gained * s.course() - cleared) * MINUTES, 0, 100);

        LimbState abdomen = s.limb(BodyPart.ABDOMEN);
        if (s.organ(Organ.STOMACH) < 60 && abdomen.infection < 10 && perMinute(random, 0.12F * Config.of(Config.WOUND_INFECTION))) abdomen.infection = 20;

        LimbState thorax = s.limb(BodyPart.THORAX);
        boolean punctured = Math.min(s.organ(Organ.LEFT_LUNG), s.organ(Organ.RIGHT_LUNG)) < 70;
        boolean open = thorax.skin < 80 && thorax.dressing < 0.3F;
        s.pneumothorax = Mth.clamp(s.pneumothorax + (punctured && open ? 14 * s.course() : -2) * MINUTES, 0, 100);
    }

    private static void blood(HealthState s, float nourishment, @Nullable RandomSource random) {
        s.blood -= s.totalBleedRate() * MINUTES;
        // New blood wants iron.
        float made = Mth.clamp(HealthState.FULL_BLOOD - s.blood, 0, 0.06F * (0.3F + nourishment) * (1 - 0.7F * s.lacking(Nutrient.IRON)) * MINUTES);
        s.blood = Math.max(0, s.blood + made);
        s.feed(Nutrient.IRON, -made * 12 * Config.of(Config.NUTRITION));
        if (s.internalBleed > 0) {
            s.hemothorax = Math.min(100, s.hemothorax + s.internalBleed * 60 * s.course() * MINUTES);
            s.internalBleed = Math.max(0, s.internalBleed - (0.006F + s.internalBleed * 0.05F) * s.clotting() * MINUTES);
        } else {
            s.hemothorax = Math.max(0, s.hemothorax - 1.5F * MINUTES);
        }
        s.viscosity = towards(s.viscosity, s.dry() * 48, 6 / 60F, 6 / 60F); // Less water, thicker blood.
        if (s.viscosity > 65 && perMinute(random, 0.35F * s.course())) {
            Organ lung = random.nextBoolean() ? Organ.LEFT_LUNG : Organ.RIGHT_LUNG;
            s.setOrgan(lung, s.organ(lung) - 55);
            s.setOrgan(Organ.HEART, Math.max(5, s.organ(Organ.HEART) - 20));
            s.pain = Math.min(100, s.pain + 40);
            s.events.add(MedicalEvent.EMBOLISM);
        }
    }

    /** Water goes in fast and comes out slowly, and what it washed away is only missed later. */
    private static void water(HealthState s, Surroundings around, @Nullable RandomSource random) {
        if (around.drowning()) {
            // Awake, the throat locks for a while, and a fight against the reflex keeps it locked. Out cold, nothing does.
            float flow = s.unconscious ? 4.5F : s.episode == Episode.DROWNING ? 1.5F - s.grip * 0.012F : 1;
            s.lungWater = Math.min(100, s.lungWater + flow * (s.tube > 0 ? 0.3F : 1) * STEP);
            if (s.lungWater > 15) s.soaked = Math.max(s.soaked, s.lungWater);
        } else if (s.lungWater > 0) {
            s.lungWater = Math.max(0, s.lungWater - (s.unconscious ? 0.12F : 0.7F) * STEP);
            if (!s.unconscious && perMinute(random, 8)) s.events.add(MedicalEvent.COUGHED_WATER);
        } else if (s.soaked > 0) {
            float weeps = Math.min(s.soaked, 9 * MINUTES);
            s.soaked -= weeps;
            s.lungEdema = Math.min(100, s.lungEdema + weeps * 1.15F);
            if (s.pneumonia <= 0 && perMinute(random, 0.12F + s.soaked * 0.003F)) s.pneumonia = 12;
        }
        // Water is drawn out of the lungs like out of the brain, or held back by the pressure of a tube.
        s.lungEdema = Math.min(100, s.lungEdema + Math.max(0, s.hypertension() - 0.6F) * 14 * MINUTES);
        s.lungEdema = Math.max(0, s.lungEdema - (2.2F + (s.drug(Drug.MANNITOL) > 15 ? 14 : 0) + s.drug(Drug.DEXAMETHASONE) * 0.05F + s.drug(Drug.FUROSEMIDE) * 0.35F + (s.tube > 0 ? 7 : 0)) * MINUTES);
        // shortcut: always the germ that lives in water, give the lungs their own strain when they can be infected any other way
        float growth = s.lungEdema > 10 || s.lungWater > 5 ? 3 : 4.2F - s.immunity * 0.046F;
        if (s.pneumonia > 0) s.pneumonia = Mth.clamp(s.pneumonia + (growth * 0.4F * (growth > 0 ? Config.of(Config.INFECTION_SPEED) : 1) - s.antibiotic(Strain.PSEUDOMONAS) * 0.06F) * MINUTES, 0, 100);
    }

    private static void lungs(HealthState s, Surroundings around) {
        LimbState thorax = s.limb(BodyPart.THORAX);
        // Every step up takes something out of the breath, and the chest makes up for it as long as it can.
        float thin = Math.min(0.9F, (1 - around.air) * (0.4F + 0.6F * s.course()));
        float drive = 16 + thin * 42 + around.exertion * (14 + s.lacking(Nutrient.IRON) * 10) + s.pain * 0.08F + Math.max(0, 94 - s.oxygen) * 0.2F + s.shock * 0.06F;
        // Opioids and sedatives are bad enough alone. Together they are worse than their sum.
        float opioid = s.opioidEffect(), sedative = s.drug(Drug.DIAZEPAM);
        drive *= Mth.clamp(1.05F - opioid / 112 - sedative / 330 - opioid * (sedative + s.drug(Drug.GABAPENTIN) * 0.6F) / 9000 - Math.max(0, s.drug(Drug.KETAMINE) - 90) / 160, 0, 1);
        drive *= Mth.clamp(1.1F - s.drug(Drug.PROPOFOL) / 70, 0, 1);
        drive *= Mth.clamp(thorax.muscle / 30, 0, 1) * (1 - 0.5F * Illness.TETANUS.felt(s));
        if (thorax.fracture > 0) drive *= 0.8F; // Broken ribs make every breath shallow.
        if (s.intracranialPressure() > 70) drive *= 0.5F;
        if (s.brain.seizure > 0) drive *= 0.4F;
        drive *= 1 - s.brain.lobe(Lobe.BRAINSTEM) * 0.004F;
        if (s.arrested) drive = s.compression > 0 ? 9 : 0;
        if (s.tube > 0) drive = Math.max(drive, 13);
        s.respiration = towards(s.respiration, drive, 4, 4);

        // Healthy lungs have a third to spare.
        float airflow = around.canBreathe ? s.respiration / 12 * Math.min(1, s.lungCapacity() * 1.33F) : 0;
        float wanted = Mth.clamp(airflow, 0, 1) * (99 - thin * (62 + 22 * around.exertion) * Mth.clamp(1.35F - s.respiration / 60, 0.7F, 1.1F));
        s.oxygen += (wanted - s.oxygen) * (wanted < s.oxygen ? 0.03F : 0.2F) * STEP;
    }

    private static void heart(HealthState s, Surroundings around, @Nullable RandomSource random) {
        s.rhythmGuard = Math.max(0, s.rhythmGuard - STEP);
        s.paced = Math.max(0, s.paced - STEP);
        s.rush = Math.max(s.dread() * 60, s.rush - 2.5F * STEP);
        float health = s.organ(Organ.HEART);
        if (!s.arrested) {
            float wanted = 72 + (HealthState.FULL_BLOOD - s.blood) * 30 + s.pain * 0.25F + around.exertion * 45
                    + s.drug(Drug.EPINEPHRINE) * 0.5F + s.drug(Drug.ATROPINE) * 0.4F - s.drug(Drug.AMIODARONE) * 0.28F + s.drug(Drug.AMPHETAMINE) * 0.5F - s.drug(Drug.LABETALOL) * 0.4F + s.drug(Drug.SALBUTAMOL) * 0.3F + s.drug(Drug.NITROGLYCERIN) * 0.15F - s.drug(Drug.DEXMEDETOMIDINE) * 0.35F
                    - (s.journey == Journey.IBOGAINE ? s.tripping() * 14 : s.journey == Journey.DRAGONFLY ? s.tripping() * -30 : 0) + s.dry() * 28 + s.lacking(Nutrient.IRON) * 16 + s.lacking(Nutrient.SUGAR) * 14 + s.rush * 0.4F + s.sepsis * 0.4F + s.shock * 0.3F
                    + Math.max(0, 90 - s.oxygen) * 0.6F + Math.max(0, s.temperature - 37.5F) * 9
                    + (s.inWithdrawal() ? 20 : 0) - s.opioidEffect() * 0.2F - Math.max(0, 34 - s.temperature) * 7;
            if (s.paced > 0) wanted = Mth.clamp(wanted, 70, 105);
            s.heartRate = towards(s.heartRate, Mth.clamp(wanted + s.fibrillation, 30, 240), 8, 12);

            if (s.fibrillation > 0) {
                s.fibrillation += 100 / 95F * STEP * (s.drug(Drug.AMIODARONE) > 25 ? 0.55F : 1) * s.course();
                if (s.fibrillation >= 100) s.arrest();
            } else if (s.rhythmGuard <= 0) {
                float risk = Math.max(0, 62 - s.systolic) * 0.08F + Math.max(0, s.heartRate - 185) * 0.05F
                        + Math.max(0, 60 - s.oxygen) * 0.05F + Math.max(0, 50 - health) * 0.012F
                        + Math.max(0, 30 - s.temperature) * 0.3F + Math.max(0, s.toxins - 60) * 0.01F
                        + Math.max(0, s.daysAwake() - 9) * 0.03F;
                risk *= 1 - Math.min(0.85F, s.drug(Drug.AMIODARONE) / 70);
                if (perMinute(random, risk * s.course())) {
                    s.fibrillation = 1;
                    s.events.add(MedicalEvent.FIBRILLATION);
                }
            }
        }
        s.compression = Math.max(0, s.compression - STEP);
        s.sprawled = Math.max(0, s.sprawled - STEP);
        if (s.arrested) s.heartRate = 0;

        float volume = (float) Math.pow(Mth.clamp((s.blood - 1.5F) / 3.5F, 0, 1), 0.6);
        float output = s.arrested ? s.compression > 0 ? 0.2F + Math.min(0.25F, s.compression * 0.25F) : 0 : (1 - s.fibrillation * 0.006F) * Math.min(1, 0.4F + health * 0.0075F)
                * (1 - Math.max(0, s.pneumothorax - 60) / 70);
        float tone = 1 - s.opioidEffect() * 0.003F - s.sepsis * 0.005F - s.shock * 0.002F + s.drug(Drug.EPINEPHRINE) * 0.0025F
                + s.rush * 0.001F + around.exertion * 0.12F + s.viscosity * 0.001F + s.stress * 0.0012F + s.pain * 0.0012F
                + s.drug(Drug.AMPHETAMINE) * 0.003F + s.drug(Drug.NOREPINEPHRINE) * 0.0055F - s.drug(Drug.LABETALOL) * 0.004F - s.drug(Drug.PROPOFOL) * 0.003F
                - s.drug(Drug.NITROGLYCERIN) * 0.004F - s.drug(Drug.FUROSEMIDE) * 0.0015F - s.drug(Drug.DEXMEDETOMIDINE) * 0.001F + s.drug(Drug.SUMATRIPTAN) * 0.0015F
                + Math.max(0, 55 - s.organ(Organ.KIDNEYS)) * 0.003F - s.dry() * 0.28F + (s.journey == Journey.DRAGONFLY ? s.tripping() * 0.25F : 0);
        s.systolic = towards(s.systolic, 120 * volume * output * Math.max(0.1F, tone), 15, 10);
    }

    private static void temperature(HealthState s, Surroundings around) {
        s.warmth = Math.max(0, s.warmth - STEP);
        float fever = Math.max(0, Math.max(s.sepsis * 0.6F, s.pneumonia) - 25) * 0.05F;
        for (BodyPart part : BodyPart.ALL) fever = Math.max(fever, Math.max(0, s.limb(part).infection - 20) * 0.045F * s.limb(part).strain.fever);
        for (Illness each : Illness.ALL) fever = Math.max(fever, each.fever(s));
        fever *= s.drug(Drug.METAMIZOLE) > 15 ? 0.25F : s.drug(Drug.ANALGESIC) > 15 || s.drug(Drug.PARACETAMOL) > 15 || s.drug(Drug.NAPROXEN) > 15 || s.drug(Drug.KETOROLAC) > 15 ? 0.4F : 1;
        s.wet = Mth.clamp(s.wet + around.moisture * MINUTES, 0, 100);
        float dry = s.dry();
        float outside = around.heat < 0 ? -chill(s, around) : around.heat * Config.of(Config.WEATHER) * (1 - s.wet * 0.006F) * (0.5F + 0.5F * s.course()) * (1 + dry * 0.6F);
        // Work, weather and thirst move the balance itself, so the thermometer never stands still.
        float wanted = 37 + fever - Math.max(0, s.daysAwake() - 6) * 0.3F + around.exertion * 0.5F + Mth.clamp(outside, -1, 1) * 0.6F + dry * 0.5F;
        // Making heat takes blood. That is why the badly wounded freeze. The further off, the harder the body works, until it is too cold to shiver.
        float strength = (0.7F + 0.35F * Math.abs(wanted - s.temperature)) * Mth.clamp((s.blood - 1.5F) / 3, 0.1F, 1) * (s.temperature < 32 && around.heat < -0.4F ? 0.4F : 1)
                + (s.warmth > 0 ? 1.2F : 0);
        float bloodless = Math.max(0, 3.4F - s.blood) * 0.5F;
        s.temperature += (outside - bloodless) * MINUTES + Mth.clamp(wanted - s.temperature, -strength * MINUTES, strength * MINUTES);
    }

    /** What the cold takes, in degrees per minute. Wet clothes keep nothing in. */
    private static float chill(HealthState s, Surroundings around) {
        return Math.max(0, -around.heat) * Config.of(Config.WEATHER) * (1 + s.wet * 0.006F) * (s.warmth > 0 ? 0.4F : 1) * (0.5F + 0.5F * s.course());
    }

    private static void pain(HealthState s) {
        float wanted = s.brain.concussion * 0.15F + s.intracranialPressure() * 0.3F + (s.inWithdrawal() ? 25 : 0)
                + (s.leftEye + s.rightEye) * 0.12F + s.airway * 0.2F + s.sleepDebt() * 20 + s.pneumonia * 0.15F
                + s.dry() * 14 + s.hypertension() * 16 + s.sickness() * 14 + s.lacking(Nutrient.VITAMIN_C) * 16; // A splitting head, aching limbs.
        for (BodyPart part : BodyPart.ALL) wanted += s.limb(part).pain();
        for (Organ organ : Organ.ALL) wanted += (100 - s.organ(organ)) * 0.1F;
        wanted -= s.opioidEffect() * 0.9F + s.drug(Drug.ANALGESIC) * 0.25F + s.drug(Drug.PARACETAMOL) * 0.2F + s.drug(Drug.KETAMINE) * 0.75F + s.drug(Drug.NAPROXEN) * 0.24F + s.drug(Drug.KETOROLAC) * 0.5F + s.drug(Drug.METAMIZOLE) * 0.38F + s.drug(Drug.GABAPENTIN) * 0.15F
                + s.drug(Drug.NITROUS_OXIDE) * 0.65F + s.drug(Drug.DEXMEDETOMIDINE) * 0.35F + s.drug(Drug.EPINEPHRINE) * 0.15F + s.drug(Drug.PROPOFOL) * 0.8F + s.rush * 0.5F + s.tripping() * 40;
        s.pain = towards(s.pain, Mth.clamp(wanted * Config.of(Config.PAIN), 0, 100), 1.5F + s.opioidEffect() * 0.1F, 4);
    }

    private static void shock(HealthState s) {
        float wanted = Math.max(0, 4.25F - s.blood) * 28 + s.burnedShare() * 1.8F + s.sepsis * 0.5F + Math.max(0, s.pain - 70)
                + Math.max(0, s.pneumothorax - 50) * 0.6F + s.toxins * 0.2F + Math.max(0, 34 - s.temperature) * 5;
        s.shock = Mth.clamp(towards(s.shock, wanted, s.warmth > 0 ? 0.5F : 0.2F, s.warmth > 0 ? 0.2F : 0.4F), 0, 100);
    }

    private static void brain(HealthState s, Surroundings around, @Nullable RandomSource random) {
        BrainState brain = s.brain;
        LimbState head = s.limb(BodyPart.HEAD);
        float recovery = (around.exertion > 0.5F ? 0.3F : 1) * MINUTES;
        if (around.asleep) recovery *= 3;
        brain.concussion = Math.max(0, brain.concussion - 2.4F * recovery);
        brain.amnesia = Math.max(0, brain.amnesia - 1.1F * recovery);
        brain.aphasia = Math.max(0, brain.aphasia - 1.2F * recovery);
        brain.axonal = Math.max(0, brain.axonal - 0.35F * recovery);
        // Past a point swelling feeds itself. Mannitol draws the water out.
        brain.edema = Mth.clamp(brain.edema + ((s.drug(Drug.MANNITOL) > 15 ? -16 : brain.edema > 35 ? 3.5F * s.course() : -2) - s.drug(Drug.DEXAMETHASONE) * 0.12F) * MINUTES, 0, 100);
        brain.leak = Math.max(0, brain.leak - 1.5F * MINUTES);
        if (head.infection <= 0 && perMinute(random, brain.leak * 0.006F)) infect(head, around, random);
        delirium(s);
        brain.epilepsy = Math.max(0, brain.epilepsy - (0.5F + s.drug(Drug.LEVETIRACETAM) * 0.02F) * recovery);
        brain.healLobes(1.2F * recovery);
        // Small bleeds resorb. Bigger ones grow for minutes before anything can be felt.
        float growth = brain.hematoma < 15 ? -3 : (head.fracture > 0 ? 13 : 9) * s.course() * (1 + s.hypertension());
        if (brain.hematoma > 0) brain.hematoma = Mth.clamp(brain.hematoma + growth * MINUTES, 0, 100);

        float pressure = s.intracranialPressure();
        float perfusion = s.brainPerfusion();
        // Holding on is worth something, but only something.
        float fight = s.episode == Episode.FADING ? 1 - s.grip * 0.0045F : 1;
        if (perfusion < 0.35F) brain.integrity -= (0.35F - perfusion) / 0.35F * 1.1F * STEP * fight;
        else if (perfusion > 0.8F && s.daysAwake() < 9 && brain.integrity < brain.ceiling()) brain.integrity += 0.8F * recovery;
        if (pressure > 65) brain.integrity -= (pressure - 65) / 35 * 0.6F * STEP;
        if (head.infection > 50) brain.integrity -= (head.infection - 50) * 0.08F * MINUTES; // Meningitis.
        if (s.temperature > 41) brain.integrity -= (s.temperature - 41) * 12 * MINUTES;
        if (s.daysAwake() > 9) brain.integrity -= (s.daysAwake() - 9) * 2.8F * MINUTES; // Gone by the eleventh day.
        brain.integrity = Mth.clamp(brain.integrity, 0, brain.ceiling());

        if (brain.seizure > 0) {
            brain.seizure = Math.max(0, brain.seizure - STEP * (s.drug(Drug.DIAZEPAM) > 15 || s.drug(Drug.PROPOFOL) > 15 ? 5 : s.drug(Drug.LEVETIRACETAM) > 20 ? 2.5F : 1));
        } else if (s.drug(Drug.DIAZEPAM) < 25 && s.drug(Drug.PROPOFOL) < 15 && s.drug(Drug.LEVETIRACETAM) < 25 && perMinute(random, brain.epilepsy * 0.005F + s.craving(Drug.DIAZEPAM) * 0.0015F + Math.max(0, pressure - 45) * 0.01F
                + Math.max(0, brain.concussion - 70) * 0.01F + Math.max(0, s.temperature - 40.5F) * 0.3F + Math.max(0, s.daysAwake() - 7) * 0.08F)) {
            if (s.unconscious) {
                brain.seizure = 8 + random.nextInt(8);
                s.events.add(MedicalEvent.SEIZURE);
            } else if (s.episode != Episode.SEIZURE_AURA && !s.busy) {
                s.begin(Episode.SEIZURE_AURA);
            }
        }
        if (perMinute(random, Math.max(0, brain.memoryLoss() - 8) * 0.018F)) s.events.add(MedicalEvent.MEMORY_LAPSE);

        float wanted = Math.min(1, perfusion * 1.2F) * 100;
        wanted -= Math.max(0, brain.concussion - 60) * 0.8F + Math.max(0, s.pain - 80) * 3 + s.sepsis * 0.3F
                + Math.max(0, s.opioidEffect() - 40) * 1.1F + Math.max(0, s.drug(Drug.DIAZEPAM) - 45) * 0.8F + Math.max(0, s.drug(Drug.KETAMINE) - 60) * 1.4F + Math.max(0, s.drug(Drug.PROPOFOL) - 12) * 2.6F + Math.min(14, s.drug(Drug.MELATONIN) * 0.12F)
                + Mth.clamp((s.drug(Drug.DEXMEDETOMIDINE) - 30) * 0.5F, 0, 45) + Math.max(0, s.drug(Drug.NITROUS_OXIDE) - 75) * 1.1F + Math.max(0, s.drug(Drug.GABAPENTIN) - 70) * 0.4F
                + Math.max(0, s.dry() - 0.6F) * 90 + s.lacking(Nutrient.SUGAR) * 22 + s.sickness() * 12 - Math.min(25, s.drug(Drug.AMPHETAMINE) * 0.4F)
                + brain.axonal * 0.45F + Math.max(0, 20 - s.vigor()) * 1.1F + Math.max(0, 40 - brain.integrity) + Math.max(0, pressure - 50)
                + Math.max(0, s.toxins - 50) * 0.8F + Math.max(0, s.shock - 60) * 0.8F + Math.max(0, 32 - s.temperature) * 14;
        if (brain.seizure > 0) wanted = 0;
        s.consciousness = Mth.clamp(towards(s.consciousness, wanted, 7, 4), 0, 100);
        if (!s.unconscious && s.consciousness < 20) {
            s.unconscious = true;
            s.events.add(MedicalEvent.FAINTED);
        } else if (s.unconscious && s.consciousness > 35) {
            s.unconscious = false;
            s.events.add(MedicalEvent.WOKE_UP);
        }
    }

    /** Fever, poison, drugs and sleeplessness push it up. Nothing but time, and one drug, brings it down. */
    private static void delirium(HealthState s) {
        BrainState brain = s.brain;
        float gain = Math.max(0, s.temperature - 39.3F) * 6 + Math.max(0, s.sepsis - 35) * 0.12F + (8 > s.energy ? 5 : 0) + Math.max(0, s.daysAwake() - 5) * 1.6F
                + (s.withdrawal() > 60 ? 4 : 0) + Math.max(0, s.toxins - 55) * 0.1F + Math.max(0, s.dry() - 0.65F) * 12;
        float trip = Math.min(70, Math.max(0, s.drug(Drug.KETAMINE) - 35) * 0.9F);
        if (brain.delirium < trip) gain += 120;
        float loss = 5 + (s.drug(Drug.HALOPERIDOL) > 20 ? 30 : 0);
        brain.delirium = Mth.clamp(brain.delirium + (gain - (gain > 0 && loss <= 5 ? 0 : loss)) * MINUTES, 0, 100);
    }
}
