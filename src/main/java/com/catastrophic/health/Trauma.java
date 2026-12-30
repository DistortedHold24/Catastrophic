package com.catastrophic.health;

import com.catastrophic.Config;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Turns vanilla damage (in half hearts, after armor) into injuries. */
public final class Trauma {
    private Trauma() {}

    public enum Kind { BLUNT, SLASH, PIERCE, BLAST, FALL, BURN, FROST, TOXIN, WITHER, HUNGER, ELECTRIC }

    private static final BodyPart[] LANDING = {
            BodyPart.LEFT_FOOT, BodyPart.RIGHT_FOOT, BodyPart.LEFT_SHIN, BodyPart.RIGHT_SHIN,
            BodyPart.LEFT_THIGH, BodyPart.RIGHT_THIGH};
    private static final BodyPart[] EXTREMITIES = {
            BodyPart.LEFT_FOOT, BodyPart.RIGHT_FOOT, BodyPart.LEFT_FOREARM, BodyPart.RIGHT_FOREARM};

    /** Where a blow lands when nothing says otherwise. */
    public static BodyPart randomPart(RandomSource random) {
        float roll = random.nextFloat();
        if (roll < 0.09F) return BodyPart.HEAD;
        if (roll < 0.3F) return BodyPart.THORAX;
        if (roll < 0.45F) return BodyPart.ABDOMEN;
        return BodyPart.ALL[3 + random.nextInt(BodyPart.ALL.length - 3)];
    }

    /** The part at a height between 0 (soles) and 1 (top of the head). */
    public static BodyPart partAtHeight(float height, RandomSource random) {
        boolean left = random.nextBoolean();
        if (height > 0.8F) return BodyPart.HEAD;
        if (height > 0.62F) return random.nextFloat() < 0.6F ? BodyPart.THORAX : left ? BodyPart.LEFT_UPPER_ARM : BodyPart.RIGHT_UPPER_ARM;
        if (height > 0.45F) return random.nextFloat() < 0.6F ? BodyPart.ABDOMEN : left ? BodyPart.LEFT_FOREARM : BodyPart.RIGHT_FOREARM;
        if (height > 0.27F) return left ? BodyPart.LEFT_THIGH : BodyPart.RIGHT_THIGH;
        if (height > 0.08F) return left ? BodyPart.LEFT_SHIN : BodyPart.RIGHT_SHIN;
        return left ? BodyPart.LEFT_FOOT : BodyPart.RIGHT_FOOT;
    }

