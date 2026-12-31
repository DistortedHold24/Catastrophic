package com.catastrophic.health;

import java.util.Locale;
import java.util.function.ToDoubleFunction;
import net.minecraft.network.chat.Component;

/**
 * What a player can read off a body, shown as status icons. The order is the icon order in conditions.png.
 * The raw value is compared with three thresholds: noticeable, serious, critical.
 */
public enum Condition {
    BLEEDING(s -> s.totalBleedRate() - s.internalBleed, 0.005, 0.15, 0.5),
    INTERNAL_BLEEDING(s -> s.internalBleed, 0.01, 0.1, 0.3),
    BLOOD_LOSS(s -> HealthState.FULL_BLOOD - s.blood, 0.5, 1.2, 2),
    HYPOTENSION(s -> 120 - s.systolic, 25, 45, 65),
    ARRHYTHMIA(s -> s.fibrillation, 0.5, 35, 70),
    CARDIAC_ARREST(s -> s.arrested ? 1 : 0, 1, 1, 1),
    THICK_BLOOD(s -> s.viscosity, 25, 50, 65),
    THIN_BLOOD(s -> -s.viscosity, 25, 50, 75),
    HYPOVENTILATION(s -> 12 - s.respiration, 1.5, 5, 9),
    HYPOXIA(s -> 99 - s.oxygen, 8, 20, 35),
    HEMOTHORAX(s -> s.hemothorax, 10, 40, 70),
    PAIN(s -> s.pain, 15, 45, 75),
    FRACTURE(s -> count(s, l -> l.fracture > 0 ? 1 : 0), 1, 2, 4),
    DISLOCATION(s -> count(s, l -> l.dislocation > 0 ? 1 : 0), 1, 2, 4),
    SHRAPNEL(s -> count(s, l -> l.shrapnel), 1, 3, 6),
    INFECTION(s -> worst(s, l -> l.infection), 10, 40, 70),
    SEPSIS(s -> s.sepsis, 5, 35, 65),
    ISCHEMIA(s -> worst(s, l -> l.ischemia), 60, 180, 240),
    DRUGGED(HealthState::opioidEffect, 10, 45, 75),
    WITHDRAWAL(s -> s.withdrawal(), 25, 50, 75),
    ADRENALINE(s -> s.drug(Drug.EPINEPHRINE), 15, 70, 120),
    SHOCK(s -> s.shock, 20, 45, 70),
    PNEUMOTHORAX(s -> s.pneumothorax, 10, 35, 60),
    ORGAN_DAMAGE(s -> 100 - worstOrgan(s), 15, 45, 80),
    TOXICITY(s -> s.toxins, 12, 40, 70),
    BURNS(s -> worst(s, l -> l.burn), 10, 40, 75),
    NECROSIS(s -> worst(s, l -> l.necrosis), 3, 15, LimbState.NECROSIS_LIMIT),
    LIMB_LOSS(s -> count(s, l -> l.severed && !l.prosthesis ? 1 : 0), 1, 1, 4),
    HYPOTHERMIA(s -> 37 - s.temperature, 1.5, 4, 7),
    FEVER(s -> s.temperature - 37, 1, 2.5, 4),
    PARALYSIS(s -> s.paralysed() ? 1 : 0, 1, 1, 2),
    CONCUSSION(s -> s.brain.concussion, 8, 40, 70),
    // Starts late on purpose: the quiet minutes before it shows are the warning.
    CRANIAL_PRESSURE(HealthState::intracranialPressure, 40, 55, 70),
    AMNESIA(s -> s.brain.memoryLoss(), 10, 35, 65),
    APHASIA(s -> s.brain.aphasia, 10, 35, 65),
    SEIZURE(s -> s.brain.seizure, 0.1, 0.1, 0.1),
    CTE(s -> s.brain.cte, 15, 40, 70),
    BRAIN_DAMAGE(s -> 100 - s.brain.integrity, 15, 40, 65),
    TORN_ARTERY(s -> worst(s, l -> l.artery), 0.05, 0.35, 0.7),
    NERVE_DAMAGE(s -> worst(s, l -> l.nerve), 15, 45, 75),
    FROSTBITE(s -> worst(s, l -> l.frost), 10, 40, 65),
    COMPARTMENT(s -> worst(s, l -> l.swelling), 25, 45, 60),
    DIRTY_WOUND(s -> worst(s, l -> l.skin < 90 ? l.dirt : 0), 20, 50, 80),
    DELIRIUM(s -> s.brain.delirium, 15, 40, 70),
    AXONAL_INJURY(s -> s.brain.axonal, 10, 35, 65),
    SKULL_LEAK(s -> s.brain.leak, 10, 35, 65),
    BLINDNESS(s -> Math.max(s.leftEye, s.rightEye), 20, 50, 85),
    DEAFNESS(s -> s.deafness, 15, 45, HealthState.DEAF),
    AIRWAY_BURN(s -> s.airway, 15, 40, 65),
    EXHAUSTION(s -> 100 - s.energy, 65, 80, 90),
    STRESS(s -> s.stress, 30, 55, 80),
    OVERDOSE(s -> s.worstDrug() == null ? 0 : s.overdose(s.worstDrug()), 0.05, 0.35, 0.8),
    WATER_IN_LUNGS(s -> s.lungWater, 3, 30, 60),
    LUNG_EDEMA(s -> s.lungEdema, 10, 32, 60),
    PNEUMONIA(s -> s.pneumonia, 15, 45, 75),
    SLEEP_DEPRIVATION(HealthState::daysAwake, 2.25, 4.5, 7.5),
    HYPERVENTILATION(s -> s.respiration, 32, 37, 43),
    SOAKED(s -> s.temperature < 36.3F ? s.wet : 0, 40, 101, 101),
    DEHYDRATION(s -> 100 - s.hydration, 55, 75, 92),
    HYPERTENSION(s -> s.systolic, 145, 162, 180),
    /** Something the body caught. Its name is another matter. */
    ILLNESS(HealthState::sickness, 0.03, 0.3, 0.6),
    PANIC(HealthState::dread, 0.02, 0.5, 2),
    TOLERANCE(HealthState::worstHabit, 20, 50, 80),
    LOW_SUGAR(s -> s.lacking(Nutrient.SUGAR), 0.15, 0.5, 0.85),
    WASTING(s -> s.lacking(Nutrient.PROTEIN), 0.15, 0.5, 0.85),
    ANEMIA(s -> s.lacking(Nutrient.IRON), 0.15, 0.5, 0.85),
    SCURVY(s -> s.lacking(Nutrient.VITAMIN_C), 0.15, 0.5, 0.85);

