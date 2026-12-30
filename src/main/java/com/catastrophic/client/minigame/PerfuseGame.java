package com.catastrophic.client.minigame;

import com.catastrophic.ModSounds;
import com.catastrophic.client.ClientEvents;
import com.catastrophic.client.Draw;
import com.catastrophic.procedure.PerfuseProcedure;
import com.catastrophic.procedure.PerfuseProcedure.Device;
import com.catastrophic.procedure.PerfuseProcedure.Stage;
import com.catastrophic.procedure.Procedure;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** A board of glass pipes, four columns of fluid, four dials without names, a rubber pad and the rhythm under it all. */
final class PerfuseGame extends Workspace<PerfuseProcedure> {
    private static final int CELL = PerfuseProcedure.CELL;
    private static final int DARK = 0xFF7A1C34;
    private static final int BRIGHT = 0xFFE23A3C;
    private static final float COLUMN_TOP = 14;
    private static final float COLUMN_H = 84;

    private float flash;
    private float press;
    private float turn;

    PerfuseGame(PerfuseProcedure procedure, Setting setting) {
        super(procedure, setting);
    }

    private static float columnX(int column) {
        return 183 + column * 14;
    }

    @Override
    protected void draw(GuiGraphics g, float seconds) {
        flash = Math.max(0, flash - seconds * 3);
        press = Math.max(0, press - seconds * 6);
        if (p.stage != Stage.LINES && !p.shut[Device.PUMP.ordinal()]) turn += seconds * (1.5F + 5 * p.share);
        Props.scene(g, "perfuse");
        board(g);
        columns(g);
        for (int knob = 0; knob < PerfuseProcedure.COUNT; knob++) {
            float x = PerfuseProcedure.knobX(knob);
            if (p.running() && (p.grabbed == knob || p.grabbed < 0 && p.knobAtHand() == knob)) {
                Draw.arc(g, x, PerfuseProcedure.KNOB_Y, 18, 1, 0, Mth.TWO_PI, p.grabbed == knob ? Cmi.AMBER : Cmi.GREEN);
            }
            Props.sprite(g, "knob", x, PerfuseProcedure.KNOB_Y, (-135 + 270 * p.knobs[knob]) * Mth.DEG_TO_RAD, 1, p.running() ? Props.WHITE : 0xFF9A9A9A);
        }
        Props.sprite(g, press > 0.3F ? "pad_down" : "pad_up", PerfuseProcedure.PAD_X, PerfuseProcedure.PAD_Y, 0, 1, p.stage == Stage.TAKE_OVER ? Props.WHITE : 0xFF8A8A8A);
        rhythm(g);
        if (flash > 0) Draw.rect(g, 0, 0, W, H, Draw.alpha(0xFFE2503F, flash * 0.28F));
        drawSpecks(g, seconds);
    }