    /** @param part where it lands; ignored by kinds that hit the whole body or always the same parts. */
    public static void hit(HealthState s, Kind kind, BodyPart part, float damage, boolean helmet, RandomSource random) {
        while (s.limb(part).severed) part = part.upstream == null ? BodyPart.THORAX : part.upstream;
        s.pain = Math.min(100, s.pain + damage * 2.5F);
        s.rush = Math.min(100, s.rush + damage * 8);
        s.stress = Math.min(100, s.stress + damage * 1.1F);
        switch (kind) {
            case BLUNT -> {
                wound(s, part, damage * 1.2F, damage * 3, damage * 0.004F);
                breakBone(s, part, damage >= 4 ? damage * 0.022F : 0, random);
                dislocate(s, part, damage >= 4 ? damage * 0.01F : 0, random);
                hitOrgan(s, part, damage >= 3 ? damage * 0.025F : 0, damage * 2.5F, random);
                if (part == BodyPart.HEAD) {
                    hitHead(s, damage, helmet, random);
                    kill(s, DeathCause.SKULL_CRUSHED, (damage - 12) / 18, random);
                }
                crushChest(s, part, damage);
                swell(s, part, damage >= 5 ? damage * 0.035F : 0, damage * 5, random);
            }
            case SLASH -> {
                wound(s, part, damage * 4, damage * 1.5F, damage * 0.022F);
                tear(s, part, damage, random);
                hitOrgan(s, part, damage >= 5 ? 0.16F : 0, damage * 2, random);
                if (part == BodyPart.HEAD) {
                    hitHead(s, damage * 0.4F, helmet, random);
                    kill(s, DeathCause.DECAPITATION, (damage - 12) / 20, random);
                }
                if (part.isLimb() && damage >= 9 && s.limb(part).muscle < 25 && Config.DISMEMBERMENT.get()) sever(s, part, 1.2F);
            }
            case PIERCE -> {
                wound(s, part, damage * 2.5F, damage * 2, damage * 0.03F);
                tear(s, part, damage * 1.2F, random);
                if (part == BodyPart.HEAD && damage >= 3 && random.nextFloat() < 0.08F) hurtEye(s, 30 + damage * 8, random);
                if (damage >= 2 && random.nextFloat() < 0.18F) s.limb(part).shrapnel++;
                hitOrgan(s, part, 0.12F + damage * 0.03F, damage * 4.5F, random);
                if (part == BodyPart.HEAD) {
                    hitHead(s, damage * 0.8F, helmet, random);
                    kill(s, DeathCause.SKULL_CRUSHED, (damage - 11) / 20, random);
                }
            }
            case BLAST -> {
                for (BodyPart each : BodyPart.ALL) wound(s, each, damage * 0.9F, damage * 0.6F, damage * 0.003F);
                for (int i = 0; i < 1 + damage / 6; i++) {
                    LimbState limb = s.limb(randomPart(random));
                    limb.shrapnel++;
                    limb.bleed += 0.06F;
                }
                hitOrgan(s, BodyPart.THORAX, damage * 0.03F, damage * 1.6F, random);
                hitOrgan(s, BodyPart.ABDOMEN, damage * 0.03F, damage * 1.6F, random);
                hitHead(s, damage * 0.6F, helmet, random);
                for (LimbState limb : s.limbs()) limb.dirt = Math.min(100, limb.dirt + damage * 3);
                // Only a blast that nearly kills takes all of it.
                s.deafness = Math.max(s.deafness, Math.min(!helmet && damage >= 20 ? 100 : 80, damage * (helmet ? 4 : 7)));
                if (damage >= 5 && random.nextFloat() < 0.18F) hurtEye(s, damage * 6, random);
                if (Config.DISMEMBERMENT.get() && random.nextFloat() < (damage - 12) / 40) {
                    sever(s, BodyPart.ALL[3 + random.nextInt(BodyPart.ALL.length - 3)], 1.2F);
                }
                kill(s, DeathCause.TORN_APART, (damage - 26) / 10, random);
            }
            case FALL -> {
                for (BodyPart each : LANDING) {
                    wound(s, each, damage * 0.5F, damage * 1.5F, damage * 0.001F);
                    breakBone(s, each, damage >= 4 ? damage * 0.015F : 0, random);
                    dislocate(s, each, damage >= 4 ? damage * 0.008F : 0, random);
                    swell(s, each, damage >= 6 ? damage * 0.012F : 0, damage * 3, random);
                }
                if (damage > 9) {
                    wound(s, BodyPart.THORAX, 0, damage * 2, 0);
                    breakBone(s, BodyPart.THORAX, damage * 0.03F, random);
                    hitOrgan(s, BodyPart.ABDOMEN, damage * 0.04F, damage * 1.8F, random);
                    if (random.nextFloat() < damage * 0.025F) hurtOrgan(s, Organ.SPINE, damage * 4);
                    hitHead(s, (damage - 7) * 0.7F, helmet, random);
                    kill(s, DeathCause.BROKEN_NECK, (damage - 13) / 25, random);
                }
            }
            case BURN -> {
                for (int i = 0; i < 3; i++) {
                    BodyPart where = randomPart(random);
                    burn(s, where, damage * 4);
                    if (where != BodyPart.HEAD) continue;
                    s.airway = Math.min(100, s.airway + damage * 9);
                    if (random.nextFloat() < 0.15F) hurtEye(s, damage * 10, random);
                }
            }
            case FROST -> {
                for (BodyPart each : EXTREMITIES) {
                    wound(s, each, damage * 2, damage * 1.5F, 0);
                    if (!s.limb(each).severed) s.limb(each).frost = Math.min(100, s.limb(each).frost + damage * 9);
                }
            }
            case TOXIN -> {
                for (BodyPart each : BodyPart.ALL) wound(s, each, 0, damage * 0.8F, 0);
                s.immunity = Math.max(0, s.immunity - damage * 2);
                s.toxins = Math.min(100, s.toxins + damage * 1.5F);
            }
            case WITHER -> {
                BodyPart rotting = BodyPart.ALL[3 + random.nextInt(BodyPart.ALL.length - 3)];
                wound(s, rotting, damage * 4, damage * 4, 0);
                s.limb(rotting).infection = Math.min(100, s.limb(rotting).infection + damage * 8);
                s.limb(rotting).necrosis = Math.min(100, s.limb(rotting).necrosis + damage * 3);
            }
            case HUNGER -> {
                for (BodyPart each : BodyPart.ALL) wound(s, each, 0, damage, 0);
                s.immunity = Math.max(0, s.immunity - damage * 3);
                s.toxins = Math.min(100, s.toxins + damage * 2); // The body burns itself for fuel.
            }
            case ELECTRIC -> {
                for (int i = 0; i < 4; i++) {
                    BodyPart where = randomPart(random);
                    burn(s, where, damage * 3);
                    if (where.isLimb()) s.limb(where).nerve = Math.min(100, s.limb(where).nerve + damage * 5);
                }
                hurtOrgan(s, Organ.HEART, damage * 2);
                if (s.fibrillation <= 0 && !s.arrested) {
                    s.fibrillation = 15;
                    s.events.add(MedicalEvent.FIBRILLATION);
                }
                s.brain.epilepsy = Math.min(100, s.brain.epilepsy + damage * 3);
            }
        }
    }

