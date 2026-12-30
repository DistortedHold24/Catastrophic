package com.catastrophic.procedure;

import com.catastrophic.health.BodyPart;
import com.catastrophic.health.HealthState;
import com.catastrophic.health.Treatment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.util.Mth;

/**
 * The heart-lung machine. Turn the pipes until the blood runs from the vein through all four devices into the artery,
 * and open the clamp. Four dials, each of which moves two columns, bring the machine into balance. Then it takes over
 * from the heart, one stroke in each pause, while its columns shift and clots travel along the pipes. In the end the
 * devices are shut in the order in which the blood came, backwards. Nobody labels any of it.
 */
public final class PerfuseProcedure extends Procedure {
    public static final int COLUMNS = 7;
    public static final int ROWS = 4;
    public static final int CELL = 22;
    public static final int BOARD_X = 14;
    public static final int BOARD_Y = 12;
    public static final int COUNT = 4;
    public static final float KNOB_Y = 136;
    public static final float PAD_X = 206;
    public static final float PAD_Y = 136;
    public static final float PAD_R = 17;
    /** Half the height of the marks on a column. */
    public static final float BAND = 0.09F;
    public static final float HOLD_SECONDS = 3;
    /** Openings of a pipe. */
    public static final int UP = 1, RIGHT = 2, DOWN = 4, LEFT = 8;

    /** Dark blood is pushed, aired, warmed and cleared of bubbles, in whatever order the pipes make of it. */
    public enum Device { PUMP, LUNG, WARMER, TRAP }

    public enum Stage { LINES, BALANCE, TAKE_OVER, CLOSE }

    /** Travels along the pipes. */
    public static final class Clot {
        public float at;
    }

    public Stage stage = Stage.LINES;
    /** Openings of the pipe in each cell, row by row. */
    public final int[] pipes = new int[COLUMNS * ROWS];
    /** What is built into a cell, or null. Those do not turn. */
    public final Device[] devices = new Device[COLUMNS * ROWS];
    public int entry;
    public int exit;
    /** The cells the blood runs through, in order. Empty until the clamp is opened. */
    public List<Integer> route = List.of();
    /** How many cells the blood has filled, or negative while the clamp is shut. */
    public float front = -1;
    /** Whether the route ends in the artery. */
    private boolean complete;
    private int spills;

    public final float[] knobs = new float[COUNT];
    public final float[] columns = new float[COUNT];
    public final float[] wanted = new float[COUNT];
    public int grabbed = -1;
    /** Seconds the columns have been between their marks. */
    public float steady;
    /** What the machine does of the heart's work, 0 to 1. */
    public float share;
    /** Phase of the rhythm the machine follows: the beat at 0, the pause around 0.65. */
    public float phase;
    public final List<Clot> clots = new ArrayList<>();
    public final boolean[] shut = new boolean[COUNT];
    private final int[] main = {0, 1, 2, 3};
    private final int[] side = new int[COUNT];
    private final float[] rest = new float[COUNT];
    private final float[] load = new float[COUNT];
    private float untilClot = 1.5F;
    private boolean struck;
    private float strain;
    private float lost;

    PerfuseProcedure(Treatment treatment, BodyPart part, long seed, HealthState patient, float ease) {
        super(treatment, part, seed, patient, ease);
        stages(4);
        layPipes();
        shuffle(main);
        int turn = 1 + random.nextInt(COUNT - 1);
        for (int knob = 0; knob < COUNT; knob++) {
            side[knob] = main[(knob + turn) % COUNT];
            rest[knob] = 0.3F + random.nextFloat() * 0.4F;
            knobs[knob] = random.nextBoolean() ? random.nextFloat() * 0.2F : 0.8F + random.nextFloat() * 0.2F;
        }
        for (int column = 0; column < COUNT; column++) {
            wanted[column] = 0.3F + random.nextFloat() * 0.4F;
            load[column] = (random.nextBoolean() ? 1 : -1) * (0.12F + random.nextFloat() * 0.1F);
            columns[column] = pressure(column);
        }
    }