    private void board(GuiGraphics g) {
        for (int cell = 0; cell < p.pipes.length; cell++) Props.sprite(g, "pipe_" + p.pipes[cell], PerfuseProcedure.cellX(cell), PerfuseProcedure.cellY(cell));
        boolean aired = false;
        float left = PerfuseProcedure.BOARD_X, right = left + PerfuseProcedure.COLUMNS * CELL;
        // Vein and artery look the same from outside. The colour tells them apart.
        Draw.rect(g, left - 8, PerfuseProcedure.BOARD_Y + (p.entry + 0.5F) * CELL - 2, 8, 4, DARK);
        for (int i = 0; i < p.route.size() && i < p.front; i++) {
            int cell = p.route.get(i);
            Props.sprite(g, "flow_" + p.pipes[cell], PerfuseProcedure.cellX(cell), PerfuseProcedure.cellY(cell), 0, 1, aired ? BRIGHT : DARK);
            aired |= p.devices[cell] == Device.LUNG;
        }
        boolean through = p.stage != Stage.LINES;
        Draw.rect(g, right, PerfuseProcedure.BOARD_Y + (p.exit + 0.5F) * CELL - 2, 8, 4, through ? BRIGHT : 0xFF2A1218);
        Draw.Pixels q = Draw.pixels(g);
        if (through) for (int i = 0; i < p.route.size(); i++) { // Light on what moves.
            float along = (time * 3 + i * 0.37F) % 1;
            if (p.shut[Device.PUMP.ordinal()] || p.devices[p.route.get(i)] != null) continue;
            float[] at = place(i + along);
            q.add(at[0] - 1, at[1] - 1, 2, 1, 0x70FFD8D0);
        }
        q.end();
        for (int cell = 0; cell < p.devices.length; cell++) if (p.devices[cell] != null) device(g, p.devices[cell], PerfuseProcedure.cellX(cell), PerfuseProcedure.cellY(cell));
        for (PerfuseProcedure.Clot clot : p.clots) {
            float[] at = place(clot.at);
            int wobble = calm() ? 0 : Math.round(Mth.sin(time * 9 + clot.at));
            Draw.disc(g, at[0], at[1], 5, 4 + wobble, 0xFF14060A, 0xFF14060A);
            Draw.disc(g, at[0], at[1], 4, 3 + wobble, 0xFF3C0C18, 0xFF3C0C18);
            Draw.rect(g, at[0] - 2, at[1] - 2, 2, 1, 0xFF8A3444);
        }
        int cell = p.cellAtHand();
        if (cell >= 0 && target()) {
            float x = PerfuseProcedure.cellX(cell) - CELL / 2F, y = PerfuseProcedure.cellY(cell) - CELL / 2F;
            Draw.Pixels edge = Draw.pixels(g);
            for (int i = 0; i < 4; i++) {
                float cx = i % 2 == 0 ? x : x + CELL - 5, cy = i < 2 ? y : y + CELL - 1;
                edge.add(cx, cy, 5, 1, Cmi.TEXT);
                edge.add(i % 2 == 0 ? x : x + CELL - 1, i < 2 ? y : y + CELL - 5, 1, 5, Cmi.TEXT);
            }
            edge.end();
        }
    }

    /** Where something is that has passed this many cells: on the bow of a bent pipe, not across it. */
    private float[] place(float at) {
        int i = Mth.clamp((int) at, 0, p.route.size() - 1);
        float t = at - i, x = PerfuseProcedure.cellX(p.route.get(i)), y = PerfuseProcedure.cellY(p.route.get(i)), half = CELL / 2F;
        int before = i == 0 ? p.route.get(0) - 1 : p.route.get(i - 1), after = i == p.route.size() - 1 ? p.route.get(i) + 1 : p.route.get(i + 1), here = p.route.get(i);
        float inX = side(before - here), inY = rise(before - here), outX = side(after - here), outY = rise(after - here);
        float a = (1 - t) * (1 - t), b = t * t;
        return new float[] {x + half * (inX * a + outX * b), y + half * (inY * a + outY * b)};
    }

    private static float side(int step) {
        return step == 1 ? 1 : step == -1 ? -1 : 0;
    }

    private static float rise(int step) {
        return step > 1 ? 1 : step < -1 ? -1 : 0;
    }

    private void device(GuiGraphics g, Device device, float x, float y) {
        boolean shut = p.shut[device.ordinal()];
        Props.sprite(g, "device_" + device.name().toLowerCase(Locale.ROOT), x, y, 0, 1, shut ? 0xFF6A6A6A : Props.WHITE);
        if (device == Device.PUMP) {
            Draw.Pixels q = Draw.pixels(g);
            for (int i = 0; i < 3; i++) {
                float a = turn + i * Mth.TWO_PI / 3, rx = x + Mth.cos(a) * 4, ry = y + Mth.sin(a) * 4;
                q.add(rx - 1, ry - 1, 3, 3, shut ? 0xFF4A4E54 : 0xFFC5CFD5);
                q.add(rx, ry, 2, 2, shut ? 0xFF383B42 : 0xFF747D8D);
            }
            q.end();
        }
        if (shut) {
            Draw.line(g, x - 6, y - 6, x + 6, y + 6, 2, Cmi.RED);
            Draw.line(g, x + 6, y - 6, x - 6, y + 6, 2, Cmi.RED);
        }
    }

