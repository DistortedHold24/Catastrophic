package com.catastrophic.health;

import net.minecraft.nbt.CompoundTag;

/** The brain. All values run from 0 to 100 unless noted. */
public final class BrainState {
    /** Zero is death. */
    public float integrity = 100;
    /** Fades with rest. A second impact before it fades does far more damage. */
    public float concussion;
    /** Blood collecting under the skull. Grows on its own past a small size, silently at first. */
    public float hematoma;
    /** Chronic traumatic encephalopathy: adds up with every impact and never heals. */
    public float cte;
    public float amnesia;
    public float aphasia;
    /** Tendency to have seizures. */
    public float epilepsy;
    /** Water in the tissue. Swells for a while after a heavy blow and squeezes everything else. */
    public float edema;
    /** Torn wiring all over the brain, from being shaken hard. Slow, vague and hard to wake, and it hardly heals. */
    public float axonal;
    /** Clear fluid running out through a cracked skull base. An open door for infection. */
    public float leak;
    /** What is real and what is not have come apart. Outlasts whatever caused it by many minutes. */
    public float delirium;
    /** Seconds the current seizure still lasts. */
    public float seizure;
    private final float[] lobes = new float[Lobe.ALL.length];
    /** What never heals, per lobe. */
    private final float[] scars = new float[Lobe.ALL.length];

    /** Damage to one region, 0 to 100. */
    public float lobe(Lobe lobe) {
        return lobes[lobe.ordinal()];
    }

    /** A bad enough wound leaves a scar, and a scarred region stays a little wrong. */
    public void hurt(Lobe lobe, float amount) {
        int i = lobe.ordinal();
        lobes[i] = Math.min(100, lobes[i] + amount);
        if (lobes[i] > 45) scars[i] = Math.max(scars[i], (lobes[i] - 45) * 0.5F);
    }

    void healLobes(float amount) {
        for (int i = 0; i < lobes.length; i++) lobes[i] = Math.max(scars[i], lobes[i] - amount);
    }

    /** Electric rhythm can win back part of what seemed gone. */
    void stimulate(float quality) {
        for (int i = 0; i < lobes.length; i++) {
            scars[i] *= 1 - 0.3F * quality;
            lobes[i] = Math.max(scars[i], lobes[i] * (1 - 0.6F * quality));
        }
    }

    /** The most integrity this brain can recover to. */
    public float ceiling() {
        return Math.max(20, 100 - cte * 0.4F - axonal * 0.3F);
    }

    /** Memory lost right now, including the part CTE makes permanent. */
    public float memoryLoss() {
        return Math.min(100, amnesia + Math.max(0, cte - 40) * 0.7F + axonal * 0.25F + delirium * 0.15F);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("integrity", integrity);
        tag.putFloat("concussion", concussion);
        tag.putFloat("hematoma", hematoma);
        tag.putFloat("cte", cte);
        tag.putFloat("amnesia", amnesia);
        tag.putFloat("aphasia", aphasia);
        tag.putFloat("epilepsy", epilepsy);
        tag.putFloat("seizure", seizure);
        tag.putFloat("edema", edema);
        tag.putFloat("axonal", axonal);
        tag.putFloat("leak", leak);
        tag.putFloat("delirium", delirium);
        for (Lobe lobe : Lobe.ALL) {
            tag.putFloat(lobe.name(), lobes[lobe.ordinal()]);
            tag.putFloat(lobe.name() + "_SCAR", scars[lobe.ordinal()]);
        }
        return tag;
    }

    void load(CompoundTag tag) {
        integrity = tag.getFloat("integrity");
        concussion = tag.getFloat("concussion");
        hematoma = tag.getFloat("hematoma");
        cte = tag.getFloat("cte");
        amnesia = tag.getFloat("amnesia");
        aphasia = tag.getFloat("aphasia");
        epilepsy = tag.getFloat("epilepsy");
        seizure = tag.getFloat("seizure");
        edema = tag.getFloat("edema");
        axonal = tag.getFloat("axonal");
        leak = tag.getFloat("leak");
        delirium = tag.getFloat("delirium");
        for (Lobe lobe : Lobe.ALL) { // Zero, and so healthy, in bodies from before 1.2.
            lobes[lobe.ordinal()] = tag.getFloat(lobe.name());
            scars[lobe.ordinal()] = tag.getFloat(lobe.name() + "_SCAR");
        }
    }
}