    private void shuffle(int[] values) {
        for (int i = values.length - 1; i > 0; i--) {
            int other = random.nextInt(i + 1), kept = values[i];
            values[i] = values[other];
            values[other] = kept;
        }
    }

    // --- Pipes ---

    /** Finds a long way across the board, builds the devices into its straight pieces and turns everything else at random. */
    private void layPipes() {
        List<Integer> way = List.of();
        for (int attempt = 0; attempt < 600 && way.isEmpty(); attempt++) way = wander();
        if (way.isEmpty()) way = snake();
        entry = way.get(0) / COLUMNS;
        exit = way.get(way.size() - 1) / COLUMNS;
        for (int i = 0; i < pipes.length; i++) pipes[i] = random.nextInt(3) == 0 ? LEFT | RIGHT : UP | RIGHT;
        List<Integer> straight = new ArrayList<>();
        for (int i = 0; i < way.size(); i++) {
            int in = i == 0 ? LEFT : towards(way.get(i), way.get(i - 1)), out = i == way.size() - 1 ? RIGHT : towards(way.get(i), way.get(i + 1));
            pipes[way.get(i)] = in | out;
            if (out == opposite(in)) straight.add(way.get(i));
        }
        int[] order = {0, 1, 2, 3};
        shuffle(order);
        for (int i = 0; i < COUNT; i++) devices[straight.get(i * (straight.size() - 1) / (COUNT - 1))] = Device.values()[order[i]];
        for (int i = 0; i < pipes.length; i++) if (devices[i] == null) for (int turns = random.nextInt(4); turns > 0; turns--) pipes[i] = turned(pipes[i]);
    }

    /** One try to walk from the left edge to the right one without crossing the own way. Empty if it led nowhere. */
    private List<Integer> wander() {
        List<Integer> way = new ArrayList<>();
        int at = random.nextInt(ROWS) * COLUMNS, goal = random.nextInt(ROWS) * COLUMNS + COLUMNS - 1;
        while (true) {
            way.add(at);
            if (at == goal) return way.size() >= 14 && straights(way) >= COUNT ? way : List.of();
            List<Integer> open = new ArrayList<>();
            for (int side = UP; side <= LEFT; side <<= 1) {
                int next = beyond(at, side);
                if (next >= 0 && !way.contains(next)) open.add(next);
            }
            if (open.isEmpty()) return List.of();
            at = open.get(random.nextInt(open.size()));
        }
    }

    private static List<Integer> snake() {
        List<Integer> way = new ArrayList<>();
        for (int x = 0; x < COLUMNS; x++) for (int y = 0; y < ROWS; y++) way.add((x % 2 == 0 ? y : ROWS - 1 - y) * COLUMNS + x);
        return way;
    }

    private static int straights(List<Integer> way) {
        int count = 0;
        for (int i = 1; i < way.size() - 1; i++) if (way.get(i) * 2 == way.get(i - 1) + way.get(i + 1)) count++;
        return count;
    }

    private static int opposite(int side) {
        return side >= DOWN ? side >> 2 : side << 2;
    }

    private static int turned(int pipe) {
        return (pipe << 1 | pipe >> 3) & 15;
    }

    /** The neighbour on this side, or -1 beyond the edge. */
    private static int beyond(int cell, int side) {
        int x = cell % COLUMNS + (side == RIGHT ? 1 : side == LEFT ? -1 : 0), y = cell / COLUMNS + (side == DOWN ? 1 : side == UP ? -1 : 0);
        return x < 0 || y < 0 || x >= COLUMNS || y >= ROWS ? -1 : y * COLUMNS + x;
    }

    private static int towards(int cell, int next) {
        return next == cell + 1 ? RIGHT : next == cell - 1 ? LEFT : next > cell ? DOWN : UP;
    }

    /** The cell under the hand, or -1. */
    public int cellAtHand() {
        if (!handIn(BOARD_X, BOARD_Y, COLUMNS * CELL, ROWS * CELL)) return -1;
        return (int) ((handY - BOARD_Y) / CELL) * COLUMNS + (int) ((handX - BOARD_X) / CELL);
    }

