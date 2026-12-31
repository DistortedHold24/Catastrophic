package com.catastrophic.health;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * What is printed on the label of everything that goes into the body: how much at a time, in millilitres or pieces, and
 * how many minutes to leave before the next. A healthy body that keeps to it stays healthy.
 */
public record Dosage(float least, float most, float minutes, String unit) {
    @Nullable
    public static Dosage of(Treatment treatment) {
        return switch (treatment) {
            case OPIUM, EPINEPHRINE, ATROPINE, LIDOCAINE -> ml(1, 2, 4);
            case MORPHINE -> ml(0.5F, 1, 4);
            case KETAMINE -> ml(1, 2, 3);
            case HALOPERIDOL -> ml(1, 2, 6);
            case DIAZEPAM -> ml(1, 3, 6);
            case NALOXONE -> ml(1, 3, 2);
            case AMIODARONE -> ml(2, 3, 8);
            case STREPTOKINASE -> ml(1, 1.5F, 6);
            case PROCOAGULANT -> ml(1, 3, 8);
            case MANNITOL -> ml(2, 4, 5);
            case CEFTRIAXONE -> ml(2, 4, 14);
            case VANCOMYCIN -> ml(2, 3, 16);
            case MEROPENEM -> ml(2, 3, 12);
            case AMPHOTERICIN -> ml(2, 3, 16);
            case IMMUNOGLOBULIN -> ml(3, 5, 20);
            case DEXAMETHASONE -> ml(1, 3, 12);
            case FENTANYL -> ml(0.1F, 0.3F, 5);
            case PROPOFOL -> ml(0.5F, 1, 3);
            case LABETALOL -> ml(1, 2, 6);
            case NOREPINEPHRINE -> ml(0.5F, 1.5F, 2);
            case CODEINE, ASPIRIN -> new Dosage(1, 1, 5, "tablet");
            case MELATONIN -> new Dosage(1, 2, 8, "tablet");
            case AMPHETAMINE -> new Dosage(1, 1, 12, "tablet");
            case OSELTAMIVIR, ALBENDAZOLE -> new Dosage(1, 1, 8, "tablet");
            case QUININE -> new Dosage(1, 1, 12, "tablet");
            case NAPROXEN -> new Dosage(1, 1, 9, "tablet");
            case GABAPENTIN -> new Dosage(1, 1, 7, "tablet");
            case SUMATRIPTAN -> new Dosage(1, 1, 6, "tablet");
            case ONDANSETRON -> new Dosage(1, 1, 6, "tablet");
            case NITROGLYCERIN -> new Dosage(1, 1, 2, "tablet");
            case MODAFINIL -> new Dosage(1, 1, 12, "tablet");
            case SALBUTAMOL -> new Dosage(1, 2, 4, "breath");
            case NITROUS_OXIDE -> new Dosage(1, 1, 1, "breath");
            case KETOROLAC -> ml(1, 2, 6);
            case METAMIZOLE -> ml(1, 3, 6);
            case DEXMEDETOMIDINE -> ml(0.5F, 1.5F, 5);
            case TRANEXAMIC_ACID -> ml(1, 3, 7);
            case FUROSEMIDE -> ml(1, 2, 6);
            case LEVETIRACETAM -> ml(2, 4, 10);
            case LIDOCAINE_PATCH -> new Dosage(1, 1, 5, "patch");
            case REHYDRATION_SALTS -> new Dosage(1, 1, 2, "bag");
            case PSILOCYBIN, LYSERGIDE, MESCALINE, DIMETHYLTRYPTAMINE, SALVINORIN, AYAHUASCA, IBOGAINE, DRAGONFLY, YOPO -> new Dosage(1, 1, 20, "piece");
            case IBUPROFEN, PARACETAMOL -> new Dosage(1, 1, 5, "tablet");
            case ANTIHISTAMINE -> new Dosage(1, 1, 6, "tablet");
            case CAFFEINE -> new Dosage(1, 2, 5, "tablet");
            case AMOXICILLIN -> new Dosage(1, 1, 6, "tablet");
            case CIPROFLOXACIN -> new Dosage(1, 1, 8, "tablet");
            case DOXYCYCLINE -> new Dosage(1, 1, 12, "tablet");
            case CHARCOAL -> new Dosage(1, 2, 2, "spoon");
            case GLUCOSE -> new Dosage(1, 3, 1, "tablet");
            case SUPPLEMENTS -> new Dosage(1, 1, 10, "tablet");
            case CHAMOMILE_TEA -> new Dosage(1, 2, 5, "cup");
            case MEADOWSWEET_TEA -> new Dosage(1, 1, 5, "cup");
            case THYME_SYRUP -> new Dosage(1, 2, 3, "spoon");
            case SALINE -> new Dosage(1, 1, 5, "bag");
            case BLOOD_BAG -> new Dosage(1, 1, 3, "bag");
            default -> null;
        };
    }

    private static Dosage ml(float least, float most, float minutes) {
        return new Dosage(least, most, minutes, "ml");
    }

    public Component text() {
        String amount = least == most ? number(least) : number(least) + "\u2013" + number(most);
        return Component.translatable("dosage.catastrophic." + unit, amount, number(minutes));
    }

    private static String number(float value) {
        return value == (int) value ? Integer.toString((int) value) : String.format(Locale.ROOT, "%.1f", value);
    }
}
