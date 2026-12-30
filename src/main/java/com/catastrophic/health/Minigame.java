package com.catastrophic.health;

/** The hands-on part of a treatment. NONE applies at once. The rules of the others are in procedure. */
public enum Minigame {
    NONE(0), WRAP(0.35F), INJECT(0.5F), REDUCE(0.6F), EXTRACT(0.8F), SUTURE(0.6F), DEFIBRILLATE(0.8F), TREPAN(1.4F), NEUROSTIMULATE(1), SURGERY(1.4F), SAW(1),
    SPLINT(0.4F), DRAIN(1), PROSTHESIS(0.35F), EXAMINE(0), DIAGNOSE(0), TRANSFUSE(0.7F),
    AED(0), CULTURE(0), INTUBATE(0.9F), PERFUSE(1.4F);

    /** How much a bad hand can ruin with it. */
    public final float risk;

    Minigame(float risk) {
        this.risk = risk;
    }
}
