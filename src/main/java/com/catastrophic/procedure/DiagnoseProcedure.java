package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Illness;
import com.catastrophic.health.LimbState;
import com.catastrophic.health.Strain;
import com.catastrophic.health.Treatment;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * One sample on a laboratory console that was never meant for one person. Balance the centrifuge, draw the line of
 * calibration and read the sample from it, count what grew and work out how much there was, run a gel and find the
 * patterns that are hidden in it. All the while the console heats the sample, and not every button on it is a friend.
 */
public final class DiagnoseProcedure extends Procedure {
    public static final float SCREEN_X = 8;
    public static final float SCREEN_Y = 8;
    public static final float SCREEN_W = 164;
    public static final float SCREEN_H = 126;
    public static final float KEYS_X = 181;
    public static final float KEYS_Y = 73.5F;
    public static final float KEY_W = 14;
    public static final float KEY_H = 15;
    /** From left to right and top to bottom: digits where every calculator has them, everything else in the last column. */
    public static final String KEYS = "789C456<123E-0.=";
    public static final float BUTTONS_X = 7;
    public static final float BUTTONS_Y = 141;
    public static final float BUTTON_W = 58;
    public static final float BUTTON_H = 22;

    public static final int TUBES = 6;
    public static final float ROTOR_X = 56;
    public static final float ROTOR_Y = 70;
    public static final float GRAPH_X = 34;
    public static final float GRAPH_Y = 18;
    public static final float GRAPH_W = 130;
    public static final float GRAPH_H = 96;
    /** Highest absorbance and concentration on the axes. */
    public static final float GRAPH_A = 1.2F;
    public static final float GRAPH_C = 10;
    public static final float DISH_X = 62;
    public static final float DISH_Y = 71;
    public static final float DISH = 50;
    public static final int RUNGS = 24;
    public static final float GEL_Y = 20;
    public static final float RUNG = 4.25F;
    public static final float REFS_X = 104;
    public static final float REFS_Y = 26;
    public static final float REF_W = 21;
    public static final float REF_H = 17;
    /** Where the front has to be stopped, as a share of the gel, and how far it may be off. */
    public static final float FRONT = 0.86F;

    /** Rungs of every germ as bits. No three of them together contain a fourth, or a mixture could be read in two ways. */
    private static final int[] BANDS = {0x801288, 0x9015, 0x20928, 0x900a04, 0x291400, 0x92240, 0x4a22, 0x2a0012, 0x48482, 0x4a8008, 0x104409, 0x822480, 0x442880, 0x850090, 0x802a1};
    public static final int GERMS = BANDS.length;

    public enum Stage { SPIN, LINE, COUNT, GEL }

    /** VENT cools, FLUSH cleans, VOLTAGE drives the gel, RUN goes on. The others only wait for somebody who tries them. */
    public enum Button { VENT, FLUSH, VOLTAGE, RUN, DEGAUSS, BYPASS, STERILIZE, PURGE }

    /** Something that lives in this patient. @param illness null for what lives in a wound */
    private record Germ(int index, @javax.annotation.Nullable Illness illness, Strain strain, BodyPart part, float amount) {}

    public Stage stage = Stage.SPIN;
    /** 0 cold, 1 where the sample begins to cook. */
    public float heat = 0.4F;
    /** Leftovers of the stage before. They show up as things that are not there. */
    public boolean dirty;
    public boolean bypass;
    /** The cover over the purge button. */
    public boolean guardOpen;
    public String entry = "";
    /** Seconds since the last refusal, for the lamp. */
    public float refused = 9;
    public boolean ruined;

    public final int[] tubes = new int[TUBES];
    public final boolean[] loaded = new boolean[TUBES];
    /** Grams with its tube, and what every tube weighs empty. */
    public final float sampleMass;
    public final float tare;
    /** Seconds the rotor has been running, 0 when it stands. */
    public float spinning;

    public final float[] standards = new float[5];
    /** The drawn line at both ends of the graph. */
    public float left = 0.6F;
    public float right = 0.6F;
    public final float absorbance;
    private final float slope;
    private final float offset;
    private int dragged;

    /** Place of each colony, x and y in turn. The last ones are bubbles. */
    public final float[] colonies;
    public final int count;
    public final int dilution;

    /** Where the front of the gel is, 0 to 1. */
    public float front;
    public boolean fixed;
    public boolean live;
    /** Which germ stands behind each number on the reference list. */
    public final int[] references = new int[GERMS];
    public int shown;
    public final boolean[] marked = new boolean[GERMS];
    private final List<Germ> germs = new ArrayList<>();
    private boolean correct;

    DiagnoseProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(4);
        for (Illness each : Illness.ALL) if (patient.illness(each) > 0) germs.add(new Germ(Strain.ALL.length + each.ordinal(), each, null, null, patient.illness(each)));
        for (BodyPart each : BodyPart.ALL) {
            LimbState limb = patient.limb(each);
            if (limb.severed || limb.infection <= 0 || germs.stream().anyMatch(germ -> germ.strain == limb.strain)) continue;
            germs.add(new Germ(limb.strain.ordinal(), null, limb.strain, each, limb.infection));
        }
        germs.sort(Comparator.comparingDouble(germ -> -germ.amount));
        while (germs.size() > 3) germs.remove(3);

        tare = 1 + random.nextInt(3) * 0.5F;
        for (int i = 0; i < TUBES; i++) tubes[i] = 2 + i * 2 + random.nextInt(2);
        int first = random.nextInt(TUBES), second = (first + 1 + random.nextInt(TUBES - 1)) % TUBES, third = random.nextInt(TUBES);
        boolean three = third != first && third != second;
        sampleMass = tubes[first] + tubes[second] + (three ? tubes[third] : 0) + tare * (three ? 3 : 2);
        for (int i = TUBES - 1; i > 0; i--) swap(tubes, i, random.nextInt(i + 1));

        slope = 0.05F + random.nextFloat() * 0.04F;
        offset = 0.04F + random.nextFloat() * 0.16F;
        for (int i = 0; i < standards.length; i++) standards[i] = offset + slope * (1 + i * 2) + (random.nextFloat() - 0.5F) * 0.03F;
        absorbance = offset + slope * (2 + random.nextFloat() * 6);

