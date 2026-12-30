package com.catastrophic.health;

import net.minecraft.nbt.CompoundTag;

/** Everything local to one body part. Skin, muscle and infection run from 0 to 100. */
public final class LimbState {
    public float skin = 100;
    public float muscle = 100;
    /** External bleeding in litres per minute, before dressings and tourniquets. */
    public float bleed;
    public float infection;
    /** Minutes the broken bone still needs. */
    public float fracture;
    /** How far the joint is out of place, 0 to 100. */
    public float dislocation;
    /** Seconds somebody's hand still presses on the wound. Never saved. */
    public float pressed;
    /** Fragments stuck in the wound. */
    public int shrapnel;
    /** Quality of the dressing, 0 (none) to 1. */
    public float dressing;
    /** Seconds of antiseptic protection left. */
    public float antiseptic;
    public boolean splint;
    public boolean tourniquet;
    /** Seconds spent under a tourniquet. */
    public float ischemia;
    /** Burned tissue, 0 to 100. */
    public float burn;
    /** Dead tissue, 0 to 100. Past {@link #NECROSIS_LIMIT} it never comes back. */
    public float necrosis;
    /** Gone. What is left of the state describes the stump, or nothing for parts below it. */
    public boolean severed;
    public boolean prosthesis;
    /** How well the splint or the prosthesis sits, 0 to 1. Without a mark from its fitting, average. */
    public float fit = AVERAGE_FIT;
    /** Damaged nerves, 0 to 100: weak, clumsy, and too numb to hurt. */
    public float nerve;
    /** A torn artery, 0 to 1. Cloth does not hold it: it wants a tourniquet, a thumb or a needle. */
    public float artery;
    /** Frozen tissue, 0 to 100. */
    public float frost;
    /** Dirt in the wound, 0 to 100. Water washes it out. */
    public float dirt;
    /** Seconds of local numbness. */
    public float numb;
    /** Pressure in a crushed muscle that has no room to swell, 0 to 100. Past 60 it strangles the part. */
    public float swelling;
    /** What the infection is made of, and whether anybody has looked. */
    public Strain strain = Strain.STREPTOCOCCUS;
    public boolean cultured;
    /** Named by a full-scale examination. */
    public boolean identified;

    public static final float NECROSIS_LIMIT = 30;
    private static final float AVERAGE_FIT = 0.6F;

    /** How well the part works, 0 to 1. */
    public float function() {
        if (severed) return prosthesis ? 0.52F + 0.3F * fit : 0;
        float f = Math.min(1, muscle / 60) * (1 - burn / 250) * (1 - necrosis / 120);
        if (fracture > 0) f *= splint ? 0.45F + 0.25F * fit : 0.3F;
        else if (splint) f *= 0.8F;
        if (dislocation > 0) f *= 0.45F;
        if (tourniquet) f *= 0.7F;
        f *= (1 - nerve / 130) * (1 - frost / 170) * (1 - swelling / 260);
        return f;
    }

    public float pain() {
        float felt = numb > 0 ? 0.15F : 1 - nerve / 220;
        return felt * ((100 - skin) * 0.12F + (100 - muscle) * 0.18F + (fracture > 0 ? splint ? 10 : 22 : 0)
                + (dislocation > 0 ? 18 : 0) + shrapnel * 7 + infection * 0.2F + burn * 0.35F + Math.min(20, ischemia * 0.05F)
                + artery * 8 + Math.min(12, frost * 0.2F) + swelling * 0.3F);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("skin", skin);
        tag.putFloat("muscle", muscle);
        tag.putFloat("bleed", bleed);
        tag.putFloat("infection", infection);
        tag.putFloat("fracture", fracture);
        tag.putFloat("dislocation", dislocation);
        tag.putInt("shrapnel", shrapnel);
        tag.putFloat("dressing", dressing);
        tag.putFloat("antiseptic", antiseptic);
        tag.putBoolean("splint", splint);
        tag.putBoolean("tourniquet", tourniquet);
        tag.putFloat("ischemia", ischemia);
        tag.putFloat("burn", burn);
        tag.putFloat("necrosis", necrosis);
        tag.putBoolean("severed", severed);
        tag.putBoolean("prosthesis", prosthesis);
        tag.putFloat("fit", fit);
        tag.putFloat("nerve", nerve);
        tag.putFloat("artery", artery);
        tag.putFloat("frost", frost);
        tag.putFloat("dirt", dirt);
        tag.putFloat("numb", numb);
        tag.putFloat("swelling", swelling);
        tag.putByte("strain", (byte) strain.ordinal());
        tag.putBoolean("cultured", cultured);
        tag.putBoolean("identified", identified);
        return tag;
    }

    void load(CompoundTag tag) {
        skin = tag.getFloat("skin");
        muscle = tag.getFloat("muscle");
        bleed = tag.getFloat("bleed");
        infection = tag.getFloat("infection");
        fracture = tag.getFloat("fracture");
        dislocation = tag.getFloat("dislocation");
        shrapnel = tag.getInt("shrapnel");
        dressing = tag.getFloat("dressing");
        antiseptic = tag.getFloat("antiseptic");
        splint = tag.getBoolean("splint");
        tourniquet = tag.getBoolean("tourniquet");
        ischemia = tag.getFloat("ischemia");
        burn = tag.getFloat("burn");
        necrosis = tag.getFloat("necrosis");
        severed = tag.getBoolean("severed");
        prosthesis = tag.getBoolean("prosthesis");
        fit = tag.contains("fit") ? tag.getFloat("fit") : AVERAGE_FIT;
        nerve = tag.getFloat("nerve"); // Zero, and so healthy, in bodies from before 2.0.
        artery = tag.getFloat("artery");
        frost = tag.getFloat("frost");
        dirt = tag.getFloat("dirt");
        numb = tag.getFloat("numb");
        swelling = tag.getFloat("swelling");
        strain = Strain.ALL[Math.floorMod(tag.getByte("strain"), Strain.ALL.length)];
        cultured = tag.getBoolean("cultured");
        identified = tag.getBoolean("identified");
    }
}
