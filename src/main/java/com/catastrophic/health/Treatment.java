package com.catastrophic.health;

import com.catastrophic.Config;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** What a medic can do to one body part: when it makes sense, which minigame it needs and what it changes. */
public enum Treatment {
    RIPPED_DRESSING(Minigame.WRAP, (s, p) -> wounded(s, p) && s.limb(p).dressing < 0.3F, Treatment::dress),
    STERILE_DRESSING(Minigame.WRAP, (s, p) -> wounded(s, p) && s.limb(p).dressing < 0.65F,
            (s, p, quality, dose, r) -> {
                dress(s, p, quality, dose, r);
                s.limb(p).antiseptic = Math.max(s.limb(p).antiseptic, 300);
            }),
    TOURNIQUET(Minigame.WRAP, (s, p) -> p.isLimb() && !s.limb(p).tourniquet && !missing(s, p),
            (s, p, quality, dose, r) -> {
                s.limb(p).tourniquet = quality >= 0.35F; // Anything looser slides off.
                s.limb(p).muscle = Math.max(0, s.limb(p).muscle - 10 * (1 - quality));
                hurt(s, 6 + 14 * (1 - quality));
            }),
    SPLINT(Minigame.SPLINT, (s, p) -> p.isLimb() && !s.limb(p).splint && !s.limb(p).severed,
            (s, p, quality, dose, r) -> {
                s.limb(p).splint = true;
                s.limb(p).fit = quality;
                s.limb(p).muscle = Math.max(0, s.limb(p).muscle - 8 * (1 - quality));
                hurt(s, 4 + 14 * (1 - quality));
            }),
    BRUISE_KIT(Minigame.WRAP, (s, p) -> !s.limb(p).severed && (s.limb(p).muscle < 100 || s.limb(p).dislocation > 0),
            (s, p, quality, dose, r) -> {
                s.limb(p).muscle = Math.min(100 - s.limb(p).necrosis, s.limb(p).muscle + 15 + 25 * quality);
                s.limb(p).dislocation = Math.max(0, s.limb(p).dislocation - 40 * quality);
            }),
    ANTISEPTIC(Minigame.NONE, (s, p) -> s.limb(p).skin < 100 || s.limb(p).infection > 0,
            (s, p, quality, dose, r) -> {
                s.limb(p).antiseptic = Math.max(s.limb(p).antiseptic, 600 * quality);
                s.limb(p).dirt = Math.max(0, s.limb(p).dirt - 60 * quality);
                hurt(s, 12);
            }),
    SUTURE(Minigame.SUTURE, (s, p) -> s.limb(p).bleed > 0.01F || s.limb(p).artery > 0 || p == BodyPart.HEAD && s.brain.leak > 0 || s.limb(p).skin < 70,
            (s, p, quality, dose, r) -> {
                s.limb(p).bleed *= 1 - 0.95F * quality;
                s.limb(p).artery = quality > 0.75F ? 0 : s.limb(p).artery * (1 - 0.8F * quality);
                if (p == BodyPart.HEAD) s.brain.leak *= 1 - 0.8F * quality;
                s.limb(p).skin = Math.min(100, s.limb(p).skin + 30 * quality);
                hurt(s, 25 - 10 * quality);
            }),
    FORCEPS(Minigame.EXTRACT, (s, p) -> s.limb(p).shrapnel > 0,
            (s, p, quality, dose, r) -> {
                LimbState limb = s.limb(p);
                limb.shrapnel--;
                limb.muscle = Math.max(0, limb.muscle - 20 * (1 - quality));
                limb.bleed = Math.min(2, limb.bleed + 0.12F * (1 - quality));
                hurt(s, 35 - 20 * quality);
            }),
    JOINT_WRENCH(Minigame.REDUCE, (s, p) -> s.limb(p).dislocation > 0, (s, p, quality, dose, r) -> setJoint(s, p, quality, 10)),
    BARE_HANDS(Minigame.REDUCE, (s, p) -> s.limb(p).dislocation > 0, (s, p, quality, dose, r) -> setJoint(s, p, quality, 35)),
    /** Changes nothing about the patient. What it finds is in ExamineProcedure. */
    EXAMINE(Minigame.EXAMINE, (s, p) -> true, (s, p, quality, dose, r) -> {}),
    /** The big one: names everything that lives in the body. Only worth it, and only offered, when things are grave. */
    FULL_EXAMINATION(Minigame.DIAGNOSE, (s, p) -> s.grave(), (s, p, quality, dose, r) -> {
                if (quality >= 0.5F) s.identify();
            }),
    REMOVE_SPLINT(Minigame.NONE, (s, p) -> s.limb(p).splint, (s, p, quality, dose, r) -> s.limb(p).splint = false),
    REMOVE_TOURNIQUET(Minigame.NONE, (s, p) -> s.limb(p).tourniquet, (s, p, quality, dose, r) -> s.limb(p).tourniquet = false),
    DEFIBRILLATOR(Minigame.DEFIBRILLATE, (s, p) -> p == BodyPart.THORAX, Treatment::shock),
    CHEST_DRAIN(Minigame.DRAIN, (s, p) -> p == BodyPart.THORAX,
            (s, p, quality, dose, r) -> {
                s.hemothorax = Math.max(0, s.hemothorax - 80 * dose);
                s.pneumothorax = Math.max(0, s.pneumothorax - 90 * dose);
                badNeedle(s, p, quality);
            }),
    TREPAN(Minigame.TREPAN, (s, p) -> p == BodyPart.HEAD,
            (s, p, quality, dose, r) -> {
                s.brain.hematoma = Math.max(0, s.brain.hematoma - 95 * quality);
                s.brain.edema = Math.max(0, s.brain.edema - 45 * quality);
                s.brain.integrity = Math.max(0, s.brain.integrity - 30 * (1 - quality));
                s.limb(p).skin = Math.max(0, s.limb(p).skin - 15);
                s.limb(p).bleed = Math.min(2, s.limb(p).bleed + 0.06F);
                hurt(s, 30);
            }),
    NEUROSTIMULATOR(Minigame.NEUROSTIMULATE, (s, p) -> p == BodyPart.HEAD,
            (s, p, quality, dose, r) -> {
                BrainState brain = s.brain;
                if (quality < 0.3F) {
                    brain.seizure = 10;
                    s.events.add(MedicalEvent.SEIZURE);
                    return;
                }
                brain.concussion *= 1 - 0.5F * quality;
                brain.amnesia *= 1 - 0.7F * quality;
                brain.aphasia *= 1 - 0.7F * quality;
                brain.epilepsy *= 1 - 0.4F * quality;
                brain.axonal *= 1 - 0.25F * quality;
                brain.delirium *= 1 - 0.4F * quality;
                brain.stimulate(quality);
                brain.integrity = Math.min(brain.ceiling(), brain.integrity + 12 * quality);
            }),
    SURGICAL_KIT(Minigame.SURGERY, (s, p) -> (p == BodyPart.THORAX || p == BodyPart.ABDOMEN) && (s.internalBleed > 0 || worstOrgan(s, p) < 100),
            (s, p, quality, dose, r) -> {
                s.internalBleed *= 1 - 0.95F * quality;
                for (Organ organ : Organ.ALL) if (organ.cavity == p) s.setOrgan(organ, s.organ(organ) + 45 * quality);
                s.limb(p).skin = Math.max(0, s.limb(p).skin - 20);
                s.limb(p).bleed = Math.min(2, s.limb(p).bleed + 0.05F + 0.2F * (1 - quality));
                hurt(s, 45);
            }),
    SURGICAL_SAW(Minigame.SAW, (s, p) -> p.isLimb() && !s.limb(p).severed,
            (s, p, quality, dose, r) -> {
                boolean tied = s.bloodCutOff(p);
                Trauma.sever(s, p, (tied ? 0.1F : 0.3F) + 0.7F * (1 - quality));
                s.limb(p).skin = 15 + 25 * quality;
            }),
    PROSTHESIS(Minigame.PROSTHESIS, (s, p) -> isStump(s, p) && !s.limb(p).prosthesis && s.limb(p).skin > 60,
            (s, p, quality, dose, r) -> {
                for (BodyPart each : BodyPart.ALL) {
                    if (!each.isAtOrBelow(p)) continue;
                    s.limb(each).prosthesis = true;
                    s.limb(each).fit = quality;
                }
                hurt(s, 10 * (1 - quality));
            }),
    BURN_GEL(Minigame.WRAP, (s, p) -> s.limb(p).burn > 0,
            (s, p, quality, dose, r) -> {
                s.limb(p).burn = Math.max(0, s.limb(p).burn - 20 - 30 * quality);
                s.limb(p).antiseptic = Math.max(s.limb(p).antiseptic, 240);
                s.pain = Math.max(0, s.pain - 10);
            }),
    EMERGENCY_BLANKET(Minigame.NONE, (s, p) -> p == BodyPart.THORAX && s.warmth <= 0, (s, p, quality, dose, r) -> s.warmth = 300 * quality),
    BLOOD_BAG(Minigame.TRANSFUSE, (s, p) -> p.isLimb() && !missing(s, p),
            (s, p, quality, dose, r) -> {
                s.blood = Math.min(HealthState.FULL_BLOOD, s.blood + 1.2F * dose);
                badNeedle(s, p, quality);
            }),
    // Everything in a syringe is given in millilitres, and every drug is differently strong. The dose is what went in.
    OPIUM(Minigame.INJECT, Treatment::vein, inject(Drug.OPIOID, 18)),
    MORPHINE(Minigame.INJECT, Treatment::vein, inject(Drug.OPIOID, 34)),
    KETAMINE(Minigame.INJECT, Treatment::vein, inject(Drug.KETAMINE, 22)),
    /** Goes around the wound instead of into a vein: numbs one part. */
    LIDOCAINE(Minigame.INJECT, (s, p) -> !s.limb(p).severed,
            (s, p, quality, dose, r) -> {
                s.limb(p).numb = Math.min(600, s.limb(p).numb + 80 * dose);
                s.takeDrug(Drug.LIDOCAINE, 15 * dose);
                badNeedle(s, p, quality);
            }),
    DIAZEPAM(Minigame.INJECT, Treatment::vein, inject(Drug.DIAZEPAM, 16)),
    HALOPERIDOL(Minigame.INJECT, Treatment::vein, inject(Drug.HALOPERIDOL, 20)),
    EPINEPHRINE(Minigame.INJECT, (s, p) -> vein(s, p) || p == BodyPart.THORAX,
            (s, p, quality, dose, r) -> {
                s.takeDrug(Drug.EPINEPHRINE, 40 * dose);
                badNeedle(s, p, quality);
                if (s.arrested && dose >= 1.5F && s.blood > 2 && r.nextFloat() < (0.35F + (s.compression > 0 ? 0.4F : 0.15F) * quality) * Config.of(Config.REVIVAL)) {
                    s.arrested = false;
                    s.fibrillation = 0;
                    s.rhythmGuard = 45;
                    s.heartRate = 60;
                    s.events.add(MedicalEvent.HEART_RESTARTED);
                }
            }),
    ATROPINE(Minigame.INJECT, Treatment::vein, inject(Drug.ATROPINE, 28)),
    AMIODARONE(Minigame.INJECT, Treatment::vein, inject(Drug.AMIODARONE, 17)),
    NALOXONE(Minigame.INJECT, Treatment::vein, inject(Drug.NALOXONE, 40)),
    STREPTOKINASE(Minigame.INJECT, Treatment::vein,
            (s, p, quality, dose, r) -> {
                s.viscosity = Mth.clamp(s.viscosity - 24 * dose, -100, 100);
                badNeedle(s, p, quality);
            }),
    PROCOAGULANT(Minigame.INJECT, Treatment::vein,
            (s, p, quality, dose, r) -> {
                float effect = Math.min(1, dose / 3);
                s.viscosity = Mth.clamp(s.viscosity + 15 * dose, -100, 100);
                s.internalBleed *= 1 - 0.8F * effect;
                for (BodyPart each : BodyPart.ALL) s.limb(each).bleed *= 1 - 0.5F * effect;
                badNeedle(s, p, quality);
            }),
    MANNITOL(Minigame.INJECT, Treatment::vein, inject(Drug.MANNITOL, 24)),
    /** A tenth of a millilitre is a dose. A whole one is an ending. */
    FENTANYL(Minigame.INJECT, Treatment::vein, inject(Drug.OPIOID, 130)),
    PROPOFOL(Minigame.INJECT, Treatment::vein, inject(Drug.PROPOFOL, 26)),
    LABETALOL(Minigame.INJECT, Treatment::vein, inject(Drug.LABETALOL, 25)),
    NOREPINEPHRINE(Minigame.INJECT, Treatment::vein, inject(Drug.NOREPINEPHRINE, 38)),
    DEXAMETHASONE(Minigame.INJECT, Treatment::vein, (s, p, quality, dose, r) -> {
                s.takeDrug(Drug.DEXAMETHASONE, 30 * dose);
                if (s.episode == Episode.ANAPHYLAXIS) s.grip = Math.min(95, s.grip + 12 * dose);
                badNeedle(s, p, quality);
            }),
    MEROPENEM(Minigame.INJECT, Treatment::vein, inject(Drug.MEROPENEM, 30)),
    AMPHOTERICIN(Minigame.INJECT, Treatment::vein, inject(Drug.AMPHOTERICIN, 20)),
    /** What other bodies have learned. The only answer to rabies and tetanus, as long as nothing can be felt yet. */
    IMMUNOGLOBULIN(Minigame.INJECT, Treatment::vein, (s, p, quality, dose, r) -> {
                for (Illness each : Illness.ALL) {
                    boolean meant = each == Illness.RABIES || each == Illness.TETANUS;
                    s.setAntibodies(each, s.antibodies(each) + dose * (meant ? 34 : 8));
                    if (meant && each.felt(s) <= 0) s.setIllness(each, s.illness(each) - 22 * dose);
                }
                badNeedle(s, p, quality);
            }),
    CEFTRIAXONE(Minigame.INJECT, Treatment::vein, inject(Drug.CEFTRIAXONE, 28)),
    VANCOMYCIN(Minigame.INJECT, Treatment::vein, inject(Drug.VANCOMYCIN, 20)),
    AMOXICILLIN(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.takeDrug(Drug.AMOXICILLIN, 65);
                if (r.nextFloat() < 0.04F && s.drug(Drug.ANTIHISTAMINE) < 20) s.begin(Episode.ANAPHYLAXIS);
            }),
    DOXYCYCLINE(Minigame.NONE, Check.MOUTH, swallow(Drug.DOXYCYCLINE, 60)),
    CIPROFLOXACIN(Minigame.NONE, Check.MOUTH, swallow(Drug.CIPROFLOXACIN, 60)),
    CODEINE(Minigame.NONE, Check.MOUTH, swallow(Drug.OPIOID, 22)),
    ASPIRIN(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.takeDrug(Drug.ANALGESIC, 28);
                s.viscosity = Math.max(-100, s.viscosity - 22);
            }),
    MELATONIN(Minigame.NONE, Check.MOUTH, swallow(Drug.MELATONIN, 60)),
    AMPHETAMINE(Minigame.NONE, Check.MOUTH, swallow(Drug.AMPHETAMINE, 55)),
    OSELTAMIVIR(Minigame.NONE, Check.MOUTH, swallow(Drug.OSELTAMIVIR, 80)),
    ALBENDAZOLE(Minigame.NONE, Check.MOUTH, swallow(Drug.ALBENDAZOLE, 75)),
    QUININE(Minigame.NONE, Check.MOUTH, swallow(Drug.QUININE, 70)),
    REHYDRATION_SALTS(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.drink(45);
                s.viscosity -= Math.min(15, Math.max(0, s.viscosity));
            }),
    PSILOCYBIN(Minigame.NONE, Check.MOUTH, travel(Journey.PSILOCYBIN)),
    LYSERGIDE(Minigame.NONE, Check.MOUTH, travel(Journey.LYSERGIDE)),
    MESCALINE(Minigame.NONE, Check.MOUTH, travel(Journey.MESCALINE)),
    DIMETHYLTRYPTAMINE(Minigame.NONE, Check.MOUTH, travel(Journey.DIMETHYLTRYPTAMINE)),
    SALVINORIN(Minigame.NONE, Check.MOUTH, travel(Journey.SALVINORIN)),
    AYAHUASCA(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.travel(Journey.AYAHUASCA, r);
                s.drink(8);
            }),
    /** The heart pays for it. In return the body forgets what it was used to. */
    IBOGAINE(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.travel(Journey.IBOGAINE, r);
                for (Drug drug : Drug.ALL) if (drug != Drug.PSYCHEDELIC) s.setHabit(drug, s.habit(drug) * 0.4F);
            }),
    DRAGONFLY(Minigame.NONE, Check.MOUTH, travel(Journey.DRAGONFLY)),
    YOPO(Minigame.NONE, Check.MOUTH, travel(Journey.YOPO)),
    NAPROXEN(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.takeDrug(Drug.NAPROXEN, 55);
                s.viscosity = Math.max(-100, s.viscosity - 8);
            }),
    KETOROLAC(Minigame.INJECT, Treatment::vein, (s, p, quality, dose, r) -> {
                s.takeDrug(Drug.KETOROLAC, 26 * dose);
                s.viscosity = Math.max(-100, s.viscosity - 9 * dose);
                badNeedle(s, p, quality);
            }),
    METAMIZOLE(Minigame.INJECT, Treatment::vein, inject(Drug.METAMIZOLE, 22)),
    GABAPENTIN(Minigame.NONE, Check.MOUTH, swallow(Drug.GABAPENTIN, 55)),
    NITROUS_OXIDE(Minigame.NONE, Check.MOUTH, swallow(Drug.NITROUS_OXIDE, 60)),
    DEXMEDETOMIDINE(Minigame.INJECT, Treatment::vein, inject(Drug.DEXMEDETOMIDINE, 30)),
    SUMATRIPTAN(Minigame.NONE, Check.MOUTH, swallow(Drug.SUMATRIPTAN, 60)),
    /** Stuck on instead of injected: weaker than the needle, but nothing can go wrong. */
    LIDOCAINE_PATCH(Minigame.NONE, (s, p) -> !s.limb(p).severed && s.limb(p).numb < 200, (s, p, quality, dose, r) -> {
                s.limb(p).numb = Math.min(600, s.limb(p).numb + 260);
                s.takeDrug(Drug.LIDOCAINE, 8);
            }),
    SALBUTAMOL(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.takeDrug(Drug.SALBUTAMOL, 35);
                s.airway = Math.max(0, s.airway - 14);
            }),
    ONDANSETRON(Minigame.NONE, Check.MOUTH, swallow(Drug.ONDANSETRON, 60)),
    TRANEXAMIC_ACID(Minigame.INJECT, Treatment::vein, inject(Drug.TRANEXAMIC_ACID, 24)),
    NITROGLYCERIN(Minigame.NONE, Check.MOUTH, swallow(Drug.NITROGLYCERIN, 55)),
    FUROSEMIDE(Minigame.INJECT, Treatment::vein, inject(Drug.FUROSEMIDE, 30)),
    LEVETIRACETAM(Minigame.INJECT, Treatment::vein, inject(Drug.LEVETIRACETAM, 24)),
    MODAFINIL(Minigame.NONE, Check.MOUTH, swallow(Drug.MODAFINIL, 60)),
    IBUPROFEN(Minigame.NONE, Check.MOUTH,
            (s, p, quality, dose, r) -> {
                s.takeDrug(Drug.ANALGESIC, 55);
                s.viscosity = Math.max(-100, s.viscosity - 12);
            }),
    PARACETAMOL(Minigame.NONE, Check.MOUTH, swallow(Drug.PARACETAMOL, 50)),
    ANTIHISTAMINE(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.takeDrug(Drug.ANTIHISTAMINE, 55);
                s.energy = Math.max(0, s.energy - 6);
                if (s.episode == Episode.ANAPHYLAXIS) s.grip = Math.min(95, s.grip + 25);
            }),
    CAFFEINE(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.energy = Math.min(100, s.energy + 18);
                s.takeDrug(Drug.EPINEPHRINE, 14);
            }),
    CHARCOAL(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                s.toxins = Math.max(0, s.toxins - 35);
                s.bindPending();
            }),
    HEMOSTATIC_POWDER(Minigame.NONE, (s, p) -> s.limb(p).bleed > 0 || s.limb(p).artery > 0,
            (s, p, quality, dose, r) -> {
                s.limb(p).bleed *= 0.45F;
                s.limb(p).artery *= 0.6F;
                s.limb(p).dirt = Math.min(100, s.limb(p).dirt + 12);
                hurt(s, 18);
            }),
    ICE_PACK(Minigame.NONE, (s, p) -> !s.limb(p).severed,
            (s, p, quality, dose, r) -> {
                s.limb(p).swelling = Math.max(0, s.limb(p).swelling - 35 * quality);
                s.limb(p).frost = Math.min(100, s.limb(p).frost + 6);
                if (s.temperature > 37.5F) s.temperature -= 0.8F * quality;
                if (p == BodyPart.HEAD) s.brain.edema = Math.max(0, s.brain.edema - 8 * quality);
            }),
    EYE_WASH(Minigame.NONE, (s, p) -> p == BodyPart.HEAD && Math.max(s.leftEye, s.rightEye) > 0,
            (s, p, quality, dose, r) -> {
                if (s.leftEye < 85) s.leftEye = Math.max(0, s.leftEye - 35);
                if (s.rightEye < 85) s.rightEye = Math.max(0, s.rightEye - 35);
            }),
    /** Salt water: fills the vessels but carries nothing. */
    SALINE(Minigame.TRANSFUSE, Treatment::vein,
            (s, p, quality, dose, r) -> {
                s.blood = Math.min(HealthState.FULL_BLOOD, s.blood + 0.6F * dose);
                s.drink(35 * dose);
                s.viscosity = Math.max(-100, s.viscosity - 22 * dose);
                s.toxins = Math.max(0, s.toxins - 12 * dose);
                badNeedle(s, p, quality);
            }),
    /** Dose 1 if it gave a shock, 0 if it refused or was not allowed to. */
    AED(Minigame.AED, (s, p) -> p == BodyPart.THORAX, (s, p, quality, dose, r) -> {
                if (dose > 0) shock(s, p, quality, dose, r);
            }),
    /** Changes nothing about the wound, but tells what lives in it if the lens was right. */
    CULTURE_KIT(Minigame.CULTURE, (s, p) -> s.limb(p).infection > 0, (s, p, quality, dose, r) -> s.limb(p).cultured |= quality >= 0.5F),
    AIRWAY_TUBE(Minigame.INTUBATE, (s, p) -> p == BodyPart.HEAD && s.tube <= 0,
            (s, p, quality, dose, r) -> {
                if (quality < 0.25F) { // It sits in the gullet.
                    s.oxygen = Math.max(20, s.oxygen - 15);
                    s.events.add(MedicalEvent.VOMITED);
                    return;
                }
                s.tube = 120 + 240 * quality;
                s.airway = Math.min(100, s.airway + 12 * (1 - quality));
                s.lungWater *= 1 - 0.8F * quality; // Whatever stands in the pipe is sucked out first.
                if (s.episode == Episode.CHOKING) s.grip = 100;
                if (!s.unconscious) s.stress = Math.min(100, s.stress + 25);
            }),
    /** Runs the blood outside the body: aired, warmed and cleaned. The last way back for a heart that nothing else starts. */
    HEART_LUNG_MACHINE(Minigame.PERFUSE, (s, p) -> p == BodyPart.THORAX,
            (s, p, quality, dose, r) -> {
                s.oxygen = Math.max(s.oxygen, 55 + 43 * quality);
                s.temperature = Mth.lerp(quality, s.temperature, 37);
                s.toxins *= 1 - 0.85F * quality;
                s.sepsis *= 1 - 0.35F * quality;
                s.shock *= 1 - 0.6F * quality;
                s.lungWater *= 1 - 0.8F * quality;
                s.lungEdema *= 1 - 0.7F * quality;
                s.washDrugs(0.75F * quality);
                s.viscosity = Math.max(-100, s.viscosity - 20); // The pipes clot without thinner.
                s.limb(p).skin = Math.max(0, s.limb(p).skin - 12);
                s.limb(p).bleed = Math.min(2, s.limb(p).bleed + 0.05F + 0.25F * (1 - quality));
                hurt(s, 35);
                if (quality >= 0.5F && (s.arrested || s.fibrillation > 0)) {
                    s.arrested = false;
                    s.fibrillation = 0;
                    s.rhythmGuard = 90;
                    s.heartRate = 64;
                    s.events.add(MedicalEvent.HEART_RESTARTED);
                }
            }),
    GLUCOSE(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {}, Map.of(Nutrient.SUGAR, 35F)),
    SUPPLEMENTS(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {}, Map.of(Nutrient.IRON, 20F, Nutrient.VITAMIN_C, 25F)),
    // From the garden. Weaker than what a laboratory makes, and no two sprigs are equally strong.
    /** Dries a wound up. What was on the leaves stays in it. */
    YARROW_POULTICE(Minigame.NONE, (s, p) -> s.limb(p).bleed > 0,
            (s, p, quality, dose, r) -> {
                s.limb(p).bleed *= 1 - 0.4F * sprig(r);
                s.limb(p).dirt = Math.min(100, s.limb(p).dirt + 5 + 15 * r.nextFloat());
                hurt(s, 6);
            }),
    CALENDULA_SALVE(Minigame.NONE, (s, p) -> s.limb(p).skin < 100 || s.limb(p).burn > 0,
            (s, p, quality, dose, r) -> {
                float strength = sprig(r);
                s.limb(p).antiseptic = Math.max(s.limb(p).antiseptic, 200 * strength);
                s.limb(p).burn = Math.max(0, s.limb(p).burn - 9 * strength);
                s.limb(p).dirt = Math.max(0, s.limb(p).dirt - 12 * strength);
            }),
    /** Knits what is bruised under the skin. Through an open wound it closes in what does not belong there. */
    COMFREY_POULTICE(Minigame.NONE, (s, p) -> !s.limb(p).severed && (s.limb(p).muscle < 100 || s.limb(p).swelling > 0),
            (s, p, quality, dose, r) -> {
                float strength = sprig(r);
                s.limb(p).muscle = Math.max(s.limb(p).muscle, Math.min(100 - s.limb(p).necrosis, s.limb(p).muscle + 12 * strength));
                s.limb(p).swelling = Math.max(0, s.limb(p).swelling - 20 * strength);
                if (s.limb(p).skin >= 80 && s.limb(p).bleed <= 0) return;
                s.limb(p).dirt = Math.min(100, s.limb(p).dirt + 30 * strength);
                s.toxins = Math.min(100, s.toxins + 8 * strength);
            }),
    CHAMOMILE_TEA(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                float strength = sprig(r);
                s.drink(25);
                s.stress = Math.max(0, s.stress - 16 * strength);
                s.takeDrug(Drug.MELATONIN, 25 * strength);
                if (r.nextFloat() < 0.02F && s.drug(Drug.ANTIHISTAMINE) < 20) s.begin(Episode.ANAPHYLAXIS); // Whoever sneezes at daisies.
            }),
    /** The plant that aspirin was made after, and it thins the blood as well. */
    MEADOWSWEET_TEA(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                float strength = sprig(r);
                s.drink(25);
                s.takeDrug(Drug.ANALGESIC, 24 * strength);
                s.viscosity = Math.max(-100, s.viscosity - 10 * strength);
            }),
    THYME_SYRUP(Minigame.NONE, Check.MOUTH, (s, p, quality, dose, r) -> {
                float strength = sprig(r);
                s.airway = Math.max(0, s.airway - 9 * strength);
                s.lungEdema = Math.max(0, s.lungEdema - 3 * strength);
            }),
    /** Something hot, pressed on what does not stop. There is no item for it, only things that glow, see Improvised. */
    CAUTERY(Minigame.NONE, (s, p) -> !missing(s, p) && (s.limb(p).bleed > 0 || s.limb(p).artery > 0),
            (s, p, quality, dose, r) -> {
                s.limb(p).bleed *= 1 - 0.95F * quality;
                s.limb(p).artery *= 1 - 0.8F * quality;
                s.limb(p).dirt = Math.max(0, s.limb(p).dirt - 40 * quality);
                s.limb(p).burn = Math.min(100, s.limb(p).burn + 24);
                s.limb(p).skin = Math.max(0, s.limb(p).skin - 6);
                hurt(s, 50);
                if (!s.unconscious) s.stress = Math.min(100, s.stress + 20);
            });

    public static final Treatment[] ALL = values();

    public final Minigame minigame;
    private final Check check;
    private final Effect effect;
    private final Map<Nutrient, Float> feeds;
    /** For dressings: how good the cloth can be, in percent. */
    public final int leastQuality = name().equals("STERILE_DRESSING") ? 70 : 25;
    public final int mostQuality = name().equals("STERILE_DRESSING") ? 100 : 60;

    Treatment(Minigame minigame, Check check, Effect effect) {
        this(minigame, check, effect, Map.of());
    }

    Treatment(Minigame minigame, Check check, Effect effect, Map<Nutrient, Float> feeds) {
        this.feeds = feeds;
        this.minigame = minigame;
        this.check = check;
        this.effect = effect;
    }

    private interface Check {
        Check MOUTH = Treatment::mouth;

        boolean test(HealthState s, BodyPart part);
    }

    private interface Effect {
        void run(HealthState s, BodyPart part, float quality, float dose, RandomSource random);
    }

    /** True for treatments that need no item. */
    public boolean byHand() {
        return this == BARE_HANDS || examination() || this == REMOVE_SPLINT || this == REMOVE_TOURNIQUET;
    }

    /** True for treatments that have an item of their own. */
    public boolean hasItem() {
        return !byHand() && this != CAUTERY;
    }

    /** What of it is food rather than medicine. */
    public Map<Nutrient, Float> feeds() {
        return feeds;
    }

    /** Looks and changes nothing. The instruments for it hang on the vital monitor. */
    public boolean examination() {
        return this == EXAMINE || this == FULL_EXAMINATION;
    }

    /** Not a medicine in the eyes of whoever wrote the manual. */
    public boolean opiate() {
        return this == OPIUM || this == MORPHINE || this == CODEINE || this == FENTANYL;
    }

    /** Goes into the mouth, and so needs no panel: whoever holds it can take it. */
    public boolean byMouth() {
        return check == Check.MOUTH;
    }

    /** No book tells what these do. */
    public boolean psychedelic() {
        for (Journey journey : Journey.ALL) if (journey.name().equals(name())) return true;
        return false;
    }

    public boolean usable(HealthState s, BodyPart part) {
        return check.test(s, part);
    }

    /** From this quality on nothing is damaged that was whole before. */
    private static final float SOUND = 0.6F;
    public static final float LEFT_HALFWAY = 0.25F;

    /** The most a syringe holds, in millilitres. */
    public static final float SYRINGE = 10;

    /** Given with a syringe, so its dose is in millilitres and its item is a vial that empties. */
    public boolean measured() {
        return minigame == Minigame.INJECT;
    }

    /** Cloth that can be used more than once. Its dose is how good the cloth is. */
    public boolean dressing() {
        return this == RIPPED_DRESSING || this == STERILE_DRESSING;
    }

    /** @param quality how well the minigame went, 0 to 1. @param dose how much was given, 0 to 1, or millilitres */
    public void apply(HealthState s, BodyPart part, float quality, float dose, RandomSource random) {
        apply(s, part, quality, dose, 1, random);
    }

    /** @param material how good the thing is it was done with, 0 to 1. A poor one makes a poor result, but not a mistake */
    public void apply(HealthState s, BodyPart part, float quality, float dose, float material, RandomSource random) {
        s.giving = this;
        effect.run(s, part, quality * material, dose, random);
        feeds.forEach(s::feed);
        s.giving = null;
        malpractice(s, part, quality, random);
    }

    /** How badly it was done: 0 well enough, 1 careless, 2 serious, 3 grave. */
    public static int blunder(float quality) {
        return quality >= SOUND ? 0 : quality >= 0.4F ? 1 : quality >= 0.2F ? 2 : 3;
    }

    /** Bad work is an injury of its own. It grows faster than the mistake, and with what the instrument could reach. */
    private void malpractice(HealthState s, BodyPart part, float quality, RandomSource random) {
        float miss = Mth.clamp((SOUND - quality) / SOUND, 0, 1);
        float harm = miss * miss * minigame.risk * s.severity() * Config.of(Config.MALPRACTICE);
        if (harm <= 0) return;
        LimbState limb = s.limb(part);
        limb.bleed = Math.min(2, limb.bleed + 0.4F * harm);
        limb.skin = Math.max(0, limb.skin - 22 * harm);
        limb.muscle = Math.max(0, limb.muscle - 32 * harm);
        limb.dirt = Math.min(100, limb.dirt + 45 * harm);
        hurt(s, 35 * harm);
        s.shock = Math.min(95, s.shock + 14 * harm);
        if (!s.unconscious) s.stress = Math.min(100, s.stress + 25 * harm);
        if (blunder(quality) >= 2) { // The hand went where it should not have been.
            if (part == BodyPart.HEAD) {
                s.brain.hurt(Lobe.ALL[random.nextInt(Lobe.ALL.length)], 40 * harm);
                s.brain.integrity = Math.max(1, s.brain.integrity - 12 * harm);
                if (minigame == Minigame.TREPAN) s.brain.hematoma = Math.min(100, s.brain.hematoma + 22 * harm);
            } else if (part.isLimb()) {
                limb.nerve = Math.min(100, limb.nerve + 40 * harm);
                if (random.nextFloat() < harm * 0.7F) {
                    if (limb.artery <= 0 && !limb.severed) s.events.add(MedicalEvent.ARTERY_TORN);
                    limb.artery = Math.min(1, limb.artery + 0.5F * harm);
                }
            } else {
                s.internalBleed = Math.min(1, s.internalBleed + 0.22F * harm);
                for (Organ organ : Organ.ALL) {
                    // Never the last bit of the heart: that takes more than a slip.
                    if (organ.cavity == part && random.nextFloat() < 0.6F) s.setOrgan(organ, Math.max(organ == Organ.HEART ? 5 : 0, s.organ(organ) - 24 * harm));
                }
            }
        }
        if (harm > 0.1F) s.events.add(MedicalEvent.MALPRACTICE);
    }

    public Component label() {
        return Component.translatable((!hasItem() ? "treatment.catastrophic." : "item.catastrophic.") + name().toLowerCase(Locale.ROOT));
    }

    /** Cut into and left alone: the price of walking away from a started treatment, or of ruining it. */
    public void abandon(HealthState s, BodyPart part, boolean ruined, RandomSource random) {
        s.limb(part).bleed = Math.min(2, s.limb(part).bleed + 0.06F);
        s.limb(part).skin = Math.max(0, s.limb(part).skin - 8);
        hurt(s, 20);
        malpractice(s, part, ruined ? 0 : LEFT_HALFWAY, random);
    }

    /** Part of a missing limb, but not the end of what is left. */
    private static boolean missing(HealthState s, BodyPart part) {
        return s.limb(part).severed && !isStump(s, part);
    }

    private static boolean isStump(HealthState s, BodyPart part) {
        return s.limb(part).severed && (part.upstream == null || !s.limb(part.upstream).severed);
    }

    private static float worstOrgan(HealthState s, BodyPart cavity) {
        float worst = 100;
        for (Organ organ : Organ.ALL) if (organ.cavity == cavity) worst = Math.min(worst, s.organ(organ));
        return worst;
    }

    /** The best cloth is worth little if it was thrown on in a hurry. */
    private static void dress(HealthState s, BodyPart part, float quality, float dose, RandomSource random) {
        s.limb(part).dressing = dose * (0.35F + 0.65F * quality);
    }

    /** How strong a herb turned out: the sun, the soil and the day it was picked. */
    private static float sprig(RandomSource random) {
        return 0.5F + random.nextFloat();
    }

    private static boolean wounded(HealthState s, BodyPart part) {
        return s.limb(part).bleed > 0 || s.limb(part).skin < 100;
    }

    private static void hurt(HealthState s, float amount) {
        s.pain = Math.min(100, s.pain + amount * Mth.clamp(1 - s.opioidEffect() / 60, 0, 1));
    }

    private static void badNeedle(HealthState s, BodyPart part, float quality) {
        s.limb(part).muscle = Math.max(0, s.limb(part).muscle - 12 * (1 - quality));
        hurt(s, 4 + 12 * (1 - quality));
    }

    private static boolean vein(HealthState s, BodyPart part) {
        return part.isLimb() && !missing(s, part);
    }

    private static boolean mouth(HealthState s, BodyPart part) {
        return part == BodyPart.HEAD && !s.unconscious;
    }

    /** @param perMl how much one millilitre adds to the level in the blood */
    private static Effect inject(Drug drug, float perMl) {
        return (s, part, quality, dose, random) -> {
            s.takeDrug(drug, perMl * dose);
            badNeedle(s, part, quality);
        };
    }

    private static Effect travel(Journey journey) {
        return (s, part, quality, dose, random) -> s.travel(journey, random);
    }

    private static Effect swallow(Drug drug, float amount) {
        return (s, part, quality, dose, random) -> s.takeDrug(drug, amount);
    }

    private static void setJoint(HealthState s, BodyPart part, float quality, float pain) {
        s.limb(part).dislocation = 0;
        s.limb(part).muscle = Math.max(0, s.limb(part).muscle - 15 * (1 - quality));
        hurt(s, pain);
    }

    /** What the manual defibrillator did, told as a dose: a shock in time with the beat, or a pacemaker. 1 is a plain shock. */
    public static final float SYNCHRONIZED = 0.5F;
    public static final float PACED = 0.25F;

    /** Electricity helps one rhythm only. On any other it is one more injury, and a grave one. */
    private static void shock(HealthState s, BodyPart part, float quality, float dose, RandomSource random) {
        if (dose <= PACED) {
            hurt(s, 10);
            s.limb(part).burn = Math.min(100, s.limb(part).burn + 6 * (1 - quality));
            if (!s.arrested && s.fibrillation <= 0) s.paced = 120 + 240 * quality;
            return;
        }
        if (quality < 0.2F) { // Beside the heart: it only burns what lies in between.
            s.limb(part).burn = Math.min(100, s.limb(part).burn + 22);
            s.limb(part).muscle = Math.max(0, s.limb(part).muscle - 18);
        }
        if (dose <= SYNCHRONIZED && !s.arrested && s.fibrillation <= 0) {
            hurt(s, 22);
            scorch(s, 4 + 10 * (1 - quality));
            if (s.heartRate > 125) s.paced = 180 * quality;
            return;
        }
        hurt(s, 25);
        s.limb(part).skin = Math.max(0, s.limb(part).skin - 4);
        s.limb(part).burn = Math.min(100, s.limb(part).burn + 4 + 8 * (1 - quality));
        if (s.arrested) {
            scorch(s, 14);
            s.events.add(MedicalEvent.NO_SHOCKABLE_RHYTHM);
        } else if (s.fibrillation > 0) {
            if (random.nextFloat() < quality * (s.drug(Drug.AMIODARONE) > 20 ? 1.2F : 1)) {
                s.fibrillation = 0;
                s.rhythmGuard = 60;
                s.events.add(MedicalEvent.SHOCK_SUCCEEDED);
            } else {
                s.fibrillation = Math.min(99, s.fibrillation + 10);
                scorch(s, 6 + 14 * (1 - quality));
                s.events.add(MedicalEvent.SHOCK_FAILED);
            }
        } else {
            scorch(s, 32);
            if (random.nextFloat() < 0.5F) {
                s.arrested = true;
                s.events.add(MedicalEvent.HEART_STOPPED_BY_SHOCK);
            } else {
                s.fibrillation = 50;
                s.events.add(MedicalEvent.FIBRILLATION);
            }
        }
    }

    private static void scorch(HealthState s, float amount) {
        s.setOrgan(Organ.HEART, Math.max(2, s.organ(Organ.HEART) - amount));
    }
}