    private static void wound(HealthState s, BodyPart part, float skin, float muscle, float bleed) {
        LimbState limb = s.limb(part);
        if (limb.severed) return;
        limb.skin = Math.max(0, limb.skin - skin);
        limb.muscle = Math.max(0, limb.muscle - muscle);
        limb.bleed = Math.min(2, limb.bleed + bleed);
        limb.dressing = Math.max(0, limb.dressing - skin * 0.02F);
    }

    /** A blade or a point may find an artery or a nerve on its way. */
    private static void tear(HealthState s, BodyPart part, float damage, RandomSource random) {
        LimbState limb = s.limb(part);
        if (limb.severed || part == BodyPart.THORAX || part == BodyPart.ABDOMEN) return;
        if (damage >= 5 && random.nextFloat() < damage * 0.018F) {
            if (limb.artery <= 0) s.events.add(MedicalEvent.ARTERY_TORN);
            limb.artery = Math.min(1, limb.artery + 0.3F + damage * 0.03F);
        }
        if (part.isLimb() && damage >= 4 && random.nextFloat() < damage * 0.02F) limb.nerve = Math.min(100, limb.nerve + damage * 6);
    }

    private static void swell(HealthState s, BodyPart part, float chance, float amount, RandomSource random) {
        if (part.isLimb() && !s.limb(part).severed && random.nextFloat() < chance) s.limb(part).swelling = Math.min(100, s.limb(part).swelling + amount);
    }

    private static void hurtEye(HealthState s, float amount, RandomSource random) {
        if (random.nextBoolean()) s.leftEye = Math.min(100, s.leftEye + amount);
        else s.rightEye = Math.min(100, s.rightEye + amount);
        s.events.add(MedicalEvent.EYE_HIT);
    }

    public static void breakBone(HealthState s, BodyPart part, float chance, RandomSource random) {
        LimbState limb = s.limb(part);
        if (limb.severed || random.nextFloat() >= chance) return;
        if (limb.fracture <= 0) s.events.add(MedicalEvent.BONE_BROKEN);
        limb.fracture = Math.min(60, limb.fracture + 30);
        limb.splint = false;
        limb.bleed = Math.min(2, limb.bleed + 0.03F);
    }

    public static void dislocate(HealthState s, BodyPart part, float chance, RandomSource random) {
        if (!part.isLimb() || s.limb(part).severed || random.nextFloat() >= chance) return;
        if (s.limb(part).dislocation <= 0) s.events.add(MedicalEvent.JOINT_DISLOCATED);
        s.limb(part).dislocation = 100;
    }

    private static void burn(HealthState s, BodyPart part, float amount) {
        LimbState limb = s.limb(part);
        if (limb.severed) return;
        limb.burn = Math.min(100, limb.burn + amount);
        limb.skin = Math.min(limb.skin, 100 - limb.burn * 0.8F);
        if (limb.burn > 60) limb.muscle = Math.max(0, limb.muscle - amount * 0.6F);
    }

    /** Takes off a limb at this part. Everything below goes with it. */
    public static void sever(HealthState s, BodyPart part, float bleed) {
        for (BodyPart each : BodyPart.ALL) {
            if (!each.isAtOrBelow(part)) continue;
            LimbState gone = new LimbState();
            gone.severed = true;
            s.replaceLimb(each, gone);
        }
        LimbState stump = s.limb(part);
        stump.skin = 15;
        stump.bleed = bleed;
        s.pain = Math.min(100, s.pain + 50);
        s.events.add(MedicalEvent.LIMB_LOST);
    }

    private static void kill(HealthState s, DeathCause cause, float chance, RandomSource random) {
        if (s.fatal == null && Config.INSTANT_DEATH.get() && random.nextFloat() < chance) s.fatal = cause;
    }

    private static void crushChest(HealthState s, BodyPart part, float damage) {
        if (part == BodyPart.THORAX && damage >= 8 && s.limb(part).muscle <= 0 && Config.INSTANT_DEATH.get()) s.fatal = DeathCause.CRUSHED_CHEST;
    }