    private void columns(GuiGraphics g) {
        int[] colors = {0xFFB0443C, 0xFF5C9CB8, 0xFFD08C3C, 0xFF8A74B4};
        Draw.Pixels q = Draw.pixels(g);
        for (int i = 0; i < PerfuseProcedure.COUNT; i++) {
            float x = columnX(i), bottom = COLUMN_TOP + COLUMN_H, value = p.stage == Stage.LINES ? 0.02F : p.stage == Stage.CLOSE ? 0.3F : p.columns[i];
            float h = Math.max(2, Math.round(COLUMN_H * value));
            boolean good = p.running() && p.between(i);
            q.add(x, bottom - h, 8, h, colors[i], Draw.mix(colors[i], 0xFF000000, 0.35F));
            q.add(x + 1, bottom - h + 1, 1, h - 2, Draw.mix(colors[i], 0xFFFFFFFF, 0.45F));
            q.add(x + 6, bottom - h, 2, h, Draw.mix(colors[i], 0xFF000000, 0.45F));
            q.add(x, bottom - h, 8, 1, Draw.mix(colors[i], 0xFFFFFFFF, 0.6F));
            for (int tick = 1; tick < 12; tick++) q.add(x + 5, COLUMN_TOP + tick * COLUMN_H / 12, 3, 1, 0x60E6E3D8);
            if (p.running()) {
                float middle = bottom - COLUMN_H * p.wanted[i], half = COLUMN_H * PerfuseProcedure.BAND * p.ease;
                for (int side = -1; side <= 1; side += 2) {
                    q.add(x - 1, middle + side * half, 10, 1, good ? Cmi.GREEN : Cmi.AMBER);
                    q.add(side < 0 ? x - 1 : x + 8, middle - half, 1, half * 2, good ? Cmi.GREEN : Cmi.AMBER);
                }
            }
            q.add(x + 2, 105, 4, 3, good ? Cmi.GREEN : p.running() ? 0xFF6A3A22 : 0xFF20282B);
        }
        q.end();
    }

    /** Paper that runs from right to left under a pen. What is under the pen happens now. */
    private void rhythm(GuiGraphics g) {
        int count = 216;
        float pen = 150;
        float[] xs = new float[count], ys = new float[count];
        for (int i = 0; i < count; i++) {
            float phase = Mth.positiveModulo(p.phase + (i - pen) / 62F, 1);
            float spike = Math.max(0, 1 - Math.abs(phase - 0.02F) * 40) * 9 - Math.max(0, 1 - Math.abs(phase - 0.055F) * 40) * 4;
            float wave = Math.max(0, 1 - Math.abs(phase - 0.27F) * 11) * 3;
            xs[i] = 14 + i;
            ys[i] = 176 - spike - wave;
        }
        int far = (int) pen + 1;
        Draw.trace(g, xs, ys, far, p.stage == Stage.TAKE_OVER ? Cmi.GREEN : 0xFF3E5E54);
        Draw.rect(g, 14 + pen, 165, 1, 18, 0xFFE6E3D8);
        Draw.rect(g, 13 + pen, 164, 3, 2, 0xFFE6E3D8);
        Draw.Pixels q = Draw.pixels(g);
        for (int i = 0; i < 10; i++) q.add(174 + i * 5, 171, 4, 7, i < Math.round(p.share * 10) ? Cmi.GREEN : 0xFF1B2B2A);
        q.end();
    }