    public static float cellX(int cell) {
        return BOARD_X + (cell % COLUMNS + 0.5F) * CELL;
    }

    public static float cellY(int cell) {
        return BOARD_Y + (cell / COLUMNS + 0.5F) * CELL;
    }

    /** Follows the pipes from the vein until one of them does not go on. */
    private void open() {
        List<Integer> way = new ArrayList<>();
        int at = entry * COLUMNS, from = LEFT;
        complete = false;
        while (at >= 0 && (pipes[at] & from) != 0) {
            way.add(at);
            int out = pipes[at] & ~from;
            if (at == exit * COLUMNS + COLUMNS - 1 && out == RIGHT) complete = true;
            at = beyond(at, out);
            from = opposite(out);
        }
        route = way;
        front = 0;
        cue(Cue.CLAMPED);
    }

    private void arrive() {
        int passed = 0;
        for (int cell : route) if (devices[cell] != null) passed++;
        if (complete && passed == COUNT) {
            front = route.size();
            mark(0, 1 - spills * 0.25F);
            stage = Stage.BALANCE;
            cue(Cue.SEATED);
            return;
        }
        // Blood on the floor, or in the artery without having been through everything.
        spills++;
        harm = Math.min(1, harm + (complete ? 0.18F : 0.1F));
        int last = route.isEmpty() ? entry * COLUMNS : route.get(route.size() - 1);
        cue(Cue.BURST, cellX(last), cellY(last));
        front = -1;
        route = List.of();
    }

    // --- Balance ---

    public static float knobX(int knob) {
        return 32 + knob * 38;
    }

    /** How far a dial moves a column. */
    public float pull(int column, int knob) {
        return main[knob] == column ? 0.9F : side[knob] == column ? -0.45F : 0;
    }

    private float pressure(int column) {
        float at = wanted[column] + share * load[column] + 0.035F * Mth.sin(time * (0.5F + column * 0.17F) + column * 2);
        for (int knob = 0; knob < COUNT; knob++) at += pull(column, knob) * (knobs[knob] - rest[knob]);
        return Mth.clamp(at, 0, 1);
    }

    public boolean between(int column) {
        return Math.abs(columns[column] - wanted[column]) < eased(BAND);
    }

    public boolean balanced() {
        for (int column = 0; column < COUNT; column++) if (!between(column)) return false;
        return true;
    }

    public int knobAtHand() {
        for (int knob = 0; knob < COUNT; knob++) if (handDistance(knobX(knob), KNOB_Y) < 18) return knob;
        return -1;
    }

    public boolean running() {
        return stage == Stage.BALANCE || stage == Stage.TAKE_OVER;
    }

    /** The machine moves the blood, whatever the heart does. */
    @Override
    public boolean carries() {
        return stage != Stage.LINES;
    }

    /** The part of the beat in which the heart fills and a stroke does no harm. */
    public boolean pause() {
        return phase > 0.42F && phase < 0.88F;
    }

    @Override
    protected void tick() {
        // It follows a heart that beats, and leads one that does not.
        phase += Mth.clamp(patient.arrested || patient.fibrillation > 0 ? 50 : patient.heartRate, 45, 75) / 60 * STEP;
        if (phase >= 1) {
            phase -= 1;
            struck = false;
        }
        if (stage == Stage.LINES) {
            if (front >= 0 && (front += 16 * STEP) >= route.size()) arrive();
            return;
        }
        if (!running()) return;
        if (grabbed >= 0) knobs[grabbed] = Mth.clamp(knobs[grabbed] - speedY * STEP / 90, 0, 1);
        for (int column = 0; column < COUNT; column++) {
            columns[column] += (pressure(column) - columns[column]) * STEP * 3;
            if (columns[column] < 0.04F || columns[column] > 0.96F) {
                strain += STEP * 0.012F;
                harm = Math.min(1, harm + STEP * 0.008F);
            }
        }
        steady = balanced() ? steady + STEP : Math.max(0, steady - STEP);
        if (stage == Stage.BALANCE) {
            if (steady < HOLD_SECONDS) return;
            mark(1, 1 - strain);
            stage = Stage.TAKE_OVER;
            cue(Cue.READY);
            return;
        }
        if ((untilClot -= STEP) <= 0) {
            untilClot = eased(2.4F + random.nextFloat() * 1.8F);
            clots.add(new Clot());
        }
        for (Clot clot : clots) clot.at += 1.9F * STEP;
        if (clots.removeIf(clot -> clot.at >= route.size())) {
            lost += 0.15F;
            harm = Math.min(1, harm + 0.12F);
            cue(Cue.WRONG, cellX(route.get(route.size() - 1)), cellY(route.get(route.size() - 1)));
        }
        if (harm >= 0.95F) fail();
    }