    /** A hit to the trunk may reach what is inside. */
    private static void hitOrgan(HealthState s, BodyPart part, float chance, float harm, RandomSource random) {
        if (part != BodyPart.THORAX && part != BodyPart.ABDOMEN || random.nextFloat() >= chance) return;
        float roll = random.nextFloat();
        Organ organ;
        if (part == BodyPart.THORAX) organ = roll < 0.14F ? Organ.HEART : roll < 0.52F ? Organ.LEFT_LUNG : roll < 0.9F ? Organ.RIGHT_LUNG : Organ.SPINE;
        else organ = roll < 0.32F ? Organ.LIVER : roll < 0.68F ? Organ.STOMACH : roll < 0.92F ? Organ.KIDNEYS : Organ.SPINE;
        hurtOrgan(s, organ, harm);
        // The liver holds the most blood.
        s.internalBleed = Math.min(1, s.internalBleed + harm * (organ == Organ.LIVER ? 0.006F : 0.0035F));
    }

    static void hurtOrgan(HealthState s, Organ organ, float harm) {
        float before = s.organ(organ);
        s.setOrgan(organ, before - harm);
        float after = s.organ(organ);
        if (organ == Organ.SPINE && before >= 15 && after < 15) s.events.add(MedicalEvent.PARALYSED);
        else if ((organ == Organ.LEFT_LUNG || organ == Organ.RIGHT_LUNG) && before >= 70 && after < 70) {
            s.pneumothorax = Math.min(100, s.pneumothorax + 25);
            s.events.add(MedicalEvent.LUNG_COLLAPSED);
        } else if (harm >= 10) s.events.add(MedicalEvent.ORGAN_HIT);
    }

    /** The harder the blow, the deeper the harm, and more than in proportion: a knock rattles, a hammer kills. */
    public static void hitHead(HealthState s, float force, boolean helmet, RandomSource random) {
        force *= Config.of(Config.BRAIN_INJURY) * (helmet ? 0.5F : 1);
        if (force < 0.5F) return;
        BrainState brain = s.brain;
        // Second impact syndrome: a brain that has not recovered loses control of its own blood supply.
        boolean secondImpact = brain.concussion > 40 && force >= 2.5F;
        float vulnerable = 1 + brain.concussion / 50;
        float grade = force * vulnerable;
        float deep = (float) Math.pow(force, 1.3) * vulnerable;

        brain.integrity = Math.max(0, brain.integrity - deep * 0.85F);
        brain.cte = Math.min(100, brain.cte + Math.max(0, force - 1) * 0.12F * vulnerable); // Years of blows, not one bad day.
        if (secondImpact) {
            brain.hematoma = Math.min(100, brain.hematoma + 35);
            brain.edema = Math.min(100, brain.edema + 30);
            s.events.add(MedicalEvent.SECOND_IMPACT);
        } else if (force >= 2 && brain.concussion < 25) {
            s.events.add(MedicalEvent.CONCUSSED);
        }
        if (force >= 1.5F) {
            s.events.add(MedicalEvent.HEAD_STRUCK);
            s.deafness = Math.max(s.deafness, Math.min(60, deep * 8));
            // The brain hits the skull on both sides, so two regions suffer.
            Lobe struck = Lobe.ALL[random.nextInt(Lobe.ALL.length)];
            brain.hurt(struck, deep * 3.6F);
            brain.hurt(Lobe.ALL[(struck.ordinal() + 3) % Lobe.ALL.length], deep * 1.8F);
        }
        brain.concussion = Math.min(100, brain.concussion + deep * 4.6F);
        s.consciousness = Math.max(0, s.consciousness - deep * 5);

        // Moderate: things go missing, and the tissue begins to swell.
        if (grade >= 2.5F && random.nextFloat() < 0.3F + grade * 0.06F) brain.amnesia = Math.min(100, brain.amnesia + grade * 7);
        if (grade >= 3 && random.nextFloat() < 0.1F + grade * 0.04F) brain.aphasia = Math.min(100, brain.aphasia + grade * 7);
        if (grade >= 3.5F) brain.edema = Math.min(100, brain.edema + grade * 3);
        // Severe: something bleeds, something tears, the skull cracks.
        if (grade >= 5 && random.nextFloat() < 0.15F + grade * 0.05F) brain.hematoma = Math.min(100, brain.hematoma + 8 + grade * 2.4F);
        if (grade >= 5.5F && random.nextFloat() < grade * 0.06F) brain.axonal = Math.min(100, brain.axonal + grade * 4);
        if (grade >= 6) brain.epilepsy = Math.min(100, brain.epilepsy + grade * 2.4F);
        if (force >= 6 && random.nextFloat() < force * 0.05F) {
            breakBone(s, BodyPart.HEAD, 1, random);
            brain.leak = Math.min(100, brain.leak + force * 7);
        }
        if (grade >= 7) brain.delirium = Math.min(100, brain.delirium + grade * 4);
        if (grade >= 9 && random.nextFloat() < 0.35F && brain.seizure <= 0) {
            brain.seizure = 6 + random.nextInt(8);
            s.events.add(MedicalEvent.SEIZURE);
        }
        brain.integrity = Mth.clamp(brain.integrity, 0, brain.ceiling());
    }
}