    @Override
    protected boolean target() {
        int cell = p.cellAtHand();
        return switch (p.stage) {
            case LINES -> cell >= 0 && p.front < 0 && p.devices[cell] == null;
            case CLOSE -> cell >= 0 && p.devices[cell] != null && !p.shut[p.devices[cell].ordinal()];
            default -> p.grabbed >= 0 || p.knobAtHand() >= 0 || p.stage == Stage.TAKE_OVER && Mth.square(p.handX - PerfuseProcedure.PAD_X) + Mth.square(p.handY - PerfuseProcedure.PAD_Y) < 361;
        };
    }

    @Override
    protected void progress(GuiGraphics g, float x, float y, float w) {
        boolean running = p.stage != Stage.LINES;
        readout(g, Math.round(p.share * 100) + "%", text("progress"), x, y, w, running ? Cmi.TEXT : Cmi.FAINT);
        Cmi.meter(g, x, y + 12, w, 5, p.stage == Stage.BALANCE ? p.steady / PerfuseProcedure.HOLD_SECONDS : p.share, p.stage == Stage.BALANCE ? Cmi.BLUE : Cmi.GREEN);
        float next = Cmi.row(g, text("clots"), Integer.toString(p.clots.size()), x, y + 24, w, p.clots.isEmpty() ? Cmi.TEXT : Cmi.RED);
        Draw.caption(g, text("blood"), x, next, Cmi.DIM);
        Cmi.meter(g, x + 32, next + 1.5F, w - 32, 3, 1 - p.harm, Cmi.grade(1 - p.harm));
    }

    @Override
    protected String[][] keys() {
        return switch (p.stage) {
            case LINES -> new String[][] {{"lmb", "turn"}, {"rmb", "back"}, {"space", "open"}};
            case BALANCE -> new String[][] {{"drag", "dial"}, {"scroll", "fine"}};
            case TAKE_OVER -> new String[][] {{"lmb", "stroke"}, {"scroll", "fine"}};
            case CLOSE -> new String[][] {{"lmb", "shut"}};
        };
    }

    @Override
    protected void event(Procedure.Event event) {
        switch (event.cue()) {
            case CLICK -> sound(p.stage == Stage.LINES ? ModSounds.PIPE_TURN : ModSounds.DIAL, 1, 0.5F, 0.03F);
            case CLAMPED -> ClientEvents.playUi(ModSounds.CLAMP.get(), 0.9F, 0.7F);
            case SEATED, READY, CAPTURED -> ClientEvents.playUi(ModSounds.PUMP_START.get(), event.cue() == Procedure.Cue.SEATED ? 1 : 1.2F, 0.7F);
            case BURST -> {
                flash = 0.8F;
                spray(event.x(), event.y(), 0xFFA3202A, 40, 90);
                ClientEvents.playUi(ModSounds.SPLASH.get(), 1, 0.8F);
                jolt(5);
            }
            case PLACED -> {
                press = 1;
                ClientEvents.playUi(ModSounds.PUMP_STROKE.get(), 0.9F + p.share * 0.3F, 0.7F);
            }
            case JAMMED -> {
                press = p.stage == Stage.TAKE_OVER ? 1 : 0;
                sound(ModSounds.PIPE_STUCK, 1, 0.6F, 0.1F);
            }
            case SURGE -> {
                press = flash = 1;
                ClientEvents.playUi(ModSounds.PUMP_SURGE.get(), 1, 0.8F);
                hurt(8);
                jolt(6);
            }
            case WRONG -> {
                flash = 1;
                ClientEvents.playUi(ModSounds.ALARM.get(), 1, 0.7F);
                jolt(5);
            }
            case KNOCKED -> {
                spray(p.handX, p.handY, 0xFF3C0C18, 8, 40);
                sound(ModSounds.SQUELCH, 1.5F, 0.4F, 0);
            }
            default -> {}
        }
    }
}
