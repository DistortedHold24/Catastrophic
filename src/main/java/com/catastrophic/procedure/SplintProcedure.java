package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import java.util.Arrays;
import net.minecraft.util.Mth;

/**
 * Two padded boards that fill every hollow of a broken limb, picked from a rack of near misses. Then four straps, and
 * each one that is pulled tight loosens its neighbours.
 */
public final class SplintProcedure extends Procedure {
    public static final int CELLS = 6;
    public static final float CELL = 24;
    public static final float CX = W / 2F;
    public static final float LIMB_Y = 68;
    /** From the middle of the limb to the back of a seated board. */
    public static final float BOARD = 38;
    public static final int BOARDS = 6;
    public static final int STRAPS = 4;
    /** Pads and limb together fill this many levels. */
    public static final int FULL = 3;
    private static final int TIGHTEST = 9;

    /** How far the limb bulges per cell, above and below. */
    public final int[][] limb = new int[2][CELLS];
    /** How thick the padding of each board is per cell. */
    public final int[][] boards = new int[BOARDS][CELLS];
    /** The board on each side of the limb, or -1, and how far off centre it sits. */
    public final int[] seated = {-1, -1};
    public final float[] shift = new float[2];
    /** The board in the hand, or -1. */
    public int held = -1;
    public boolean fastening;
    public final int[] tension = new int[STRAPS];
    public final int[] wanted = new int[STRAPS];
    public int pulls;
    private int fewest;

    SplintProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        for (int[] side : limb) for (int i = 0; i < CELLS; i++) side[i] = random.nextInt(FULL + 1);
        for (int b = 0; b < BOARDS; b++) {
            do {
                for (int i = 0; i < CELLS; i++) boards[b][i] = FULL - limb[b % 2][i];
                if (b < 2) break;
                for (int change = 0; change < 2; change++) {
                    int i = random.nextInt(CELLS);
                    boards[b][i] = (boards[b][i] + 1 + random.nextInt(FULL)) % (FULL + 1);
                }
            } while (fitsAnywhere(boards[b]));
            if (random.nextBoolean()) flip(b);
        }
        for (int i = BOARDS - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] swap = boards[i];
            boards[i] = boards[j];
            boards[j] = swap;
        }
        int[] solution = new int[STRAPS];
        for (int i = 0; i < STRAPS; i++) {
            solution[i] = 2 + random.nextInt(2);
            fewest += solution[i];
        }
        for (int i = 0; i < STRAPS; i++) wanted[i] = 3 * solution[i] - (i > 0 ? solution[i - 1] : 0) - (i < STRAPS - 1 ? solution[i + 1] : 0);
        stages(3);
    }

    private boolean fitsAnywhere(int[] board) {
        for (int side = 0; side < 2; side++) {
            int straight = 0, turned = 0;
            for (int i = 0; i < CELLS; i++) {
                straight += Math.abs(board[i] + limb[side][i] - FULL);
                turned += Math.abs(board[CELLS - 1 - i] + limb[side][i] - FULL);
            }
            if (straight < 2 || turned < 2) return true;
        }
        return false;
    }

    public static float rackX(int board) {
        return 42 + board % 3 * 80;
    }

    public static float rackY(int board) {
        return 148 + board / 3 * 26;
    }

    /** The middle of the board on a side: 0 above, 1 below. */
    public static float slotY(int side) {
        return LIMB_Y + (side == 0 ? -BOARD : BOARD);
    }

    public static float strapX(int strap) {
        return CX + new float[] {-60, -26, 26, 60}[strap];
    }

    /** Gap (negative) or pressure (positive) between board and limb in one cell. */
    public int misfit(int side, int cell) {
        return boards[seated[side]][cell] + limb[side][cell] - FULL;
    }

    public int misfit(int side) {
        int total = 0;
        for (int i = 0; i < CELLS; i++) total += Math.abs(misfit(side, i));
        return total;
    }

    private void flip(int board) {
        int[] old = boards[board].clone();
        for (int i = 0; i < CELLS; i++) boards[board][i] = old[CELLS - 1 - i];
    }

    @Override
    protected void tick() {}

    @Override
    protected void press() {
        if (fastening) {
            pull(1);
            return;
        }
        for (int side = 0; side < 2; side++) {
            if (seated[side] >= 0 && Math.abs(handX - CX - shift[side]) < 76 && Math.abs(handY - slotY(side)) < 12) {
                held = seated[side];
                seated[side] = -1;
                cue(Cue.GRIPPED);
                return;
            }
        }
        for (int i = 0; i < BOARDS; i++) {
            if (seated[0] != i && seated[1] != i && Math.abs(handX - rackX(i)) < 38 && Math.abs(handY - rackY(i)) < 12) {
                held = i;
                cue(Cue.GRIPPED);
                return;
            }
        }
    }

    @Override
    protected void release() {
        if (held < 0) return;
        for (int side = 0; side < 2; side++) {
            if (Math.abs(handX - CX) > 28 || Math.abs(handY - slotY(side)) > 18) continue;
            seated[side] = held;
            shift[side] = handX - CX;
            int misfit = misfit(side);
            harm += Math.max(0, misfit - (easy() ? 1 : 0)) * 0.015F;
            cue(misfit > 0 ? Cue.WRONG : Cue.SEATED, CX, slotY(side));
            break;
        }
        held = -1;
        if (seated[0] >= 0 && seated[1] >= 0 && misfit(0) + misfit(1) <= (easy() ? 2 : 0)) fasten();
    }

    @Override
    protected void pressSecond() {
        if (fastening) pull(-1);
        else turnHeld();
    }

    @Override
    protected void scroll(int notches) {
        if (fastening) pull(notches > 0 ? 1 : -1);
        else turnHeld();
    }

    private void turnHeld() {
        if (held < 0) return;
        flip(held);
        cue(Cue.CLICK);
    }

    private void fasten() {
        for (int side = 0; side < 2; side++) mark(side, (1 - misfit(side) * 0.12F) * (1 - Math.abs(shift[side]) / 28 * 0.3F));
        fastening = true;
        cue(Cue.PLACED, CX, LIMB_Y);
    }

    /** The strap under the hand, or -1. */
    public int strapAtHand() {
        for (int i = 0; i < STRAPS; i++) if (Math.abs(handX - strapX(i)) < 13 && Math.abs(handY - LIMB_Y) < 46) return i;
        return -1;
    }

    private void pull(int notches) {
        int strap = strapAtHand();
        if (strap < 0) return;
        if (tension[strap] + 3 * notches > TIGHTEST) {
            harm += 0.05F;
            cue(Cue.TORN, strapX(strap), LIMB_Y);
            return;
        }
        tension[strap] += 3 * notches;
        if (strap > 0) tension[strap - 1] -= notches;
        if (strap < STRAPS - 1) tension[strap + 1] -= notches;
        if (++pulls > fewest + 4) harm += easy() ? 0 : 0.01F;
        cue(Cue.PULLED, strapX(strap), LIMB_Y);
        if (slack() <= (easy() ? 2 : 0)) end();
    }

    /** How far all straps together are from what they should be. */
    private int slack() {
        int total = 0;
        for (int i = 0; i < STRAPS; i++) total += Math.abs(tension[i] - wanted[i]);
        return total;
    }

    @Override
    protected void confirm() {
        if (fastening && pulls > 0) end();
        else if (!fastening && seated[0] >= 0 && seated[1] >= 0) fasten();
    }

    private void end() {
        mark(2, 1 - slack() / eased(12));
        finish(marks()[0] * 0.25F + marks()[1] * 0.25F + marks()[2] * 0.5F - harm, 1);
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String objective() {
        return fastening ? "fasten" : held >= 0 ? "seat" : "pick";
    }

    @Override
    protected String stageName(int stage) {
        return stage == 0 ? "upper" : stage == 1 ? "lower" : "straps";
    }

    /** For tests: the board that fills a side. */
    public int[] ideal(int side) {
        int[] ideal = new int[CELLS];
        for (int i = 0; i < CELLS; i++) ideal[i] = FULL - limb[side][i];
        return ideal;
    }

    public boolean matches(int board, int side) {
        return Arrays.equals(boards[board], ideal(side));
    }
}