    @Override
    protected void press() {
        int cell = cellAtHand();
        switch (stage) {
            case LINES -> {
                if (cell < 0 || front >= 0) return;
                if (devices[cell] == null) pipes[cell] = turned(pipes[cell]);
                cue(devices[cell] == null ? Cue.CLICK : Cue.JAMMED);
            }
            case CLOSE -> {
                if (cell < 0 || devices[cell] == null || shut[devices[cell].ordinal()]) return;
                close(cell);
            }
            default -> {
                grabbed = knobAtHand();
                if (grabbed >= 0) return;
                if (stage != Stage.TAKE_OVER) return;
                if (handDistance(PAD_X, PAD_Y) < PAD_R + 2) stroke();
                else catchClot();
            }
        }
    }

    @Override
    protected void release() {
        grabbed = -1;
    }

    @Override
    protected void pressSecond() {
        int cell = cellAtHand();
        if (stage != Stage.LINES || front >= 0 || cell < 0 || devices[cell] != null) return;
        for (int i = 0; i < 3; i++) pipes[cell] = turned(pipes[cell]);
        cue(Cue.CLICK);
    }

    @Override
    protected void scroll(int notches) {
        int knob = knobAtHand();
        if (!running() || knob < 0) return;
        knobs[knob] = Mth.clamp(knobs[knob] + notches * 0.025F, 0, 1);
        cue(Cue.CLICK);
    }

    @Override
    protected void confirm() {
        if (stage == Stage.LINES && front < 0) open();
    }

    private void stroke() {
        if (!pause() || struck) {
            // Against the heart.
            share = Math.max(0, share - 0.08F);
            harm = Math.min(1, harm + 0.05F);
            lost += 0.05F;
            cue(Cue.SURGE);
        } else if (!balanced()) {
            struck = true;
            cue(Cue.JAMMED);
        } else {
            struck = true;
            share += 0.1F;
            cue(Cue.PLACED);
            if (share < 0.99F) return;
            mark(2, 1 - lost);
            clots.clear();
            grabbed = -1;
            stage = Stage.CLOSE;
            cue(Cue.CAPTURED);
        }
    }

    private void catchClot() {
        for (Clot clot : clots) {
            int cell = route.get(Math.min(route.size() - 1, (int) clot.at));
            if (handDistance(cellX(cell), cellY(cell)) > eased(CELL * 0.75F)) continue;
            clots.remove(clot);
            cue(Cue.KNOCKED);
            return;
        }
    }

    private void close(int cell) {
        for (int i = route.size() - 1; i >= 0; i--) {
            Device device = devices[route.get(i)];
            if (device == null || shut[device.ordinal()]) continue;
            if (route.get(i) != cell) {
                harm = Math.min(1, harm + 0.12F);
                lost += 1;
                cue(Cue.WRONG);
                return;
            }
            shut[device.ordinal()] = true;
            cue(Cue.CLAMPED);
            if (Arrays.equals(shut, new boolean[] {true, true, true, true})) {
                mark(3, 1 - harm);
                finish(1 - harm, 1);
            }
            return;
        }
    }

    @Override
    public boolean committed() {
        return stage != Stage.LINES || spills > 0;
    }

    @Override
    public String objective() {
        return stage == Stage.TAKE_OVER && !balanced() ? "unbalanced" : stage.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    protected String stageName(int index) {
        return Stage.values()[index].name().toLowerCase(java.util.Locale.ROOT);
    }
}
