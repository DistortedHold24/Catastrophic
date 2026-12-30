package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Strain;
import com.catastrophic.health.Treatment;
import net.minecraft.util.Mth;

/** Rub a swab over the slide, bring the lens into focus while the slide wanders, and decide which of four creatures it is. */
public final class CultureProcedure extends Procedure {
    public static final float SLIDE_X = 34;
    public static final float SLIDE_Y = 62;
    /** Cells of the slide that want to be covered. */
    public static final int COLUMNS = 11;
    public static final int ROWS = 4;
    public static final float CELL = 16;
    public static final float LENS_X = 82;
    public static final float LENS_Y = 82;
    public static final float LENS = 66;
    public static final float KNOB_X = 82;
    public static final float KNOB_Y = 170;
    public static final float CARD_X = 164;
    public static final float CARD_W = 72;
    public static final float CARD_H = 40;

    public enum Stage { SMEAR, FOCUS, NAME }

    public Stage stage = Stage.SMEAR;
    public final boolean[] smeared = new boolean[COLUMNS * ROWS];
    /** Where the focus knob stands, 0 to 1. */
    public float focus = random.nextBoolean() ? 0.05F : 0.95F;
    /** Where the slide lies under the lens. */
    public float slideX;
    public float slideY;
    public final Strain strain;
    /** The cards from top to bottom. */
    public final Strain[] cards = Strain.LOOKS.clone();
    public int chosen = -1;
    private final float sharpAt = 0.25F + random.nextFloat() * 0.5F;
    private float sharpFor;
    private float inName;
    private boolean dragging;
    private float smearHarm;

    CultureProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(3);
        strain = patient.limb(part).strain.look;
        for (int i = cards.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            Strain swap = cards[i];
            cards[i] = cards[j];
            cards[j] = swap;
        }
    }

    public float cardY(int card) {
        return 10 + card * 44;
    }

    public float covered() {
        int count = 0;
        for (boolean cell : smeared) if (cell) count++;
        return count / (float) smeared.length;
    }

    /** 0 sharp, 1 nothing to see. The tube sinks by itself, so it has to be held. */
    public float blur() {
        return Mth.clamp((Math.abs(focus - sharpAt) - eased(0.02F)) * 4, 0, 1);
    }

    @Override
    protected void tick() {
        switch (stage) {
            case SMEAR -> {
                if (!holding) return;
                // Pressing on and racing over it breaks the cells.
                if (speedX * speedX + speedY * speedY > 520 * 520 * ease) {
                    harm = Math.min(0.6F, harm + STEP * 0.8F);
                    smearHarm = harm;
                }
                int column = Mth.floor((handX - SLIDE_X) / CELL), row = Mth.floor((handY - SLIDE_Y) / CELL);
                if (column < 0 || column >= COLUMNS || row < 0 || row >= ROWS) return;
                if (!smeared[row * COLUMNS + column]) cue(Cue.CAPTURED);
                smeared[row * COLUMNS + column] = true;
                if (covered() < 0.86F) return;
                mark(0, 1 - smearHarm);
                stage = Stage.FOCUS;
                letGo();
                cue(Cue.PLACED);
            }
            case FOCUS, NAME -> {
                look();
                if (stage == Stage.NAME) {
                    if (chosen < 0) return;
                    inName += STEP;
                    if (inName > 0.9F) finish(cards[chosen] == strain ? Math.max(0.55F, 1 - harm) : 0.1F, 1);
                } else {
                    sharpFor = blur() <= 0 ? sharpFor + STEP : 0;
                    if (sharpFor < 0.7F) return;
                    mark(1, 1 - Math.max(0, time - 25) / 40);
                    stage = Stage.NAME;
                    cue(Cue.READY);
                }
            }
        }
    }

    private void look() {
        focus = Mth.clamp(focus + (focus > sharpAt ? 0.006F : -0.006F) * STEP / ease, 0, 1);
        slideX += Mth.sin(time * 0.6F) * 3 * STEP;
        slideY += Mth.cos(time * 0.45F) * 3 * STEP;
        if (!holding) {
            dragging = false;
            return;
        }
        if (dragging) {
            slideX = Mth.clamp(slideX + speedX * STEP, -70, 70);
            slideY = Mth.clamp(slideY + speedY * STEP, -70, 70);
        } else if (Math.abs(handY - KNOB_Y) < 14 && Math.abs(handX - KNOB_X) < 76) {
            focus = Mth.clamp(focus + speedX * STEP / 170, 0, 1);
        }
    }

    @Override
    protected void press() {
        if (stage == Stage.SMEAR) return;
        dragging = handDistance(LENS_X, LENS_Y) < LENS;
        if (stage != Stage.NAME || chosen >= 0) return;
        for (int i = 0; i < cards.length; i++) {
            if (!handIn(CARD_X, cardY(i), CARD_W, CARD_H)) continue;
            chosen = i;
            boolean right = cards[i] == strain;
            mark(2, right ? 1 : 0);
            cue(right ? Cue.SEATED : Cue.WRONG);
            return;
        }
    }

    @Override
    protected void scroll(int notches) {
        if (stage == Stage.SMEAR) return;
        focus = Mth.clamp(focus + notches * 0.012F, 0, 1);
        cue(Cue.CLICK);
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        return stage.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    protected String stageName(int index) {
        return Stage.values()[index].name().toLowerCase(java.util.Locale.ROOT);
    }
}