        count = 11 + random.nextInt(14);
        dilution = 2 + random.nextInt(5);
        colonies = new float[(count + 3 + random.nextInt(4)) * 2];
        for (int i = 0; i < colonies.length; i += 2) {
            for (int tries = 0; tries < 40; tries++) {
                float angle = random.nextFloat() * Mth.TWO_PI, far = Mth.sqrt(random.nextFloat()) * (DISH - 8);
                colonies[i] = DISH_X + Mth.cos(angle) * far;
                colonies[i + 1] = DISH_Y + Mth.sin(angle) * far;
                boolean free = true;
                for (int k = 0; k < i && free; k += 2) free = Mth.square(colonies[k] - colonies[i]) + Mth.square(colonies[k + 1] - colonies[i + 1]) > 64;
                if (free) break;
            }
        }
        for (int i = 0; i < GERMS; i++) references[i] = i;
        for (int i = GERMS - 1; i > 0; i--) swap(references, i, random.nextInt(i + 1));
    }

    private static void swap(int[] list, int a, int b) {
        int old = list[a];
        list[a] = list[b];
        list[b] = old;
    }

    // --- What the screen may see ---

    /** Rungs of a reference, or of the sample for -1. Every lane also has the two bands of the patient. */
    public int bands(int reference) {
        int bands = 1 | 1 << RUNGS - 1;
        if (reference >= 0) return bands | BANDS[references[reference]];
        for (Germ germ : germs) bands |= BANDS[germ.index];
        return bands;
    }

    /** How well the drawn line fits what was measured, 1 being perfect. */
    public float fit() {
        float mean = 0, off = 0, spread = 0;
        for (float each : standards) mean += each / standards.length;
        for (int i = 0; i < standards.length; i++) {
            off += Mth.square(standards[i] - Mth.lerp((1 + i * 2) / GRAPH_C, left, right));
            spread += Mth.square(standards[i] - mean);
        }
        return Math.max(0, 1 - off / spread);
    }

    public static float tubeX(int tube) {
        return 122 + tube % 2 * 28;
    }

    public static float tubeY(int tube) {
        return 34 + tube / 2 * 32;
    }

    /** What the hand is on, or -1. */
    public int keyAtHand() {
        return handIn(KEYS_X, KEYS_Y, 4 * KEY_W, 4 * KEY_H) ? (int) ((handX - KEYS_X) / KEY_W) + 4 * (int) ((handY - KEYS_Y) / KEY_H) : -1;
    }

    public int buttonAtHand() {
        return handIn(BUTTONS_X, BUTTONS_Y, 4 * BUTTON_W, 2 * BUTTON_H) ? (int) ((handX - BUTTONS_X) / BUTTON_W) + 4 * (int) ((handY - BUTTONS_Y) / BUTTON_H) : -1;
    }

    public int tubeAtHand() {
        if (stage == Stage.SPIN && spinning <= 0) for (int i = 0; i < TUBES; i++) if (Math.abs(handX - tubeX(i)) < 11 && Math.abs(handY - tubeY(i)) < 14) return i;
        return -1;
    }

    public int referenceAtHand() {
        if (stage != Stage.GEL || !fixed || !handIn(REFS_X, REFS_Y, 3 * REF_W, 5 * REF_H)) return -1;
        return (int) ((handX - REFS_X) / REF_W) + 3 * (int) ((handY - REFS_Y) / REF_H);
    }

    public boolean pushing(Button button) {
        return holding && buttonAtHand() == button.ordinal();
    }

    // --- The work ---

    @Override
    protected void tick() {
        refused += STEP;
        boolean venting = pushing(Button.VENT);
        live = stage == Stage.GEL && !fixed && pushing(Button.VOLTAGE);
        heat += STEP * ((bypass ? 4 : 1) / (70 * ease) + (live ? 0.07F : 0) - (venting ? 0.35F : 0));
        if (heat > 1) spoil(STEP * 0.2F);
        if (heat < 0 && venting) spoil(STEP * 0.25F); // Ice crystals tear cells apart.
        heat = Mth.clamp(heat, 0, 1.15F);
        if (done()) return;
        switch (stage) {
            case SPIN -> spin();
            case LINE -> {
                if (dragged == 0 || !holding) return;
                float value = Mth.clamp((GRAPH_Y + GRAPH_H - handY) / GRAPH_H, 0, 1) * GRAPH_A;
                if (dragged < 0) left = value;
                else right = value;
            }
            case GEL -> {
                if (!live) return;
                front += STEP / 7;
                if (front < 1) return;
                front = 0; // Everything has run out at the bottom.
                spoil(0.22F);
                refuse();
                letGo();
            }
            default -> {}
        }
    }

    private void spin() {
        if (spinning <= 0) return;
        spinning += STEP;
        float off = Math.abs(counterweight() - sampleMass);
        if (off > 0.01F && spinning > 0.9F) {
            spinning = 0;
            cue(Cue.JAMMED, ROTOR_X, ROTOR_Y);
            refuse();
            spoil(Math.min(0.5F, 0.08F + off * 0.05F) / ease);
        } else if (spinning > 2.6F) {
            pass();
        }
    }

    private boolean allFound() {
        for (int i = 0; i < GERMS; i++) {
            int germ = references[i];
            if (marked[i] != germs.stream().anyMatch(each -> each.index == germ)) return false;
        }
        return true;
    }

    /** Grams on the other side of the rotor. */
    private float counterweight() {
        float mass = 0;
        for (int i = 0; i < TUBES; i++) if (loaded[i]) mass += tubes[i] + tare;
        return mass;
    }

    /** Harm to the sample. Nobody else feels it. */
    private void spoil(float amount) {
        harm = Math.min(1, harm + amount);
        if (harm < 1 || done()) return;
        ruined = true;
        cue(Cue.BURST);
        finish(0, 1);
    }

    private void refuse() {
        refused = 0;
        entry = "";
        cue(Cue.WRONG);
    }

    private void pass() {
        mark(stage.ordinal(), 1 - harm);
        cue(Cue.READY);
        entry = "";
        letGo();
        stage = Stage.values()[stage.ordinal() + 1];
        dirty = true;
    }

    /** What was typed as a number. Nonsense is no number. */
    private float entered() {
        try {
            int e = entry.indexOf('E');
            float mantissa = Float.parseFloat(e < 0 ? entry : entry.substring(0, e));
            return e < 0 ? mantissa : mantissa * power(Integer.parseInt(entry.substring(e + 1)));
        } catch (NumberFormatException nonsense) {
            return Float.NaN;
        }
    }

    private static float power(int exponent) {
        float value = 1;
        for (int i = 0; i < Math.min(20, exponent); i++) value *= 10;
        return value;
    }

    private void run() {
        if (stage == Stage.SPIN) {
            if (spinning > 0) return;
            spinning = STEP;
            cue(Cue.CHARGING, ROTOR_X, ROTOR_Y);
            return;
        }
        boolean good = !dirty && switch (stage) {
            case LINE -> Math.abs(left - offset) < eased(0.07F) && Math.abs(right - offset - slope * GRAPH_C) < eased(0.07F)
                    && Math.abs(entered() - (absorbance - offset) / slope) < eased(0.5F);
            case COUNT -> Math.abs(entered() / (count * power(dilution + 1)) - 1) < eased(0.07F);
            default -> fixed;
        };
        if (!good) {
            refuse();
            spoil(0.14F / ease);
        } else if (stage == Stage.GEL) {
            correct = allFound();
            mark(3, correct ? 1 - harm : 0);
            cue(correct ? Cue.SEATED : Cue.WRONG);
            finish(correct ? Math.max(0.5F, 1 - harm * 0.6F) : 0.2F, 1);
        } else {
            pass();
        }
    }

    @Override
    protected void press() {
        int key = keyAtHand(), button = buttonAtHand(), tube = tubeAtHand(), reference = referenceAtHand();
        if (key >= 0) {
            type(KEYS.charAt(key));
        } else if (button >= 0) {
            push(Button.values()[button]);
        } else if (tube >= 0) {
            loaded[tube] = !loaded[tube];
            cue(loaded[tube] ? Cue.PLACED : Cue.PULLED);
        } else if (reference >= 0) {
            if (shown == reference) marked[reference] = !marked[reference];
            shown = reference;
            cue(Cue.CLICK);
        } else if (stage == Stage.LINE && handIn(GRAPH_X - 4, GRAPH_Y - 4, GRAPH_W + 8, GRAPH_H + 8)) {
            dragged = handX < GRAPH_X + GRAPH_W / 2 ? -1 : 1;
        }
    }

    @Override
    protected void release() {
        dragged = 0;
        if (stage == Stage.GEL && !fixed && Math.abs(front - FRONT) < eased(0.06F)) {
            fixed = true;
            cue(Cue.CAPTURED);
        }
    }

    @Override
    protected void scroll(int notches) {
        if (stage != Stage.GEL || !fixed) return;
        shown = Math.floorMod(shown - Integer.signum(notches), GERMS);
        cue(Cue.CLICK);
    }

    @Override
    protected void confirm() {
        run();
    }

    private void type(char key) {
        cue(Cue.CLICK);
        switch (key) {
            case '=' -> run();
            case 'C' -> entry = "";
            case '<' -> entry = entry.isEmpty() ? "" : entry.substring(0, entry.length() - 1);
            default -> {
                if (entry.length() < 7) entry += key;
            }
        }
    }

    private void push(Button button) {
        cue(Cue.MODE);
        switch (button) {
            case FLUSH -> {
                if (!dirty) spoil(0.06F); // There is only the sample left to wash away.
                dirty = false;
                cue(Cue.BUBBLE);
            }
            case VOLTAGE -> {
                if (stage == Stage.GEL && !fixed) cue(Cue.SURGE);
                else refuse();
            }
            case RUN -> run();
            case DEGAUSS -> {
                entry = "";
                left = right = 0.6F;
                java.util.Arrays.fill(loaded, false);
                java.util.Arrays.fill(marked, false);
                cue(Cue.SURGE);
            }
            case BYPASS -> bypass = !bypass;
            case STERILIZE -> {
                heat = Math.min(1.15F, heat + 0.4F);
                spoil(0.25F);
                refuse();
            }
            case PURGE -> {
                if (guardOpen) spoil(1);
                guardOpen = true;
            }
            default -> {}
        }
    }

    // --- Outcome ---

    @Override
    public List<Component> findings(boolean self) {
        if (ruined) return List.of(Component.translatable("finding.catastrophic.ruined"));
        if (!done() || !correct) return List.of(Component.translatable("finding.catastrophic.inconclusive"));
        if (germs.isEmpty()) return List.of(Component.translatable("finding.catastrophic.sterile"));
        List<Component> lines = new ArrayList<>();
        for (Germ germ : germs) {
            lines.add(germ.illness != null ? Component.translatable("finding.catastrophic.germ", germ.illness.label(), germ.illness.kind.label(), Math.round(germ.amount))
                    : Component.translatable("finding.catastrophic.wound", germ.part.label(), germ.strain.label(), Math.round(germ.amount)));
        }
        lines.add(Component.translatable("finding.catastrophic.reading", String.format(Locale.ROOT, "%.1f", count / 10F), dilution + 2, String.format(Locale.ROOT, "%.1f", (absorbance - offset) / slope)));
        return lines;
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        if (dirty) return "flush";
        return stage == Stage.GEL && fixed ? "match" : stage.name().toLowerCase(Locale.ROOT);
    }

    @Override
    protected String stageName(int index) {
        return Stage.values()[index].name().toLowerCase(Locale.ROOT);
    }
}