    public static final Condition[] ALL = values();

    private final ToDoubleFunction<HealthState> value;
    private final double noticeable;
    private final double serious;
    private final double critical;

    Condition(ToDoubleFunction<HealthState> value, double noticeable, double serious, double critical) {
        this.value = value;
        this.noticeable = noticeable;
        this.serious = serious;
        this.critical = critical;
    }

    /** 0 absent, 1 noticeable, 2 serious, 3 critical. */
    public int severity(HealthState s) {
        double v = value.applyAsDouble(s);
        return v >= critical ? 3 : v >= serious ? 2 : v >= noticeable ? 1 : 0;
    }

    private String key() {
        return "condition.catastrophic." + name().toLowerCase(Locale.ROOT);
    }

    public Component label() {
        return Component.translatable(key());
    }

    public Component description() {
        return Component.translatable(key() + ".desc");
    }

    /** Its name, or for ears, how much they still hear. */
    public Component label(int severity) {
        return this == DEAFNESS ? Component.translatable(key() + "." + severity) : label();
    }

    private static double worstOrgan(HealthState s) {
        double worst = 100;
        for (Organ organ : Organ.ALL) worst = Math.min(worst, s.organ(organ));
        return worst;
    }

    private static double count(HealthState s, ToDoubleFunction<LimbState> f) {
        double total = 0;
        for (BodyPart part : BodyPart.ALL) total += f.applyAsDouble(s.limb(part));
        return total;
    }

    private static double worst(HealthState s, ToDoubleFunction<LimbState> f) {
        double worst = 0;
        for (BodyPart part : BodyPart.ALL) worst = Math.max(worst, f.applyAsDouble(s.limb(part)));
        return worst;
    }
}
