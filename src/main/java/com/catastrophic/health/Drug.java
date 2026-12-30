package com.catastrophic.health;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * Drugs that stay in the blood for a while, all invented for this game. A level of about 40 to 60 does what the drug is
 * for. Past its limit a drug turns against the body, each in its own way, see Physiology.
 */
public enum Drug {
    OPIOID(150, 70, 6), EPINEPHRINE(40, 125, 0.5F), NALOXONE(120, 400, 0.5F), ANALGESIC(240, 130, 14), MANNITOL(150, 150, 5),
    PARACETAMOL(220, 110, 14), KETAMINE(110, 95, 4), LIDOCAINE(90, 75, 4), DIAZEPAM(260, 95, 5), AMIODARONE(300, 90, 3),
    ATROPINE(100, 120, 2), HALOPERIDOL(320, 95, 8), ANTIHISTAMINE(260, 130, 12),
    AMPHETAMINE(420, 90, 10), PROPOFOL(45, 85, 1), MELATONIN(300, 260, 14), LABETALOL(300, 110, 4), NOREPINEPHRINE(70, 95, 0.5F), DEXAMETHASONE(700, 170, 6),
    /** What is left of a journey. While it lasts, another dose does little. */
    PSYCHEDELIC(700, 110, 5),
    // Against pain, and none of them an opioid.
    NAPROXEN(480, 115, 16), KETOROLAC(200, 95, 4), METAMIZOLE(230, 125, 5), GABAPENTIN(430, 125, 16), NITROUS_OXIDE(28, 105, 1), DEXMEDETOMIDINE(140, 95, 4), SUMATRIPTAN(180, 120, 8),
    SALBUTAMOL(160, 125, 1), ONDANSETRON(420, 160, 10), TRANEXAMIC_ACID(300, 130, 4), NITROGLYCERIN(50, 105, 1), FUROSEMIDE(240, 130, 4), LEVETIRACETAM(520, 170, 5), MODAFINIL(620, 130, 14),
    OSELTAMIVIR(700, 230, 14), ALBENDAZOLE(800, 200, 16), QUININE(700, 150, 12),
    // How well each works against the strains, in their order. They stay for half a day, because infections take days.
    AMOXICILLIN(560, 260, 16, 1, 0.15F, 0, 0.8F, 0, 0, 0), DOXYCYCLINE(900, 200, 20, 0.6F, 0.65F, 0.1F, 0.5F, 0.4F, 1, 0),
    CIPROFLOXACIN(600, 170, 16, 0.3F, 0.4F, 1, 0, 0, 0.8F, 0), CEFTRIAXONE(760, 210, 5, 1, 0.5F, 0.5F, 0.35F, 0, 0.9F, 0),
    VANCOMYCIN(700, 120, 5, 0.8F, 1, 0, 0.9F, 1, 0, 0), MEROPENEM(640, 170, 4, 1, 1, 1, 1, 0.15F, 1, 0), AMPHOTERICIN(800, 120, 6, 0, 0, 0, 0, 0, 0, 1);

    public static final Drug[] ALL = values();

    final float halfLifeSeconds;
    /** The level past which it does harm. */
    public final float limit;
    /** Seconds in which half of a dose arrives. Nothing is felt before that, and that is when people take more. */
    final float onset;
    @Nullable
    private final float[] spectrum;

    Drug(float halfLifeSeconds, float limit, float onset, float... spectrum) {
        this.halfLifeSeconds = halfLifeSeconds;
        this.limit = limit;
        this.onset = onset;
        this.spectrum = spectrum.length == 0 ? null : spectrum;
    }

    /** Seconds until half of it is gone, in a healthy body. */
    public float halfLife() {
        return halfLifeSeconds;
    }

    float onset() {
        return onset;
    }

    /** How fast the body gets used to it, 1 like an opioid, 0 not at all. */
    float habit() {
        return switch (this) {
            case PSYCHEDELIC -> 2;
            case OPIOID, DIAZEPAM, AMPHETAMINE -> 1;
            case KETAMINE, NITROUS_OXIDE, GABAPENTIN, DEXMEDETOMIDINE, PROPOFOL, MODAFINIL, NITROGLYCERIN, SALBUTAMOL, MELATONIN -> 0.5F;
            default -> 0;
        };
    }

    /** Whether a body that got used to it wants it back. */
    boolean craved() {
        return switch (this) {
            case OPIOID, DIAZEPAM, AMPHETAMINE, KETAMINE, NITROUS_OXIDE, GABAPENTIN, MODAFINIL -> true;
            default -> false;
        };
    }

    public boolean antibiotic() {
        return spectrum != null;
    }

    public float against(Strain strain) {
        return spectrum == null ? 0 : spectrum[strain.ordinal()];
    }

    public Component label() {
        return Component.translatable("drug.catastrophic." + name().toLowerCase(Locale.ROOT));
    }
}
